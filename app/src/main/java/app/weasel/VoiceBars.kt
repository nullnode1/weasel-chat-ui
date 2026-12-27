package app.weasel
import android.content.Context
import android.graphics.*
import android.view.View
import android.os.SystemClock
import kotlin.math.*

class VoiceBars(ctx:Context,val state:()->Int):View(ctx){
    var level=0f
    private var energy=0f
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeCap=Paint.Cap.ROUND}
    private val motion=ctx.opt("motion")
    override fun onDraw(canvas:Canvas){
        val x=width*.5f
        val y=height*.5f
        val r=min(x,y)
        paint.color=white
        canvas.drawCircle(x,y,r,paint)
        paint.strokeWidth=r*.073f
        paint.color=paper
        val t=if(motion)SystemClock.uptimeMillis()*.006 else 0.0
        val mode=state()
        val target=when(mode){1->.16f+.84f*level;2->.85f;else->.08f}
        energy+=(target-energy)*.21f
        for(i in -3..3){
            val wave=(.55+.3*sin(t*1.4+i*.85)+.15*sin(t*2.4-i*1.4)).toFloat()
            val height=r*(.07f+(1-abs(i)*.21f)*if(motion)energy*(.12f+.41f*wave) else .33f)
            val cx=x+i*r*.148f
            canvas.drawLine(cx,y-height,cx,y+height,paint)
        }
        if(motion && isShown)postInvalidateDelayed(28)
    }
}
