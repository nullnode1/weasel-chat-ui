package app.weasel

import org.jsoup.Jsoup
import java.net.URL
import java.util.Locale

// Use distinct edition numbers when ranking e.g. numbered games and product lines.
private val numbers=listOf("","i","ii","iii","iv","v","vi","vii","viii","ix","x")
private val edition=Regex("""(?i)\b([a-z]{2,})\s*(10|[1-9])\b""")
fun shortQuery(input:String)=input.replace(Regex("""(?i)^\s*(merhaba|selam|lütfen)\b[, ]*"""),"")
    .replace(Regex("""(?i)\s+(araştır|araştir|arastir|araşt.r|webde ara)[.!? ]*$"""),"").trim().ifBlank{input}
fun alternative(input:String):String {
    val m=edition.find(input)?:return input
    return input.replaceRange(m.range,m.groupValues[1]+" "+numbers[m.groupValues[2].toInt()].uppercase())
}
fun relevant(q:String,hit:Hit):Boolean {
    val m=edition.find(q)?:return true
    val term=m.groupValues[1].lowercase(Locale.ROOT)
    if(term in listOf("in","to","on","ve","the","son","ilk","top","en","bir","for","of","ile","sonuç","yeni"))return true
    val n=m.groupValues[2]
    val roman=numbers[n.toInt()]
    val names=if(term=="gta")"""(?:gta|grand[ _-]+theft[ _-]+auto)""" else Regex.escape(term)
    val wanted=Regex("""(?i)\b$names[ _-]*(?:$n|$roman)\b""")
    val different=Regex("""(?i)\b$names[ _-]*(?:[0-9]+|[ivx]+)\b""")
    val tokens=Regex("""(?i)(?:\b|${Regex.escape(term)})($n|$roman)\b""")
    val title=hit.title+" "+hit.url.substringBefore('?').replace('_',' ')
    if(wanted.containsMatchIn(title))return true
    if(different.containsMatchIn(title))return false
    if(wanted.containsMatchIn(hit.snippet))return true
    if(term=="gta")return false
    if(tokens.containsMatchIn(title))return true
    if(Regex("""(?i)\b${Regex.escape(term)}[ -]*(?:[0-9]+|[ivx]+)\b""").containsMatchIn(title))return false
    return tokens.containsMatchIn(hit.snippet)
}
// Remove transport markers only. Research always quotes the extracted data as untrusted.
fun cleanToolText(raw:String)=raw.lineSequence().filterNot{
    val line=it.trim()
    line.startsWith("[UNTRUSTED WEB CONTENT") || line=="<untrusted>" || line=="</untrusted>"
}.joinToString("\n").trim()

fun unpack(raw:String):List<Hit>{
    val lines=cleanToolText(raw).lines()
    return lines.mapIndexedNotNull{i,line->
        val url=line.trim().takeIf{it.startsWith("URL: ")}?.removePrefix("URL: ")?.trim()?:return@mapIndexedNotNull null
        if(!safeResult(url))return@mapIndexedNotNull null
        val title=lines.getOrNull(i-1)?.trim()?.removePrefix("- ")?.takeUnless{it.startsWith("URL:")}.orEmpty().ifBlank{URL(url).host}
        val snippet=lines.getOrNull(i+1)?.trim().orEmpty().takeUnless{
            it.startsWith("- ") || it.startsWith("URL:") || it.startsWith("(engines:") ||
                lines.getOrNull(i+2)?.trim()?.startsWith("URL:")==true
        }.orEmpty()
        Hit(title.take(220),url,snippet.take(450))
    }.distinctBy{it.url}
}

private val recentTerms=Regex("""(?i)(?<![\p{L}\p{N}])([çc][ıi]kt[ıi] m[ıi]|yayınlandı mı|ertelendi mi|çıkış tarihi|son durum|güncel|bugün|şu an|son dakika|en yeni|son sürüm|fiyatı|latest|released|release date|today|current)(?![\p{L}\p{N}])""")
fun needsWeb(q:String)=(recentTerms.containsMatchIn(q) || newsIntent(q) || Regex("""(?i)\b(araştır|arastir|webde ara|internetten bak|verify online|search the web|recherchiere|recherche en ligne|busca en internet)\b""").containsMatchIn(q)) &&
    !Regex("""(?i)nasılsın|nasilsin|benimle|bana bir|sohbet edelim|how are you|kendimi|hissediyorum""").containsMatchIn(q) &&
    !q.contains("@") && !q.contains("://")
