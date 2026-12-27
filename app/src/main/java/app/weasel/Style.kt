package app.weasel

import android.content.Context
import android.graphics.*
import android.graphics.drawable.*
import android.view.*
import android.widget.*
import android.content.res.ColorStateList
import android.animation.ValueAnimator

fun Context.dp(v:Int)=(resources.displayMetrics.density*v+.5f).toInt()
fun Context.box(bg:Int=dark,r:Int=22)=GradientDrawable().apply { setColor(bg); cornerRadius=dp(r).toFloat() }
fun Context.row()=LinearLayout(this).apply{ gravity=Gravity.CENTER_VERTICAL }
fun Context.column()=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
fun Context.label(s:String,size:Int=16,color:Int=white)=TextView(this).apply {
    text=this@label.tr(s); textSize=size.toFloat(); setTextColor(color); setLineSpacing(dp(2).toFloat(),1f)
}
fun View.pad(x:Int,y:Int)=setPadding(context.dp(x),context.dp(y),context.dp(x),context.dp(y))
fun LinearLayout.place(v:View,w:Int=-1,h:Int=-2,weight:Float=0f){
    val params=LinearLayout.LayoutParams(if(w>0)context.dp(w) else w,if(h>0)context.dp(h) else h,weight)
    if(orientation==LinearLayout.HORIZONTAL && childCount>0 && v !is Space && getChildAt(childCount-1) !is Space)params.marginStart=context.dp(5)
    addView(v,params)
}
fun View.appear(){
    if(!context.opt("motion"))return
    alpha=0f; translationY=context.dp(9).toFloat()
    animate().translationY(0f).alpha(1f).setDuration(230).start()
}
fun View.tap(action:()->Unit){
    setOnClickListener {
        if(context.opt("motion") && this is ImageView){
            animate().cancel();scaleX=.86f;scaleY=.86f
            animate().scaleX(1f).scaleY(1f).setDuration(180).setInterpolator(android.view.animation.OvershootInterpolator()).start()
        }
        pulse(); action()
    }
    if(this is android.widget.ImageView || this is LinearLayout || this is TextView)
        foreground=RippleDrawable(ColorStateList.valueOf(if(light)0x19000000 else 0x33ffffff),null,context.box(white))
}
fun Context.icon(name:String,desc:String,action:()->Unit)=ImageView(this).apply{
    contentDescription=this@icon.tr(desc)
    setImageResource(resources.getIdentifier(name,"drawable",packageName))
    setColorFilter(tone(0xffcccccc.toInt())); pad(12,12); tap(action)
}
class Composer(ctx:Context):LinearLayout(ctx) {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val unit=resources.displayMetrics.density
    private var focusValue=0f
    private var anim:ValueAnimator?=null
    init {
        setWillNotDraw(false)
        orientation=VERTICAL
        pad(21,19)
    }
    fun glow(focused:Boolean) {
        if(!context.opt("motion")){focusValue=if(focused)1f else 0f;invalidate();return}
        anim?.cancel()
        anim=ValueAnimator.ofFloat(focusValue,if(focused)1f else 0f).apply {
            duration=260
            addUpdateListener { focusValue=it.animatedValue as Float; invalidate() }
            start()
        }
    }
    override fun onDraw(c:Canvas) {
        val b=RectF(12*unit,12*unit,width-12*unit,height-12*unit)
        val radius=28*unit
        p.style=Paint.Style.STROKE
        p.color=white
        for(i in 10 downTo 1){
            p.alpha=((1+focusValue)*15/(i+1)).toInt()
            p.strokeWidth=i*unit*1.8f
            c.drawRoundRect(b,radius,radius,p)
        }
        p.style=Paint.Style.FILL; p.color=tone(0xff080808.toInt())
        c.drawRoundRect(b,radius,radius,p)
        p.style=Paint.Style.STROKE
        p.strokeWidth=(.85f+.3f*focusValue)*unit
        p.color=white; p.alpha=(115+115*focusValue).toInt()
        c.drawRoundRect(b,radius,radius,p)
    }
}
