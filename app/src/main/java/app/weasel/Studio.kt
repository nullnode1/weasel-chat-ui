package app.weasel

import android.app.*
import android.content.*
import android.graphics.*
import android.text.*
import android.view.*
import android.widget.*
import org.json.*
import java.util.UUID

private const val AG="agent"
private fun Main.library(kind:String)=getSharedPreferences("studio-$kind",0)
private fun Main.entry(kind:String,key:String):JSONObject?{
    val value=library(kind).getString(key,null)?:return null
    return runCatching{JSONObject(unlocked(value))}.getOrNull()
}
fun Main.entries(kind:String)=library(kind).all.keys.mapNotNull{entry(kind,it)}.sortedBy{it.optString("name").lowercase()}
fun Main.write(kind:String,obj:JSONObject):Boolean{
    val raw=obj.toString()
    if(raw.length-obj.optString("photo").length>500000 || obj.optString("photo").length>400000){runOnUiThread{notice("Kayıt şifrelenemedi.")};return false}
    return runCatching{library(kind).edit().putString(obj.getString("id"),locked(raw)).apply();true}.getOrElse{runOnUiThread{notice("Kayıt şifrelenemedi.")};false}
}
fun Main.currentAgent()=entry(AG,meta.optString(AG))
fun Main.selectEntry(kind:String,key:String){
    if(job!=null)return notice("Yanıtın bitmesini bekle.")
    ui.edit().putString("selectedAgent",key).apply()
    meta.put(kind,key)
    persist();refresh()
}
internal fun Main.page(title:String,back:(()->Unit)?=null,createKind:String?=null,toolbar:(LinearLayout.(Dialog)->Unit)?=null,build:LinearLayout.(Dialog)->Unit){
    val screen=Dialog(this,dialogSkin)
    if(opt("shield",false))screen.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    val frame=column().apply{setBackgroundColor(paper);pad(16,8)}
    val top=row()
    fun leave(){screen.dismiss();back?.invoke()}
    top.place(icon("next","Geri"){leave()}.apply{rotation=180f},46,46)
    top.place(label("",22).apply{text=title;typeface=Typeface.DEFAULT_BOLD;maxLines=2;ellipsize=TextUtils.TruncateAt.END},0,-2,1f)
    top.place(icon("close","Kapat"){screen.dismiss()},46,46)
    frame.place(top)
    if(createKind!=null){
        val action=label("",16,paper).apply{
            text="+   "+tr("Ajan oluştur")
            gravity=Gravity.CENTER
            typeface=Typeface.create("sans-serif-medium",0)
            background=box(white,18)
            pad(12,12)
            minHeight=dp(52)
            tap{screen.dismiss();editInfo(createKind)}
        }
        frame.place(Space(this),-1,12)
        frame.place(action)
    }
    toolbar?.invoke(frame,screen)
    val content=column().apply{pad(0,14)}
    content.build(screen)
    frame.place(ScrollView(this).apply{addView(content);isVerticalScrollBarEnabled=false},-1,0,1f)
    screen.setOnCancelListener{back?.invoke()}
    screen.setContentView(frame)
    screen.show();screen.window?.skin();screen.window?.setLayout(-1,-1);content.appear()
}
fun Main.agents()=gallery(AG)
private fun Main.gallery(kind:String){
    if(job!=null)return notice("Yanıtın bitmesini bekle.")
    page(tr("Ajanlar"),createKind=kind){screen->
        val cards=entries(kind)
        for(pair in cards.chunked(2)){
            val line=row()
            for(obj in pair){
                val selected=meta.optString(kind)==obj.optString("id")
                val tile=column().apply{
                    pad(15,15);minimumHeight=dp(152)
                    background=box(if(selected)tone(0xff222222.toInt()) else tone(0xff121212.toInt()),21).apply{setStroke(dp(1),if(selected)white else tone(0xff303030.toInt()))}
                }
                val title=obj.getString("name")
                val detail=when{
                    obj.webOnly()->tr("Modelsiz web araması")
                    else->obj.optString("model").ifBlank{tr("Genel model")}
                }
                val badge=row()
                val picture=agentImage(obj.optString("photo"))
                if(picture!=null)badge.place(picture,38,38)
                else badge.place(icon("bot",title){}.apply{pad(2,2);isClickable=false},32,32)
                tile.place(badge,-1,38)
                tile.place(Space(this@gallery),-1,16)
                tile.place(label("",16).apply{text=title;typeface=Typeface.create("sans-serif-medium",0);maxLines=2;ellipsize=TextUtils.TruncateAt.END})
                tile.place(label("",13,fog).apply{text=detail;setSingleLine();ellipsize=TextUtils.TruncateAt.MIDDLE;pad(0,4)})
                tile.tap{
                    screen.dismiss()
                    page(title,{agents()}){d->
                        place(label("",15,fog).apply{text=obj.optString("prompt");pad(12,12);maxLines=8;ellipsize=TextUtils.TruncateAt.END})
                        place(label("",13).apply{text=settings.display(obj.optString("provider"))+"  "+detail;pad(12,10)})
                        choice("chat","Bu sohbette kullan"){d.dismiss();selectEntry(AG,obj.getString("id"))}
                        choice("edit","Yeni sohbet başlat"){d.dismiss();open("");selectEntry(AG,obj.getString("id"))}
                        choice("tune","Ajanı düzenle"){d.dismiss();editInfo(AG,obj)}
                    }
                }
                tile.setOnLongClickListener{
                    val key=obj.getString("id")
                    panel(title){menu->
                        choice("edit","Ajanı düzenle"){
                            menu.dismiss();screen.dismiss();editInfo(kind,entry(kind,key)?:obj)
                        }
                        choice("trash","Sil"){menu.dismiss();confirmRemoval(kind,obj){screen.dismiss();gallery(kind)}}
                    }
                    true
                }
                if(line.childCount>0)line.place(Space(this@gallery),12,1)
                line.place(tile,0,-2,1f)
            }
            if(pair.size==1){line.place(Space(this@gallery),12,1);line.place(Space(this@gallery),0,1,1f)}
            place(line);place(Space(this@gallery),-1,12)
        }
    }
}
fun Main.editInfo(kind:String,existing:JSONObject?=null){
    val obj=existing?:JSONObject().put("id",UUID.randomUUID().toString())
    panel("Ajan profili"){d->
        d.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val name=field("Ajan adı",obj.optString("name")).apply{background=box();filters=arrayOf(InputFilter.LengthFilter(48))}
        place(name);place(Space(this@editInfo),-1,10)
        var photo=obj.optString("photo")
        val pictureRow=row().apply{pad(8,8)}
        fun updatePicture(){
            pictureRow.removeAllViews()
            val preview=agentImage(photo)
            fun pick(){
                uploadLogo={value->if(d.isShowing){photo=value;updatePicture()}}
                runCatching{
                    startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),81)
                }.onFailure{uploadLogo=null;notice("Fotoğraf okunamadı.")}
            }
            val image=preview?:icon("bot","Logo yükle"){pick()}
            image.apply{contentDescription=tr("Logo yükle");tap{pick()}}
            pictureRow.place(image,50,50)
            pictureRow.place(label("Logo yükle",16).apply{pad(8,12);tap{pick()}},0,-2,1f)
            if(preview!=null)pictureRow.place(icon("trash","Görseli kaldır"){photo="";updatePicture()},46,46)
        }
        place(pictureRow);updatePicture()
        val web=Switch(this@editInfo).apply {
            text=tr("Modelsiz web araması")
            setTextColor(white)
            textSize=16f
            pad(12,14)
            isChecked=obj.webOnly()
        }
        place(web)
        val modelStart=childCount
        place(label("Sistem talimatı",14,fog).apply{pad(10,10)})
        val prompt=EditText(this@editInfo).apply{
            background=box();textSize=16f;pad(13,12);minLines=4;maxLines=8;gravity=Gravity.TOP
            hint=tr("Ajanın görevi, üslubu ve kuralları")
            filters=arrayOf(InputFilter.LengthFilter(4000));setText(obj.optString("prompt"));isSaveEnabled=false
        }
        place(prompt)
        var provider=obj.optString("provider")
        val model=field("Model kodu",obj.optString("model")).apply{background=box()}
        var pickUpdate:(()->Unit)?=null
        choice("tune","Sağlayıcı bağla"){settings.show{
            provider=settings.name;model.setText(settings.recent().firstOrNull().orEmpty())
            pickUpdate?.invoke()
        }}
        place(label("Özel model",14,fog).apply{pad(10,10)})
        val pick=label("",16).apply{background=box();pad(14,13)}
        fun update(){
            pick.text=settings.display(provider).ifBlank{tr("Sağlayıcı")}
            model.visibility=if(provider.isBlank())View.GONE else View.VISIBLE
        }
        pickUpdate={update()}
        pick.tap{
            panel("Sağlayıcı"){providers->
                val ids=settings.providers.keys().asSequence().filter{settings.p.contains("key.$it")}.sorted().toList()
                for(value in ids){
                    choice("layers",settings.display(value).ifBlank{tr("Genel model")},selected=provider==value){
                        if(provider!=value){
                            provider=value
                            model.setText(settings.recent(value).firstOrNull().orEmpty())
                        }
                        providers.dismiss();update()
                    }
                }
                if(ids.isEmpty())place(label("Model bağla",15,fog).apply{pad(12,12)})
            }
        }
        place(pick);place(Space(this@editInfo),-1,9);place(model);update()
        val modelViews=(modelStart until childCount).map{getChildAt(it)}.toMutableList()
        val saveOptions=agentOptions(this,obj,web,modelViews)
        val hint=label("Etkin olduğunda bu talimat modele iletilir. Dosya içeriklerini ayrıca seçebilirsin.",13,fog).apply{pad(10,12)}
        place(hint)
        modelViews.add(hint)
        modelViews.forEach{view->
            if(web.isChecked)view.visibility=View.GONE
        }
        choice("check","Kaydet ve kullan"){
            if(name.text.isBlank())return@choice notice("Bir ad yaz.")
            if(!web.isChecked && (provider.isEmpty() || model.text.isBlank() || !settings.p.contains("key.$provider")))return@choice notice("Model bağla")
            if(!saveOptions())return@choice
            obj.remove("logo")
            if(photo.isEmpty())obj.remove("photo") else obj.put("photo",photo)
            obj.configureAgent(web.isChecked,provider,model.text.toString())
            obj.put("name",name.text.toString().trim()).put("prompt",prompt.text.toString())
            if(write(kind,obj)){d.dismiss();refresh();selectEntry(kind,obj.getString("id"))}
        }
        if(existing!=null && existing.has("name"))choice("trash","Sil"){
            confirmRemoval(kind,obj){d.dismiss()}
        }
    }
}
fun Main.confirmRemoval(kind:String,obj:JSONObject,done:()->Unit){
    val key=obj.getString("id")
    panel("Kalıcı olarak sil?"){ask->
        place(label("",17).apply{text=obj.optString("name");pad(12,12)})
        choice("trash","Ajanı sil","Sohbet geçmişi korunur."){
            library(kind).edit().remove(key).apply()
            if(ui.getString("selectedAgent","")==key)ui.edit().remove("selectedAgent").apply()
            if(meta.optString(kind)==key)selectEntry(kind,"")
            ask.dismiss();done()
        }
        choice("close","Vazgeç"){ask.dismiss()}
    }
}
