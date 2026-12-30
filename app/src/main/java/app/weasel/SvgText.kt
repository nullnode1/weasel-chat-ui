package app.weasel

import org.jsoup.parser.Parser

private val xmlStart=Regex("""(?is)^<\?xml\s[^?]*\?>\s*""")
private val comment=Regex("""(?s)<!--.*?-->""")
private val root=Regex("""(?i)<svg(?:\s|>)""")
private val endSvg=Regex("""(?i)</svg\s*>""")
private val fence=Regex("""^\s*(`{3,}|~{3,})(.*)$""")

fun svgText(raw:String):String{
    if(raw.length>200000)return raw
    var v=raw.trim().trimStart('\uFEFF')
    if(v.startsWith("&lt;svg",true))v=Parser.unescapeEntities(v,false)
    return v.replace(xmlStart,"").replace(comment,"").trim()
}
fun isDiagram(raw:String)=root.find(svgText(raw))?.range?.first==0

// Isolate raw SVG before CommonMark splits it at blank lines or treats it as inline HTML.
fun diagramMarkdown(raw:String):String{
    if(!raw.contains("<svg",true) && !raw.contains("&lt;svg",true))return raw
    val result=StringBuilder()
    val prose=StringBuilder()
    fun flush(){
        val s=prose.toString()
        prose.clear()
        var at=0
        while(at<s.length){
            val start=root.find(s,at)?.range?.first?:break
            val end=endSvg.find(s,start)?.range?.last?.plus(1)?:break
            val prefix=s.substring(at,start)
            if(prefix.substringAfterLast('\n').count{it=='`'}%2==1){
                result.append(s.substring(at,end));at=end;continue
            }
            result.append(prefix.replace(Regex("""(?is)<\?xml\s[^?]*\?>\s*$"""),""))
            result.append("\n\n~~~~svg\n").append(s.substring(start,end)).append("\n~~~~\n\n")
            at=end
        }
        result.append(s.substring(at))
    }
    var open=""
    for(line in raw.lineSequence()){
        val match=fence.matchEntire(line)
        if(open.isNotEmpty()){
            result.appendLine(line)
            if(match!=null && match.groupValues[1].startsWith(open) && match.groupValues[2].isBlank())open=""
        }else if(match!=null){
            flush();open=match.groupValues[1];result.appendLine(line)
        }else prose.appendLine(line)
    }
    flush()
    return result.toString()
}

fun safeDiagram(source:String):Boolean{
    val s=svgText(source)
    if(s.length !in 10..160000 || !s.startsWith("<svg",true))return false
    if(Regex("""(?i)<!|<\?|\bhref\s*=|\bon\w+\s*=|@import|javascript:|data:|url\s*\(\s*(?!#[\w.-]+\s*\))""").containsMatchIn(s))return false
    val allowed=setOf("svg","g","path","line","rect","circle","ellipse","polyline","polygon","text","tspan","title","desc","defs","lineargradient","radialgradient","stop","style","marker","clippath")
    val stack=mutableListOf<String>()
    var count=0
    for(m in Regex("""<(/?)([\w:.-]+)\b[^>]*>""").findAll(s)){
        val tag=m.groupValues[2].lowercase()
        if(++count>1200 || tag !in allowed)return false
        if(m.groupValues[1]=="/"){
            if(stack.removeLastOrNull()!=tag)return false
        }else{
            if(stack.isEmpty() && (count!=1 || tag!="svg"))return false
            if(!m.value.endsWith("/>"))stack.add(tag)
            if(stack.size>24)return false
        }
    }
    return count>0 && stack.isEmpty()
}
