package app.weasel

import android.app.job.*
import android.content.*
import android.os.*
import org.json.*
import kotlin.concurrent.thread

private val Context.jobs get()=getSystemService(JobScheduler::class.java)
private val Event.jobId get()=key.hashCode() and Int.MAX_VALUE
fun Context.cancelTask(e:Event){
    if(e.task && jobs.getPendingJob(e.jobId)?.extras?.getString("event")==e.key)jobs.cancel(e.jobId)
}
fun Context.queueTask(e:Event){
    val existing=jobs.getPendingJob(e.jobId)
    if(existing!=null){
        check(existing.extras.getString("event")==e.key)
        return
    }
    val job=JobInfo.Builder(e.jobId,ComponentName(this,Scheduled::class.java))
        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true)
        .setExtras(PersistableBundle().apply{putString("event",e.key)}).build()
    check(jobs.schedule(job)==JobScheduler.RESULT_SUCCESS)
    taskStatus(e,"Sırada")
}

class Scheduled:JobService(){
    private val running=mutableMapOf<Int,Research>()
    override fun onStopJob(p:JobParameters):Boolean{
        running.remove(p.jobId)?.apply{stopped=true;connection?.disconnect()}
        return true
    }
    override fun onStartJob(p:JobParameters):Boolean{
        val e=events().find{it.key==p.extras.getString("event") && it.task && !it.done}?:return false
        if(e.instant>System.currentTimeMillis()){restoreAgenda();return false}
        val worker=runCatching{prepare(e)}.getOrElse{
            finishTask(e,null)
            return false
        }
        running[p.jobId]=worker
        taskStatus(e,"Çalışıyor")
        thread{
            val response=runCatching{
                val prompt=assets.open("prompts/"+worker.mode+".md").bufferedReader().use{it.readText()}
                worker.run(e.title,JSONArray(),prompt+"\nExecute this saved request now. Give the result directly.")
            }.getOrNull()
            Handler(Looper.getMainLooper()).post{
                if(running[p.jobId]!==worker)return@post
                running.remove(p.jobId)
                if(events().contains(e))finishTask(e,response)
                jobFinished(p,false)
            }
        }
        return true
    }
    private fun prepare(e:Event):Research{
        val a=JSONObject(unlocked(requireNotNull(getSharedPreferences("studio-agent",0).getString(e.agent,null))))
        val settings=getSharedPreferences("settings",0)
        val model=if(a.webOnly())null else{
            val provider=a.optString("provider").ifBlank{settings.getString("provider","").orEmpty()}
            val id=if(a.optString("provider").isBlank())settings.getString("id","").orEmpty() else a.optString("model")
            Model(requireNotNull(settings.getString("address."+provider,null)),id,
                Vault.open(requireNotNull(settings.getString("key."+provider,null))),provider=="claude")
        }
        var last=""
        return Research(model,a.modeForAgent("normal"),""){stage->
            val label=when{
                stage.startsWith("Aranıyor")->"Web araması"
                stage.startsWith("Sayfa okunuyor")->"Sayfa okunuyor"
                stage.startsWith("Model yanıtı")->"Model yanıtı bekleniyor"
                else->""
            }
            if(label.isNotBlank() && last!=label){
                last=label
                Handler(Looper.getMainLooper()).post{if(running.containsKey(e.key.hashCode() and Int.MAX_VALUE))taskStatus(e,label)}
            }
        }.apply{
            backend=searchBackend(a.optString("search"))
            if(backend=="tavily")tavilyKey=Vault.open(a.getString("tavilyKey"))
            if(backend!="off")engine={name,args->Original.invoke(applicationContext,name,args)}
            language=replyCodes[ui.getInt("language",0)]
            wikiLang=localeForUi().language
            personal=a.optString("prompt")
            tokenLimit=a.optInt("tokens").coerceIn(0,1000000)
            effort=a.optInt("effort").coerceIn(0,3)
            showSources=a.optBoolean("sources",true)
            observe={Meter.record(applicationContext,e.agent,it,a.optString("inPrice").toDoubleOrNull(),a.optString("outPrice").toDoubleOrNull())}
        }
    }
}
