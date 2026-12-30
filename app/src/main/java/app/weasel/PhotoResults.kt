package app.weasel

import org.json.JSONObject
import java.net.URI

private val photoWords=Regex("""(?i)\b(?:resimli|fotoğraflı|fotografli|görsellerle|gorsellerle|fotoğraflarla|with photos|with pictures|(?:ger[çc]ek\s+)?(?:resim|foto[ğg]raf|g[oö]rsel)(?:ler|leri|le|lerle|ini)?(?=\s+(?:anlat|arat|ara|bul|g[oö]ster|koy|ekle)|$))\b""")
private val reference=Regex("""(?i)^(?:az [oö]nceki (?:dedi[ğg]im|konu)|bir [oö]nceki|[oö]nceki konu|deminki|ayn[ıi] konu)[.!? ]*$""")
private fun subject(s:String)=s.replace(photoWords," ").replace(Regex("""(?i)\b(?:bana|lütfen|olarak|anlat|açıkla|göster|özetle|explain|show|me|int(?:ernet)?['’]?\s*(?:ten|den)|arat|ara|bul|ekle|koy|ger[çc]ek|bunu|onu|bir de)\b""")," ")
    .replace(Regex("""\s+""")," ").trim(' ','.','?','!').replace(Regex("""(?i)olaylar[ıi]n[ıi]$"""),"olayları")
    .replace(Regex("""(?i)pisago[rm] teor[ie]mi(?:ni)?"""),"Pisagor teoremi")
private fun safeSubject(s:String)=s.length in 3..120 && !sensitiveQuery(s) && "://" !in s && "↳" !in s && '\n' !in s && !Regex("""\d{7,}""").containsMatchIn(s)
fun photoTopic(question:String,history:org.json.JSONArray=org.json.JSONArray()):String?{
    if(!safeSubject(question))return null
    var requested=photoWords.containsMatchIn(question)
    if(!requested && !reference.matches(question))return null
    if(requested)subject(question).takeIf(::safeSubject)?.let{return it}
    for(i in history.length()-1 downTo 0){
        val item=history.getJSONObject(i)
        if(item.optString("role")!="user")continue
        val prior=item.optString("content")
        if(!safeSubject(prior))return null
        if(reference.matches(prior))continue
        if(!requested && !photoWords.containsMatchIn(prior))return null
        requested=true
        val term=subject(prior)
        if(term.isNotEmpty()){
            if(!photoWords.containsMatchIn(prior) && !Regex("""(?i)\b(anlat|açıkla|araştır|nedir|göster)\b""").containsMatchIn(prior))return null
            return term.takeIf(::safeSubject)
        }
    }
    return null
}
fun anchoredQuestion(q:String,history:org.json.JSONArray):String{
    if(!reference.matches(q) && !photoWords.containsMatchIn(q))return q
    val text=(0 until history.length()).mapNotNull{history.optJSONObject(it)}
        .filter{it.optString("role")=="user"}.takeLast(3).map{it.optString("content").take(320)}
    if(text.isEmpty())return q
    return q+"\nEarlier user messages for context only, oldest first: "+org.json.JSONArray(text)
}
fun photoResults(json:String):List<String>{
    val pages=JSONObject(json).optJSONObject("query")?.optJSONArray("pages")?:return emptyList()
    return (0 until pages.length()).mapNotNull{i->
        runCatching{
            val page=pages.getJSONObject(i)
            val data=page.getJSONArray("imageinfo").getJSONObject(0)
            val image=data.getString("thumburl")
            val link=data.getString("descriptionurl")
            require(safeResult(image) && URI(image).host=="upload.wikimedia.org")
            require(safeResult(link) && URI(link).host=="commons.wikimedia.org")
            require(data.getString("mime") in setOf("image/jpeg","image/png","image/webp"))
            val caption=page.getString("title").removePrefix("File:").substringBeforeLast('.').replace(Regex("""[^\p{L}\p{N} ._-]""")," ").take(96)
            "![$caption](<$image>)\n\n[Wikimedia Commons](<$link>)"
        }.getOrNull()
    }.distinct().take(2)
}
