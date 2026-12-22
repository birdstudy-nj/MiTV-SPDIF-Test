package com.birdstudy.mitvspdif

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.*
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.msfscc.fileinformation.FileIdBothDirectoryInformation
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare
import java.io.File
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.EnumSet
import kotlin.concurrent.thread

class MainActivity : Activity(), SurfaceHolder.Callback {
 private lateinit var root: LinearLayout
 private lateinit var status: TextView
 private lateinit var surface: SurfaceView
 private var player: MediaPlayer? = null
 private var ready = false
 private var usbDir = File("/storage")
 private var smb: SmbSource? = null
 private var remoteDir = ""
 private var proxy: RangeProxy? = null
 private var pending: String? = null
 private fun report(s: String) { Log.i("MiTVSPDIF", s); runOnUiThread { status.text = s + "\n" + status.text.toString().take(900) } }
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xff111111.toInt()) }
  status = TextView(this).apply { setTextColor(-1); textSize=14f; setPadding(10,6,10,6) }
  surface = SurfaceView(this).apply { holder.addCallback(this@MainActivity) }
  setContentView(root)
  if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), 1)
  home()
 }
 private fun button(label: String, action: () -> Unit) { root.addView(Button(this).apply { text=label; setOnClickListener { action() } }) }
 private fun layout(title: String) { root.removeAllViews(); button("Home") { home() }; status.text=title; root.addView(status) }
 private fun home() {
  layout("${Build.MODEL} / Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
  button("USB / local storage") { browseUsb(File("/storage")) }
  button("SMB2 / SMB3 share") { smbDialog() }
  button("Play / Pause") { player?.let { if(it.isPlaying) it.pause() else it.start() } }
  attachSurface()
 }
 private fun attachSurface() { (surface.parent as? android.view.ViewGroup)?.removeView(surface); root.addView(surface,LinearLayout.LayoutParams(-1,0,1f)) }
 private fun browseUsb(dir: File) {
  usbDir=dir; layout("USB: ${dir.absolutePath}")
  button(".. Parent") { browseUsb(dir.parentFile ?: File("/storage")) }
  val entries=try { dir.listFiles()?.sortedWith(compareBy<File>({!it.isDirectory},{it.name.lowercase()})) ?: emptyList() } catch(e:Exception) { report("Cannot list: ${e.message}"); emptyList() }
  val scroll=ScrollView(this); val list=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
  entries.filter { it.isDirectory || it.extension.lowercase() in setOf("mkv","mp4","avi","ts","m2ts","mov") }.forEach { f ->
   list.addView(Button(this).apply { text=(if(f.isDirectory) "[DIR] " else "[VIDEO] ")+f.name; setOnClickListener { if(f.isDirectory) browseUsb(f) else playUrl(f.absolutePath) } })
  }
  scroll.addView(list); root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  if(entries.isEmpty()) report("Directory empty or not accessible; ensure USB is mounted")
 }
 private fun smbDialog() {
  val fields=listOf("Server IP / host","Share name","Username","Password","Domain (optional)")
  val form=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(20,10,20,10) }
  val inputs=fields.map { label -> EditText(this).apply { hint=label; isSingleLine=true; if(label=="Password") inputType=129; form.addView(this) } }
  AlertDialog.Builder(this).setTitle("SMB connection").setView(form).setNegativeButton("Cancel",null).setPositiveButton("Connect") { _,_ ->
   val values=inputs.map { it.text.toString().trim() }
   if(values[0].isEmpty() || values[1].isEmpty()) { report("Server and share are required"); return@setPositiveButton }
   report("Connecting SMB...")
   thread { try {
    smb?.close(); smb=SmbSource(values[0],values[1],values[2],values[3],values[4]); remoteDir=""
    runOnUiThread { browseSmb("") }
   } catch(e:Exception) { report("SMB connection failed: ${e.message}") } }
  }.show()
 }
 private fun browseSmb(path:String) {
  remoteDir=path; layout("SMB: /$path")
  button(".. Parent") { browseSmb(path.substringBeforeLast('\\',"")) }
  report("Loading SMB folder...")
  thread { try {
   val entries=smb!!.list(path)
   runOnUiThread {
    val scroll=ScrollView(this); val list=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
    entries.filter { it.first || it.second.substringAfterLast('.').lowercase() in setOf("mkv","mp4","avi","ts","m2ts","mov") }.forEach { (directory,name) ->
     list.addView(Button(this).apply { text=(if(directory) "[DIR] " else "[VIDEO] ")+name; setOnClickListener {
      val full=if(path.isEmpty()) name else "$path\\$name"
      if(directory) browseSmb(full) else playSmb(full)
     } })
    }
    scroll.addView(list); root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f)); report("SMB items: ${entries.size}")
   }
  } catch(e:Exception) { report("SMB list failed: ${e.message}") } }
 }
 private fun playSmb(path:String) {
  report("Preparing SMB stream...")
  thread { try {
   proxy?.close(); proxy=RangeProxy(smb!!,path)
   val url="http://127.0.0.1:${proxy!!.port}/video"
   runOnUiThread { playUrl(url) }
  } catch(e:Exception) { report("SMB proxy failed: ${e.message}") } }
 }
 private fun playUrl(path:String) {
  pending=path; layout("Playing: ${path.substringAfterLast('/')}")
  button("Play / Pause") { player?.let { if(it.isPlaying) it.pause() else it.start() } }
  button("Back to USB") { browseUsb(usbDir) }
  attachSurface(); if(ready) startPlayer()
 }
 private fun startPlayer() {
  val path=pending ?: return
  player?.release(); player=MediaPlayer().apply {
   setDisplay(surface.holder)
   setOnPreparedListener { report("Prepared; playback started"); it.start() }
   setOnErrorListener { _,what,extra -> report("MediaPlayer error: $what / $extra"); true }
   try {
    if(path.startsWith("http://")) setDataSource(path) else setDataSource(path)
    prepareAsync(); report("Preparing video...")
   } catch(e:Exception) { report("MediaPlayer open error: ${e.message}") }
  }
 }
 override fun surfaceCreated(holder:SurfaceHolder) { ready=true; if(pending!=null) startPlayer() }
 override fun surfaceChanged(holder:SurfaceHolder,format:Int,width:Int,height:Int) {}
 override fun surfaceDestroyed(holder:SurfaceHolder) { ready=false; player?.release(); player=null }
 override fun onDestroy() { player?.release(); proxy?.close(); smb?.close(); super.onDestroy() }
}
