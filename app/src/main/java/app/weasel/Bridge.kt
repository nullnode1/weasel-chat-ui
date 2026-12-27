package app.weasel

import android.app.*
import android.content.*
import android.os.*
import android.net.Uri
import android.widget.*
import org.json.JSONObject
import java.util.concurrent.*
import java.util.UUID
import kotlin.concurrent.thread

class RunResult:BroadcastReceiver(){
    companion object{val waiting=ConcurrentHashMap<String,CompletableFuture<String>>()}
    override fun onReceive(c:Context,intent:Intent){
        val future=waiting.remove(intent.action?:return)?:return
        val b=intent.getBundleExtra("result")
        val code=b?.getInt("exitCode",-1)?:-1
        val text=listOf("errmsg","stderr","stdout").mapNotNull{b?.getString(it)}.joinToString("\n").trim()
        future.complete("exit=$code\n"+text.take(3200))
    }
}
private fun Main.waitFor(active:Research,question:(CompletableFuture<String>)->Dialog):String{
    val result=CompletableFuture<String>()
    var sheet:Dialog?=null
    runOnUiThread{
        if(job!==active && running!==active || isDestroyed)result.complete("İptal")
        else runCatching{
            sheet=question(result)
            sheet?.setOnDismissListener{result.complete("İptal")}
        }.onFailure{result.complete("İptal")}
    }
    try{
        repeat(600){
            active.ensureActive()
            try{return result.get(250,TimeUnit.MILLISECONDS)}catch(_:TimeoutException){}
        }
        return tr("Onay süresi doldu")
    }finally{runOnUiThread{sheet?.dismiss()}}
}
fun Main.executePython(active:Research,files:JSONObject,path:String,args:Array<String> = pythonArgs(files,path),target:String=""):String{
    val id=UUID.randomUUID().toString()
    val answer=CompletableFuture<String>()
    val request=Intent(this,RunResult::class.java).setAction(id)
    val callback=PendingIntent.getBroadcast(this,0,request,PendingIntent.FLAG_ONE_SHOT or (if(Build.VERSION.SDK_INT>=31)PendingIntent.FLAG_MUTABLE else 0))
    RunResult.waiting[id]=answer
    try{
        val decision=waitFor(active){result->
            panel("Termux’ta çalıştır"){d->
                place(label("Tüm proje dosyaları Termux’a kopyalanır. Kod, Termux dosyalarına ve ağa erişebilir. Yalnızca güvendiğin kodu çalıştır.",14,fog).apply{pad(10,8)})
                place(label("pkg install python\n~/.termux/termux.properties\nallow-external-apps=true",13,fog).apply{pad(10,10)})
                if(target.isNotEmpty()){
                    place(label("Derleme • $path → $target",16).apply{pad(10,12)})
                    place(label("",13).apply{text=files.getString(path);typeface=android.graphics.Typeface.MONOSPACE;setTextIsSelectable(true);pad(10,8)})
                }
                for(name in files.keys().asSequence().sorted())choice("code",name){
                    panel(name){place(label("",13).apply{text=files.getString(name);typeface=android.graphics.Typeface.MONOSPACE;setTextIsSelectable(true)})}
                }
                choice("check","Çalıştır",path){
                    if(job!==active && running!==active)return@choice
                    val cmd="com.termux.RUN_COMMAND"
                    val service=Intent(cmd).setClassName("com.termux","com.termux.app.RunCommandService")
                        .putExtra(cmd+"_PATH","/data/data/com.termux/files/usr/bin/python")
                        .putExtra(cmd+"_WORKDIR","/data/data/com.termux/files/home")
                        .putExtra(cmd+"_ARGUMENTS",args).putExtra(cmd+"_BACKGROUND",true)
                        .putExtra(cmd+"_PENDING_INTENT",callback)
                    if(packageManager.resolveService(service,0)==null)result.complete(tr("Termux bulunamadı."))
                    else{
                        pendingRun=service
                        if(checkSelfPermission("com.termux.permission.RUN_COMMAND")==0)finishTermux(true)
                        else requestPermissions(arrayOf("com.termux.permission.RUN_COMMAND"),72)
                        result.complete("run")
                    }
                    d.dismiss()
                }
                choice("close","Vazgeç"){d.dismiss()}
            }
        }
        if(decision!="run")return decision
        active.progress("Termux · "+path)
        repeat(if(target.isEmpty())360 else 2400){
            active.ensureActive()
            if(answer.isDone){
                val output=answer.get()
                if(target.isNotEmpty() && output.startsWith("exit=0\n"))return "exit=0\n"
                return waitFor(active){result->
                    panel("Terminal"){d->
                        place(label("",14).apply{text=output;pad(12,10);setTextIsSelectable(true)})
                        choice("check","Çıktıyı modele gönder","Hata varsa düzeltme denenir"){
                            result.complete(output);d.dismiss()
                        }
                        choice("close","Vazgeç"){d.dismiss()}
                    }
                }
            }
            Thread.sleep(250)
        }
        return tr("Termux · Zaman aşımı.")
    }finally{RunResult.waiting.remove(id);callback.cancel()}
}
fun Main.launchPreview(files:JSONObject,path:String):String{
    val url=Original.preview(applicationContext,files,path)
    val c=java.net.URL(url).openConnection() as java.net.HttpURLConnection
    try{
        c.connectTimeout=3000;c.readTimeout=3000;c.instanceFollowRedirects=false
        check(c.responseCode==200){"HTTP "+c.responseCode}
    }finally{c.disconnect()}
    return url
}
fun Main.previewButton(box:LinearLayout,path:String,project:JSONObject?=null){
    val button=label("Önizlemeyi aç",16,paper).apply{
        gravity=android.view.Gravity.CENTER;background=box(white,18);pad(14,12)
        tap{
            val target=project?:currentProject()?:return@tap
            val snapshot=target.getJSONObject("files")
            thread{
                val url=runCatching{PreviewSession.start(this@previewButton,snapshot,path,target.getString("id"))}
                runOnUiThread{
                    if(!isDestroyed)runCatching{startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url.getOrThrow())))}.onFailure{notice("Önizleme açılamadı.")}
                }
            }
        }
    }
    box.place(button);box.place(Space(this),-1,10);serverRow(box,(project?:currentProject())?.optString("id").orEmpty())
}

