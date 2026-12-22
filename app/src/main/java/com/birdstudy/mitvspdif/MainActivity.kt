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
import java.io.File
import kotlin.concurrent.thread

class MainActivity:Activity(),SurfaceHolder.Callback {
 private lateinit var root:LinearLayout
 private lateinit var status:TextView
 private lateinit var surface:SurfaceView
 private var player:MediaPlayer?=null
 private var surfaceReady=false
 private var selectedVideo:String?=null
 private var smb:SmbSource?=null
 private var proxy:RangeProxy?=null
 private var usbDir=File("/storage")
 private fun report(message:String) { Log.i("MiTVSPDIF",message); runOnUiThread { status.text=message+"\n"+status.text.toString().take(1200) } }
 override fun onCreate(savedInstanceState:Bundle?) {
  super.onCreate(savedInstanceState)
  root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(0xff111111.toInt()) }
  status=TextView(this).apply { setTextColor(-1); textSize=15f; setPadding(12,8,12,8) }
  surface=SurfaceView(this).apply { holder.addCallback(this@MainActivity) }
  setContentView(root)
  if(checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE),1)
  home()
 }
 private fun button(label:String,action:()->Unit) { root.addView(Button(this).apply { text=label; setOnClickListener { action() } }) }
 private fun page(title:String) { root.removeAllViews(); button("HOME") { home() }; status.text=title; root.addView(status) }
 private fun home() { page("${Build.MODEL} / Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"); button("USB / LOCAL STORAGE") { browseUsb(File("/storage")) }; button("SMB1 / SMB2 / SMB3") { connectDialog() }; button("PLAY / PAUSE") { player?.let { if(it.isPlaying) it.pause() else it.start() } }; attachSurface() }
 private fun attachSurface() { (surface.parent as? android.view.ViewGroup)?.removeView(surface); root.addView(surface,LinearLayout.LayoutParams(-1,0,1f)) }
 private fun browseUsb(dir:File) {
  usbDir=dir; page("USB: ${dir.absolutePath}")
  button(".. PARENT") { browseUsb(dir.parentFile ?: File("/storage")) }
  val dirs=try { dir.listFiles()?.sortedWith(compareBy<File>({!it.isDirectory},{it.name.lowercase()})) ?: emptyList() } catch(_:Exception) { emptyList() }
  val list=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
  dirs.filter { it.isDirectory || it.extension.lowercase() in setOf("mkv","mp4","avi","ts","m2ts","mov") }.forEach { f -> list.addView(Button(this).apply { text=(if(f.isDirectory) "[DIR] " else "[VIDEO] ")+f.name; setOnClickListener { if(f.isDirectory) browseUsb(f) else play(f.absolutePath) } }) }
  val scroll=ScrollView(this); scroll.addView(list); root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  if(dirs.isEmpty()) report("No files found. Check storage mount and permission.")
 }
 private fun connectDialog() {
  val labels=listOf("Server IP / host","Username","Password","Share (optional)","Domain (optional)")
  val form=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(18,10,18,10) }
  val inputs=labels.map { label -> EditText(this).apply { hint=label; isSingleLine=true; if(label=="Password") inputType=129; form.addView(this) } }
  AlertDialog.Builder(this).setTitle("Connect SMB").setView(form).setNegativeButton("Cancel",null).setPositiveButton("CONNECT") { _,_ ->
   val v=inputs.map { it.text.toString() }
   if(v[0].isBlank() || v[1].isBlank()) { report("Server and username are required"); return@setPositiveButton }
   page("SMB connecting to ${v[0]} ...")
   thread { try { smb?.close(); smb=SmbSource(v[0].trim(),v[3].trim(),v[1].trim(),v[2],v[4].trim()); val entries=smb!!.list(""); report("Connected. ${entries.size} items"); runOnUiThread { showSmb("",entries) } }
    catch(e:Exception) { report("SMB FAILED: ${e.javaClass.simpleName}: ${e.message}") } }
  }.show()
 }
 private fun browseSmb(path:String) {
  page("SMB loading /$path ...")
  thread { try { val entries=smb!!.list(path); runOnUiThread { showSmb(path,entries) } } catch(e:Exception) { report("SMB LIST FAILED: ${e.javaClass.simpleName}: ${e.message}") } }
 }
 private fun showSmb(path:String,entries:List<Pair<Boolean,String>>) {
  page("SMB: /$path (${entries.size} entries)")
  button(".. PARENT") { browseSmb(path.trimEnd('/').substringBeforeLast('/',"")) }
  val list=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
  entries.filter { it.first || it.second.substringAfterLast('.').lowercase() in setOf("mkv","mp4","avi","ts","m2ts","mov") }.forEach { (directory,name) ->
   list.addView(Button(this).apply { text=(if(directory) "[DIR] " else "[VIDEO] ")+name; setOnClickListener {
    val full=if(path.isEmpty()) name else "$path/$name"
    if(directory) browseSmb(full) else playSmb(full)
   } })
  }
  val scroll=ScrollView(this); scroll.addView(list); root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  if(entries.isEmpty()) report("Connected, but folder is empty or inaccessible")
 }
 private fun playSmb(path:String) {
  page("Preparing SMB video: $path")
  thread { try { proxy?.close(); proxy=RangeProxy(smb!!,path); runOnUiThread { play("http://127.0.0.1:${proxy!!.port}/video") } } catch(e:Exception) { report("STREAM FAILED: ${e.message}") } }
 }
 private fun play(path:String) { selectedVideo=path; page("Playing: ${path.substringAfterLast('/')}"); button("PLAY / PAUSE") { player?.let { if(it.isPlaying) it.pause() else it.start() } }; attachSurface(); if(surfaceReady) startPlayer() }
 private fun startPlayer() {
  val path=selectedVideo ?: return
  player?.release(); player=MediaPlayer().apply {
   setDisplay(surface.holder)
   setOnPreparedListener { report("Prepared; starting video"); it.start() }
   setOnErrorListener { _,what,extra -> report("MediaPlayer error: $what / $extra"); true }
   try { setDataSource(path); prepareAsync(); report("Preparing playback...") } catch(e:Exception) { report("Open error: ${e.message}") }
  }
 }
 override fun surfaceCreated(holder:SurfaceHolder) { surfaceReady=true; if(selectedVideo!=null) startPlayer() }
 override fun surfaceChanged(holder:SurfaceHolder,format:Int,width:Int,height:Int) {}
 override fun surfaceDestroyed(holder:SurfaceHolder) { surfaceReady=false; player?.release(); player=null }
 override fun onDestroy() { player?.release(); proxy?.close(); smb?.close(); super.onDestroy() }
}
