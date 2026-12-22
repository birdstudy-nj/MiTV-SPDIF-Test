package com.birdstudy.mitvspdif

import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.InetAddress
import kotlin.concurrent.thread

class RangeProxy(private val source:SmbSource,private val path:String) {
 private val server=ServerSocket(0,16,InetAddress.getByName("127.0.0.1"))
 val port:Int get()=server.localPort
 @Volatile private var active=true
 init { thread(name="smb-range-server",isDaemon=true) { while(active) { try { val s=server.accept(); thread(isDaemon=true) { serve(s) } } catch(_:SocketException) { break } catch(_:Exception) {} } } }
 private fun serve(socket:Socket) {
  socket.use { s -> try {
   s.soTimeout=15000
   val input=s.getInputStream().bufferedReader(Charsets.ISO_8859_1)
   val request=input.readLine() ?: return
   var range:String?=null
   while(true) { val line=input.readLine() ?: return; if(line.isEmpty()) break; if(line.startsWith("Range:",true)) range=line.substringAfter(':').trim() }
   val total=source.length(path)
   if(total<=0) { s.getOutputStream().write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\n\r\n".toByteArray()); return }
   var start=0L; var end=total-1
   val match=Regex("bytes=(\\d+)-(\\d*)").find(range ?: "")
   if(match!=null) { start=match.groupValues[1].toLongOrNull() ?: 0; end=match.groupValues[2].toLongOrNull() ?: (total-1) }
   if(start>=total || start<0) { s.getOutputStream().write("HTTP/1.1 416 Range Not Satisfiable\r\nContent-Range: bytes */$total\r\nContent-Length: 0\r\n\r\n".toByteArray()); return }
   end=end.coerceIn(start,total-1)
   val partial=match!=null
   val header="HTTP/1.1 ${if(partial) "206 Partial Content" else "200 OK"}\r\nContent-Type: video/mp4\r\nAccept-Ranges: bytes\r\nContent-Length: ${end-start+1}\r\n${if(partial) "Content-Range: bytes $start-$end/$total\r\n" else ""}Connection: close\r\n\r\n"
   val out=s.getOutputStream(); out.write(header.toByteArray(Charsets.ISO_8859_1))
   if(request.startsWith("HEAD ")) return
   var pos=start
   while(pos<=end) { val count=minOf(65536L,end-pos+1).toInt(); val data=source.read(path,pos,count); if(data.isEmpty()) break; out.write(data); pos+=data.size }
   out.flush()
  } catch(_:Exception) {} }
 }
 fun close() { active=false; server.close() }
}
