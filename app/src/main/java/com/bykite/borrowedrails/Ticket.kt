package com.bykite.borrowedrails

import android.util.Log
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.platform.containers.*
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

val Night=Color(0xff103643)
private val Paper=Color(0xfffff1ce)
private val Sun=Color(0xffffc45a)
private val Cool=Color(0xff9be7da)
private val Lake=Color(0xff245463)
private val Cut=RoundedCornerShape(16.dp)

@Composable private fun Print(s:String,size:Int=19,col:Color=Paper,bold:Boolean=false,lines:Int=1){
    Text(text=s,fontSize=size.sp,color=col,fontWeight=if(bold)FontWeight.Bold else FontWeight.Normal,
        maxLines=lines,overflow=TextOverflow.Ellipsis)
}
@Composable private fun Key(s:String,lit:Boolean=false,disabled:Boolean=false,action:()->Unit){
    val fill=if(lit)Sun else Lake
    Box(Modifier.heightIn(min=52.dp).clip(Cut).background(fill)
        .clickable(enabled=!disabled,role=Role.Button,onClick=action).padding(horizontal=14.dp,vertical=9.dp),
        contentAlignment=Alignment.Center){
        Print(s,19,if(disabled)Color(0xff98b6bf)else if(lit)Night else Paper,true)
    }
}
@Composable private fun Strip(content:@Composable RowScope.()->Unit){
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically,content=content)
}
private fun adjust(x:Int=0,y:Int=0,cm:Int=0,turn:Int=0){
    val p=Trip.now.pose
    Trip.move(p.push(cm.toDouble()).let{it.copy(x=it.x+x*.005,y=it.y+y*.005,roll=it.roll+turn)})
    Trip.save()
}
private fun button(j:Journey)=when(j.phase){
    Phase.PLACE->"放下"
    Phase.ARRIVED->if(j.stop==Stop.LIGHT)"登车" else "下一站"
    Phase.RUN,Phase.RIDE->if(Trip.paused)"继续" else "暂停"
    Phase.HOME->"再乘一次"
}

@Composable fun Controls(){
    val j=Trip.now
    val nav=LocalSpatialNavigator.current
    val s=j.stop
    Strip{
        Column(Modifier.width(317.dp)){
            Print(when(j.phase){
                Phase.HOME -> "终点   ·   三年二班"
                Phase.RIDE -> "回程   ·   靠窗座"
                else -> "0${s.ordinal+1}   ${s.title}   /   ${s.tool}"
            },18,Sun,true)
            Print(Trip.tip.ifEmpty{when(j.phase){
                Phase.PLACE->s.hint
                Phase.RUN->"拖动远山，换个角度看列车"
                Phase.ARRIVED->if(j.complete)"回程票已盖章" else "通车了，车票上多了一枚印记"
                Phase.RIDE->"透过车窗，找找那把旧尺"
                Phase.HOME->"那年夏天，你坐在靠窗的位置"
            }},18,Paper)
        }
        if(!j.made){
            Key("拉近"){adjust(cm=-3)}
            Print("${(j.pose.depth*100).roundToInt()} cm",18,Cool,true)
            Key("推远"){adjust(cm=3)}
            Key("左旋"){adjust(turn=6)}
            Key("右旋"){adjust(turn=-6)}
        }
        Key(button(j),true){Trip.next()}
        if(j.phase!=Phase.RIDE && j.phase!=Phase.HOME)Key("正面"){Trip.yaw=0f}
        Key("重试"){Trip.choose(s.ordinal)}
        Key(if(Trip.ticket)"收票" else "车票"){
            try{
                if(Trip.ticket)nav.closeWindowContainer("ticket") else nav.openWindowContainer("ticket")
            }catch(e:RuntimeException){Log.e(TAG,"Ticket",e);Trip.tip="车票窗没有打开，请重试"}
        }
    }
}

@Composable fun Ticket(mod:Modifier){
    val j=Trip.now
    val nav=LocalSpatialNavigator.current
    val scope=rememberCoroutineScope()
    var confirm by remember{mutableStateOf(false)}
    val shape=RoundedCornerShape(34.dp)
    Column(mod.clip(shape).background(Night).border(2.dp,Lake,shape)
        .verticalScroll(rememberScrollState()).padding(horizontal=22.dp,vertical=20.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)){
        Column(Modifier.fillMaxWidth().clip(Cut).background(Paper).padding(17.dp)){
            Print("借景列车    /    夏日回程票",26,Night,true)
            val destination=if(j.phase==Phase.HOME)"三 年 二 班" else "未 名 小 站"
            Print("海 岬    →    $destination      ·      ${j.stamps} / 6",18,Lake,true)
        }
        if(!Trip.attached)Key("重新打开课桌",true){nav.openWindowContainer("desk")}
        for(line in Stop.entries.chunked(3)){
            Strip{
                for(s in line){
                    val i=s.ordinal
                    Key((if(i<j.stamps)"✓ " else "")+s.title,j.stop==s,i>j.stamps){Trip.choose(i)}
                }
            }
        }
        if(!j.made){
            val fit=j.fit
            Print("取景点到铁道 45 m    ·    文具 ${(j.stop.hand*100).roundToInt()} cm",18,Cool,true)
            Print("投影 %.2f m     /     目标 %.2f m".format(fit.span,j.stop.length),22,Sun,true)
            Print("拖中间移动，拖左端转向，拖右端推拉。两个白圈都亮起再松手。",18,Paper,false,3)
            Strip{
                Key("向左"){adjust(x=-1)}
                Key("向右"){adjust(x=1)}
                Key("上提"){adjust(y=1)}
                Key("下移"){adjust(y=-1)}
                Key("放下",true){Trip.release()}
            }
        }else{
            Print(if(j.complete)"六座车站都记得你。" else "从侧面看看刚刚修好的路。",21,Cool,true)
            Strip{
                if(j.phase!=Phase.RIDE && j.phase!=Phase.HOME){
                    Key("左侧"){Trip.yaw=-36f}
                    Key("正面"){Trip.yaw=0f}
                    Key("右侧"){Trip.yaw=36f}
                }
                if(j.complete)Key("乘车回望",true){Trip.ride()}
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Lake))
        Print("全空间  ·  使用右手柄",20,Cool,true)
        Print("按住扳机移动，轻点切换转向或远近。到站横拖看桥，轻点继续。A 暂停或继续，X 重试，B 退出。",18,Paper,false,3)
        Strip{
            Key("走进海边",true){
                scope.launch{
                    try{
                        Trip.yaw=0f
                        val result=nav.openStage(id="seaside",style=StageStyle.Full)
                        Log.i(TAG,"open sea $result")
                    }catch(e:RuntimeException){Log.w(TAG,"Stage unavailable",e);Trip.tip="请用课桌模式继续"}
                }
            }
            Key(if(Trip.muted)"打开声音" else "静音"){Trip.mute()}
            Key(if(confirm)"确定清空" else "重新出发"){
                if(confirm)Trip.restart()
                confirm=!confirm
            }
        }
        if(confirm)Key("保留车票"){confirm=false}
    }
}
