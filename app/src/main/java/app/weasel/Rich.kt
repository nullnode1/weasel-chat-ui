package app.weasel
import org.commonmark.parser.Parser
import org.commonmark.node.*
import org.commonmark.ext.gfm.tables.*
import org.commonmark.ext.gfm.strikethrough.*
import org.commonmark.ext.task.list.items.*
import android.content.*
import android.graphics.*
import android.text.*
import android.text.style.*
import android.text.method.LinkMovementMethod
import android.view.*
import android.widget.*

object Markdown {
    private val parser by lazy { Parser.builder().extensions(listOf(TablesExtension.create(),StrikethroughExtension.create(),TaskListItemsExtension.create())).build() }
    fun parse(text:String)=parser.parse(text)
}
private fun Node.children()=generateSequence(firstChild){it.next}
private fun inlineText(parent:Node,pictures:MutableList<Image>?=null):SpannableStringBuilder{
    val out=SpannableStringBuilder()
    fun visit(node:Node,depth:Int){
        if(depth>48)return
        if(node is Image && pictures!=null){
            pictures.add(node);out.append('\uFFFC');return
        }
        val start=out.length
        fun style(span:Any){if(out.length>start)out.setSpan(span,start,out.length,33)}
        when(node){
            is Text->out.append(node.literal)
            is Code->{out.append(node.literal);style(TypefaceSpan("monospace"));style(BackgroundColorSpan(tone(0xff292929.toInt())));style(RelativeSizeSpan(.93f))}
            is SoftLineBreak,is HardLineBreak->out.append('\n')
            is HtmlInline->out.append(if(node.literal.matches(Regex("(?i)<br\\s*/?>")))"\n" else node.literal)
            is TaskListItemMarker->out.append(if(node.isChecked)"☑  " else "☐  ")
            else->node.children().forEach{visit(it,depth+1)}
        }
        when(node){
            is StrongEmphasis->style(StyleSpan(Typeface.BOLD))
            is Emphasis->style(StyleSpan(Typeface.ITALIC))
            is Strikethrough->style(StrikethroughSpan())
            is Link,is Image->{
                val url=if(node is Link)node.destination else (node as Image).destination
                if(out.length==start)out.append(url)
                if(safeResult(url))style(URLSpan(url))
            }
        }
    }
    visit(parent,0)
    for(m in Regex("""https?://[^\s<>]+""").findAll(out)){
        val i=m.range.first
        if(out.getSpans(i,i+m.value.length,URLSpan::class.java).isEmpty()){
            val url=m.value.trimEnd('.',',',')',';')
            if(safeResult(url))out.setSpan(URLSpan(url),i,i+url.length,33)
        }
    }
    return out
}
fun Main.richText(host:LinearLayout,raw:String,allowRemote:Boolean){
    val size=15+2*ui.getInt("size",1)
    fun prose(text:CharSequence,sp:Int=size)=label("",sp,tone(0xffededed.toInt())).apply{
        this.text=text;pad(1,5);setLineSpacing(dp(3).toFloat(),1f)
        setTextIsSelectable(true);setLinkTextColor(white);movementMethod=LinkMovementMethod.getInstance()
    }
    fun scroll(v:View)=object:HorizontalScrollView(this){
        private var sx=0f
        private var sy=0f
        override fun dispatchTouchEvent(e:MotionEvent):Boolean{
            if(e.actionMasked==MotionEvent.ACTION_DOWN){
                sx=e.x;sy=e.y;parent.requestDisallowInterceptTouchEvent(true)
                this@richText.startX=10000f
            }
            if(e.actionMasked==MotionEvent.ACTION_MOVE && kotlin.math.abs(e.y-sy)>maxOf(context.dp(8).toFloat(),kotlin.math.abs(e.x-sx)))
                parent.requestDisallowInterceptTouchEvent(false)
            return super.dispatchTouchEvent(e)
        }
    }.apply{addView(v,-2,-2);isFillViewport=true;isHorizontalScrollBarEnabled=true}
    fun code(parent:LinearLayout,info:String,src:String){
        val card=column().apply{background=box(tone(0xff141414.toInt()),17);clipToOutline=true}
        val head=row().apply{setBackgroundColor(tone(0xff222222.toInt()));pad(6,0)}
        head.place(label("",13).apply{text=info.ifBlank{tr("Kod")};pad(8,4);maxLines=2;ellipsize=TextUtils.TruncateAt.END},0,-2,1f)
        head.place(icon("copy","Kodu kopyala"){
            getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(info,src))
            notice("Kopyalandı")
        },44,44)
        card.place(head)
        val view=label("",size-2).apply{
            typeface=Typeface.MONOSPACE;pad(14,14);setHorizontallyScrolling(true)
            text=src.removeSuffix("\n")
        }
        card.place(scroll(view));parent.place(card);parent.place(Space(this),-1,10)
    }
    fun table(parent:LinearLayout,node:TableBlock){
        val grid=TableLayout(this).apply{background=box(tone(0xff151515.toInt()),15);clipToOutline=true}
        var cells=0
        for(section in node.children())for(line in section.children()){
            val row=android.widget.TableRow(this)
            if(++cells%2==0)row.setBackgroundColor(tone(0xff191919.toInt()))
            for(col in line.children().filterIsInstance<TableCell>()){
                val cell=prose(inlineText(col),size-2).apply{
                    maxWidth=dp(254);minWidth=dp(74);pad(13,11)
                    gravity=when(col.alignment?.name){"RIGHT"->Gravity.RIGHT;"CENTER"->Gravity.CENTER;else->Gravity.LEFT}
                    if(col.isHeader){typeface=Typeface.DEFAULT_BOLD;setBackgroundColor(tone(0xff292929.toInt()))}
                }
                row.addView(cell,android.widget.TableRow.LayoutParams(-2,-1))
            }
            grid.addView(row)
        }
        parent.place(scroll(grid));parent.place(Space(this),-1,10)
    }
    var imageCount=0
    fun paragraph(parent:LinearLayout,node:Node){
        val images=mutableListOf<Image>()
        val body=inlineText(node,images)
        var from=0
        for(image in images){
            val at=body.indexOf('\uFFFC',from)
            if(at<0)break
            val before=body.subSequence(from,at)
            if(before.isNotBlank())parent.place(prose(before))
            val alt=inlineText(image).toString().take(180)
            markdownPicture(parent,image.destination,alt,++imageCount<=5 && allowRemote)
            from=at+1
        }
        val rest=body.subSequence(from,body.length)
        if(rest.isNotBlank())parent.place(prose(rest))
    }
    fun render(parent:LinearLayout,node:Node,level:Int){
        if(level>12){parent.place(prose(inlineText(node)));return}
        when(node){
            is Paragraph->paragraph(parent,node)
            is FencedCodeBlock->when{
                isDiagram(node.literal)->diagram(parent,node.literal)
                level==0 && node.info.lowercase().trim() in setOf("md","markdown") &&
                    node.literal.contains("![") && node.literal.contains("https://")->{
                    Markdown.parse(node.literal).children().forEach{render(parent,it,level+1)}
                }
                else->code(parent,node.info.removePrefix("file:"),node.literal)
            }
            is IndentedCodeBlock->if(isDiagram(node.literal))diagram(parent,node.literal) else code(parent,"",node.literal)
            is TableBlock->table(parent,node)
            is ThematicBreak->parent.place(View(this).apply{setBackgroundColor(tone(0xff444444.toInt()))},-1,1)
            is Heading->parent.place(prose(inlineText(node),size+maxOf(1,8-node.level*2)).apply{typeface=Typeface.DEFAULT_BOLD;pad(1,9)})
            is HtmlBlock->if(isDiagram(node.literal))diagram(parent,node.literal) else parent.place(prose(node.literal))
            is LinkReferenceDefinition->Unit
            is BlockQuote->{
                val box=row();box.place(View(this).apply{background=box(fog,2)},3,-1)
                val quote=column().apply{pad(7,1)}
                node.children().forEach{render(quote,it,level+1)}
                box.place(quote,0,-2,1f);parent.place(box)
            }
            is ListBlock->{
                var n=(node as? OrderedList)?.markerStartNumber?:1
                for(item in node.children()){
                    val line=row().apply{gravity=Gravity.TOP}
                    if(item.firstChild !is TaskListItemMarker)line.place(prose(if(node is OrderedList)"${n++}. " else "• "),-2)
                    val part=column()
                    for(b in item.children())if(b is TaskListItemMarker)line.place(prose(inlineText(b)),-2) else render(part,b,level+1)
                    line.place(part,0,-2,1f);parent.place(line)
                }
            }
            else->parent.place(prose(inlineText(node)))
        }
    }
    val result=column()
    try{
        val doc=Markdown.parse(diagramMarkdown(raw))
        var count=0
        doc.accept(object:AbstractVisitor(){override fun visitChildren(parent:Node){require(++count<1600);super.visitChildren(parent)}})
        doc.children().forEach{render(result,it,0)}
        host.place(result)
    }catch(_:Exception){host.place(prose(raw))}catch(_:StackOverflowError){host.place(prose(raw))}
}
