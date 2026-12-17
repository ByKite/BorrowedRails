package com.bykite.borrowedrails

import kotlin.math.*

val origin = V(0.0,0.0,0.0)
val lens = V(0.0,0.0,45.0)

// Local X follows the two ends of each tool. The torch turns upright for the last station.
enum class Stop(
    val title:String, val tool:String, val hint:String,
    val hand:Double, val length:Double, val target:V, val initial:Pose,
    val degrees:Double=0.0, val tolerance:Double=.86
) {
    BEACH("放学以后","学生尺","抓住黄尺，向上提到两个白圈", .15,15.0,origin,Pose(0.0,-.051,.45,0.0),tolerance=1.05),
    COVE("短桥","学生尺","还是那把尺，桥却变短了", .15,11.25,origin,Pose(0.0,0.0,.45,0.0)),
    BEND("转过山岬","量角器","扳平两端，沿着弧线绕开礁石", .12,12.0,origin,Pose(0.0,0.0,.45,-20.0)),
    PORT("穿过风洞","胶带卷","对好洞口，让车厢从中穿过", .09,7.5,V(0.0,1.35,0.0),Pose(-.038,.045,.42,0.0),tolerance=.68),
    RAIN("一阵太阳雨","折伞","把伞撑到站台上方，留出通车高度", .14,12.6,V(2.6,5.0,0.0),Pose(.026,.002,.5,12.0)),
    LIGHT("回家的光","手电筒","竖起手电筒，让光照向港口", .10,9.0,V(8.0,3.7,0.0),Pose(.004,.037,.5,54.0),90.0);

    val axis = with(Math.toRadians(degrees)) { V(cos(this),sin(this),0.0) }
    val a = target-axis*(length/2)
    val b = target+axis*(length/2)
    val bridge get() = ordinal <= BEND.ordinal
    val curved get() = this == BEND

    fun inspect(p:Pose, eye:V=lens) = Geometry.fit(p,hand,a,b,tolerance,eye)
    fun advice(f:Fit,exploring:Boolean=false):String {
        if (f.accepted) return "两端接通，松手或点「放下」"
        if (this==COVE && exploring) return hint
        val delta = target-f.center
        if (max(abs(delta.x),abs(delta.y)) > tolerance) {
            return if (abs(delta.x)>abs(delta.y)) {
                if (delta.x>0) "往右移 →" else "← 往左移"
            } else if (delta.y>0) "往上提 ↑" else "向下移 ↓"
        }
        val v = f.b-f.a
        val angle = atan2(axis.y*v.x-axis.x*v.y,axis.x*v.x+axis.y*v.y)
        if (abs(angle)>.10) return if (angle>0) "左旋，抬高右端" else "右旋，放低右端"
        if (abs(f.span-length)>tolerance*.7) return if (f.span>length) "太长了，推远一点" else "太短了，拉近一点"
        return "移动中心，让两端同时亮起"
    }
}

// Hand position in stage space and its inverse at the fixed 45 m reference lens.
// Stage depth can be negative when the player steps back beyond the original lens.
fun Pose.atEye(eye:V):Pose {
    val weight=1-depth/lens.z
    return Pose(x+eye.x*weight,y+eye.y*weight,depth-(eye.z-lens.z)*weight,roll)
}
fun Pose.referencePose(eye:V):Pose? {
    val gap=(eye.z-lens.z)+depth
    if(!gap.isFinite()||gap<=0.0||gap>=eye.z)return null
    val t=gap/eye.z
    return Pose(x-eye.x*(1-t),y-eye.y*(1-t),lens.z*t,roll).limited()
}

fun Pose.limited():Pose? {
    if (!x.isFinite()||!y.isFinite()||!depth.isFinite()||!roll.isFinite()) return null
    val d=depth.coerceIn(.32,.76)
    return Pose(x.coerceIn(-.32*d,.32*d),y.coerceIn(-.18*d,.245*d),d,roll.coerceIn(-55.0,120.0))
}

// Keep the image centre fixed while adjusting only the optical depth with a dial.
fun Pose.push(cm:Double):Pose {
    val d=(depth+.01*cm).coerceIn(.32,.76)
    return Pose(x*d/depth,y*d/depth,d,roll)
}

// Seated play. Recompute from the initial pose so dropped samples never accumulate drift.
enum class GripMode {
    FREE, TURN, PUSH;
    fun next()=entries[(ordinal+1)%entries.size]
    fun dial(p:Pose,lift:Double)=when(this){
        TURN -> p.copy(roll=p.roll+lift*600)
        PUSH -> p.push(lift*300)
        FREE -> p
    }
}

