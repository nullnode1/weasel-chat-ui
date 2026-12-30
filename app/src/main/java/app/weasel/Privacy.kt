package app.weasel

import android.view.WindowManager
import android.content.SharedPreferences
import org.json.JSONObject
import kotlin.concurrent.thread

private const val PREFIX="sealed1:"
fun locked(text:String)=PREFIX+Vault.seal(text)
fun unlocked(text:String)=if(text.startsWith(PREFIX))Vault.open(text.removePrefix(PREFIX)) else text
fun Main.protect(){
    if(opt("shield",false))window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
}
fun Main.migrateStorage(){
    // Preserve A1/A2 data on any key or verification failure.
    fun migrate(p:SharedPreferences,filter:(String)->Boolean){
        val old=p.all.filter{filter(it.key) && it.value is String && !(it.value as String).startsWith(PREFIX)}
        if(old.isEmpty())return
        val editor=p.edit()
        for((k,v) in old){
            val enc=locked(v as String)
            check(unlocked(enc)==v)
            editor.putString(k,enc)
        }
        editor.apply()
    }
    runCatching{
        migrate(chats){true}
        migrate(ui){it.startsWith("draft") && it!="drafts"}
    }.onFailure{notice("Eski kayıtlar şifrelenemedi. Özgün kayıtlar korundu.")}
}
fun Main.writeChat(key:String,obj:JSONObject){
    runCatching{chats.edit().putString(key,locked(obj.toString())).apply()}
        .onFailure{notice("Sohbet şifrelenemedi, değişiklik kaydedilmedi.")}
}
fun Main.exportOriginal(url:String="",content:String=""){
    notice("Belge hazırlanıyor…")
    thread{
        val text=runCatching {
            val args=if(url.isEmpty())JSONObject().put("content",content).put("topic","WeaselUI") else JSONObject().put("url",url)
            Original.invoke(applicationContext,if(url.isEmpty())"save_report" else "snapshot_page",args)
        }.getOrNull()
        runOnUiThread {
            if(isDestroyed)return@runOnUiThread
            if(!text.isNullOrBlank())save(text)
            else if(content.isNotEmpty())save(content) else notice("Sayfa okunamadı.")
        }
    }
}
