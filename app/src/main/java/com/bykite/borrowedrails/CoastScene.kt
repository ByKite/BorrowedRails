package com.bykite.borrowedrails

import android.os.SystemClock
import android.util.Log
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import kotlin.math.*

private val Entity.pose get()=requireNotNull(components.get<TransformComponent>())
private fun Entity.at(x:Double,y:Double,z:Double){pose.setPosition(Vector3(x.toFloat(),y.toFloat(),z.toFloat()))}
private fun Entity.turn(yaw:Double=0.0,roll:Double=0.0,pitch:Double=0.0){
    pose.setEulerAngles(EulerAngles(pitch.toFloat(),yaw.toFloat(),roll.toFloat()))
}
private fun Entity.zoom(s:Double){pose.setScaleVector(Vector3(s.toFloat(),s.toFloat(),s.toFloat()))}
private fun Entity.show(value:Boolean){if(selfEnabled!=value)enabled=value}

private enum class Handle { MOVE,DEPTH,ROLL,VIEW }
private class Pin(val off:Entity,val on:Entity,val dot:Entity,val leader:Entity){
    private var position:V?=null
    private var previous:Boolean?=null
    fun update(target:V,actual:V,locked:Boolean,z:Double,full:Boolean){
        // Keep the reference-eye bearing when lifting the marks above a solid structure.
        val scale=if(full)1-z/45 else 1.0
        val centre=V(target.x*scale,target.y*scale,z)
        if(previous!=locked){
            off.show(!locked);on.show(locked);leader.show(!locked)
            previous=locked
        }
        if(position!=centre){
            off.at(centre.x,centre.y,z);on.at(centre.x,centre.y,z)
            position=centre
        }
        dot.at(actual.x*scale,actual.y*scale,z+.14)
        if(!locked){
            val d=(actual-target)*scale
            leader.at(centre.x,centre.y,z-.04)
            leader.turn(roll=Math.toDegrees(atan2(d.y,d.x)))
            leader.pose.setScaleVector(Vector3(d.length().toFloat(),1f,1f))
        }
    }
}

// Prepared once on a worker. Native handles are created and released only by the UI thread.
class RailShapes {
    val atlas=Paintbox()
    private val prepared=mutableMapOf<String,MeshModel>()
    private val meshes=mutableMapOf<String,MeshResource>()
    private var users=0
    init{
        val before=SystemClock.elapsedRealtime()
        fun bake(name:String,build:Model.()->Unit){prepared[name]=Model(atlas).apply(build).mesh()}
        bake("town"){town()}
        bake("skyfalse"){skies(true)}
        bake("skytrue"){skies(false)}
        bake("desktop"){desk()}
        bake("head"){car(true)}
        bake("coach"){car(false)}
        for(s in Stop.entries){
            bake("item_${s.name}"){tool(s)}
            bake("line_${s.name}"){railway(s)}
            bake("quay_${s.name}"){crossing(s)}
        }
        Log.i(TAG,"background meshes=${prepared.size} bakeMs=${SystemClock.elapsedRealtime()-before}")
    }
    fun acquire(){users++}
    fun release(){
        check(users>0)
        if(--users>0)return
        for(m in meshes.values)runCatching{if(m.valid)m.close()}.onFailure{Log.w(TAG,"Mesh cleanup",it)}
        meshes.clear()
        Log.i(TAG,"mesh pool released")
    }
    fun mesh(name:String,build:Model.()->Unit):MeshResource {
        val prior=meshes[name]
        if(prior!=null&&prior.valid)return prior
        val data=prepared.remove(name)?:Model(atlas).apply(build).mesh()
        val mesh=MeshResource.createWithMeshModel(data,bounds(data.positions),"rail_"+name)
        mesh.toGlobal()
        meshes[name]=mesh
        return mesh
    }
    val count get()=meshes.size
    private fun bounds(points:List<Vector3>):BoundingBox{
        val a=points.first()
        var x=a.x;var y=a.y;var z=a.z
        var u=x;var v=y;var w=z
        for(p in points){
            x=min(x,p.x);y=min(y,p.y);z=min(z,p.z)
            u=max(u,p.x);v=max(v,p.y);w=max(w,p.z)
        }
        // Thin signs and glints still need non-empty bounds.
        return BoundingBox(Vector3((x+u)*.5f,(y+v)*.5f,(z+w)*.5f),
            Vector3((u-x)*.5f+.01f,(v-y)*.5f+.01f,(w-z)*.5f+.01f))
    }
}

