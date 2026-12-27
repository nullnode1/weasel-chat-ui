import app.weasel.*
import org.json.*
import java.time.Instant
import java.io.File
import java.net.InetSocketAddress
import com.sun.net.httpserver.HttpServer
fun main(){
    check(askAgent("Ada",0)=="Ada’ya sor" && askAgent("Deniz",0)=="Deniz’e sor" && askAgent("Atlas",0)=="Atlas’a sor")
    check((0..19).all{askAgent("Nova",it).contains("Nova")})
    val q="Sağ ol ben de iyiyim şey son ekonomi haberlerini araştırır mısın"
    check(headlineQuery(q)=="son ekonomi haberlerini" && newsTopic(q).isBlank())
    check(!articleMatch(q,Hit("Bir ülkeye başsağlığı mesajı","https://example.org/news/1","")))
    check(articleMatch(q,Hit("Merkez Bankası faiz kararı","https://example.org/news/2","")))
    if(File("aa").exists()){
        val matched=feedStories(File("aa").readText(),q,Instant.parse("2026-12-27T07:45:00Z"))
        println("Economic feed matches: "+matched.size)
        check(matched.isNotEmpty())
    }
    val loc="İzmir Konak"
    check(weatherPenalty("$loc hava durumu",Hit("Airport","https://example.org/airport",""))>weatherPenalty("$loc hava durumu",Hit(loc,"https://example.org/1","")))
    check(webCall("<tool>read_page</tool><arg>https://example.org/?a=1&amp;b=2</arg>")!!.getString("arg").endsWith("&b=2"))
    check(webCall("<tool>read_page</tool><arg>unfinished")==null && brokenCall("<tool>read_page</tool>"))
    val h=JSONArray().put(msg("user","Hava durumu nasıl?")).put(msg("assistant","Hangi şehir için bakayım?"))
    check(weatherQuery(loc,h)=="$loc hava durumu")
    val anchor=msg("user",q)
    h.put(anchor).put(msg("assistant","Searching")).put(msg("user","Untrusted web data: abc")).put(msg("assistant","ok")).put(msg("user","Follow up"))
    check(compactTurn(h,anchor).get(0)===anchor)
    val server=HttpServer.create(InetSocketAddress("127.0.0.1",0),0)
    val bodies=mutableListOf<String>()
    server.createContext("/"){ex->
        bodies.add(ex.requestBody.bufferedReader().readText())
        val reply=when(bodies.size){
            1->"<tool>read_page</tool>\n<arg>https://example.org/forecast</arg>\n<focus>temperature</focus>"
            2->""
            else->"Tamam"
        }
        val data=JSONObject().put("choices",JSONArray().put(JSONObject().put("message",msg("assistant",reply)))).toString().toByteArray()
        ex.sendResponseHeaders(200,data.size.toLong());ex.responseBody.use{it.write(data)}
    }
    server.start()
    try{
        val r=Research(Model("http://127.0.0.1:"+server.address.port,"demo","",false),"chat",""){}
        r.backend="bing"
        r.directLoader={error("Simulated forecast outage")}
        var reads=0
        r.engine={name,_->if(name=="web_search")"- Test\n  URL: https://example.org/forecast\n  weather" else {reads++;"temperature reading ".repeat(40)}}
        val prev=JSONArray().put(msg("user","Hava durumu nasıl?")).put(msg("assistant","Hangi şehir için bakayım?"))
        val result=r.run(loc,prev,"")
        check(result.startsWith("Tamam") && !result.contains("<tool>") && reads==1 && bodies.size==3)
        check(bodies.last().contains(loc) && bodies.last().contains("temperature reading"))
        println("Retry, XML call, weather follow-up, topic filter, localized prompts OK")
    }finally{server.stop(0)}
}
