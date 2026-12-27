package app.weasel

import java.net.URI

// Purely syntactic check for rendered results. The fetcher also checks resolved IPs.
fun safeResult(url:String):Boolean = runCatching {
    val uri=URI(url)
    val host=uri.host?.lowercase()?.trimEnd('.')?:return false
    uri.scheme=="https" && uri.rawUserInfo==null && uri.port in listOf(-1,443) &&
        host.contains('.') && host.last().isLetter() && !host.startsWith("[") &&
        host.substringAfterLast('.') !in setOf("localhost","local","internal","lan","home","onion") &&
        !host.endsWith(".home.arpa") && !host.matches(Regex("""(?i)(?:0x[a-f0-9]+|[0-9]+)(?:\.(?:0x[a-f0-9]+|[0-9]+))*"""))
}.getOrDefault(false)

fun focusQuery(q:String,hits:List<Hit>):String?{
    if(hits.isEmpty() || q.any{it in ":@/\"" } || releaseQuery(q) || newsIntent(q))return null
    val keys=webTerms(q).filterNot{it in setOf("docs","documentation","today","latest","official")}
    if(keys.size !in 2..6)return null
    val all=hits.joinToString(" "){it.title+" "+it.snippet+" "+it.url.substringBefore('?')}.lowercase()
    val missing=keys.filterNot{it in all}
    if(missing.isEmpty() || missing.size==keys.size)return null
    return missing.joinToString(" "){"\"$it\""}+" "+(keys-missing.toSet()).joinToString(" ")
}
