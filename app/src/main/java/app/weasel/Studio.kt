package app.weasel

import android.app.*
import android.content.*
import android.graphics.*
import android.text.*
import android.view.*
import android.widget.*
import org.json.*
import java.util.UUID
import kotlin.concurrent.thread

private const val AG="agent"
private const val PR="project"
private fun Main.library(kind:String)=getSharedPreferences("studio-$kind",0)
private fun Main.entry(kind:String,key:String):JSONObject?{
    val value=library(kind).getString(key,null)?:return null
    return runCatching{JSONObject(unlocked(value))}.getOrNull()
}
fun Main.entries(kind:String)=library(kind).all.keys.mapNotNull{entry(kind,it)}.sortedBy{it.optString("name").lowercase()}
fun Main.write(kind:String,obj:JSONObject):Boolean{
    val raw=obj.toString()
    if(raw.length-obj.optString("photo").length>500000 || obj.optString("photo").length>400000){runOnUiThread{notice("Proje 500.000 karakter sınırını aşıyor.")};return false}
    return runCatching{library(kind).edit().putString(obj.getString("id"),locked(raw)).apply();true}.getOrElse{runOnUiThread{notice("Kayıt şifrelenemedi.")};false}
}
fun Main.currentAgent()=entry(AG,meta.optString(AG))
fun Main.currentProject()=entry(PR,meta.optString(PR))
fun Main.selectEntry(kind:String,key:String){
    if(job!=null)return notice("Yanıtın bitmesini bekle.")
    if(kind==PR && id.isEmpty())storeDraft()
    if(kind==AG)ui.edit().putString("selectedAgent",key).apply()
    meta.put(kind,key)
    if(kind==PR && id.isEmpty())restoreDraft()
    if(kind==PR)meta.remove("shared")
    persist();refresh()
}
fun Main.hasProject(key:String)=library(PR).contains(key)
private fun Main.page(title:String,back:(()->Unit)?=null,createKind:String?=null,build:LinearLayout.(Dialog)->Unit){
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
            text="+   "+tr(if(createKind==AG)"Ajan oluştur" else "Yeni proje")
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
    val content=column().apply{pad(0,14)}
    content.build(screen)
    frame.place(ScrollView(this).apply{addView(content);isVerticalScrollBarEnabled=false},-1,0,1f)
    screen.setOnCancelListener{back?.invoke()}
    screen.setContentView(frame)
    screen.show();screen.window?.skin();screen.window?.setLayout(-1,-1);content.appear()
}
fun Main.agents()=gallery(AG)
fun Main.projects()=gallery(PR)
private fun Main.gallery(kind:String){
    if(job!=null)return notice("Yanıtın bitmesini bekle.")
    val agent=kind==AG
    page(tr(if(agent)"Ajanlar" else "Projeler"),createKind=kind){screen->

        if(!agent)choice("folder","ZIP içe aktar","UTF-8"){
            screen.dismiss()
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip"),53)
        }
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
                    agent && obj.webOnly()->tr("Modelsiz web araması")
                    agent->obj.optString("model").ifBlank{tr("Genel model")}
                    else->tr(obj.getJSONObject("files").length().toString()+" dosya")
                }
                val badge=row()
                val picture=agentImage(obj.optString("photo"))
                if(picture!=null)badge.place(picture,38,38)
                else badge.place(icon(if(agent)"bot" else "folder",title){}.apply{pad(2,2);isClickable=false},32,32)
                tile.place(badge,-1,38)
                tile.place(Space(this@gallery),-1,16)
                tile.place(label("",16).apply{text=title;typeface=Typeface.create("sans-serif-medium",0);maxLines=2;ellipsize=TextUtils.TruncateAt.END})
                tile.place(label("",13,fog).apply{text=detail;setSingleLine();ellipsize=TextUtils.TruncateAt.MIDDLE;pad(0,4)})
                tile.tap{
                    screen.dismiss()
                    if(!agent)project(obj)
                    else page(title,{agents()}){d->
                        place(label("",15,fog).apply{text=obj.optString("prompt");pad(12,12);maxLines=8;ellipsize=TextUtils.TruncateAt.END})
                        place(label("",13).apply{text=settings.display(obj.optString("provider"))+"  "+detail;pad(12,10)})
                        choice("chat","Bu sohbette kullan"){d.dismiss();selectEntry(AG,obj.getString("id"))}
                        choice("edit","Yeni sohbet başlat"){d.dismiss();open("");selectEntry(AG,obj.getString("id"))}
                        choice("tune","Ajanı düzenle"){d.dismiss();editInfo(AG,obj)}
                    }
                }
                tile.setOnLongClickListener{
                    val key=obj.getString("id")
                    if(!agent && key==workProject){notice("Proje üzerinde çalışılıyor.");return@setOnLongClickListener true}
                    panel(title){menu->
                        choice("edit",if(agent)"Ajanı düzenle" else "Projeyi düzenle"){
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
    val agent=kind==AG
    val obj=existing?:JSONObject().put("id",UUID.randomUUID().toString()).put("files",JSONObject())
    panel(if(agent)"Ajan profili" else "Proje bilgileri"){d->
        if(agent)d.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val name=field(if(agent)"Ajan adı" else "Proje adı",obj.optString("name")).apply{background=box();filters=arrayOf(InputFilter.LengthFilter(48))}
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
            val image=preview?:icon(if(agent)"bot" else "folder","Logo yükle"){pick()}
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
            isChecked=obj.webOnly() || (existing==null && !settings.enabled)
        }
        if(agent)place(web)
        val modelStart=childCount
        place(label(if(agent)"Sistem talimatı" else "Proje açıklaması",14,fog).apply{pad(10,10)})
        val prompt=EditText(this@editInfo).apply{
            background=box();textSize=16f;pad(13,12);minLines=4;maxLines=8;gravity=Gravity.TOP
            hint=tr(if(agent)"Ajanın görevi, üslubu ve kuralları" else "Hedef, dil ve dosya düzeni")
            filters=arrayOf(InputFilter.LengthFilter(4000));setText(obj.optString("prompt"));isSaveEnabled=false
        }
        place(prompt)
        var provider=obj.optString("provider")
        val model=field("Model kodu",obj.optString("model")).apply{background=box()}
        if(agent){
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
        }
        val modelViews=(modelStart until childCount).map{getChildAt(it)}.toMutableList()
        val saveOptions=if(agent)agentOptions(this,obj,web,modelViews) else null
        val hint=label("Etkin olduğunda bu talimat modele iletilir. Dosya içeriklerini ayrıca seçebilirsin.",13,fog).apply{pad(10,12)}
        place(hint)
        if(agent){
            modelViews.add(hint)
            modelViews.forEach{view->
                if(web.isChecked)view.visibility=View.GONE
            }
        }
        choice("check","Kaydet ve kullan"){
            if(name.text.isBlank())return@choice notice("Bir ad yaz.")
            if(agent && !web.isChecked && (provider.isEmpty() || model.text.isBlank() || !settings.p.contains("key.$provider")))return@choice notice("Model bağla")
            if(saveOptions?.invoke()==false)return@choice
            obj.remove("logo")
            if(photo.isEmpty())obj.remove("photo") else obj.put("photo",photo)
            if(agent)obj.configureAgent(web.isChecked,provider,model.text.toString())
            obj.put("name",name.text.toString().trim()).put("prompt",prompt.text.toString())
            if(write(kind,obj)){d.dismiss();refresh();if(agent)selectEntry(kind,obj.getString("id")) else project(obj)}
        }
        if(existing!=null && existing.has("name"))choice("trash","Sil"){
            confirmRemoval(kind,obj){d.dismiss()}
        }
    }
}
fun Main.confirmRemoval(kind:String,obj:JSONObject,done:()->Unit){
    val key=obj.getString("id")
    val agent=kind==AG
    panel("Kalıcı olarak sil?"){ask->
        place(label("",17).apply{text=obj.optString("name");pad(12,12)})
        choice("trash",if(agent)"Ajanı sil" else "Projeyi ve dosyalarını sil","Sohbet geçmişi korunur."){
            if(!agent && key==workProject)return@choice notice("Proje üzerinde çalışılıyor.")
            library(kind).edit().remove(key).apply()
            if(agent && ui.getString("selectedAgent","")==key)ui.edit().remove("selectedAgent").apply()
            if(meta.optString(kind)==key)selectEntry(kind,"")
            if(!agent){
                if(key.matches(Regex("[A-Za-z0-9_-]+")))java.io.File(filesDir,"outputs/"+key).deleteRecursively()
                getSharedPreferences("undo",0).edit().remove(key).apply()
                ui.edit().remove("draft"+key).apply()
            }
            ask.dismiss();done()
        }
        choice("close","Vazgeç"){ask.dismiss()}
    }
}
fun Main.project(obj:JSONObject){
    if(job!=null)return notice("Yanıtın bitmesini bekle.")
    val key=obj.getString("id")
    if(key==workProject){open(workChat);return}
    val files=obj.getJSONObject("files")
    page(obj.getString("name"),{projects()}){d->
        if(obj.optString("prompt").isNotBlank())place(label("",15,fog).apply{text=obj.getString("prompt");pad(10,10)})
        if(currentAgent()?.optBoolean("automation",true)!=false)place(label("Ajan proje dosyalarını okuyabilir, modele gönderebilir ve düzenleyebilir. Termux’ta çalıştırma ve derleme için onay gerekir.",14,fog).apply{pad(12,10)})
        if(files.has("index.html"))previewButton(this,"index.html",obj)
        choice("folder","Proje dosyaları",files.length().toString()+" dosya"){d.dismiss();directory(obj)}
        choice("edit","Proje sohbeti başlat"){d.dismiss();open("");selectEntry(PR,key)}

        choice("tune","Proje bilgileri"){d.dismiss();editInfo(PR,obj)}
        if(files.length()>0)choice("save","ZIP olarak dışa aktar"){
            d.dismiss();zipPending=key
            startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip").putExtra(Intent.EXTRA_TITLE,"Weasel-project.zip"),42)
        }
        val outputs=java.io.File(filesDir,"outputs/$key").listFiles()?.filter{it.isFile && !it.name.endsWith(".part")}?.sortedByDescending{it.lastModified()}.orEmpty()
        if(outputs.isNotEmpty()){
            place(label("Çıktılar",14,fog).apply{pad(8,10)})
            for(out in outputs){
                val line=row()
                val actions=column()
                actions.choice("save",out.name.substringAfter('_'),android.text.format.Formatter.formatFileSize(this@project,out.length())){
                    download=out
                    startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,out.name.substringAfter('_')),82)
                }
                line.place(actions,0,-2,1f)
                line.place(icon("trash","Sil"){
                    panel("Kalıcı olarak sil?"){ask->
                        choice("trash","Sil",out.name.substringAfter('_')){
                            if(!out.delete())notice("Silinemedi.")
                            ask.dismiss();d.dismiss();refreshMessages();project(obj)
                        }
                    }
                },44,44)
                place(line)
            }
        }
        val saved=chats.all.mapNotNull{(cid,raw)->runCatching{
            val chat=JSONObject(unlocked(raw as String))
            if(chat.optString(PR)==key)cid to chat.optString("title").ifBlank{chat.getJSONArray("items").getJSONObject(0).getString("content").take(40)} else null
        }.getOrNull()}
        if(saved.isNotEmpty())place(label("Sohbetler",14,fog).apply{pad(8,10)})
        for((cid,title) in saved){
            val line=row()
            val text=label("",16).apply{this.text=title;maxLines=2;pad(12,10)}
            line.place(text,0,-2,1f)
            line.tap{d.dismiss();if(cid!=this@project.id)open(cid)}
            line.place(icon("trash","Sil"){
                panel("Sohbet silinsin mi?"){confirm->
                    choice("trash","Kalıcı olarak sil",title){
                        if(cid==this@project.id)open("",false)
                        chats.edit().remove(cid).apply();ui.edit().remove("draft$cid").apply()
                        confirm.dismiss();d.dismiss();project(obj)
                    }
                }
            },44,44)
            place(line);place(Space(this@project),-1,7)
        }
    }
}
fun Main.proposedFiles(text:String){
    val proj=currentProject()?:return projects()
    val files=proj.getJSONObject("files")
    val changes=proposals(text)
    panel("Dosya önerileri"){sheet->
        place(label(proj.getString("name")+" · Kaydetmeden önce içeriği incele.",14,fog).apply{pad(8,8)})
        changes.forEach{(path,body)->
            choice("code",path,if(files.has(path))"Var olan dosyayı değiştirir" else "Yeni dosya"){
                panel(path){confirm->
                    place(label("",13).apply{typeface=Typeface.MONOSPACE;this.text=body;pad(10,10);setTextIsSelectable(true)})
                    choice("save",if(files.has(path))"Üzerine yaz" else "Projeye kaydet"){
                        if(!usable(files,path))return@choice notice("Geçerli ve benzersiz bir dosya yolu yaz.")
                        files.put(path,body)
                        if(write(PR,proj)){
                            if(meta.optString("shared")==path){meta.remove("shared");persist();refresh()}
                            confirm.dismiss();sheet.dismiss();notice("Kaydedildi · "+path)
                        }
                    }
                }
            }
        }
    }
}
fun Main.exportProject(data:Intent){
    val proj=entry(PR,zipPending)?:return notice("Projeyi yeniden seç.")
    val uri=data.data?:return
    thread{
        val ok=runCatching{zipProject(proj.getJSONObject("files"),contentResolver.openOutputStream(uri)!!)}.isSuccess
        runOnUiThread{notice(if(ok)"ZIP kaydedildi." else "Kaydedilemedi.")}
    }
}

fun Main.importProject(data:Intent){
    val uri=data.data?:return
    if(uri.scheme!="content")return
    thread{
        val result=runCatching{
            val files=JSONObject()
            var size=0
            java.util.zip.ZipInputStream(contentResolver.openInputStream(uri)!!).use{zip->
                repeat(401){
                    val item=zip.nextEntry?:return@use
                    if(!item.isDirectory){
                        val path=item.name
                        require(usable(files,path) && !files.has(path))
                        val bytes=zip.bounded(400000)
                        val value=bytes.decodeToString(throwOnInvalidSequence=true)
                        size+=value.length
                        require(size<=500000 && value.length<=100000 && '\u0000' !in value)
                        files.put(path,value)
                    }
                    zip.closeEntry()
                }
                error("ZIP")
            }
            require(files.length()>0)
            JSONObject().put("id",UUID.randomUUID().toString()).put("files",files)
        }
        runOnUiThread{
            if(!isDestroyed)result.onSuccess{editInfo(PR,it)}.onFailure{notice("ZIP · UTF-8 · 500.000")}
        }
    }
}
