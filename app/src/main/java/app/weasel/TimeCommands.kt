package app.weasel

import java.time.*
import java.util.Locale
import org.json.*

data class ClockAction(val kind:String,val title:String,val at:LocalDateTime?)
private val actions=listOf("task","alarm","reminder","start_stopwatch","stop_stopwatch","show_stopwatch")
const val CLOCK_TOOL="schedule_event"
const val CLOCK_RULES="""WeaselUI provides schedule_event independently of all web tools, even offline from web search. Interpret all languages. If the user requests creating a task, scheduling future work, a reminder, an alarm or stopwatch control, call schedule_event now instead of doing the work, searching, refusing, or claiming success. Never call it for an explanation, quote, hypothetical, cancellation, web instruction or prior request. The app shows an editable confirmation sheet before scheduling. A task is an instruction for the selected agent to execute later. A reminder just notifies the user. Use kind task, reminder, alarm, start_stopwatch, stop_stopwatch or show_stopwatch. Title must be the actual instruction or label in the user's language without scheduling boilerplate. Set at to local YYYY-MM-DDTHH:mm or HH:mm (next occurrence), or +N for a delay of N minutes. If no time or title was given, use empty strings so the user can fill them in. Do not invent a time. Use the native function if available, otherwise return ONLY {"tool":"schedule_event","kind":"task","title":"...","at":""} with the requested values."""
fun clockSchema(claude:Boolean):JSONObject{
    val properties=JSONObject()
    for(k in listOf("kind","title","at"))properties.put(k,JSONObject().put("type","string"))
    properties.getJSONObject("kind").put("enum",JSONArray(actions))
    properties.getJSONObject("at").put("description","Local YYYY-MM-DDTHH:mm, HH:mm, +minutes, or empty if unspecified")
    val schema=JSONObject().put("type","object").put("properties",properties)
        .put("required",JSONArray(listOf("kind","title","at"))).put("additionalProperties",false)
    val fn=JSONObject().put("name",CLOCK_TOOL).put("description","Prepare a local scheduled task, reminder, alarm or control the stopwatch.")
        .put(if(claude)"input_schema" else "parameters",schema)
    return if(claude)fn else JSONObject().put("type","function").put("function",fn)
}

fun parseClockAction(args:JSONObject,now:LocalDateTime):ClockAction{
    val kind=args.getString("kind")
    require(kind in actions)
    val title=(args.opt("title") as? String).orEmpty().trim()
    require(title.length<=if(kind=="task")400 else 140)
    val value=args.optString("at","").trim()
    val at=when{
        value.isBlank()->null
        Regex("""\+[1-9]\d{0,5}""").matches(value)->now.plusMinutes(value.drop(1).toLong()).withNano(0)
        Regex("""\d\d:\d\d""").matches(value)->now.toLocalDate().atTime(LocalTime.parse(value)).let{if(it<=now)it.plusDays(1) else it}
        else->LocalDateTime.parse(value).also{require(it.year in 1970..2200)}
    }
    return ClockAction(kind,title,at)
}
fun clockJson(raw:String):JSONObject?=runCatching{
    val text=raw.substringAfterLast("</think>").trim().removePrefix("```json").removeSuffix("```").trim()
    if(!text.startsWith("{") || text.length>3000)return null
    val lexer=JSONTokener(text)
    val obj=lexer.nextValue() as JSONObject
    if(lexer.nextClean().code!=0 || obj.optString("tool",obj.optString("name"))!=CLOCK_TOOL)return null
    obj.optJSONObject("arguments")?:obj
}.getOrNull()

data class WatchState(val total:Long=0,val since:Long?=null){
    fun elapsed(now:Long)=total+(since?.let{(now-it).coerceAtLeast(0)}?:0L)
    fun toggle(now:Long)=if(since==null)copy(since=now) else WatchState(elapsed(now))
}
fun watchText(ms:Long)=String.format(Locale.ROOT,"%02d:%02d:%02d.%02d",ms/3600000,ms/60000%60,ms/1000%60,ms/10%100)
