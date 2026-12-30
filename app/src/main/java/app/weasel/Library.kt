package app.weasel

import android.content.*
import android.graphics.*
import android.util.Base64
import android.view.*
import android.widget.*
import android.text.TextUtils
import org.json.*
import java.io.File
import java.util.concurrent.Executors
import kotlin.concurrent.thread

internal val Context.catalog get()=getSharedPreferences("attachment_index",0)
private val previews=Executors.newSingleThreadExecutor()
internal fun Context.local(key:String,suffix:String=""):File {
    require(key.matches(Regex("[0-9a-f]{64}")))
    return File(File(filesDir,"attachments").apply{mkdirs()},key+suffix)
}
internal fun File.putPrivate(bytes:ByteArray){
    val tmp=File(parentFile,name+".new")
    try{tmp.writeBytes(Vault.encrypt(bytes));check(tmp.renameTo(this))}finally{tmp.delete()}
}
fun Attachment.summary()=JSONObject().put("name",name).put("key",key).put("size",bytes)
    .put("mime",mime).put("photo",photo).put("time",System.currentTimeMillis())
@Synchronized fun Context.saveLocal(a:Attachment,data:ByteArray){
    val meta=locked(a.summary().toString())
    local(a.key).putPrivate(data)
    catalog.edit().putString(a.key,meta).apply()
}
private fun Context.readLocal(m:JSONObject):Attachment{
    val k=m.getString("key")
    if(m.optBoolean("photo")){
        check(local(k,".image").exists() || local(k).exists())
        return Attachment(m.getString("name"),photo=true,key=k,bytes=m.getLong("size"),mime=m.getString("mime"))
    }
    val data=Vault.decrypt(local(k).readBytes())
    return decodeAttachment(m.getString("name"),m.getString("mime"),data)
        .copy(key=k,bytes=data.size.toLong(),mime=m.getString("mime"))
}
fun Main.loadFiles(data:Intent){
    val uris=linkedSetOf<android.net.Uri>()
    data.data?.let{uris.add(it)}
    data.clipData?.let{clip->for(i in 0 until clip.itemCount)clip.getItemAt(i).uri?.let{uris.add(it)}}
    collectFiles(uris.map{uri->{applicationContext.attachment(uri)}})
}
private fun Main.collectFiles(readers:List<()->Attachment>){
    if(loading || job!=null)return
    if(currentAgent().webOnly())return notice("Dosya göndermek için bir model bağla.")

    val target=turn
    loading=true;refresh()
    thread{
        val results=readers.map{runCatching(it)}
        runOnUiThread{
            if(isDestroyed)return@runOnUiThread
            loading=false
            if(target==turn){
                val keys=pending.mapTo(hashSetOf()){it.key}
                var docs=pending.count{!it.photo}
                results.forEach{r->r.onSuccess{a->if(keys.add(a.key) && (a.photo || ++docs<=MAX_DOCUMENTS))pending.add(a)}}
                if(docs>MAX_DOCUMENTS)notice(tr("Dosya sınırı aşıldı.")+" · "+MAX_DOCUMENTS)
                results.firstOrNull{it.isFailure}?.let{
                    val why=it.exceptionOrNull()?.message
                    val safe=if(why!=null && why in listOf("Dosya sınırı aşıldı.","Görsel okunamadı.","En fazla 50 sayfalık PDF seç.","Belge 60.000 karakterden uzun. Bir bölümünü seç.","Metin bulunamadı. Taranmış PDF için görsel ekle.","Metin, kod, DOCX, PDF veya görsel seç."))why else "İşlem gerçekleştirilemedi."
                    notice("${results.count{it.isSuccess}} / ${results.size} · "+tr(safe))
                }
                input.requestFocus()
            }
            refresh()
        }
    }
}
fun Main.messageFiles(items:JSONArray):View {
    val grid=column().apply{gravity=Gravity.END}
    val width=if(items.length()==1)1 else 2
    for(group in (0 until items.length()).chunked(width)){
        val line=row().apply{gravity=Gravity.TOP or Gravity.END}
        for(i in group){
            val m=items.getJSONObject(i)
            val tile=column().apply{background=box(tone(0xff222222.toInt()),16);pad(6,6)}
            val key=m.getString("key")
            val available=catalog.contains(key)
            val photo=m.optBoolean("photo") && available
            if(photo){
                val thumb=ImageView(this).apply{
                    background=box(paper,12);clipToOutline=true
                    scaleType=ImageView.ScaleType.CENTER_CROP
                    contentDescription=m.getString("name")
                }
                tile.place(thumb,-1,if(width==1)192 else 122)
                loadThumb(key,thumb)
            }
            val name=m.getString("name")
            tile.place(label("",14).apply{
                text="#${i+1}  $name";pad(5,5);setSingleLine();ellipsize=TextUtils.TruncateAt.MIDDLE
            })
            tile.place(label("",12,fog).apply{
                text=if(!available)tr("Dosya silindi.") else name.substringAfterLast('.',"").uppercase().take(8)+" · "+
                    android.text.format.Formatter.formatShortFileSize(context,m.getLong("size"))
                pad(5,2)
            })
            if(available)tile.tap{previewLocal(m)}
            line.place(tile,0,-2,1f)
        }
        if(group.size<width)line.addView(Space(this),0,LinearLayout.LayoutParams(0,1,1f))
        grid.place(line);grid.place(Space(this),-1,6)
    }
    return grid
}
fun Main.fileStrip(items:JSONArray):View{
    val line=row().apply{pad(2,5)}
    for(i in 0 until items.length()){
        val m=items.getJSONObject(i)
        val tile=row().apply{background=box(tone(0xff252525.toInt()),16);pad(6,5)}
        tile.place(fileView(m,i+1),164)
        tile.place(icon("close","Kaldır"){
            pending.removeAll{it.key==m.optString("key")};refresh()
        },40,42)
        line.place(tile,-2)
    }
    return object:HorizontalScrollView(this){
        override fun dispatchTouchEvent(e:MotionEvent):Boolean{
            if(e.actionMasked==MotionEvent.ACTION_DOWN)this@fileStrip.startX=10000f
            return super.dispatchTouchEvent(e)
        }
    }.apply{addView(line);isHorizontalScrollBarEnabled=items.length()>1}
}
private fun Main.fileView(m:JSONObject,n:Int=0):LinearLayout{
    val k=m.getString("key")
    val title=m.getString("name")
    val photo=m.optBoolean("photo")
    val ext=title.substringAfterLast('.',"").take(8).uppercase().ifBlank{tr("Dosya")}
    val size=android.text.format.Formatter.formatShortFileSize(this,m.getLong("size"))
    val line=row()
    val image=ImageView(this).apply{
        background=box(paper,12);clipToOutline=true
        setImageResource(resources.getIdentifier(if(ext=="ZIP")"layers" else "paper","drawable",packageName))
        setColorFilter(white);pad(12,12)
    }
    line.place(image,54,54)
    if(photo)loadThumb(k,image)
    val words=column().apply{pad(3,2)}
    words.place(label("",14).apply{text=title;setSingleLine();ellipsize=TextUtils.TruncateAt.MIDDLE})
    words.place(label("",12,fog).apply{
        text=(if(n>0)"#$n  " else "")+"$ext · $size"
    })
    line.place(words,0,-2,1f)
    line.tap{previewLocal(m)}
    return line
}
private fun Main.previewLocal(m:JSONObject){
    val k=m.getString("key")
    if(!catalog.contains(k))return notice("Dosya silindi.")
    panel(m.getString("name")){d->
        val wait=label("Dosya okunuyor…",14,fog)
        place(wait)
        val host=this
        thread{
            var bitmap:Bitmap?=null
            val result=runCatching{readLocal(m).also{if(it.photo)bitmap=photoBitmap(k)}}
            runOnUiThread{
                if(!d.isShowing || isDestroyed)return@runOnUiThread
                val a=result.getOrNull()
                if(a==null || !catalog.contains(k)){wait.text=tr("Dosya silindi.");return@runOnUiThread}
                host.removeView(wait)
                if(a.photo){
                    host.place(ImageView(this@previewLocal).apply{
                        adjustViewBounds=true;setImageBitmap(bitmap)
                    })
                }else if(isDiagram(a.text))diagram(host,a.text)
                else host.place(label("",14).apply{pad(8,8);text=a.text;setTextIsSelectable(true)})
                host.choice("save","Kaydet"){
                    downloadKey=k
                    startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType(a.mime.ifBlank{"application/octet-stream"})
                        .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,a.name),82)
                }
            }
        }
    }
}
fun Main.exportLocal(uri:android.net.Uri){
    val k=downloadKey
    downloadKey=""
    thread{
        val ok=runCatching{
            photoInput(k).use{input->contentResolver.openOutputStream(uri,"wt")!!.use{input.copyTo(it)}}
        }.isSuccess
        runOnUiThread{notice(if(ok)"Kaydedildi" else "Kaydedilemedi.")}
    }
}
fun Main.libraryPanel(){
    val selected=linkedMapOf<String,JSONObject>()
    lateinit var add:TextView
    lateinit var search:EditText
    page(tr("Kütüphane"),toolbar={sheet->
        add=label("Ekle",16,paper).apply{
            gravity=Gravity.CENTER;background=box(white,18);pad(12,12)
            minHeight=dp(52)
            typeface=Typeface.create("sans-serif-medium",0)
            tap{
                sheet.dismiss()
                if(selected.isEmpty())pickFile(false)
                else collectFiles(selected.values.map{m->{readLocal(m)}})
            }
        }
        place(Space(this@libraryPanel),-1,12);place(add)
        search=field("Kütüphane").apply{background=box();pad(14,11);setSingleLine()}
        place(Space(this@libraryPanel),-1,10);place(search)
    }){sheet->
        val host=this
        val canAdd=!currentAgent().webOnly() && job==null && !loading
        fun update(){
            add.visibility=if(canAdd)View.VISIBLE else View.GONE
            add.text=if(selected.isEmpty())"+   "+tr("Dosya ekle") else tr("Ekle")+"  ·  "+selected.size
        }
        update()
        val entries=mutableListOf<JSONObject>()
        fun show(){
            host.removeAllViews()
            val matches=entries.filter{it.getString("name").contains(search.text.toString(),true)}
            if(matches.isEmpty())host.place(label("Dosya yok",15,fog).apply{pad(12,20)})
            for(pair in matches.chunked(2)){
                val grid=row().apply{gravity=Gravity.TOP}
                for(m in pair){
                val k=m.getString("key")
                val name=m.getString("name")
                val photo=m.optBoolean("photo")
                val tile=column().apply{
                    pad(11,10);minimumHeight=dp(152)
                    tap{previewLocal(m)}
                }
                fun highlight(){
                    val active=k in selected
                    tile.background=box(if(active)tone(0xff222222.toInt()) else tone(0xff121212.toInt()),21)
                        .apply{setStroke(dp(1),if(active)white else tone(0xff303030.toInt()))}
                }
                highlight()
                val line=row()
                if(canAdd && pending.none{it.key==k}){
                    val check=CheckBox(this@libraryPanel).apply{
                        contentDescription=tr("Ekle")+" "+name
                        isChecked=k in selected
                        setOnCheckedChangeListener{button,on->
                            if(on && !photo && pending.count{!it.photo}+selected.values.count{!it.optBoolean("photo")}>=MAX_DOCUMENTS){
                                button.isChecked=false;notice(tr("Dosya sınırı aşıldı.")+" · 6")
                            }else if(on)selected[k]=m else selected.remove(k)
                            update();highlight()
                        }
                    }
                    line.place(check,42,44)
                }
                line.place(Space(this@libraryPanel),0,1,1f)
                line.place(icon("trash","Dosyayı sil"){
                    if(loading || job!=null){notice("Önce etkin yanıtı durdur.");return@icon}
                    panel("Dosya silinsin mi?"){ask->
                        place(label("",15).apply{text=m.getString("name");pad(10,10)})
                        place(label("Sohbet geçmişi korunur.",14,fog).apply{pad(10,8)})
                        choice("trash","Kalıcı olarak sil"){
                            val files=listOf(local(k),local(k,".thumb"),local(k,".image"))
                            if(files.any{it.exists() && !it.delete()}){notice("İşlem gerçekleştirilemedi.");return@choice}
                            catalog.edit().remove(k).apply()
                            pending.removeAll{it.key==k};entries.remove(m);selected.remove(k)
                            ask.dismiss();update();show();refreshMessages()
                        }
                        choice("close","Vazgeç"){ask.dismiss()}
                    }
                },44,48)
                tile.place(line)
                val thumbnail=ImageView(this@libraryPanel).apply{
                    background=box(paper,12);clipToOutline=true
                    setImageResource(resources.getIdentifier(if(name.endsWith(".zip",true))"layers" else "paper","drawable",packageName))
                    setColorFilter(fog);pad(20,20)
                }
                tile.place(thumbnail,-1,84)
                if(photo)loadThumb(k,thumbnail)
                tile.place(label("",15).apply{
                    text=name;setSingleLine();ellipsize=TextUtils.TruncateAt.MIDDLE;pad(2,7)
                    typeface=Typeface.create("sans-serif-medium",0)
                })
                tile.place(label("",12,fog).apply{
                    text=name.substringAfterLast('.',tr("Dosya")).uppercase().take(9)+" · "+
                        android.text.format.Formatter.formatShortFileSize(context,m.getLong("size"))
                    pad(2,3)
                })
                if(grid.childCount>0)grid.place(Space(this@libraryPanel),12,1)
                grid.place(tile,0,-2,1f)
                }
                if(pair.size==1){grid.place(Space(this@libraryPanel),12,1);grid.place(Space(this@libraryPanel),0,1,1f)}
                host.place(grid);host.place(Space(this@libraryPanel),-1,12)
            }
        }
        search.watch{show()}
        host.place(label("Dosya okunuyor…",14,fog))
        thread{
            val data=catalog.all.values.mapNotNull{runCatching{JSONObject(unlocked(it as String))}.getOrNull()}.sortedByDescending{it.optLong("time")}
            runOnUiThread{if(sheet.isShowing){entries.addAll(data);show()}}
        }
    }
}

private fun Main.loadThumb(k:String,image:ImageView){
    previews.execute{
        val bmp=runCatching{
            val data=Vault.decrypt(local(k,".thumb").readBytes())
            BitmapFactory.decodeByteArray(data,0,data.size)
        }.getOrNull()
        if(bmp!=null)runOnUiThread{if(!isDestroyed && catalog.contains(k)){
            image.pad(0,0);image.clearColorFilter();image.scaleType=ImageView.ScaleType.CENTER_CROP;image.setImageBitmap(bmp)
        }}
    }
}
