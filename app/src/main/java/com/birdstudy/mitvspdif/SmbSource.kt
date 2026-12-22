package com.birdstudy.mitvspdif

import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.connection.Connection
import com.hierynomus.smbj.session.Session
import com.hierynomus.smbj.share.DiskShare
import com.hierynomus.msfscc.FileAttributes
import java.util.EnumSet

class SmbSource(host:String, shareName:String, user:String, password:String, domain:String) {
 private val client=SMBClient()
 private val connection:Connection=client.connect(host)
 private val session:Session=connection.authenticate(AuthenticationContext(user,password.toCharArray(),domain))
 private val share:DiskShare=session.connectShare(shareName) as DiskShare
 @Synchronized fun list(path:String):List<Pair<Boolean,String>> = share.list(path).filter { it.fileName!="." && it.fileName!=".." }.map { info ->
  Pair((info.fileAttributes and FileAttributes.FILE_ATTRIBUTE_DIRECTORY.value)!=0L,info.fileName)
 }
 @Synchronized fun length(path:String):Long {
  val f=share.openFile(path,EnumSet.of(AccessMask.GENERIC_READ),null,SMB2ShareAccess.ALL,SMB2CreateDisposition.FILE_OPEN,null)
  return try { f.fileInformation.standardInformation.endOfFile } finally { f.close() }
 }
 @Synchronized fun read(path:String,offset:Long,length:Int):ByteArray {
  val f=share.openFile(path,EnumSet.of(AccessMask.GENERIC_READ),null,SMB2ShareAccess.ALL,SMB2CreateDisposition.FILE_OPEN,null)
  return try {
   val buf=ByteArray(length)
   val n=f.read(buf,offset,0,length)
   if(n<=0) ByteArray(0) else buf.copyOf(n)
  } finally { f.close() }
 }
 fun close() { try { share.close() } catch(_:Exception){}; try { session.close() } catch(_:Exception){}; try { connection.close() } catch(_:Exception){}; try { client.close() } catch(_:Exception){} }
}
