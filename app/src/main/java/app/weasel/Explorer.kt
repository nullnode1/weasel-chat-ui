package app.weasel

import android.app.Dialog
import android.content.*
import android.graphics.*
import android.text.*
import android.view.*
import android.widget.*
import org.json.JSONObject

private fun Main.fullPage(content:View,back:()->Unit):Dialog{
    val d=object:Dialog(this,dialogSkin){override fun onBackPressed(){back()}}
    if(opt("shield",false))d.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    content.setBackgroundColor(paper)
    d.setContentView(content)
    d.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
    d.show();d.window?.skin();d.window?.setLayout(-1,-1)
    content.appear()
    return d
}
fun Main.directory(obj:JSONObject,prefix:String=""){
    if(job!=null)return notice("Yanıtın bitmesini bekle.")
    val files=obj.getJSONObject("files")
    val key=obj.getString("id")
    if(workProject==key)return notice("Proje üzerinde çalışılıyor.")
    var folder=prefix
    var grid=opt("grid",false)
    val root=column().apply{pad(14,8);isFocusableInTouchMode=true}
    val title=row()
    val crumbs=row()
    val list=column()
    val scroll=ScrollView(this).apply{addView(list)}
    val search=field("Dosyalarda ara").apply{background=box(dark,16)}
    lateinit var dialog:Dialog
    lateinit var draw:()->Unit
    fun navigate(p:String){
        folder=p;search.setText("");scroll.scrollTo(0,0)
        list.appear()
    }
    fun back(){
        if(search.length()>0)search.setText("")
        else if(folder.isNotBlank())navigate(parentPath(folder)) else dialog.dismiss()
    }
    fun replace(next:JSONObject){
        if(!write("project",next))return
        if(meta.optString("project")==key && !next.getJSONObject("files").has(meta.optString("shared"))){
            meta.remove("shared");persist();refresh()
        }
        dialog.dismiss()
        directory(next,folder)
    }
    fun change(path:String,dest:String?,duplicate:Boolean=false){
        val updated=runCatching{transformFiles(files,path,dest,duplicate)}.getOrElse{
            return notice("Geçerli ve benzersiz bir dosya yolu yaz.")
        }
        replace(JSONObject(obj.toString()).put("files",updated))
    }
    fun edit(path:String){
        dialog.dismiss()
        editFile(obj,path,if(path.isBlank())folder else parentPath(path))
    }
    fun menu(path:String){
        panel(path){sheet->
            if(!path.endsWith("/")){
                choice("edit","Dosyayı düzenle"){sheet.dismiss();edit(path)}
                if(path.endsWith(".html"))previewButton(this,path,obj)
                if(path.endsWith(".py"))choice("code","Termux’ta çalıştır"){sheet.dismiss();confirmRun(files,path)}
                choice("copy","İçeriği kopyala"){
                    getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(path,files.getString(path)))
                    sheet.dismiss();notice("Kopyalandı")
                }
            }
            fun destination(duplicate:Boolean){
                sheet.dismiss()
                panel(if(duplicate)"Kopyala" else "Adını değiştir"){d->
                    val name=path.removeSuffix("/")
                    val input=field("Dosya yolu",if(duplicate)parentPath(path)+"copy-"+name.substringAfterLast('/') else name).apply{background=box()}
                    place(input)
                    place(label("Dosya yolu",13,fog).apply{pad(12,9)})
                    choice("check","Kaydet"){
                        val next=input.text.toString().trim()
                        if(!validPath(next) || next==name)return@choice notice("Geçerli ve benzersiz bir dosya yolu yaz.")
                        d.dismiss();change(path,next,duplicate)
                    }
                }
            }
            choice("copy","Kopyala"){destination(true)}
            choice("edit","Adını değiştir","Dosya yolu"){destination(false)}
            choice("trash","Sil"){
                sheet.dismiss()
                panel("Kalıcı olarak sil?"){d->
                    choice("trash","Sil",path){d.dismiss();change(path,null)}
                    choice("close","Vazgeç"){d.dismiss()}
                }
            }
        }
    }
    fun tools(){
        panel("Proje dosyaları"){d->
            choice("plus","Yeni dosya"){d.dismiss();edit("")}
            choice("folder","Yeni klasör","src/main.kt"){
                d.dismiss()
                panel("Yeni klasör"){q->
                    val f=field("Dosya yolu",folder).apply{background=box()};place(f)
                    choice("plus","Dosya oluştur"){
                        val dir=f.text.toString().trim().removeSuffix("/")
                        if(!validPath(dir) || files.has(dir))return@choice notice("Geçerli ve benzersiz bir dosya yolu yaz.")
                        q.dismiss();dialog.dismiss();editFile(obj,"",dir+"/",folder)
                    }
                }
            }
            val undo=getSharedPreferences("undo",0)
            if(undo.contains(key))choice("undo","Son ajan değişikliklerini geri al"){
                d.dismiss()
                panel("Geri al"){ask->
                    choice("check","Geri al","Sonraki dosya düzenlemeleri de geri alınır."){
                        val original=runCatching{JSONObject(unlocked(undo.getString(key,"")!!))}.getOrNull()?:return@choice notice("Kaydedilemedi.")
                        val restored=JSONObject(obj.toString()).put("files",original.getJSONObject("files"))
                        if(write("project",restored)){
                            undo.edit().remove(key).apply();ask.dismiss();dialog.dismiss();directory(restored)
                        }
                    }
                }
            }
            if(files.length()>0)choice("save","ZIP olarak dışa aktar"){
                d.dismiss();zipPending=key
                startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip").putExtra(Intent.EXTRA_TITLE,"Weasel-project.zip"),42)
            }
        }
    }
    title.place(icon("next","Geri"){back()}.apply{rotation=180f},44,44)
    title.place(label("Proje dosyaları",19).apply{typeface=Typeface.DEFAULT_BOLD;maxLines=2},0,-2,1f)
    val layoutButton=icon("grid","Görünüm"){}
    fun redrawIcon(){layoutButton.setImageResource(resources.getIdentifier(if(grid)"listrows" else "grid","drawable",packageName))}
    layoutButton.tap{grid=!grid;ui.edit().putBoolean("grid",grid).apply();redrawIcon();draw();list.appear()}
    redrawIcon()
    title.place(layoutButton,44,44)
    title.place(icon("more","Araçlar"){tools()},44,44)
    root.place(title)
    val pathBar=HorizontalScrollView(this).apply{addView(crumbs);isHorizontalScrollBarEnabled=false}
    root.place(pathBar)
    root.place(search,-1,46)
    val count=label("",13,fog).apply{pad(8,11)}
    root.place(count);root.place(scroll,-1,0,1f)
    val add=label("+   "+tr("Yeni dosya"),16,paper).apply{background=box(white,18);gravity=Gravity.CENTER;tap{edit("")}}
    root.place(Space(this),-1,8);root.place(add,-1,48)
    val paths=files.keys().asSequence().sorted().toList()
    draw={
        crumbs.removeAllViews();list.removeAllViews()
        fun crumb(name:String,dest:String){
            crumbs.place(label("",14,if(folder==dest)white else fog).apply{text=name;pad(8,12);tap{navigate(dest)}},-2)
        }
        crumb(obj.getString("name"),"")
        var dir=""
        for(name in folder.split('/').filter{it.isNotBlank()}){
            crumbs.place(label("/",14,fog),-2);dir+=name+"/";crumb(name,dir)
        }
        pathBar.post{pathBar.fullScroll(View.FOCUS_RIGHT)}
        val query=search.text.toString().trim()
        val shown=paths.filter{it.startsWith(folder) && it.contains(query,true)}.map{
            val relative=it.removePrefix(folder)
            if(query.isBlank() && '/' in relative)folder+relative.substringBefore('/')+"/" else it
        }.distinct().sortedWith(compareBy<String>{!it.endsWith("/")}.thenBy{it.lowercase()})
        count.text=if(shown.isEmpty())tr("Sonuç bulunamadı") else tr("Proje dosyaları")+"   ·   "+shown.size
        for(group in shown.chunked(if(grid)2 else 1)){
            val line=row()
            for(path in group){
                val section=path.endsWith('/')
                val name=path.removeSuffix("/").substringAfterLast('/')
                fun open(){if(section)navigate(path) else edit(path)}
                val tile=if(grid)column() else row()
                tile.background=box(tone(0xff141414.toInt()),17)
                tile.pad(7,6)
                val badge=icon(if(section)"folder" else if(name.endsWith(".txt"))"file" else "code",name){open()}.apply{pad(9,9)}
                val more=icon("more","Araçlar"){menu(path)}
                val details=column().apply{pad(6,4)}
                details.place(label("",15).apply{text=if(query.isBlank())name else path;maxLines=if(grid)2 else 1;ellipsize=TextUtils.TruncateAt.MIDDLE})
                val desc=if(section)tr(paths.count{it.startsWith(path)}.toString()+" dosya") else name.substringAfterLast('.',"TXT").uppercase()+"  ·  "+files.getString(path).toByteArray().size+" B"
                details.place(label(desc,12,fog).apply{setSingleLine();ellipsize=TextUtils.TruncateAt.END})
                if(grid){
                    val icons=row();icons.place(badge,42,42);icons.place(Space(this),0,1,1f);icons.place(more,44,44)
                    tile.place(icons);tile.place(details,-1,73)
                }else{tile.place(badge,42,42);tile.place(details,0,-2,1f);tile.place(more,44,44)}
                tile.tap{open()};tile.setOnLongClickListener{menu(path);true}
                if(line.childCount>0)line.place(Space(this),10,1)
                line.place(tile,0,-2,1f)
            }
            if(grid && group.size==1){line.place(Space(this),10,1);line.place(Space(this),0,1,1f)}
            list.place(line);list.place(Space(this),-1,9)
        }
    }
    search.watch{draw()}
    draw();root.requestFocus()
    dialog=fullPage(root){back()}
}

