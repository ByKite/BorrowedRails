package com.bykite.borrowedrails

import kotlin.math.*
import kotlin.random.Random

fun Model.horizon(dusk:Boolean=false,flat:Boolean=false){
    val sky=if(dusk)17 else 16
    if(flat){
        sign(sky,0.0,5.9,-17.0,54.0,25.8)
        return
    }
    val blue=if(dusk)0x5964A5 else 0x44B9ED
    val deep=if(dusk)0x293E67 else 0x378E9B
    // Leave room for turning the desk; the far corners must stay inside the sky.
    fun ring(i:Int,y:Double)=V(84*sin(i*PI/16),y*84/65,45-84*cos(i*PI/16))
    for(i in 0 until 32){
        face(0,ring(i,-7.0),ring(i+1,-7.0),ring(i+1,20.2),ring(i,20.2),sky)
        face(blue,ring(i,20.2),ring(i+1,20.2),ring(i+1,65.0),ring(i,65.0))
        face(deep,ring(i,-65.0),ring(i+1,-65.0),ring(i+1,-7.0),ring(i,-7.0))
        face(blue,ring(i,65.0),ring(i+1,65.0),V(.0,65.0,45.0))
        face(deep,ring(i,-65.0),ring(i+1,-65.0),V(.0,-65.0,45.0))
    }
    face(deep,V(-70.0,-14.5,98.0),V(70.0,-14.5,98.0),V(70.0,-14.5,-32.0),V(-70.0,-14.5,-32.0))
}

fun Model.skies(flat:Boolean=true){
    val rnd=Random(58)
    fun disc(r:Double,z:Double,col:Int){
        val p=V(12.8,10.0,z)
        fun edge(i:Int)=p+V(r*cos(i*PI/24),r*sin(i*PI/24),0.0)
        for(i in 0 until 48)face(col,p,edge(i),edge(i+1))
    }
    disc(4.0,-16.6,0xFFE698)
    disc(3.7,-16.55,0xFFFBCF)
    for(i in 0..3){
        val z=-16.0+i*.9
        val col=listOf(0x9DD1CA,0x73B1BB,0x49929F,0x25697B)[i]
        fun ridge(x:Double):V{
            val edge=if(flat)1.0 else ((27-abs(x))/6).coerceIn(0.0,1.0)
            val h=2.3-i*1.55+sin(x*.47-i*.7)*1.34+cos(x*.28+i*2.6)*1.42+
                abs(x)*.126+rnd.nextDouble(-.32,.32)
            return V(x,-7+(h+7)*edge,z)
        }
        var a=ridge(-27.0)
        repeat(78){ k->
            val b=ridge(-27+(k+1)*54/78.0)
            face(col,V(a.x,-9.0,z),V(b.x,-9.0,z),b,a)
            if(k%3!=0)face(tone(col,if(b.y>a.y)1.06 else .94),a,b,V(b.x-1.5,b.y-2.0,z+.02))
            a=b
        }
    }
    // Two scalloped layers make the cumulus tops luminous and leave a cool flat base.
    for(i in 0..4) {
        val x=listOf(-19.0,-9.0,1.7,18.0,22.0)[i]
        val y=listOf(11.9,14.3,9.6,8.65,13.75)[i]
        val w=if(i%3==0)6.5 else 3.6
        for(k in 0..6){
            val u=k/3.0-1
            val r=w*(.13+.21*(1-abs(u)))*rnd.nextDouble(.84,1.24)
            val p=V(x+u*w*.83,y,-15.2+k*.079)
            for(layer in 0..1){
                val c=p+V(0.0,if(layer==1)-.04 else 0.0,layer*.065)
                fun point(j:Int):V{
                    val a=j*PI/8
                    return c+V(r*cos(a),r*sin(a)*(if(layer==1).47 else .99),0.0)
                }
                for(j in 0..7)face(if(layer==1)0xE1F3E9 else 0xFFFCDF,c,point(j),point(j+1))
            }
        }
        panel(0xFFFADE,x,y-.08,-13.83,w*1.99,.18)
        panel(0xFFF5D5,x-1.8,y-.48,-13.77,w*.86,.078)
    }
}

fun Model.gulls(){
    val rnd=Random(18)
    for(i in 0..6){
        val v=V(rnd.nextDouble(-6.5,8.0),rnd.nextDouble(9.7,14.5),-11.9)
        for(s in listOf(-1,1))face(TEAL,v,v+V(.2*s,.22,0.0),v+V(.56*s,.22,0.0))
    }
}

private fun Model.tree(x:Double,y:Double,z:Double,h:Double,c:Int){
    box(0x65432A,x,y+h*.21,z,.105*h,.43*h,.105*h)
    tube(c,V(x,y+h*.27,z),V(x,y+h,z),h*.24,.01,n=6)
    tube(tone(c,1.07),V(x,y+h*.54,z),V(x,y+h*1.17,z),h*.185,.01,n=6)
}

