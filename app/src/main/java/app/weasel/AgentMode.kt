package app.weasel

import org.json.JSONObject

// A saved web-only profile must never inherit the globally configured model.
fun JSONObject?.webOnly() = this?.optBoolean("webOnly", false) == true

fun searchBackend(value:String):String = when(value) {
    "off", "bing", "wiki", "tavily" -> value
    else -> "auto"
}

fun JSONObject.configureAgent(web:Boolean, provider:String, model:String) {
    put("webOnly", web)
    put("provider", if(web) "" else provider)
    put("model", if(web) "" else model.trim())
    put("search", searchBackend(optString("search")))
    if(web) {
        if(optString("search")=="off") put("search","auto")
        put("automation",false)
    }
}

fun JSONObject?.modeForAgent(requested:String):String = when {
    webOnly() && requested!="deep" -> "normal"
    this?.optString("search")=="off" && requested in setOf("normal","deep") -> "chat"
    else -> requested
}
