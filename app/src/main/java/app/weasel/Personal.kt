package app.weasel
import android.text.InputType
import android.widget.*
import org.json.*
import java.util.Locale
import java.util.UUID

private val Main.notes get()=getSharedPreferences("notes",0)
private fun Main.memories()=notes.all.mapNotNull{(key,value)->runCatching{key to unlocked(value.toString())}.getOrNull()}
fun Main.rememberPreference(q:String){
    if(!opt("memory") || !stablePreference(q))return
    val entries=memories()
    if(entries.size>=24 || entries.any{it.second.equals(q,true)})return
    runCatching{notes.edit().putString(UUID.randomUUID().toString(),locked(q)).apply()}.onSuccess{notice("Hafızaya kaydedildi")}
}
fun Main.recall(q:String):String{
    if(!opt("memory"))return ""
    val tokens=q.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter{it.length>3}
    return memories().map{it.second}.filter{m->tokens.any{m.contains(it,true)} || universal(m) || m.startsWith("Not: ")}.take(4).joinToString("\n")
}
fun Main.memoryMenu(){
    panel("Hafıza"){d->
        choice("check","Otomatik hafıza",selected=opt("memory")){
            ui.edit().putBoolean("memory",!opt("memory")).apply();d.dismiss();memoryMenu()
        }
        place(label("Kısa tercihleri cihazda saklar. İlgili notlar seçili modele gönderilir. Sohbetten bağımsızdır.",14,fog).apply{pad(12,10)})
        choice("plus","Not ekle"){
            panel("Not ekle"){ask->
                val note=field("Tercih").apply{background=box()};place(note)
                choice("save","Kaydet"){
                    val text=note.text.toString().trim()
                    if(text.length !in 2..180 || notes.all.size>=24)return@choice notice("24 × 180")
                    notes.edit().putString(UUID.randomUUID().toString(),locked("Not: "+text)).apply()
                    ask.dismiss();d.dismiss();memoryMenu()
                }
            }
        }
        fun remove(key:String){
            panel("Kalıcı olarak sil?"){ask->
                choice("trash","Sil"){
                    if(key=="")notes.edit().clear().apply() else notes.edit().remove(key).apply()
                    ask.dismiss();d.dismiss();memoryMenu()
                }
            }
        }
        for((key,value) in memories())choice("trash",value){remove(key)}
        if(notes.all.isNotEmpty())choice("trash","Tümünü sil"){remove("")}
    }
}
fun Main.usage(){
    val today=java.time.LocalDate.now()
    val agents=entries("agent").associateBy{it.getString("id")}
    val ledger=getSharedPreferences("ledger",0)
    panel("Kullanım"){
        val tabs=row().apply{background=box(dark,18);pad(4,4)}
        val content=column()
        place(tabs);place(content)
        val names=listOf("Son gün","Son 3 gün","Son 1 ay")
        fun draw(index:Int){
            ui.edit().putInt("period",index).apply()
            for(i in names.indices)(tabs.getChildAt(i) as TextView).apply{
                background=if(i==index)box(white,15) else null
                setTextColor(if(i==index)paper else fog)
            }
            val rows=agentRows(ledger.all,today,index)
            content.removeAllViews()
            val start=usageWindow(today,index)
            content.place(label(if(start==today.toString())start else "$start  —  $today",13,fog).apply{pad(9,14)})
            fun card(title:String,items:List<JSONObject>,total:Boolean=false){
                val card=column().apply{background=box(if(total)tone(0xff252525.toInt()) else dark,18);pad(15,14)}
                card.place(label("",15).apply{text=title;typeface=android.graphics.Typeface.DEFAULT_BOLD})
                card.place(label(items.sumOf{it.optLong("tokens")}.toString()+" token",if(total)24 else 19).apply{pad(0,5)})
                card.place(label(tr("Giriş / çıkış")+"    "+items.sumOf{it.optLong("in")}+" / "+items.sumOf{it.optLong("out")},14,fog))
                for((k,t) in listOf("cost" to "Bildirilen","estimate" to "Tahmini")){
                    if(items.any{it.has(k)})card.place(label(tr(t)+"   "+String.format(Locale.US,"$%.6f",items.sumOf{it.optDouble(k,0.0)}),15))
                }
                val missing=items.sumOf{it.optLong("unknown")}
                if(missing>0 || items.none{it.has("cost") || it.has("estimate")})card.place(label(tr("Ücret bilinmiyor")+if(missing>0)" · $missing" else "",13,fog))
                card.place(label(tr("API yanıtı")+"  "+items.sumOf{it.optLong("requests")}+"    ·    "+tr("HTTP hatası")+"  "+items.sumOf{it.optLong("errors")},13,fog).apply{pad(0,4)})
                content.place(card);content.place(Space(this@usage),-1,12)
            }
            if(rows.isEmpty())content.place(label("Bu dönemde kullanım yok.",15,fog).apply{pad(8,15)})
            else{
                card(tr("Toplam"),rows.values.flatten(),true)
                for((key,list) in rows.entries.sortedByDescending{e->e.value.sumOf{it.optLong("tokens")}}){
                    card(agents[key]?.optString("name")?:if(key=="legacy")tr("Önceki kayıtlar") else tr("Silinen ajan")+" · "+key.take(6),list)
                }
            }
        }
        names.forEachIndexed{i,t->tabs.place(label(t,14).apply{gravity=android.view.Gravity.CENTER;tap{draw(i)}},0,44,1f)}
        draw(ui.getInt("period",0).coerceIn(0,2))
    }
}
