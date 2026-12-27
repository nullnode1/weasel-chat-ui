package app.weasel

import android.content.Intent
import org.json.JSONObject
import android.widget.*
import java.io.ByteArrayOutputStream
import java.util.Base64

private const val permission="com.termux.permission.RUN_COMMAND"
private const val action="com.termux.RUN_COMMAND"
private const val home="/data/data/com.termux/files/home"

fun Main.confirmRun(files:JSONObject,path:String){
    val service=Intent(action).setClassName("com.termux","com.termux.app.RunCommandService")
    val payload=runCatching{pythonArgs(files,path)}.getOrElse{return notice("Proje çok büyük. ZIP olarak dışa aktar.")}
    panel("Termux’ta çalıştır"){d->
        val help=label("Tüm proje dosyaları Termux’a kopyalanır. Kod, Termux dosyalarına ve ağa erişebilir. Yalnızca güvendiğin kodu çalıştır.",15).apply{pad(10,10)}
        place(help)
        place(label("Termux  ·  pkg install python\n~/.termux/termux.properties\nallow-external-apps=true\ntermux-reload-settings",14,fog).apply{pad(10,12);setTextIsSelectable(true)})
        place(label("",13,fog).apply{text=files.keys().asSequence().sorted().joinToString("\n");pad(10,10)})
        choice("code","Çalıştır",path){
            if(packageManager.resolveService(service,0)==null)return@choice notice("Termux bulunamadı.")
            d.dismiss()
            pendingRun=service.putExtra(action+"_PATH","/data/data/com.termux/files/usr/bin/python")
                .putExtra(action+"_WORKDIR",home).putExtra(action+"_BACKGROUND",false)
                .putExtra(action+"_SESSION_ACTION","0").putExtra(action+"_ARGUMENTS",payload)
            if(checkSelfPermission(permission)==0)finishTermux(true) else requestPermissions(arrayOf(permission),72)
        }
        choice("close","Vazgeç"){d.dismiss()}
    }
}
fun Main.finishTermux(granted:Boolean){
    val intent=pendingRun?:return
    pendingRun=null
    fun fail(s:String){
        RunResult.waiting.values.forEach{it.complete(s)}
        notice(s)
    }
    if(!granted)return fail("Termux izni gerekli.")
    runCatching{check(startService(intent)!=null)}.onFailure{fail("Termux başlatılamadı.")}
}