object PreviewSession{
    @Volatile var owner=""
    @Volatile var until=0L
    @Volatile var busy=false
    @Synchronized fun start(a:Main,files:JSONObject,path:String,key:String):String{
        owner=""
        val url=a.launchPreview(files,path)
        until=android.os.SystemClock.elapsedRealtime()+900000L
        owner=key
        return url
    }
    @Synchronized fun end(){
        if(owner.isEmpty())return
        com.chaquo.python.Python.getInstance().getModule("preview").callAttr("stop")
        owner=""
    }
}
fun Main.serverRow(container:LinearLayout,key:String=""){
    val bar=row().apply{background=box();pad(7,2)}
    val info=label("",14).apply{pad(6,8)}
    fun stopServer(){
        if(PreviewSession.busy)return
        PreviewSession.busy=true
        thread{
            val result=runCatching{PreviewSession.end()}
            PreviewSession.busy=false
            runOnUiThread{
                if(!isDestroyed)notice(if(result.isSuccess)"Sunucu durduruldu" else "Sunucu durdurulamadı")
            }
        }
    }
    bar.place(info,0,-2,1f)
    bar.place(icon("power","Sunucuyu durdur"){stopServer()},44,44)
    bar.tap{stopServer()}
    bar.visibility=android.view.View.GONE
    container.place(bar)
    val refresh=object:Runnable{
        override fun run(){
            if(!bar.isAttachedToWindow)return
            val remaining=(PreviewSession.until-android.os.SystemClock.elapsedRealtime())/1000
            val show=PreviewSession.owner.isNotEmpty() && remaining>=0 && (key.isBlank() || key==PreviewSession.owner)
            if(show){
                info.text=tr("Sunucuyu durdur")+"   ·   %02d:%02d".format(remaining/60,remaining%60)
                if(bar.visibility!=0){bar.visibility=0;bar.appear()}
            }else bar.visibility=android.view.View.GONE
            bar.postDelayed(this,1000)
        }
    }
    bar.addOnAttachStateChangeListener(object:android.view.View.OnAttachStateChangeListener{
        override fun onViewAttachedToWindow(v:android.view.View){v.post(refresh)}
        override fun onViewDetachedFromWindow(v:android.view.View){v.removeCallbacks(refresh)}
    })
}
