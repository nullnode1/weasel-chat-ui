package app.weasel

import android.app.*
import android.content.Context
import android.graphics.*
import android.graphics.drawable.ColorDrawable
import android.view.*
import android.widget.*
import android.text.*
import android.text.style.*
import android.text.method.LinkMovementMethod
import android.animation.ValueAnimator

val Context.ui get()=getSharedPreferences("interface",0)
fun Context.opt(k:String,default:Boolean=true)=ui.getBoolean(k,default)
fun View.pulse(){
    if(context.opt("haptic")) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
}
fun View.slide(close:()->Unit) {
    var start=0f
    setOnTouchListener { _,event->
        if(event.action==MotionEvent.ACTION_DOWN)start=event.rawX
        if(event.action==MotionEvent.ACTION_UP && start-event.rawX>context.dp(60)) close()
        true
    }
}
fun Activity.panel(title:String,side:Boolean=false,build:LinearLayout.(Dialog)->Unit):Dialog {
    val d=Dialog(this,if(!side)dialogSkin else if(light)android.R.style.Theme_Material_Light_Dialog_NoActionBar else android.R.style.Theme_Material_Dialog_NoActionBar).apply{
        requestWindowFeature(Window.FEATURE_NO_TITLE)
    }
    val win=d.window!!
    if(opt("shield",false) || title=="Model bağlantısı")win.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    val frame=column().apply{
        background=box(tone(0xff101010.toInt()),26).apply{
            val r=dp(26).toFloat()
            cornerRadii=if(side) floatArrayOf(0f,0f,r,r,r,r,0f,0f) else floatArrayOf(r,r,r,r,0f,0f,0f,0f)
        }
        pad(15,14)
    }
    val top=row()
    top.place(label(title,21).apply{pad(9,6);typeface=Typeface.DEFAULT_BOLD},0,-2,1f)
    top.place(icon("close","Kapat"){d.dismiss()},46,46)
    if(side)top.slide{d.dismiss()}
    frame.place(top)
    frame.place(Space(this),-1,8)
    if(side)frame.build(d)
    else {
        val list=column()
        list.build(d)
        frame.place(ScrollView(this).apply{addView(list);isVerticalScrollBarEnabled=false},-1,-2,1f)
    }
    if(side)d.setContentView(frame) else {
        val host=FrameLayout(this)
        host.setOnClickListener{d.cancel()}
        frame.isClickable=true
        host.addView(frame,FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM))
        d.setContentView(host)
        win.statusBarColor=Color.TRANSPARENT
    }
    win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    win.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS or WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION or WindowManager.LayoutParams.FLAG_FULLSCREEN)
    win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
    win.setDimAmount(0.60f)
    win.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
    win.navigationBarColor=tone(0xff101010.toInt())
    if(light)win.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
    if(android.os.Build.VERSION.SDK_INT>=29)win.isNavigationBarContrastEnforced=false
    win.setGravity(if(side)Gravity.LEFT else Gravity.BOTTOM)
    win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
    frame.isFocusableInTouchMode=true;frame.requestFocus()
    if(opt("motion"))win.setWindowAnimations(resources.getIdentifier(if(side)"left" else "bottom","style",packageName))
    d.setCanceledOnTouchOutside(true)
    d.show()
    win.setLayout(if(side)minOf(dp(355),(resources.displayMetrics.widthPixels*.86).toInt()) else -1,-1)
    return d
}
fun LinearLayout.choice(image:String,title:String,sub:String="",selected:Boolean=false,action:()->Unit) {
    val c=context
    val line=c.row()
    if(selected)line.background=c.box(tone(0xff252525.toInt()),18)
    val words=c.column().apply{pad(5,13)}
    words.place(c.label(title,16))
    if(sub.isNotBlank())words.place(c.label(sub,13,fog).apply{setPadding(0,c.dp(3),0,0)})
    line.place(c.icon(image,title,action),46,46)
    line.place(words,0,-2,1f)
    if(selected)line.place(c.icon("check","Seçili",action),44,44)
    line.tap(action);place(line);place(Space(context),-1,10)
}
fun EditText.watch(block:(String)->Unit){
    addTextChangedListener(object:TextWatcher{
        override fun afterTextChanged(s:Editable?)=block(s.toString())
        override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
        override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){}
    })
}
class Orbit(ctx:Context):View(ctx){
    val p=Paint(Paint.ANTI_ALIAS_FLAG)
    val spin=ValueAnimator.ofFloat(0f,360f).apply{
        duration=1100;repeatCount=ValueAnimator.INFINITE
        interpolator=android.view.animation.LinearInterpolator()
        addUpdateListener{rotation=it.animatedValue as Float}
    }
    override fun onAttachedToWindow(){super.onAttachedToWindow();if(context.opt("motion"))spin.start()}
    override fun onDetachedFromWindow(){spin.cancel();super.onDetachedFromWindow()}
    override fun onDraw(c:Canvas){
        val r=minOf(width,height)/2f
        c.translate(width/2f,height/2f)
        p.color=white
        for(i in 0..11){
            p.alpha=35+18*i
            c.drawCircle(0f,-r*.73f,r*.104f,p)
            c.rotate(30f)
        }
    }
}
