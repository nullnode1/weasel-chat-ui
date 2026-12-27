package app.weasel

import java.io.File
import java.util.UUID
import android.content.Intent
import android.widget.*
import org.json.JSONObject

fun Main.outputFile(project:String,name:String):File{
    require(project.matches(Regex("[A-Za-z0-9_-]+")) && validPath(name) && '/' !in name)
    val dir=File(filesDir,"outputs/$project")
    dir.mkdirs()
    return File(dir,name)
}
fun Main.packageOutput(active:Research,project:String,files:JSONObject,t:Task):String{
    val name=UUID.randomUUID().toString()+"_"+t.path.substringAfterLast('/')
    val out=outputFile(project,name)
    try{
        if(t.action=="archive")out.outputStream().use{zipProject(files,it)}
        else{
            require(validPath(t.output) && !files.has(t.output) && files.has(t.path))
            val bin=outputFile(project,name.substringBefore('_')+"_"+t.output.substringAfterLast('/'))
            try{
                Transfer(files,bin,t.path,t.output).use{transfer->
                    val result=executePython(active,files,t.path,transfer.args,t.output)
                    check(result.startsWith("exit=0\n")){"Derleme tamamlanamadı. "+result.take(300)}
                    check(transfer.received.isDone && transfer.received.get()>0){"Çıktı alınamadı."}
                }
                return bin.name
            }catch(e:Exception){bin.delete();throw e}
        }
        return out.name
    }catch(e:Exception){out.delete();throw e}
}
fun Main.artifactButton(box:LinearLayout,name:String){
    val out=runCatching{outputFile(meta.getString("project"),name)}.getOrNull()?:return
    if(!out.isFile)return
    val filename=name.substringAfter('_')
    box.choice("save",filename,"Kaydet   ·   "+android.text.format.Formatter.formatFileSize(this,out.length())){
        download=out
        startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,filename),82)
    }
}
