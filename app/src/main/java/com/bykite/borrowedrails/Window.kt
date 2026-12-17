package com.bykite.borrowedrails

import android.app.Application
import android.content.pm.ApplicationInfo
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.windows.Toolbar
import com.pico.spatial.ui.design.windows.ToolbarDefaults
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.dsl.*
import com.pico.spatial.ui.foundation.gesture.*
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import com.pico.spatial.ui.platform.containers.*
import com.pico.spatial.ui.platform.resize.ContainerResizeType
import com.pico.spatial.ui.platform.stub.SpatialLaunchActivity
import kotlinx.coroutines.*

class LaunchActivity:SpatialLaunchActivity()
class RailsApplication:Application(){
    val shapes=CoroutineScope(Dispatchers.Default).async{RailShapes()}
    override fun onCreate(){
        super.onCreate()
        Trip.init(this)
        launch(::mainApp)
    }
}

fun mainApp(scope:SpatialAppScope)=with(scope){
    DefaultWindowContainer { Layout() }
    WindowContainer(id="desk",form=Form.Volumetric,resizeType=ContainerResizeType.ContentSize,
        defaultSize=WindowContainerSize(width=1280.dp,height=860.dp,depth=1100.dp),
        worldScale=WorldScale.Fixed,enableMaterialBackground=false,
        placement={containers.firstOrNull{it.id=="ticket"}?.let{Placement.left(it,14.dp)}?:Placement.none()}){
        Layout()
    }
    WindowContainer(id="ticket",form=Form.Planar,resizeType=ContainerResizeType.ContentSize,
        defaultSize=WindowContainerSize(width=524.dp,height=850.dp),worldScale=WorldScale.Dynamic,
        enableMaterialBackground=false,
        placement={containers.firstOrNull{it.id=="rails"||it.id=="desk"}?.let{Placement.right(it,12.dp)}?:Placement.none()}){
        DisposableEffect(Unit){Trip.ticket=true;onDispose{Trip.ticket=false}}
        PicoTheme{
            val bounds=Modifier.windowConstraints(524.dp,850.dp)
            if(Trip.inStage)Box(bounds) else Ticket(bounds)
        }
    }
    Stage(id="seaside",immersion=Immersion(default=100,min=0,max=100)){
        DisposableEffect(Unit){
            Trip.inStage=true;Trip.yaw=0f
            onDispose{Trip.inStage=false;Trip.save()}
        }
        PicoTheme { Panorama(Modifier,true) }
    }
}

@Composable private fun WindowContainerScope.Layout(){
    DisposableEffect(Unit){Trip.attached=true;onDispose{Trip.attached=false;Trip.save()}}
    PicoTheme{
        Box(Modifier.windowConstraints(1280.dp,860.dp,1100.dp)){
            Panorama(Modifier.fillMaxSize(),false)
            if(!Trip.inStage)Toolbar(contentConfiguration=ToolbarDefaults.contentConfiguration(
                enableMaterial=false,backgroundColor=Night,cornerSize=26.dp,
                contentPadding=PaddingValues(horizontal=14.dp,vertical=10.dp)
            )){Controls()}
        }
    }
}

