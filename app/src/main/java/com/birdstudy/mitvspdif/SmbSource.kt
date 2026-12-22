package com.birdstudy.mitvspdif

import jcifs.CIFSContext
import jcifs.config.PropertyConfiguration
import jcifs.context.BaseContext
import jcifs.smb.NtlmPasswordAuthenticator
import jcifs.smb.SmbFile
import jcifs.smb.SmbRandomAccessFile
import java.util.Properties

class SmbSource(host:String, share:String, user:String, password:String, domain:String) {
 private val properties=Properties().apply {
  setProperty("jcifs.smb.client.minVersion","SMB1")
  setProperty("jcifs.smb.client.maxVersion","SMB311")
  setProperty("jcifs.smb.client.responseTimeout","15000")
  setProperty("jcifs.smb.client.soTimeout","15000")
  setProperty("jcifs.smb.client.connTimeout","10000")
  setProperty("jcifs.smb.client.enableSMB2","true")
 }
 private val context:CIFSContext=BaseContext(PropertyConfiguration(properties)).withCredentials(NtlmPasswordAuthenticator(domain,user,password))
 private val root="smb://$host/"+(if(share.isBlank()) "" else "${encodeSegment(share)}/")
 private fun encodeSegment(s:String)=java.net.URLEncoder.encode(s,"UTF-8").replace("+","%20")
 private fun url(path:String):String=root+path.split('/').filter { it.isNotEmpty() }.joinToString("/") { encodeSegment(it) }+(if(path.isEmpty() || path.endsWith('/')) "" else "")
 fun list(path:String):List<Pair<Boolean,String>> {
  val location=if(path.isBlank()) root else url(path).trimEnd('/')+"/"
  return SmbFile(location,context).use { folder -> folder.listFiles().map { Pair(it.isDirectory,it.name.trimEnd('/')) } }
 }
 fun length(path:String):Long=SmbFile(url(path),context).use { it.length() }
 fun read(path:String,offset:Long,length:Int):ByteArray {
  SmbFile(url(path),context).use { file ->
   SmbRandomAccessFile(file,"r").use { stream ->
    stream.seek(offset)
    val bytes=ByteArray(length)
    val count=stream.read(bytes,0,length)
    return if(count<1) ByteArray(0) else bytes.copyOf(count)
   }
  }
 }
 fun close() { try { context.close() } catch(_:Exception) {} }
}
