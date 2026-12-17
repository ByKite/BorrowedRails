package com.bykite.borrowedrails

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.*
import java.util.Random
import kotlin.math.*

// Synthesis only. A quiet shoreline, rail joints linked to bogie travel, and two bell pitches.
class Sound {
    private val bells=java.util.concurrent.ArrayBlockingQueue<Int>(4)
    @Volatile private var wheels=false
    @Volatile private var running=false
    private var stream:Job?=null
    fun note(hz:Int){if(stream?.isActive==true)bells.offer(hz)}
    fun joint(){wheels=true}
    fun rolling(on:Boolean){running=on}
    fun play(on:Boolean){
        if(!on){
            stream?.cancel()
            stream=null
            bells.clear()
            wheels=false
            return
        }
        if(stream?.isActive==true)return
        stream=CoroutineScope(Dispatchers.IO).launch {
            val hz=24000
            val f=AudioFormat.Builder().setSampleRate(hz).setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()
            var track:AudioTrack?=null
            try{
                val out=AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(f).setBufferSizeInBytes(max(4096,AudioTrack.getMinBufferSize(hz,
                        AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT))).build()
                track=out
                out.play()
                val buf=ShortArray(480)
                val rng=Random(27)
                var surf=0.0;var noise=0.0;var age=hz;var freq=523
                var env=0.0;var tap=0.0;var position=0L
                while(isActive){
                    if(age>=2400)bells.poll()?.let{freq=it;age=0;env=1.0}
                    if(wheels){tap=1.0;wheels=false}
                    val roll=running
                    val swell=265+116*sin(position*0.000051)+71*sin(position*0.000109)
                    for(i in buf.indices){
                        val white=rng.nextFloat()*2.0-1
                        noise+=.032*(white-noise)
                        surf+=.22*(white-surf)
                        val phase=position++*2*PI/hz
                        val ring=age++*(2*PI*freq/hz)
                        val music=if(env<.0001)0.0 else (sin(ring)+.28*sin(2.018*ring)+.14*sin(3.83*ring))*env*5150
                        val floor=if(roll)noise*1830+sin(phase*74)*211 else 0.0
                        val click=if(tap>.0001)tap*(surf*5800+sin(phase*164)*2100) else 0.0
                        val y=music+floor+surf*swell*2.45+click
                        buf[i]=y.roundToInt().coerceIn(-30500,30500).toShort()
                        if(env>=.0001)env*=.99974
                        if(tap>.0001)tap*=.9971
                    }
                    if(out.write(buf,0,buf.size)<0)break
                }
            }catch(e:RuntimeException){Log.w("Rails","Sound unavailable",e)}
            finally{track?.release()}
        }
    }
}
