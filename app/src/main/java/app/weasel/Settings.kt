package app.weasel

import android.app.*
import android.view.*
import android.widget.*
import android.text.InputType
import org.json.*
import java.net.URL

fun Activity.asset(name:String)=assets.open(name).bufferedReader().use { it.readText() }
fun Activity.notice(s:String)=Toast.makeText(this,tr(s),Toast.LENGTH_LONG).show()
fun Activity.field(placeholder:String,value:String="")=EditText(this).apply {
    hint=this@field.tr(placeholder); setText(value); textSize=15f; setSingleLine()
    setTextColor(white); setHintTextColor(fog); pad(12,14)
}
class Settings(val a:Activity) {
    val p=a.getSharedPreferences("settings",0)
    val providers=JSONObject(a.asset("providers.json")).getJSONObject("providers")
    val name get()=p.getString("provider","")!!
    val enabled get()=name.isNotBlank()
    fun display(id:String)=providers.optJSONObject(id)?.optString("name")?:if(id.startsWith("ollama_"))"Ollama" else id
    val caption get()=if(enabled)display(name) else "Web"
    init {
        if(enabled && !p.contains("address.$name")){
            val id=p.getString("id","").orEmpty()
            p.edit().putString("address.$name",p.getString("url",""))
                .putString("key.$name",p.getString("secret",""))
                .putString("last.$name",id).putString("id",id).remove("secret").apply()
        }
    }
    fun recent(provider:String=name):List<String> {
        val saved=p.getString("models.$provider","").orEmpty().lines()
        val current=if(provider==name)p.getString("id","").orEmpty() else p.getString("last.$provider","").orEmpty()
        return (listOf(current)+saved).filter{it.isNotBlank()}.distinct().take(6)
    }
    fun show(done:()->Unit)=with(a) {
        val body=column().apply{pad(16,12)}
        val options=providers.keys().asSequence().toList().sortedBy{providers.getJSONObject(it).getString("name").lowercase()}
        var index=options.indexOf(name)
        fun title(i:Int)=providers.getJSONObject(options[i]).getString("name")
        val picker=label(if(index>=0)title(index) else "Sağlayıcı seç.").apply{background=box(tone(0xff282828.toInt()),16);pad(14,12);gravity=Gravity.CENTER_VERTICAL}
        body.place(picker,-1,54)
        val fields=column()
        val url=field("Sunucu adresi")
        val id=field("Model kodu")
        val key=field("API anahtarı")
        key.inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        key.isSaveEnabled=false
        key.imeOptions=android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        key.importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO
        for(f in listOf(url,id,key)){
            fields.place(label(f.hint.toString(),13,fog).apply{pad(8,8)})
            f.background=box(tone(0xff1d1d1d.toInt()),14);fields.place(f);fields.place(Space(a),-1,6)
        }
        body.place(fields)
        val info=label("",14,fog).apply{pad(10,14)}
        body.place(info)
        val save=label("Kaydet",16,tone(0xff000000.toInt())).apply{gravity=Gravity.CENTER;background=box(white)}
        body.place(save,-1,46)
        val forget=label("Kayıtlı anahtarı sil",14,fog).apply{pad(8,14);gravity=Gravity.CENTER}
        body.place(forget)
        fun populate(i:Int) {
            val selected=options.getOrNull(i).orEmpty()
            val data=providers.optJSONObject(selected)
            forget.visibility=if(selected.isEmpty() || p.getString("key.$selected","").isNullOrEmpty())View.GONE else View.VISIBLE
            fields.visibility=if(data==null)View.GONE else View.VISIBLE
            info.text=tr(if(selected.isEmpty()) "Sağlayıcı seç."
                else if(data==null) "Web araması"
                else "Son mesajlar ve bulunan içerikler seçtiğin sunucuya gönderilir. Anahtar yalnızca bu adrese gönderilir. Sunucuyu değiştirirsen anahtarı yeniden gir. Yerel HTTP yalnızca bu cihazda anahtarsız çalışır.")
            if(data!=null){
                url.setText(p.getString("address.$selected",data.getString("base_url")))
                id.setText(recent(selected).firstOrNull().orEmpty())
                key.setText(runCatching{Vault.open(p.getString("key.$selected","")!!)}.getOrDefault(""))
            }
        }
        populate(index)
        picker.tap{
            panel("Sağlayıcı"){sheet->
                options.indices.forEach{i->
                    choice("layers",title(i),selected=i==index){
                        sheet.dismiss()
                        if(i!=index){index=i;picker.text=tr(title(i));populate(i)}
                    }
                }
            }
        }
        url.addTextChangedListener(object:android.text.TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){key.setText("")}
            override fun afterTextChanged(s:android.text.Editable?){}
        })
        val d=panel("Model bağlantısı"){place(body)}
        d.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        forget.tap{
            val provider=options[index]
            panel("Anahtar silinsin mi?"){confirm->
                choice("trash","Anahtarı sil",title(index)){
                    val edit=p.edit().remove("key.$provider")
                    if(provider==name)edit.remove("provider").remove("secret").remove("url").remove("id")
                    edit.apply();key.setText("");confirm.dismiss();d.dismiss();done()
                }
            }
        }
        save.tap {
            val selected=options.getOrNull(index) ?: return@tap notice("Sağlayıcı seç.")
            val address=url.text.toString().trim()
            val secret=key.text.toString().trim()
            val code=id.text.toString().trim()
            val u=runCatching{java.net.URI(address).toURL()}.getOrNull()
            if(secret.any{it.isISOControl()} || u==null || u.host.isBlank() || u.userInfo!=null || u.query!=null || u.ref!=null || code.isBlank() ||
                !(u.protocol=="https" || (u.protocol=="http" && u.host in listOf("localhost","127.0.0.1") && secret.isBlank())))
                return@tap notice("Model kodunu ve sunucu adresini kontrol et.")
            if(secret.isBlank() && providers.getJSONObject(selected).optBoolean("needs_key")) return@tap notice("API anahtarı gerekli.")
            val sealed=runCatching{Vault.seal(secret)}.getOrElse{return@tap notice("Anahtar saklanamadı.")}
            p.edit().putString("address.$selected",address).putString("key.$selected",sealed).putString("last.$selected",code).putString("models.$selected",(listOf(code)+recent(selected)).distinct().take(6).joinToString("\n")).putString("provider",selected).remove("secret").putString("url",address).putString("id",code).apply()
            d.dismiss(); done()
        }
    }
}

fun Main.providerId():String {
    val agent=currentAgent()
    return if(agent.webOnly()) "" else agent?.optString("provider").orEmpty().ifBlank{settings.name}
}
fun Main.modelId():String{
    val agent=currentAgent()
    if(agent.webOnly())return ""
    return if(agent?.optString("provider").isNullOrEmpty())settings.p.getString("id","").orEmpty() else agent!!.optString("model")
}
fun Main.canChat()=providerId().isNotBlank() && settings.p.contains("address."+providerId()) && settings.p.contains("key."+providerId())
fun Main.boundModel():Model?{
    val provider=providerId()
    if(provider.isBlank())return null
    check(canChat())
    val address=settings.p.getString("address.$provider",null)!!
    return Model(address,modelId(),Vault.open(settings.p.getString("key.$provider",null)!!),provider=="claude")
}
