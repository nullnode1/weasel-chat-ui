package app.weasel

import android.content.Context
import android.graphics.*
import android.net.Uri
import java.io.*
import java.security.MessageDigest

fun rasterFile(name:String,mime:String):Boolean{
    val ext=name.substringAfterLast('.',"").lowercase()
    val type=mime.substringBefore(';').lowercase()
    return ext!="svg" && type!="image/svg+xml" && (type.startsWith("image/") ||
        ext in setOf("jpg","jpeg","png","webp","heic","heif","avif","bmp","gif","jpe","jfif"))
}

// Length-framed encrypted blocks keep memory independent of the original file size.
private const val BLOCK=512*1024
fun storeBlocks(input:InputStream,out:DataOutputStream,encrypt:(ByteArray)->ByteArray):Long{
    val buffer=ByteArray(BLOCK)
    var size=0L
    while(true){
        var used=0
        while(used<BLOCK){
            val n=input.read(buffer,used,BLOCK-used)
            if(n<0)break
            used+=n
        }
        if(used==0)break
        val data=encrypt(if(used==BLOCK)buffer else buffer.copyOf(used))
        out.writeInt(data.size);out.write(data)
        size+=used
    }
    out.writeInt(0)
    return size
}
class BlockInput(input:InputStream,private val decrypt:(ByteArray)->ByteArray):InputStream(){
    private val source=DataInputStream(input)
    private var current=ByteArrayInputStream(byteArrayOf())
    private var done=false
    private fun ready():Boolean{
        if(done)return false
        if(current.available()>0)return true
        val n=source.readInt()
        if(n==0){done=true;return false}
        require(n in 1..BLOCK+128)
        val bytes=ByteArray(n)
        source.readFully(bytes)
        current=ByteArrayInputStream(decrypt(bytes))
        return true
    }
    override fun read()=if(ready())current.read() else -1
    override fun read(b:ByteArray,off:Int,len:Int)=if(len==0)0 else if(ready())current.read(b,off,len) else -1
    override fun close()=source.close()
}
fun Context.photoInput(k:String):InputStream{
    val image=local(k,".image")
    return if(image.exists())BlockInput(image.inputStream().buffered(),Vault::decrypt)
    else Vault.decrypt(local(k).readBytes()).inputStream()
}
private fun decodePhoto(open:()->InputStream,thumb:Boolean):Bitmap{
    val o=BitmapFactory.Options().apply{inJustDecodeBounds=true;inSampleSize=1}
    open().use{BitmapFactory.decodeStream(it,null,o)}
    require(o.outWidth>0 && o.outHeight>0){"Görsel okunamadı."}
    val runtime=Runtime.getRuntime()
    val budget=if(thumb)400000L else (runtime.maxMemory()-runtime.totalMemory()+runtime.freeMemory()).coerceAtLeast(0)/4
    while(o.inSampleSize<1.shl(29) && (o.outWidth/o.inSampleSize).toLong()*(o.outHeight/o.inSampleSize)>budget/4)o.inSampleSize*=2
    o.inJustDecodeBounds=false
    val rotation=runCatching{open().use{android.media.ExifInterface(it).getAttributeInt("Orientation",1)}}.getOrDefault(1)
    val bmp=open().use{BitmapFactory.decodeStream(it,null,o)}?:error("Görsel okunamadı.")
    val matrix=Matrix().apply{
        when(rotation){
            2->setScale(-1f,1f)
            3->setRotate(180f)
            4->setScale(1f,-1f)
            5,6->setRotate(90f)
            7,8->setRotate(-90f)
        }
        if(rotation==5 || rotation==7)postScale(-1f,1f)
    }
    val fixed=Bitmap.createBitmap(bmp,0,0,bmp.width,bmp.height,matrix,true)
    if(fixed!==bmp)bmp.recycle()
    return fixed
}
fun Context.photoBitmap(k:String)=decodePhoto({photoInput(k)},false)
fun Context.sendPhoto(k:String,out:OutputStream){
    val bitmap=photoBitmap(k)
    try{check(bitmap.compress(Bitmap.CompressFormat.JPEG,94,out))}finally{bitmap.recycle()}
}
@Synchronized fun Context.importPhoto(uri:Uri,title:String,type:String):Attachment{
    val tmp=File.createTempFile("weasel",".part",cacheDir)
    try{
        val hash=MessageDigest.getInstance("SHA-256").apply{update(title.toByteArray());update(0.toByte())}
        val size=java.security.DigestInputStream(contentResolver.openInputStream(uri)!!,hash).use{input->
            DataOutputStream(tmp.outputStream().buffered()).use{storeBlocks(input,it,Vault::encrypt)}
        }
        val key=hash.digest().joinToString(""){"%02x".format(it)}
        val item=Attachment(title,photo=true,key=key,bytes=size,mime=type)
        val thumb=decodePhoto({BlockInput(tmp.inputStream().buffered(),Vault::decrypt)},true)
        val out=ByteArrayOutputStream()
        try{check(thumb.compress(Bitmap.CompressFormat.JPEG,85,out))}finally{thumb.recycle()}
        val meta=locked(item.summary().toString())
        local(key,".thumb").putPrivate(out.toByteArray())
        check(tmp.renameTo(local(key,".image")))
        catalog.edit().putString(key,meta).apply()
        local(key).delete()
        return item
    }finally{tmp.delete()}
}
