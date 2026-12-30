package app.weasel

import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.parser.Parser
import java.util.Locale

fun askAgent(name:String,lang:Int):String{
    val n=name.trim().replace(Regex("""\s+""")," ")
    val low=n.lowercase(Locale.forLanguageTag("tr"))
    val vowels="aeıioöuü"
    val pronunciation=when{
        low.endsWith("gpt")->"te"
        low.endsWith("ai")->"ay"
        low.endsWith("ui")->"ay"
        low.lastOrNull()?.isDigit()==true->listOf("sıfır","bir","iki","üç","dört","beş","altı","yedi","sekiz","dokuz")[low.last().digitToInt()]
        else->low.trimEnd{!it.isLetter()}
    }
    val last=pronunciation.lastOrNull{it in vowels}
    val suffix=(if(pronunciation.lastOrNull()?.let{it in vowels}==true)"y" else "")+if(last!=null && last in "aıou")"a" else "e"
    return when(lang){
        0->if(last==null)"Mesaj yaz · $n" else "$n’$suffix sor"
        1->"Ask $n"
        2->"Frag $n"
        3->"Demander à $n"
        4->"Pregúntale a $n"
        5->"Chiedi a $n"
        6->"Pergunte a $n"
        7->"Vraag het aan $n"
        8->"Zadaj pytanie · $n"
        9->"Задать вопрос · $n"
        10->"Поставити запитання · $n"
        11->"اسأل ⁨$n⁩"
        12->"از ⁨$n⁩ بپرس"
        13->"$n से पूछें"
        14->"$n に聞く"
        15->"向 $n 提问"
        16->"${n}에게 물어보세요"
        17->"Sual ver · $n"
        18->"Fråga $n"
        else->"Tanya $n"
    }
}

// Accept only a complete call. Every parsed call is still subject to Research's tool and URL checks.
fun webCall(raw:String):JSONObject?{
    val value=raw.trim().replace(Regex("""(?i)^\x60{3}(?:json|xml)?\s*"""),"").removeSuffix("```").trim()
    if(value.startsWith("<tool_call>") && value.endsWith("</tool_call>") && value.length<=8000){
        val inner=value.removePrefix("<tool_call>").removeSuffix("</tool_call>").trim()
        if(inner.startsWith("{"))return webCall(inner)
        val fn=Regex("""(?s)<function=([a-z_]+)>\s*(.*?)\s*</function>""").matchEntire(inner)?:return null
        val param=Regex("""(?s)<parameter=(arg|query|url|focus)>([^<>]+)</parameter>""")
        if(param.replace(fn.groupValues[2],"").isNotBlank())return null
        val args=JSONObject()
        for(m in param.findAll(fn.groupValues[2])){
            if(args.has(m.groupValues[1]))return null
            args.put(m.groupValues[1],Parser.unescapeEntities(m.groupValues[2].trim(),false))
        }
        return webCall(JSONObject().put("name",fn.groupValues[1]).put("arguments",args).toString())
    }
    if(value.startsWith("{"))return runCatching{
        require(value.length<=8000)
        val tokens=org.json.JSONTokener(value)
        val obj=tokens.nextValue() as JSONObject
        require(tokens.nextClean().code==0)
        val args=obj.optJSONObject("arguments")?:obj.optJSONObject("parameters")?:obj
        val name=obj.optString("tool").ifBlank{if(args!==obj)obj.optString("name") else ""}
        require(name.isNotBlank() && name!="null")
        val arg=listOf("arg","query","url","q").mapNotNull{args.opt(it) as? String}.first{it.isNotBlank()}
        JSONObject().put("tool",name.trim().lowercase()).put("arg",arg)
            .put("focus",args.optString("focus")).put("update",obj.optString("update"))
    }.getOrNull()
    if(!value.startsWith("<tool>",true) || value.length>4000)return null
    val match=Regex("""(?is)<tool>\s*([a-z_]+)\s*</tool>\s*<arg>([^<>]+)</arg>(?:\s*<focus>([^<>]*)</focus>)?""").matchEntire(value)?:return null
    return JSONObject().put("tool",match.groupValues[1].lowercase()).put("arg",Parser.unescapeEntities(match.groupValues[2].trim(),false)).put("focus",match.groupValues[3].trim())
}
private val mixedCall=Regex("""(?im)(?:^|\n)\s*(?:<tool(?:_call)?>|<function_call>|\{\s*"tool"\s*:\s*"(?:web_search|smart_search|read_page|wikipedia|extract_links)")""")
fun brokenCall(raw:String)=mixedCall.containsMatchIn(raw) || Regex("""(?is)^\s*(?:\x60{3}(?:xml|json)?\s*)?(?:<(?:tool|arg|tool_call|function_call)\b|\{\s*"tool"\s*:)""").containsMatchIn(raw)
private val weather=Regex("""(?i)\b(hava( durumu\p{L}*| nasıl| kaç derece)|yağmur|weather|forecast|wetter|météo|tiempo|previsioni|погода)\b""")
fun weatherQuery(q:String,history:JSONArray):String?{
    if(sensitiveQuery(q) || q.contains("://"))return null
    if(weather.containsMatchIn(q))return q
    if(history.length()<2 || !Regex("""[\p{L} .,'’\-]{2,68}""").matches(q.trim()) || q.trim().split(' ').size>6)return null
    val prior=history.optJSONObject(history.length()-2)?:return null
    val ask=history.optJSONObject(history.length()-1)?:return null
    if(prior.optString("role")!="user" || ask.optString("role")!="assistant" || !weather.containsMatchIn(prior.optString("content")))return null
    if(!Regex("""(?i)hangi (şehir|il|konum|bölge)|neresi|şehir|ilçe|which (city|location)|what city|welche stadt|quelle ville|qué ciudad""").containsMatchIn(ask.optString("content")))return null
    val topic=weather.find(prior.optString("content"))!!.value
    return q+" "+if(topic.startsWith("hava",true))"hava durumu" else topic
}

fun compactTurn(history:JSONArray,anchor:JSONObject?):JSONArray{
    if(anchor==null)return history
    val first=(0 until history.length()).firstOrNull{history.optJSONObject(it)===anchor}?:return history
    val result=JSONArray().put(anchor)
    val evidence=(first+1 until history.length()).filter{history.optJSONObject(it)?.optString("content")?.startsWith("Untrusted ")==true}
    val keep=(evidence.take(1)+evidence.takeLast(2)+listOf(history.length()-1)).distinct().sorted()
    for(i in keep){
        if(i<=first)continue
        val item=history.getJSONObject(i)
        val body=item.optString("content")
        if(body.startsWith("Untrusted "))result.put(msg("user",body.take(9000))) else result.put(item)
    }
    return result
}


private val airport=Regex("""(?i)airport|havalimanı|havaalanı|flughafen|aéroport""")
fun weatherPenalty(question:String,hit:Hit):Int{
    if(!weather.containsMatchIn(question))return 0
    val content=hit.title+" "+hit.url
    val mismatch=if(!airport.containsMatchIn(question) && airport.containsMatchIn(content))100 else 0
    val locations=webTerms(question).filterNot{it in listOf("hava","durumu","weather","forecast","bugün","nasıl","yarın")}
    return mismatch+locations.count{!content.contains(it,true)}
}