class CoastScene(private val full:Boolean,private val unit:Double,private val shapes:RailShapes) {
    private val entities=mutableListOf<Entity>()
    private val resources=mutableListOf<Resource>()
    private var acquired=false
    private lateinit var paint:UnlitMaterial
    lateinit var root:Entity
        private set
    private lateinit var frame:Entity
    private lateinit var world:Entity
    private lateinit var scenery:Entity
    private lateinit var cabin:Entity
    private lateinit var desk:Entity
    private lateinit var skies:List<Entity>
    private lateinit var surfaces:List<Entity>
    private lateinit var plates:List<Entity>
    private var plate=-1
    private var aligned=false
    var mode=GripMode.FREE
    private lateinit var sails:Entity
    private lateinit var gulls:Entity
    private lateinit var water:Entity
    private lateinit var wave1:Entity
    private lateinit var wave2:Entity
    private lateinit var rain:Entity
    private lateinit var beam:Entity
    private lateinit var signs:Entity
    private lateinit var consist:Entity
    private lateinit var landmarks:Entity
    private lateinit var train:List<Entity>
    private lateinit var gaps:List<Entity>
    private lateinit var parts:List<Entity>
    private lateinit var iron:List<Entity>
    private lateinit var pins:List<Pin>
    private lateinit var grips:Map<Handle,Entity>
    private lateinit var crossings:List<Entity>
    private lateinit var near:List<Entity>
    private var last:Journey?=null
    private var lastYaw=Float.NaN
    private var lastSec=0.0
    private var lastProgress=Double.NaN
    private var finger:Handle?=null
    val dragging get()=finger!=null
    private var oldPose:Pose?=null
    private var lastDrag=-1000L
    var held:Pose?=null
    private var lastHeld:Pose?=null
    var ready=false
        private set