fun inspectionYaw(start:Float,shift:Double)=(start+shift.toFloat()*300f).coerceIn(-34f,34f)

// The SDK can deliver both sides of a click before the scene gets another frame.
class ControllerEdges {
    data class State(val ms:Long=0,val a:Boolean=false,val x:Boolean=false,
                     val trigger:Boolean=false,val grip:Boolean=false)
    private var latest=State()
    private val pending=ArrayDeque<State>(8)
    @Synchronized fun record(ms:Long,a:Boolean,x:Boolean,trigger:Boolean,grip:Boolean){
        val held=trigger||grip
        if(latest.a==a&&latest.x==x&&latest.trigger==held&&latest.grip==grip)return
        latest=State(ms,a,x,held,grip)
        if(pending.size==8)pending.removeFirst()
        pending.addLast(latest)
    }
    @Synchronized fun take()=pending.removeFirstOrNull()
}

enum class Phase { PLACE, RUN, ARRIVED, RIDE, HOME }

data class Journey(
    val stop:Stop=Stop.BEACH,
    val pose:Pose=stop.initial,
    val phase:Phase=Phase.PLACE,
    val stamps:Int=0
) {
    val fit:Fit = requireNotNull(stop.inspect(pose))
    val complete get() = stamps == Stop.entries.size
    val made get() = phase!=Phase.PLACE
    fun move(p:Pose)=if(made)this else p.limited()?.let{copy(pose=it)}?:this
    fun release():Journey {
        if(made||!fit.accepted)return this
        return copy(phase=Phase.RUN,stamps=max(stamps,stop.ordinal+1))
    }
    fun choose(i:Int):Journey = if(i in Stop.entries.indices && i<=stamps) Journey(Stop.entries[i],stamps=stamps) else this
    fun end() = when(phase) {
        Phase.RUN -> copy(phase=Phase.ARRIVED)
        Phase.RIDE -> copy(phase=Phase.HOME)
        else -> this
    }
    fun ride() = if(complete)copy(phase=Phase.RIDE) else this
    fun encode()=listOf(stamps,stop.ordinal,phase,pose.x,pose.y,pose.depth,pose.roll).joinToString("|")
    companion object {
        fun restore(raw:String?):Journey {
            val t=raw?.split('|') ?: return Journey()
            if(t.size!=7)return Journey()
            val stamps=t[0].toIntOrNull()?.takeIf{it in 0..Stop.entries.size}?:return Journey()
            val stop=t[1].toIntOrNull()?.takeIf{it in Stop.entries.indices && it<=stamps}?.let{Stop.entries[it]}?:return Journey()
            val phase=Phase.entries.firstOrNull{it.name==t[2]}?:return Journey()
            val v=t.drop(3).map{ it.toDoubleOrNull()?.takeIf(Double::isFinite)?:return Journey() }
            val p=Pose(v[0],v[1],v[2],v[3]).limited()?:return Journey()
            val next=when(phase){
                Phase.HOME,Phase.RIDE -> if(stamps==Stop.entries.size) phase else Phase.PLACE
                Phase.ARRIVED,Phase.RUN -> if(stamps>stop.ordinal && stop.inspect(p)?.accepted==true)phase else Phase.PLACE
                Phase.PLACE -> phase
            }
            return Journey(stop,p,next,stamps)
        }
    }
}

data class Car(val center:V,val heading:Double)
// Preserve elapsed time at 4–11 Hz too, but don't fast-forward across a long stall.
fun frameSeconds(nanos:Long)=nanos.coerceIn(0L,250_000_000L)*1e-9
fun coachOffset(index:Int)=-4.35*index
val Stop.windowX get()=(Stop.entries.lastIndex-ordinal)*34.0
fun windowShift(u:Double)=-34.0*min(u*5.5,5.0)

fun carriage(s:Double,curved:Boolean):Car {
    val front=Geometry.track(s+1.32,curved)
    val back=Geometry.track(s-1.32,curved)
    val tangent=front-back
    return Car((front+back)*.5,Math.toDegrees(atan2(-tangent.z,tangent.x)))
}

fun travel(stop:Stop,fraction:Double):Double {
    val u=fraction.coerceIn(0.0,1.0)
    val start=if(stop.bridge) -stop.length*.5-2.42 else -13.2
    return start+(16-start)*u*u*(3-2*u)
}
