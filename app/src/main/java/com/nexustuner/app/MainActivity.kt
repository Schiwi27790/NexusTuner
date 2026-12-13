package com.nexustuner.app

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.graphics.Color
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private lateinit var status: TextView
    private lateinit var deviceInfo: TextView
    private lateinit var result: TextView
    private var shizukuReady = false
    private var pendingAction: (() -> Unit)? = null
    private val permissionListener = Shizuku.OnRequestPermissionResultListener { code, grant ->
        if (code == REQUEST_CODE) {
            shizukuReady = grant == android.content.pm.PackageManager.PERMISSION_GRANTED
            updateConnection()
            if (shizukuReady) pendingAction?.invoke()
            pendingAction = null
        }
    }
    private val binderReceived = Shizuku.OnBinderReceivedListener { updateConnection() }
    private val binderDead = Shizuku.OnBinderDeadListener { shizukuReady = false; updateConnection() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permissionListener)
        Shizuku.addBinderReceivedListener(binderReceived)
        Shizuku.addBinderDeadListener(binderDead)
        buildUi()
        refreshDeviceInfo()
        updateConnection()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(24))
            setBackgroundColor(Color.rgb(11, 18, 32))
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(text("NEXUS TUNER", 25, Color.WHITE, true))
        content.addView(text("ANDROID PERFORMANCE CONTROL", 11, Color.rgb(125,160,205), true).padTop(4))
        val hero = panel()
        hero.addView(text("SHIZUKU SERVICE", 12, Color.rgb(148,185,230), true))
        status = text("Checking connection…", 17, Color.WHITE, true).padTop(8)
        hero.addView(status)
        hero.addView(text("Start Shizuku, then grant Nexus Tuner permission.", 12, Color.LTGRAY).padTop(6))
        hero.addView(button("CHECK / REQUEST ACCESS") { requestShizuku { updateConnection() } }.padTop(14))
        content.addView(hero.padTop(22))
        content.addView(section("DEVICE STATUS"))
        val info = panel()
        deviceInfo = text("Loading device information…", 14, Color.WHITE)
        info.addView(deviceInfo)
        info.addView(button("REFRESH DEVICE INFO") { refreshDeviceInfo() }.padTop(12))
        content.addView(info.padTop(10))
        content.addView(section("PERFORMANCE PROFILES"))
        content.addView(text("Profiles adjust Android animation scales only. They do not overclock hardware or guarantee higher FPS.",12,Color.rgb(170,185,205)).padTop(6))
        val profiles = panel()
        profiles.addView(profileButton("GAMING / LOW ANIMATION","0.5","Reduced transition animation; no thermal or CPU changes."))
        profiles.addView(profileButton("BALANCED / DEFAULT","1.0","Restore standard Android animation scales."))
        profiles.addView(profileButton("FAST UI","0.0","Disable system window animations."))
        content.addView(profiles.padTop(10))
        content.addView(section("TOOLS"))
        val tools = panel()
        tools.addView(toolButton("Read animation settings") { runShell("settings get global window_animation_scale; settings get global transition_animation_scale; settings get global animator_duration_scale") })
        tools.addView(toolButton("Read refresh-rate configuration") { runShell("settings get system peak_refresh_rate; settings get system min_refresh_rate") })
        tools.addView(toolButton("Read device properties") { runShell("getprop ro.product.manufacturer; getprop ro.product.model; getprop ro.build.version.release; getprop ro.build.version.sdk") })
        tools.addView(toolButton("Open Developer Options") { startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) })
        content.addView(tools.padTop(10))
        content.addView(section("ACTIVITY LOG"))
        val log = panel()
        result = text("Ready. No changes have been applied.",12,Color.rgb(190,205,225))
        log.addView(result)
        content.addView(log.padTop(10))
        content.addView(text("Nexus Tuner 1.0.0 · Documented Android settings only. Device support varies.",11,Color.GRAY).padTop(20))
        scroll.addView(content); root.addView(scroll); setContentView(root)
    }

    private fun profileButton(title: String, scale: String, description: String): View {
        val box = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(0,dp(8),0,dp(8)) }
        box.addView(text(title,14,Color.WHITE,true))
        box.addView(text(description,11,Color.LTGRAY).padTop(3))
        box.addView(button("APPLY PROFILE") { applyAnimationProfile(scale) }.padTop(8))
        return box
    }
    private fun toolButton(title: String, action: () -> Unit): View = button(title,action).padTop(7)
    private fun applyAnimationProfile(scale: String) {
        if (scale !in setOf("0.0","0.5","1.0")) return
        withShizuku { runShell("settings put global window_animation_scale $scale && settings put global transition_animation_scale $scale && settings put global animator_duration_scale $scale") }
    }
    private fun withShizuku(action: () -> Unit) {
        if (!Shizuku.pingBinder()) { toast("Shizuku is not running. Start the service first."); updateConnection(); return }
        if (Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED) { shizukuReady=true; action() }
        else { pendingAction=action; Shizuku.requestPermission(REQUEST_CODE) }
    }
    private fun requestShizuku(action: () -> Unit) {
        if (!Shizuku.pingBinder()) { toast("Shizuku service is not running."); updateConnection(); return }
        if (Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED) { shizukuReady=true; action() }
        else { pendingAction=action; Shizuku.requestPermission(REQUEST_CODE) }
    }
    private fun runShell(command: String) {
        worker.execute {
            try {
                val p=Shizuku.newProcess(arrayOf("sh","-c",command),null,null)
                val out=BufferedReader(InputStreamReader(p.inputStream)).use { it.readText() }
                val err=BufferedReader(InputStreamReader(p.errorStream)).use { it.readText() }
                val code=p.waitFor()
                main.post { result.text=(out.ifBlank { err.ifBlank { "Command completed with no output." } }).take(1800)+"\nExit code: $code"; toast(if(code==0) "Command completed" else "Command failed; device may not support it") }
            } catch(e:Exception) { main.post { result.text="Unable to run command: ${e.message}"; toast("Shizuku command failed") } }
        }
    }
    private fun refreshDeviceInfo() {
        val am=getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mem=ActivityManager.MemoryInfo(); am.getMemoryInfo(mem)
        val battery=getSystemService(BATTERY_SERVICE) as BatteryManager
        val level=battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val hz=if(Build.VERSION.SDK_INT>=30) display?.refreshRate?.let { "%.1f Hz".format(it) } ?: "Unknown" else "Not available"
        deviceInfo.text="${Build.MANUFACTURER} ${Build.MODEL}\nAndroid ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\nRAM available: ${mem.availMem/(1024*1024)} MB / ${mem.totalMem/(1024*1024)} MB\nBattery: ${if(level>=0) "$level%" else "Unknown"}\nCurrent display refresh: $hz"
    }
    private fun updateConnection() {
        val running=try { Shizuku.pingBinder() } catch(_:Exception) { false }
        if(!::status.isInitialized) return
        shizukuReady=running && Shizuku.checkSelfPermission()==android.content.pm.PackageManager.PERMISSION_GRANTED
        status.text=when { shizukuReady -> "Connected · Permission granted"; running -> "Service running · Permission needed"; else -> "Not connected · Start Shizuku" }
        status.setTextColor(if(shizukuReady) Color.rgb(74,222,128) else Color.rgb(251,191,36))
    }
    private fun panel()=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(16),dp(16),dp(16),dp(16)); setBackgroundColor(Color.rgb(24,36,56)) }
    private fun section(value:String)=text(value,12,Color.rgb(125,160,205),true).padTop(22)
    private fun text(value:String,size:Int,color:Int,bold:Boolean=false)=TextView(this).apply { text=value; textSize=size.toFloat(); setTextColor(color); if(bold) setTypeface(typeface,android.graphics.Typeface.BOLD) }
    private fun button(label:String,action:()->Unit)=Button(this).apply { text=label; textSize=12f; isAllCaps=false; setTextColor(Color.WHITE); setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(37,99,235))); gravity=Gravity.CENTER; setOnClickListener { action() } }
    private fun View.padTop(value:Int):View { val p=layoutParams as? LinearLayout.LayoutParams ?: LinearLayout.LayoutParams(-1,-2); p.topMargin=dp(value); layoutParams=p; return this }
    private fun dp(value:Int)=(value*resources.displayMetrics.density).toInt()
    private fun toast(value:String)=Toast.makeText(this,value,Toast.LENGTH_SHORT).show()
    override fun onDestroy() {
        super.onDestroy()
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        Shizuku.removeBinderReceivedListener(binderReceived)
        Shizuku.removeBinderDeadListener(binderDead)
        worker.shutdown()
    }
    companion object { private const val REQUEST_CODE=1001 }
}
