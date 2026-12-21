package com.birdstudy.mitvspdif
import android.app.Activity
import android.content.Intent
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity(), SurfaceHolder.Callback {
 private var player: MediaPlayer? = null
 private lateinit var status: TextView
 private lateinit var surface: SurfaceView
 private var ready = false
 private var videoUri: android.net.Uri? = null
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(0xff111111.toInt()) }
  status=TextView(this).apply { setTextColor(-1); textSize=15f; setPadding(12,12,12,12) }
  val open=Button(this).apply { text="Open local AC3 / DTS video"; setOnClickListener { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="video/*" },100) } }
  val toggle=Button(this).apply { text="Play / Pause"; setOnClickListener { player?.let { if(it.isPlaying) it.pause() else it.start() } } }
  surface=SurfaceView(this).apply { holder.addCallback(this@MainActivity) }
  root.addView(open); root.addView(toggle); root.addView(status); root.addView(surface,LinearLayout.LayoutParams(-1,0,1f)); setContentView(root)
  report("Model=${Build.MODEL}; Android=${Build.VERSION.RELEASE}; API=${Build.VERSION.SDK_INT}")
  if(Build.VERSION.SDK_INT>=23) {
   val am=getSystemService(AUDIO_SERVICE) as AudioManager
   am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).forEach { report("Output type=${it.type}; encodings=${it.encodings.joinToString()}") }
  }
 }
 private fun report(s:String) { Log.i("MiTVSPDIF",s); status.text=s+"\n"+status.text.toString().take(1400) }
 @Deprecated("Old Android TV compatibility")
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) { super.onActivityResult(requestCode,resultCode,data); if(requestCode==100 && resultCode==RESULT_OK) { videoUri=data?.data; if(ready) playVideo() } }
 private fun playVideo() {
  val uri=videoUri?:return
  player?.release()
  player=MediaPlayer().apply {
   setAudioStreamType(AudioManager.STREAM_MUSIC); setDisplay(surface.holder)
   setOnPreparedListener { report("Prepared; starting"); it.start() }
   setOnErrorListener { _,what,extra -> report("Error what=$what extra=$extra"); true }
   try { setDataSource(this@MainActivity,uri); prepareAsync(); report("Opening $uri") } catch(e:Exception) { report("Open error: ${e.message}") }
  }
 }
 override fun surfaceCreated(holder:SurfaceHolder) { ready=true; if(videoUri!=null) playVideo() }
 override fun surfaceChanged(holder:SurfaceHolder,format:Int,width:Int,height:Int) {}
 override fun surfaceDestroyed(holder:SurfaceHolder) { ready=false; player?.release(); player=null }
 override fun onDestroy() { player?.release(); player=null; super.onDestroy() }
}
