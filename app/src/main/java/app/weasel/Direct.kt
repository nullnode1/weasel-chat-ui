package app.weasel

import org.json.*
import java.text.Normalizer
import java.util.Locale
import java.time.LocalDate
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URL

private fun foldLocation(s:String)=Normalizer.normalize(s.lowercase(Locale.ROOT),Normalizer.Form.NFD)
    .replace(Regex("""\p{M}+"""),"").replace('ı','i').trim()
private val units=mapOf("dolar" to "USD","doları" to "USD","dollar" to "USD","dollars" to "USD","usd" to "USD",
    "euro" to "EUR","avro" to "EUR","eur" to "EUR","sterlin" to "GBP","gbp" to "GBP","pound" to "GBP",
    "lira" to "TRY","tl" to "TRY","try" to "TRY","lirası" to "TRY","yen" to "JPY","jpy" to "JPY",
    "chf" to "CHF","frank" to "CHF","cad" to "CAD","rub" to "RUB","aud" to "AUD","cny" to "CNY","yuan" to "CNY",
    "azn" to "AZN","sar" to "SAR","aed" to "AED","inr" to "INR","sek" to "SEK","nok" to "NOK","dkk" to "DKK")
data class RateQuery(val base:String,val quote:String,val amount:BigDecimal)
fun rateQuery(raw:String):RateQuery?{
    val s=raw.lowercase(Locale.ROOT).replace("i̇","i").replace("₺"," tl ").replace("$"," usd ").replace("€"," eur ").replace("£"," gbp ")
        .replace(Regex("""\b(türk|turkish|abd|amerikan|şu an|bugün|güncel|anlık|lütfen|acaba|please|convert|bana)\b""")," ")
        .replace(Regex("""\s+""")," ").trim().trimEnd('?','!','.')
    val m=Regex("""^(?:(\d{1,12}(?:[.,]\d{1,2})?)\s*)?([\p{L}]+)(?:\s+(?:kuru|kur))?(?:\s*(?:kaç|ne kadar|to|in|/|=|→)\s*([\p{L}]+)?)?(?:\s+(?:kaç|ne kadar|eder|olur|yapar|çevir))?$""").matchEntire(s)?:return null
    val base=units[m.groupValues[2]]?:return null
    val quote=if(m.groupValues[3].isEmpty()){
        if(!s.contains("kaç") && !s.contains("ne kadar") && !s.contains("kur"))return null
        "TRY"
    }else units[m.groupValues[3]]?:return null
    if(base==quote)return null
    return RateQuery(base,quote,BigDecimal(m.groupValues[1].ifEmpty{"1"}.replace(',','.')))
}
fun rateAnswer(q:RateQuery,tr:Boolean,get:(String)->String):String{
    val url="https://api.frankfurter.dev/v2/rate/${q.base}/${q.quote}"
    val j=JSONObject(get(url))
    require(j.getString("base")==q.base && j.getString("quote")==q.quote)
    val date=LocalDate.parse(j.getString("date"))
    val rate=BigDecimal(j.get("rate").toString())
    require(rate.signum()>0 && rate< BigDecimal("1000000000"))
    fun fmt(n:BigDecimal)=n.setScale(6,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().let{if(tr)it.replace('.',',') else it}
    val total=fmt(q.amount.multiply(rate))
    val unit=if(q.amount.compareTo(BigDecimal.ONE)==0)"" else "\n\n1 ${q.base} = ${fmt(rate)} ${q.quote}"
    val label=if(tr)"Referans kuru" else "Reference rate"
    return "**${fmt(q.amount)} ${q.base} = $total ${q.quote}**$unit\n\n$label · $date · [Frankfurter]($url)"
}

data class ForecastQuery(val place:String,val start:Int,val days:Int)
fun forecastQuery(raw:String):ForecastQuery?{
    if(raw.length>110 || raw.any{it in "@:/=\n"})return null
    val q=raw.lowercase(Locale.ROOT).replace("i̇","i").trim()
    if(!Regex("""\b(hava|yağmur|kaç derece|weather|forecast|sıcaklık|rain)\b""").containsMatchIn(q))return null
    if(Regex("""\b(dün|geçen|yesterday|gece|saat|saatlik|hourly|havalimanı|airport|haftaya|pazartesi|salı|perşembe|cuma|cumartesi|pazar)\b""").containsMatchIn(q))return null
    val interval=Regex("""\b([1-7])\s*(?:günlük|gün|days?|day forecast)\b""").find(q)
    val days=interval?.groupValues?.get(1)?.toInt()?:if(Regex("""haftalık|bu hafta|this week""").containsMatchIn(q))7 else 1
    val start=if(q.contains("yarın") || q.contains("tomorrow"))1 else 0
    val name=q.replace(interval?.value?:"\u0000"," ")
        .replace(Regex("""['’](da|de|ta|te|nın|nin|nun|nün|daki|deki|taki|teki)\b"""),"")
        .replace(Regex("""\b(hava|durumu\p{L}*|tahmini\p{L}*|sıcaklık|sıcaklığı|kaç|derece|nasıl|olacak|olur|bugün|bugünkü|yarın|yarınki|şu an|şimdi|anlık|yağmur|yağacak|var|mı|mi|için|haftalık|bu hafta|bana|söyle|göster|bakar|mısın|lütfen|bak|weather|forecast|current|what's|what|the|like|is|how|in|for|today|tomorrow|this week|rain|will|it)\b""")," ")
        .replace(Regex("""[ ,!?.]+""")," ").trim()
    if(name.isNotBlank() && !Regex("""[\p{L}’' -]{2,56}""").matches(name))return null
    if(name.split(' ').size>4)return null
    return ForecastQuery(name,start,minOf(days,7-start))
}

private fun place(query:String,tr:Boolean,get:(String)->String):JSONObject?{
    val lang=if(tr)"tr" else "en"
    val words=query.split(" ")
    val candidates=if(words.size==1)listOf(query) else listOf(query,words.last(),words.first()).distinct()
    for(term in candidates){
        val url="https://geocoding-api.open-meteo.com/v1/search?name="+encode(term)+"&count=10&language=$lang&format=json"
        val rows=JSONObject(get(url)).optJSONArray("results")?:continue
        val matches=(0 until rows.length()).map{rows.getJSONObject(it)}.filter{r->
            val name=foldLocation(r.optString("name"))
            val area=foldLocation(r.optString("admin1")+" "+r.optString("admin2")+" "+r.optString("country")).split(" ")
            name==foldLocation(term) && words.all{foldLocation(it) in name.split(" ")+area} &&
                !r.optString("feature_code").startsWith("AIR")
        }
        if(matches.isNotEmpty())return matches.maxByOrNull{it.optLong("population")}
    }
    return null
}
private fun condition(code:Int,tr:Boolean):String{
    val pair=when(code){
        0->"Açık|Clear";1->"Çoğunlukla açık|Mostly clear";2->"Parçalı bulutlu|Partly cloudy";3->"Kapalı|Overcast"
        45,48->"Sisli|Fog";51,53,55->"Çisenti|Drizzle";56,57,66,67->"Donan yağış|Freezing precipitation"
        61,63,65->"Yağmurlu|Rain";71,73,75,77,85,86->"Karlı|Snow";80,81,82->"Sağanak|Showers"
        95,96,99->"Gök gürültülü fırtına|Thunderstorm";else->"—|—"
    }
    return pair.split('|')[if(tr)0 else 1]
}
fun forecastAnswer(q:ForecastQuery,tr:Boolean,get:(String)->String):String{
    val clarify=if(tr)"Hangi şehir veya ilçe için hava durumuna bakayım?" else "Which city or district should I check?"
    if(q.place.isBlank())return clarify
    val geo=place(q.place,tr,get)?:return if(tr)"Konumu eşleştiremedim. $clarify" else "Location not found. $clarify"
    val lat=geo.getDouble("latitude")
    val lon=geo.getDouble("longitude")
    require(lat in -90.0..90.0 && lon in -180.0..180.0)
    val loc=listOf(geo.getString("name"),geo.optString("admin1").removeSuffix(" İli"),geo.optString("country_code"))
        .filter{it.isNotBlank()}.distinct().joinToString(", ").replace(Regex("""[^\p{L}\p{M} ,.’'-]"""),"")
    val url="https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,apparent_temperature,weather_code,wind_speed_10m&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=7"
    val j=JSONObject(get(url))
    val cur=j.getJSONObject("current")
    val daily=j.getJSONObject("daily")
    fun num(d:Double)=String.format(if(tr)Locale.forLanguageTag("tr") else Locale.US,"%.1f",d)
    val lines=mutableListOf("**$loc**")
    if(q.start==0){
        val at=java.time.LocalDateTime.parse(cur.getString("time")).toString().replace('T',' ')
        lines.add("$at · "+condition(cur.getInt("weather_code"),tr)+" · **"+num(cur.getDouble("temperature_2m"))+" °C**")
        lines.add((if(tr)"Hissedilen " else "Feels like ")+num(cur.getDouble("apparent_temperature"))+" °C · "+(if(tr)"Rüzgâr " else "Wind ")+num(cur.getDouble("wind_speed_10m"))+" km/h")
    }
    for(i in q.start until q.start+q.days){
        val date=LocalDate.parse(daily.getJSONArray("time").getString(i))
        val low=num(daily.getJSONArray("temperature_2m_min").getDouble(i))
        val high=num(daily.getJSONArray("temperature_2m_max").getDouble(i))
        val rain=daily.optJSONArray("precipitation_probability_max")?.optInt(i,-1)?:-1
        val chance=if(rain !in 0..100)"" else if(tr)" · Yağış olasılığı %$rain" else " · Precipitation $rain%"
        lines.add("$date · "+condition(daily.getJSONArray("weather_code").getInt(i),tr)+" · $low / $high °C$chance")
    }
    lines.add("[Open-Meteo](https://open-meteo.com/) · [GeoNames](https://www.geonames.org/)")
    return lines.joinToString("\n\n")
}
fun tavilyHits(raw:String):List<Hit>{
    val rows=JSONObject(raw).getJSONArray("results")
    return (0 until minOf(rows.length(),10)).mapNotNull{i->
        val row=rows.getJSONObject(i)
        val url=row.optString("url")
        val u=runCatching{URL(url)}.getOrNull()?:return@mapNotNull null
        if(u.protocol!="https" || u.host.isBlank() || u.userInfo!=null || u.port !in listOf(-1,443) || url.any{it.isWhitespace()})return@mapNotNull null
        Hit(row.optString("title").take(220),url,row.optString("content").take(550))
    }
}
