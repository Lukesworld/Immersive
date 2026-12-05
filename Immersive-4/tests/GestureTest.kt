package com.immersive.app
fun main(){val c=GestureConfig();var n=0
    fun check(name:String,actual:Any?,expected:Any?){kotlin.check(actual==expected){"$name: $actual != $expected"};println("PASS $name");n++}
    check("left inward",Recognizer.classify(Edge.LEFT,35f,0f,100,c),Gesture.INWARD)
    check("right inward",Recognizer.classify(Edge.RIGHT,-35f,0f,100,c),Gesture.INWARD)
    check("top inward",Recognizer.classify(Edge.TOP,0f,35f,100,c),Gesture.INWARD)
    check("bottom inward",Recognizer.classify(Edge.BOTTOM,0f,-35f,100,c),Gesture.INWARD)
    check("tap",Recognizer.classify(Edge.LEFT,1f,2f,100,c),Gesture.TAP)
    check("hold",Recognizer.classify(Edge.RIGHT,2f,1f,400,c),Gesture.HOLD)
    check("positive along",Recognizer.classify(Edge.LEFT,1f,40f,100,c),Gesture.ALONG_POSITIVE)
    check("negative along",Recognizer.classify(Edge.BOTTOM,-40f,0f,100,c),Gesture.ALONG_NEGATIVE)
    check("dead zone",Recognizer.classify(Edge.LEFT,15f,0f,100,c),null)
    check("outward rejected",Recognizer.classify(Edge.RIGHT,40f,0f,100,c),null)
    check("adaptive flick",Recognizer.classify(Edge.LEFT,24f,0f,90,c),Gesture.INWARD)
    check("fixed threshold",Recognizer.classify(Edge.LEFT,24f,0f,90,c.copy(adaptive=false)),null)
    val s=SliderSteps(12f);check("jitter below step",s.feed(5f),0);check("accumulated step",s.feed(7f),1);check("reverse",s.feed(-25f),-2);check("residual",s.feed(-11f),-1)
    println("$n checks passed")
}
