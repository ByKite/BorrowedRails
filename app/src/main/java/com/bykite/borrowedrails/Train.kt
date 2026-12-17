package com.bykite.borrowedrails

import kotlin.math.*

fun Model.trackBed(start:Double,end:Double,bend:Boolean,deck:Boolean=true){
    val n=if(bend)ceil((end-start)/.36).toInt() else 1
    fun point(i:Int,t:Double,h:Double):V{
        val s=start+(end-start)*i/n
        val a=Math.toRadians(Geometry.heading(s,bend))
        return Geometry.track(s,bend)+V(sin(a)*t,h,cos(a)*t)
    }
    if(!bend&&deck){
        val count=ceil((end-start)/.72).toInt()
        repeat(count){i->
            val x=start+(end-start)*(i+.5)/count
            face(0x815445,V(x-.09,-.08,1.18),V(x+.09,-.08,1.18),V(x+.09,-.08,-1.18),V(x-.09,-.08,-1.18))
        }
    }
    for(i in 0 until n){
        if(deck){
            face(0x54797C,point(i,-1.32,-.14),point(i+1,-1.32,-.14),point(i+1,1.32,-.14),point(i,1.32,-.14))
            for(t in listOf(-1.32,1.32)){
                face(TEAL,point(i,t,-.86),point(i+1,t,-.86),point(i+1,t,-.14),point(i,t,-.14))
                face(0xF0BF71,point(i,t*1.01,-.29),point(i+1,t*1.01,-.29),point(i+1,t*1.01,-.14),point(i,t*1.01,-.14))
            }
            if(bend&&i%2==0)tube(0x714E3C,point(i,-1.18,-.12),point(i,1.18,-.12),.082,n=4,caps=false)
        }
        for(t in listOf(-.75,.75)){
            face(DARK,point(i,t,-.145),point(i+1,t,-.145),point(i+1,t,0.0),point(i,t,0.0))
            face(IVORY,point(i,t-.055,0.0),point(i+1,t-.055,0.0),point(i+1,t+.055,0.0),point(i,t+.055,0.0))
        }
    }
}

fun Model.railway(stop:Stop){
    val half=stop.length*.5
    if(stop.bridge){
        trackBed(-24.8,-half,false)
        trackBed(half,24.8,false)
    }else trackBed(-24.8,24.8,false)
    for(side in listOf(-1,1)){
        var px=if(stop.bridge)half+.73 else 2.78
        while(px<21){
            val x=side*px
            box(0xBE9169,x,-4.8,0.0,.98,8.0,1.62)
            box(0xE4BE8F,x-.26,-4.8,.834,.37,8.0,.05)
            box(0x986E58,x,-1.17,0.0,1.39,.69,2.12)
            box(0xE4B177,x,-.96,0.0,1.54,.23,2.35)
            box(0x89624A,x,-8.12,0.0,1.43,.76,2.17)
            panel(0xF6CF91,x,-1.98,.836,.99,.14)
            face(0x13556B,V(x-.81,-8.52,.93),V(x+.71,-8.52,.93),V(x+2.66,-8.52,3.16),V(x+.98,-8.52,3.09))
            for(k in 0..3){
                val z=1.21+k*.38
                val w=.92-.1*k
                face(0xAEE4CD,V(x-w,-8.51,z),V(x+w,-8.51,z),V(x+.84*w,-8.51,z+.1),V(x-.56*w,-8.51,z+.1))
            }
            px+=5.75
        }
        for(i in 0..1) {
            val x=side*(12.2+i*8.7)
            box(INK,x,2.27,-1.44,.107,5.95,.104)
            box(TEAL,x,4.91,-.82,.17,.104,2.86)
            for(k in 0..2)box(IVORY,x,4.95+k*.15,.48,.28,.08,.18)
        }
    }
    for(i in -10 until 10){
        fun wire(k:Int)=V(k*2.44,5.30-.42*cos(k*PI/5),-.43)
        val a=wire(i);val b=wire(i+1)
        face(INK,a,b,b+V(0.0,.04,.0),a+V(0.0,.04,.0))
    }
    for(side in listOf(-1,1)){
        val x=12.2*side
        val post=V(x,5.28,-1.41)
        tube(TEAL,post,post+V(.0,.46,.0),.06,n=4)
        tube(TEAL,post+V(.0,.43,.0),V(x,5.73,-.41),.05,n=4)
    }
    if(stop.curved){
        tube(0x595F5E,V(0.0,-8.46,1.88),V(.21,.42,1.88),2.36,.78,7)
        treeRock()
    }
    if(stop==Stop.RAIN){
        box(0xAD724A,2.6,-.16,-2.36,12.6,.84,2.03)
        box(IVORY,2.6,.29,-2.36,12.8,.13,2.11)
        box(RED,2.6,.73,-2.6,3.25,.22,.65)
        box(WOOD,2.6,1.16,-2.88,3.31,.69,.12)
        for(x in listOf(1.3,3.9))box(TEAL,x,.51,-2.6,.19,.33,.39)
        box(TEAL,6.13,2.16,-2.62,.17,3.76,.18)
        box(INK,6.13,3.41,-2.56,3.64,.88,.25)
        sign(4,6.13,3.41,-2.42,3.49,.58)
        for(x in listOf(-2.0,6.8))box(TEAL,x,-3.91,-2.6,.46,8.8,.73)
    }
    if(stop==Stop.LIGHT){
        tube(0x59726E,V(8.0,-8.56,3.4),V(8.0,-.8,3.4),2.6,1.62,10)
        tube(IVORY,V(8.0,-.8,3.4),V(8.0,-.65,3.4),1.72,n=14)
    }
}
private fun Model.treeRock(){
    bead(0x6E904D,V(.14,.45,1.8),.95,.82,.83)
    tube(0x3E754E,V(.4,.52,1.83),V(.4,1.95,1.83),.46,.01,7)
}

