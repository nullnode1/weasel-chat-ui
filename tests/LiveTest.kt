import app.weasel.*
import org.json.*
import java.io.File

fun main(){
    val fx="""{"date":"2026-01-13","base":"USD","quote":"TRY","rate":43.5}"""
    val geo="""{"results":[{"name":"Konak","admin1":"İzmir","latitude":38.41,"longitude":27.1,"country_code":"TR"}]}"""
    val data="""{"current":{"time":"2026-01-13T10:00","temperature_2m":13.2,"apparent_temperature":12.3,"weather_code":0,"wind_speed_10m":12},"daily":{"time":["2026-01-13","2026-01-14"],"temperature_2m_min":[1,4],"temperature_2m_max":[20,23],"weather_code":[0,95],"precipitation_probability_max":[5,90]}}"""
    val r=Research(Model("http://127.0.0.1:1","offline","",false),"chat",""){}
    var calls=0
    var spoken=0
    r.beforeWeb={spoken++}
    r.directLoader={url->calls++;when{
        url=="https://api.frankfurter.dev/v2/rate/USD/TRY"->fx
        url.contains("geocoding-api") ->geo
        url.contains("api.open-meteo.com")->data
        else->error(url)
    }}
    check("43,5 TRY" in r.run("Dolar kaç TL?",JSONArray(),""))
    check(calls==1 && spoken==1)
    check("4350 TRY" in r.run("100 dolar kaç Türk lirası eder?",JSONArray(),""))
    check(rateQuery("Euro kaç TL?")?.base=="EUR")
    check(rateQuery("USD/TRY")?.quote=="TRY")
    check(rateQuery("dolar neden yükseldi?")==null && rateQuery("dolar yarın kaç tl")==null)
    check(rateQuery("50 TL kaç dolar")?.quote=="USD")
    check(rateQuery("1,5 euro kaç tl")?.amount.toString()=="1.5")
    check("13,2" in r.run("İzmir Konak'ta hava nasıl?",JSONArray(),""))
    check("90" in r.run("Konak yarın hava durumu",JSONArray(),""))
    val prev=JSONArray().put(msg("user","Hava durumu nasıl?")).put(msg("assistant","Hangi şehir veya ilçe?"))
    check("Konak" in r.run("İzmir Konak",prev,""))
    val prior=calls
    check("Hangi şehir" in r.run("Hava durumu nasıl?",JSONArray(),""))
    r.backend="off"
    val noWeb=Research(null,"chat",""){}
    noWeb.backend="off";noWeb.directLoader=r.directLoader
    check(runCatching{noWeb.run("Dolar kaç TL?",JSONArray(),"")}.isFailure && calls==prior)
    check(tavilyHits("""{"results":[{"title":"sample","url":"https://example.com/story","content":"first"},{"url":"http://example.net"}]}""").single().snippet=="first")
    println("Rates, weather, follow-up, voice, web-off and Tavily parsing OK")
}
