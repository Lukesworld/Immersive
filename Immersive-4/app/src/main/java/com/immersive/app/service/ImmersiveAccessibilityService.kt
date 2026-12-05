package com.immersive.app.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.*
import android.content.res.Configuration
import android.content.pm.PackageManager
import android.graphics.*
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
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
    private lateinit var p:Prefs
    private lateinit var wm:WindowManager
    private lateinit var audio:AudioManager
    private lateinit var learner:EdgeLearning
    private val handler=Handler(Looper.getMainLooper())
    private val views=mutableListOf<PrimaryEdgeView>()
    private val channels=mutableMapOf<PrimaryEdgeView,String>()
    private val hideTop=Runnable { setNativeBar(true,false) }
    private var anchor:View?=null
    private var topView:PrimaryEdgeView?=null
    private var foreground=""
    private var keyboard=false
    private var systemWindow=false
    private var attached=false
    private var registered=false
    private var screenOn=true
    private var pulseAt=0L
    private var touches=0
    private val density get()=resources.displayMetrics.density
    private fun dp(n:Float)=(n*density).roundToInt()
    private val resume=Runnable { reconcile() }
    private val refresh=Runnable { detach();reconcile() }
    private val pulseEnd=Runnable { if(touches==0) topView?.retract() }
    private val prefsListener=SharedPreferences.OnSharedPreferenceChangeListener { _,key->
        if(key=="lighting_mode"){handler.post{applyLightingProfile()}}
        else {handler.removeCallbacks(refresh);handler.post(refresh)}
    }
    private val screen=object:BroadcastReceiver(){
        override fun onReceive(c:Context,i:Intent){
            when(i.action){Intent.ACTION_SCREEN_OFF->screenOn=false;Intent.ACTION_SCREEN_ON,Intent.ACTION_USER_PRESENT->screenOn=true}
            inspectWindows();reconcile();applyLightingProfile()
        }
    }
    override fun onServiceConnected(){
        super.onServiceConnected();current=this
        p=Prefs(this);wm=getSystemService(WINDOW_SERVICE) as WindowManager
        audio=getSystemService(AUDIO_SERVICE) as AudioManager;learner=EdgeLearning(this)
        screenOn=(getSystemService(POWER_SERVICE) as PowerManager).isInteractive
        p.data.registerOnSharedPreferenceChangeListener(prefsListener)
        val filter=IntentFilter().apply{addAction(Intent.ACTION_SCREEN_ON);addAction(Intent.ACTION_SCREEN_OFF);addAction(Intent.ACTION_USER_PRESENT);addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)}
        if(Build.VERSION.SDK_INT>=33)registerReceiver(screen,filter,Context.RECEIVER_NOT_EXPORTED) else registerReceiver(screen,filter)
        registered=true;inspectWindows();reconcile()
    }
    override fun onAccessibilityEvent(e:AccessibilityEvent?){
        if(e==null || !::p.isInitialized)return
        if(e.eventType==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED){
            val name=e.packageName?.toString().orEmpty()
            if(name.isNotBlank() && name!=packageName)foreground=name
            else if(name==packageName && e.className?.toString()=="com.immersive.app.MainActivity")foreground=name
        }
        val wasKeyboard=keyboard
        inspectWindows()
        if(wasKeyboard && !keyboard){handler.removeCallbacks(resume);handler.postDelayed(resume,100)}
        else reconcile()
    }
    private fun inspectWindows(){
        val ws=runCatching { windows }.getOrDefault(emptyList())
        keyboard=ws.any{it.type==AccessibilityWindowInfo.TYPE_INPUT_METHOD}
        systemWindow=ws.any{it.isActive && it.type==AccessibilityWindowInfo.TYPE_SYSTEM}
        // Only window metadata; never read nodes, typed text, or notification contents.
    }
    private fun policyDecision():Long{
        val e=OrchestrationEngine;var flags=0L
        if(p.active)flags=flags or e.ACTIVE
        if(screenOn)flags=flags or e.SCREEN_ON
        if(keyboard)flags=flags or e.KEYBOARD
        if(systemWindow)flags=flags or e.SYSTEM_WINDOW
        if((getSystemService(KEYGUARD_SERVICE) as KeyguardManager).isKeyguardLocked)flags=flags or e.LOCKED
        if(foreground==packageName || foreground=="com.android.systemui" || foreground=="com.android.settings" ||
            foreground.contains("permissioncontroller") || foreground.contains("packageinstaller") ||
            p.str("excluded").split(',').any{it.trim().isNotEmpty() && it.trim()==foreground})flags=flags or e.EXCLUDED
        if(p.bool("notification_pulse"))flags=flags or e.NOTIFICATION_ENABLED
        if((getSystemService(POWER_SERVICE) as PowerManager).isPowerSaveMode)flags=flags or e.POWER_SAVE
        return e.evaluate(flags)
    }
    private fun blocked()=(policyDecision() and OrchestrationEngine.OVERLAY)==0L
    private fun reconcile(){
        if(blocked()){handler.removeCallbacks(resume);detach();return}
        if(!attached)attach()
    }
    private data class Bounds(val w:Int,val h:Int,val l:Int,val t:Int,val r:Int,val b:Int)
    private fun bounds():Bounds{
        if(Build.VERSION.SDK_INT>=30){
            val m=wm.currentWindowMetrics;val b=m.bounds
            // Preserve mandatory navigation, notification shade and cutout touch paths.
            val i=m.windowInsets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.mandatorySystemGestures() or WindowInsets.Type.systemGestures())
            return Bounds(b.width(),b.height(),i.left,i.top,i.right,i.bottom)
        }
        @Suppress("DEPRECATION") val m=android.util.DisplayMetrics().also{wm.defaultDisplay.getRealMetrics(it)}
        return Bounds(m.widthPixels,m.heightPixels,dp(20f),dp(28f),dp(20f),dp(40f))
    }
    private fun params(w:Int,h:Int,x:Int,y:Int,touch:Boolean)=WindowManager.LayoutParams(
        w,h,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or (if(touch)0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),PixelFormat.TRANSLUCENT
    ).apply{
        gravity=Gravity.TOP or Gravity.LEFT;this.x=x;this.y=y
        if(Build.VERSION.SDK_INT>=30){setFitInsetsTypes(0);layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS}
    }
    // Recreate the historical zero-size accessibility overlay technique as an
    // explicitly experimental, opt-in path. It cannot guarantee host-app insets.
    @Suppress("DEPRECATION")
    private fun attachFullscreenAnchor(){
        if(!p.bool("compat_fullscreen",true))return
        val v=View(this)
        runCatching {
            wm.addView(v,params(0,0,0,0,false));anchor=v
            v.systemUiVisibility=View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            if(Build.VERSION.SDK_INT>=30)v.windowInsetsController?.apply{
                systemBarsBehavior=WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsets.Type.statusBars());hide(WindowInsets.Type.navigationBars())
            }
        }.onFailure{android.util.Log.w("Immersive","Fullscreen compatibility request unavailable",it)}
    }
    // Separate native requests are experimental: a different application's
    // window may still own the actual system bars.
    @Suppress("DEPRECATION")
    private fun setNativeBar(top:Boolean,visible:Boolean){
        if(!p.bool("independent_native_bars"))return
        val v=anchor?:return
        runCatching{
            if(Build.VERSION.SDK_INT>=30){
                val mask=if(top)WindowInsets.Type.statusBars() else WindowInsets.Type.navigationBars()
                v.windowInsetsController?.let{if(visible)it.show(mask) else it.hide(mask)}
            }else{
                val bit=if(top)View.SYSTEM_UI_FLAG_FULLSCREEN else View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                v.systemUiVisibility=if(visible)v.systemUiVisibility and bit.inv() else v.systemUiVisibility or bit
            }
        }
    }
    private fun applyLightingProfile(){
        if(!::p.isInitialized)return
        val mode=LightingMode.read(p)
        channels.forEach{(view,channel)->view.configureLighting(mode,rgb(channel),channel!="brightness" || p.bool("top_brightness",true))}
    }
    private fun attach(){
        try{
            attachFullscreenAnchor()
            val s=bounds()
            val left=max(s.l,dp(4f));val right=s.w-max(s.r,dp(4f))
            val top=max(s.t,dp(2f));val bottom=s.h-max(s.b,dp(2f))
            val avail=right-left;val tall=bottom-top
            if(avail<dp(120f)||tall<dp(160f)){attached=true;return}
            val bar=dp(26f)
            if(p.bool("top_brightness",true) || p.bool("top_notifications",true) || p.bool("corner_modes",true)){
                topView=addEdge(avail,bar,left,top,false,false,"brightness")
            }else if(p.bool("notification_pulse")){
                topView=addEdge(avail,bar,left,top,false,false,"brightness",false)
            }
            if(p.bool("right_volume",true)){
                val h=(tall*0.36f).toInt().coerceAtLeast(dp(70f)).coerceAtMost(tall-bar)
                val y=(top+(tall*p.int("volume_position",28).coerceIn(0,60)/100f).toInt()).coerceIn(top+bar,bottom-h)
                addEdge(dp(24f),h,right-dp(24f),y,true,false,"volume")
            }
            if(p.bool("bottom_shortcuts",true)){
                // 32% + 36% native center + 32%, inside safe gesture insets.
                val segment=(avail*0.32f).toInt()
                addEdge(segment,dp(40f),left,bottom-dp(40f),false,true,"left")
                addEdge(segment,dp(40f),right-segment,bottom-dp(40f),false,true,"right")
            }
            attached=true
        }catch(e:Exception){detach();android.util.Log.w("Immersive","Edge overlay unavailable",e)}
    }
    private fun addEdge(w:Int,h:Int,x:Int,y:Int,vertical:Boolean,bottom:Boolean,channel:String,touch:Boolean=true):PrimaryEdgeView{
        val v=PrimaryEdgeView(this,vertical,bottom)
        v.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
        if(touch)v.setOnTouchListener(EdgeTouch(channel))
        wm.addView(v,params(w,h,x,y,touch));views.add(v);channels[v]=channel
        v.configureLighting(LightingMode.read(p),rgb(channel),touch)
        return v
    }
    private fun detach(){
        handler.removeCallbacks(pulseEnd);handler.removeCallbacks(hideTop);touches=0
        views.asReversed().forEach{it.stop();runCatching{wm.removeViewImmediate(it)}}
        views.clear();channels.clear();topView=null
        anchor?.let{v->
            if(Build.VERSION.SDK_INT>=30)runCatching{v.windowInsetsController?.apply{show(WindowInsets.Type.statusBars());show(WindowInsets.Type.navigationBars())}}
            runCatching{wm.removeViewImmediate(v)}
        };anchor=null;attached=false
    }
    private fun haptic(v:View){if(p.bool("haptics",true))v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)}
    private fun powerSave()=(getSystemService(POWER_SERVICE) as PowerManager).isPowerSaveMode
    private fun opacity()=p.int("edge_intensity",60).coerceIn(15,85)/100f
    private fun rgb(channel:String)=p.int("color_"+channel,when(channel){"brightness"->0xffe8ba69.toInt();"left"->0xff79aaff.toInt();"right"->0xffb59cff.toInt();else->p.color})
    private fun currentBrightness()=Settings.System.getInt(contentResolver,Settings.System.SCREEN_BRIGHTNESS,128).coerceIn(1,255)
    private fun manualBrightness()=Settings.System.canWrite(this) && Settings.System.getInt(contentResolver,Settings.System.SCREEN_BRIGHTNESS_MODE,0)==Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
    private fun volumeMax()=audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    private fun label(channel:String)=p.str("shortcut_"+channel+"_label",if(channel=="left")"Home" else "Recents")
    private inner class EdgeTouch(private val channel:String):View.OnTouchListener{
        private var downX=0f;private var downY=0f;private var lastAxis=0f;private var lastTime=0L;private var startTime=0L
        private var start=0f;private var lastValue=-1;private var velocity=0f;private var distance=0f
        private var cancelled=false;private var engaged=false;private var learned=0.5f;private var lastWrite=0L
        private var topIntent=TopIntent.PENDING
        private var hold:Runnable?=null
        private fun cancelHold(v:View){hold?.let{v.removeCallbacks(it)};hold=null}
        private fun beginCornerHold(v:PrimaryEdgeView,forward:Boolean,at:Float){
            val task=Runnable{
                if(engaged && !cancelled && topIntent==TopIntent.PENDING && v.isAttachedToWindow && !blocked()){
                    topIntent=TopIntent.MODE
                    val current=LightingMode.read(p)
                    val next=if(forward)current.next() else current.previous()
                    p.set("lighting_mode",next.name)
                    v.configureLighting(next,rgb(channel))
                    v.show(start,at,rgb(channel),0.85f,0f,next.title)
                    haptic(v)
                }
            }
            hold=task;v.postDelayed(task,p.int("corner_hold",1000).coerceIn(700,2000).toLong())
        }
        override fun onTouch(view:View,e:MotionEvent):Boolean{
            val v=view as PrimaryEdgeView
            val volume=channel=="volume";val brightness=channel=="brightness";val slider=volume||brightness
            val axis=if(volume)-e.rawY/density else e.rawX/density
            val at=if(volume)e.y/v.height.coerceAtLeast(1) else e.x/v.width.coerceAtLeast(1)
            when(e.actionMasked){
                MotionEvent.ACTION_DOWN->{
                    if(blocked())return false
                    handler.removeCallbacks(pulseEnd);touches++;engaged=true;cancelled=false
                    downX=e.rawX;downY=e.rawY;startTime=e.eventTime;lastTime=e.eventTime;lastAxis=axis;velocity=0f;distance=0f;lastWrite=0L
                    learned=if(p.bool("smart_learning",true))learner.speed(channel) else 0.5f
                    lastValue=if(volume)audio.getStreamVolume(AudioManager.STREAM_MUSIC) else if(brightness)currentBrightness() else 0
                    start=if(volume)lastValue.toFloat()/volumeMax() else if(brightness)lastValue/255f else 1f
                    topIntent=TopIntent.PENDING;cancelHold(v)
                    v.show(start,at,rgb(channel),opacity(),0f,if(slider)"" else label(channel));haptic(v)
                    if(brightness && p.bool("corner_modes",true)){
                        val corner=min(dp(48f).toFloat(),v.width*0.2f)
                        if(e.x<=corner || e.x>=v.width-corner)beginCornerHold(v,e.x>=v.width-corner,at)
                    }
                    if(!slider)setNativeBar(false,true)
                    return true
                }
                MotionEvent.ACTION_POINTER_DOWN->{cancelled=true;cancelHold(v);v.retract();return true}
                MotionEvent.ACTION_MOVE->{
                    if(cancelled||!engaged)return true
                    if(brightness){
                        val dx=(e.rawX-downX)/density;val dy=(e.rawY-downY)/density
                        val slop=max(5f,ViewConfiguration.get(this@ImmersiveAccessibilityService).scaledTouchSlop/density)
                        if(hypot(dx,dy)>slop)cancelHold(v)
                        if(topIntent==TopIntent.PENDING)
                            topIntent=TopGesture.classify(dx,dy,slop,p.bool("top_brightness",true),p.bool("top_notifications",true))
                        if(topIntent==TopIntent.NOTIFICATIONS){
                            // Consume once and let native SystemUI own the shade.
                            topIntent=TopIntent.CANCELLED;cancelled=true;v.retract()
                            if(!blocked())performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
                            return true
                        }
                        if(topIntent!=TopIntent.BRIGHTNESS)return true
                    }
                    val dt=(e.eventTime-lastTime).coerceAtLeast(1);val dx=axis-lastAxis
                    velocity=velocity*0.7f+abs(dx/dt)*0.3f;distance+=abs(dx);lastAxis=axis;lastTime=e.eventTime
                    val glow=(velocity/(learned*2f+0.1f)).coerceIn(0f,1f)
                    if(slider){
                        val delta=if(volume)(downY-e.rawY)/density else (e.rawX-downX)/density
                        val range=(if(volume)v.height else v.width)/density
                        val next=(start+delta/range.coerceAtLeast(80f)).coerceIn(0f,1f)
                        val n=if(volume)(next*volumeMax()).roundToInt() else (next*255).roundToInt().coerceAtLeast(1)
                        if(n!=lastValue && (volume || e.eventTime-lastWrite>=25L) && !blocked()){
                            lastWrite=e.eventTime
                            if(volume){runCatching{audio.setStreamVolume(AudioManager.STREAM_MUSIC,n,0)};lastValue=audio.getStreamVolume(AudioManager.STREAM_MUSIC)}
                            else if(manualBrightness()){runCatching{Settings.System.putInt(contentResolver,Settings.System.SCREEN_BRIGHTNESS,n)};lastValue=currentBrightness()}
                        }
                        val shown=if(volume)lastValue.toFloat()/volumeMax() else lastValue/255f
                        v.show(shown,at,rgb(channel),opacity(),glow)
                    }else v.show(1f,at,rgb(channel),opacity(),glow,label(channel))
                    return true
                }
                MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{
                    cancelHold(v)
                    if(!slider)setNativeBar(false,false)
                    if(engaged){
                        touches=(touches-1).coerceAtLeast(0);engaged=false
                        if(e.actionMasked==MotionEvent.ACTION_UP && !cancelled && !blocked()){
                            if(brightness && topIntent==TopIntent.PENDING && e.eventTime-startTime<350){
                                setNativeBar(true,true);handler.removeCallbacks(hideTop);handler.postDelayed(hideTop,550)
                            }
                            if(brightness && topIntent==TopIntent.BRIGHTNESS && manualBrightness()){
                                val delta=(e.rawX-downX)/density
                                val n=((start+delta/(v.width/density).coerceAtLeast(80f)).coerceIn(0f,1f)*255).roundToInt().coerceAtLeast(1)
                                if(n!=lastValue)runCatching{Settings.System.putInt(contentResolver,Settings.System.SCREEN_BRIGHTNESS,n)}
                            }
                            if(slider && (!brightness || topIntent==TopIntent.BRIGHTNESS) && p.bool("smart_learning",true) && !powerSave() && LightingMode.read(p)!=LightingMode.EFFICIENT && distance>12f)
                                learner.observe(channel,distance/(e.eventTime-startTime).coerceAtLeast(1))
                            if(!slider && hypot(e.rawX-downX,e.rawY-downY)<dp(24f) && e.eventTime-startTime<750)runShortcut(channel)
                        }
                    }
                    v.retract();return true
                }
            }
            return true
        }
    }
    private var torchOn=false
    private fun runShortcut(channel:String){
        val key=p.str("shortcut_"+channel,if(channel=="left")"HOME" else "RECENTS")
        runCatching {
            when(key){
                "NONE"->Unit
                "HOME"->performGlobalAction(GLOBAL_ACTION_HOME)
                "BACK"->performGlobalAction(GLOBAL_ACTION_BACK)
                "RECENTS"->performGlobalAction(GLOBAL_ACTION_RECENTS)
                "NOTIFICATIONS"->performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
                "QUICK_SETTINGS"->performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
                "LOCK"->performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
                "FLASHLIGHT"->{
                    if(checkSelfPermission(android.Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED){
                        val camera=getSystemService(CAMERA_SERVICE) as CameraManager
                        val id=camera.cameraIdList.firstOrNull{camera.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE)==true}
                        if(id!=null){camera.setTorchMode(id,!torchOn);torchOn=!torchOn}
                    }
                }
                else->if(key.startsWith("APP:")){
                    val c=ComponentName.unflattenFromString(key.removePrefix("APP:"))
                    if(c!=null)startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
            Unit
        }.onFailure{android.util.Log.w("Immersive","Shortcut unavailable",it)}
    }
    fun notificationPulse(){
        handler.post{
            if(!::p.isInitialized || touches>0 || (policyDecision() and OrchestrationEngine.PULSE)==0L || LightingMode.read(p)==LightingMode.EFFICIENT)return@post
            val now=SystemClock.uptimeMillis();if(now-pulseAt<3000)return@post
            pulseAt=now;topView?.show(0.22f,0.12f,p.int("notification_color",0xff79c8ff.toInt()),opacity()*0.55f,0.25f)
            handler.removeCallbacks(pulseEnd);handler.postDelayed(pulseEnd,350)
        }
    }
    override fun onConfigurationChanged(c:Configuration){super.onConfigurationChanged(c);if(::p.isInitialized){detach();reconcile()}}
    override fun onInterrupt(){detach()}
    override fun onUnbind(i:Intent?):Boolean{cleanup();return super.onUnbind(i)}
    override fun onDestroy(){cleanup();super.onDestroy()}
    private fun cleanup(){handler.removeCallbacksAndMessages(null);if(::p.isInitialized)p.data.unregisterOnSharedPreferenceChangeListener(prefsListener);if(registered){runCatching{unregisterReceiver(screen)};registered=false};detach();if(current===this)current=null}
}
