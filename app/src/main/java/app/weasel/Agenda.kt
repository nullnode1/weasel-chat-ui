package app.weasel

import android.app.*
import android.content.*
import android.media.*
import android.net.Uri
import android.os.Build
import org.json.JSONObject
import java.time.*
import java.util.UUID

data class Event(val at:LocalDateTime,val title:String,val alarm:Boolean,val key:String=UUID.randomUUID().toString(),val done:Boolean=false,val agent:String="",val result:String=""){
    val task get()=agent.isNotEmpty()
    val label get()=when{task->"Ajan görevi";alarm->"Alarm";else->"Hatırlatıcı"}
    val instant get()=at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val channel get()=if(alarm)"weasel_alarm" else "weasel_calendar"
    fun encode()=locked(JSONObject().put("title",title).put("at",at.toString()).put("alarm",alarm).put("done",done).put("agent",agent).put("result",result).toString())
}
private val Context.agenda get()=getSharedPreferences("agenda_v1",0)
private val Context.scheduler get()=getSystemService(AlarmManager::class.java)
private val Context.notifications get()=getSystemService(NotificationManager::class.java)
fun Context.exactTimes()=Build.VERSION.SDK_INT<31 || scheduler.canScheduleExactAlarms()
fun Context.events()=agenda.all.mapNotNull{(key,value)->runCatching{
    val obj=JSONObject(unlocked(value as String))
    Event(LocalDateTime.parse(obj.getString("at")),obj.getString("title"),obj.getBoolean("alarm"),key,obj.optBoolean("done"),obj.optString("agent"),obj.optString("result"))
}.getOrNull()}.sortedBy{it.at}
private const val FLAGS=PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
private fun Context.eventAction(e:Event,action:String)=PendingIntent.getBroadcast(this,0,
    Intent(this,AgendaReceiver::class.java).setAction(action).setData(Uri.parse("weasel://agenda/"+e.key)),FLAGS)
