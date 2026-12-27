package app.weasel
import android.app.Activity
import android.widget.*
import android.view.*
import android.text.TextUtils
import android.graphics.*
import android.animation.ValueAnimator

private class MeterLine(val a:Activity):View(a){
    private val brush=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeCap=Paint.Cap.ROUND}
    private var value=0f
    private var change:ValueAnimator?=null
    fun move(next:Float){
        change?.cancel()
        if(!a.opt("motion") || !isAttachedToWindow){value=next;invalidate();return}
        change=ValueAnimator.ofFloat(value,next).apply{
            duration=360;addUpdateListener{value=it.animatedValue as Float;invalidate()};start()
        }
    }
    override fun onDetachedFromWindow(){change?.cancel();super.onDetachedFromWindow()}
    override fun onDraw(c:Canvas){
        val r=height/2f
        brush.strokeWidth=height.toFloat()
        brush.color=tone(0xff333333.toInt())
        c.drawLine(r,r,width-r,r,brush)
        brush.color=white
        if(value>0)c.drawLine(r,r,r+value*(width-2*r),r,brush)
    }
}

class Steps(val a:Activity):LinearLayout(a){
    val events=mutableListOf<String>()
    val tasks=mutableListOf<String>()
    private val header=a.row()
    private val heading=a.label("",15).apply{typeface=Typeface.create("sans-serif-medium",0);maxLines=2;ellipsize=TextUtils.TruncateAt.END}
    private val count=a.label("",13,fog)
    private val meter=MeterLine(a)
    private val list=a.column()
    private val note=a.label("",13,fog).apply{pad(2,9);maxLines=3;ellipsize=TextUtils.TruncateAt.END}
    private val arrow=a.icon("next","Adımları göster"){toggle()}
    private var expanded=false
    private var finished=false
    init{
        orientation=VERTICAL;pad(14,7)
        background=a.box(tone(0xff121212.toInt()),18).apply{setStroke(a.dp(1),tone(0xff252525.toInt()))}
        header.place(Orbit(a),19,19);header.place(Space(a),10,1)
        header.place(heading,0,-2,1f);header.place(count,-2)
        header.place(arrow,40,42);header.tap{toggle()}
        place(header);place(meter,-1,3);place(list);place(note)
        meter.visibility=GONE;list.visibility=GONE;note.visibility=GONE
    }
    private fun toggle(){
        expanded=!expanded
        if(a.opt("motion")){
            arrow.animate().rotation(if(expanded)90f else 0f).setDuration(170).start()
            android.transition.TransitionManager.beginDelayedTransition(this,android.transition.AutoTransition().setDuration(160))
        }else arrow.rotation=if(expanded)90f else 0f
        list.visibility=if(expanded)VISIBLE else GONE
        if(expanded)list.appear()
    }
    fun restore(rows:List<String>){
        tasks.addAll(rows);finished=true
        header.removeViewAt(0)
        header.addView(a.icon("listrows","Proje görevleri"){toggle()}.apply{pad(0,0)},0,LayoutParams(a.dp(19),a.dp(19)))
        showTasks()
    }
    private fun showTasks(){
        list.removeAllViews()
        val done=tasks.count{it.startsWith("✓ ")}
        heading.text=a.tr("Proje görevleri")
        count.text="$done / "+tasks.size
        meter.visibility=VISIBLE;meter.move(done.toFloat()/tasks.size.coerceAtLeast(1))
        list.place(Space(a),-1,8)
        for((i,raw) in tasks.withIndex()){
            val line=a.row()
            val complete=raw.startsWith("✓ ")
            val active=!finished && raw.startsWith("▶ ")
            val path=raw.drop(2).substringBefore(" · ")
            val goal=raw.substringAfter(" · ","")
            if(active)line.background=a.box(tone(0xff242424.toInt()),13)
            val marker=when{
                active->Orbit(a)
                complete->a.icon("check","Seçili"){}.apply{pad(4,4);setColorFilter(paper);background=a.box(white);isClickable=false}
                else->a.label((i+1).toString(),11,fog).apply{gravity=Gravity.CENTER;background=a.box(dark).apply{setStroke(a.dp(1),fog)}}
            }
            line.place(Space(a),8,1);line.place(marker,20,20);line.place(Space(a),10,1)
            val body=a.column().apply{pad(2,9)}
            body.place(a.label("",14,if(active || complete)white else fog).apply{text=path;typeface=Typeface.MONOSPACE;maxLines=1;ellipsize=TextUtils.TruncateAt.MIDDLE})
            if(goal.isNotBlank())body.place(a.label("",12,fog).apply{text=goal;maxLines=2;ellipsize=TextUtils.TruncateAt.END})
            line.place(body,0,-2,1f);list.place(line)
            if(active)line.appear()
        }
    }
    fun record(s:String){
        val rows=s.lines()
        if(rows.any{it.startsWith("▶ ")} && rows.all{it.startsWith("▶ ")||it.startsWith("○ ")||it.startsWith("✓ ")}){
            val first=tasks.isEmpty()
            tasks.clear();tasks.addAll(rows)
            if(first && !expanded)toggle()
            showTasks();return
        }
        if(s==events.lastOrNull())return
        events.add(s)
        if(tasks.isNotEmpty()){
            if(s.startsWith("✓ ")){
                val i=tasks.indexOfFirst{it.startsWith("▶ ")}
                if(i>=0){tasks[i]="✓ "+tasks[i].drop(2);showTasks()}
            }
            note.text=s;note.visibility=VISIBLE;note.appear()
            return
        }
        heading.text=s.substringBefore(" · ")
        count.text=events.size.toString()
        if(list.childCount>0){
            val old=list.getChildAt(list.childCount-1) as LinearLayout
            old.getChildAt(0).background=a.box(fog)
            (old.getChildAt(2) as TextView).setTextColor(fog)
        }
        run{
            val item=s
            val row=a.row().apply{pad(3,6)}
            val dot=View(a).apply{background=a.box(white)}
            row.place(dot,6,6);row.place(Space(a),10,1)
            row.place(a.label("",14,white).apply{text=item;setTextIsSelectable(true)},0,-2,1f)
            list.place(row);row.appear()
        }
    }
}
