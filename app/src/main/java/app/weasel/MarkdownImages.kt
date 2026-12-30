package app.weasel

import android.graphics.*
import android.view.*
import android.widget.*
import android.util.LruCache
import java.util.concurrent.Executors

private val downloads=Executors.newFixedThreadPool(2)
private val pictures=object:LruCache<String,Bitmap>(12*1024*1024){
    override fun sizeOf(key:String,value:Bitmap)=value.allocationByteCount
}
private fun Main.downloadPicture(url:String):Bitmap{
    pictures.get(url)?.let{return it}
    val bytes=Original.image(applicationContext,url)
    require(bytes.isNotEmpty())
    val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true;inSampleSize=1}
    BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
    val image=if(bounds.outWidth>0 && bounds.outHeight>0){
        while(maxOf(bounds.outWidth,bounds.outHeight)/bounds.inSampleSize>1440)bounds.inSampleSize*=2
        bounds.inJustDecodeBounds=false
        requireNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds))
    }else{
        require(bytes.size<=160000)
        raster(bytes.decodeToString(throwOnInvalidSequence=true))
    }
    pictures.put(url,image)
    return image
}
fun Main.markdownPicture(parent:LinearLayout,url:String,alt:String,automatic:Boolean){
    if(!safeResult(url) || url.length>2048){
        parent.place(label("",14,fog).apply{text=alt.ifBlank{tr("Görsel okunamadı.")}})
        return
    }
    val host=java.net.URI(url).host
    val card=column().apply{background=box(dark,16);clipToOutline=true}
    val image=ImageView(this).apply{
        adjustViewBounds=true;maxHeight=dp(400);contentDescription=alt;visibility=View.GONE
    }
    val caption=label("",13,fog).apply{
        text=alt.ifBlank{host}+"  ·  "+tr("Görsel yükle");pad(12,10)
    }
    card.place(image);card.place(caption)
    parent.place(card);parent.place(Space(this),-1,8)
    fun load(){
        card.isClickable=false
        caption.text=tr("Dosya okunuyor…")+"  ·  "+host
        downloads.execute{
            val bmp=try{downloadPicture(url)}catch(_:Exception){null}catch(_:StackOverflowError){null}
            runOnUiThread{
                if(isDestroyed)return@runOnUiThread
                if(bmp==null){
                    caption.text=tr("Görsel okunamadı.")+"  ·  "+alt.ifBlank{host}
                    card.tap{load()}
                }else{
                    image.visibility=View.VISIBLE;image.setImageBitmap(bmp)
                    caption.text=listOf(alt,host).filter{it.isNotBlank()}.joinToString("  ·  ")
                    card.tap{
                        panel(host){
                            place(ImageView(this@markdownPicture).apply{adjustViewBounds=true;setImageBitmap(bmp)})
                            choice("copy","Kopyala",url.take(100)){
                                getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("URL",url))
                                notice("Kopyalandı")
                            }
                        }
                    }
                }
            }
        }
    }
    card.tap{load()}
    if(automatic || pictures.get(url)!=null){
        card.addOnAttachStateChangeListener(object:View.OnAttachStateChangeListener{
            override fun onViewAttachedToWindow(v:View){v.removeOnAttachStateChangeListener(this);load()}
            override fun onViewDetachedFromWindow(v:View){}
        })
    }
}