@Composable private fun Panorama(mod:Modifier,full:Boolean){
    val app=LocalContext.current
    val owner=LocalLifecycleOwner.current
    val nav=LocalSpatialNavigator.current
    val scope=rememberCoroutineScope()
    val conv=LocalPhysicalLengthConverter.current
    val mpp=with(conv){dpToLength(1.dp,LengthUnit.Meters)/density}.toDouble()
    val unit=with(conv){dpToLength(1220.dp,LengthUnit.Meters)}.toDouble()/54
    val shapes by produceState<RailShapes?>(null){
        try{value=(app.applicationContext as RailsApplication).shapes.await()}
        catch(e:CancellationException){throw e}
        catch(e:Exception){
            Log.e(TAG,"Shape preparation failed",e)
            Trip.tip="模型载入失败，请重新启动"
            if(full)nav.closeStage()
        }
    }
    val readyShapes=shapes?:return
    val stage=remember{CoastScene(full,unit,readyShapes)}
    var ready by remember{mutableStateOf(false)}
    var active by remember{mutableStateOf(true)}
    DisposableEffect(owner,stage){
        val observer=LifecycleEventObserver { _,event->
            when(event){
                Lifecycle.Event.ON_START->active=true
                Lifecycle.Event.ON_STOP->{active=false;Trip.save()}
                else->Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {owner.lifecycle.removeObserver(observer);stage.dispose()}
    }
    val visible=ready&&active&&(full||!Trip.inStage)
    DisposableEffect(visible,ready){
        if(ready)stage.present(visible)
        if(visible)Trip.visible(true)
        onDispose{if(visible)Trip.visible(false)}
    }
    LaunchedEffect(stage,visible) {
        if(!visible)return@LaunchedEffect
        var tracker:Tracking?=null
        try {
            if(full){
                try{tracker=Tracking(stage);tracker.open()}
                catch(e:Exception){Log.w(TAG,"Tracking not available",e);Trip.tip="追踪不可用，请返回课桌继续"}
            }
            val stats=if(app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE!=0)UpdateTimes(full) else null
            var last=SystemClock.elapsedRealtimeNanos()
            while(isActive){
                val start=SystemClock.elapsedRealtimeNanos()
                val before=Trip.now.phase
                val paused=Trip.paused
                tracker?.poll()
                if(!paused && before==Trip.now.phase)Trip.tick(frameSeconds(start-last))
                stage.update()
                last=start
                val activeInput=stage.dragging||tracker?.dragging==true
                val travel=Trip.now.phase==Phase.RUN||Trip.now.phase==Phase.RIDE
                stats?.sample(start,activeInput)
                when{
                    Trip.paused->delay(55)
                    activeInput||travel->withFrameNanos { }
                    else->delay(if(full)35 else 40)
                }
            }
        }catch(e:CancellationException){throw e}
        catch(e:Exception){
            Log.e(TAG,"Scene frame failed",e)
            Trip.tip="场景中断，请关闭后重开"
            if(full)scope.launch{nav.closeStage()}
        }finally{tracker?.close()}
    }
    val input=if(!ready||full)mod else mod.pointerInput(stage,mpp){
        detectSpatialDragGesture(context=app,targetedToEntity=TargetEntity.any(),
            onDragStart={_,v->stage.begin(v.targetEntity)},
            onDragCancel={stage.end(true)},onDragEnd={stage.end()},
            // Pointer events use screen Y, scene transforms use world Y.
            onDrag={v->val d=v.dragAmount;stage.drag(d.x*mpp,-d.y*mpp,d.z*mpp)})
    }.pointerInput(stage){
        detectSpatialTapGesture(app,TargetEntity.any()){stage.tap(it.targetEntity)}
    }
    SpatialView(modifier=input,initial={content,_->
        try{
            stage.create{content.addEntity(it)}
            ready=true
        }catch(e:Exception){
            Log.e(TAG,"Scene creation failed",e);stage.dispose()
            Trip.tip="载入未完成，请重新打开"
            if(full)scope.launch{nav.closeStage()}
        }
    })
}

// CPU-side loop timing on the main thread only. This does not measure submitted or displayed frames.
private class UpdateTimes(val full:Boolean){
    private var mode=""
    private var since=0L
    private var previous=0L
    private var total=0L
    private var count=0
    private var worst=0L

    fun sample(now:Long,drag:Boolean){
        val tag=if(Trip.paused)"paused" else if(drag)"grab" else Trip.now.phase.name
        if(mode!=tag||now-since>=5_000_000_000L){
            if(count>1)Log.i(TAG,"loop full=$full mode=$mode n=$count ms=${(now-since)/1_000_000} workUs=${total/count/1000} maxGapMs=${worst/1_000_000}")
            mode=tag;since=now;total=0;count=0;worst=0L;previous=now
        }
        worst=maxOf(worst,now-previous)
        previous=now
        total+=SystemClock.elapsedRealtimeNanos()-now
        count++
    }
}