    private fun <T:Resource> hold(r:T):T {
        r.toGlobal()
        resources.add(r)
        return r
    }
    private fun node(parent:Entity?=null,e:Entity=Entity()):Entity{
        entities.add(e)
        e.components.set(TransformComponent(Vector3(0f,0f,0f),EulerAngles(0f,0f,0f),Vector3.ONE))
        parent?.addChild(e)
        return e
    }
    private fun piece(parent:Entity,name:String,build:Model.()->Unit):Entity{
        return node(parent,ModelEntity(shapes.mesh(name,build),paint))
    }
    fun create(add:(Entity)->Unit){
        val before=SystemClock.elapsedRealtime()
        shapes.acquire()
        acquired=true
        val previous=shapes.count
        paint=hold(UnlitMaterial.create(BlendingMode.OPAQUE)).apply{
            setBaseColor(Color4.WHITE)
            setCullingMode(MaterialCullingMode.NONE)
        }
        root=node()
        frame=node(root)
        world=node(frame)
        scenery=node(world)
        skies=List(2){k->piece(if(full)frame else scenery,if(full)"horizon$k" else "backdrop$k"){horizon(k==1,!full)}}
        piece(scenery,"town"){town()}
        piece(scenery,"sky$full"){skies(!full)}
        water=piece(scenery,"water"){ sea() }
        surfaces=List(2){k->piece(water,"tide$k"){surface(k==1)}}
        sails=piece(water,"sails"){sails()}
        gulls=piece(scenery,"gulls"){gulls()}
        wave1=piece(water,"glints_1"){glints(11)}
        wave2=piece(water,"glints_2"){glints(17)}
        desk=piece(world,"desktop"){desk()}
        plates=if(full)List(8){k->piece(desk,"plate$k"){
            sign(8+k,0.0,-10.78,16.936,12.69,1.59)
        }.apply{show(false)}} else emptyList()
        cabin=piece(world,"compartment$full"){inCar(full)}
        parts=Stop.entries.map { s->piece(world,"item_${s.name}"){tool(s)} }
        near=if(full)Stop.entries.map{ s->piece(frame,"item_${s.name}"){tool(s)} } else emptyList()
        landmarks=node(world)
        crossings=Stop.entries.map { s->
            val base=piece(landmarks,"quay_${s.name}"){crossing(s)}
            base.at(s.windowX,if(s==Stop.BEACH)1.4 else -1.35,2.1)
            val item=piece(base,"item_${s.name}"){tool(s)}
            item.at(0.0,s.target.y,0.0)
            item.turn(roll=s.degrees)
            base.turn(when(s){Stop.BEACH->180.0;Stop.PORT->50.0;Stop.LIGHT->0.0;else->-15.0})
            base.zoom(if(s==Stop.BEACH)1.42 else 1.05)
            base
        }
        gaps=Stop.entries.map{s->piece(world,"line_${s.name}"){railway(s)}}
        iron=Stop.entries.take(2).map{s->piece(world,"rail_${s.name}"){placedRails(s)}}
        consist=node(world)
        train=List(3){i->piece(consist,if(i==0)"head" else "coach"){car(i==0)}}
        rain=piece(world,"rain"){rainStrokes()}
        beam=piece(world,"light"){beacon()}
        signs=node(world)
        pins=List(2){ i->Pin(piece(signs,"ring"){rings(false)},piece(signs,"check"){rings(true)},
            piece(signs,"pin$i"){bead(if(i==0)0xFF6234 else GOLD,origin,.35)},
            piece(signs,"guide"){
                panel(INK,.5,0.0,-.01,1.0,.154)
                panel(IVORY,.5,0.0,0.0,1.0,.068)
            })}
        grips=if(full)emptyMap() else {
            val phys=hold(PhysicsMaterialResource())
            fun proxy(parent:Entity,w:Float,h:Float,d:Float):Entity{
                val e=node(parent)
                val shape=hold(ShapeResource.createBox(Vector3(w,h,d)))
                e.components.set(InteractableComponent())
                e.components.set(CollisionComponent(collisionShape=listOf(shape),physicsMaterial=phys))
                return e
            }
            mapOf(
                Handle.MOVE to proxy(signs,9.2f,3.55f,1f),
                Handle.ROLL to proxy(signs,2.68f,3f,1.1f),
                Handle.DEPTH to proxy(signs,2.68f,3f,1.1f),
                Handle.VIEW to proxy(world,49.4f,28.4f,.12f).apply { at(0.0,1.0,-17.5) }
            )
        }
        val texture=hold(TextureResource.create(shapes.atlas.bitmap,TextureCreateOption().apply{
            colorSpace=TextureColorSpace.SRGB
            mipmapMode=TextureMipmapMode.NONE
        }))
        val sampler=MaterialTextureSampler().apply{
            sWrapMode=SamplerWrapMode.CLAMP_TO_EDGE
            tWrapMode=SamplerWrapMode.CLAMP_TO_EDGE
            magFilter=SamplerMagFilter.LINEAR
            minFilter=SamplerMinFilter.LINEAR
        }
        paint.setBaseColorTextureParameter(MaterialTextureParameter(texture,sampler,0))
        if(full){frame.at(0.0,1.4,-45.0)}else{
            frame.zoom(unit)
            frame.at(0.0,.024,0.0)
        }
        ready=true
        update()
        add(root)
        Log.i(TAG,"scene ready full=$full metre=$unit meshes=${shapes.count} existing=$previous coldMs=${SystemClock.elapsedRealtime()-before}")
    }

    fun present(value:Boolean){if(ready)frame.show(value)}

