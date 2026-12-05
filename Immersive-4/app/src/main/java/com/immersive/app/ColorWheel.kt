package com.immersive.app

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import kotlin.math.*

/** HSV wheel: angle=hue, radius=saturation, separate value control. */
class ColorWheel(context:Context, initial:Int):View(context){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val hsv=FloatArray(3).also{Color.colorToHSV(initial,it)}
    private var hue:Shader?=null;private var white:Shader?=null
    private var cx=0f;private var cy=0f;private var r=0f
    var changed:((Int)->Unit)?=null
    val rgb get()=Color.HSVToColor(hsv)
    val value get()=hsv[2]
    fun setValue(v:Float){hsv[2]=v.coerceIn(0.05f,1f);invalidate();changed?.invoke(rgb)}
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){
        cx=w/2f;cy=h/2f;r=(min(w,h)/2f-12*resources.displayMetrics.density).coerceAtLeast(1f)
        hue=SweepGradient(cx,cy,intArrayOf(Color.RED,Color.YELLOW,Color.GREEN,Color.CYAN,Color.BLUE,Color.MAGENTA,Color.RED),null)
        white=RadialGradient(cx,cy,r,intArrayOf(Color.WHITE,0x00ffffff),null,Shader.TileMode.CLAMP)
    }
    override fun onDraw(c:Canvas){
        paint.color=Color.WHITE;paint.shader=hue;c.drawCircle(cx,cy,r,paint)
        paint.shader=white;c.drawCircle(cx,cy,r,paint);paint.shader=null
        paint.color=Color.argb(((1f-hsv[2])*255).toInt(),0,0,0);c.drawCircle(cx,cy,r,paint)
        val angle=hsv[0]*PI/180
        val x=cx+cos(angle).toFloat()*r*hsv[1];val y=cy+sin(angle).toFloat()*r*hsv[1]
        paint.color=Color.BLACK;c.drawCircle(x,y,9f,paint);paint.color=Color.WHITE;c.drawCircle(x,y,7f,paint);paint.color=rgb;c.drawCircle(x,y,4f,paint)
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_MOVE,MotionEvent.ACTION_UP->{
                val dx=e.x-cx;val dy=e.y-cy
                hsv[0]=((atan2(dy,dx)*180f/PI.toFloat())+360f)%360f
                hsv[1]=(hypot(dx,dy)/r).coerceIn(0f,1f)
                invalidate();changed?.invoke(rgb)
                if(e.actionMasked==MotionEvent.ACTION_UP)performClick()
                return true
            }
            MotionEvent.ACTION_CANCEL->return true
        }
        return false
    }
    override fun performClick():Boolean{super.performClick();return true}
}
