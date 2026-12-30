package app.weasel
import android.app.Activity
import android.widget.*
import android.view.*
import android.text.TextUtils
import android.graphics.*
class Steps(val a:Activity):LinearLayout(a){
    val events=mutableListOf<String>()
    private val header=a.row()
    private val heading=a.label("",15).apply{typeface=Typeface.create("sans-serif-medium",0);maxLines=2;ellipsize=TextUtils.TruncateAt.END}
    private val count=a.label("",13,fog)
    private val list=a.column()
    private val arrow=a.icon("next","Adımları göster"){toggle()}
    private var expanded=false
    init{
        orientation=VERTICAL;pad(14,7)
        background=a.box(tone(0xff121212.toInt()),18).apply{setStroke(a.dp(1),tone(0xff252525.toInt()))}
        header.place(Orbit(a),19,19);header.place(Space(a),10,1)
        header.place(heading,0,-2,1f);header.place(count,-2)
        header.place(arrow,40,42);header.tap{toggle()}
        place(header);place(list)
        list.visibility=GONE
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
    fun record(s:String){
        if(s==events.lastOrNull())return
        events.add(s)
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
