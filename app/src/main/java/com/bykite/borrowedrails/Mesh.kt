package com.bykite.borrowedrails

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Typeface
import com.pico.spatial.core.ecs.resource.MeshModel
import com.pico.spatial.core.math.Vector2
import com.pico.spatial.core.math.Vector3
import kotlin.math.*

const val INK=0x163446
const val AQUA=0x36B3AC
const val TEAL=0x17636D
const val RED=0xE7442B
const val IVORY=0xFFF0CA
const val GOLD=0xFFC150
const val DARK=0x213743
const val WOOD=0xAD603B
const val MILK=0xFFFAE0
const val MINT=0x76FFCF
const val SKY=0x75CCE6

fun tone(col:Int,k:Double):Int {
    fun ch(s:Int)=(((col shr s and 255)*k).roundToInt().coerceIn(0,255)) shl s
    return ch(16) or ch(8) or ch(0)
}
fun V.cross(v:V)=V(y*v.z-z*v.y,z*v.x-x*v.z,x*v.y-y*v.x)
fun V.unit()=this*(1.0/length().coerceAtLeast(1e-9))
fun V.xyz()=Vector3(x.toFloat(),y.toFloat(),z.toFloat())

// Shared atlas. Tops get warm sunlight, sides and soffits stay cool even across system environments.
class Paintbox {
    val bitmap=Bitmap.createBitmap(1024,1024,Bitmap.Config.ARGB_8888)
    private val canvas=Canvas(bitmap)
    private val ink=Paint(Paint.ANTI_ALIAS_FLAG)
    private val map=HashMap<Int,Vector2>()
    fun uv(col:Int):Vector2 = map.getOrPut(col){
        val i=map.size
        check(i<2048)
        val x=(i%128)*8f
        val y=(i/128)*8f
        ink.color=col or 0xff000000.toInt()
        canvas.drawRect(x,y,x+8,y+8,ink)
        Vector2((x+4)/1024,1f-(y+4)/1024)
    }

    init {
        bitmap.eraseColor(0xffedaf50.toInt())
        fun text(s:String,x:Float,y:Float,size:Float,col:Int){
            ink.typeface=Typeface.DEFAULT_BOLD; ink.color=col or 0xff000000.toInt()
            ink.textSize=size; ink.textAlign=Paint.Align.CENTER
            canvas.drawText(s,x,y,ink)
        }
        // The upper quarter holds the flat palette, station signs, and four linear colour ramps.
        val plates=listOf("按住移动    ·    轻点切换","上下转向    ·    轻点切换","上下推拉    ·    轻点切换",
            "横拖看桥    ·    轻点下一站","六站集齐    ·    轻点登车","两端亮起    ·    松手",
            "正在行驶    ·    轻点暂停","已停靠    ·    轻点继续")
        ink.textScaleX=1.72f
        for((i,s) in plates.withIndex()){
            val x=i%2*496f
            val y=128f+i/2*32f
            ink.color=0xff103e49.toInt()
            canvas.drawRect(x,y,x+496,y+32,ink)
            text(s,x+248,y+24,21f,if(i==5)MINT else IVORY)
        }
        ink.textScaleX=1f
        fun ramp(index:Int,top:Int,mid:Int,bottom:Int){
            val x=992f+index*8
            ink.shader=LinearGradient(0f,129f,0f,254f,intArrayOf(top,mid,bottom).map{it or 0xff000000.toInt()}.toIntArray(),
                null,Shader.TileMode.CLAMP)
            canvas.drawRect(x,128f,x+8,256f,ink)
            ink.shader=null
        }
        ramp(0,0x44B9ED,0x95DFE8,0xFFEBB5)
        ramp(1,0x5964A5,0xF59377,0xFFDD9D)
        ramp(2,0x57CBC6,0x24AFAF,0x0F6C88)
        ramp(3,0xD88A73,0x525E89,0x223F62)
        ink.shader=LinearGradient(0f,256f,0f,384f,0xffffd175.toInt(),0xffe79b37.toInt(),Shader.TileMode.CLAMP)
        canvas.drawRect(0f,256f,1024f,384f,ink)
        ink.shader=null
        for(i in 0..150){
            val x=23f+6.5f*i
            ink.color=0xff623219.toInt()
            ink.strokeWidth=if(i%10==0)3f else 1.5f
            canvas.drawLine(x,263f,x,when{ i%10==0->306f; i%5==0->291f; else->279f },ink)
            if(i%10==0)text((i/10).toString(),x,339f,31f,0x542716)
        }
        text("15 cm     ·     夏日文具",824f,371f,23f,0x703B24)
        for(i in 0..36){
            ink.color=0x38673823
            val x=(i*151%1000).toFloat()
            val y=390f+(i*39%110)
            canvas.drawLine(x,y,x+37,y-2,ink)
        }
        text("三 年 二 班",512f,491f,105f,0xFFCF77)
        text("三 年 二 班",511f,487f,105f,0x663519)
        // A child's paper aeroplane and a pencil trail on the reverse of the ruler.
        ink.color=0xff814229.toInt()
        ink.strokeWidth=4f
        canvas.drawLines(floatArrayOf(793f,434f,931f,407f,931f,407f,870f,489f,870f,489f,845f,455f,
            845f,455f,931f,407f,845f,455f,793f,434f,845f,455f,843f,485f,843f,485f,857f,472f),ink)
        for(i in 0..11)canvas.drawCircle(76f+i*13f,456f+17*sin(i*.55f),3.7f,ink)
        fun band(y:Int,color:Int,title:String,fg:Int){
            ink.color=color or 0xff000000.toInt()
            canvas.drawRect(0f,y.toFloat(),1024f,y+128f,ink)
            text(title,512f,y+98f,83f,fg)
        }
        band(512,0x12404B,"海 岬    ·    往 夏 天",IVORY)
        band(640,IVORY,"借 景 列 车      07",TEAL)
        band(768,RED,"下 一 站      归 途",MILK)
        band(896,0x174254,"三 年 二 班",IVORY)
    }
}