private class SourceEdit(a:Main):EditText(a){
    private val ink=Paint(Paint.ANTI_ALIAS_FLAG).apply{
        color=fog;typeface=Typeface.MONOSPACE;textSize=a.dp(11).toFloat();textAlign=Paint.Align.RIGHT
    }
    init{
        background=a.box(tone(0xff121212.toInt()),15)
        inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        typeface=Typeface.MONOSPACE;setTextColor(white);textSize=14f
        setLineSpacing(a.dp(4).toFloat(),1f)
        setPadding(a.dp(58),a.dp(14),a.dp(12),a.dp(14))
        setHorizontallyScrolling(true)
        isHorizontalScrollBarEnabled=true
        gravity=Gravity.TOP or Gravity.START
        isVerticalScrollBarEnabled=true
        filters=arrayOf(InputFilter.LengthFilter(100000))
        isSaveEnabled=false
        imeOptions=android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
    }
    private var originX=0f
    private var originY=0f
    private var initialX=0
    private var limitX=0
    private var dragging=false
    private var vertical=false
    private val slop=ViewConfiguration.get(a).scaledTouchSlop
    override fun onTouchEvent(event:MotionEvent):Boolean{
        when(event.actionMasked){
            MotionEvent.ACTION_DOWN->{
                originX=event.x;originY=event.y;initialX=scrollX;dragging=false;vertical=false
                val lines=layout
                limitX=if(lines==null)0 else {
                    val first=lines.getLineForVertical((scrollY-paddingTop).coerceAtLeast(0))
                    val last=lines.getLineForVertical(scrollY+height)
                    val longest=(first..last).maxOfOrNull{lines.getLineWidth(it)}?:0f
                    maxOf(initialX,kotlin.math.ceil(longest).toInt()+paddingLeft+paddingRight-width+3)
                }
            }
            MotionEvent.ACTION_MOVE->{
                val dx=originX-event.x
                val dy=kotlin.math.abs(event.y-originY)
                if(!dragging && dy>slop && dy>kotlin.math.abs(dx))vertical=true
                if(!vertical && limitX>0 && !dragging && kotlin.math.abs(dx)>slop && kotlin.math.abs(dx)>dy && event.eventTime-event.downTime<ViewConfiguration.getLongPressTimeout()){
                    val cancel=MotionEvent.obtain(event)
                    cancel.action=MotionEvent.ACTION_CANCEL;super.onTouchEvent(cancel);cancel.recycle()
                    parent.requestDisallowInterceptTouchEvent(true);dragging=true
                }
                if(dragging){scrollTo((initialX+dx.toInt()).coerceIn(0,limitX),scrollY);return true}
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->if(dragging){
                dragging=false;parent.requestDisallowInterceptTouchEvent(false);return true
            }
        }
        return super.onTouchEvent(event)
    }
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        val l=layout?:return
        val x=scrollX+paddingLeft-context.dp(9).toFloat()
        ink.color=tone(0xff121212.toInt())
        c.drawRect(scrollX.toFloat(),scrollY.toFloat(),x,scrollY+height.toFloat(),ink)
        ink.color=fog
        val first=l.getLineForVertical((scrollY-paddingTop).coerceAtLeast(0))
        var n=1
        for(j in 0 until l.getLineStart(first))if(text[j]=='\n')n++
        for(i in first..l.getLineForVertical(scrollY+height)){
            if(i>0 && text[l.getLineStart(i)-1]!='\n')continue
            c.drawText((n++).toString(),x-context.dp(7),paddingTop+l.getLineBaseline(i).toFloat(),ink)
        }
    }
}

