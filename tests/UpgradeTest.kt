import app.weasel.*
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import org.json.*

fun main(){
    check(voiceTags.size==20 && replayLabels.size==20 && voiceLabels.size==20)
    val words="Merhaba! 今日は。 العربية؟ Wie geht es dir? ".repeat(100)+"😊".repeat(400)
    val parts=speechParts(words)
    check(parts.all{it.length<=340 && !it.last().isHighSurrogate()})
    check(parts.joinToString("").replace(" ","")==words.replace(" ",""))
    val article="start "+"irrelevant ".repeat(2450)+"NEEDLE here "+"filler ".repeat(1500)+"ENDPOINT"
    check(evidenceExcerpt("NEEDLE",article,4).contains("NEEDLE"))
    check(evidenceExcerpt("https://example.org",article,6).contains("ENDPOINT"))
    check(suppliedUrls("Read https://example.com/story.").single()=="https://example.com/story")
    check(suppliedUrls("https://user:pass@example.org/").isEmpty())
    val server=HttpServer.create(InetSocketAddress("127.0.0.1",0),0)
    val requests=mutableListOf<String>()
    server.createContext("/"){ex->
        requests.add(ex.requestBody.bufferedReader().readText())
        val reply=if(requests.size==1)"""{"tool":"read_page","arg":"https://example.com/story","focus":"NEEDLE"}""" else "Reply"
        val data=JSONObject().put("choices",JSONArray().put(JSONObject().put("message",msg("assistant",reply)))).toString().toByteArray()
        ex.sendResponseHeaders(200,data.size.toLong());ex.responseBody.use{it.write(data)}
    }
    server.start()
    try{
        val model=Model("http://127.0.0.1:"+server.address.port,"demo","",false)
        val r=Research(model,"chat",""){}
        var reads=0
        r.engine={_,_->reads++;article}
        r.run("Read https://example.com/story.",JSONArray(),"")
        check(reads==1 && requests.last().contains("NEEDLE here"))
        val search=Research(model,"normal",""){}
        search.backend="bing"
        search.engine={name,args->when{
            name=="web_search"->"- First\n  URL: https://example.org/first\n  First\n- Second\n  URL: https://example.org/second\n  Second"
            args.getString("url").endsWith("first")->"Page failed: error"
            else->"Success on second source. ".repeat(15)
        }}
        val response=search.run("sample",JSONArray(),"")
        check("Success on second source" in requests.last() && "example.org/first" !in response && "example.org/second" in response)
        println("Voice chunks, direct pages, focused reread and failure recovery OK")
    }finally{server.stop(0)}
}
