package app.weasel

import android.app.*
import android.content.*
import android.view.*
import android.widget.*
import android.text.*
import android.graphics.*
import android.net.Uri
import org.json.*
import java.util.*
import java.text.DateFormat
import kotlin.concurrent.thread

val Main.profile get()=getSharedPreferences("profile",0)
fun Main.privateText(k:String)=unlocked(profile.getString(k,"").orEmpty())
fun Main.displayName()=runCatching{privateText("name")}.getOrDefault("")
fun Main.refreshGreeting(){
    val name=displayName()
    greeting.text=welcome(ui.getInt("locale",0),java.time.LocalTime.now().hour,name)
}
fun Main.accountAvatar(size:Int):View{
    val n=displayName().trim()
    return avatar()?:label("",size,paper).apply{
        text=if(n.isBlank())"W" else n.substring(0,n.offsetByCodePoints(0,1)).uppercase(localeForUi())
        background=box(white,30);gravity=Gravity.CENTER
    }
}
fun Main.account(){
    panel("Yerel hesap"){d->
        val name=displayName()
        val info=row().apply{pad(8,10)}
        info.place(accountAvatar(22),54,54)
        info.place(label(name.ifBlank{tr("Yerel hesap")},19).apply{pad(9,4)},0,-2,1f)
        place(info)
        choice("user","Profil fotoğrafı"){
            d.dismiss()
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),43)
        }
        if(profile.contains("photo"))choice("trash","Fotoğrafı kaldır"){profile.edit().remove("photo").apply();d.dismiss();account()}
        choice("edit","Görünen ad","Yalnızca bu cihazda kullanılır."){
            d.dismiss();panel("Görünen ad"){edit->
                val text=field("Adın",name).apply{background=box();filters=arrayOf(InputFilter.LengthFilter(32))}
                place(text);place(Space(this@account),-1,10)
                choice("check","Kaydet"){
                    val blob=runCatching{locked(text.text.toString().trim())}.getOrElse{return@choice notice("Profil kaydedilemedi.")}
                    profile.edit().putString("name",blob).apply();refreshGreeting();edit.dismiss();account()
                }
            }
        }
        choice("globe","Uygulama dili",languages[ui.getInt("locale",0)]){d.dismiss();languagePanel(true)}
        choice("chat","Yanıt dili",replyNames[ui.getInt("language",0)]){d.dismiss();languagePanel(false)}
        choice("usage","Kullanım"){d.dismiss();usage()}
        choice("save","Sohbet içe aktar","Markdown (.md)"){d.dismiss();importPicker()}
        choice("trash","Sohbetleri sil","${chats.all.size} sohbet"){d.dismiss();deletion()}
    }
}
fun Main.languagePanel(app:Boolean){
    val key=if(app)"locale" else "language"
    panel(if(app)"Uygulama dili" else "Yanıt dili"){d->
        (if(app)languages else replyNames).forEachIndexed{i,v->
            choice("globe",v,selected=ui.getInt(key,0)==i){
                if(app && (job!=null || running!=null))return@choice notice("Önce yanıtın bitmesini bekle.")
                ui.edit().putInt(key,i).apply()
                d.dismiss()
                if(app){storeDraft();recreate()}else account()
            }
        }
    }
}
fun Main.deletion(){
    panel("Sohbetleri sil"){d->
        fun confirm(all:Boolean){
            if(running!=null && (all || workChat==this@deletion.id))return notice("Önce etkin projeyi durdur.")
            d.dismiss()
            panel(if(all)"Tüm sohbetleri sil?" else "Bu sohbeti sil?"){confirm->
                place(label("Mesajlar ve ilgili taslaklar cihazdan silinir. Bu işlem geri alınamaz.",15,fog).apply{pad(10,14)})
                choice("trash","Kalıcı olarak sil"){
                    val key=this@deletion.id
                    stop();input.setText("");file=null
                    val e=ui.edit()
                    if(all){
                        chats.edit().clear().apply()
                        ui.all.keys.filter{it.startsWith("draft") && it!="drafts"}.forEach{e.remove(it)}
                    }else{chats.edit().remove(key).apply();e.remove("draft$key")}
                    e.apply();open("",false);confirm.dismiss()
                }
                choice("close","Vazgeç"){confirm.dismiss()}
            }
        }
        if(this@deletion.id.isNotEmpty())choice("chat","Bu sohbeti sil"){confirm(false)}
        if(chats.all.isNotEmpty())choice("trash","Tüm sohbetleri sil"){confirm(true)}
        else place(label("Henüz sohbet yok",15,fog).apply{pad(9,12)})
    }
}
fun Main.importPicker(){
    if(job!=null)return notice("Önce yanıtın bitmesini bekle.")
    startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true),15)
}
fun Main.importChats(data:Intent){
    val clip=data.clipData
    val files=if(clip==null)listOfNotNull(data.data) else (0 until clip.itemCount).map{clip.getItemAt(it).uri}
    if(files.size !in 1..25)return notice("En fazla 25 sohbet seç.")
    thread{
        val imported=files.distinct().mapNotNull{uri->runCatching{
            require(uri.scheme=="content")
            val raw=contentResolver.openInputStream(uri)!!.use{it.bounded(512000).decodeToString(throwOnInvalidSequence=true)}
            val items=parseExport(raw)
            val key=System.currentTimeMillis().toString()+"-"+UUID.randomUUID()
            val obj=JSONObject().put("updated",System.currentTimeMillis()).put("items",items)
            chats.edit().putString(key,locked(obj.toString())).apply()
            key
        }.getOrNull()}
        runOnUiThread{
            if(!isDestroyed){
                notice(tr("Sohbetler içe aktarıldı")+" · ${imported.size} / ${files.size}")
                if(imported.isNotEmpty() && job==null)history()
            }
        }
    }
}
object Meter{
    @Synchronized fun record(c:Context,key:String,event:JSONObject,input:Double?,output:Double?){
        val prefs=c.getSharedPreferences("meter",0)
        if(event.has("usage") || event.has("http")){

            val daily=c.getSharedPreferences("ledger",0)
            val date=java.time.LocalDate.now().toString()+"|"+key
            val row=recordUsage(JSONObject(daily.getString(date,"{}")!!),event)
            charge(row,event,input,output)
            daily.edit().putString(date,row.toString()).apply()
        }
        val state=recordUsage(JSONObject(prefs.getString(key,"{}")!!),event)
        prefs.edit().putString(key,state.toString()).apply()
    }
}
fun Main.avatar():ImageView?=runCatching{
    val bytes=android.util.Base64.decode(privateText("photo"),0)
    val bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.size)?:return null
    ImageView(this).apply{setImageBitmap(bitmap);scaleType=ImageView.ScaleType.CENTER_CROP;background=box(white,60);clipToOutline=true}
}.getOrNull()
fun Main.agentImage(photo:String):ImageView?=runCatching{
    if(photo.isBlank() || photo.length>400000)return null
    val bytes=android.util.Base64.decode(photo,0)
    val bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.size)?:return null
    ImageView(this).apply{setImageBitmap(bitmap);scaleType=ImageView.ScaleType.CENTER_CROP;background=box(dark,30);clipToOutline=true}
}.getOrNull()
fun Main.saveAvatar(uri:Uri,cb:((String)->Unit)?=null){
    thread{
        val result=runCatching{
            require(uri.scheme=="content")
            val bytes=contentResolver.openInputStream(uri)!!.use{it.bounded(10485760)}
            val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true}
            BitmapFactory.decodeByteArray(bytes,0,bytes.size,opts)
            require(opts.outWidth>0 && opts.outHeight>0)
            while(maxOf(opts.outWidth,opts.outHeight)/opts.inSampleSize.coerceAtLeast(1)>(if(cb==null)768 else 224))opts.inSampleSize=opts.inSampleSize.coerceAtLeast(1)*2
            opts.inJustDecodeBounds=false
            val bmp=BitmapFactory.decodeByteArray(bytes,0,bytes.size,opts)!!
            val stream=java.io.ByteArrayOutputStream()
            val format=if(cb!=null && bmp.hasAlpha())Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
            check(bmp.compress(format,90,stream))
            val data=android.util.Base64.encodeToString(stream.toByteArray(),2)
            if(cb==null)profile.edit().putString("photo",locked(data)).apply()
            data
        }
        runOnUiThread{if(!isDestroyed){if(result.isFailure)notice("Fotoğraf okunamadı.");if(cb==null)account() else result.onSuccess{cb(it)}}}
    }
}