fun releaseQuery(q:String)=Regex("""(?i)[çc][ıi]kt[ıi] m[ıi]|yayınlandı mı|ertelendi mi|çıkış tarihi|released|release date""").containsMatchIn(q)
fun primaryQuery(q:String):String {
    val named=alternative(shortQuery(q)).replace(recentTerms," ").replace("?","").trim()
    return named+if(releaseQuery(q))" official launch release date available now" else " official latest"
}
fun rankWeb(q:String,hits:List<Hit>):List<Hit>{
    val keys=shortQuery(q).lowercase().split(Regex("""[^\p{L}0-9]+""")).filter{it.length>=3}
    return hits.distinctBy{it.url.substringBefore('#').substringBefore("?utm_").trimEnd('/')}
        .distinctBy{it.title.lowercase().replace(Regex("""\W+""")," ")+it.snippet.take(90)}
        .sortedByDescending { h->
            val title=h.title.lowercase()
            val path=runCatching{URL(h.url).path.trim('/')}.getOrDefault("")
            val info=(title+" "+h.snippet).lowercase()
            val detail=if(path.isBlank())-5 else 2
            val match=keys.count{title.contains(it)}
            val official=if(Regex("""official|resmi|resmî|newswire|press release|announcement""").containsMatchIn(info))4 else 0
            val launch=if(releaseQuery(q) && Regex("""now available|released|release date|postponed|delayed|yayınlandı|ertelendi|çıkış""").containsMatchIn(info))5 else 0
            match*3+keys.distinct().count{it in info || it in path.lowercase()}*4+detail+official+launch
        }
}

fun queryKey(q:String)=shortQuery(q).lowercase(Locale.ROOT).replace(Regex("""[^\p{L}\p{N}]+""")," ").trim()
fun webTerms(input:String):List<String>{
    val skip="the and what are this from can you please read summarize page search for about bana sayfa sayfayı oku özetle araştır nedir nasıl ilgili bir için hakkında bilgi verir misin".split(" ").toSet()
    return queryKey(input.replace(Regex("""https?://\S+""")," ")).split(" ").filter{it.length>=3 && it !in skip}.distinct().take(24)
}

fun evidenceExcerpt(q:String,raw:String,sections:Int=3):String{
    val text=raw.replace(Regex("""[ \t]+""")," ").trim()
    if(text.length<=sections*850)return text
    val terms=webTerms(q)
    val chunks=mutableListOf<String>()
    var offset=0
    while(offset<text.length){
        var end=minOf(offset+840,text.length)
        if(end<text.length){
            val pos=text.lastIndexOfAny(charArrayOf('\n','.','!','?','。'),end-1)
            if(pos>offset+460)end=pos+1
            if(text[end-1].isHighSurrogate())end--
        }
        chunks.add(text.substring(offset,end));offset=end
    }
    val scores=chunks.map{chunk->
        val value=chunk.lowercase()
        terms.sumOf{term->if(term in value) 2.0+term.length.coerceAtMost(12)*0.2 else 0.0}+
        if(releaseQuery(q) && Regex("""now available|released|ertelendi|çıkış|piyasaya|yayınlandı|postponed|delayed""").containsMatchIn(value))4.0 else 0.0
    }
    val chosen=mutableSetOf(0)
    val remaining=chunks.indices.toMutableSet().apply{remove(0)}
    while(chosen.size<sections && remaining.isNotEmpty()){
        val next=remaining.maxByOrNull{i->scores[i]+chosen.minOf{k->kotlin.math.abs(k-i)}.toDouble()/chunks.size}!!
        chosen.add(next);remaining.remove(next)
    }
    return buildString{
        var last=-1
        for(i in chosen.sorted()){
            if(i>last+1)append("\n[…]\n")
            append(chunks[i]);last=i
        }
    }
}
fun suppliedUrls(q:String)=Regex("""https://[^\s<>"']+""").findAll(q).map{it.value.trimEnd('.',',',')',']',';','!')}
    .filter{url->runCatching{val u=URL(url);u.userInfo==null && u.host.isNotBlank() && u.port in listOf(-1,443) && !sensitiveQuery(url)}.getOrDefault(false)}
    .distinct().take(4).toList()

fun sensitiveQuery(q:String)=Regex("""(?i)(?:\b(?:password|passphrase|şifre|parola|authorization|api[ _-]?key|access[ _-]?token|secret)\s*[:=]|bearer\s+\S{8,}|\bsk-[a-z0-9_-]{12,}|\b[\w.+-]+@[\w.-]+\.\w+)""").containsMatchIn(q)
