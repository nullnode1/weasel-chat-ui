package app.weasel

import org.json.*
import java.io.OutputStream
import java.util.zip.*

fun validPath(path:String)=path.length in 1..150 && path.split('/').all {
    it.isNotBlank() && it!="." && it!=".." && it==it.trim() && it.none{c->c.isISOControl() || c in "\\:*?\"<>|"}
}
fun proposals(text:String):Map<String,String>{
    val files=linkedMapOf<String,String>()
    var path:String?=null
    val block=StringBuilder()
    for(line in text.lines()){
        if(line.startsWith("```")){
            if(path!=null){
                if(validPath(path) && block.length<=100000 && files.size<30)files[path]=block.toString()
                path=null
            }else{
                val tag=line.drop(3).trim()
                val ext=mapOf("kotlin" to "kt","python" to "py","javascript" to "js","typescript" to "ts","html" to "html","rust" to "rs","css" to "css","json" to "json")
                path=if(tag.startsWith("file:"))tag.drop(5).trim() else "snippet-${files.size+1}."+(ext[tag]?:"txt")
                block.clear()
            }
        } else if(path!=null)block.append(line).append('\n')
    }
    return files
}
fun zipProject(files:JSONObject,stream:OutputStream){
    ZipOutputStream(stream).use{zip->
        for(path in files.keys()){
            require(validPath(path))
            zip.putNextEntry(ZipEntry(path))
            zip.write(files.getString(path).toByteArray())
            zip.closeEntry()
        }
    }
}

// No shell interpolation. Only a validated ZIP and its relative entry point cross the app boundary.
fun pythonArgs(files:JSONObject,path:String):Array<String>{
    require(validPath(path) && path.endsWith(".py") && files.has(path))
    val bytes=java.io.ByteArrayOutputStream()
    zipProject(files,bytes)
    val data=java.util.Base64.getEncoder().encodeToString(bytes.toByteArray())
    require(data.length<=110000)
    val script="""
        import os, io, sys, zipfile, tempfile, base64
        root = tempfile.mkdtemp(prefix='weasel-', dir=os.path.expanduser('~'))
        with zipfile.ZipFile(io.BytesIO(base64.b64decode(sys.argv[1]))) as archive:
            archive.extractall(root)
        os.chdir(root)
        print(root, flush=True)
        os.execl(sys.executable, sys.executable, os.path.join(root,sys.argv[2]))
    """.trimIndent()
    return arrayOf("-I","-c",script,data,path)
}

fun usable(files:JSONObject,next:String,old:String="")=validPath(next) && files.keys().asSequence().none{
    it!=old && (it.startsWith("$next/") || next.startsWith("$it/"))
}

// Paths ending with a slash represent a whole folder.
fun transformFiles(source:JSONObject,from:String,to:String?,copy:Boolean=false):JSONObject{
    val folder=from.endsWith("/")
    require(validPath(from.removeSuffix("/")))
    val paths=source.keys().asSequence().filter{if(folder)it.startsWith(from) else it==from}.toList()
    require(paths.isNotEmpty())
    val out=JSONObject(source.toString())
    if(!copy)paths.forEach{out.remove(it)}
    if(to==null){require(!copy);return out}
    val dest=to.trim().removeSuffix("/")
    require(validPath(dest) && !out.has(dest) && out.keys().asSequence().none{it.startsWith("$dest/")})
    require(!folder || !("$dest/").startsWith(from))
    for(old in paths){
        val path=if(folder)dest+"/"+old.removePrefix(from) else dest
        require(usable(out,path) && !out.has(path))
        out.put(path,source.getString(old))
    }
    return out
}
fun parentPath(path:String)=path.removeSuffix("/").substringBeforeLast('/',"").let{if(it.isBlank())"" else it+"/"}
