package az.healthchecker.ui.training

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import az.healthchecker.catalog.*
import az.healthchecker.domain.tr
import az.healthchecker.ui.theme.rounded
import kotlin.math.*

private data class V(val x:Float,val y:Float,val z:Float) {
    operator fun plus(o:V)=V(x+o.x,y+o.y,z+o.z)
    operator fun minus(o:V)=V(x-o.x,y-o.y,z-o.z)
    operator fun times(k:Float)=V(x*k,y*k,z*k)
    fun cross(o:V)=V(y*o.z-z*o.y,z*o.x-x*o.z,x*o.y-y*o.x)
    fun unit()=this*(1f/sqrt(x*x+y*y+z*z).coerceAtLeast(0.00001f))
}

private data class Face(val points:List<V>,val base:Color) {
    val depth=points.sumOf { it.z.toDouble() }.toFloat()/points.size
}

/** Orthographic orbit around a rig built from the authored sagittal or frontal joint angles. */
private class Scene(yaw:Float,private val centre:Float) {
    private val co=cos(yaw)
    private val si=sin(yaw)
    val faces=ArrayList<Face>(480)
    fun view(p:V):V {
        val z=p.z*co-(p.x-centre)*si
        return V((p.x-centre)*co+p.z*si,p.y*0.99f+z*0.14f,z*0.99f-p.y*0.14f)
    }
    fun tube(a:V,b:V,r:Float,end:Float,color:Color) {
        val axis=(b-a).unit()
        val u=axis.cross(if(abs(axis.z)<0.9f)V(0f,0f,1f) else V(1f,0f,0f)).unit()
        val v=axis.cross(u)
        var last=u
        for(i in 1..12) {
            val angle=i*PI.toFloat()/6
            val normal=u*cos(angle)+v*sin(angle)
            val mid=(normal+last)*0.5f
            if(mid.z*co-mid.x*si < -0.08f) { last=normal;continue }
            val light=0.77f-0.16f*(mid.x*co+mid.z*si)-0.21f*mid.y+0.12f*(mid.z*co-mid.x*si)
            val shade=if(light<1)lerp(Color.Black,color,light.coerceAtLeast(0.25f)) else lerp(color,Color.White,light-1)
            faces+=Face(listOf(view(a+last*r),view(a+normal*r),view(b+normal*end),view(b+last*end)),shade)
            last=normal
        }
    }
    fun ball(p:V,r:Float,color:Color) {
        faces+=Face(listOf(view(p),V(r,0f,view(p).z)),color)
    }
    fun support(left:Float,right:Float,h:Float,color:Color) {
        val p=List(8){i->view(V(if(i and 1==0)left else right,if(i and 2==0)0f else -h,if(i and 4==0)-0.3f else 0.3f))}
        listOf(listOf(0,1,3,2),listOf(4,5,7,6),listOf(0,4,6,2),listOf(1,5,7,3),listOf(2,3,7,6)).forEachIndexed { i,ids ->
            faces+=Face(ids.map { p[it] },lerp(color,Color.White,i*0.09f))
        }
    }
}

