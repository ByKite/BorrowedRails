package com.bykite.borrowedrails

import android.util.Log
import android.os.SystemClock
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.tracking.controller.*
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import kotlin.math.*

private fun Vector3.point()=V(x.toDouble(),y.toDouble(),z.toDouble())
private fun V.unturn(a:Double)=V(x*cos(a)-z*sin(a),y,x*sin(a)+z*cos(a))

// Full Space only. Stage origin is captured once, so the placed rail never follows the head.
class Tracking(private val scene:CoastScene) {
    private val head=HMDTrackingProvider()
    private val hands=ControllerTrackingProvider()
    private var start:V?=null
    private var yaw=0.0
    private var grab:V?=null
    val dragging get()=grab!=null
    private var twist=0.0
    private var wasA=false
    private var wasX=false
    private var wasTrigger=false
    private var validGrab=false
    private val input=ControllerEdges()
    private var current=ControllerEdges.State()
    private val listener=object:ControllerTrackingProvider.ControllerActionListener{
        override fun onControllerAction(data:ControllerActionData){
            val r=data.right
            input.record(SystemClock.uptimeMillis(),r?.aButtonPressed==true,data.left?.xButtonPressed==true,
                r?.triggerPressed==true,r?.gripPressed==true)
        }
    }
    fun open(){
        hands.addControllerActionListener(listener)
        Log.i(TAG,"tracking head=${head.start()} hands=${hands.start()}")
    }
    fun close(){
        hands.removeControllerActionListener(listener)
        hands.stop();head.stop()
        scene.held=null
    }
    private fun wrist(q:Quat):Double{
        val right=q.rotateVector(Vector3(1f,0f,0f)).point().unturn(yaw)
        return atan2(right.y,right.x)
    }
    private var initial=Stop.BEACH.initial
    private var lifted=false
    private var downAt=0L
    private var grabbedPhase=Phase.PLACE
    private var startYaw=0f
    private var fromEye=lens
    private var motion=GripMode.FREE

    fun poll(){
        val now=SystemClock.uptimeMillis()
        var edge=input.take()?:return applyInput(now)
        var count=0
        do{
            current=edge
            count++
            if(now-edge.ms>750L){
                // Discard stale gestures after a stall, including any unfinished grab.
                grab=null;scene.held=null
                wasA=edge.a;wasX=edge.x;wasTrigger=edge.trigger
            }else applyInput(edge.ms)
            edge=input.take()?:break
        }while(true)
        if(count>1)Log.i(TAG,"controller edges=$count")
    }
    private fun applyInput(time:Long){
        val a=current.a
        val x=current.x
        val trigger=current.trigger
        val down=trigger&&!wasTrigger
        val up=!trigger&&wasTrigger
        wasTrigger=trigger
        val reset=x&&!wasX
        wasX=x
        if(reset){
            grab=null;scene.held=null;scene.mode=GripMode.FREE
            wasA=a
            Trip.choose(Trip.now.stop.ordinal)
            return
        }
        val advance=a&&!wasA&&!trigger&&!up
        wasA=a
        if(advance)Trip.next()

        // A stationary scene needs no Stage coordinate conversion between gestures.
        val phase=Trip.now.phase
        if(phase!=Phase.PLACE)scene.mode=GripMode.FREE
        if(grab!=null&&phase!=grabbedPhase){
            grab=null
            scene.held=null
        }
        if(start!=null&&!trigger&&!up)return
        val h=head.latestData?.hmdPose
        val root=scene.root
        val hp=h?.let{root.convertPositionFrom(it.position,null).point()}
        if(hp==null || !hp.length().isFinite()){
            grab=null;scene.held=null
            return
        }
        if(start==null){
            val hr=root.convertRotationFrom(h.rotation,null)
            if(!hr.isFinite())return
            val f=hr.rotateVector(Vector3(0f,0f,-1f))
            yaw=atan2(-f.x.toDouble(),-f.z.toDouble())
            start=hp
            scene.anchor(hp,Math.toDegrees(yaw))
            Log.i(TAG,"stage anchored")
        }
        val hand=hands.latestData?.right
        if(hand==null || !hand.rotation.isFinite() || !hand.position.point().length().isFinite()){
            grab=null;scene.held=null
            return
        }
        if(up&&grab!=null){
            grab=null;scene.held=null
            if(phase!=Phase.PLACE){
                if(!lifted&&time-downAt<410)Trip.next()
                else if(phase==Phase.ARRIVED)Log.i(TAG,"inspect stop=${Trip.now.stop} yaw=${Trip.yaw}")
            }else if(!lifted && time-downAt<410 && !Trip.now.fit.accepted){
                scene.mode=scene.mode.next()
                Log.i(TAG,"dial=${scene.mode}")
            }else if(validGrab)Trip.release()
            return
        }
        if(!trigger)return
        val orientation=root.convertRotationFrom(hand.rotation,null)
        val tip=orientation.rotateVector(Vector3(0f,0f,-.20f)).point()
        val pos=(root.convertPositionFrom(hand.position,null).point()+tip-start!!).unturn(yaw)
        val eye=(hp-start!!).unturn(yaw)+lens
        if(down){
            grabbedPhase=phase
            startYaw=Trip.yaw
            motion=if(current.grip)GripMode.FREE else scene.mode
            downAt=time;lifted=false;validGrab=true
            grab=pos;fromEye=eye
            twist=wrist(orientation)
            initial=Trip.now.pose
            Log.i(TAG,"hold=$motion phase=$phase stop=${Trip.now.stop}")
        }
        val offset=pos-(grab?:return)
        if(phase!=Phase.PLACE){
            if(offset.length()>.006)lifted=true
            if(phase==Phase.ARRIVED&&lifted)Trip.yaw=inspectionYaw(startYaw,offset.x)
            return
        }
        val theta=wrist(orientation)-twist
        val roll=Math.toDegrees(atan2(sin(theta),cos(theta)))
        if(!lifted){
            lifted=if(motion==GripMode.FREE)offset.length()>.0025 || abs(roll)>1.8 || (eye-fromEye).length()>.003
                    else abs(offset.y)>.0025
            if(!lifted && time-downAt<410)return
        }
        if(motion!=GripMode.FREE){
            Trip.move(motion.dial(initial,offset.y))
            return
        }
        val p=initial.atEye(fromEye)
        val q=Pose(p.x+offset.x,p.y+offset.y,p.depth-offset.z,p.roll+roll)
        val bounded=q.referencePose(eye)
        validGrab=bounded!=null
        scene.held=bounded?.atEye(eye)
        if(bounded!=null)Trip.move(bounded)
    }
}
