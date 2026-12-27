import app.weasel.*
import org.json.JSONObject
import java.io.File
fun main(){
    val root=java.nio.file.Files.createTempDirectory("weasel-check").toFile()
    try{
        val files=JSONObject().put("demo.c","#include <stdio.h>\nint main(void){puts(\"Weasel OK\");}")
            .put("build.sh","set -eu\ncc demo.c -o demo\n")
        val target=File(root,"file")
        Transfer(files,target,"build.sh","demo").use{
            check(ProcessBuilder("python3",*it.args).inheritIO().start().waitFor()==0)
            check(it.received.get()==target.length())
        }
        check(target.setExecutable(true))
        val proc=ProcessBuilder(target.path).start()
        check(proc.inputStream.bufferedReader().readText().trim()=="Weasel OK" && proc.waitFor()==0)
        println("C compile, binary transfer and execution OK")
        val bad=File(root,"bad")
        Transfer(files.put("build.sh","echo nope > bad.apk"),bad,"build.sh","bad.apk").use{
            val p=ProcessBuilder("python3",*it.args).start()
            check(p.waitFor()!=0 && !bad.exists())
        }
        println("Rejected invalid APK OK")
    }finally{root.deleteRecursively()}
}
