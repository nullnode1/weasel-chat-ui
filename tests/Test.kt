import app.weasel.*
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import org.json.*
import java.io.File

fun main(args:Array<String>) {
    val tree=JSONObject().put("src/main.kt","hi").put("src/ui/a.kt","ok").put("README","notes")
    val mirrored=transformFiles(tree,"src/","lib",true)
    check(mirrored.length()==5 && mirrored.getString("lib/ui/a.kt")=="ok" && tree.length()==3)
    val renamed=transformFiles(mirrored,"lib/","dst")
    val single=transformFiles(renamed,"README","notes.txt")
    check(transformFiles(single,"dst/",null).length()==3)
    check(runCatching{transformFiles(tree,"src/","src/sub",true)}.isFailure)
    check(runCatching{transformFiles(tree,"README","../x")}.isFailure)
    check(runCatching{transformFiles(tree,"README","src/main.kt")}.isFailure)
    check(parentPath("src/ui/")=="src/")
    println("Explorer OK")
    if(args.isNotEmpty()) {
        val hits=results(File(args[0]).readText())
        check(hits.isNotEmpty())
        println("RSS: "+hits.size+" "+hits.first().url)
    }
    check(results("<rss><item><link>http://example.org</link></item></rss>").isEmpty())
    check(modes.values.toList()==listOf("Hızlı","Otomatik","Web","Derin"))
    for(old in listOf("normal","site","deep","compare","person","simple","mini","chat")){
        val saved=JSONObject().put("mode",old).put("items",JSONArray().put(msg("user","Merhaba")))
        saved.put("mode",migrate(saved.getString("mode")))
        check(saved.getString("mode") in modes && saved.getJSONArray("items").getJSONObject(0).getString("content")=="Merhaba")
    }
    println("Mode migration OK")
    check(!relevant("GTA 6 çıktı mı?",Hit("GTA 5","https://example.com/gta-5","")))
    check(relevant("GTA 6 çıktı mı?", Hit("Grand Theft Auto VI","https://example.com","")))
    check(alternative("GTA 6")=="GTA VI")
    val items=parseExport("# Weasel\r\n\r\n## Sen\r\n\r\nMerhaba\r\n\r\n## Weasel\r\n\r\nSelam!\r\n\r\n## Sen\r\nTekrar")
    check(items.length()==3 && items.getJSONObject(1).getString("content")=="Selam!")
    check(retryOf(items,"Tekrar") && !retryOf(items,"Yeni mesaj"))
    check(runCatching{parseExport("# random file")}.isFailure)
    val event=usageEvent(429){if(it=="x-ratelimit-remaining-requests")"0" else null}
    val state=recordUsage(JSONObject(),event,"2026-12")
    check(state.getInt("errors")==1 && state.getJSONObject("last").getString("remaining-requests")=="0")
    recordUsage(state,JSONObject("""{"usage":{"input_tokens":23,"output_tokens":10}}"""),"2026-12")
    recordUsage(state,JSONObject("""{"usage":{"prompt_tokens":8,"completion_tokens":9,"total_tokens":17}}"""),"2026-12")
    check(state.getLong("tokens")==50L && state.getLong("measured")==2L)
    check(recordUsage(state,event,"2027-01").optLong("tokens")==0L)
    check(safeReply("<think>test</think>OK")=="OK")
    println("Markdown import, retry, HTTP 429, usage and rollover OK")
    val src=proposals("test\n```file:src/hello.kt\nfun main() = Unit\n```\n```file:assets/main.css\nbody{}\n```\n```file:../bad\nunsafe\n```")
    check(src.size==2 && src["src/hello.kt"]=="fun main() = Unit\n")
    for(bad in listOf("/a","..","a//b","a/../b","C:/test","foo\\bar")) check(!validPath(bad))
    val zip=java.io.ByteArrayOutputStream()
    zipProject(JSONObject(src),zip)
    java.util.zip.ZipInputStream(zip.toByteArray().inputStream()).use{
        repeat(2){_->
            val name=it.nextEntry.name
            check(it.readBytes().decodeToString()==src[name])
        }
        check(it.nextEntry==null)
    }
    val prompt="Gta 6 çıktı mı?"
    check(needsWeb(prompt) && needsWeb("Gta6 cikti mi") && !needsWeb("Merhaba, nasılsın?"))
    check(!relevant(prompt,Hit("GTA V · 6 tips","https://example.com/guide","")))
    check(queryKey("GTA 6?")==queryKey("gta 6"))
    check(evidenceExcerpt(prompt,"x".repeat(3200)+" GTA VI now available").contains("now available"))
    check(runCatching{tasks("""{"tasks":[{"action":"build","path":"build.sh","output":"../app.apk"}]}""")}.isFailure)
    val portal=Hit("GTA 6","https://example.org/","General site")
    val news=Hit("GTA VI official release date","https://example.net/news/launch","release date")
    check(rankWeb(prompt,listOf(portal,news,news))==listOf(news,portal))
    println("Provider default, project proposals, safe paths, ZIP contents and release search ranking OK")
    val md=Markdown.parse("# Header\n\n| A | B |\n|---|---|\n| **A** | B |\n\n- [x] ~~done~~\n\n```python\nprint(1)\n```")
    val kinds=mutableListOf<String>()
    fun walk(node:org.commonmark.node.Node){
        kinds.add(node.javaClass.simpleName)
        generateSequence(node.firstChild){it.next}.forEach{walk(it)}
    }
    walk(md)
    check(kinds.containsAll(listOf("Heading","TableBlock","StrongEmphasis","TaskListItemMarker","Strikethrough","FencedCodeBlock"))){kinds}
    val files=JSONObject().put("src/hello world.py","import helper; print(helper.n)").put("src/helper.py","n=42")
    val proc=ProcessBuilder(listOf("python3")+pythonArgs(files,"src/hello world.py")).apply{environment()["HOME"]=File(".").absolutePath}.start()
    val lines=proc.inputStream.bufferedReader().readLines()
    check(proc.waitFor()==0 && lines.last()=="42")
    File(lines.first()).takeIf{it.name.startsWith("weasel-") && it.canonicalFile.parentFile==File(".").canonicalFile}?.deleteRecursively()
    check(runCatching{pythonArgs(files,"../bad.py")}.isFailure)
    println("GFM tables, tasks, nested styles and project Python execution OK")
    check(stablePreference("Tasarım öğreniyorum."))
    check(!stablePreference("Hatırla API key 5432"))
    check(!stablePreference("Selam!"))
    val money=JSONObject()
    val use=JSONObject().put("usage",JSONObject().put("prompt_tokens",200).put("completion_tokens",100))
    charge(money,use,2.0,3.0)
    check(money.getDouble("estimate")==0.0007)
    use.getJSONObject("usage").put("cost",0.25)
    charge(money,use,1.0,2.0)
    check(money.getDouble("cost")==0.25 && money.getDouble("estimate")==0.0007)
    check(runCatching{tasks("""{"tasks":[{"action":"python","path":"../x.py"}]}""")}.isFailure)
    check(!usable(JSONObject().put("src/main.kt",""),"src"))
    for(source in listOf("wiki","bing")){
        val search=Research(null,"normal",""){}
        search.backend=source
        var selected=""
        search.engine={name,args->
            selected=if(name=="wikipedia")"wiki" else args.getString("engine")
            "- Title\n  URL: https://example.org/a\n  text"
        }
        search.run("Sample",JSONArray(),"")
        check(selected==source)
    }
    println("Search, preferences, billing, paths OK")
    val stub=HttpServer.create(InetSocketAddress("127.0.0.1",0),0)
    val replies=java.util.ArrayDeque(listOf("", """{"tasks":[{"action":"write","path":"index.html","goal":"Home"},{"action":"write","path":"a.js","goal":"Script"},{"action":"preview","path":"index.html","goal":"Serve"}]}""","<h1>Hello</h1>","console.log(1)","Site hazır."))
    stub.createContext("/"){ex->
        ex.requestBody.readBytes()
        val content=replies.removeFirst()
        val bytes=JSONObject().put("choices",JSONArray().put(JSONObject().put("message",msg("assistant",content)))).toString().toByteArray()
        ex.sendResponseHeaders(200,bytes.size.toLong())
        ex.responseBody.use{it.write(bytes)}
    }
    stub.start()
    try{
        val runner=Research(Model("http://127.0.0.1:"+stub.address.port,"agent","",false),"chat",""){}
        var writes=0
        runner.planner=Planner(JSONObject(),{writes++;true},{fs,path->check(fs.getString(path)=="<h1>Hello</h1>" && fs.has("a.js"));"test"},{_,_->error("unexpected")})
        check(runner.run("Make site",JSONArray(),"").endsWith("Site hazır."))
        check(writes==2 && runner.planner!!.previewPath=="index.html" && replies.isEmpty())
        println("Empty-response retry, planned project writes and preview dispatch OK")
    }finally{stub.stop(0)}
    val server=HttpServer.create(InetSocketAddress("127.0.0.1",0),0)
    var calls=0
    var fallback=false
    server.createContext("/") { ex->
        val body=JSONObject(ex.requestBody.bufferedReader().readText())
        check(body.getString("model")=="test")
        check(body.toString().contains("Device local date: "+java.time.LocalDate.now()))
        if(body.has("reasoning_effort")){
            check(body.getString("reasoning_effort")=="high")
            fallback=true
            ex.sendResponseHeaders(422,-1);ex.close();return@createContext
        }
        if(calls in 3..6){
            val list=body.getJSONArray("messages")
            val value=list.getJSONObject(list.length()-1).get("content")
            if(calls%2==1)check(value.toString().contains("sample document"))
            else check((value as JSONArray).getJSONObject(0).getString("type")==if(ex.requestURI.path=="/messages")"image" else "image_url")
        }
        if(calls>=7) check(body.getJSONArray("messages").getJSONObject(0).getString("content").contains("custom-test"))
        ex.responseHeaders.set("x-ratelimit-remaining-tokens","345")
        val message=when(++calls) {
            1->"""{"tool":"read_page","arg":"https://127.0.0.1/"}"""
            2->{check(body.getJSONArray("messages").toString().contains("blocked")); "ok"}
            else->"ok"
        }
        val bytes=if(ex.requestURI.path=="/messages") """{"content":[{"text":"ok"}]}""".toByteArray()
        else JSONObject().put("usage",JSONObject().put("total_tokens",42)).put("choices",JSONArray().put(JSONObject().put("message",msg("assistant",message)))).toString().toByteArray()
        ex.sendResponseHeaders(200,bytes.size.toLong())
        ex.responseBody.use { it.write(bytes) }
    }
    server.start()
    try {
        for(claude in listOf(false,true)){
            val model=Model("http://127.0.0.1:"+server.address.port,"test","",claude)
            check(Research(model,"chat",""){}.run("https://127.0.0.1/",JSONArray(),"test")=="ok")
        }
        check(calls==3)
        for(claude in listOf(false,true)){
            val model=Model("http://127.0.0.1:"+server.address.port,"test","",claude)
            val log=mutableListOf<String>()
            val agent=Research(model,"chat",""){log.add(it)}
            check(agent.run("summary",JSONArray(),"test","sample document")=="ok")
            check(agent.run("image",JSONArray(),"test",jpeg="QUJD")=="ok")
            check(log.any{it.startsWith("Belge")} && log.any{it.startsWith("Görsel")})
        }
        check(calls==7)
        val backend=Model("http://127.0.0.1:"+server.address.port,"test","",false)
        for(mode in listOf("simple","normal","deep")){
            val tools=mutableListOf<String>()
            val agent=Research(backend,mode,""){}
            agent.personal="custom-test"
            var metrics=JSONObject()
            agent.observe={event->metrics=recordUsage(metrics,event)}
            agent.engine={name,_ ->
                tools.add(name)
                if(name=="read_page") "sample article" else "- First\n  URL: https://example.org/a\n  a\n- Second\n  URL: https://example.net/b\n  b"
            }
            check(agent.run("Sample",JSONArray(),"test").startsWith("ok"))
            check(metrics.getLong("tokens")==42L)
            check(metrics.getJSONObject("last").getString("remaining-tokens")=="345")
            check(when(mode){
                "simple"->tools.isEmpty()
                "normal"->tools==listOf("web_search","read_page","read_page")
                else->tools==listOf("smart_search","read_page","read_page")
            })
        }
        val retry=Research(backend,"simple",""){}
        retry.personal="custom-test";retry.effort=3
        check(retry.run("test",JSONArray(),"")=="ok" && fallback && !retry.useNativeEffort)
        println("Device date and HTTP 422 effort fallback OK")
        println("Chat, Web and Deep dispatch OK")
        println("File, image payload and progress events OK")
        println("OpenAI, Claude, loop and private URL rejection OK")
    } finally { server.stop(0) }
    val today=java.time.LocalDate.of(2026,12,27)
    val rows19=mapOf("2026-12-27|a" to "{}","2026-12-25|a" to "{}","2026-12-24|b" to "{}","2026-11-27|old" to "{}","2026-12-28|future" to "{}")
    check(agentRows(rows19,today,0)["a"]!!.size==1)
    check(agentRows(rows19,today,1)["a"]!!.size==2)
    check(agentRows(rows19,today,2).keys==setOf("a","b"))
    for(i in 0..19)for(h in 0..23)check(welcome(i,h,"Test").contains("Test") && welcome(i,h,"").contains("\n"))
    check(welcome(0,7,"Alex")=="Günaydın, Alex")
    check(visibleParts(JSONArray("""[{"type":"thinking","text":"skip"},{"type":"output_text","text":"ok"}]"""))=="ok")
    val requests19=mutableListOf<JSONObject>()
    val web19=HttpServer.create(InetSocketAddress("127.0.0.1",0),0)
    web19.createContext("/"){ex->
        val body=JSONObject(ex.requestBody.bufferedReader().readText())
        requests19.add(body)
        val raw=when(requests19.size){
            1->"""{"choices":[{"message":{"content":null},"finish_reason":"length"}]}"""
            2->"""{"choices":[{"message":{"content":[{"type":"text","text":"hello"}],"reasoning_summary":[{"type":"summary_text","text":"summary ok"}]}}]}"""
            3->"""{"choices":[{"text":"test"}]}"""
            else->"""{"choices":[{"message":{"content":""}}]}"""
        }
        val bytes=raw.toByteArray()
        ex.sendResponseHeaders(200,bytes.size.toLong())
        ex.responseBody.use{it.write(bytes)}
    }
    web19.start()
    try{
        val logs=mutableListOf<String>()
        val llm=Model("http://127.0.0.1:"+web19.address.port,"test","",false)
        val offline=Research(llm,"deep",""){logs.add(it)}
        offline.backend="off";offline.tokenLimit=2048;offline.effort=3
        var toolCount=0
        offline.engine={_,_->toolCount++;"bad"}
        check(offline.run("Bugün güncel haberler",JSONArray(),"")=="hello")
        check(requests19.size==2 && requests19[0].has("reasoning_effort") && !requests19[1].has("reasoning_effort"))
        check(requests19.all{it.getInt("max_tokens")==2048} && toolCount==0 && logs.any{"summary ok" in it})
        val wiki=Research(llm,"normal",""){}
        wiki.backend="wiki"
        var term=""
        wiki.engine={name,args->term=name+" "+args.optString("query");"Test\nURL: https://tr.wikipedia.org/wiki/Test"}
        check(wiki.run("Test nedir?",JSONArray(),"").startsWith("test") && term=="wikipedia Test")
        val search=Research(llm,"normal",""){}
        search.backend="bing"
        search.engine={tool,args->if(tool=="read_page")"sample article ".repeat(12) else {check(args.getString("engine")=="bing");"- Test\n  URL: https://example.org/demo\n  short snippet"}}
        val recovered=search.run("Test",JSONArray(),"")
        check("[Test](https://example.org/demo)" in recovered && requests19.size==5)
        println("Agent periods, greetings, web off, Wikipedia, Bing, token caps, empty answer and summaries OK")
    }finally{web19.stop(0)}
}