class Model(val atlas:Paintbox) {
    private val points=ArrayList<Vector3>()
    private val uv=ArrayList<Vector2>()
    private val normals=ArrayList<Vector3>()
    private val idx=ArrayList<Int>()
    fun mesh():MeshModel{
        require(points.isNotEmpty() && points.size==uv.size && points.size==normals.size)
        return MeshModel(positions=points,normals=normals,triangleIndices=idx,uv0=uv)
    }
    fun face(col:Int,a:V,b:V,c:V,d:V=c,strip:Int=-1){
        val n=(b-a).cross(c-a).unit().xyz()
        val i=points.size
        points.add(a.xyz());points.add(b.xyz());points.add(c.xyz())
        if(d!=c)points.add(d.xyz())
        repeat(if(d==c)3 else 4){normals.add(n)}
        if(strip<0){
            val color=atlas.uv(col)
            repeat(if(d==c)3 else 4){uv.add(color)}
        }else{
            // Bitmap rows start at the top, the Spatial texture origin is at the bottom.
            val plaque=strip in 8..15
            val ramp=strip>=16
            val y=when{ramp->128;plaque->128+(strip-8)/2*32;else->strip*128}
            val height=if(plaque)32 else 128
            val bottom=1f-(y+height-1)/1024f
            val top=1f-(y+1)/1024f
            val left=when{ramp->996f+(strip-16)*8;plaque->strip%2*496f+1;else->2f}
            val right=when{ramp->left;plaque->left+494;else->1022f}
            uv.add(Vector2(left/1024,bottom));uv.add(Vector2(right/1024,bottom))
            uv.add(Vector2(right/1024,top));uv.add(Vector2(left/1024,top))
        }
        idx.add(i);idx.add(i+1);idx.add(i+2)
        if(d!=c){idx.add(i);idx.add(i+2);idx.add(i+3)}
    }
    fun panel(col:Int,x:Double,y:Double,z:Double,w:Double,h:Double){
        face(col,V(x-w/2,y-h/2,z),V(x+w/2,y-h/2,z),V(x+w/2,y+h/2,z),V(x-w/2,y+h/2,z))
    }
    fun sign(strip:Int,x:Double,y:Double,z:Double,w:Double,h:Double){
        face(0,V(x-w/2,y-h/2,z),V(x+w/2,y-h/2,z),V(x+w/2,y+h/2,z),V(x-w/2,y+h/2,z),strip)
    }
    fun box(col:Int,x:Double,y:Double,z:Double,w:Double,h:Double,l:Double){
        val a=x-w/2;val b=x+w/2;val f=z+l/2;val q=z-l/2;val t=y+h/2;val g=y-h/2
        val A=V(a,g,f);val B=V(b,g,f);val C=V(b,t,f);val D=V(a,t,f)
        val E=V(a,g,q);val F=V(b,g,q);val G=V(b,t,q);val H=V(a,t,q)
        face(col,A,B,C,D)
        face(tone(col,.77),F,E,H,G)
        face(tone(col,1.13),D,C,G,H)
        face(tone(col,.58),E,F,B,A)
        face(tone(col,.87),E,A,D,H)
        face(tone(col,.69),B,F,G,C)
    }
    fun tube(col:Int,a:V,b:V,r:Double,end:Double=r,n:Int=10,caps:Boolean=true){
        val axis=(b-a).unit()
        val i=axis.cross(if(abs(axis.y)<.92)V(0.0,1.0,0.0) else V(0.0,0.0,1.0)).unit()
        val j=axis.cross(i)
        fun radial(k:Int):V { val t=k*2*PI/n;return i*cos(t)+j*sin(t) }
        var u=i
        for(k in 1..n){
            val v=radial(k)
            val light=((u.y+v.y)*.12-(u.x+v.x)*.08+.89).coerceIn(.56,1.16)
            val color=tone(col,(light*12).roundToInt()/12.0)
            if(end<.0001)face(color,a+u*r,a+v*r,b)
            else face(color,a+u*r,a+v*r,b+v*end,b+u*end)
            if(caps){
                face(tone(col,.85),a,a+v*r,a+u*r)
                if(end>.0001)face(col,b,b+u*end,b+v*end)
            }
            u=v
        }
    }
    fun bead(col:Int,p:V,rx:Double,ry:Double=rx,rz:Double=rx,n:Int=9){
        fun point(i:Int,h:Double):V{
            val t=i*2*PI/n
            val w=sqrt(max(0.0,1-h*h))
            return p+V(cos(t)*rx*w,ry*h,sin(t)*rz*w)
        }
        for(i in 0 until n){
            val a=point(i,-.32);val b=point(i+1,-.32)
            val d=point(i,.49);val e=point(i+1,.49)
            val k=.91-.12*cos(i*2*PI/n)
            face(tone(col,k),b,a,d,e)
            face(tone(col,1.1*k),e,d,p+V(0.0,ry,0.0))
            face(tone(col,.7*k),a,b,p-V(0.0,ry,0.0))
        }
    }
    fun hoop(col:Int,x:Double,y:Double,z:Double,r:Double,w:Double,n:Int=32){
        fun at(i:Int,radius:Double)=V(x+cos(i*2*PI/n)*radius,y+sin(i*2*PI/n)*radius,z)
        for(i in 0 until n)face(col,at(i,r-w),at(i,r),at(i+1,r),at(i+1,r-w))
    }
}
