package com.immersive.app

import android.content.Context
import android.animation.ValueAnimator
import android.graphics.*
import android.view.View
import kotlin.math.*

class EdgeArt(context:Context,private val p:Prefs):View(context) {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val bands=ArrayList<Pair<RectF,Shader>>(4)
    private val density=resources.displayMetrics.density
    private var x=-1f; private var y=-1f; private var label=""; private var level=-1f; private var pulse=false
    private var spot:Shader?=null
    private var fade:ValueAnimator?=null; private var strength=1f
    private fun resetFade(){fade?.cancel();fade=null;strength=1f}
    fun fadeTransient(){if(x<0 && !pulse && label.isEmpty())return;resetFade();fade=ValueAnimator.ofFloat(1f,0f).apply{duration=140;addUpdateListener{strength=it.animatedValue as Float;postInvalidateOnAnimation();if(strength<=0f){x=-1f;spot=null;pulse=false;label="";level=-1f}};start()}}
    private fun tint(color:Int,alpha:Int)=Color.argb(alpha,Color.red(color),Color.green(color),Color.blue(color))
    override fun onSizeChanged(w:Int,h:Int,ow:Int,oh:Int){ super.onSizeChanged(w,h,ow,oh); rebuild() }
    private fun rebuild(){ bands.clear(); if(width==0||height==0)return
        val mode=p.str("ambient","Off"); if(mode=="Off")return
        val c=when(mode){"White"->Color.WHITE;"Black"->Color.BLACK;else->p.color}; val a=p.int("opacity",28).coerceIn(0,75)*255/100
        val n=(p.int("depth",24).coerceIn(4,64)*density).coerceAtMost(min(width,height)/2f); val w=width.toFloat(); val h=height.toFloat()
        fun band(r:RectF,x1:Float,y1:Float,x2:Float,y2:Float){bands.add(r to LinearGradient(x1,y1,x2,y2,intArrayOf(tint(c,a),tint(c,a/3),tint(c,0)),floatArrayOf(0f,.38f,1f),Shader.TileMode.CLAMP))}
        band(RectF(0f,0f,n,h),0f,0f,n,0f);band(RectF(w-n,0f,w,h),w,0f,w-n,0f);band(RectF(n,0f,w-n,n),0f,0f,0f,n);band(RectF(n,h-n,w-n,h),0f,h,0f,h-n)
    }
    fun touch(px:Float,py:Float,text:String,value:Float){ if(!p.bool("reactive",true)&&text.isEmpty())return; resetFade();x=px;y=py;label=text;level=value;pulse=false
        spot=RadialGradient(x,y,84*density,intArrayOf(tint(p.color,150),tint(p.color,40),tint(p.color,0)),floatArrayOf(0f,.42f,1f),Shader.TileMode.CLAMP); postInvalidateOnAnimation() }
    fun pulse(){resetFade();pulse=true; x=-1f; label="";level=-1f;postInvalidateOnAnimation()}
    fun clearTransient(){resetFade();x=-1f;spot=null;pulse=false;label="";level=-1f;invalidate()}
    override fun onDraw(c:Canvas){super.onDraw(c);for((r,s) in bands){paint.alpha=255;paint.shader=s;c.drawRect(r,paint)};paint.shader=null
        if(pulse){paint.color=tint(p.color,(165*strength).toInt());paint.style=Paint.Style.STROKE;paint.strokeWidth=3*density;val q=4*density;c.drawRoundRect(q,q,width-q,height-q,24*density,24*density,paint);paint.style=Paint.Style.FILL}
        if(x>=0 && p.bool("reactive",true)){paint.shader=spot;paint.alpha=(255*strength).toInt();c.drawCircle(x,y,84*density,paint);paint.shader=null;paint.alpha=255}
        if(label.isNotEmpty()){val left=16*density;val right=width-left;val top=(height*.28f).coerceAtLeast(60*density);val saved=c.saveLayerAlpha(left,top,right,top+68*density,(strength*255).toInt());paint.color=0xf21b252e.toInt();c.drawRoundRect(left,top,right,top+68*density,16*density,16*density,paint);paint.color=Color.WHITE;paint.textSize=13*density;paint.textAlign=Paint.Align.CENTER;c.drawText(label,width/2f,top+25*density,paint);if(level>=0){paint.color=0xff394750.toInt();c.drawRoundRect(left+16*density,top+39*density,right-16*density,top+46*density,4*density,4*density,paint);paint.color=p.color;c.drawRoundRect(left+16*density,top+39*density,left+16*density+(right-left-32*density)*level.coerceIn(0f,1f),top+46*density,4*density,4*density,paint)};c.restoreToCount(saved)}
    }
}
