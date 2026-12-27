package app.weasel

import java.io.*
import java.net.*
import java.util.UUID
import java.util.concurrent.CompletableFuture
import org.json.JSONObject
import kotlin.concurrent.thread

// One job, one short-lived loopback connection. The build receives a fresh directory.
class Transfer(files:JSONObject,private val target:File,script:String,result:String):Closeable{
    private val server=ServerSocket(0,2,InetAddress.getByName("127.0.0.1"))
    private val token=UUID.randomUUID().toString()
    private val zip=ByteArrayOutputStream().apply{zipProject(files,this)}.toByteArray()
    val received=CompletableFuture<Long>()
    @Volatile private var peer:Socket?=null
    val args=arrayOf("-I","-c","""
import io,os,sys,socket,struct,tempfile,zipfile,subprocess,shutil,pathlib
port,token,script,out=sys.argv[1:]
with socket.create_connection(('127.0.0.1',int(port)),10) as sock, tempfile.TemporaryDirectory(dir=os.path.expanduser('~')) as folder:
    sock.sendall(token.encode())
    src=sock.makefile('rb')
    size=struct.unpack('>I',src.read(4))[0]
    with zipfile.ZipFile(io.BytesIO(src.read(size))) as package:
        package.extractall(folder)
    root=pathlib.Path(folder).resolve()
    artifact=root/out
    if artifact.exists(): raise RuntimeError('Output already exists')
    subprocess.run(['bash','--',script],cwd=folder,check=True,timeout=540)
    if not artifact.resolve().is_relative_to(root) or not artifact.is_file(): raise RuntimeError('Missing output')
    length=artifact.stat().st_size
    if not 0<length<=134217728: raise RuntimeError('Invalid output size')
    sock.sendall(struct.pack('>Q',length))
    with artifact.open('rb') as f, sock.makefile('wb') as dst:
        shutil.copyfileobj(f,dst)
    if src.read(1)!=b'1': raise RuntimeError('Transfer failed')
""".trimIndent(),server.localPort.toString(),token,script,result)
    init{
        require(validPath(script) && script.endsWith(".sh") && files.has(script) && validPath(result) && !files.has(result))
        thread(isDaemon=true){
            val tmp=File(target.parentFile,target.name+".part")
            try{
                while(!server.isClosed){
                    val socket=server.accept()
                    peer=socket
                    socket.soTimeout=4000
                    val input=DataInputStream(socket.getInputStream())
                    val key=ByteArray(token.length)
                    if(!runCatching{input.readFully(key);String(key)==token}.getOrDefault(false)){
                        socket.close();continue
                    }
                    socket.soTimeout=600000
                    val output=DataOutputStream(socket.getOutputStream())
                    output.writeInt(zip.size);output.write(zip);output.flush()
                    val size=input.readLong()
                    require(size in 1..134217728L)
                    tmp.outputStream().use{sink->
                        val buf=ByteArray(65536)
                        var left=size
                        while(left>0){
                            val n=input.read(buf,0,minOf(left,buf.size.toLong()).toInt())
                            check(n>0);sink.write(buf,0,n);left-=n
                        }
                    }
                    if(result.endsWith(".apk",true))java.util.zip.ZipFile(tmp).use{check(it.getEntry("AndroidManifest.xml")!=null)}
                    check(tmp.renameTo(target))
                    received.complete(size)
                    output.write(49);output.flush();break
                }
            }catch(e:Exception){received.completeExceptionally(e)}
            finally{tmp.delete();close()}
        }
    }
    override fun close(){server.close();peer?.close()}
}
