package app.weasel

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.*
import android.speech.*
import android.speech.tts.*
import android.view.*
import android.widget.*
import java.util.*

class Conversation(private val a:Main) {
    private var speech:SpeechRecognizer?=null
    private var tts:TextToSpeech?=null
    private var dialog:Dialog?=null
    private var ready=false
    private var serial=0
    private var listening=false
    private var bars:VoiceBars?=null
    private var speaking=false
    private lateinit var title:TextView
    private lateinit var body:TextView
    private lateinit var toggle:TextView
    private val handler=Handler(Looper.getMainLooper())
    val active get()=dialog!=null
    val languageIndex get()=a.ui.getInt("speechLanguage",0).takeIf{it in 1..languages.size}
        ?:a.ui.getInt("language",0).takeIf{it in 1..languages.size}
        ?: (a.ui.getInt("locale",0)+1).coerceIn(1,languages.size)
    private fun locale()=Locale.forLanguageTag(voiceTags[languageIndex-1])
    private var replay=""
    private lateinit var replayButton:TextView
    private fun configureVoice():Boolean {
        val engine=tts?:return false
        val wanted=locale()
        val match=runCatching{engine.setLanguage(wanted)}.getOrDefault(-2)
        val voice=runCatching{engine.voices.orEmpty().filter{
            it.locale.language==wanted.language && "notInstalled" !in it.features.orEmpty()
        }.maxByOrNull{(if(it.isNetworkConnectionRequired)0 else 8)+(if(it.locale.country==wanted.country)4 else 0)+it.quality/200}}.getOrNull()
        if(voice!=null && runCatching{engine.setVoice(voice)}.getOrNull()==TextToSpeech.SUCCESS)return true
        return match>=0
    }
    fun begin(){
        if(a.currentAgent()==null){a.quickModel();return}
        if(active || a.job!=null)return
        if(!a.currentAgent().webOnly() && !a.canChat()){a.settingsMenu();return}
        if(!SpeechRecognizer.isRecognitionAvailable(a))return a.notice("Sistemde konuşma tanıma hizmeti yok.")
        if(a.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            a.requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO),61);return
        }
        dialog=a.panel("Sesli sohbet"){d->
            val mark=VoiceBars(a){if(speaking)2 else if(listening)1 else 0}.apply{
                contentDescription=a.tr("Sesli sohbet");tap{operation()}
            }
            bars=mark
            val row=a.row().apply{gravity=Gravity.CENTER;pad(0,15)}
            row.place(mark,88,88);place(row)
            title=a.label("Ses hazırlanıyor…",19).apply{gravity=Gravity.CENTER;pad(4,8)}
            body=a.label(if(a.currentAgent().webOnly())"Şu an yalnızca web sonuçları gösteriliyor." else "Konuşma Android’in ses hizmetiyle metne çevrilir. Metin seçili modele gönderilir.",14,fog).apply{gravity=Gravity.CENTER;pad(10,14);maxLines=6;ellipsize=android.text.TextUtils.TruncateAt.END}
            place(title);place(body)
            toggle=a.label("Bekle",16,paper).apply{background=a.box(white);gravity=Gravity.CENTER;tap{operation()}}
            place(toggle,-1,46)
            replayButton=a.label("",15).apply{
                text=replayLabels[a.ui.getInt("locale",0)]
                gravity=Gravity.CENTER;visibility=View.GONE
                tap{if(a.job==null && replay.isNotBlank()){
                    serial++;speech?.cancel();listening=false;tts?.stop();reply(replay)
                }}
            }
            place(replayButton,-1,44)
            val selector=voiceLabels[a.ui.getInt("locale",0)]
            choice("globe",selector,languages[languageIndex-1]){
                if(a.job==null)a.panel(selector){picker->
                    replyNames.forEachIndexed{i,name->
                        choice("globe",if(i==0)a.tr("Otomatik") else name,selected=i==a.ui.getInt("speechLanguage",0)){
                            a.ui.edit().putInt("speechLanguage",i).apply()
                            picker.dismiss();close();handler.post{if(!a.isFinishing && !a.isDestroyed)begin()}
                        }
                    }
                }
            }
            choice("close","Görüşmeyi bitir"){d.dismiss()}
            d.setOnDismissListener{if(dialog===d)release()}
        }
        val token=++serial
        try{
            speech=SpeechRecognizer.createSpeechRecognizer(a)
            tts=TextToSpeech(a){status->handler.post{
                if(!active || token!=serial)return@post
                if(status!=TextToSpeech.SUCCESS || !configureVoice()){
                    title.text=a.tr("Ses kullanılamıyor");body.text=locale().displayLanguage+" · "+a.tr("Ses paketini yükle veya yanıt dilini değiştir.");toggle.text=a.tr("Kapat");return@post
                }
                tts?.setAudioAttributes(android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build())
                ready=true;listen()
            }}
        }catch(e:Exception){a.notice("Ses hizmeti başlatılamadı.");close()}
    }
    private fun idle(note:String){
        if(!active)return
        speaking=false;listening=false;title.text=a.tr(note);toggle.text=a.tr("Dinlemeye başla")
    }
    private fun operation(){
        if(!active)return
        if(!ready){close();return}
        serial++;handler.removeCallbacksAndMessages(null)
        when{
            a.job!=null->{tts?.stop();a.stop();idle("Yanıt durduruldu")}
            listening->{speech?.cancel();idle("Dinleme durdu")}
            speaking->{tts?.stop();speaking=false;listen()}
            else->listen()
        }
    }
    private fun listen(){
        if(!active || !ready || a.job!=null || listening || speaking || a.isFinishing || a.isDestroyed)return
        val token=++serial
        listening=true;title.text=a.tr("Dinliyorum…");toggle.text=a.tr("Duraklat")
        speech?.setRecognitionListener(object:RecognitionListener{
            override fun onReadyForSpeech(b:Bundle?){}
            override fun onBeginningOfSpeech(){}
            override fun onRmsChanged(rms:Float){if(token==serial)bars?.level=((rms+2f)/12f).coerceIn(0f,1f)}
            override fun onBufferReceived(bytes:ByteArray?){}
            override fun onEndOfSpeech(){if(token==serial)title.text=a.tr("Metne çevriliyor…")}
            override fun onEvent(type:Int,data:Bundle?){}
            override fun onError(error:Int){
                if(token!=serial || !active)return
                serial++
                idle(when(error){6,7->"Seni duyamadım";1,2->"Ses hizmeti çevrimdışı";9->"Mikrofon izni gerekli";else->"Ses tanıma durdu · $error"})
            }
            override fun onPartialResults(results:Bundle?){
                if(token==serial)results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let{body.text=it}
            }
            override fun onResults(results:Bundle?){
                if(token!=serial || !active)return
                serial++;listening=false
                val q=results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                if(q.isEmpty())return idle("Tekrar dene")
                replayButton.visibility=View.GONE;body.text=q;title.text=a.tr("Yanıt hazırlanıyor…");toggle.text=a.tr("Yanıtı durdur")
                a.input.setText(q);a.send()
                if(a.job==null)idle("Gönderilemedi")
            }
        })
        runCatching{speech?.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE,locale().toLanguageTag()))}.onFailure{idle("Mikrofon açılamadı")}
    }
    // The research worker waits briefly for TTS. Never block the main thread.
    fun acknowledge(job:Research){
        val gate=java.util.concurrent.CountDownLatch(1)
        handler.post{
            if(!active || !ready || a.job!==job || job.stopped){gate.countDown();return@post}
            val token=++serial
            val key="lookup-$token"
            val phrase=when(locale().language){
                "tr"->listOf("Tamam, hemen bakıyorum.","Bir saniye, kaynakları kontrol ediyorum.","Hemen araştırıyorum.").random()
                "de"->"Ich schaue gleich nach."
                "fr"->"Je vérifie ça."
                "es"->"Voy a comprobarlo."
                "it"->"Controllo subito."
                "pt"->"Vou verificar."
                "nl"->"Ik zoek het even op."
                "pl"->"Już sprawdzam."
                "ru"->"Сейчас проверю."
                "uk"->"Зараз перевірю."
                "ar"->"سأتحقق الآن."
                "fa"->"الان بررسی می‌کنم."
                "hi"->"अभी जाँच करता हूँ।"
                "ja"->"今調べます。"
                "zh"->"我这就查一下。"
                "ko"->"바로 확인할게요."
                "az"->"İndi yoxlayıram."
                "sv"->"Jag kollar direkt."
                "id"->"Saya cek dulu."
                else->"Sure, let me check."
            }
            fun complete(){
                handler.post{if(token==serial && active){speaking=false;title.text=a.tr("Web araması")}}
                gate.countDown()
            }
            title.text=phrase;speaking=true
            tts?.setOnUtteranceProgressListener(object:UtteranceProgressListener(){
                override fun onStart(id:String?){if(id==key)handler.post{if(token==serial)title.pulse()}}
                override fun onDone(id:String?){if(id==key)complete()}
                override fun onError(id:String?){if(id==key)complete()}
            })
            if(tts?.speak(phrase,TextToSpeech.QUEUE_FLUSH,null,key)!=TextToSpeech.SUCCESS)complete()
            handler.postDelayed({if(token==serial && gate.count>0){tts?.stop();complete()}},4000)
        }
        repeat(45){if(job.stopped || gate.await(100,java.util.concurrent.TimeUnit.MILLISECONDS))return}
    }
    fun stage(event:String){
        if(!active || speaking || listening)return
        title.text=a.tr(event.substringBefore(" · ").take(55))
    }
    fun failed(){if(active)idle("Yanıt alınamadı")}
    fun reply(text:String){
        if(!active || !ready)return
        val short=text.substringBefore("### "+a.tr("Taranan kaynaklar")).replace(Regex("""(?s)```.*?```""")," ").replace(Regex("""\[([^\]]+)\]\(https?://[^)]+\)"""),"$1").replace(Regex("https?://\\S+"),"").replace(Regex("[*#`]+"),"").trim()
        if(short.isBlank())return idle("Yanıt sohbette")
        replay=short;replayButton.visibility=View.VISIBLE
        body.text=short;title.text=a.tr("Weasel konuşuyor").replace("Weasel","WeaselUI");toggle.text=a.tr("Sözünü kes ve konuş")
        speaking=true
        val parts=speechParts(short)
        val audio=a.getSystemService(android.media.AudioManager::class.java)
        if(audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)==0){
            idle("Ses kullanılamıyor");body.text="🔇  "+a.tr("Tekrar dene");return
        }
        var first=true
        fun play(index:Int, retry:Boolean=false){
            if(!active || !speaking)return
            val token=++serial
            val key="reply-$token"
            val engine=tts?:return idle("Ses okunamadı")
            val start=SystemClock.elapsedRealtime()
            var started=false
            var quiet=0
            fun finish(error:Boolean){
                if(token!=serial || !active)return
                serial++
                if(error){
                    engine.stop()
                    if(!started && !retry && configureVoice())play(index,true)
                    else idle("Ses okunamadı")
                }else if(index<parts.lastIndex)play(index+1)
                else {
                    speaking=false
                    val done=serial
                    handler.postDelayed({if(done==serial && active)listen()},350)
                }
            }
            engine.setOnUtteranceProgressListener(object:UtteranceProgressListener(){
                override fun onStart(id:String?){if(id==key)handler.post{
                    if(token==serial && active){started=true;if(first){first=false;title.pulse()}}
                }}
                override fun onDone(id:String?){if(id==key)handler.post{finish(false)}}
                override fun onError(id:String?){if(id==key)handler.post{finish(true)}}
                override fun onStop(id:String?,interrupted:Boolean){if(id==key)handler.post{finish(true)}}
            })
            if(runCatching{engine.speak(parts[index],TextToSpeech.QUEUE_FLUSH,null,key)}.getOrNull()!=TextToSpeech.SUCCESS){
                finish(true);return
            }
            handler.postDelayed(object:Runnable{
                override fun run(){
                    if(token!=serial || !active)return
                    val elapsed=SystemClock.elapsedRealtime()-start
                    if(runCatching{engine.isSpeaking}.getOrDefault(false)){quiet=0;started=true}else quiet++
                    when{
                        started && quiet>=5 -> finish(false)
                        (!started && elapsed>12000) || elapsed>20000L+parts[index].length*320L -> finish(true)
                        else -> handler.postDelayed(this,300)
                    }
                }
            },300)
        }
        play(0)
    }
    fun close(){val d=dialog?:return;release();d.dismiss()}
    private fun release(){
        replay="";bars=null;dialog=null;serial++;handler.removeCallbacksAndMessages(null)
        ready=false;speaking=false;listening=false
        speech?.cancel();speech?.destroy();speech=null
        tts?.stop();tts?.shutdown();tts=null
        if(a.job!=null && a.job!==a.running)a.stop()
    }
}
