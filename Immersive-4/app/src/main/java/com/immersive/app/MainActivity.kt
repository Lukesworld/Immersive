package com.immersive.app

import android.app.*
import android.content.*
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.*
import com.immersive.app.service.ImmersiveAccessibilityService
import kotlin.math.roundToInt

class MainActivity:Activity(){
    private lateinit var p:Prefs
    private lateinit var root:LinearLayout
    private val bg=0xff10151b.toInt();private val panel=0xff1b252e.toInt()
    private val fg=0xffedf5f4.toInt();private val muted=0xffa6b9c2.toInt();private val accent=0xff65e5c7.toInt()
    private fun dp(v:Int)=(v*resources.displayMetrics.density).roundToInt()
    override fun onCreate(b:Bundle?){super.onCreate(b);p=Prefs(this);render()}
    override fun onResume(){super.onResume();if(::p.isInitialized)render()}
    private fun shape(color:Int)=GradientDrawable().apply{setColor(color);cornerRadius=dp(16).toFloat()}
    private fun column()=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
    private fun text(s:String,size:Float=16f,color:Int=fg,bold:Boolean=false)=TextView(this).apply{
        text=s;textSize=size;setTextColor(color);setPadding(0,dp(5),0,dp(5));if(bold)setTypeface(null,Typeface.BOLD)
    }
    private fun card(title:String,desc:String)=column().also{
        it.background=shape(panel);it.setPadding(dp(16),dp(12),dp(16),dp(12))
        root.addView(it,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(12)})
        it.addView(text(title,19f,fg,true));it.addView(text(desc,14f,muted))
    }
    private fun button(parent:LinearLayout,label:String,action:()->Unit){
        parent.addView(Button(this).apply{text=label;isAllCaps=false;setTextColor(fg);backgroundTintList=ColorStateList.valueOf(0xff314550.toInt());minHeight=dp(48);setOnClickListener{action()}},LinearLayout.LayoutParams(-1,-2))
    }
    private fun toggle(parent:LinearLayout,label:String,key:String,default:Boolean=false){
        parent.addView(Switch(this).apply{text=label;setTextColor(fg);minHeight=dp(48);isChecked=p.bool(key,default);setOnCheckedChangeListener{_,v->p.set(key,v)}})
    }
    private fun slider(parent:LinearLayout,label:String,key:String,min:Int,max:Int,default:Int){
        val t=text(label+" · "+p.int(key,default)+"%",14f,muted);parent.addView(t)
        parent.addView(SeekBar(this).apply{
            this.max=max-min;progress=(p.int(key,default)-min).coerceIn(0,this.max);contentDescription=label
            setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onStartTrackingTouch(s:SeekBar){}
                override fun onStopTrackingTouch(s:SeekBar){p.set(key,s.progress+min)}
                override fun onProgressChanged(s:SeekBar,v:Int,user:Boolean){t.text=label+" · "+(v+min)+"%"}
            })
        })
    }
    private fun open(i:Intent){runCatching{startActivity(i)}.onFailure{Toast.makeText(this,"Setting unavailable",Toast.LENGTH_SHORT).show()}}
    private fun consent(){
        AlertDialog.Builder(this).setTitle("Enable Immersive")
            .setMessage("Accessibility lets Immersive display edge controls over apps, perform the actions you select and detect keyboard and restricted windows. It does not read screen text, record input, or send data. You can pause or revoke access at any time.")
            .setNegativeButton("Not now",null).setPositiveButton("Agree and enable"){_,_->
                p.set("consent",true);p.set("enabled",true);open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }.show()
    }
    private fun color(parent:LinearLayout,label:String,key:String,initial:Int){
        val b=Button(this).apply{text=label+"  ·  "+String.format("#%06X",p.int(key,initial) and 0xffffff);isAllCaps=false;setTextColor(fg);backgroundTintList=ColorStateList.valueOf(0xff314550.toInt());minHeight=dp(48)}
        parent.addView(b)
        b.setOnClickListener{
            val content=column();content.setPadding(dp(16),dp(8),dp(16),dp(8))
            val wheel=ColorWheel(this,p.int(key,initial));content.addView(wheel,LinearLayout.LayoutParams(-1,dp(232)))
            val preview=text(String.format("#%06X",wheel.rgb and 0xffffff),18f,fg,true);preview.background=shape(wheel.rgb);preview.setTextColor(if(Color.luminance(wheel.rgb)>0.45)Color.BLACK else Color.WHITE);preview.gravity=Gravity.CENTER
            content.addView(preview)
            content.addView(text("Colour brightness",14f,muted))
            content.addView(SeekBar(this).apply{max=100;progress=(wheel.value*100).roundToInt();setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onStartTrackingTouch(s:SeekBar){}
                override fun onStopTrackingTouch(s:SeekBar){}
                override fun onProgressChanged(s:SeekBar,v:Int,user:Boolean){if(user)wheel.setValue(v/100f)}
            })})
            wheel.changed={rgb->preview.text=String.format("#%06X",rgb and 0xffffff);preview.background=shape(rgb);preview.setTextColor(if(Color.luminance(rgb)>0.45)Color.BLACK else Color.WHITE)}
            AlertDialog.Builder(this).setTitle(label).setView(content).setNegativeButton("Cancel",null).setPositiveButton("Apply"){_,_->p.set(key,wheel.rgb);render()}.show()
        }
    }
    private fun shortcut(which:String){
        val keys=listOf("NONE","HOME","BACK","RECENTS","NOTIFICATIONS","QUICK_SETTINGS","LOCK","FLASHLIGHT","APP")
        val names=arrayOf("None","Home","Back","Recent apps","Notifications","Quick settings","Lock screen","Flashlight","Open an app")
        AlertDialog.Builder(this).setTitle("Choose "+which+" shortcut").setItems(names){_,i->
            if(keys[i]=="APP"){
                val apps=packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0).sortedBy{it.loadLabel(packageManager).toString().lowercase()}
                AlertDialog.Builder(this).setTitle("Choose app").setItems(apps.map{it.loadLabel(packageManager).toString()}.toTypedArray()){_,j->
                    val a=apps[j].activityInfo;p.set("shortcut_"+which,"APP:"+ComponentName(a.packageName,a.name).flattenToString());p.set("shortcut_"+which+"_label",apps[j].loadLabel(packageManager).toString());render()
                }.show()
            }else{
                p.set("shortcut_"+which,keys[i]);p.set("shortcut_"+which+"_label",names[i])
                if(keys[i]=="FLASHLIGHT" && checkSelfPermission(android.Manifest.permission.CAMERA)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
                    AlertDialog.Builder(this).setTitle("Flashlight access").setMessage("Camera permission is needed only to toggle the flashlight. Immersive does not capture images.").setNegativeButton("Not now",null).setPositiveButton("Allow"){_,_->requestPermissions(arrayOf(android.Manifest.permission.CAMERA),11)}.show()
                }
                render()
            }
        }.show()
    }
    private fun fullscreenPreview(){
        val dialog=Dialog(this,android.R.style.Theme_Material_NoActionBar)
        val view=text("Fullscreen preview\nTap to return",24f,fg,true).apply{gravity=Gravity.CENTER;setBackgroundColor(bg);setOnClickListener{dialog.dismiss()}}
        dialog.setContentView(view);dialog.show()
        dialog.window?.let{w->w.setLayout(-1,-1);if(Build.VERSION.SDK_INT>=30){w.setDecorFitsSystemWindows(false);w.insetsController?.apply{systemBarsBehavior=WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE;hide(WindowInsets.Type.systemBars())}}else{@Suppress("DEPRECATION") w.decorView.systemUiVisibility=5894}}
    }
    private fun render(){
        val scroll=ScrollView(this);root=column();root.setBackgroundColor(bg);scroll.addView(root);setContentView(scroll)
        root.setOnApplyWindowInsetsListener{v,i->
            if(Build.VERSION.SDK_INT>=30){val bars=i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout());v.setPadding(dp(16)+bars.left,dp(12)+bars.top,dp(16)+bars.right,dp(12)+bars.bottom)}
            else{@Suppress("DEPRECATION") v.setPadding(dp(16),dp(12)+i.systemWindowInsetTop,dp(16),dp(12)+i.systemWindowInsetBottom)}
            i
        };root.requestApplyInsets()
        root.addView(text("IMMERSIVE",30f,accent,true));root.addView(text("Your screen. Your edges.",15f,muted))
        val active=ImmersiveAccessibilityService.current!=null && p.active
        val h=card(if(active)"Immersive is active" else "Immersive is paused","Fullscreen first. Controls appear only when you interact.")
        button(h,if(active)"Pause Immersive" else "Enable Immersive"){if(active){p.set("enabled",false);render()}else if(ImmersiveAccessibilityService.current!=null && p.bool("consent")){p.set("enabled",true);render()}else consent()}
        toggle(h,"Fullscreen compatibility mode (experimental)","compat_fullscreen",true)
        h.addView(text("Attempts the original overlay-based bar hiding. Android may retain native bars in other apps.",12f,muted))
        button(h,"Preview fullscreen"){fullscreenPreview()}
        val v=card("Volume · right edge","Slide up or down. Starts at your current media volume.")
        toggle(v,"Enable right-edge volume","right_volume",true);slider(v,"Vertical position","volume_position",0,60,28);color(v,"Volume colour","color_volume",accent)
        val b=card("Brightness · top edge","Slide left or right below the native notification gesture. Manual brightness and settings access required.")
        toggle(b,"Enable top brightness","top_brightness",true);button(b,if(Settings.System.canWrite(this))"Brightness settings" else "Allow brightness control"){open(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,Uri.parse("package:"+packageName)))}
        button(b,"Display settings / adaptive brightness"){open(Intent(Settings.ACTION_DISPLAY_SETTINGS))};color(b,"Brightness colour","color_brightness",0xffe8ba69.toInt())
        val nav=card("Navigation · bottom edge","Two coloured shortcuts. Touch to reveal, release to retract. Centre remains native.")
        toggle(nav,"Enable bottom shortcuts","bottom_shortcuts",true)
        button(nav,"Left · "+p.str("shortcut_left_label","Home")){shortcut("left")};color(nav,"Left colour","color_left",0xff79aaff.toInt())
        button(nav,"Right · "+p.str("shortcut_right_label","Recents")){shortcut("right")};color(nav,"Right colour","color_right",0xffb59cff.toInt())
        val light=card("Adaptive lighting","Local learning adjusts light-trail response to your gesture speed. No continuous animation.")
        toggle(light,"Learn my gesture style","smart_learning",true);toggle(light,"Haptic feedback","haptics",true);slider(light,"Light intensity","edge_intensity",15,85,60)
        button(light,"Reset learned style"){getSharedPreferences("edge_learning",MODE_PRIVATE).edit().clear().apply();Toast.makeText(this,"Learning reset",Toast.LENGTH_SHORT).show()}
        val n=card("Notifications","Optional, short top-edge pulse for non-silent notifications. Disabled by default and suppressed in battery saver.")
        toggle(n,"Notification light","notification_pulse");button(n,"Manage notification access"){AlertDialog.Builder(this).setTitle("Notification permission").setMessage("Only notification arrival and basic metadata are used for a local pulse. No message content is read, stored or transmitted.").setNegativeButton("Cancel",null).setPositiveButton("Open settings"){_,_->open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}.show()}
        color(n,"Notification colour","notification_color",0xff79c8ff.toInt())
        val privacy=card("Access and privacy","Offline. No background polling or analytics. Native Android gestures remain available.")
        button(privacy,"Accessibility settings"){open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))}
        val ex=EditText(this).apply{hint="Excluded package IDs (optional)";setText(p.str("excluded"));setTextColor(fg);setHintTextColor(muted)};privacy.addView(ex)
        button(privacy,"Save exclusions"){p.set("excluded",ex.text.toString());Toast.makeText(this,"Saved",Toast.LENGTH_SHORT).show()}
        privacy.addView(text("Engine: "+OrchestrationEngine.backend,12f,muted))
    }
}
