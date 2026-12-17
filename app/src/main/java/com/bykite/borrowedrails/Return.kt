package com.bykite.borrowedrails

import kotlin.math.*

fun Model.rings(ok:Boolean){
    hoop(INK,0.0,0.0,0.0,1.02,.39)
    hoop(if(ok)MINT else IVORY,0.0,0.0,.028,.89,.20)
    if(ok)tube(MINT,V(0.0,0.0,.06),V(0.0,0.0,.1),.51,n=18)
    else for(i in 0..3){
        val a=i*PI/2
        tube(IVORY,V(cos(a)*1.03,sin(a)*1.03,.03),V(cos(a)*1.25,sin(a)*1.25,.03),.052,n=4)
    }
}

fun Model.inCar(full:Boolean=false){
    // Only the shared window needs side extensions. Full Space already has a continuous sky.
    if(full){
        panel(0xB98957,0.0,24.0,11.0,76.0,14.0)
        panel(0x392938,0.0,-22.32,11.0,76.0,18.0)
        for(x in listOf(-31.8,31.8))panel(0xBD9456,x,1.0,10.9,11.5,32.0)
        box(0x614239,0.0,17.0,11.9,60.0,.42,.72)
        box(0xEAC995,0.0,18.9,11.9,47.0,.41,.76)
        box(0x774631,0.0,-15.1,12.3,55.0,2.87,1.45)
        for(x in listOf(-12.0,12.0)){
            box(0x674736,x,20.7,12.0,16.0,1.19,.11)
            box(0xFFF1C7,x,20.7,12.2,15.4,.82,.39)
        }
    }else for(x in listOf(-33.0,33.0))sign(17,x,5.9,-17.6,18.0,25.8)
    box(0x386D69,0.0,-10.58,11.3,52.4,7.18,1.19)
    box(0xE9CC93,0.0,13.89,11.3,52.4,6.4,1.18)
    for(x in listOf(-23.7,23.7)){
        box(0xE9CC93,x,1.9,11.3,5.0,18.5,1.18)
        box(INK,x*.884,1.9,11.8,.62,18.6,.62)
        tube(0xCADDD3,V(x, -11.3,13.0),V(x,14.0,13.0),.35)
    }
    for(y in listOf(-7.0,10.65)){
        box(0x83502D,0.0,y,11.8,42.65,.85,1.75)
        box(INK,0.0,y*.946,11.55,42.2,.43,.59)
    }
    box(0x164852,0.0,13.9,12.15,20.0,3.15,.4)
    sign(6,0.0,13.9,12.41,18.6,2.32)
    for(x in listOf(-17.5,-12.0,12.0,17.5)){
        box(0x5B493C,x,12.0,14.7,.39,6.45,.39)
        hoop(0xD1C5A7,x,7.56,14.6,1.4,.43)
        hoop(IVORY,x,7.56,14.7,1.37,.25)
    }
    box(0x6F2D26,0.0,-12.3,15.35,52.4,3.26,5.38)
    for(i in -6..6){
        box(0xAB4238,i*3.97,-11.06,15.3,3.82,2.25,4.9)
        box(0xDB654A,i*3.97,-10.9,17.8,3.8,.18,.12)
    }
    box(IVORY,12.8,-6.47,12.6,6.71,.32,2.28)
    box(RED,13.6,-6.29,13.01,4.43,.13,1.46)
    tube(0x67B2BD,V(-13.6,-6.74,12.3),V(-13.6,-4.15,12.3),.65,n=12)
    tube(IVORY,V(-13.6,-5.99,12.3),V(-13.6,-4.71,12.3),.664,n=12)
    tube(RED,V(-13.6,-4.14,12.3),V(-13.6,-3.89,12.3),.56,n=12)
}

fun Model.rainStrokes(){
    val r=java.util.Random(118)
    repeat(108){
        val x=r.nextDouble()*39-19.5;val y=r.nextDouble()*9+5.8
        val top=if(x< -4.4||x>9.6)y*1.65-10 else y
        val p=V(x,top,3.9)
        val end=p-V(.18,.82,0.0)
        face(0xBAF1F2,p,p+V(.047,0.0,0.0),end+V(.032,.0,.0),end)
    }
}

// Local scenery follows the same track height and offsets as each finished station.
fun Model.crossing(s:Stop){
    if(s==Stop.LIGHT){
        tube(0x59726E,V(0.0,-9.0,3.4),V(0.0,-.8,3.4),2.65,1.61,10)
        tube(IVORY,V(0.0,-.8,3.4),V(0.0,-.65,3.4),1.72,n=14)
        return
    }
    val end=if(s.bridge)s.length*.5 else 6.4
    if(s==Stop.BEACH||s==Stop.COVE)placedRails(s)
    if(!s.bridge)trackBed(-end,end,false)
    if(s==Stop.RAIN){
        box(0xAD724A,0.0,-.16,-2.36,12.6,.84,2.03)
        box(IVORY,0.0,.29,-2.36,12.8,.13,2.11)
    }
    for(x in listOf(-end+.45,end-.45)){
        val y=if(s==Stop.BEACH||s==Stop.COVE)-1.5 else -.86
        box(0xBE9169,x,y-4.5,0.0,1.05,9.0,1.85)
        box(0xE5B37E,x,y-.15,0.0,1.38,.47,2.34)
        box(0xE6C89C,x-.26,y-4.5,.935,.37,8.32,.03)
    }
}

fun Model.beacon(){
    for(k in -1..1){
        val h=k*.64
        val p=V(-9.6,h,0.0)
        face(0xFFF5AC,V(0.0,.12,.0),V(.0,-.12,.0),p-V(.0,.045,.0),p+V(.0,.045,.0))
    }
    bead(0xFFF698,origin,.46)
}
