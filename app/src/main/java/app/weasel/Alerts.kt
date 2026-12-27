package app.weasel

import android.app.*
import android.content.*
import android.os.Build
import android.view.View
import android.widget.*

private const val ID=71
private const val CHANNEL="weasel_work"
private const val POST="android.permission.POST_NOTIFICATIONS"
private val Main.manager get()=getSystemService(NotificationManager::class.java)

fun Main.alertsEnabled()=opt("live",true) && manager.areNotificationsEnabled() &&
    (Build.VERSION.SDK_INT<33 || checkSelfPermission(POST)==0) &&
    manager.getNotificationChannel(CHANNEL)?.importance!=NotificationManager.IMPORTANCE_NONE

fun Main.notificationMenu(){
    panel("Canlı bildirimler"){d->
        place(label("Bildirimde yalnızca işlem türü ve ilerleme gösterilir.",14,fog).apply{pad(12,8)})
        choice("bell","Etkin",selected=alertsEnabled()){
            d.dismiss()
            if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(POST)!=0){
                requestPermissions(arrayOf(POST),79)
            }else{
                ui.edit().putBoolean("live",true).apply()
                if(!alertsEnabled())systemNotifications()
                else if(job!=null)alert(tr("Çalışıyor"))
            }
        }
        choice("close","Kapalı",selected=!alertsEnabled()){
            ui.edit().putBoolean("live",false).apply();clearAlert();d.dismiss()
        }
        choice("tune","Android"){d.dismiss();systemNotifications()}
    }
}
private fun Main.systemNotifications(){
    runCatching{startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,packageName))}
}
fun Main.clearAlert(){manager.cancel(ID)}
fun Main.alert(text:String,step:Int=0,total:Int=0,done:Boolean=false){
    if(!alertsEnabled())return
    runCatching{
        val channel=NotificationChannel(CHANNEL,tr("Canlı bildirimler"),NotificationManager.IMPORTANCE_LOW)
        channel.setShowBadge(false)
        manager.createNotificationChannel(channel)
        val open=PendingIntent.getActivity(this,ID,Intent(this,Main::class.java).putExtra("work",workChat).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val builder=Notification.Builder(this,CHANNEL)
            .setSmallIcon(resources.getIdentifier("notice","drawable",packageName))
            .setContentTitle("WeaselUI").setContentText(text).setContentIntent(open)
            .setVisibility(Notification.VISIBILITY_PRIVATE).setOnlyAlertOnce(true)
            .setOngoing(!done).setAutoCancel(done).setTimeoutAfter(if(done)12000L else 240000L)
        if(!done)builder.setProgress(total,step,total==0)
        manager.notify(if(done)72 else ID,builder.build())
    }
}
class WorkStatus(private val a:Main){
    private var total=0
    private var current=0
    private var last=""
    fun update(event:String){
        val plan=event.lines()
        val idx=plan.indexOfFirst{it.startsWith("▶ ")}
        if(idx>=0){total=plan.size;current=idx}
        else if(event.startsWith("✓ ") && current<total)current++
        val text=when{
            event.startsWith("Proje özeti") || event.startsWith("Termux") ->a.tr(event.substringBefore(" · "))
            total>0->(if(event.firstOrNull()?.isDigit()==true)event.substringBefore(" · ").substringAfter("  ",a.tr("Proje görevleri")) else a.tr("Proje görevleri"))+"  ·  "+minOf(current+1,total)+" / "+total
            event.startsWith("Aranıyor") || event.startsWith("Vikipedi") || event.startsWith("Haberler")->a.tr("Web araması")
            event.startsWith("Sayfa okunuyor")->a.tr("Sayfa okunuyor")
            event.startsWith("Çalışma planı")->a.tr("Çalışma planı hazırlanıyor")
            event.startsWith("Model yanıtı")->a.tr("Model yanıtı bekleniyor")
            else->return
        }
        if(text!=last){a.alert(text,current,total);last=text}
    }
}

class ProjectService:Service(){
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        val nm=getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL,tr("Canlı bildirimler"),NotificationManager.IMPORTANCE_LOW))
        val open=PendingIntent.getActivity(this,13,Intent(this,Main::class.java)
            .putExtra("work",intent?.getStringExtra("work")).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        startForeground(ID,Notification.Builder(this,CHANNEL).setSmallIcon(resources.getIdentifier("notice","drawable",packageName))
            .setContentTitle("WeaselUI").setContentText(tr("Proje görevleri")).setContentIntent(open).setOngoing(true).setProgress(0,0,true).build())
        return START_NOT_STICKY
    }
}
