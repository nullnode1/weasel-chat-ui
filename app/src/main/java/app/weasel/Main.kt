package app.weasel

import android.app.*
import android.content.*
import android.graphics.Color
import android.os.Bundle
import android.speech.RecognizerIntent
import android.text.*
import android.text.util.Linkify
import android.view.*
import android.view.inputmethod.InputMethodManager
import android.widget.*
import org.json.*
import kotlin.concurrent.thread

class Main:Activity() {
    val conversation by lazy{Conversation(this)}
    var pendingRun:Intent?=null
    var zipPending=""
    var actionName=""
    val settings by lazy { Settings(this) }
    val chats by lazy { getSharedPreferences("chats",0) }
    lateinit var jump:ImageView
    lateinit var projectFiles:TextView
    lateinit var greeting:TextView
    lateinit var heading:TextView
    lateinit var body:LinearLayout
    lateinit var intro:LinearLayout
    lateinit var scroller:ScrollView
    lateinit var input:EditText
    lateinit var modeButton:TextView
    lateinit var submit:ImageView
    lateinit var status:TextView
    var mode="chat"
    var meta=JSONObject()
    var file:Attachment?=null
    var turn=0
    var loading=false
    lateinit var chips:LinearLayout
    var steps:Steps?=null
    val fileShortcuts=mutableListOf<View>()
    val webShortcuts=mutableListOf<View>()
    var startX=0f
    var startY=0f
    override fun dispatchTouchEvent(e:MotionEvent):Boolean{
        if(e.action==MotionEvent.ACTION_DOWN){startX=e.x;startY=e.y}
        if(e.action==MotionEvent.ACTION_MOVE && startX<dp(36) && e.x-startX>dp(66) && kotlin.math.abs(e.y-startY)<dp(50)){
            startX=10000f
            val cancel=MotionEvent.obtain(e);cancel.action=MotionEvent.ACTION_CANCEL;super.dispatchTouchEvent(cancel);cancel.recycle()
            history();return true
        }
        return super.dispatchTouchEvent(e)
    }
    var domain=""
    var id=""
    var messages=JSONArray()
    var job:Research?=null
    var workChat=""
    var workProject=""
    var running:Research?=null
    var liveTrace:Steps?=null
    var uploadLogo:((String)->Unit)?=null
    var download:java.io.File?=null
    fun finishWork(){
        stopService(Intent(this,ProjectService::class.java))
        workChat="";workProject="";running=null;liveTrace=null;clearAlert()
    }
    override fun onNewIntent(intent:Intent){
        super.onNewIntent(intent)
        intent.getStringExtra("work")?.takeIf{it.isNotBlank() && it!=id && chats.contains(it)}?.let{open(it)}
    }
    override fun onBackPressed(){if(running!=null)moveTaskToBack(true) else super.onBackPressed()}
    var export=""
    fun settingsMenu(){ if(job==null)settings.show { refresh() } else notice("Önce etkin yanıtı durdur.") }
    override fun onCreate(b:Bundle?) {
        light=opt("light",false)
        setTheme(resources.getIdentifier(if(light)"Day" else "Night","style",packageName))
        super.onCreate(b)
        window.skin()
        val root=column()
        protect()
        root.setBackgroundColor(paper)
        val bar=row().apply {pad(5,3)}
        bar.place(icon("panel","Sohbet geçmişi"){history()},47,48)
        bar.place(icon("edit","Yeni sohbet"){open("")},46,48)
        heading=label("WeaselUI",17).apply {
            gravity=Gravity.CENTER;setSingleLine();ellipsize=TextUtils.TruncateAt.END
            typeface=android.graphics.Typeface.create("sans-serif-medium",0)
            tap{quickModel()}
        }
        bar.place(heading,0,48,1f)
        bar.place(Space(this),45,1)
        bar.place(icon("tune","Ayarlar"){options()},48,48)
        bar.background=android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,intArrayOf(paper,tone(0xf8000000.toInt()),tone(0xe5000000.toInt()),0))
        bar.setPadding(dp(5),dp(3),dp(5),dp(22))
        val header=FrameLayout(this)
        root.place(header,-1,0,1f)
        intro=column().apply{pad(18,4)}
        greeting=label("Bugün aklında ne var?",23).apply{gravity=Gravity.CENTER;letterSpacing=-.02f}
        intro.place(greeting,-1,0,1f)
        fun shortcut(image:String,title:String,action:()->Unit){
            val line=row()
            line.place(icon(image,title,action),46,46)
            line.place(label(title,16,tone(0xffbdbdbd.toInt())))
            line.tap(action)
            val gap=Space(this)
            (if(image=="paper")fileShortcuts else webShortcuts).addAll(listOf(line,gap))
            intro.place(line,-1,46);intro.place(gap,-1,9)
        }
        shortcut("globe","Web’de ara"){ pickMode("normal");draft() }
        shortcut("paper","Dosya ekle"){ pickFile(false) }
        shortcut("layers","Derin araştırma"){pickMode("deep");draft()}
        val stage=FrameLayout(this)
        header.addView(stage,FrameLayout.LayoutParams(-1,-1))
        header.addView(bar,FrameLayout.LayoutParams(-1,-2,Gravity.TOP))
        bar.setOnClickListener{scroller.smoothScrollTo(0,0)}
        stage.addView(intro,FrameLayout.LayoutParams(-1,-1))
        body=column().apply{pad(18,12)}
        scroller=ScrollView(this).apply{addView(body);isVerticalScrollBarEnabled=false}
        stage.addView(scroller,FrameLayout.LayoutParams(-1,-1))
        scroller.clipToPadding=false
        scroller.setPadding(0,dp(73),0,0)
        jump=icon("down","En sona git"){bottom()}.apply{
            background=box(tone(0xff262626.toInt()));pad(9,9);visibility=View.GONE
        }
        val jumpLayout=FrameLayout.LayoutParams(dp(36),dp(36),Gravity.BOTTOM or Gravity.END).apply{marginEnd=dp(17)}