fun Model.town(){
    val rand=Random(71)
    for(i in 0..3){
        val y=-2.1-i*1.45;val z=-11.9+i*1.93
        box(0x6D9578,0.0,y-2.5,z,50.0,5.0,2.24)
        for(k in 0..22){
            val x=(k-11)*2.12+rand.nextDouble(-.35,.35)
            if(rand.nextInt(6)==0){tree(x,y,z,rand.nextDouble(1.6,4.6),0x206855);continue}
            val h=rand.nextDouble(1.0,3.9)
            val w=rand.nextDouble(1.27,2.10)
            val r=listOf(0xD4653D,0xAC4931,0x436577,0xCC7045)[rand.nextInt(4)]
            val f=listOf(0xF1D5A4,0xF1E6C4,0xFFD491,0xCDC7A2)[rand.nextInt(4)]
            box(f,x,y+h*.5,z,w,h,1.48)
            val a=x-w*.55;val b=x+w*.55;val top=y+h
            face(f,V(a,top,z+.74),V(b,top,z+.74),V(x,top+.5,z+.74))
            face(r,V(a,top,z-.84),V(a,top,z+.84),V(x,top+.52,z+.84),V(x,top+.52,z-.84))
            face(tone(r,.73),V(x,top+.52,z-.84),V(x,top+.52,z+.84),V(b,top,z+.84),V(b,top,z-.84))
            for(v in 0 until max(1,h.toInt()))for(side in listOf(-1,1))
                panel(if(rand.nextInt(5)==0)0xFFB55A else 0x425F65,x+side*w*.241,y+.57+v,z+.756,.32,.44)
            panel(0xA77B5A,x,top-.05,z+.757,w,.10)
            if(i==3){
                panel(TEAL,x,y+.42,z+.771,.45,.84)
                if(k%3==0)for(j in -2..2) {
                    val xx=x+.24*j
                    val c=if(j%2==0)RED else IVORY
                    face(c,V(xx-.12,y+1.02,z+1.08),V(xx+.12,y+1.02,z+1.08),
                        V(xx+.12,y+1.26,z+.77),V(xx-.12,y+1.26,z+.77))
                    panel(tone(c,.81),xx,y+.955,z+1.08,.24,.14)
                }
            }
            if(k%4==1)box(IVORY,x-.4,top+.42,z-.21,.19,.86,.27)
        }
    }
    for(side in listOf(-1,1)){
        val x=side*21.8
        box(0x626769,x,-6.1,1.0,6.4,9.8,8.9)
        for(i in 0..5){
            val stone=listOf(0x686863,0x76796D,0x817965,0x545B5A)[i%4]
            val u=x+side*(i-2.5)*1.13
            val z=4.88+.43*sin(1.55*i)
            tube(stone,V(u,-8.54,z),V(u+.38*side,-1.42-.36*(i%3),z),1.46,.93,5)
            bead(0x698342,V(u+.34*side,-1.72,z),1.09,1.22,1.29)
            val p=V(x-side*2.78,-8.52,i*1.37-2.28)
            tube(stone,p,p+V(.32*side,5.1+cos(i*1.7),0.0),1.41,.84,5)
            bead(0xB1E6CC,p+V(-.68*side,0.0,.0),1.46,.037,1.87)
        }
        box(0x8DA957,x,-1.17,1.0,6.6,.36,9.2)
        for(i in 0..20){
            val xx=x+rand.nextDouble(-2.9,2.9)
            val z=rand.nextDouble(1.7,5.2)
            if(i%3==0)tree(xx,-1.12,z,rand.nextDouble(1.8,4.8),0x246647)
            else bead(if(i%2==0)0x467C49 else 0x62944B,V(xx,-1.0,z),1.75,rand.nextDouble(.9,2.2),1.26)
        }
        for(i in 0..27){
            val a=V(x+rand.nextDouble(-3.1,3.1),-.86,rand.nextDouble(4.6,5.66))
            tube(if(i%2==0)0xFFD443 else 0xFFE7B0,a,a+V(0.0,.06,.07),.12,n=6)
        }
    }
    // A sunlit promenade with a striped ferry shelter, stone arches and mooring bollards.
    box(0xC69168,0.0,-7.6,-4.49,42.0,2.16,1.01)
    box(0xF6D69A,0.0,-6.47,-4.47,42.0,.18,1.05)
    panel(0xA86A51,0.0,-6.68,-3.95,42.0,.13)
    for(k in -6..6){
        val x=k*3.0
        panel(0x506971,x,-8.32,-3.94,1.97,.76)
        val c=V(x,-7.95,-3.93)
        for(j in 0..9){
            fun arch(i:Int,r:Double)=c+V(cos(i*PI*.1)*r,sin(i*PI*.1)*r,.0)
            face(0x506971,c,arch(j,.99),arch(j+1,.99))
            face(if(j%2==0)0xE5BB8C else 0xFFE4AE,arch(j,.99),arch(j+1,.99),arch(j+1,1.13),arch(j,1.13))
        }
        if(k%3==1||k%3==-1){
            box(TEAL,x,-5.57,-4.22,.087,1.77,.087)
            bead(0xFFF79F,V(x,-4.65,-4.22),.18,n=6)
        }
    }
    // Distant harbor control tower and aerial.
    box(IVORY,-15.5,1.0,-10.0,1.48,7.0,1.51)
    box(RED,-15.5,3.07,-10.0,1.49,.83,1.54)
    box(INK,-15.5,4.61,-10.0,2.1,.19,2.12)
    box(0x78C1C3,-15.5,5.2,-10.0,1.88,1.1,1.9)
    box(RED,-15.5,5.81,-10.0,2.16,.22,2.09)
    box(INK,-15.5,6.76,-10.0,.05,1.8,.05)
    for(k in -1..1)panel(TEAL,-15.5+.804*k,5.2,-9.03,.10,1.06)
    panel(0xFFF8B7,-15.5,5.23,-9.0,.48,.50)
    face(RED,V(-15.5,7.6,-10.0),V(-13.99,7.31,-10.0),V(-15.5,6.94,-10.0))
}