@Composable internal fun ExerciseModel(motion:FigureMotion,weights:Boolean) {
    var yaw by rememberSaveable(motion.id){ mutableFloatStateOf(0.47f) }
    var playing by rememberSaveable(motion.id){ mutableStateOf(true) }
    var slow by rememberSaveable(motion.id){ mutableStateOf(false) }
    val time=rememberSaveable(motion.id){mutableFloatStateOf(0f)}
    val phase by remember(motion){derivedStateOf { time.floatValue.toInt() }}
    var hints by rememberSaveable(motion.id){mutableStateOf(true)}
    val poses=motion.frames
    LaunchedEffect(motion,playing,slow) {
        if(!playing || poses.size==1)return@LaunchedEffect
        var last=withInfiniteAnimationFrameNanos { it }
        while(true) {
            val now=withInfiniteAnimationFrameNanos { it }
            if(now-last>=30_000_000L) {
                time.floatValue=(time.floatValue+(now-last).coerceAtMost(100_000_000L)/(if(slow)3.6e9f else 1.8e9f))%poses.size
                last=now
            }
        }
    }
    val keys=remember(motion){poses.map { motion.guidedJoints(it) }}
    val bounds=remember(motion) {
        val all=keys.flatMap { it.values }
        val xs=all.map { it.x }+motion.props.flatMap { if(it.type=="box")listOf(it.x0,it.x1) else listOf(it.x) }
        Triple((xs.min()+xs.max())/2,xs.max()-xs.min()+0.7f,-all.minOf { it.y }+0.56f)
    }
    val cues=remember(motion,az.healthchecker.domain.Lang.en){poses.indices.map(motion::phaseCue)}
    val c=MaterialTheme.colorScheme
    val label=tr("Модель упражнения. Проведите вбок для поворота","Exercise model. Swipe horizontally to rotate")
    Column {
        Text(cues[phase],style=MaterialTheme.typography.titleMedium,color=c.primary,
            modifier=Modifier.padding(vertical=6.dp).testTag("phaseCue"))
        Canvas(Modifier.fillMaxWidth().height(278.dp).background(c.surfaceContainer,rounded(20.dp))
            .testTag("model3d").semantics { contentDescription=label }
            .pointerInput(motion.id) { detectHorizontalDragGestures { change,dx -> change.consume();yaw+=dx*5f/size.width } }) {
            if(size.minDimension<=0f)return@Canvas
            val scale=min(size.width/bounds.second,size.height/bounds.third)
            val scene=Scene(yaw,bounds.first)
            fun at(p:V)=Offset(size.width/2+p.x*scale,size.height*0.5f+(p.y+bounds.third/2-0.28f)*scale)
            val i=time.floatValue.toInt()
            val fraction=((time.floatValue-i-0.18f)/0.82f).coerceIn(0f,1f)
            val a=poses[i];val b=poses[(i+1)%poses.size]
            val pose=if(a.front!=b.front) a else blend(a,b,fraction*fraction*(3-2*fraction))
            val joints=motion.guidedJoints(pose)
            fun pt(key:String,map:Map<String,Pt> = joints):V {
                val point=map.getValue(key)
                val side=if(key.endsWith("n"))1f else -1f
                val depth=when {
                    pose.front || key.length!=2 -> 0f
                    key.first() in "sew" -> 0.194f*side
                    else -> 0.106f*side
                }
                return V(point.x,point.y,depth)
            }
            for(k in -4..4) {
                val p=k*0.24f
                drawLine(c.outlineVariant.copy(alpha=0.45f),at(scene.view(V(p,0f,-0.5f))),at(scene.view(V(p,0f,0.5f))),1f)
                if(abs(k)<=2) drawLine(c.outlineVariant.copy(alpha=0.45f),at(scene.view(V(-1f,0f,p))),at(scene.view(V(1f,0f,p))),1f)
            }
            motion.props.forEach { if(it.type=="box") scene.support(it.x0,it.x1,it.h,c.secondary) else scene.support(it.x-0.02f,it.x,1.88f,c.outlineVariant) }
            val hip=pt("hip");val neck=pt("neck");val head=pt("head")
            val skin=Color(0xFFE3AA83)
            val hair=Color(0xFF372538)
            val pants=if(c.surface.luminance()>0.45f)Color(0xFF27304B) else Color(0xFF717EA3)
            val top=if(c.surface.luminance()>0.45f)c.primary else lerp(c.primary,Color.Black,0.12f)
            val torso=neck-hip
            val waist=hip+torso*0.27f
            val chest=hip+torso*0.72f
            scene.tube(hip,waist,0.119f,0.093f,top)
            scene.tube(waist,chest,0.093f,0.15f,top)
            scene.tube(chest,neck,0.15f,0.101f,top)
            scene.ball(hip,0.113f,pants)
            scene.tube(neck,neck+(head-neck)*0.57f,0.057f,0.049f,skin)
            val up=(head-neck).unit()
            val facing=if(pose.front)V(0f,0f,1f) else V(-up.y,up.x,0f)
            scene.ball(head,0.101f,skin)
            scene.ball(head+up*0.035f-facing*0.019f,0.098f,hair)
            scene.ball(head+facing*0.097f-up*0.012f,0.017f,skin)
            for(side in listOf("n","f")) {
                val s=pt("s$side")-torso*0.08f;val e=pt("e$side");val w=pt("w$side")
                val h=pt("h$side");val k=pt("k$side");val ankle=pt("a$side")
                val shoulder=neck-torso*0.08f
                val upper=s+(e-s)*0.43f
                val thigh=h+(k-h)*0.48f
                val calf=k+(ankle-k)*0.35f
                val fore=e+(w-e)*0.32f
                scene.tube(shoulder,s,0.101f,0.069f,top)
                scene.ball(s,0.073f,top)
                scene.tube(s,upper,0.073f,0.061f,top)
                scene.tube(upper,e,0.058f,0.038f,skin)
                scene.ball(e,0.04f,skin)
                scene.tube(e,fore,0.039f,0.046f,skin)
                scene.tube(fore,w,0.046f,0.026f,skin)
                scene.ball(w,0.04f,skin)
                scene.tube(hip,h,0.111f,0.088f,pants)
                scene.ball(h,0.088f,pants)
                scene.tube(h,thigh,0.09f,0.079f,pants)
                scene.tube(thigh,k,0.073f,0.052f,skin)
                scene.ball(k,0.054f,skin)
                scene.tube(k,calf,0.051f,0.058f,skin)
                scene.tube(calf,ankle,0.058f,0.029f,skin)
                val toe=if(pose.front)ankle+V(0f,0f,0.13f) else pt("t$side")
                val heel=ankle+V(0f,-0.024f,0f)
                scene.ball(heel,0.045f,pants)
                scene.tube(heel,toe,0.044f,0.032f,pants)
                scene.ball(toe,0.033f,c.tertiary)
                if(weights) {
                    val axis=if(pose.front)V(0.12f,0f,0f) else V(0f,0f,0.12f)
                    scene.tube(w-axis,w+axis,0.019f,0.019f,pants)
                    for(sign in listOf(-1f,1f)) {
                        scene.tube(w+axis*(sign*0.7f),w+axis*sign,0.072f,0.072f,c.tertiary)
                        scene.ball(w+axis*sign,0.051f,c.tertiary)
                    }
                }
            }
            scene.faces.sortBy { it.depth }
            val path=Path()
            scene.faces.forEach { face ->
                val pts=face.points
                if(pts.size==2) {
                    val centre=at(pts.first());val r=pts.last().x*scale
                    drawCircle(Brush.radialGradient(listOf(lerp(face.base,Color.White,0.28f),face.base,lerp(face.base,Color.Black,0.3f)),
                        centre-Offset(r*0.3f,r*0.3f),r*1.4f),r,centre)
                } else {
                    path.reset()
                    pts.forEachIndexed { n,p -> val o=at(p);if(n==0)path.moveTo(o.x,o.y) else path.lineTo(o.x,o.y) }
                    path.close()
                    drawPath(path,face.base)
                    // Cover subpixel seams between adjacent facets.
                    drawPath(path,face.base,style=androidx.compose.ui.graphics.drawscope.Stroke(1.05f))
                }
            }
            if(hints && poses.size>1 && a.front==b.front) {
                val next=keys[(i+1)%keys.size]
                val candidates=when {
                    motion.id.contains("squat") || motion.id.contains("bridge") -> listOf("hip")
                    motion.id.contains("pushup") -> listOf("neck")
                    else -> listOf("wn","wf","an","af","hip","neck","kn","kf")
                }
                fun screen(key:String,map:Map<String,Pt>)=at(scene.view(pt(key,map)))
                val joint=candidates.maxBy { (screen(it,keys[i])-screen(it,next)).getDistance() }
                val start=screen(joint,keys[i]);val finish=screen(joint,next)
                val delta=finish-start
                if(delta.getDistance()>12.dp.toPx()) {
                    val unit=delta/delta.getDistance()
                    val normal=Offset(-unit.y,unit.x)
                    val shift=normal*min(0.24f*scale,32.dp.toPx())*(if(normal.x*(start.x-size.width/2)>0)1f else -1f)
                    fun safe(p:Offset)=Offset(p.x.coerceIn(0f,size.width),p.y.coerceIn(0f,size.height))
                    val origin=safe(start+shift);val tip=safe(finish+shift)
                    val length=min(10.dp.toPx(),delta.getDistance()*0.38f)
                    for(outline in listOf(true,false)){
                        val color=if(outline)c.surface else c.tertiary
                        val stroke=(if(outline)6.dp else 3.dp).toPx()
                        drawLine(color,origin,tip,stroke,StrokeCap.Round)
                        for(sign in listOf(-1f,1f))drawLine(color,tip,tip-unit*length+normal*(length*0.58f*sign),stroke,StrokeCap.Round)
                    }
                }
            }
        }
        if(poses.size>1) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            poses.indices.forEach { n ->
                FilterChip(selected=phase==n,onClick={playing=false;time.floatValue=n.toFloat()},
                    label={Text(if(n==0)tr("Старт","Start") else tr("Поза ","Pose ")+(n+1))},
                    modifier=Modifier.testTag("pose-$n"))
            }
            FilterChip(selected=hints,onClick={hints=!hints},label={Text(tr("Стрелка","Arrow"))})
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceEvenly) {
            TextButton(onClick={yaw-=PI.toFloat()/4}) { Text("↶ 45°") }
            if(poses.size>1) {
                TextButton(onClick={playing=!playing},modifier=Modifier.testTag("modelPause")) { Text(if(playing)tr("Пауза","Pause") else tr("Пуск","Play")) }
                TextButton(onClick={slow=!slow}) { Text(if(slow)"0.5×" else "1×") }
            }
            TextButton(onClick={yaw+=PI.toFloat()/4}) { Text("45° ↷") }
        }
    }
}