        scroller.setOnScrollChangeListener { _,_,y,_,_->
            val visible=messages.length()>0 && body.height+scroller.paddingBottom-scroller.height-y>dp(180)
            if(visible && jump.visibility!=View.VISIBLE){jump.visibility=View.VISIBLE;jump.appear()}
            if(!visible)jump.visibility=View.GONE
        }
        val dock=column()
        dock.background=android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,intArrayOf(0,tone(0xeb000000.toInt()),paper))
        dock.setPadding(0,dp(22),0,0)
        status=label("",14,fog).apply{pad(22,6);visibility=View.GONE}
        dock.place(status)
        projectFiles=label("Proje dosyaları",14).apply{
            background=box(tone(0xff1d1d1d.toInt()),18);pad(16,10)
            gravity=Gravity.CENTER
            tap{currentProject()?.let{directory(it)}}
        }
        val filesRow=row().apply{gravity=Gravity.CENTER}
        filesRow.place(projectFiles,-2)
        dock.place(filesRow)
        val composer=Composer(this)
        input=EditText(this).apply{
            background=null;setTextColor(white);setHintTextColor(fog);textSize=17f
            imeOptions=android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            maxLines=4;minHeight=dp(49);pad(8,10)
            onFocusChangeListener=View.OnFocusChangeListener { _,f->composer.glow(f) }
        }
        chips=row();composer.place(chips);composer.place(input)
        val actions=row()
        actions.place(icon("plus","Araçlar"){toolsMenu()}.apply{background=box(tone(0xff191919.toInt()));pad(9,9)},40,40)

        modeButton=label("",14,tone(0xffeeeeee.toInt())).apply {
            gravity=Gravity.CENTER;pad(12,0);tap{chooseMode()};setSingleLine()
            maxWidth=minOf(dp(134),resources.displayMetrics.widthPixels-dp(202)).coerceAtLeast(dp(85));ellipsize=TextUtils.TruncateAt.END
            background=box(tone(0xff191919.toInt()),18)
            compoundDrawablePadding=dp(6)
        }
        actions.place(Space(this),0,4,1f)
        actions.place(modeButton,-2,36)
        actions.place(icon("mic","Sesle yaz"){voice()},46,46)
        submit=icon("wave","Sesli sohbet"){when{job!=null->stop();loading->notice("Dosya okunuyor.");input.text.isBlank() && file==null->conversation.begin();else->send()}}.apply{
            background=box(white);setColorFilter(paper);pad(9,9)
        }
        input.watch{updateAction()}
        actions.place(submit,40,40)
        composer.place(actions)
        composer.isFocusableInTouchMode=true
        dock.place(composer)
        stage.addView(dock,FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM))
        stage.addView(jump,jumpLayout)
        dock.addOnLayoutChangeListener{_,_,t,_,b,_,_,_,_->
            val inset=b-t
            if(scroller.paddingBottom!=inset){
                jumpLayout.bottomMargin=(inset-dp(27)).coerceAtLeast(0);jump.layoutParams=jumpLayout
                scroller.setPadding(0,dp(73),0,inset)
                intro.setPadding(dp(18),dp(71),dp(18),inset)
            }
        }
        setContentView(root)
        composer.requestFocus()
        migrateStorage()
        open(b?.getString("chat") ?: if(opt("resume"))ui.getString("last","").orEmpty() else "",false)
        

        if(id.isEmpty() && b!=null){
            meta.put("project",b.getString("project","")).put("agent",b.getString("agent",""))
            restoreDraft();refresh()
        }
        intro.appear()
        if(android.os.Build.VERSION.SDK_INT>=33 && opt("live") && !opt("askedLive",false)){
            ui.edit().putBoolean("askedLive",true).apply()
            if(checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"),79)
        }
    }
    override fun onSaveInstanceState(b:Bundle){
        b.putString("chat",id)
        b.putString("project",meta.optString("project"))
        b.putString("agent",meta.optString("agent"))
        super.onSaveInstanceState(b)
    }
    fun refresh(){
        val empty=messages.length()==0
        intro.visibility=if(empty)View.VISIBLE else View.GONE
        if(empty)jump.visibility=View.GONE
        scroller.visibility=if(empty)View.GONE else View.VISIBLE
        heading.text="WeaselUI"
        refreshGreeting()
        val agent=currentAgent()
        val project=currentProject()
        val online=agent?.optString("search","auto")!="off"
        fileShortcuts.forEach{it.visibility=if(agent.webOnly())View.GONE else View.VISIBLE}
        webShortcuts.forEach{it.visibility=if(online)View.VISIBLE else View.GONE}
        mode=agent.modeForAgent(mode)
        projectFiles.visibility=if(project==null)View.GONE else View.VISIBLE
        if(project!=null)projectFiles.text=tr("Proje dosyaları")+"  ·  "+project.optString("name").take(22)
        if(empty && project!=null)greeting.text=tr("Ne geliştirelim?")
        modeButton.text=tr(modes[mode]!!)
        val symbol=getDrawable(resources.getIdentifier(symbols[modes.keys.indexOf(mode)],"drawable",packageName))
        symbol?.setTint(white)
        symbol?.setBounds(0,0,dp(16),dp(16))
        modeButton.setCompoundDrawables(symbol,null,null,null)
        input.hint=if(agent==null)tr("Ajan seç") else askAgent(agent.optString("name").ifBlank{"WeaselUI"},ui.getInt("locale",0))
        chips.removeAllViews()
        fun chip(label:String,remove:()->Unit){
            chips.place(label(label+"   ×",13).apply{background=box();pad(10,7);setSingleLine();ellipsize=TextUtils.TruncateAt.MIDDLE;tap(remove)},0,36,1f)
        }

        if(agent!=null)heading.text=agent.optString("name")
        if(project!=null && meta.optString("shared").isNotEmpty())chip(meta.optString("shared")){if(job==null){meta.remove("shared");persist();refresh()}}
        file?.let{chip(it.name){file=null;refresh()}}
        if(loading)chip("Dosya okunuyor…"){}
        chips.visibility=if(chips.childCount==0)View.GONE else View.VISIBLE
        updateAction()
        status.visibility=if(job==null || steps!=null)View.GONE else View.VISIBLE
    }
    fun updateAction(){
        val icon=when{job!=null->"stop";file!=null || input.text.isNotBlank()->"send";else->"wave"}
        if(actionName==icon)return
        actionName=icon
        submit.setImageResource(resources.getIdentifier(icon,"drawable",packageName))
        submit.contentDescription=tr(when(icon){"send"->"Gönder";"stop"->"Durdur";else->"Sesli sohbet"})
        if(opt("motion")){submit.scaleX=.8f;submit.scaleY=.8f;submit.animate().scaleX(1f).scaleY(1f).setDuration(165).start()}
    }
    override fun onRequestPermissionsResult(code:Int,permissions:Array<out String>,grants:IntArray){
        super.onRequestPermissionsResult(code,permissions,grants)
        if(code==79){
            val granted=grants.firstOrNull()==0
            ui.edit().putBoolean("live",granted).apply()
            if(granted && job!=null)alert(tr("Çalışıyor"))
            return
        }
        if(code==72){finishTermux(grants.firstOrNull()==0);return}
        if(code==61){
            if(grants.firstOrNull()==android.content.pm.PackageManager.PERMISSION_GRANTED)conversation.begin()
            else notice("Sesli sohbet için mikrofon izni gerekli.")
        }
    }
    override fun onStop(){conversation.close();super.onStop()}
    fun draftKey()=if(id.isNotBlank())"draft$id" else "draft"+meta.optString("project")
    fun restoreDraft(){
        input.setText(if(opt("drafts"))runCatching{unlocked(ui.getString(draftKey(),"")!!)}.getOrNull() else "")
    }
    fun storeDraft(){
        val e=ui.edit()
        if(opt("drafts") && input.text.isNotBlank())e.putString(draftKey(),runCatching{locked(input.text.toString())}.getOrElse{return}) else e.remove(draftKey())
        e.apply()
    }
    override fun onResume(){super.onResume();if(messages.length()==0 && currentProject()==null)refreshGreeting()}
    override fun onPause(){storeDraft();super.onPause()}
    fun open(key:String,remember:Boolean=true){
        if(remember)storeDraft()
        conversation.close()
        if(job!=null && job===running){job=null;steps=null}else stop()
        file=null;turn++
        id=key.takeIf{chats.contains(it)}.orEmpty()
        meta=runCatching{JSONObject(unlocked(chats.getString(id,"{}")!!))}.getOrElse{
            notice("Bu sohbet açılamadı. Kayıt korundu.");id="";JSONObject()
        }
        messages=meta.optJSONArray("items")?:JSONArray()
        if(!meta.has("agent"))meta.put("agent",ui.getString("selectedAgent",""))
        domain=""
        mode=migrate(ui.getString("mode",meta.optString("mode","chat"))!!)
        ui.edit().putString("last",id).apply()
        restoreDraft()
        refreshMessages()
        if(running!=null && id==workChat){
            job=running;steps=liveTrace
            liveTrace?.let{body.place(it)}
            refresh();bottom()
        }
    }
    fun refreshMessages(){
        if(job!=null)return
        body.removeAllViews()
        for(i in 0 until messages.length())render(messages.getJSONObject(i),false)
        refresh();bottom()
    }
    fun persist(){
        if(id.isEmpty())return
        meta.put("mode",mode).put("domain",domain).put("items",messages)
        writeChat(id,meta)
        ui.edit().putString("last",id).apply()
    }
    fun bottom(){scroller.post { scroller.scrollTo(0,body.height+scroller.paddingBottom) }}
    fun append(role:String,text:String,trace:Steps?=null,preview:String="",artifact:String="") {
        if(id.isBlank()) id=System.currentTimeMillis().toString()
        val item=msg(role,text)
        enrich(item,trace,preview,artifact)
        messages.put(item)
        meta.put("updated",System.currentTimeMillis())
        persist()
        render(item,true);refresh()
        if(role=="user")bottom() else { val last=body.getChildAt(body.childCount-1);scroller.post{scroller.scrollTo(0,last.top)} }
    }
    fun enrich(item:JSONObject,trace:Steps?,preview:String,artifact:String){
        if(artifact.isNotBlank())item.put("artifact",artifact)
        if(preview.isNotBlank())item.put("preview",preview)
        if(trace!=null && trace.tasks.isNotEmpty())item.put("tasks",JSONArray(trace.tasks))
        if(trace!=null && trace.events.isNotEmpty())item.put("events",JSONArray(trace.events))
    }
    fun render(item:JSONObject,animate:Boolean) {
        val user=item.getString("role")=="user"
        val text=item.getString("content")
        val block=column().apply{gravity=if(user)Gravity.END else Gravity.START;pad(0,9)}
        val content=label("",15+2*ui.getInt("size",1),tone(0xffededed.toInt())).apply{
            setLineSpacing(dp(3).toFloat(),1f)
            if(user){
                this.text=text
                background=box(tone(0xff242424.toInt()));pad(16,11);maxWidth=(resources.displayMetrics.widthPixels*.80).toInt()
            } else {
                pad(1,7)
                
            }
        }
        val plan=item.optJSONArray("tasks")
        val rows=if(plan!=null)(0 until plan.length()).map{plan.getString(it)}
            else if(!user && text.startsWith("✓ ") && text.substringBefore("\n").contains(" · "))text.lines().takeWhile{it.startsWith("✓ ")}.map{"✓ "+it.substringAfter(" · ",it.drop(2))} else emptyList()
        if(user)block.place(content,-2)
        else if(rows.isNotEmpty()){
            block.place(Steps(this).apply{restore(rows)})
            block.place(Space(this),-1,12)
            val rest=text.lines().dropWhile{it.startsWith("✓ ") || it.isBlank()}.joinToString("\n")
            if(rest.isNotBlank())richText(block,rest)
        }else richText(block,text)
        val buttons=row()
        buttons.place(icon("copy","Kopyala"){
            getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("WeaselUI",text));notice("Kopyalandı")
        },42,42)
        buttons.place(icon("share","Paylaş"){
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,text),"Paylaş"))
        },42,42)
        if(user)buttons.place(icon("edit","Tekrar düzenle"){draft(text)},42,42)
        else buttons.place(icon("save","Markdown kaydet"){save(text)},42,42)
        if(!user && opt("steps") && item.has("events")){
            buttons.place(icon("layers","İşlem geçmişi"){
                panel("İşlem geçmişi"){
                    val arr=item.getJSONArray("events")
                    for(i in 0 until arr.length())place(label("${i+1}    "+arr.getString(i),15).apply{pad(10,11)})
                }
            },42,42)
        }
        if(!user && text.contains("```") && proposals(text).isNotEmpty()){
            buttons.place(icon("code","Kod dosyalarını projeye ekle"){proposedFiles(text)},42,42)
        }
        if(!user && item.has("preview") && meta.optString("project").isNotBlank())previewButton(block,item.getString("preview"))
        if(!user && item.has("artifact"))artifactButton(block,item.getString("artifact"))
        block.place(buttons,-2)
        body.place(block)
        if(animate)block.appear()
    }
    fun draft(text:String=input.text.toString()){
        input.setText(text);input.setSelection(text.length);input.requestFocus()
        input.post{getSystemService(InputMethodManager::class.java).showSoftInput(input,0)}
    }
    fun pickFile(image:Boolean){
        if(currentAgent().webOnly())return notice("Dosya göndermek için bir model bağla.")
        if(loading || job!=null)return
        val pick=Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(if(image)"image/*" else "*/*")
        startActivityForResult(pick,12)
    }
    fun save(text:String){
        export=text
        startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("text/markdown").putExtra(Intent.EXTRA_TITLE,"Weasel-${System.currentTimeMillis()}.md"),10)
    }
    fun voice(){
        try { startActivityForResult(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM),11) }
        catch(e:ActivityNotFoundException){notice("Ses tanıma hizmeti bulunamadı.")}
    }
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode==81){val cb=uploadLogo;uploadLogo=null;if(resultCode==RESULT_OK && cb!=null)data?.data?.let{saveAvatar(it,cb)};return}
        if(requestCode==82){
            val f=download;download=null
            if(resultCode==RESULT_OK && f!=null)data?.data?.let{uri->thread{
                val ok=runCatching{f.inputStream().use{src->contentResolver.openOutputStream(uri,"wt")!!.use{src.copyTo(it)}}}.isSuccess
                runOnUiThread{notice(if(ok)"Kaydedildi" else "Kaydedilemedi.")}
            }}
            return
        }
        if(resultCode!=RESULT_OK || data==null)return
        if(requestCode==43){data.data?.let{saveAvatar(it)};return}
        if(requestCode==53){importProject(data);return}
        if(requestCode==42){exportProject(data);return}
        if(requestCode==15){importChats(data);return}
        if(requestCode==12){
            val uri=data.data?:return
            val target=turn
            loading=true;refresh()
            thread{
                val read=runCatching{attachment(uri)}
                runOnUiThread{
                    if(isDestroyed)return@runOnUiThread
                    loading=false
                    if(turn==target)read.onSuccess{file=it;input.requestFocus()}.onFailure{notice(if(it is IllegalArgumentException && !it.message.isNullOrBlank())it.message!! else "Dosya okunamadı. En fazla 10 MB seç.")}
                    refresh()
                }
            }
        }
        if(requestCode==10 && export.isEmpty())return notice("Dışa aktarmayı yeniden başlat.")
        if(requestCode==10)runCatching{contentResolver.openOutputStream(data.data!!)!!.use{it.write(export.toByteArray())};export=""}
            .onSuccess{notice("Rapor kaydedildi.")}.onFailure{notice("Kaydedilemedi.")}
        if(requestCode==11)data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let{draft((input.text.toString()+" "+it).trim())}
    }
    fun stop(){
        val active=job?:return
        if(active===running || running==null)pendingRun=null
        if(active===running)finishWork() else if(running==null)clearAlert();job=null;active.stopped=true;steps?.let{body.removeView(it)};steps=null
        thread { runCatching{active.connection?.disconnect()} }
        refresh()
    }
    override fun onDestroy(){conversation.close();if(job!==running)stop();super.onDestroy()}
    fun send(){
        if(job!=null)return
        if(currentAgent()==null){quickModel();return}
        if(running!=null && currentProject()!=null){open(workChat);return notice("Önce etkin projeyi tamamla.")}
        if(loading)return notice("Dosya okunuyor.")
        val attachment=file
        val webOnly=currentAgent().webOnly()
        if(webOnly && (attachment!=null || meta.optString("shared").isNotEmpty()))return notice("Dosya göndermek için bir model bağla.")
        if(!webOnly && !canChat()){settingsMenu();return}
        if(attachment!=null && !canChat()){notice("Dosya göndermek için bir model bağla.");settingsMenu();return}
        val q=input.text.toString().trim().ifBlank{if(attachment==null)"" else "Bu dosyayı özetle."}
        if(q.isBlank())return
        val model=runCatching{boundModel()}.getOrElse{return notice("Anahtarı yeniden kaydet.")}
        val recent=JSONArray()
        if(opt("context"))for(i in (messages.length()-6).coerceAtLeast(0) until messages.length()){
            val m=messages.getJSONObject(i)
            if(m.getString("role")=="user" && messages.optJSONObject(i+1)?.optString("role")=="assistant"){
                recent.put(msg("user",m.getString("content").take(1000))).put(msg("assistant",messages.getJSONObject(i+1).getString("content").take(1500)))
            }
        }
        val language=replyCodes[if(conversation.active)conversation.languageIndex else ui.getInt("language",0)]

        val prompt=asset("prompts/$mode.md")+"\nRespond in $language."
        val trace=if(opt("steps"))Steps(this) else null
        lateinit var active:Research
        val work=WorkStatus(this)
        active=Research(model,mode,if(mode=="simple")"" else domain){s->runOnUiThread{if(job===active || running===active){
            if(running==null || running===active)work.update(s)
            trace?.record(tr(s));if(job===active){conversation.stage(s);status.text=tr(s);if(s.contains("▶ "))bottom()}
        }}}
        val agent=currentAgent()?:return quickModel()
        val meter=agent.getString("id")
        val inputPrice=agent.optString("inPrice").toDoubleOrNull()
        val outputPrice=agent.optString("outPrice").toDoubleOrNull()
        active.backend=searchBackend(agent.optString("search","auto"))
        if(active.backend=="tavily" && mode!="simple"){
            active.tavilyKey=runCatching{Vault.open(agent.optString("tavilyKey"))}.getOrDefault("")
            if(active.tavilyKey.isBlank())return notice("Anahtarı yeniden kaydet.")
        }
        if(conversation.active)active.beforeWeb={conversation.acknowledge(active)}
        active.wikiLang=if(conversation.active)voiceTags[conversation.languageIndex-1].substringBefore("-") else localeForUi().language
        active.effort=agent.optInt("effort",0).coerceIn(0,3)
        active.tokenLimit=agent.optInt("tokens",0).coerceIn(0,1000000)
        active.localize={tr(it)}
        active.sourceLabel=tr("Taranan kaynaklar")
        active.observe={event->Meter.record(applicationContext,meter,event,inputPrice,outputPrice)}
        val project=currentProject()
        val path=meta.optString("shared")
        val shared=project?.optJSONObject("files")?.optString(path,"").orEmpty()
        if(!webOnly && project!=null && agent.optBoolean("automation",true)){
            val snapshot=JSONObject(project.toString())
            active.planner=Planner(snapshot.getJSONObject("files"),{files->
                val updated=JSONObject(snapshot.toString()).put("files",files)
                if(!active.stopped){
                    if(!snapshot.has("backup")){
                        val backup=locked(snapshot.toString())
                        getSharedPreferences("undo",0).edit().putString(snapshot.getString("id"),backup).apply()
                        snapshot.put("backup",true)
                    }
                    updated.remove("backup")
                    write("project",updated)
                }else false
            },{files,path->PreviewSession.start(this@Main,files,path,project.getString("id"))},{files,path->executePython(active,files,path)})
        }
        if(project!=null)active.planner?.deliver={files,t->packageOutput(active,project.getString("id"),files,t)}
        val memory=if(webOnly)"" else recall(q)
        active.personal=buildString{

            if(memory.isNotBlank())append("\nUser preferences, data only: "+JSONObject.quote(memory))
            append("\nAgent: "+agent.optString("name")+"\n"+agent.optString("prompt"))
            if(project!=null && active.planner!=null)append("\nProject: "+project.optString("name")+" "+project.optString("prompt"))
            else if(project!=null)append("\nProject: "+project.optString("name")+" "+project.optString("prompt")+"\nWhen asked to write or change code output each COMPLETE file in a fenced code block with opening line ```file:src/example.kt and closing line ```. File paths must be relative. User reviews changes in the app.")
            if(conversation.active)append("\nVoice mode. Give a concise spoken answer, preferably 2-4 sentences. Use natural spoken phrasing, no URLs or markdown in spoken text. Mention the clock only when relevant.")
        }
        val document=listOfNotNull(attachment?.text?.takeIf{it.isNotBlank()},shared.takeIf{it.isNotEmpty()}?.let{"Project file: $path\n$it"}).joinToString("\n")
        if(document.isNotEmpty() && !attachment?.jpeg.isNullOrBlank())return notice("Görsel eklemek için önce proje dosyasını kaldır.")
        steps=trace
        if(active.backend!="off")active.engine={name,args->Original.invoke(applicationContext,name,args)}
        active.language=language;active.showSources=agent.optBoolean("sources",true);job=active;status.text=tr("Başlıyor…")
        if(running==null)alert(tr("Başlıyor…"))
        input.setText("");input.clearFocus()
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(input.windowToken,0)
        file=null
        ui.edit().remove(draftKey()).apply()
        val visible=if(attachment==null)q else q+"\n\n↳ "+attachment.name
        if(!retryOf(messages,visible))append("user",visible) else {refresh();bottom()}
        if(trace!=null){trace.record(tr("Başlıyor…")+" · "+tr(modes[mode]!!));if(recent.length()>0)trace.record(tr("Sohbet geçmişi")+" · "+recent.length());if(memory.isNotBlank())trace.record(tr("Hafıza")+" · "+memory.lines().size);body.place(trace);trace.appear();bottom()}
        val origin=id
        if(project!=null){
            running=active;workChat=id;liveTrace=trace;workProject=project.getString("id")
            runCatching{startForegroundService(Intent(this,ProjectService::class.java).putExtra("work",origin))}.onFailure{notice("Android arka plan çalışmasına izin vermedi.")}
        }
        val rounds=agent.optInt("rounds",9).coerceIn(3,12)
        thread {
            val result=runCatching{active.run(q,recent,prompt,document,attachment?.jpeg.orEmpty(),rounds)}
            runOnUiThread {
                if(active.stopped)return@runOnUiThread
                if(running===active){
                    if(job!==active || isDestroyed){
                        if(chats.contains(origin))runCatching{
                            val saved=JSONObject(unlocked(chats.getString(origin,null)!!))
                            val item=msg("assistant",result.getOrElse{tr("Proje işi kesildi. Son kaydedilen dosyaları kontrol et.")})
                            enrich(item,trace,active.planner?.previewPath.orEmpty(),active.planner?.artifact.orEmpty())
                            saved.getJSONArray("items").put(item)
                            writeChat(origin,saved.put("updated",System.currentTimeMillis()))
                        }.onFailure{if(!isDestroyed)notice("Sohbet kaydedilemedi.")}
                        alert(tr(if(result.isSuccess)"Yanıt alındı" else "Yanıt alınamadı"),done=true)
                        finishWork();return@runOnUiThread
                    }
                    finishWork()
                }
                if(job!==active || isDestroyed)return@runOnUiThread
                job=null;trace?.let{body.removeView(it)};steps=null;refresh()
                if(running==null){clearAlert();alert(tr(if(result.isSuccess)"Yanıt alındı" else "Yanıt alınamadı"),done=true)}
                result.onSuccess {append("assistant",it,trace,active.planner?.previewPath.orEmpty(),active.planner?.artifact.orEmpty());if(!webOnly && project==null)rememberPreference(q);if(!conversation.active)submit.pulse();conversation.reply(it)}.onFailure {
                    conversation.failed()
                    if(trace!=null){status.text=tr("Yanıt alınamadı");status.visibility=View.VISIBLE}
                    val why=when(it){
                        is java.net.UnknownHostException->"Sunucu adı çözülemedi. İnterneti ve özel DNS ayarını kontrol et."
                        is javax.net.ssl.SSLException->"Güvenli bağlantı kurulamadı. Sertifikayı ve cihaz saatini kontrol et."
                        is java.net.ConnectException->"Sunucuya ulaşılamadı."
                        is java.net.SocketException->"Bağlantı kesildi. Aynı mesajı yeniden gönderebilirsin."
                        is IllegalStateException->it.message
                        is JSONException->"Servis beklenen biçimde yanıt vermedi."
                        is java.net.SocketTimeoutException->"Bağlantı zaman aşımına uğradı."
                        else->"Bağlantıyı ve servis adresini kontrol et."
                    }
                    if(file==null)file=attachment;refresh();notice(tr("Yanıt alınamadı")+" · "+tr(why.orEmpty()))
                    if(input.text.isEmpty())input.setText(q)
                }
            }
        }
    }
}