fun Model.surface(dusk:Boolean=false){
    face(0,V(-25.0,-8.55,16.25),V(25.0,-8.55,16.25),V(25.0,-8.55,-14.25),V(-25.0,-8.55,-14.25),if(dusk)19 else 18)
}

fun Model.sea(){
    panel(0x117C90,.0,-8.71,16.25,50.0,.32)
    box(0x23526A,0.0,-9.27,1.0,50.12,1.08,30.62)
    box(0xCA853F,0.0,-10.03,1.0,50.6,.5,31.0)
    box(0x89452A,0.0,-10.49,1.0,50.48,.46,30.89)
}

fun Model.sails(){
    for(x in listOf(-18.0,-13.5,13.5,18.0)){
        val y=-8.3;val z=if(x<0)9.3 else 6.7
        bead(0xA9F1DD,V(x,y-.14,z),1.37,.027,.55)
        box(INK,x,y,z,1.75,.27,.66)
        box(IVORY,x,y+.18,z,1.65,.16,.63)
        box(WOOD,x,y+1.1,z,.063,2.2,.07)
        face(IVORY,V(x+.07,y+.35,z),V(x+.91,y+.35,z),V(x+.07,y+2.1,z))
        face(RED,V(x-.07,y+.35,z),V(x-.56,y+.35,z),V(x-.07,y+1.73,z))
    }
}

fun Model.glints(seed:Int){
    val rand=Random(seed)
    repeat(168){
        val x=rand.nextDouble(-22.0,22.0)
        val z=rand.nextDouble(-4.5,15.7)
        val col=when{
            abs(x-11)<rand.nextDouble(1.0,4.2)->0xFFE491
            it%4==0->0xECFFEC
            else ->0x70D5C8
        }
        val w=rand.nextDouble(.13,1.38)*.5
        val l=rand.nextDouble(.08,.23)*.57
        face(col,V(x-w,.0,z),V(x-w*.65,.0,z+l),V(x+w,.0,z),V(x+w*.45,.0,z-l))
    }
    repeat(52){
        val z=rand.nextDouble(-3.7,15.9)
        val x=10.0-.15*z+rand.nextDouble(-2.1,2.1)
        val w=rand.nextDouble(.17,.77)
        face(if(it%2==0)0xFFF3BA else 0xFFC578,V(x-w,.0,z),V(x,.0,z+.16),V(x+w,.0,z),V(x,.0,z-.16))
    }
}

fun Model.desk(){
    box(0xBC713F,0.0,-12.47,3.0,52.0,1.2,34.0)
    box(0x93482C,0.0,-13.15,3.0,51.87,.3,33.85)
    val rnd=Random(59)
    for(i in 0..52){
        val z=rnd.nextDouble(-13.3,19.9)
        val x=rnd.nextDouble(-16.0,16.0)
        val w=rnd.nextDouble(.6,19.0)*.5
        face(if(i%2==0)0xCC8851 else 0xA86132,V(x-w,-11.85,z),V(x,-11.85,z-.023),
            V(x+w,-11.85,z),V(x,-11.85,z+.023))
    }
    for(x in listOf(-19.0,19.0))for(z in listOf(-7.0,12.0))box(WOOD,x,-11.24,z,3.2,1.25,2.6)
    box(0x245769,0.0,-10.78,16.61,13.5,1.8,.55)
    sign(5,0.0,-10.78,16.9,12.6,1.57)
    for(x in listOf(-6.54,6.54))bead(GOLD,V(x,-10.78,16.91),.09,n=6)
    for(k in 0..2){
        val p=V(-22.0,-11.54,16.88+k*.78)
        tube(listOf(RED,GOLD,TEAL)[k],p,p+V(9.0,0.0,0.0),.31,n=6)
        tube(IVORY,p+V(9.0,0.0,0.0),p+V(10.2,0.0,0.0),.31,.066,n=6)
        tube(INK,p+V(10.16,0.0,0.0),p+V(10.4,0.0,0.0),.072,.01,n=6)
    }
    box(IVORY,17.0,-11.42,17.82,8.9,.82,3.9)
    box(0x258E88,17.0,-10.98,17.82,9.1,.115,4.08)
    box(0xE6DBBC,18.0,-10.91,17.8,3.24,.045,1.84)
    for(i in 0..5)box(INK,13.1,-10.88,16.4+i*.54,.6,.18,.15)
}
