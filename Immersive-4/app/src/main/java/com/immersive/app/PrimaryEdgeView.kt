package com.immersive.app

import android.content.Context
import android.graphics.*
import android.os.PowerManager
import android.os.SystemClock
import android.view.View
import android.animation.ValueAnimator
import android.view.animation.LinearInterpolator
import kotlin.math.*

/** Local, bounded online estimator: no polling, training jobs or event history. */
class EdgeLearning(context: Context) {
    private val store=context.getSharedPreferences("edge_learning",Context.MODE_PRIVATE)
    fun speed(channel:String):Float=store.getFloat(channel,0.5f).coerceIn(0.1f,2f)
    fun observe(channel:String, sample:Float) {
        if(!sample.isFinite() || sample<0.1f)return
        val old=speed(channel)
        store.edit().putFloat(channel,(old*0.9f+sample.coerceIn(0.1f,2f)*0.1f).coerceIn(0.1f,2f)).apply()
    }
}

/** One small hardware-accelerated edge view. No full-display canvas, blur, or idle animation. */
class PrimaryEdgeView(context: Context, private val vertical:Boolean, private val bottom:Boolean):View(context) {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val density=resources.displayMetrics.density
    private val power=context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private var color=Color.WHITE
    private var amount=0f
    private var position=0f
    private var strength=0f
    private var energy=0f
    private var label=""
    private var animation:ValueAnimator?=null
    private var lastDraw=0L
    private var pending=false
    private var saver=false
    private var mode=LightingMode.ADAPTIVE
    private var idleColor=Color.WHITE
    private var idleAllowed=true
    private var glowShader:Shader?=null
    private var shaderColor=0
    private var shaderW=0;private var shaderH=0
    private val drawTick=Runnable { pending=false; lastDraw=SystemClock.uptimeMillis(); invalidate() }
    private fun frame(){
        if(pending)return
        val interval=if(saver) 33L else 16L
        pending=true
        postDelayed(drawTick,(interval-(SystemClock.uptimeMillis()-lastDraw)).coerceAtLeast(0L))
    }
    fun configureLighting(profile:LightingMode,rgb:Int,ambientAllowed:Boolean=true){
        mode=profile;idleColor=rgb;idleAllowed=ambientAllowed
        saver=power.isPowerSaveMode || mode==LightingMode.EFFICIENT
        frame()
    }
    fun show(value:Float, at:Float, rgb:Int, intensity:Float, speed:Float, text:String=""){
        animation?.cancel();animation=null
        amount=value.coerceIn(0f,1f);position=at.coerceIn(0f,1f);color=rgb
        saver=power.isPowerSaveMode || mode==LightingMode.EFFICIENT
        strength=intensity.coerceIn(0.05f,0.85f);energy=speed.coerceIn(0f,1f);label=text
        frame()
    }
    fun retract(){
        animation?.cancel()
        if(strength<=0f)return
        val start=strength
        animation=ValueAnimator.ofFloat(1f,0f).apply {
            duration=if(saver) 80 else 120
            interpolator=LinearInterpolator()
            addUpdateListener {
                val t=1f-(it.animatedValue as Float)
                val end=9f*exp(-8f)
                val decay=((1f+8f*t)*exp(-8f*t)-end)/(1f-end)
                strength=start*decay.coerceIn(0f,1f);frame()
            }
            start()
        }
    }
    fun stop(){animation?.cancel();animation=null;removeCallbacks(drawTick);pending=false;strength=0f;invalidate()}
    override fun onDetachedFromWindow(){stop();super.onDetachedFromWindow()}
    private fun gradient(w:Float,h:Float):Shader?{
        if(glowShader==null || shaderColor!=color || shaderW!=width || shaderH!=height){
            shaderColor=color;shaderW=width;shaderH=height
            val transparent=color and 0x00ffffff
            glowShader=if(vertical)LinearGradient(w,0f,(w-12*density).coerceAtLeast(0f),0f,color,transparent,Shader.TileMode.CLAMP)
            else LinearGradient(0f,0f,0f,(12*density).coerceAtMost(h),color,transparent,Shader.TileMode.CLAMP)
        };return glowShader
    }
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        if(strength<=0.001f){
            if(idleAllowed && mode==LightingMode.AMBIENT && !power.isPowerSaveMode){
                paint.shader=null;paint.color=idleColor;paint.alpha=32
                val t=density.coerceAtLeast(1f)
                if(vertical)c.drawRect(width-t,0f,width.toFloat(),height.toFloat(),paint)
                else if(bottom)c.drawRect(0f,height-t,width.toFloat(),height.toFloat(),paint)
                else c.drawRect(0f,0f,width.toFloat(),t,paint)
                paint.alpha=255
            };return
        }
        val a=(255*strength*(if(saver)0.5f else 1f)).toInt().coerceIn(0,255)
        val w=width.toFloat();val h=height.toFloat();val thickness=(2f+energy*2f)*density
        paint.shader=null;paint.color=color;paint.alpha=a
        if(bottom){
            val rise=(h*strength*1.5f).coerceIn(thickness,h)
            c.drawRoundRect(0f,h-rise,w,h,8*density,8*density,paint)
            if(label.isNotEmpty() && rise>13*density){
                paint.color=Color.BLACK;paint.alpha=a;paint.textSize=11*density;paint.textAlign=Paint.Align.CENTER
                c.drawText(label,w/2,(h-rise/2+4*density).coerceAtMost(h-2*density),paint)
            }
        } else {
            val trail=(18f+energy*30f)*density
            if(vertical){
                val y=h*(1f-amount)
                c.drawRoundRect(w-thickness,y,w,h,thickness,thickness,paint)
                paint.alpha=a/2;paint.shader=gradient(w,h);c.drawRoundRect(w-3*thickness,(position*h-trail).coerceAtLeast(0f),w,(position*h+trail).coerceAtMost(h),thickness,thickness,paint);paint.shader=null
            } else {
                val x=w*amount
                c.drawRoundRect(0f,0f,x,thickness,thickness,thickness,paint)
                paint.alpha=a/2;paint.shader=gradient(w,h);c.drawRoundRect((position*w-trail).coerceAtLeast(0f),0f,(position*w+trail).coerceAtMost(w),3*thickness,thickness,thickness,paint);paint.shader=null
            }
        }
        if(!vertical && !bottom && label.isNotEmpty()){
            paint.shader=null;paint.color=0xff10151b.toInt();paint.alpha=(a*0.9f).toInt()
            val half=(70*density).coerceAtMost(w/2)
            c.drawRoundRect(w/2-half,5*density,w/2+half,h-2*density,8*density,8*density,paint)
            paint.color=Color.WHITE;paint.alpha=(255*strength).toInt();paint.textSize=11*density
            paint.textAlign=Paint.Align.CENTER
            c.drawText(label,w/2,(h/2+5*density).coerceAtMost(h-3*density),paint)
        }
        paint.alpha=255
    }
}
