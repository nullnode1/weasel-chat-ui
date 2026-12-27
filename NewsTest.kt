import app.weasel.*
import org.json.*
import java.io.File
import java.time.Instant
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress

fun main(args:Array<String>){
    val general="son haberler nelerdir"
    val political="son siyaset haberlerine bak"
    check(listOf(general,political).all{needsWeb(it) && newsIntent(it) && newsTopic(it).isEmpty()})
    check(!articleMatch(general,Hit("Son","https://www.transfermarkt.com/son/profil","")))
    check(!articleMatch(general,Hit("Haberler","https://example.org/","")))
    check(!articleMatch(political,Hit("Spor haberleri","https://example.org/haber/1","")))
    check(sensitiveQuery("api_key=abc") && sensitiveQuery("a@b.com") && !sensitiveQuery(general))
    val base=Instant.now().minusSeconds(600)
    val feed="""<rss><channel><item><title>TBMM gündemi test haberi</title><link>https://example.org/haber/1</link><pubDate>$base</pubDate></item>
        <item><title>Eski siyaset haberi</title><link>https://example.org/haber/2</link><pubDate>${base.minusSeconds(200000)}</pubDate></item></channel></rss>"""
    check(feedStories(feed,political).size==1)
    if(args.isNotEmpty()){
        val sources=File(args[0]).listFiles()!!.map{it.readText()}
        for(q in listOf(general,political)){
            val hits=sources.flatMap{feedStories(it,q,Instant.parse("2026-12-27T03:40:00Z"))}
            println("$q => ${hits.size} matching feed entries across ${hits.map{java.net.URL(it.url).host}.distinct().size} hosts")
            check(hits.isNotEmpty())
        }
    }
    val server=HttpServer.create(InetSocketAddress("127.0.0.1",0),0)
    val requests=mutableListOf<JSONObject>()
    server.createContext("/"){ex->
        val req=JSONObject(ex.requestBody.bufferedReader().readText())
        requests.add(req)
        val reply=when(requests.size){
            1->"Teyit edemedim."
            2->"""{"tool":"web_search","arg":"ek kanıt","update":"Başka bir kaynak arıyorum."}"""
            4->"Bu bilgiyi doğrulayamadım."
            5->{ex.sendResponseHeaders(403,-1);ex.close();return@createContext}
            else->"Sonuç hazır."
        }
        val data=JSONObject().put("choices",JSONArray().put(JSONObject().put("message",msg("assistant",reply)))).toString().toByteArray()
        ex.sendResponseHeaders(200,data.size.toLong());ex.responseBody.use{it.write(data)}
    }
    server.start()
    try{
        val events=mutableListOf<String>()
        val r=Research(Model("http://127.0.0.1:"+server.address.port,"demo","",false),"chat",""){events.add(it)}
        var spoken=0
        r.beforeWeb={spoken++}
        r.tokenLimit=1000000
        r.feedLoader={check(spoken==1);feed}
        r.engine={name,_->when(name){
            "read_page"->"Article. ".repeat(2000)+" TBMM siyaset haberlerine bak"
            "web_search"->"- Başka haber\n  URL: https://example.net/2\n  test"
            else->error(name)
        }}
        check(r.run(political,JSONArray(),"").startsWith("Sonuç hazır."))
        check(spoken==1 && requests.size==3 && requests.all{it.getInt("max_tokens")==1000000})
        check(requests.first().toString().contains("TBMM siyaset"))
        check(events.any{"Başka bir kaynak" in it})
        val retry=Research(Model("http://127.0.0.1:"+server.address.port,"demo","",false),"chat",""){}
        retry.feedLoader={feed}
        retry.engine=r.engine
        check(retry.run(political,JSONArray(),"").startsWith("Bu bilgiyi doğrulayamadım."))
        check(requests.size==5)
        println("Fallback draft retained OK")
        println("News, long page, voice hook, follow-up and 1M request OK")
    }finally{server.stop(0)}
}