    fun anchor(eye:V,yaw:Double){
        val r=Math.toRadians(yaw)
        frame.at(eye.x-45*sin(r),eye.y,eye.z-45*cos(r))
        frame.turn(yaw)
    }
    fun update(){
        if(!ready)return
        val j=Trip.now
        val riding=j.phase==Phase.RIDE||j.phase==Phase.HOME
        val layout=last?.stop!=j.stop||last?.phase!=j.phase
        val moving=layout||j.pose!=last?.pose||held!=lastHeld
        val swapped=layout||(held==null)!=(lastHeld==null)
        val s=j.stop
        val t=Trip.clock
        val u=Trip.progress
        val advance=layout||u!=lastProgress
        if(full && !riding){
            if(moving)aligned=!j.made&&j.fit.accepted
            val label=when{
                Trip.paused->7
                j.phase==Phase.RUN->6
                j.phase==Phase.ARRIVED->if(s==Stop.LIGHT)4 else 3
                aligned->5
                else->mode.ordinal
            }
            if(plate!=label){
                if(plate>=0)plates[plate].show(false)
                plates[label].show(true)
                plate=label
            }
        }
        if(lastYaw!=Trip.yaw||layout){
            world.turn(if(riding)0.0 else Trip.yaw.toDouble(),pitch=if(full||riding)0.0 else 8.0)
            if(full){
                world.at(0.0,0.0,if(riding)4.4 else 0.0)
            }else{
                // Rotating a 52 x 34 m desk needs extra room inside the fixed depth of the window.
                val a=if(riding)0.0 else abs(Math.toRadians(Trip.yaw.toDouble()))
                val extent=22.0*cos(a)+27.0*sin(a)
                world.zoom(min(1.0,23.8/extent))
            }
            lastYaw=Trip.yaw
        }
        if(layout){
            val dusk=s==Stop.LIGHT||riding
            skies[0].show(!dusk);skies[1].show(dusk)
            surfaces[0].show(!dusk);surfaces[1].show(dusk)
            gaps.forEachIndexed{i,e->e.show(!riding&&i==s.ordinal)}
            iron.forEachIndexed{i,e->e.show(!riding&&i==s.ordinal&&j.made)}
            consist.show(!riding)
            landmarks.show(riding)
            cabin.show(riding)
            water.at(.0,.0,if(riding)-6.2 else 0.0)
            desk.show(!riding)
            signs.show(!j.made)
            rain.show(!riding&&s==Stop.RAIN)
            beam.show(!riding&&s==Stop.LIGHT&&j.made)
            if(!riding)scenery.at(0.0,0.0,0.0)
            if(riding){
                parts.forEach{it.show(false)}
                near.forEach{it.show(false)}
            }
        }
        if(!riding&&moving)place(j,swapped)
        if(riding&&advance)ride(if(j.phase==Phase.HOME)1.0 else u)
        if(!riding&&advance){
            val front=travel(s,when(j.phase){Phase.RUN->u;Phase.ARRIVED->1.0;else->0.0})
            if(s.curved&&j.made){
                if(layout)consist.at(0.0,0.0,0.0)
                train.forEachIndexed{i,e->
                    val car=carriage(front+coachOffset(i),true)
                    e.at(car.center.x,car.center.y,car.center.z)
                    e.turn(car.heading)
                }
            }else{
                if(layout)train.forEachIndexed{i,e->
                    e.at(coachOffset(i),0.0,0.0)
                    e.turn()
                }
                consist.at(front,0.0,0.0)
            }
        }
        if(t-lastSec>=(if(!riding&&(s==Stop.RAIN||s==Stop.LIGHT&&j.made)) .037 else .078)||layout){
            sails.at(.45*sin(t*.24),.046*sin(t*1.45),.31*cos(t*.71))
            gulls.at(3.6*sin(t*.12),.43*cos(t*.64),.0)
            wave1.at(1.05*sin(.67*t),-8.47+.03*cos(t*1.63),.26*sin(t*1.38))
            wave2.at(.86*cos(.7*t),-8.42+.02*sin(t*1.2),.4*cos(t*.88))
            if(!riding&&s==Stop.RAIN)rain.at(.16*sin(4*t),-(t*3.8%1.2),0.0)
            if(!riding&&s==Stop.LIGHT&&j.made){if(layout)beam.at(8.0,7.0,3.4);beam.turn(52*sin(1.67*t))}
            lastSec=t
        }
        last=j;lastProgress=u;lastHeld=held
    }
    private fun place(j:Journey,swap:Boolean) {
        val s=j.stop
        val f=j.fit
        val p=j.pose
        val c=if(j.made)s.target else f.center
        // During a physical grab show one near tool and two distant guide points.
        val grabbing=full&&!j.made&&held!=null
        if(swap){
            parts.forEachIndexed{i,e->e.show(i==s.ordinal&&!grabbing)}
            near.forEachIndexed{i,e->e.show(grabbing&&i==s.ordinal)}
        }
        if(grabbing){
            val hand=near[s.ordinal]
            if(swap)hand.zoom(s.hand/s.length)
            val q=requireNotNull(held)
            hand.turn(roll=q.roll)
            val offset=if(s==Stop.LIGHT)3.4*s.hand/s.length else 0.0
            hand.at(q.x,q.y,45-q.depth-offset)
        }else{
            val item=parts[s.ordinal]
            item.at(c.x,c.y,if(j.made)0.0 else .17)
            item.zoom(if(j.made)1.0 else f.span/s.length)
            item.turn(roll=if(j.made)s.degrees else p.roll)
        }
        if(!j.made){
            val z=when(s){
                Stop.PORT->3.1
                Stop.RAIN->3.55
                Stop.LIGHT->5.1
                else->1.45
            }*(f.span/s.length).coerceAtLeast(1.0)
            pins[0].update(s.a,f.a,f.errorA<=s.tolerance,z,full)
            pins[1].update(s.b,f.b,f.errorB<=s.tolerance,z,full)
            if(full)return
            val pick=grips.getValue(Handle.MOVE)
            pick.at(c.x,c.y,z+.26)
            pick.turn(roll=p.roll)
            pick.pose.setScaleVector(Vector3((f.span/9.2).toFloat(),1f,1f))
            grips.getValue(Handle.ROLL).at(f.a.x,f.a.y,z+1.15)
            grips.getValue(Handle.DEPTH).at(f.b.x,f.b.y,z+1.15)
        }
    }

