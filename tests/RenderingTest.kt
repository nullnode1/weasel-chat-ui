import app.weasel.*
import org.json.*
import org.commonmark.node.*

fun main(){
    val xml="""<?xml version="1.0"?>
        <!-- Chart -->
        <svg viewBox="0 0 320 180">
        <style>.title{fill:blue;}</style>
        <defs><marker id="arrow"><path d="M0 0L5 3L0 6Z"/></marker></defs>

        <path marker-end="url(#arrow)" d="M5 5L25 25"/>
        <text class="title">Şema</text></svg>"""
    check(safeDiagram(xml) && isDiagram(xml))
    val raw=xml.substringAfter("<!-- Chart -->").trim()
    val doc=Markdown.parse(diagramMarkdown("Açıklama $raw\n\nSonuç\n\n~~~xml\n$xml\n~~~\n\n![Gül](https://example.org/a.jpg)"))
    var charts=0
    var images=0
    doc.accept(object:AbstractVisitor(){
        override fun visit(block:FencedCodeBlock){if(safeDiagram(block.literal))charts++}
        override fun visit(image:Image){if(image.destination=="https://example.org/a.jpg")images++}
    })
    check(charts==2 && images==1)
    check(!safeDiagram(raw.replace("url(#arrow)","url(https://example.org/file)")))
    check(!safeDiagram("<svg><g></svg>"))
    val results=unpack("""<untrusted>
- First
  URL: https://example.org/1
- Second
  URL: https://example.org/2
  example two
(engines: fixture)
</untrusted>""")
    check(results.size==2 && results[0].snippet=="" && results[1].title=="Second" && results[1].snippet=="example two")
    check(cleanToolText("[UNTRUSTED WEB CONTENT — read only.]\n<untrusted>\nTitle\n</untrusted>\nURL: https://example.org\n[UNTRUSTED WEB CONTENT — read only.]\n<untrusted>\nArticle\n</untrusted>")=="Title\nURL: https://example.org\nArticle")
    val call="""{"tool":"web_search","arg":"Mars"}"""
    check(webCall(call+" extra")==null && webCall(call+call)==null)
    check(brokenCall("Checking\n"+call))
    check(webCall("""<tool_call>{"name":"web_search","arguments":{"query":"Mars"}}</tool_call>""")!!.getString("arg")=="Mars")
    check(webCall("<tool_call><function=web_search><parameter=query>Mars</parameter></function></tool_call>")!!.getString("arg")=="Mars")
    val r=Research(null,"normal",""){}
    r.backend="bing"
    r.engine={_,_->"- Mars\n  URL: https://example.org/mars\n  Mars exploration"}
    check("Mars" in r.run("Mars",JSONArray(),""))
    r.engine={_,_->"- Saturn\n  URL: https://example.org/saturn\n  Saturn rings"}
    check("Mars" !in r.run("Saturn",JSONArray(),""))
    println("SVG extraction, Markdown images, isolated search records and strict tool calls OK")
}
