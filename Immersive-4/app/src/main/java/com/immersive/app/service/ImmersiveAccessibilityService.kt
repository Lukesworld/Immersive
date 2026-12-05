package com.immersive.app.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.*
import android.content.res.Configuration
import android.graphics.*
import android.media.AudioManager
import android.os.*
import android.provider.Settings
import android.view.*
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import com.immersive.app.*
import kotlin.math.*

class ImmersiveAccessibilityService : AccessibilityService() {
    companion object { var current: ImmersiveAccessibilityService? = null; private set }
    private lateinit var p: Prefs
    private lateinit var wm: WindowManager
    private lateinit var audio: AudioManager
    private val handler = Handler(Looper.getMainLooper())
    private val views = mutableListOf<View>()
    private var art: EdgeArt? = null
    private var foreground = ""
    private var keyboard = false
    private var systemWindow = false
    private var attached = false
    private var registered = false
    private var pulseAt = 0L
    private var screenOn = true
    private val refresh = Runnable { reconcile(true) }
    private val clear = Runnable { art?.fadeTransient() }
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> handler.removeCallbacks(refresh); handler.post(refresh) }
    private val screen = object: BroadcastReceiver() { override fun onReceive(c:Context,i:Intent) { screenOn = i.action != Intent.ACTION_SCREEN_OFF; reconcile() } }
    private val density get() = resources.displayMetrics.density
    private fun dp(n:Float) = (n*density).roundToInt()
    override fun onServiceConnected() {
        super.onServiceConnected(); current = this
        p=Prefs(this); wm=getSystemService(WINDOW_SERVICE) as WindowManager; audio=getSystemService(AUDIO_SERVICE) as AudioManager
        screenOn=(getSystemService(POWER_SERVICE) as PowerManager).isInteractive
        p.data.registerOnSharedPreferenceChangeListener(prefsListener)
        val f=IntentFilter().apply { addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_USER_PRESENT) }
        if(Build.VERSION.SDK_INT>=33) registerReceiver(screen,f,Context.RECEIVER_NOT_EXPORTED) else registerReceiver(screen,f)
        registered=true; inspectWindows(); reconcile()
    }
    override fun onAccessibilityEvent(e:AccessibilityEvent?) {
        if(e==null || !::p.isInitialized) return
        if(e.eventType==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val name=e.packageName?.toString().orEmpty()
            if(name.isNotBlank() && name!=packageName) foreground=name
            else if(name==packageName && e.className?.toString()=="com.immersive.app.MainActivity") foreground=name
        }
        inspectWindows(); reconcile()
    }
    private fun inspectWindows() {
        val ws=runCatching { windows }.getOrDefault(emptyList())
        keyboard=ws.any { it.type==AccessibilityWindowInfo.TYPE_INPUT_METHOD }
        systemWindow=ws.any { it.isActive && it.type==AccessibilityWindowInfo.TYPE_SYSTEM }
        // Never query rootInActiveWindow, event text, or node contents.
    }
    private fun policyDecision():Long {
        val engine=OrchestrationEngine
        var flags=0L
        if(p.active) flags=flags or engine.ACTIVE
        if(screenOn) flags=flags or engine.SCREEN_ON
        if(keyboard) flags=flags or engine.KEYBOARD
        if(systemWindow) flags=flags or engine.SYSTEM_WINDOW
        if((getSystemService(KEYGUARD_SERVICE) as KeyguardManager).isKeyguardLocked) flags=flags or engine.LOCKED
        val restricted=foreground==packageName || foreground=="com.android.systemui" ||
            foreground=="com.android.settings" || foreground.contains("permissioncontroller") ||
            foreground.contains("packageinstaller") ||
            p.str("excluded").split(',').any { it.trim().isNotEmpty() && it.trim()==foreground }
        if(restricted) flags=flags or engine.EXCLUDED
        if(p.bool("notification_pulse")) flags=flags or engine.NOTIFICATION_ENABLED
        if((getSystemService(POWER_SERVICE) as PowerManager).isPowerSaveMode) flags=flags or engine.POWER_SAVE
        return engine.evaluate(flags)
    }
    private fun blocked():Boolean = (policyDecision() and OrchestrationEngine.OVERLAY)==0L
    private fun reconcile(force:Boolean=false) { if(blocked()) { detach(); return }; if(force) detach(); if(!attached) attach() }
    private data class Screen(val width:Int,val height:Int,val left:Int,val top:Int,val right:Int,val bottom:Int)
    private fun screenBounds():Screen {
        if(Build.VERSION.SDK_INT>=30) {
            val m=wm.currentWindowMetrics; val b=m.bounds
            val i=m.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.systemGestures())
            return Screen(b.width(),b.height(),i.left,i.top,i.right,i.bottom)
        }
        @Suppress("DEPRECATION") val m=android.util.DisplayMetrics().also { wm.defaultDisplay.getRealMetrics(it) }
        return Screen(m.widthPixels,m.heightPixels,dp(24f),dp(36f),dp(24f),dp(48f))
    }
    private fun params(w:Int,h:Int,x:Int,y:Int,touch:Boolean):WindowManager.LayoutParams {
        val flags=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or (if(touch) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        return WindowManager.LayoutParams(w,h,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,flags,PixelFormat.TRANSLUCENT).apply {
            gravity=Gravity.TOP or Gravity.LEFT; this.x=x; this.y=y
            if(Build.VERSION.SDK_INT>=30) { setFitInsetsTypes(0); layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS }
            else layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }
    private fun attach() {
        val s=screenBounds(); val w=dp(p.int("width",18).coerceIn(8,40).toFloat()); val gap=dp(6f)
        try {
            art=EdgeArt(this,p).also { wm.addView(it,params(s.width,s.height,0,0,false)); views.add(it) }
            val left=max(s.left,dp(8f)); val right=s.width-max(s.right,dp(8f)); val top=max(s.top,dp(16f)); val bottom=s.height-max(s.bottom,dp(24f))
            if(right-left<4*w || bottom-top<4*w) { attached=true; return }
            for(edge in Edge.values()) for(i in 0 until p.count) {
                val z=Zone(edge,i)
                if(!p.zoneEnabled(z) || Gesture.values().all { p.action(z,it)==Action.NONE }) continue
                val vertical=edge==Edge.LEFT || edge==Edge.RIGHT
                // Keep corners clear; leave all native gesture insets untouched.
                val start=if(vertical) top+w else left+w
                val end=if(vertical) bottom-w else right-w
                val a=start+(end-start)*i/p.count+gap; val b=start+(end-start)*(i+1)/p.count-gap
                if(b<=a) continue
                val x=when(edge){ Edge.LEFT->left; Edge.RIGHT->right-w; else->a }
                val y=when(edge){ Edge.TOP->top; Edge.BOTTOM->bottom-w; else->a }
                val v=View(this).apply { setBackgroundColor(if(p.bool("show_zones")) 0x3865E5C7 else Color.TRANSPARENT); importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO; setOnTouchListener(ZoneTouch(z)) }
                wm.addView(v,params(if(vertical)w else b-a,if(vertical)b-a else w,x,y,true)); views.add(v)
            }; attached=true
        } catch(e:Exception) { detach(); android.util.Log.w("Immersive","Overlay unavailable",e) }
    }
    private fun detach() { handler.removeCallbacks(clear); views.asReversed().forEach { runCatching { wm.removeViewImmediate(it) } }; views.clear(); art?.clearTransient(); art=null; attached=false }
    private fun flash(x:Float,y:Float,label:String="",level:Float=-1f) { art?.touch(x,y,label,level); handler.removeCallbacks(clear); handler.postDelayed(clear, p.int("fade",180).coerceIn(80,1500).toLong()) }
    fun notificationPulse() {
        handler.post { if(!::p.isInitialized || (policyDecision() and OrchestrationEngine.PULSE)==0L) return@post
            val now=SystemClock.uptimeMillis(); if(now-pulseAt<1000) return@post; pulseAt=now; art?.pulse(); handler.removeCallbacks(clear); handler.postDelayed(clear,600) }
    }
    private inner class ZoneTouch(private val z:Zone): View.OnTouchListener {
        private var x=0f; private var y=0f; private var last=0f; private var time=0L; private var slider:Action?=null; private var steps=SliderSteps(12f); private var cancelled=false
        override fun onTouch(v:View,e:MotionEvent):Boolean {
            val vertical=z.edge==Edge.LEFT || z.edge==Edge.RIGHT
            val axis=if(vertical) -e.rawY/density else e.rawX/density
            val c=GestureConfig(p.int("distance",28).coerceIn(12,64).toFloat(),max(4f,ViewConfiguration.get(this@ImmersiveAccessibilityService).scaledTouchSlop/density),p.int("hold",350).coerceIn(200,1000).toLong(),p.bool("adaptive",true))
            when(e.actionMasked) {
                MotionEvent.ACTION_DOWN->{ x=e.rawX; y=e.rawY; last=axis; time=e.eventTime; slider=null; cancelled=false; steps=SliderSteps(p.int("slider_step",12).coerceIn(4,40).toFloat()); flash(x,y); return true }
                MotionEvent.ACTION_POINTER_DOWN->{cancelled=true; art?.clearTransient(); return true}
                MotionEvent.ACTION_MOVE->{ if(cancelled)return true
                    if(slider==null) { val g=Recognizer.classify(z.edge,(e.rawX-x)/density,(e.rawY-y)/density,e.eventTime-time,c)
                        val a=if(g==Gesture.INWARD || g==Gesture.ALONG_POSITIVE || g==Gesture.ALONG_NEGATIVE) p.action(z,g!!) else Action.NONE
                        if(a==Action.VOLUME || a==Action.BRIGHTNESS) { slider=a; last=axis; haptic(); showSlider(a,e.rawX,e.rawY) } else flash(e.rawX,e.rawY)
                    } else { val n=steps.feed(axis-last); last=axis; if(n!=0) adjust(slider!!,n); showSlider(slider!!,e.rawX,e.rawY) }; return true }
                MotionEvent.ACTION_UP->{ if(!cancelled && slider==null) { val g=Recognizer.classify(z.edge,(e.rawX-x)/density,(e.rawY-y)/density,e.eventTime-time,c); if(g!=null) execute(p.action(z,g),z,g,e.rawX,e.rawY) }; slider=null; return true }
                MotionEvent.ACTION_CANCEL->{ slider=null; cancelled=true; art?.clearTransient(); return true }
            }; return true
        }
    }
    private fun haptic(){ if(p.bool("haptics",true)) art?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
    private fun showSlider(a:Action,x:Float,y:Float) {
        if(a==Action.VOLUME) { val max=audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1); val value=audio.getStreamVolume(AudioManager.STREAM_MUSIC); flash(x,y,"MEDIA  $value / $max",value.toFloat()/max) }
        else { val value=Settings.System.getInt(contentResolver,Settings.System.SCREEN_BRIGHTNESS,128); flash(x,y,if(Settings.System.canWrite(this)) "BRIGHTNESS  ${value*100/255}%" else "Enable brightness access in settings",value/255f) }
    }
    private fun adjust(a:Action,n:Int) { if(blocked()) return; runCatching { if(a==Action.VOLUME) { val stream=AudioManager.STREAM_MUSIC; val old=audio.getStreamVolume(stream); val next=(old+n).coerceIn(0,audio.getStreamMaxVolume(stream)); if(next!=old) { audio.setStreamVolume(stream,next,0); haptic() } }
        else if(Settings.System.canWrite(this)) { val mode=Settings.System.getInt(contentResolver,Settings.System.SCREEN_BRIGHTNESS_MODE,0); if(mode==Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL) { val old=Settings.System.getInt(contentResolver,Settings.System.SCREEN_BRIGHTNESS,128); Settings.System.putInt(contentResolver,Settings.System.SCREEN_BRIGHTNESS,(old+n*8).coerceIn(1,255)) } } } }
    private fun execute(a:Action,z:Zone,g:Gesture,x:Float,y:Float) {
        if(a==Action.NONE || blocked())return
        val ok=runCatching { when(a) {
            Action.BACK->performGlobalAction(GLOBAL_ACTION_BACK); Action.HOME->performGlobalAction(GLOBAL_ACTION_HOME); Action.RECENTS->performGlobalAction(GLOBAL_ACTION_RECENTS)
            Action.NOTIFICATIONS->performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS); Action.QUICK_SETTINGS->performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS); Action.LOCK->performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN); Action.SCREENSHOT->performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            Action.VOLUME,Action.BRIGHTNESS->{ showSlider(a,x,y); return }
            Action.CAMERA->{ startActivity(Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }
            Action.SETTINGS->{ startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }
            Action.APP->{ val flat=p.str("app_${z.key}_${g.name}"); val component=ComponentName.unflattenFromString(flat) ?: return; startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }
            Action.NONE->false
        } }.getOrDefault(false)
        if(ok) haptic(); flash(x,y,if(ok) a.name.replace('_',' ') else "Action unavailable")
    }
    override fun onConfigurationChanged(newConfig:Configuration){ super.onConfigurationChanged(newConfig); if(::p.isInitialized)reconcile(true) }
    override fun onInterrupt(){ detach() }
    override fun onUnbind(intent:Intent?):Boolean { cleanup(); return super.onUnbind(intent) }
    override fun onDestroy(){ cleanup(); super.onDestroy() }
    private fun cleanup(){ handler.removeCallbacksAndMessages(null); if(::p.isInitialized)p.data.unregisterOnSharedPreferenceChangeListener(prefsListener); if(registered){ runCatching{ unregisterReceiver(screen) }; registered=false }; detach(); if(current===this)current=null }
}
