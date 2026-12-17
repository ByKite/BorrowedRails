package com.bykite.borrowedrails

import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.*
import kotlin.math.*

const val TAG="BorrowedRails"
object Trip {
    private lateinit var app:Application
    private val prefs get()=app.getSharedPreferences("journey",0)
    var now by mutableStateOf(Journey())
        private set
    var tip by mutableStateOf("")
    var paused by mutableStateOf(false)
    var muted by mutableStateOf(false)
        private set
    var yaw by mutableFloatStateOf(0f)
    var inStage by mutableStateOf(false)
    var ticket by mutableStateOf(false)
    var attached by mutableStateOf(false)
    var clock=0.0
        private set
    var progress=0.0
        private set
    private val sound=Sound()
    private var viewers=0
    private var exploring=true
    private var lastJoint=0
    private var enterTime=0L

    fun init(a:Application){
        app=a
        now=Journey.restore(prefs.getString("v1",null))
        muted=prefs.getBoolean("quiet",false)
        val rolling=now.phase==Phase.RUN||now.phase==Phase.RIDE
        if(rolling){
            progress=prefs.getFloat("fraction",0f).toDouble().takeIf{it in 0.0..1.0}?:0.0
            paused=prefs.getBoolean("paused",false)
            sound.rolling(true)
        }
        enterTime=SystemClock.elapsedRealtime()
        Log.i(TAG,"restored ${now.encode()} progress=$progress paused=$paused")
    }
    fun visible(shown:Boolean){
        viewers=(viewers+if(shown)1 else -1).coerceAtLeast(0)
        syncSound()
    }
    private fun syncSound(){sound.play(viewers>0 && !muted && !paused)}
    fun mute(){
        muted=!muted
        prefs.edit().putBoolean("quiet",muted).apply()
        syncSound()
    }
    fun save(){
        prefs.edit().putString("v1",now.encode()).putFloat("fraction",progress.toFloat())
            .putBoolean("paused",paused).apply()
    }
    fun pause(){paused=!paused;syncSound();save();Log.i(TAG,"paused=$paused progress=$progress")}
    fun move(p:Pose){
        if(now.made||paused)return
        val next=now.move(p)
        if(next==now)return
        val old=now.fit
        now=next
        val new=now.fit
        val tol=now.stop.tolerance
        if(old.errorA>tol && old.errorB>tol && (new.errorA<=tol || new.errorB<=tol))sound.note(659)
        if(new.accepted&&!old.accepted)sound.note(988)
        if(!inStage)tip=now.stop.advice(new,exploring)
    }
    fun release(){
        if(now.made||paused)return
        val fit=now.fit
        Log.i(TAG,"release stop=${now.stop} error=${fit.errorA},${fit.errorB} pass=${fit.accepted} elapsed=${SystemClock.elapsedRealtime()-enterTime}")
        if(fit.accepted){
            sound.note(784)
            change(now.release())
        }else{
            exploring=false
            tip=now.stop.advice(fit)
            sound.note(247)
            save()
        }
    }
    private fun change(j:Journey){
        progress=0.0; exploring=true; lastJoint=0; tip=""; paused=false; yaw=0f; now=j
        sound.rolling(j.phase==Phase.RUN||j.phase==Phase.RIDE)
        syncSound()
        save()
        Log.i(TAG,"state ${j.encode()}")
    }
    fun choose(i:Int){if(i in Stop.entries.indices&&i<=now.stamps){enterTime=SystemClock.elapsedRealtime();change(now.choose(i))}}
    fun restart(){enterTime=SystemClock.elapsedRealtime();change(Journey())}
    fun next(){
        when(now.phase){
            Phase.PLACE->release()
            Phase.RUN,Phase.RIDE->pause()
            Phase.ARRIVED->if(now.stop==Stop.LIGHT)ride() else choose(now.stop.ordinal+1)
            Phase.HOME->ride()
        }
    }
    fun ride(){if(now.complete){change(now.ride());sound.note(523)}}
    fun tick(dt:Double){
        if(paused)return
        clock+=dt
        val ride=now.phase==Phase.RIDE
        if(!ride&&now.phase!=Phase.RUN)return
        progress=(progress+dt/(if(ride)21.0 else 5.25)).coerceAtMost(1.0)
        val joint=if(ride)(progress*62).toInt() else (travel(now.stop,progress)*1.1).roundToInt()
        if(joint!=lastJoint){
            sound.joint()
            if(joint/5!=lastJoint/5)save()
            lastJoint=joint
        }
        if(progress==1.0){
            now=now.end();sound.rolling(false);sound.note(if(ride)523 else 1175)
            save()
            Log.i(TAG,"finish ${now.encode()}")
        }
    }
}
