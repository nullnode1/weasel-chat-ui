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

data class Attachment(val name:String,val text:String="",val jpeg:String="")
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
    }?.take(120)?:"Ek"
    val type=contentResolver.getType(uri).orEmpty()
    val ext=title.substringAfterLast('.',"").lowercase()
    val bytes=contentResolver.openInputStream(uri)!!.use{it.bounded(10*1024*1024)}
    if(type.startsWith("image/") || ext in listOf("jpg","jpeg","png","webp")){
        val o=BitmapFactory.Options().apply{inJustDecodeBounds=true;inSampleSize=1}
        BitmapFactory.decodeByteArray(bytes,0,bytes.size,o)
        require(o.outWidth>0 && o.outHeight>0)
        while(maxOf(o.outWidth,o.outHeight)/o.inSampleSize>1500)o.inSampleSize*=2
        o.inJustDecodeBounds=false
        val bmp=BitmapFactory.decodeByteArray(bytes,0,bytes.size,o)?:error("Görsel okunamadı.")
        val out=ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG,83,out);bmp.recycle()
        return Attachment(title,jpeg=Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP))
    }
    val text=when {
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
