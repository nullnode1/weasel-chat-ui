import app.weasel.*
import org.json.JSONArray
fun main(){
    check(safeResult("https://example.org/news?a=1"))
    for(host in listOf("user@example.org","localhost","127.0.0.1","[::1]","intranet.local","site.org:81","0x7f.0xff"))
        check(!safeResult("https://$host/"))
    val generic=Hit("Python docs","https://docs.python.org/","Python")
    val detail=Hit("itertools","https://docs.python.org/lib/itertools","Python itertools")
    check(focusQuery("Python itertools documentation",listOf(generic))=="\"itertools\" python")
    check(focusQuery("Python itertools documentation",listOf(detail))==null)
    check(rankWeb("Python itertools",listOf(generic,detail)).first()==detail)
    val r=Research(null,"chat",""){}
    r.backend="bing"
    r.engine={_,_->"No relevant results for: sample\nEngines: bing=0(HTTP 202 anomaly)\n"}
    check("Arama engellendi" in r.run("sample",JSONArray(),""))
    val web=org.json.JSONObject().put("search","off")
    web.configureAgent(true,"configured","test")
    check(web.webOnly() && web.getString("provider").isBlank() && web.getString("model").isBlank())
    check(web.modeForAgent("simple")=="normal" && web.modeForAgent("deep")=="deep")
    check(web.getString("search")=="auto" && !web.getBoolean("automation"))
    check(searchBackend("removed")=="auto")
    web.configureAgent(false,"configured","model")
    check(!web.webOnly() && web.getString("provider")=="configured")
    println("Review OK")
}
