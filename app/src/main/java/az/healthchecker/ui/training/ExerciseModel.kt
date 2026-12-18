package az.healthchecker.ui.training

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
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
            val light=0.72f-0.18f*mid.x-0.26f*mid.y+0.12f*mid.z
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
    val time=remember(motion){mutableFloatStateOf(0f)}
    val poses=motion.frames
    LaunchedEffect(motion,playing,slow) {
        if(!playing || poses.size==1)return@LaunchedEffect
        var last=withInfiniteAnimationFrameNanos { it }
        while(true) {
            val now=withInfiniteAnimationFrameNanos { it }
            if(now-last>=30_000_000L) {
                time.floatValue=(time.floatValue+(now-last).coerceAtMost(100_000_000L)/(if(slow)2.6e9f else 1.3e9f))%poses.size
                last=now
            }
        }
    }
    val bounds=remember(motion) {
        val all=poses.flatMap { groundedJoints(it).points.values }
        val xs=all.map { it.x }+motion.props.flatMap { if(it.type=="box")listOf(it.x0,it.x1) else listOf(it.x) }
        Triple((xs.min()+xs.max())/2,xs.max()-xs.min()+0.7f,-all.minOf { it.y }+0.56f)
    }
    val c=MaterialTheme.colorScheme
    val label=tr("Модель упражнения. Проведите вбок для поворота","Exercise model. Swipe horizontally to rotate")
    Column {
        Canvas(Modifier.fillMaxWidth().height(246.dp).background(c.surfaceContainer,rounded(20.dp))
            .testTag("model3d").semantics { contentDescription=label }
            .pointerInput(motion.id) { detectHorizontalDragGestures { change,dx -> change.consume();yaw+=dx*5f/size.width } }) {
            if(size.minDimension<=0f)return@Canvas
            val scale=min(size.width/bounds.second,size.height/bounds.third)
            val scene=Scene(yaw,bounds.first)
            fun at(p:V)=Offset(size.width/2+p.x*scale,size.height*0.5f+(p.y+bounds.third/2-0.28f)*scale)
            val i=time.floatValue.toInt()
            val fraction=time.floatValue-i
            val a=poses[i];val b=poses[(i+1)%poses.size]
            val pose=if(a.front!=b.front) a else blend(a,b,fraction*fraction*(3-2*fraction))
            val joints=groundedJoints(pose).points
            fun pt(key:String):V {
                val point=joints.getValue(key)
                val side=if(key.endsWith("n"))1f else -1f
                val depth=when {
                    pose.front || key.length!=2 -> 0f
                    key.first() in "sew" -> 0.177f*side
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
            val chest=hip+(neck-hip)*0.77f
            scene.tube(hip,chest,0.106f,0.155f,c.primary)
            scene.tube(chest,neck,0.155f,0.102f,c.primary)
            scene.ball(hip,0.12f,c.secondary)
            scene.tube(neck,head,0.06f,0.055f,c.secondary)
            scene.ball(head,Body.HEAD,c.secondary)
            for(side in listOf("n","f")) {
                val s=pt("s$side");val e=pt("e$side");val w=pt("w$side")
                val h=pt("h$side");val k=pt("k$side");val ankle=pt("a$side")
                scene.tube(neck,s,0.099f,0.073f,c.primary)
                scene.ball(s,0.074f,c.primary)
                scene.tube(s,e,0.065f,0.042f,c.primary)
                scene.ball(e,0.044f,c.secondary)
                scene.tube(e,w,0.047f,0.03f,c.secondary)
                scene.ball(w,0.043f,c.secondary)
                scene.tube(hip,h,0.1f,0.084f,c.secondary)
                scene.tube(h,k,0.085f,0.055f,c.secondary)
                scene.ball(k,0.056f,c.primary)
                scene.tube(k,ankle,0.059f,0.034f,c.secondary)
                val toe=if(pose.front)ankle+V(0f,0f,0.11f) else pt("t$side")
                scene.ball(ankle,0.04f,c.primary)
                scene.tube(ankle,toe,0.044f,0.036f,c.primary)
                scene.ball(toe,0.036f,c.primary)
                if(weights) {
                    val axis=if(pose.front)V(0.105f,0f,0f) else V(0f,0f,0.105f)
                    scene.tube(w-axis,w+axis,0.02f,0.02f,c.tertiary)
                    for(sign in listOf(-1f,1f))scene.ball(w+axis*sign,0.064f,c.tertiary)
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
                }
            }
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