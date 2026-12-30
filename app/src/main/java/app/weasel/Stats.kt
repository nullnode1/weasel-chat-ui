package app.weasel

import org.json.*
import java.net.HttpURLConnection
import java.text.SimpleDateFormat
import java.util.*

fun period()=SimpleDateFormat("yyyy-MM",Locale.US).format(Date())
fun usageEvent(code:Int,header:(String)->String?):JSONObject{
    val e=JSONObject().put("http",code).put("at",System.currentTimeMillis())
    for(k in listOf("remaining-requests","remaining-tokens","limit-requests","limit-tokens","reset-requests","reset-tokens")){
        val pair=k.split("-")
        val v=header("x-ratelimit-$k")?:header("anthropic-ratelimit-${pair[1]}-${pair[0]}")
        if(!v.isNullOrBlank())e.put(k,v.take(65))
    }
    header("Retry-After")?.let{e.put("retry",it.take(50))}
    return e
}
fun recordUsage(old:JSONObject,event:JSONObject,month:String=period()):JSONObject{
    val s=if(old.optString("month")==month)old else JSONObject().put("month",month)
    fun add(key:String,n:Long=1){s.put(key,s.optLong(key)+n.coerceAtLeast(0))}
    if(event.has("http")){
        add("requests")
        if(event.optInt("http") !in 200..299)add("errors")
        s.put("last",event)
    }
    event.optJSONObject("usage")?.let{u->
        val input=u.optLong("prompt_tokens",u.optLong("input_tokens"))
        val output=u.optLong("completion_tokens",u.optLong("output_tokens"))
        if(u.has("total_tokens") || u.has("prompt_tokens") || u.has("input_tokens")){
            add("measured");add("tokens",u.optLong("total_tokens",input+output));add("in",input);add("out",output)
        }
    }
    return s
}
fun parseExport(raw:String):JSONArray {
    val text=raw.replace("\r\n","\n").trim()
    val tags=Regex("(?m)^## (Sen|WeaselUI|Weasel)[ \\t]*$").findAll(text).toList()
    require(tags.isNotEmpty() && tags.first().groupValues[1]=="Sen" && tags.size<=400)
    val items=JSONArray()
    for((i,t) in tags.withIndex()){
        val content=text.substring(t.range.last+1,tags.getOrNull(i+1)?.range?.first?:text.length).trim()
        if(content.isNotEmpty())items.put(msg(if(t.groupValues[1]=="Sen")"user" else "assistant",content))
    }
    require(items.length()>0)
    return items
}
fun retryOf(items:JSONArray,text:String):Boolean{
    val last=items.optJSONObject(items.length()-1)?:return false
    return last.optString("role")=="user" && last.optString("content")==text
}
fun safeReply(v:String):String {
    val result=v.substringAfterLast("</think>").trim()
    if(result.isBlank() || result=="null" || result.startsWith("<think>"))error("Model metin döndürmedi. Farklı bir model veya Hızlı mod deneyebilirsin.")
    return result
}

fun universal(s:String)=Regex("""(?i)^(benim adım|adım |my name is |bana .{1,30} (de|diye)|i prefer |always |her zaman |yanıtları|cevapları|hatırla|remember |not:|ich heiße |ich bevorzuge )""").containsMatchIn(s)
fun stablePreference(q:String):Boolean{
    if(q.length !in 5..150 || '\n' in q || Regex("""(?i)https?[:]|@|\d{4}|şifre|parola|passw|secret|token|key|api|anahtar|adres|hastalı|kredi|iban|[?]|sk-|unut|sil\b""").containsMatchIn(q))return false
    return universal(q) || Regex("""(?i)( tercih ediyorum| öğreniyorum| kullanıyorum| okuyorum| geliştiriyorum)[.!]?$|^i (am learning|use|study) """).containsMatchIn(q)
}
fun charge(row:JSONObject,event:JSONObject,input:Double?,output:Double?){
    val u=event.optJSONObject("usage")?:return
    val cost=u.optDouble("cost",Double.NaN)
    fun add(k:String,v:Double){row.put(k,row.optDouble(k,0.0)+v)}
    if(cost.isFinite() && cost>=0)add("cost",cost)
    else if(input!=null && output!=null && (u.has("input_tokens") || u.has("prompt_tokens")) && (u.has("output_tokens") || u.has("completion_tokens")))
        add("estimate",(input*u.optLong("input_tokens",u.optLong("prompt_tokens"))+output*u.optLong("output_tokens",u.optLong("completion_tokens")))/1e6)
    else add("unknown",1.0)
}

fun usageWindow(today:java.time.LocalDate,range:Int):String{
    val start=when(range){1->today.minusDays(2);2->today.minusMonths(1).plusDays(1);else->today}
    return start.toString()
}
fun agentRows(all:Map<String,*>,today:java.time.LocalDate,range:Int):Map<String,List<JSONObject>>{
    val start=usageWindow(today,range)
    return all.mapNotNull{(key,value)->
        val day=key.substringBefore('|')
        if(day !in start..today.toString())null
        else runCatching{key.substringAfter('|',"legacy") to JSONObject(value.toString())}.getOrNull()
    }.groupBy({it.first},{it.second})
}

fun visibleParts(value:Any?):String=when(value){
    is String->value.takeUnless{it=="null"}.orEmpty()
    is JSONArray->(0 until value.length()).joinToString("\n"){visibleParts(value.opt(it))}.trim()
    is JSONObject->if(value.optString("type","") in listOf("","text","output_text","summary_text","refusal"))
        visibleParts(value.opt("text")?:value.opt("value")?:value.opt("refusal")) else ""
    else->""
}