private fun Context.eventScreen(e:Event)=PendingIntent.getActivity(this,0,
    Intent(this,Main::class.java).setAction("app.weasel.EVENT").setData(Uri.parse("weasel://agenda/"+e.key))
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),FLAGS)
fun Context.channelReady(e:Event):Boolean{
    val channel=NotificationChannel(e.channel,tr(if(e.alarm)"Alarm" else "Takvim"),NotificationManager.IMPORTANCE_HIGH)
    channel.enableVibration(true)
    if(e.alarm)channel.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
    notifications.createNotificationChannel(channel)
    return notifications.areNotificationsEnabled() && notifications.getNotificationChannel(e.channel)?.importance!=NotificationManager.IMPORTANCE_NONE
}
private fun Context.arm(e:Event){
    val op=eventAction(e,"fire")
    when{
        e.alarm->scheduler.setAlarmClock(AlarmManager.AlarmClockInfo(e.instant,eventScreen(e)),op)
        exactTimes()->scheduler.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,e.instant,op)
        else->scheduler.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,e.instant,op)
    }
}
fun Context.saveEvent(e:Event){
    require(e.instant>System.currentTimeMillis())
    val old=agenda.getString(e.key,null)
    check(agenda.edit().putString(e.key,e.encode()).commit())
    try{arm(e)}catch(ex:Exception){
        agenda.edit().putString(e.key,old).commit()
        throw ex
    }
    cancelTask(e)
    notifications.cancel(e.key,92)
    notifications.cancel(e.key,91)
}
fun Context.removeEvent(e:Event){
    scheduler.cancel(eventAction(e,"fire"))
    cancelTask(e)
    notifications.cancel(e.key,92)
    notifications.cancel(e.key,91)
    agenda.edit().remove(e.key).apply()
}
fun Context.finishTask(e:Event,response:String?){
    val id="task-"+java.util.UUID.randomUUID()
    val saved=runCatching{
        require(!response.isNullOrBlank())
        val chat=JSONObject().put("agent",e.agent).put("updated",System.currentTimeMillis())
            .put("items",org.json.JSONArray().put(msg("user",e.title)).put(msg("assistant",response)))
        getSharedPreferences("chats",0).edit().putString(id,locked(chat.toString())).commit()
    }.getOrDefault(false)
    val finished=e.copy(done=true,result=if(saved)id else "")
    agenda.edit().putString(e.key,finished.encode()).commit()
    deliver(finished,response)
}
private fun Context.eventDetails(e:Event):String{
    val agent=if(e.task)runCatching{
        JSONObject(unlocked(getSharedPreferences("studio-agent",0).getString(e.agent,"")!!)).optString("name")
    }.getOrNull().orEmpty() else ""
    return listOf(agent,e.at.format(java.time.format.DateTimeFormatter.ofPattern("d MMM · HH:mm",localeForUi())))
        .filter{it.isNotBlank()}.joinToString(" · ")
}
fun Context.taskStatus(e:Event,status:String){
    if(!opt("live",true))return
    runCatching{
        if(!channelReady(e))return
        notifications.createNotificationChannel(NotificationChannel("weasel_work",tr("Canlı bildirimler"),NotificationManager.IMPORTANCE_LOW))
        val note=Notification.Builder(this,"weasel_work")
            .setSmallIcon(resources.getIdentifier("notice","drawable",packageName))
            .setContentTitle(tr(e.label)+" · "+tr(status))
            .setContentText(e.title).setSubText(eventDetails(e))
            .setStyle(Notification.BigTextStyle().bigText(e.title+"\n"+eventDetails(e)))
            .setContentIntent(eventScreen(e)).setVisibility(Notification.VISIBILITY_PRIVATE)
            .setOnlyAlertOnce(true).setProgress(0,0,true)
            .setOngoing(true).setTimeoutAfter(600000).build()
        notifications.notify(e.key,92,note)
    }
}
private fun Context.deliver(e:Event,response:String?=null){
    if(e.task && !e.done){
        if(System.currentTimeMillis()-e.instant>86400000L)finishTask(e,null)
        else runCatching{queueTask(e)}.onFailure{finishTask(e,null)}
        return
    }
    if(!channelReady(e))return
    notifications.cancel(e.key,92)
    val preview=when{
        !e.task->""
        e.result.isEmpty()->tr("Ajanı ve bağlantıyı kontrol edip görevi yeniden planla.")
        else->response.orEmpty().replace(Regex("""<svg[\s\S]*?</svg>"""),"").replace(Regex("""\s+""")," ").trim().take(260)
    }
    val body=listOf(e.title,eventDetails(e),preview).filter{it.isNotBlank()}.joinToString("\n")
    val builder=Notification.Builder(this,e.channel)
        .setContentTitle(tr(if(e.task)if(e.result.isEmpty())"Yanıt alınamadı" else "Yanıt alındı" else e.label)+" · WeaselUI")
        .setContentText(e.title).setSubText(eventDetails(e)).setStyle(Notification.BigTextStyle().bigText(body))
        .setSmallIcon(resources.getIdentifier("notice","drawable",packageName))
        .setCategory(if(e.alarm)Notification.CATEGORY_ALARM else Notification.CATEGORY_REMINDER)
        .setVisibility(Notification.VISIBILITY_PRIVATE)
        .setContentIntent(eventScreen(e)).setAutoCancel(true)
    if(e.task)builder.addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?,tr(if(e.result.isEmpty())"Takvim" else "Yanıtı aç"),eventScreen(e)).build())
    if(!e.task)builder.addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?,tr("5 dk ertele"),eventAction(e,"snooze")).build())
    builder.addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?,tr("Kapat"),eventAction(e,"dismiss")).build())
    if(e.alarm)builder.setTimeoutAfter(120000)
    val note=builder.build()
    if(e.alarm)note.flags=note.flags or Notification.FLAG_INSISTENT
    notifications.notify(e.key,91,note)
    agenda.edit().putString(e.key,e.copy(done=true).encode()).apply()
}
fun Context.restoreAgenda(){
    val now=System.currentTimeMillis()
    for(e in events().filterNot{it.done})runCatching{
        when{
            e.instant>now->arm(e)
            e.task->deliver(e)
            now-e.instant < (if(e.alarm)120000L else 86400000L)->deliver(e)
            else->agenda.edit().putString(e.key,e.copy(done=true).encode()).apply()
        }
    }
}
class AgendaReceiver:BroadcastReceiver(){
    override fun onReceive(ctx:Context,intent:Intent){
        if(intent.action !in setOf("fire","dismiss","snooze")){ctx.restoreAgenda();return}
        val e=ctx.events().find{it.key==intent.data?.lastPathSegment}?:return
        runCatching{
            when(intent.action){
                "dismiss"->ctx.notifications.cancel(e.key,91)
                "snooze"->if(e.done && !e.task)ctx.saveEvent(e.copy(at=LocalDateTime.now().plusMinutes(5),done=false))
                "fire"->if(!e.done){
                    if(e.instant>System.currentTimeMillis()+1000)ctx.arm(e) else ctx.deliver(e)
                }
            }
        }
    }
}
