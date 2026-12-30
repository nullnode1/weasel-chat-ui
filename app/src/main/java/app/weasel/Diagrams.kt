package app.weasel

import android.graphics.*
import android.text.TextUtils
import android.view.*
import android.widget.*
import android.content.*
import com.caverock.androidsvg.SVG
import java.util.concurrent.Executors

private val rasterQueue=Executors.newSingleThreadExecutor()

internal fun raster(raw:String):Bitmap{
    val source=svgText(raw)
    require(safeDiagram(source))
    val normalized=if(Regex("""<svg\b[^>]*\sxmlns\s*=""").containsMatchIn(source))source
        else source.replaceFirst("<svg","<svg xmlns=\"http://www.w3.org/2000/svg\"")
    val svg=SVG.getFromString(normalized)
    val ratio=svg.documentAspectRatio.takeIf{it.isFinite() && it>0}?:1.5f
    require(ratio in 0.08f..12f)
    val w=minOf(1440f,1440f*ratio).toInt()
    val h=minOf(1440f,1440f/ratio).toInt()
    val image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
    image.eraseColor(Color.WHITE)
    if(svg.documentViewBox==null && svg.documentWidth>0 && svg.documentHeight>0)
        svg.setDocumentViewBox(0f,0f,svg.documentWidth,svg.documentHeight)
    svg.setDocumentWidth("100%");svg.setDocumentHeight("100%")
    svg.renderToCanvas(Canvas(image))
    return image
}
fun Main.diagram(parent:LinearLayout,source:String){
    val card=column().apply{background=box(dark,16);clipToOutline=true}
    val header=row().apply{pad(8,1)}
    val picture=ImageView(this).apply{
        adjustViewBounds=true;maxHeight=dp(440);scaleType=ImageView.ScaleType.FIT_CENTER
        contentDescription="SVG";setBackgroundColor(Color.WHITE)
    }
    val original=label("",14).apply{
        text=source;typeface=Typeface.MONOSPACE;pad(12,12);setTextIsSelectable(true);visibility=View.GONE
    }
    val toggle=label("SVG",14).apply{pad(10,6)}
    header.place(toggle,0,-2,1f)
    header.place(icon("copy","Kodu kopyala"){
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("SVG",source))
        notice("Kopyalandı")
    },44,44)
    card.place(header);card.place(picture);card.place(original);parent.place(card)
    parent.place(Space(this),-1,10)
    rasterQueue.execute{
        val bitmap=try{raster(source)}catch(_:Exception){null}catch(_:StackOverflowError){null}
        runOnUiThread{
            if(isDestroyed)return@runOnUiThread
            if(bitmap==null){
                picture.visibility=View.GONE
                toggle.text=tr("Görsel okunamadı.")+"  /  "+tr("Kod")
                toggle.tap{original.visibility=if(original.visibility==View.VISIBLE)View.GONE else View.VISIBLE}
            }else{
                picture.setImageBitmap(bitmap)
                toggle.text="SVG   /   "+tr("Kod")
                toggle.tap{
                    val show=original.visibility!=View.VISIBLE
                    original.visibility=if(show)View.VISIBLE else View.GONE
                    picture.visibility=if(show)View.GONE else View.VISIBLE
                    toggle.text=if(show)"SVG   /   "+tr("Önizleme") else "SVG   /   "+tr("Kod")
                }
                picture.tap{
                    panel("SVG"){
                        val full=ImageView(this@diagram).apply{setImageBitmap(bitmap);setBackgroundColor(Color.WHITE)}
                        val width=maxOf(resources.displayMetrics.widthPixels,bitmap.width)
                        val scroll=HorizontalScrollView(this@diagram)
                        scroll.addView(full,width,width*bitmap.height/bitmap.width)
                        place(scroll)
                    }
                }
                if(scroller.scrollY+scroller.height>=body.height-dp(72))bottom()
            }
        }
    }
}
