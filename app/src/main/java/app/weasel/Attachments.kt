package app.weasel

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.graphics.*
import android.util.Base64
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.*
import java.util.zip.ZipInputStream

data class Attachment(val name:String,val text:String="",val photo:Boolean=false,val key:String="",val bytes:Long=0,val mime:String="")
fun InputStream.bounded(limit:Int):ByteArray {
    val out=ByteArrayOutputStream()
    val b=ByteArray(8192)
    while(true) {
        val n=read(b)
        if(n<0)break
        require(out.size()+n<=limit){"Dosya sınırı aşıldı."}
        out.write(b,0,n)
    }
    return out.toByteArray()
}
fun Context.attachment(uri:Uri):Attachment {
    require(uri.scheme=="content")
    val title=contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use {
        if(it.moveToFirst())it.getString(0) else null
    }?.replace(Regex("[\\p{Cntrl}/]"),"_")?.take(120)?:"Ek"
    val type=contentResolver.getType(uri).orEmpty()
    if(rasterFile(title,type))return importPhoto(uri,title,type)
    val bytes=contentResolver.openInputStream(uri)!!.use{it.bounded(10*1024*1024)}
    val key=java.security.MessageDigest.getInstance("SHA-256").run {
        update(title.toByteArray());update(0.toByte())
        digest(bytes).joinToString(""){"%02x".format(it)}
    }
    val item=decodeAttachment(title,type,bytes).copy(key=key,bytes=bytes.size.toLong(),mime=type)
    saveLocal(item,bytes)
    return item
}
fun Context.decodeAttachment(title:String,type:String,bytes:ByteArray):Attachment {
    val ext=title.substringAfterLast('.',"").lowercase()
    if(ext=="svg" || type=="image/svg+xml") {
        require(bytes.size<=180000)
        return Attachment(title,bytes.decodeToString(throwOnInvalidSequence=true))
    }
    val text=when {
        ext=="zip" || type=="application/zip" -> archiveText(bytes)
        ext=="pdf" || type=="application/pdf"->{
            PDFBoxResourceLoader.init(applicationContext)
            PDDocument.load(bytes).use {doc->
                require(doc.numberOfPages<=50){"En fazla 50 sayfalık PDF seç."}
                PDFTextStripper().getText(doc)
            }
        }
        ext=="docx"->ZipInputStream(bytes.inputStream()).use{zip->
            var budget=8000000; while((zip.nextEntry?:error("DOCX okunamadı.")).name!="word/document.xml"){budget-=zip.bounded(budget).size;zip.closeEntry()}
            org.jsoup.Jsoup.parse(String(zip.bounded(4000000)), "", org.jsoup.parser.Parser.xmlParser()).getElementsByTag("w:p").joinToString("\n"){it.text()}
        }
        else->{
            require(bytes.size<2000000 && !bytes.contains(0.toByte())){"Metin, kod, DOCX, PDF veya görsel seç."}
            bytes.decodeToString(throwOnInvalidSequence=true)
        }
    }.trim()
    require(text.isNotBlank()){"Metin bulunamadı. Taranmış PDF için görsel ekle."}
    require(text.length<=60000){"Belge 60.000 karakterden uzun. Bir bölümünü seç."}
    return Attachment(title,text)
}

const val MAX_DOCUMENTS=6
fun archiveText(bytes:ByteArray):String {
    // Never unpack paths on disk. Read a bounded list and UTF-8 excerpts only.
    val names=StringBuilder()
    val parts=StringBuilder()
    var count=0
    var remaining=12*1024*1024
    ZipInputStream(bytes.inputStream()).use { zip ->
        while(true){
            val e=zip.nextEntry?:break
            if(++count>250){names.appendLine("… [entry limit]");break}
            val name=e.name.replace(Regex("[\\p{Cntrl}]"),"_").take(160)
            val data=try{zip.bounded(remaining)}catch(_:IllegalArgumentException){
                names.appendLine("… [uncompressed size limit]");break
            }
            remaining-=data.size
            if(e.isDirectory)continue
            if(names.length<12000)names.appendLine("$name (${data.size} B)")
            if(parts.length>=44000 || data.isEmpty() || data.contains(0.toByte()))continue
            val body=runCatching{data.decodeToString(throwOnInvalidSequence=true)}.getOrNull()?:continue
            val room=minOf(12000,44000-parts.length)
            parts.appendLine("\n--- $name ---").appendLine(body.take(room))
            if(body.length>room)parts.appendLine("[…]")
        }
    }
    require(count>0)
    return "ZIP · File list and UTF-8 excerpts only (limited)\n$names\n$parts".take(60000)
}
