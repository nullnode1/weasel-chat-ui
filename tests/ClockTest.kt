import app.weasel.*
import java.time.*
fun main(){
    val now=LocalDateTime.of(2026,12,30,15,24,30)
    val a=parseClockAction(org.json.JSONObject("""{"kind":"alarm","title":"Test","at":"07:30"}"""),now)
    check(a.at==LocalDateTime.of(2026,12,31,7,30))
    check(parseClockAction(org.json.JSONObject("""{"kind":"task","at":"+5"}"""),now).at==now.plusMinutes(5))
    check(clockJson("Beş dk sonra Atatürk'ü araştır")==null)
    check(clockJson("set alarm 7")==null)
    check(clockJson("""{"tool":"schedule_event","kind":"task","at":""} trailing""")==null)
    check(runCatching{parseClockAction(org.json.JSONObject("""{"kind":"task","at":"2027-02-31T10:00"}"""),now)}.isFailure)
    testClockTools()
    val h=org.json.JSONArray().put(msg("user","Pisagom teorimini gorsellerle anlat")).put(msg("assistant","Pisagor"))
    val follow="Gerçek resimle anlat int den resim arat"
    check(photoTopic(follow,h)=="Pisagor teoremi"){photoTopic(follow,h).toString()}
    h.put(msg("user",follow)).put(msg("assistant","Hangi konu?"))
    check(photoTopic("Az onceki dedigim",h)=="Pisagor teoremi")
    check(anchoredQuestion("Az onceki dedigim",h).contains("Pisagom"))
    check(photoTopic(follow)==null)
    check(photoTopic(follow,org.json.JSONArray().put(msg("user","x@y.com")))==null)
    val started=WatchState().toggle(400)
    val paused=started.toggle(1500)
    check(paused.elapsed(5000)==1100L)
    check(paused.toggle(5000).elapsed(6000)==2100L)
    check(watchText(3600123)=="01:00:00.12")
    check(photoTopic("Bana gezi park olaylarini resimli olarak anlat")=="gezi park olayları")
    check(photoTopic("grafik çiz")==null)
    val sample="""{"query":{"pages":[{"title":"File:Foto.jpg","imageinfo":[{"mime":"image/jpeg","thumburl":"https://upload.wikimedia.org/photo.jpg","descriptionurl":"https://commons.wikimedia.org/wiki/File:Foto.jpg"}]}]}}"""
    check(photoResults(sample).single().startsWith("![Foto]"))
    check(photoResults(sample.replace("upload.wikimedia.org","localhost")).isEmpty())
    println("Agent tool calls, alarm times, fallback and stopwatch OK")
}
fun testClockTools(){
    val server=com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1",0),0)
    var answer=""
    var reject=false
    val sent=mutableListOf<org.json.JSONObject>()
    server.createContext("/"){exchange->
        val body=org.json.JSONObject(exchange.requestBody.bufferedReader().readText())
        sent.add(body)
        val bytes=answer.toByteArray()
        exchange.sendResponseHeaders(if(reject && body.has("tools"))400 else 200,bytes.size.toLong())
        exchange.responseBody.use{it.write(bytes)}
    }
    server.start()
    try{
        fun execute(q:String,claude:Boolean=false,mode:String="chat"):ClockAction?{
            val r=Research(Model("http://127.0.0.1:"+server.address.port,"test","",claude),mode,""){}
            r.clockEnabled=true
            if(mode=="simple")r.backend="off"
            r.run(q,org.json.JSONArray(),"")
            return r.clockAction
        }
        answer="""{"choices":[{"message":{"content":"Normal answer"}}]}"""
        check(execute("Kronometre başlat")==null)
        val args=org.json.JSONObject().put("kind","task").put("title","Atatürk'ü araştır").put("at","")
        val fn=org.json.JSONObject().put("name",CLOCK_TOOL).put("arguments",args.toString())
        answer="""{"choices":[{"message":{"tool_calls":[{"function":$fn}]}}]}"""
        check(execute("ataturku araştırma gorevı ekle")!!.at==null)
        check(sent.last().getJSONArray("tools").getJSONObject(0).getJSONObject("function").getString("name")==CLOCK_TOOL)
        check(execute("In fünf Minuten recherchieren",mode="normal")!!.kind=="task")
        answer="""{"content":[{"type":"tool_use","name":"schedule_event","input":{"kind":"alarm","title":"Aufstehen","at":"08:00"}}]}"""
        check(execute("Weck mich um acht",true,"simple")!!.at!!.hour==8)
        check(sent.last().getJSONArray("tools").getJSONObject(0).has("input_schema"))
        reject=true
        val text=org.json.JSONObject.quote("""{"tool":"schedule_event","kind":"reminder","title":"Call","at":"+10"}""")
        answer="""{"choices":[{"message":{"content":$text}}]}"""
        check(execute("Remind me in ten minutes",mode="simple")!!.kind=="reminder")
        check(!sent.last().has("tools"))
    }finally{server.stop(0)}
}