    private fun ride(u:Double){
        // Opposite side of the line, seen from the fixed window. The ruler's reverse comes last.
        scenery.at(1.4*cos(u*PI),0.0,0.0)
        val shift=windowShift(u)
        val previous=windowShift(lastProgress)
        landmarks.at(shift,0.0,0.0)
        for(s in Stop.entries){
            val visible=abs(s.windowX+shift)<37
            val wasVisible=abs(s.windowX+previous)<37
            if(last?.phase!=Phase.RIDE||visible!=wasVisible)
                crossings[s.ordinal].show(visible)
        }
    }
    fun begin(e:Entity?){
        if(!ready||Trip.paused)return
        finger=grips.entries.firstOrNull{it.value==e}?.key
        if(Trip.now.made)finger=Handle.VIEW
        oldPose=Trip.now.pose
        Log.i(TAG,"grab=$finger")
    }
    fun drag(dx:Double,dy:Double,dz:Double){
        if(!ready||!dx.isFinite()||!dy.isFinite()||!dz.isFinite())return
        val p=Trip.now.pose
        when(finger){
            Handle.MOVE->{
                val scale=if(full)1.0 else unit
                val z=p.depth/45.0
                val f=p.push(-dz*100)
                Trip.move(f.copy(x=f.x+dx/scale*z,y=f.y+dy/scale*z))
            }
            Handle.ROLL->Trip.move(p.copy(roll=p.roll-dy*215))
            Handle.DEPTH->Trip.move(p.push(dy*85))
            Handle.VIEW->if(!full)Trip.yaw=(Trip.yaw+dx.toFloat()*101f).coerceIn(-47f,47f)
            null->return
        }
    }
    fun end(cancel:Boolean=false){
        val h=finger?:return
        finger=null
        lastDrag=SystemClock.uptimeMillis()
        if(h!=Handle.VIEW){
            if(cancel)oldPose?.let(Trip::move) else Trip.release()
        }
        Log.i(TAG,"drop=$h cancel=$cancel state=${Trip.now.encode()}")
    }
    fun tap(e:Entity?){
        if(!ready||finger!=null||SystemClock.uptimeMillis()-lastDrag<170)return
        val j=Trip.now
        if(j.phase==Phase.ARRIVED||j.phase==Phase.HOME)Trip.next()
        else if(!j.made&&e==grips[Handle.MOVE])Trip.release()
    }
    fun dispose(){
        ready=false
        for(e in entities.asReversed())runCatching{if(e.valid){e.removeFromParent();e.destroy()}}
            .onFailure { Log.w(TAG,"Entity cleanup",it) }
        for(r in resources.asReversed())runCatching{if(r.valid)r.close()}
            .onFailure { Log.w(TAG,"Resource cleanup",it) }
        resources.clear();entities.clear()
        if(acquired){acquired=false;shapes.release()}
    }
}
