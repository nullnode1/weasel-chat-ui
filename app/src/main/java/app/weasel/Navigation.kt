package app.weasel

import android.app.*
import app.weasel.studio24.BuildConfig
import android.content.Intent
import android.net.Uri
import android.view.*
import android.widget.*
import android.graphics.*
import org.json.*
import java.text.SimpleDateFormat
import java.util.*

fun Main.quickModel(){
    if(job!=null)return notice("Önce etkin yanıtı durdur.")
    panel("Ajanlar"){sheet->
        val agents=entries("agent")
        if(agents.isEmpty()){
            place(label("Henüz bir ajan oluşturmadınız.",16,fog).apply{pad(12,16)})
            choice("plus","Ajan oluştur"){sheet.dismiss();editInfo("agent")}
        }
        for(agent in agents){
            val key=agent.getString("id")
            val line=row().apply{pad(12,10);background=box(if(key==meta.optString("agent"))dark else Color.TRANSPARENT,16)}
            line.place(agentImage(agent.optString("photo"))?:icon("bot",agent.optString("name")){}.apply{isClickable=false;pad(6,6)},40,40)
            line.place(label("",16).apply{text=agent.getString("name");pad(12,4)},0,-2,1f)
            fun choose(){sheet.dismiss();selectEntry("agent",key);heading.appear()}
            if(key==meta.optString("agent"))line.place(icon("check","Seçili"){choose()},40,40)
            line.tap{choose()}
            line.setOnLongClickListener {
                panel("Ajanlar"){menu->
                    choice("edit","Ajanı düzenle"){menu.dismiss();sheet.dismiss();editInfo("agent",agent)}
                    choice("trash","Sil"){menu.dismiss();confirmRemoval("agent",agent){sheet.dismiss()}}
                }
                true
            }
            place(line);place(Space(this@quickModel),-1,8)
        }
    }
}
fun Main.options(){
    panel("Ayarlar"){d->
        choice("user","Yerel hesap",displayName()){d.dismiss();account()}
        choice("usage","Kullanım"){d.dismiss();usage()}
        choice("memory","Hafıza"){d.dismiss();memoryMenu()}
        choice("appearance","Tema",if(light)"Açık" else "Karanlık"){d.dismiss();themeMenu()}
        choice("bell","Canlı bildirimler",if(alertsEnabled())"Etkin" else "Kapalı"){d.dismiss();notificationMenu()}
        for((key,icon) in listOf("Model ve API" to "chip","Yanıtlar" to "chat","Diller" to "language","Deneyim" to "tune","Gizlilik" to "shield")){
            val hint=when(key){
                "Model ve API"->settings.caption
                "Diller"->languages[ui.getInt("locale",0)]
                "Yanıtlar"->tr("İşlem adımlarını göster")
                "Deneyim"->tr("Yazı boyutu")+" · "+tr("Dokunsal geri bildirim")
                else->tr("Taslakları sakla")+" · "+tr("Sohbetleri sil")
            }
            choice(icon,key,hint){d.dismiss();category(key)}
        }
        choice("info","Hakkında","WeaselUI  ·  "+BuildConfig.VERSION_NAME){d.dismiss();info()}
    }
}
private fun Main.openLink(url:String){
    runCatching{startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}.onFailure{notice("İşlem gerçekleştirilemedi.")}
}
fun Main.info(){
    panel("Hakkında"){d->
        val card=column().apply{
            background=box(dark,22)
            gravity=Gravity.CENTER_HORIZONTAL
            pad(18,20)
        }
        card.place(ImageView(this@info).apply{
            setImageDrawable(applicationInfo.loadIcon(packageManager))
        },64,64)
        card.place(label("WeaselUI",23).apply{
            typeface=Typeface.DEFAULT_BOLD
            gravity=Gravity.CENTER
            pad(0,6)
        })
        card.place(label("v"+BuildConfig.VERSION_NAME+"  ·  #"+BuildConfig.VERSION_CODE,13,fog).apply{
            gravity=Gravity.CENTER
        })
        card.place(label("Kendi ajanlarını oluştur, sesli sohbet et ve internette araştırma yap.",15).apply{
            gravity=Gravity.CENTER
            setPadding(0,dp(14),0,0)
        })
        place(card)
        place(Space(this@info),-1,14)
        val repo="https://github.com/nullnode1/weasel-chat-ui"
        choice("code","Kaynak kodu","nullnode1/weasel-chat-ui"){d.dismiss();openLink(repo)}
        choice("user","Geliştirici","@nullnode1"){d.dismiss();openLink("https://github.com/nullnode1")}
        choice("paper","Lisans","GNU GPL v3"){d.dismiss();openLink(repo+"/blob/main/LICENSE")}
    }
}
val efforts=listOf("Varsayılan","Düşük","Orta","Yüksek")
fun Main.category(keyName:String){
    panel(keyName){d->
        if(keyName=="Model ve API"){
        choice("bot","Ajanlar",currentAgent()?.optString("name").orEmpty().ifBlank{tr("Ajan seç")}){d.dismiss();agents()}
        choice("layers","Model bağlantısı",settings.caption+"   ·   "+settings.p.getString("id","").orEmpty()){d.dismiss();settingsMenu()}

        }
        fun pick(key:String,title:String,items:List<String>,default:Int){
            val current=ui.getInt(key,default)
            choice("tune",title,items[current]){
                d.dismiss()
                panel(title){inner->
                    items.forEachIndexed{i,t->choice("layers",t,selected=current==i){
                        ui.edit().putInt(key,i).apply();inner.dismiss();refreshMessages();category(keyName)
                    }}
                }
            }
        }
        if(keyName=="Deneyim")pick("size","Yazı boyutu",listOf("Küçük","Normal","Büyük"),1)
        if(keyName=="Diller"){
        choice("globe","Uygulama dili",languages[ui.getInt("locale",0)]){d.dismiss();languagePanel(true)}
        choice("chat","Yanıt dili",replyNames[ui.getInt("language",0)]){d.dismiss();languagePanel(false)}
        }
        fun toggle(name:String,key:String,def:Boolean=true){
            val line=row()
            val control=Switch(this@category).apply{isChecked=opt(key,def);contentDescription=tr(name)}
            line.place(label(name,16).apply{pad(12,6)},0,-2,1f);line.place(control,60,46)
            control.setOnCheckedChangeListener{_,on->
                val edit=ui.edit().putBoolean(key,on)
                if(key=="shield")d.dismiss()
                if(key=="drafts" && !on)ui.all.keys.filter{it.startsWith("draft") && it!="drafts"}.forEach{edit.remove(it)}
                edit.apply();protect();refreshMessages()
            }
            line.tap{control.toggle()};place(line);place(Space(this@category),-1,6)
        }
        if(keyName=="Yanıtlar"){

        toggle("İşlem adımlarını göster","steps")

        }
        if(keyName=="Deneyim"){
        toggle("Dokunsal geri bildirim","haptic")
        toggle("Geçiş animasyonları","motion")
        toggle("Son sohbeti aç","resume")

        }
        if(keyName=="Gizlilik"){
        toggle("Ekran görüntülerini engelle","shield",false)
        toggle("Önceki mesajları modele gönder","context")
        toggle("Taslakları sakla","drafts")
        choice("trash","Sohbetleri sil"){d.dismiss();deletion()}
        }
    }
}
fun Main.toolsMenu(){
    panel("Ekle"){d->
        if(!currentAgent().webOnly()){
            place(label("Görsel kotası yok. Diğer dosyalar en fazla 6 adet ve dosya başına 10 MB. Model sınırları geçerlidir.",13,fog).apply{pad(12,8)})
            choice("book","Kütüphane"){d.dismiss();libraryPanel()}
            choice("paper","Dosya yükle","ZIP · PDF · DOCX · SVG · TXT"){d.dismiss();pickFile(false)}
            choice("gallery","Görsel yükle","Görsel destekli model gerektirir"){d.dismiss();pickFile(true)}
        }
        if(webEnabled())choice("lens","Web sayfasını kaydet","Sayfanın metnini Markdown olarak al"){
            d.dismiss();panel("Sayfayı kaydet"){sheet->
                val url=field("https://…").apply{background=box()}
                place(url);choice("save","Kaydet"){
                    val value=url.text.toString().trim()
                    if(value.startsWith("https://")){sheet.dismiss();exportOriginal(url=value)}
                    else notice("HTTPS bağlantısı gerekli.")
                }
            }
        }
        choice("import_chat","Sohbet içe aktar","Markdown (.md)"){d.dismiss();importPicker()}
        choice("save","Sohbeti dışa aktar","Markdown belgesi"){d.dismiss();report(messages)}
        choice("edit","Yeni sohbet"){d.dismiss();open("")}
    }
}
fun Main.report(items:JSONArray){
    if(items.length()==0)return notice("Sohbet boş.")
    exportOriginal(content=(0 until items.length()).joinToString("\n\n"){
        val m=items.getJSONObject(it)
        (if(m.getString("role")=="user")"## Sen" else "## WeaselUI")+"\n\n"+m.getString("content")
    })
}
fun Main.pickMode(value:String){
    mode=value
    ui.edit().putString("mode",mode).apply()
    modeButton.appear()
    refresh();persist()
}
fun Main.chooseMode(){
    if(job!=null)return
    panel("Çalışma modu"){d->
        val notes=listOf("Sohbet et, yazı yaz veya dosya incele. Web kapalı.","Web gerekip gerekmediğine model karar verir.","Güncel bilgileri internette ara.","Birden fazla kaynağı oku ve karşılaştır.")
        modes.entries.forEachIndexed{i,e->
            if(i<2 && currentAgent().webOnly())return@forEachIndexed
            if(i>=2 && !webEnabled())return@forEachIndexed
            choice(symbols[i],listOf("Hızlı sohbet","Otomatik","Web araması","Derin araştırma")[i],if(i==1 && !webEnabled())"Web kapalı" else notes[i],mode==e.key){
                pickMode(e.key);d.dismiss()
            }
        }
        if(!currentAgent().webOnly() && !canChat())choice("tune","Model bağla","Şu an yalnızca web sonuçları gösteriliyor."){d.dismiss();settingsMenu()}
    }
}
fun Main.history(){
    panel("WeaselUI",true){d->
        val search=field("Sohbetlerde ara").apply{background=box(tone(0xff212121.toInt()),17)}
        place(search,-1,50);place(Space(this@history),-1,12)
        val menuItems=column()
        menuItems.choice("edit","Yeni sohbet"){d.dismiss();open("")}
        menuItems.choice("bot","Ajanlar"){d.dismiss();agents()}
        menuItems.choice("book","Kütüphane"){d.dismiss();libraryPanel()}
        menuItems.choice("calendar","Takvim"){d.dismiss();openAgenda()}
        menuItems.choice("alarm","Alarm"){d.dismiss();openAgenda(true)}
        menuItems.choice("stopwatch","Kronometre"){d.dismiss();openWatch()}
        val list=column()
        val content=column().apply{place(menuItems);place(list)}
        val scroll=ScrollView(this@history).apply{addView(content)}
        place(scroll,-1,0,1f)
        val accountRow=row().apply{pad(10,10);tap{d.dismiss();account()}}
        accountRow.place(accountAvatar(18),42,42)
        accountRow.place(label("").apply{text=displayName().ifBlank{tr("Yerel hesap")};pad(9,3)},0,-2,1f)
        place(accountRow)
        var down=0f
        scroll.setOnTouchListener {_,e->
            if(e.action==MotionEvent.ACTION_DOWN)down=e.rawX
            if(e.action==MotionEvent.ACTION_UP && down-e.rawX>dp(70))d.dismiss()
            false
        }
        val rows=chats.all.mapNotNull{(k,v)->runCatching{k to JSONObject(unlocked(v.toString()))}.getOrNull()}
            .sortedWith(compareByDescending<Pair<String,JSONObject>>{it.second.optBoolean("pinned")}.thenByDescending{it.second.optLong("updated",it.first.toLongOrNull()?:0)})
        fun draw(filter:String){
            list.removeAllViews()
            val date=SimpleDateFormat("d MMMM",localeForUi())
            var last=""
            for((key,obj) in rows){
                val items=obj.optJSONArray("items")?:continue
                val title=obj.optString("title").ifBlank{items.optJSONObject(0)?.optString("content").orEmpty().take(75)}
                if(!title.contains(filter,true) && !items.toString().contains(filter,true))continue
                val pinned=obj.optBoolean("pinned")
                val day=if(pinned)"Sabitlenenler" else date.format(Date(obj.optLong("updated",key.toLongOrNull()?:0)))
                if(day!=last){last=day;list.place(label(day,13,fog).apply{pad(12,10)})}
                val line=row()
                if(key==this@history.id)line.background=box(tone(0xff292929.toInt()),16)
                fun change(){
                    if(key==this@history.id){
                        meta.put("pinned",obj.optBoolean("pinned"))
                        if(obj.has("title"))meta.put("title",obj.getString("title"))
                        persist();refresh()
                    } else writeChat(key,obj)
                    d.dismiss();history()
                }
                fun menu(){
                    panel("Sohbet seçenekleri"){sheet->
                        choice("pin",if(pinned)"Sabitlemeyi kaldır" else "Sabitle"){
                            sheet.dismiss();obj.put("pinned",!pinned);change()
                        }
                        choice("edit","Adını değiştir"){
                            sheet.dismiss()
                            panel("Sohbet adı"){nameSheet->
                                val edit=field("Başlık",title).apply{background=box()}
                                place(edit);choice("check","Kaydet"){
                                    val value=edit.text.toString().trim().take(90)
                                    if(value.isNotEmpty()){nameSheet.dismiss();obj.put("title",value);change()}
                                }
                            }
                        }
                        choice("save","Dışa aktar"){sheet.dismiss();report(items)}
                        choice("trash","Sil"){
                            sheet.dismiss()
                            panel("Sohbet silinsin mi?"){confirm->
                                choice("trash","Kalıcı olarak sil",title.take(60)){
                                    confirm.dismiss();d.dismiss()
                                    if(this@history.id==key)open("",false)
                                    chats.edit().remove(key).apply();ui.edit().remove("draft$key").apply();history()
                                }
                            }
                        }
                    }
                }
                line.place(label(title,15).apply{setSingleLine();ellipsize=android.text.TextUtils.TruncateAt.END;pad(12,6)},0,-2,1f)
                line.place(icon("more","Sohbet seçenekleri"){menu()},46,46)
                line.tap{d.dismiss();if(key!=this@history.id)open(key)}
                line.setOnLongClickListener {menu();true}
                list.place(line);list.place(Space(this@history),-1,5)
            }
            if(list.childCount==0)list.place(label(if(filter.isBlank())"Henüz sohbet yok" else "Sonuç bulunamadı",15,fog).apply{pad(12,20)})
        }
        search.watch{
            menuItems.visibility=if(it.isBlank())View.VISIBLE else View.GONE
            draw(it);scroll.scrollTo(0,0)
        };draw("")
    }
}