// Car coordinate origin is on the rail. The two bogie centres determine its pose.
fun Model.car(lead:Boolean){
    box(DARK,0.0,.45,0.0,3.82,.27,1.76)
    for(x in listOf(-1.32,1.32)){
        tube(INK,V(x,.27,-.89),V(x,.27,.89),.27,n=12)
        for(s in listOf(-1,1))tube(0x829696,V(x,.27,s*.88),V(x,.27,s*.91),.131,n=8)
    }
    box(RED,0.0,1.37,0.0,4.04,1.77,1.89)
    box(IVORY,0.0,1.61,0.0,4.055,.989,1.901)
    box(0xC43024,0.0,2.24,0.0,4.03,.24,1.846)
    box(0x3A565F,0.0,2.405,0.0,3.896,.14,1.78)
    for(s in listOf(-1,1)){
        for(i in -2..2){
            val x=i*.733
            val z=.97*s
            panel(if(i==0)0xB64A32 else 0x95473B,x,1.61,z,.64,.75)
            panel(0x163D53,x,1.64,z*1.018,.559,.619)
            panel(0x357487,x,1.735,z*1.03,.52,.388)
            val p=V(x,1.72,z*1.04)
            face(0x8DCAC7,p+V(-.24,-.16,.0),p+V(-.06,-.16,.0),p+V(.17,.199,.0),p+V(-.01,.199,.0))
            panel(0xFFDD92,x,1.914,z*1.054,.54,.045)
            if(i==0)panel(INK,x,1.19,z*1.066,.045,1.36)
            if(i==1&&lead){
                panel(0x184151,x+.08,1.426,z*1.058,.21,.21)
                tube(0x184151,V(x+.08,1.605,s*1.02),V(x+.08,1.605,s*1.043),.122,n=9)
                panel(0xF69F3F,x+.08,1.71,z*1.081,.324,.049)
            }
        }
        box(IVORY,0.0,.72,.956*s,3.97,.062,.03)
        box(DARK,s*2.04,1.66,0.0,.05,.78,1.61)
        box(TEAL,s*2.07,1.8,-.05,.025,.36,1.44)
        box(IVORY,s*2.085,1.67,0.0,.035,.86,.045)
        for(k in listOf(-1,1))tube(if(lead && s==1)0xFFF6A5 else RED,V(s*2.013,.93,k*.62),V(s*2.091,.93,k*.62),.13,n=10)
    }
    for(i in 0..4)box(0x708480,i*.194-.388,2.56,0.0,.135,.15,1.24)
    if(lead){
        sign(4,-.97,1.025,1.025,1.54,.20)
        for(side in listOf(-1,1)){
            panel(GOLD,1.84,1.29,side*.985,.077,1.3)
            panel(0xFFEB99,1.88,.93,side*.993,.14,.13)
        }
        val foot=V(-1.31,2.48,0.0)
        val elbow=V(-.63,2.99,0.0)
        val collector=V(-1.29,3.34,0.0)
        tube(INK,foot,elbow,.039,n=4,caps=false)
        tube(INK,elbow,collector,.037,n=4,caps=false)
        box(INK,collector.x,collector.y,.0,.64,.074,.75)
    }
}
fun Model.tool(stop:Stop){
    when(stop){
        Stop.BEACH,Stop.COVE->{
            val w=stop.length
            box(GOLD,0.0,-.794,0.0,w,1.33,2.41)
            sign(2,0.0,-.79,1.214,w,1.31)
            face(0,V(w/2,-1.44,-1.211),V(-w/2,-1.44,-1.211),V(-w/2,-.14,-1.211),V(w/2,-.14,-1.211),3)
            for(k in 0..30){
                val x=(k-15)*w/31
                val z=if(k%2==0).77 else .98
                face(0x995322,V(x-.023,-.12,z),V(x+.023,-.12,z),V(x+.023,-.12,1.18),V(x-.023,-.12,1.18))
            }
        }
        Stop.BEND->{
            val n=54
            fun scale(k:Int,r:Double,h:Double)=V(-r*cos(k*PI/n),h+r*sin(k*PI/n)*.77,-2.47-r*sin(k*PI/n)*.63)
            for(k in 0 until n){
                face(GOLD,scale(k,6.0,-.46),scale(k+1,6.0,-.46),scale(k+1,4.75,-.46),scale(k,4.75,-.46))
                face(WOOD,scale(k,6.0,-.46),scale(k+1,6.0,-.46),scale(k+1,6.0,-.96),scale(k,6.0,-.96))
                val a=scale(k,5.98,-.41)
                val b=scale(k,if(k%3==0)5.12 else 5.6,-.41)
                val d=V(.047*sin(k*PI/n),.037*cos(k*PI/n),-.047*cos(k*PI/n))
                face(0x754023,a-d,a+d,b+d,b-d)
            }
            box(GOLD,0.0,-.95,0.0,12.0,.37,1.12)
            box(GOLD,0.0,-.95,-2.47,12.0,.37,.39)
            for(x in listOf(-5.56,5.56))box(GOLD,x,-.95,-1.21,.78,.37,2.57)
            trackBed(-6.39219980158589,6.39219980158589,true)
        }
        Stop.PORT->{
            val l=stop.length/2
            val a=V(-l,0.0,0.0);val b=V(l,0.0,0.0)
            tube(0xF1AB37,a,b,2.81,n=40,caps=false)
            tube(0x925E38,a,b,2.31,n=40,caps=false)
            for(x in listOf(-l,l)){
                fun rim(i:Int,r:Double)=V(x,r*cos(i*PI/20),r*sin(i*PI/20))
                for(i in 0 until 40)face(IVORY,rim(i,2.32),rim(i,2.81),rim(i+1,2.81),rim(i+1,2.32))
            }
            for(x in listOf(-2.8,2.8))tube(RED,V(x-.2,0.0,0.0),V(x+.2,0.0,0.0),2.83,n=40,caps=false)
            sign(4,0.0,.24,2.834,4.6,.64)
        }
        Stop.RAIN->{
            val peak=V(0.0,2.64,-2.1)
            fun edge(k:Int)=V(6.3*cos(k*PI/8),0.0,-2.1+5.4*sin(k*PI/8))
            for(k in 0..15){
                val a=edge(k);val b=edge(k+1)
                val col=if(k%2==0)RED else IVORY
                face(col,peak,a,b)
                face(tone(col,.76),a,b,(a+b)*.5-V(0.0,.46,0.0))
                tube(WOOD,a,peak,.042,n=5)
            }
            tube(TEAL,V(0.0,-4.62,-2.2),peak,.102)
            bead(GOLD,peak,.21)
        }
        Stop.LIGHT->{
            // The entire lamp rotates round Z, including the lens and red band.
            fun barrel(a:Double,b:Double,r:Double,t:Double,col:Int)=tube(col,V(a,0.0,3.4),V(b,0.0,3.4),r,t,18)
            barrel(-4.5,1.86,.94,.72,IVORY)
            barrel(-2.5,-1.48,.90,.865,RED)
            barrel(.11,.94,.81,.77,RED)
            barrel(1.86,2.64,.79,1.39,TEAL)
            barrel(2.64,3.88,1.17,1.17,0xFFF495)
            barrel(3.88,4.5,1.42,.12,RED)
        }
    }
}

fun Model.placedRails(stop:Stop){
    if(stop==Stop.BEACH||stop==Stop.COVE)trackBed(-stop.length/2,stop.length/2,false,false)
    else box(INK,0.0,-9.36,0.0,.1,.1,.1)
}