private fun Main.editFile(obj:JSONObject,path:String,initial:String,backFolder:String=initial){
    val orig=obj.getJSONObject("files")
    val key=obj.getString("id")
    if(workProject==key)return notice("Proje üzerinde çalışılıyor.")
    val before=orig.optString(path)
    val root=column().apply{pad(12,8)}
    val top=row()
    val code=SourceEdit(this).apply{setText(before)}
    val name=field("Dosya yolu",path.ifEmpty{initial}).apply{background=box(dark,14);setSelection(length())}
    val summary=label("",13,fog).apply{pad(6,9)}
    lateinit var screen:Dialog
    fun close(){screen.dismiss();directory(obj,backFolder)}
    fun dirty()=code.text.toString()!=before || name.text.toString()!=path.ifEmpty{initial}
    fun leave(){
        if(!dirty())return close()
        panel("Kaydedilmemiş değişiklikler"){ask->
            choice("trash","Kaydetmeden çık"){ask.dismiss();close()}
            choice("edit","Düzenlemeye devam et"){ask.dismiss()}
        }
    }
    fun save(share:Boolean){
        val next=name.text.toString().trim()
        if(!usable(orig,next,path) || (next!=path && orig.has(next)))return notice("Geçerli ve benzersiz bir dosya yolu yaz.")
        if(share && code.length()>32000)return notice("Model için en fazla 32.000 karakter seçebilirsin.")
        val updated=JSONObject(obj.toString())
        val files=updated.getJSONObject("files")
        files.remove(path);files.put(next,code.text.toString())
        if(!write("project",updated))return
        screen.dismiss()
        if(share){
            if(meta.optString("project")!=key){open("");selectEntry("project",key)}
            meta.put("shared",next);persist();refresh();draft()
        }else{
            if(meta.optString("project")==key && meta.optString("shared")==path && path.isNotBlank() && (path!=next || code.length()>32000)){
                meta.remove("shared");persist();refresh()
            }
            directory(updated,parentPath(next));notice("Kaydedildi")
        }
    }
    top.place(icon("next","Geri"){leave()}.apply{rotation=180f},44,44)
    top.place(label(if(path.isBlank())"Yeni dosya" else "Dosyayı düzenle",17).apply{maxLines=2},0,-2,1f)
    top.place(icon("more","Araçlar"){
        panel("Araçlar"){d->
            choice("copy","İçeriği kopyala"){
                getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Weasel",code.text.toString()))
                d.dismiss();notice("Kopyalandı")
            }
            choice("chat","Kaydet ve modele ekle","Seçimi kaldırana kadar bu dosya her istekte gönderilir."){d.dismiss();save(true)}
            if(path.endsWith(".py"))choice("code","Termux’ta çalıştır"){
                if(dirty())return@choice notice("Önce değişiklikleri kaydet.")
                d.dismiss();confirmRun(orig,path)
            }
            if(!dirty() && path.endsWith(".html"))previewButton(this,path,obj)
        }
    },44,44)
    top.place(label("Kaydet",14,paper).apply{pad(14,10);background=box(white);tap{save(false)}},-2)
    root.place(top);root.place(Space(this),-1,9);root.place(name)
    fun update(){summary.text=(if(dirty())"●   " else "")+"UTF-8    ·    "+tr(code.length().toString()+" karakter")}
    val tokens=Regex("""//[^\n]*|#[^\n]*|"[^"\n]*"|'[^'\n]*'|</?[a-zA-Z][\w-]*|\b(?:private|public|class|return|fun|val|var|def|for|while|if|else|import|from|let|const|function|true|false|null|new|async|await|try|catch|this|void|int|String)\b""")
    val highlight=Runnable{
        val doc=code.text
        doc.getSpans(0,doc.length,android.text.style.ForegroundColorSpan::class.java).forEach{doc.removeSpan(it)}
        if(doc.length<=45000)for(match in tokens.findAll(doc).take(1400)){
            val color=when(match.value.first()){
                '#','/'->fog
                '"','\''->if(light)0xff08634e.toInt() else 0xffa3dbc3.toInt()
                else->if(light)0xff5140a1.toInt() else 0xffcbb6ff.toInt()
            }
            doc.setSpan(android.text.style.ForegroundColorSpan(color),match.range.first,match.range.last+1,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }
    name.watch{update()};code.watch{update();code.removeCallbacks(highlight);code.postDelayed(highlight,220)}
    update();code.post(highlight)
    root.place(summary);root.place(code,-1,0,1f)
    val keys=row()
    fun tool(title:String,run:()->Unit){
        keys.place(label(title,14).apply{gravity=Gravity.CENTER;pad(12,9);tap(run)},-2,46)
    }
    tool("↶"){code.onTextContextMenuItem(android.R.id.undo)}
    tool("↷"){code.onTextContextMenuItem(android.R.id.redo)}
    var wrapped=false
    tool("Satır kaydır"){wrapped=!wrapped;code.setHorizontallyScrolling(!wrapped);code.scrollTo(0,code.scrollY);code.requestLayout()}
    tool("Satıra git"){
        panel("Satıra git"){d->
            val line=field("Satır numarası").apply{background=box();inputType=InputType.TYPE_CLASS_NUMBER}
            place(line)
            choice("next","Git"){
                val n=line.text.toString().toIntOrNull()?:return@choice
                if(n !in 1..code.length()+1)return@choice notice("Geçersiz satır")
                var offset=0
                repeat(n-1){
                    val end=code.text.indexOf('\n',offset)
                    if(end<0)return@choice notice("Geçersiz satır")
                    offset=end+1
                }
                d.dismiss();code.requestFocus();code.setSelection(offset)
            }
        }
    }
    tool("Bul"){
        panel("Bul ve değiştir"){d->
            val find=field("Ara").apply{background=box()}
            val replace=field("Yeni metin").apply{background=box()}
            place(find);place(Space(this@editFile),-1,8);place(replace)
            choice("next","Sonrakini bul"){
                val term=find.text.toString()
                if(term.isEmpty())return@choice
                val pos=code.text.indexOf(term,code.selectionEnd.coerceAtLeast(0)).takeIf{it>=0}?:code.text.indexOf(term)
                if(pos<0)return@choice notice("Sonuç bulunamadı")
                d.dismiss();code.requestFocus();code.setSelection(pos,pos+term.length)
            }
            choice("edit","Tümünü değiştir"){
                val term=find.text.toString()
                if(term.isBlank())return@choice
                val newer=replace.text.toString()
                val count=Regex(Regex.escape(term)).findAll(code.text).count()
                if(code.length().toLong()+count.toLong()*(newer.length-term.length)>100000)return@choice notice("Dosya çok büyük.")
                code.text.replace(0,code.length(),code.text.toString().replace(term,newer));d.dismiss()
            }
        }
    }
    for(s in listOf("⇥","{","}","(",")","[","]","<",">","=","/",";","\"","'")){
        keys.place(label(s,17).apply{gravity=Gravity.CENTER;typeface=Typeface.MONOSPACE;tap{
            code.requestFocus()
            val a=code.selectionStart.coerceAtLeast(0)
            val b=code.selectionEnd.coerceAtLeast(0)
            code.text.replace(minOf(a,b),maxOf(a,b),if(s=="⇥")"    " else s)
        }},40,46)
    }
    root.place(HorizontalScrollView(this).apply{addView(keys);isHorizontalScrollBarEnabled=false})
    screen=fullPage(root){leave()}
    if(path.isNotBlank())code.requestFocus()
}
