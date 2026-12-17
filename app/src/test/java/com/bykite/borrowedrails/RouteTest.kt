package com.bykite.borrowedrails

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class RouteTest {
    @Test fun aCompleteClickBetweenTwoPollsKeepsBothEdgesAndItsRealDuration(){
        val q=ControllerEdges()
        q.record(12,false,false,true,false)
        q.record(31,false,false,true,false)
        q.record(230,false,false,false,false)
        val down=q.take()!!
        val up=q.take()!!
        assertTrue(down.trigger)
        assertFalse(up.trigger)
        assertEquals(218L,up.ms-down.ms)
        assertNull(q.take())
        q.record(250,true,false,false,false)
        q.record(320,false,true,false,true)
        assertTrue(q.take()!!.a)
        val grip=q.take()!!
        assertTrue(grip.grip&&grip.trigger&&grip.x)
        assertNull(q.take())
    }
    @Test fun controlBacklogIsBoundedAndEndsWithTheActualRelease(){
        val q=ControllerEdges()
        repeat(64){q.record(it.toLong(),false,false,it%2==0,false)}
        val edges=generateSequence{q.take()}.toList()
        assertEquals(8,edges.size)
        assertEquals(63L,edges.last().ms)
        assertFalse(edges.last().trigger)
    }
    @Test fun slowFramesDoNotStretchTheTripAndSleepCannotSkipAStation(){
        // 5.25 s on a busy emulator. The former 90 ms limit loses 1.47 s.
        assertEquals(5.25, List(42){frameSeconds(125_000_000)}.sum(),1e-9)
        val uneven=listOf(16L,33L,100L,175L,210L,90L)
        assertEquals(.624,uneven.sumOf{frameSeconds(it*1_000_000)},1e-9)
        assertEquals(.25,frameSeconds(12_000_000_000),1e-9)
        assertEquals(0.0,frameSeconds(-1),0.0)
    }
    @Test fun sharedMotionPreservesWheelsAndWindowLandmarks(){
        for(step in 0..210){
            val u=step/210.0
            for(s in Stop.entries){
                val front=travel(s,u)
                for(i in 0..2){
                    val old=carriage(front-4.35*i,false)
                    assertEquals(old.center.x,front+coachOffset(i),1e-10)
                    assertEquals(0.0,old.heading,1e-10)
                }
                val original=(Stop.entries.lastIndex-s.ordinal-min(u*5.5,5.0))*34.0
                assertEquals(original,s.windowX+windowShift(u),1e-10)
            }
        }
    }
    private fun exact(stop: Stop): Pose {
        val d=45*stop.hand/stop.length
        return Pose(stop.target.x*d/45, stop.target.y*d/45, d, stop.degrees)
    }
    @Test fun inspectionReturnsToTheSameViewWithoutTouchingTheSolvedPose(){
        val solved=Journey().move(exact(Stop.BEACH)).release().end()
        val side=inspectionYaw(0f,.1)
        assertEquals(30f,side,.001f)
        assertEquals(0f,inspectionYaw(side,-.1),.001f)
        assertEquals(34f,inspectionYaw(side,.34),.001f)
        assertEquals(-34f,inspectionYaw(-side,-.34),.001f)
        assertSame(solved,solved.move(Stop.BEACH.initial))
    }
    @Test fun seatedControlsUseMeasuredMotionAndCannotBypassTheFit(){
        for(s in Stop.entries){
            val p=s.initial
            assertSame(p,GripMode.FREE.dial(p,.07))
            val end=exact(s)
            val turn=GripMode.TURN.dial(p,(end.roll-p.roll)/600)
            assertEquals(p.depth,turn.depth,1e-10)
            assertEquals(end.roll,turn.roll,1e-10)
            val push=GripMode.PUSH.dial(turn,(end.depth-turn.depth)/3)
            assertEquals(end.depth,push.depth,1e-10)
            assertEquals(turn.x/turn.depth,push.x/push.depth,1e-10)
            assertEquals(turn.y/turn.depth,push.y/push.depth,1e-10)
            val j=Journey(s,stamps=s.ordinal).move(push)
            assertEquals(j.fit.accepted,j.release().made)
            if(s==Stop.PORT||s==Stop.RAIN||s==Stop.LIGHT)assertFalse(j.release().made)
            assertTrue(j.move(push.copy(x=end.x,y=end.y)).release().made)
        }
        assertEquals(GripMode.FREE,GripMode.FREE.next().next().next())
    }
    @Test fun shortBridgeDoesNotGiveAwayTheAnswerWhileExploring(){
        val s=Stop.COVE
        assertFalse(s.hint.contains("推远"))
        val f=s.inspect(s.initial)!!
        assertFalse(s.advice(f,exploring=true).contains("推远"))
        assertTrue(s.advice(f).contains("推远"))
        assertTrue(s.advice(s.inspect(exact(s))!!,exploring=true).contains("接通"))
    }
    @Test fun sixStationsHaveNoAutomaticWinAndNoDeadEnds() {
        var j=Journey()
        for(stop in Stop.entries){
            j=j.choose(stop.ordinal)
            assertFalse(j.fit.accepted)
            assertSame(j,j.release())
            assertEquals(stop,j.stop)
            assertSame(j,j.choose(stop.ordinal+1))
            j=j.move(exact(stop)).release()
            assertEquals(Phase.RUN,j.phase)
            assertEquals(j,Journey.restore(j.encode()))
            assertSame(j,j.move(stop.initial))
            j=j.end()
            assertEquals(j,Journey.restore(j.encode()))
        }
        assertTrue(j.complete)
        assertEquals(j.ride(),Journey.restore(j.ride().encode()))
        assertEquals(Phase.HOME,j.ride().end().phase)
        assertTrue(j.choose(0).complete)
    }
    @Test fun badDataCannotUnlockRideOrPoisonRender() {
        for(bad in listOf(null,"","1|40|RUN|0|0|0.45|0","6|0|HOME|NaN|0|0.45|0","20|0|RUN|0|0|0.45|0")) {
            assertEquals(Journey(),Journey.restore(bad))
        }
        val j=Journey()
        assertSame(j,j.move(j.pose.copy(depth=Double.POSITIVE_INFINITY)))
        assertSame(j,j.ride())
    }
    @Test fun centeredIsNotEnough(){
        var falseAccepts=0
        for(d in 32..76)for(r in -45..45 step 3){
            val p=Pose(0.0,0.0,d/100.0,r.toDouble())
            val fit=Stop.BEACH.inspect(p)!!
            assertEquals(0.0,fit.center.length(),1e-10)
            if(!fit.accepted)falseAccepts++
        }
        println("centre_only_extra_accepts=$falseAccepts/1395")
        assertTrue(falseAccepts>1200)
    }
    @Test fun controlsCanReachEveryTargetWithoutTracking(){
        for(s in Stop.entries){
            var j=Journey(s,stamps=s.ordinal)
            val p=exact(s)
            repeat(42){
                val q=j.pose
                if(!j.fit.accepted)j=j.move(when{
                    abs(q.depth-p.depth)>.0151->q.push(3.0*sign(p.depth-q.depth))
                    abs(q.roll-p.roll)>3.01->q.copy(roll=q.roll+6*sign(p.roll-q.roll))
                    abs(q.x-p.x)>.0026->q.copy(x=q.x+.005*sign(p.x-q.x))
                    else->q.copy(y=q.y+.005*sign(p.y-q.y))
                })
            }
            assertTrue("$s ${j.pose} ${j.fit}",j.fit.accepted)
        }
    }
    @Test fun movingHeadPreservesTheHeldRulerAndChangesItsProjection(){
        val center=exact(Stop.BEACH)
        for(z in listOf(44.3,45.0,45.7)){
            val eye=V(.21,-.13,z)
            val hand=center.atEye(eye)
            val q=hand.referencePose(eye)!!
            assertTrue(Stop.BEACH.inspect(q)!!.accepted)
            // Relative forward translation changes span and a lean changes the lateral hit.
            assertTrue(Stop.BEACH.inspect(hand.copy(depth=hand.depth-.05).referencePose(eye)!!)!!.span>15)
            assertFalse(Stop.BEACH.inspect(hand.referencePose(eye+V(.02,0.0,0.0))!!)!!.accepted)
            assertEquals(.15*z/(hand.depth+z-45),Stop.BEACH.inspect(q)!!.span,1e-9)
            assertNull(hand.referencePose(eye-V(0.0,0.0,.51)))
        }
    }
    @Test fun throughCurveWithBogiesOnRail(){
        for(i in -200..200){
            val s=i*.05
            val car=carriage(s,true)
            val rad=Math.toRadians(car.heading)
            val delta=V(cos(rad),0.0,-sin(rad))*1.32
            for(d in listOf(-1.0,1.0)) assertTrue((car.center+delta*d-Geometry.track(s+1.32*d,true)).length()<.035)
        }
    }
    @Test fun tunnelHasClearanceAtBothRoofCorners(){
        val roofY=2.77
        assertTrue(hypot(1.04,roofY-Stop.PORT.target.y)<2.3)
        val collector=3.34+.037
        assertTrue(hypot(.375,collector-Stop.PORT.target.y)<2.3)
        assertTrue(Stop.RAIN.target.y-1.0>collector)
    }
    @Test fun protractorStaysBehindTheCarriages(){
        for(i in -200..200){
            val car=carriage(i*.05,true)
            val r=Math.toRadians(car.heading)
            for(u in -8..8){
                val x=car.center.x+u*.26*cos(r)-1.05*sin(r)
                val back=car.center.z-u*.26*sin(r)-1.05*cos(r)
                if(abs(x)<6){
                    val edge=-2.47-.63*sqrt(max(0.0,4.75*4.75-x*x))
                    assertTrue("car intersects rim at $i $u",back>edge+.1)
                }
            }
        }
    }
}
