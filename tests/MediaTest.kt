import app.weasel.*
import org.json.*
import java.net.InetSocketAddress
import com.sun.net.httpserver.HttpServer
import java.util.zip.*
import java.io.ByteArrayOutputStream

fun main(){
    check(rasterFile("foto.heic","application/octet-stream"))
    check(!rasterFile("diagram.svg","image/svg+xml"))
    val big=ByteArray(12*1024*1024+17){it.toByte()}
    val stored=ByteArrayOutputStream()
    check(storeBlocks(big.inputStream(),java.io.DataOutputStream(stored)){it}==big.size.toLong())
    check(BlockInput(stored.toByteArray().inputStream()){it}.use{it.readBytes()}.contentEquals(big))
    val zip=ByteArrayOutputStream()
    ZipOutputStream(zip).use{out->
        fun entry(path:String,bytes:ByteArray){
            out.putNextEntry(ZipEntry(path));out.write(bytes);out.closeEntry()
        }
        entry("src/merhaba.txt","Türkçe".toByteArray())
        entry("res/img.png",byteArrayOf(0,65,66,67))
        entry("large.txt","abc".repeat(80000).toByteArray())
    }
    val raw=archiveText(zip.toByteArray())
    check("src/merhaba.txt" in raw && "Türkçe" in raw && "res/img.png" in raw && "ABC" !in raw && raw.length<60000)
    check(runCatching{archiveText(byteArrayOf(3,4,5))}.isFailure)
    check(safeDiagram("""<svg viewBox="0 0 100 60"><rect x="0" width="40" height="20"/><text>Başlık</text></svg>"""))
    for(bad in listOf("<script/>","<foreignObject/>","<image href='https://example.org'/>","<use/>","<g onload='x'/>","<!DOCTYPE data>","<path fill='url(https://example.org)'/>"))
        check(!safeDiagram("<svg>$bad</svg>"))
    println("ZIP bounds, text extraction and SVG policy OK")
    val http=HttpServer.create(InetSocketAddress("127.0.0.1",0),0)
    val received=java.util.concurrent.LinkedBlockingQueue<JSONObject>()
    http.createContext("/"){ex->
        val body=JSONObject(ex.requestBody.bufferedReader().readText())
        received.add(body)
        val response=if(ex.requestURI.path=="/messages")"""{"content":[{"text":"ok"}]}""" else """{"choices":[{"message":{"content":"ok"}}]}"""
        val bytes=response.toByteArray()
        ex.sendResponseHeaders(200,bytes.size.toLong());ex.responseBody.use{it.write(bytes)}
    }
    http.start()
    try{
        for(claude in listOf(true,false)){
            val agent=Research(Model("http://127.0.0.1:"+http.address.port,"test","",claude),"simple",""){}
            check(agent.run("Compare",JSONArray(),"","#2 doc.txt: sample","QUJD",moreImages=listOf("REVG"))=="ok")
            val messages=received.remove().getJSONArray("messages")
            val blocks=messages.getJSONObject(messages.length()-1).getJSONArray("content")
            check(blocks.length()==3)
            for((i,expected) in listOf("QUJD","REVG").withIndex()){
                val b=blocks.getJSONObject(i)
                if(claude)check(b.getJSONObject("source").getString("data")==expected)
                else check(b.getJSONObject("image_url").getString("url").endsWith(expected))
            }
            check("doc.txt: sample" in blocks.getJSONObject(2).getString("text"))
            val up=PhotoUpload{key,out->out.write(key.toByteArray())}
            agent.upload=up
            val photos=(0..17).map{up.token("image-"+it)}
            check(agent.run("Çoklu görsel",JSONArray(),"",jpeg=photos.first(),moreImages=photos.drop(1))=="ok")
            val parts=received.remove().getJSONArray("messages").let{it.getJSONObject(it.length()-1).getJSONArray("content")}
            check(parts.length()==19)
            for(i in 0..17){
                val block=parts.getJSONObject(i)
                val data=if(claude)block.getJSONObject("source").getString("data") else block.getJSONObject("image_url").getString("url").substringAfter(",")
                check(java.util.Base64.getDecoder().decode(data).decodeToString()=="image-"+i)
            }
        }
    }finally{http.stop(0)}
    println("12 MiB+ block roundtrip and 18 streamed images in order on both mock APIs")
}
