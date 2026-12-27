package app.weasel

import android.content.Context
import com.chaquo.python.*
import com.chaquo.python.android.AndroidPlatform
import org.json.JSONObject
import java.io.File

// Android owns lifecycle and secrets. The adapter receives only a tool and its arguments.
object Original {
    private var module:PyObject?=null
    @Synchronized fun preview(ctx:Context,files:JSONObject,path:String):String{
        if(!Python.isStarted())Python.start(AndroidPlatform(ctx.applicationContext))
        return Python.getInstance().getModule("preview").callAttr("start",files.toString(),path).toString()
    }
    @Synchronized fun invoke(ctx:Context,name:String,args:JSONObject):String{
        if(module==null){
            if(!Python.isStarted())Python.start(AndroidPlatform(ctx.applicationContext))
            val m=Python.getInstance().getModule("mobile")
            m.callAttr("configure",ctx.assets.open("sites.json").bufferedReader().use{it.readText()},File(ctx.cacheDir,"reports").path)
            module=m
        }
        return module!!.callAttr(if(name=="snapshot_page" || name=="save_report")"render" else "execute",name,args.toString()).toString()
    }
}
