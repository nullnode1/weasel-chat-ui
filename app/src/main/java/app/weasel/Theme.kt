package app.weasel
import android.app.*
import android.graphics.Color
import android.view.*
import android.os.Build

var light=false
val white get()=if(light)0xff151515.toInt() else Color.WHITE
val fog get()=if(light)0xff616161.toInt() else 0xffaaaaaa.toInt()
val paper get()=if(light)Color.WHITE else Color.BLACK
val dark get()=tone(0xff191919.toInt())
fun tone(rgb:Int):Int{
    if(!light)return rgb
    val v=Color.red(rgb)
    val g=when{
        v==0->255
        v<64->(258-v*0.83f).toInt().coerceAtMost(255)
        v<128->255-v
        else->maxOf(22,255-v)
    }
    return Color.argb(Color.alpha(rgb),g,g,g)
}
val dialogSkin get()=if(light)android.R.style.Theme_Material_Light_NoActionBar else android.R.style.Theme_Material_NoActionBar
fun Window.skin(){
    statusBarColor=paper;navigationBarColor=paper
    decorView.systemUiVisibility=if(light)View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0
}
fun Main.themeMenu(){
    if(job!=null || running!=null)return notice("Önce etkin yanıtı durdur.")
    panel("Tema"){d->
        for((value,name) in listOf(false to "Karanlık",true to "Açık")){
            choice(if(value)"sun" else "appearance",name,selected=light==value){
                d.dismiss()
                if(light!=value){
                    ui.edit().putBoolean("light",value).apply()
                    storeDraft();recreate()
                }
            }
        }
    }
}
