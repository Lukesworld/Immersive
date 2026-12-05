package com.immersive.app

/** User-selectable lighting profiles. System battery saver always takes precedence. */
enum class LightingMode(val title:String,val description:String){
    ADAPTIVE("Adaptive","Light follows your touch, then disappears."),
    EFFICIENT("Efficiency","Less light, shorter motion, no decorative notification pulses."),
    AMBIENT("Ambient","A subtle static edge signature when idle.");
    fun next()=entries[(ordinal+1)%entries.size]
    fun previous()=entries[(ordinal+entries.size-1)%entries.size]
    companion object{
        fun read(p:Prefs)=runCatching{valueOf(p.str("lighting_mode","ADAPTIVE"))}.getOrDefault(ADAPTIVE)
    }
}

/** Direction is locked once; diagonal ambiguity never performs two actions. Units are dp. */
enum class TopIntent { PENDING, BRIGHTNESS, NOTIFICATIONS, CANCELLED, MODE }
object TopGesture {
    fun classify(dx:Float,dy:Float,slop:Float,brightnessEnabled:Boolean,shadeEnabled:Boolean):TopIntent {
        val x=kotlin.math.abs(dx);val y=kotlin.math.abs(dy)
        if(kotlin.math.max(x,y)<slop)return TopIntent.PENDING
        if(x>=y*1.3f || (x>=y && x>=slop*2f))
            return if(brightnessEnabled)TopIntent.BRIGHTNESS else TopIntent.CANCELLED
        if(y>=x*1.3f || y>=slop*2f)
            return if(dy>0 && shadeEnabled)TopIntent.NOTIFICATIONS else TopIntent.CANCELLED
        return TopIntent.PENDING
    }
}
