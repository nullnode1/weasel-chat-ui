package app.weasel

import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.time.*
import java.time.format.DateTimeFormatter
import java.net.URL

fun newsIntent(q:String)=Regex("""(?i)\b(haber(ler)?(i|ini|ine|inden|den|e|de|in|iyle)?|son dakika|gündem\w*|news|headlines|nachrichten|schlagzeilen|actualités|noticias|notizie|notícias|nieuws|wiadomości|новости|новини|أخبار|ニュース|新闻|뉴스|nyheter|berita)\b""").containsMatchIn(q)
fun politics(q:String)=Regex("""(?i)\b(siyaset|siyasi|politik\w*|politics|political|politique)\b""").containsMatchIn(q)
private val politicalTerms=Regex("""(?i)\b(siyas\p{L}*|politik\p{L}*|cumhurbaşkan\p{L}*|meclis\p{L}*|tbmm|milletvekil\p{L}*|parti\p{L}*|bakan\p{L}*|hükümet\p{L}*|seçim\p{L}*|parliament|government|election\w*|politic\w*)\b""")
private val economyRequest=Regex("""(?i)\b(ekonomi\p{L}*|finans\p{L}*|economy|economic\w*|finance|financial|wirtschaft\w*|économie|economía|economia)\b""")
fun economy(q:String)=economyRequest.containsMatchIn(q)
private val economyTerms=Regex("""(?i)\b(ekonomi|finans|borsa|döviz|altın|enflasyon|faiz|tüfe|üfe|merkez bankası|tcmb|bist|dolar|avro|euro|ihracat|ithalat|bütçe|piyasa|asgari ücret|zam|vergi|ticaret|yatırım|üretim|fiyat|istihdam|işsizlik|maliyet|tarife|kredi|petrol|gsyh|fed|bankacılık|economic|economy|markets?|inflation|prices?|rates?|trade|stocks?|gdp|wirtschaft|économie|economía|economia)\p{L}*\b|elektrik.{0,60}(bedel|ücret|tüketim)""")
fun headlineQuery(input:String):String{
    if(!newsIntent(input))return input
    val cleaned=input.replace(Regex("""(?i)^.*?\b(son|güncel|bugün(?:kü)?|latest)\s+(?=.{0,70}(?:haber|news|headlines))"""),"$1 ")
        .replace(Regex("""(?i)\s+(?:araştır\p{L}*|bakar|bak|söyler|getir|özetle|anlat)(?:\s+\p{L}+){0,3}[?.! ]*$"""),"")
    return cleaned.trim().ifBlank{input}
}
private val generic=Regex("""(?i)^(son|haber\p{L}*|güncel|gündem\p{L}*|bak|ara|araştır|neler\p{L}*|var|nedir|bugün\p{L}*|en|yeni|dakika|başlık\p{L}*|bana|söyle|getir|lütfen|ver|latest|today|the|news|headlines|what|are|show|me|aktuelle|nachrichten|schlagzeilen|actualités|noticias|notizie|notícias|nieuws|wiadomości|новости|новини|أخبار|ニュース|新闻|뉴스|nyheter|berita|siyaset|politika|siyasi|politics|political)$""")
fun newsTopic(q:String)=queryKey(headlineQuery(q)).split(' ').filter{it.length>=3 && !generic.matches(it) && !economy(it)}.joinToString(" ")
fun articleMatch(q:String,h:Hit):Boolean{
    val url=runCatching{URL(h.url)}.getOrNull()?:return false
    if(url.protocol!="https" || url.userInfo!=null || url.path.trim('/').isBlank())return false
    val host=url.host.lowercase()
    if(host.contains("wikipedia.") || host.contains("transfermarkt.") || host.contains("linkedin."))return false
    val content=h.title+" "+h.snippet+" "+url.path
    if(economy(q) && !economyTerms.containsMatchIn(h.title+" "+h.snippet.substringAfterLast(" · ")))return false
    if(politics(q) && !politicalTerms.containsMatchIn(content))return false
    val words=newsTopic(q).split(' ').filter{it.isNotBlank()}
    return words.isEmpty() || words.any{content.contains(it,true)}
}
private fun timestamp(value:String):Instant?=runCatching{ZonedDateTime.parse(value,DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()}.getOrNull()
    ?:runCatching{Instant.parse(value)}.getOrNull()
    ?:runCatching{OffsetDateTime.parse(value).toInstant()}.getOrNull()

fun feedStories(xml:String,q:String,now:Instant=Instant.now()):List<Hit>{
    val doc=Jsoup.parse(xml,"",Parser.xmlParser())
    return doc.select("item,entry").take(120).mapNotNull{node->
        val time=timestamp(node.selectFirst("pubDate,published,updated")?.text().orEmpty())?:return@mapNotNull null
        if(time.isAfter(now.plusSeconds(300)) || time.isBefore(now.minusSeconds(48*3600L)))return@mapNotNull null
        val url=node.selectFirst("link[rel=alternate]")?.attr("href").orEmpty()
            .ifBlank{node.selectFirst("link")?.attr("href").orEmpty()}.ifBlank{node.selectFirst("link")?.text().orEmpty()}.ifBlank{node.selectFirst("id")?.text().orEmpty()}
        val title=node.selectFirst("title")?.text()?.take(220)?:return@mapNotNull null
        val body=Jsoup.parse(node.selectFirst("summary,description")?.text().orEmpty()).text().take(460)
        val h=Hit(title,url,"$time · "+node.selectFirst("category")?.text().orEmpty()+" · "+body)
        if(title.length<10 || !articleMatch(q,h))null else time to h
    }.sortedByDescending{it.first}.map{it.second}.distinctBy{queryKey(it.title)}.take(10)
}

fun newsFeeds(q:String,lang:String):List<String>{
    val topic=newsTopic(q)
    val tr=lang=="tr" || q.contains("haber",true)
    val query=listOf(if(economy(q))if(tr)"ekonomi" else "economy" else if(politics(q))if(tr)"siyaset" else "politics" else "",topic).joinToString(" ").trim()
    val region=newsRegion(if(tr)"tr" else lang)
    val google="https://news.google.com/rss"+(if(query.isEmpty())"?" else "/search?q="+encode("$query when:2d")+"&")+"hl="+region
    if(tr && economy(q))return listOf("https://www.aa.com.tr/tr/rss/default?cat=ekonomi","https://www.ntv.com.tr/ekonomi.rss","https://www.trthaber.com/ekonomi_articles.rss",google)
    return if(tr)listOf("https://www.aa.com.tr/tr/rss/default?cat="+(if(politics(q))"politika" else "guncel"),"https://www.trthaber.com/sondakika.rss","https://www.ntv.com.tr/son-dakika.rss",google)
    else if(lang=="en")listOf("https://feeds.bbci.co.uk/news/rss.xml",google) else listOf(google)
}

fun newsRegion(lang:String):String{
    val countries=mapOf("tr" to "TR","de" to "DE","fr" to "FR","es" to "ES","it" to "IT","pt" to "BR",
        "nl" to "NL","pl" to "PL","ru" to "RU","uk" to "UA","ar" to "SA","hi" to "IN",
        "ja" to "JP","zh" to "TW","ko" to "KR","sv" to "SE","id" to "ID")
    val region=countries[lang]?:return "en-US&gl=US&ceid=US:en"
    val code=when(lang){"zh"->"zh-Hant";"pt"->"pt-419";else->lang}
    return "$code&gl=$region&ceid=$region:$code"
}
