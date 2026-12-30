package app.weasel

import android.app.*
import android.content.*
import android.graphics.Typeface
import android.net.Uri
import android.os.*
import android.provider.Settings as DeviceSettings
import android.view.*
import android.widget.*
import java.time.*
import java.time.format.*
import java.util.Locale

private fun Main.primaryTime(title:String,act:()->Unit)=label("",16,paper).apply{
    text=title;gravity=Gravity.CENTER;typeface=Typeface.DEFAULT_BOLD
    background=box(white,20);pad(10,13);minHeight=dp(50);tap(act)
}
private fun Main.whenText(at:LocalDateTime)=at.format(DateTimeFormatter.ofPattern("d MMM yyyy · EEE · HH:mm",localeForUi()))
private fun Main.editEvent(event:Event,needsTime:Boolean=false,after:(Event?)->Unit){
    var at=event.at
    var selected=!needsTime
    var committed=false
    panel(event.label){d->
        if(needsTime || !events().any{it.key==event.key})d.setOnDismissListener{if(!committed)after(null)}
        val title=field(event.label,event.title).apply{
            background=box(dark,16);filters=arrayOf(android.text.InputFilter.LengthFilter(if(event.task)400 else 140))
        }
        place(title)
        if(event.task){
            val agent=entries("agent").find{it.optString("id")==event.agent}
            place(label("",14,fog).apply{
                text=(agent?.optString("name")?:tr("Ajanlar"))+" · "+tr("Görev zamanı gelince çalışır. Sonuç ayrı bir sohbete kaydedilir. API ücretleri uygulanabilir.")
                pad(8,10)
            })
            if(event.result.isNotEmpty() && chats.contains(event.result))choice("bot","Yanıt alındı"){d.dismiss();open(event.result)}
        }
        val date=label("",17).apply{gravity=Gravity.CENTER;pad(8,13)}
        val time=label("",40).apply{gravity=Gravity.CENTER;typeface=Typeface.DEFAULT_BOLD;pad(8,12);background=box(dark,18)}
        fun showTime(){
            date.text=at.format(DateTimeFormatter.ofPattern("EEE, d MMMM yyyy",localeForUi()))+"  ›"
            time.text=if(!selected)tr("Saat seç") else at.format(DateTimeFormatter.ofPattern("HH:mm",Locale.ROOT))
        }
        date.tap{DatePickerDialog(this@editEvent,{_,y,m,day->
            at=LocalDateTime.of(LocalDate.of(y,m+1,day),at.toLocalTime());showTime()
        },at.year,at.monthValue-1,at.dayOfMonth).show()}
        time.tap{TimePickerDialog(this@editEvent,{_,h,m->
            selected=true;at=at.toLocalDate().atTime(h,m);showTime()
        },at.hour,at.minute,true).show()}
        showTime();place(date);place(time)
        val hint=label("",14,fog).apply{pad(10,11)}
        fun permissions(){
            hint.text=when{
                !channelReady(event)->tr("Bildirimlere izin ver")
                !exactTimes()->tr("Tam zamanında bildirim için izin ver")
                else->""
            }
            hint.visibility=if(hint.text.isEmpty())View.GONE else View.VISIBLE
        }
        fun settings(){
            val intent=if(!channelReady(event)){
                if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=0 &&
                    shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS)){
                    requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),81);return
                }
                if(!getSystemService(NotificationManager::class.java).areNotificationsEnabled())
                    Intent(DeviceSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(DeviceSettings.EXTRA_APP_PACKAGE,packageName)
                else Intent(DeviceSettings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(DeviceSettings.EXTRA_APP_PACKAGE,packageName)
                    .putExtra(DeviceSettings.EXTRA_CHANNEL_ID,event.channel)
            }else Intent(DeviceSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:$packageName"))
            runCatching{startActivity(intent)}.onFailure{notice("İşlem gerçekleştirilemedi.")}
        }
        permissions();hint.tap{settings()};place(hint)
        d.setOnShowListener{
            d.window?.decorView?.viewTreeObserver?.addOnWindowFocusChangeListener{if(it && d.isShowing)permissions()}
        }
        place(Space(this@editEvent),-1,14)
        place(primaryTime(tr("Kaydet")){
            if(!selected){time.performClick();return@primaryTime}
            if(at<=LocalDateTime.now()){notice("Gelecek bir saat seç.");return@primaryTime}
            if(!channelReady(event) || event.alarm && !exactTimes()){settings();return@primaryTime}
            if(event.task && (title.text.isBlank() || entries("agent").none{it.optString("id")==event.agent})){
                notice("Görev metnini ve ajanı kontrol et.");return@primaryTime
            }
            val fresh=event.copy(at=at,result="",title=title.text.toString().trim().ifBlank{tr(event.label)},done=false)
            runCatching{saveEvent(fresh)}.onSuccess{
                committed=true;d.dismiss();after(fresh)
                notice(if(exactTimes())"Kaydedildi" else "Bildirim gecikebilir.")
            }.onFailure{notice("Kaydedilemedi.")}
        })
        if(events().any{it.key==event.key})choice("trash","Sil"){
            panel("Kalıcı olarak sil?"){confirm->
                choice("trash","Sil",event.title){removeEvent(event);confirm.dismiss();d.dismiss();after(null)}
                choice("close","Vazgeç"){confirm.dismiss()}
            }
        }
    }
}
fun Main.openAgenda(alarm:Boolean=false,initial:LocalDate=LocalDate.now()){
    var chosen=initial
    page(tr(if(alarm)"Alarm" else "Takvim")){sheet->
        val host=this
        fun draw(){
            host.removeAllViews()
            val list=events().filter{it.alarm==alarm}
            val now=LocalDateTime.now()
            val today=now.toLocalDate()
            fun edit(item:Event){
                editEvent(item){changed->
                    if(changed!=null)chosen=changed.at.toLocalDate()
                    if(sheet.isShowing)draw()
                }
            }
            host.place(primaryTime("+   "+tr(if(alarm)"Alarm" else "Hatırlatıcı")){
                val date=if(alarm)today else chosen
                var at=date.atTime(if(alarm)7 else 9,0)
                if(at<=now)at=if(alarm)today.plusDays(1).atTime(7,0) else now.plusHours(1).withSecond(0).withNano(0)
                edit(Event(at,"",alarm))
            })
            if(!alarm)host.choice("bot","Ajan görevi"){
                val agent=currentAgent()
                if(agent==null){sheet.dismiss();quickModel()}
                else edit(Event(if(chosen>today)chosen.atTime(9,0) else now.plusMinutes(10).withSecond(0),"",false,agent=agent.getString("id")))
            }
            host.place(Space(this@openAgenda),-1,14)
            if(!alarm){
                val top=row()
                top.place(icon("next","Geri"){chosen=chosen.minusMonths(1);draw()}.apply{rotation=180f},44,44)
                top.place(label("",18).apply{
                    text=chosen.format(DateTimeFormatter.ofPattern("LLLL yyyy",localeForUi()))
                    gravity=Gravity.CENTER;typeface=Typeface.DEFAULT_BOLD
                    tap{chosen=today;draw()}
                },0,-2,1f)
                top.place(icon("next","Takvim"){chosen=chosen.plusMonths(1);draw()},44,44)
                host.place(top)
                val first=chosen.withDayOfMonth(1)
                val start=first.minusDays(first.dayOfWeek.value-1L)
                val marked=list.map{it.at.toLocalDate()}.toSet()
                val header=row()
                for(day in DayOfWeek.values())header.place(label("",12,fog).apply{
                    text=day.getDisplayName(TextStyle.SHORT,localeForUi());gravity=Gravity.CENTER
                },0,34,1f)
                host.place(header)
                for(week in 0..5){
                    val line=row()
                    for(i in 0..6){
                        val day=start.plusDays((week*7+i).toLong())
                        val selected=day==chosen
                        val cell=column().apply{
                            gravity=Gravity.CENTER
                            if(selected)background=box(white,17)
                            else if(day==today)background=box(dark,17).apply{setStroke(dp(1),fog)}
                            tap{chosen=day;draw()}
                        }
                        cell.place(label("",15,if(selected)paper else if(day.month==chosen.month)white else fog).apply{
                            text=day.dayOfMonth.toString();gravity=Gravity.CENTER
                        })
                        cell.place(View(this@openAgenda).apply{
                            if(day in marked)background=box(if(selected)paper else white,4)
                        },5,5)
                        line.place(cell,0,43,1f)
                    }
                    host.place(line)
                }
            }
            fun section(title:String,rows:List<Event>){
                host.place(label("",16).apply{text=title;typeface=Typeface.DEFAULT_BOLD;pad(8,14)})
                if(rows.isEmpty())host.place(label("Kayıt yok",14,fog).apply{pad(8,12)})
                for(e in rows){
                    val sub=when{
                        e.done->"✓  "
                        !channelReady(e) || e.alarm && !exactTimes()->"⚠  "
                        else->""
                    }
                    host.choice(if(e.task)"bot" else if(alarm)"alarm" else "bell",e.title,(if(e.task && e.done && e.result.isEmpty())"⚠ " else sub)+whenText(e.at)){edit(e)}
                }
            }
            if(alarm)section(tr("Alarm"),list.filterNot{it.done}+list.filter{it.done}.asReversed())
            else{
                section(chosen.format(DateTimeFormatter.ofPattern("d MMMM",localeForUi())),list.filter{it.at.toLocalDate()==chosen})
                val upcoming=list.filter{!it.done && it.at>now && it.at.toLocalDate()!=chosen}
                if(upcoming.isNotEmpty())section(tr("Yaklaşanlar"),upcoming)
            }
        }
        draw()
    }
}
fun Main.openWatch(command:String=""){
    val prefs=getSharedPreferences("watch",0)
    val boot=DeviceSettings.Global.getInt(contentResolver,DeviceSettings.Global.BOOT_COUNT,-1)
    var state=WatchState(prefs.getLong("total",0),prefs.getLong("since",-1).takeIf{it>=0 && prefs.getInt("boot",-2)==boot})
    val laps=prefs.getString("laps","").orEmpty().split(",").mapNotNull{it.toLongOrNull()}.toMutableList()
    fun save(){
        prefs.edit().putLong("total",state.total).putLong("since",state.since?:-1L)
            .putInt("boot",boot).putString("laps",laps.joinToString(",")).apply()
    }
    when(command){
        "start"->if(state.since==null)state=state.toggle(SystemClock.elapsedRealtime())
        "stop"->if(state.since!=null)state=state.toggle(SystemClock.elapsedRealtime())
    }
    page(tr("Kronometre")){screen->
        val display=label("",40).apply{
            typeface=Typeface.MONOSPACE;gravity=Gravity.CENTER;pad(2,38);setSingleLine()
            setAutoSizeTextTypeUniformWithConfiguration(18,42,1,android.util.TypedValue.COMPLEX_UNIT_SP)
        }
        place(display,-1,182)
        val rows=column()
        val buttons=row()
        val start=primaryTime(""){}
        val other=primaryTime(""){}.apply{background=box(dark,20);setTextColor(white)}
        fun refreshWatch(){
            val running=state.since!=null
            start.text=tr(if(running)"Durdur" else if(state.total==0L)"Başlat" else "Devam et")
            other.text=tr(if(running)"Tur" else "Sıfırla")
            rows.removeAllViews()
            for(i in laps.indices.reversed()){
                rows.place(label("",15).apply{
                    typeface=Typeface.MONOSPACE;pad(6,12)
                    text="#${i+1}   "+watchText(laps[i])+"   +"+watchText(laps[i]-(laps.getOrNull(i-1)?:0L))
                })
            }
            save()
        }
        val ticker=object:Runnable{
            override fun run(){
                display.text=watchText(state.elapsed(SystemClock.elapsedRealtime()))
                if(state.since!=null)display.postDelayed(this,40)
            }
        }
        start.tap{state=state.toggle(SystemClock.elapsedRealtime());refreshWatch();display.removeCallbacks(ticker);ticker.run()}
        other.tap{
            if(state.since==null){state=WatchState();laps.clear();ticker.run()}
            else if(laps.size<100)laps.add(state.elapsed(SystemClock.elapsedRealtime()))
            refreshWatch()
        }
        buttons.place(other,0,-2,1f);buttons.place(start,0,-2,1f);place(buttons);place(rows)
        refreshWatch();ticker.run()
        screen.setOnDismissListener{display.removeCallbacks(ticker)}
    }
}

fun Main.showClockAction(action:ClockAction,agentId:String){
    val chat=id
    if(action.kind.endsWith("_stopwatch")){
        val command=when(action.kind){"start_stopwatch"->"start";"stop_stopwatch"->"stop";else->""}
        openWatch(command)
        append("assistant",tr("Kronometre")+" · "+tr(when(command){"start"->"Başlat";"stop"->"Durdur";else->"Kronometre"}))
        return
    }
    val at=action.at?:LocalDateTime.now().plusMinutes(10).withSecond(0).withNano(0)
    val draft=Event(at,action.title,action.kind=="alarm",agent=if(action.kind=="task")agentId else "")
    editEvent(draft,action.at==null){saved->
        if(!isDestroyed && id==chat){
            val reply=if(saved==null)tr("Kaydedilmedi") else
                "✓ "+tr(saved.label)+" · "+whenText(saved.at)+"\n\n"+saved.title
            append("assistant",reply)
        }
    }
}
