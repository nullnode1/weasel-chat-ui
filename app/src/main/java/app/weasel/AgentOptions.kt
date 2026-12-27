package app.weasel

import android.widget.*
import android.text.InputType
import android.view.Gravity
import android.view.View
import org.json.JSONObject

fun Main.webEnabled()=currentAgent()?.optString("search","auto")!="off"

// Keep a draft until the enclosing profile dialog commits the change.
fun Main.agentOptions(
    parent: LinearLayout,
    obj: JSONObject,
    web: Switch,
    modelViews: MutableList<View>
): () -> Boolean {
    val draft=JSONObject()
    val tavily=field("Tavily API",runCatching{Vault.open(obj.optString("tavilyKey"))}.getOrDefault("")).apply{
        inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        isSaveEnabled=false
        importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO
        imeOptions=android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        background=box()
    }
    fun picker(title:String,icon:String,key:String,labels:List<String>,values:List<Any>,default:Any){
        val saved=if(key=="search")searchBackend(obj.optString(key,default.toString())) else obj.opt(key)
        var index=values.indexOf(saved?:default).takeIf{it>=0}?:values.indexOf(default).coerceAtLeast(0)
        val value=label("",14,fog).apply{pad(8,6)}
        fun update(){
            value.text=tr(labels[index])
            draft.put(key,values[index])
            if(key=="search")tavily.visibility=if(values[index]=="tavily")View.VISIBLE else View.GONE
        }
        if(key=="search"){
            fun syncEngine(){
                if(web.isChecked && values[index]=="off")index=values.indexOf("auto")
                update()
            }
            web.setOnCheckedChangeListener{_,checked->
                modelViews.forEach{it.visibility=if(checked)View.GONE else View.VISIBLE}
                syncEngine()
            }
            syncEngine()
        }else update()
        val line=row().apply{background=box();pad(4,4)}
        fun choose(){
            panel(title){dialog->
                labels.forEachIndexed{i,name->
                    if(key=="search" && web.isChecked && values[i]=="off")return@forEachIndexed
                    choice(icon,name,selected=i==index){
                        index=i
                        update()
                        dialog.dismiss()
                    }
                }
            }
        }
        line.place(icon(icon,title){choose()},44,44)
        line.place(label(title,15),0,-2,1f);line.place(value,-2)
        line.tap{choose()};parent.place(line);parent.place(Space(this),-1,9)
    }
    val start=parent.childCount
    parent.place(label("Yanıtlar",14,fog).apply{pad(10,12)})
    picker("Akıl yürütme","layers","effort",efforts,listOf(0,1,2,3),ui.getInt("effort",0))
    val limits=listOf(0,512,1024,2048,4096,8192,16384,32768,65536,131072,262144,524288,1000000)
    picker("Yanıt token sınırı","chip","tokens",limits.map{if(it==0)"Varsayılan" else java.text.NumberFormat.getIntegerInstance(localeForUi()).format(it)},limits,0)
    parent.place(label("Her yanıt için üst sınırdır. Modelin desteklediği değer daha düşük olabilir.",13,fog).apply{pad(9,6)})
    for(i in start until parent.childCount)modelViews.add(parent.getChildAt(i))
    picker("Arama motoru","globe","search",listOf("Kapalı","Otomatik","Bing","Vikipedi","Tavily"),listOf("off","auto","bing","wiki","tavily"),searchBackend(ui.getString("search","auto")!!))
    parent.place(tavily)
    parent.place(label("Otomatik motor seçimi birden fazla kaynağı tarar. Ne zaman arama yapılacağını sohbet modu belirler.",13,fog).apply{pad(9,8)})
    val advanced=parent.childCount
    picker("Araştırma sınırı","listrows","rounds",listOf("3 araç turu","6 araç turu","9 araç turu","12 araç turu"),listOf(3,6,9,12),3*(ui.getInt("depth",2)+1))
    for((key,title) in listOf("automation" to "Proje ajanı","sources" to "Ek kaynakları göster")){
        val line=row().apply{pad(8,2)}
        val control=Switch(this).apply{isChecked=obj.optBoolean(key,opt(key))}
        draft.put(key,control.isChecked)
        control.setOnCheckedChangeListener{_,v->draft.put(key,v)}
        line.place(label(title,15),0,-2,1f);line.place(control,62,46);line.tap{control.toggle()};parent.place(line)
    }
    parent.place(label("USD / 1M tokens",14,fog).apply{pad(10,12)})
    val rates=row()
    fun fieldRate(key:String,title:String):EditText{
        val part=column()
        part.place(label(title,13,fog).apply{pad(9,4)})
        val view=field("USD",obj.optString(key,"")).apply{
            background=box();inputType=InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        part.place(view);rates.place(part,0,-2,1f)
        return view
    }
    val fields=listOf("inPrice" to fieldRate("inPrice","Giriş"),"outPrice" to fieldRate("outPrice","Çıkış"))
    parent.place(rates)
    parent.place(label("Yeni istekler için tahmin",13,fog).apply{pad(10,8)})
    for(i in advanced until parent.childCount)modelViews.add(parent.getChildAt(i))
    return save@{
        if(!web.isChecked)for((key,view) in fields){
            val raw=view.text.toString().trim().replace(',','.')
            val n=raw.toDoubleOrNull()
            if(raw.isNotEmpty() && (n==null || !n.isFinite() || n !in 0.0..1000000.0)){
                view.error="0 – 1000000";view.requestFocus();return@save false
            }
            draft.put(key,raw)
        }
        val token=tavily.text.toString().trim()
        if(draft.optString("search")=="tavily" && (token.isEmpty() || token.any{it.isWhitespace() || it.isISOControl()})){
            tavily.error=tr("API anahtarı gerekli.");return@save false
        }
        draft.put("tavilyKey",runCatching{Vault.seal(token)}.getOrElse{notice("Anahtar saklanamadı.");return@save false})
        draft.keys().forEach{obj.put(it,draft.get(it))}
        true
    }
}
