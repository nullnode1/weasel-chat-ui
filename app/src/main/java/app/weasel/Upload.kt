package app.weasel

import java.io.*
import java.util.*

class PhotoUpload(private val writePhoto:(String,OutputStream)->Unit){
    private val prefix="WEASEL_"+UUID.randomUUID().toString()+"_"
    private val keys=mutableListOf<String>()
    fun token(key:String):String{
        keys.add(key)
        return prefix+keys.lastIndex+"_"
    }
    fun contains(json:String)=prefix in json
    fun write(json:String,out:OutputStream){
        var pos=0
        for(match in Regex(prefix+"""(\d+)_""").findAll(json)){
            out.write(json.substring(pos,match.range.first).toByteArray())
            val key=keys[match.groupValues[1].toInt()]
            val sink=object:OutputStream(){
                override fun write(value:Int)=out.write(value)
                override fun write(b:ByteArray,off:Int,len:Int)=out.write(b,off,len)
            }
            Base64.getEncoder().wrap(sink).use{writePhoto(key,it)}
            pos=match.range.last+1
        }
        out.write(json.substring(pos).toByteArray())
    }
}
