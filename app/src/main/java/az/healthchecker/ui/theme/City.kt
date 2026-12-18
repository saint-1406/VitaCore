package az.healthchecker.ui.theme

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import az.healthchecker.domain.*
import az.healthchecker.ui.dayMonth
import kotlin.math.*

val LocalCity=staticCompositionLocalOf<String?> { null }
val circuit:Boolean @Composable @ReadOnlyComposable get()=LocalCity.current==LAYOUT_CYBER
val CircuitShapes=Shapes(ArcadeCut(3.dp),ArcadeCut(5.dp),ArcadeCut(8.dp),ArcadeCut(12.dp),ArcadeCut(16.dp))
val CoastShapes=Shapes(RoundedCornerShape(10.dp),RoundedCornerShape(14.dp),RoundedCornerShape(20.dp),RoundedCornerShape(26.dp),RoundedCornerShape(32.dp))
fun coastType():Typography {
    val base=Typography()
    return base.copy(headlineSmall=base.headlineSmall.copy(fontWeight=FontWeight.Black,fontStyle=FontStyle.Italic),
        titleLarge=base.titleLarge.copy(fontWeight=FontWeight.ExtraBold,fontStyle=FontStyle.Italic),
        titleMedium=base.titleMedium.copy(fontWeight=FontWeight.Bold,fontFeatureSettings="tnum"))
}

// Hand-drawn 24-unit paths. Tab order is keyed by destination, not its position in the bar.
private val circuits=listOf(
    "M2 10 V5 L5 2 H10 M14 2 H22 V10 M22 14 V19 L19 22 H14 M10 22 H2 V14 M4 13 H8 L11 7 L14 17 L16 12 H20",
    "M4 3 H20 V18 L16 22 H4 Z M8 2 V6 M15 2 V6 M8 10 H16 M8 14 H14 M8 18 H11",
    "M2 7 H6 V17 H2 Z M18 7 H22 V17 H18 Z M6 5 H9 V19 H6 M18 5 H15 V19 H18 M9 12 H15",
    "M8 3 H16 L18 6 L16 13 H8 L6 6 Z M7 8 H17 M2 22 V18 L8 16 L12 20 L16 16 L22 18 V22",
    "M12 2 L22 12 L12 22 L2 12 Z M8 16 L11 10 L17 7 L14 13 Z M12 1 V5 M12 19 V23",
    "M2 17 H22 L19 21 H5 Z M4 14 L6 8 L10 6 H14 L18 8 L20 14 Z M12 6 V3 H15",
    "M12 2 L20 13 V17 L16 22 H8 L4 17 V13 Z M14 9 L9 14 H14 L11 18",
    "M3 6 L6 3 H21 V18 L18 21 H3 Z M7 10 L9 7 H15 L17 10 M12 13 L15 9")
private val coast=listOf(
    "M2 15 H22 M5 15 A7 7 0 0 1 19 15 M3 18 Q7 16 12 18 T21 18 M7 21 H17 M12 2 V4 M3 6 L5 8 M21 6 L19 8",
    "M12 7 Q7 3 2 5 V19 Q7 17 12 21 Q17 17 22 19 V5 Q17 3 12 7 V21 M5 9 L9 10 M15 10 L19 9",
    "M2 14 L10 22 M5 11 L13 19 M11 5 L19 13 M14 2 L22 10 M9 15 L15 9 M1 18 L6 23 M18 1 L23 6",
    "M6 9 A6 6 0 1 1 18 9 A6 6 0 1 1 6 9 M3 22 Q4 16 12 16 Q20 16 21 22 M6 8 H18 M8 9 Q9 12 11 9 M13 9 Q15 12 16 9",
    "M3 11 A9 9 0 1 1 21 11 Q21 16 12 23 Q3 16 3 11 M12 17 Q14 11 11 8 M5 10 Q8 5 11 8 Q14 4 18 10 M8 13 Q8 10 11 8 Q15 8 16 13",
    "M2 13 Q12 11 22 13 Q20 21 12 21 Q4 21 2 13 M12 11 Q10 3 3 3 Q3 9 12 11 M12 11 Q14 2 21 3 Q20 9 12 11",
    "M12 2 Q4 11 5 16 A7 7 0 0 0 19 16 Q20 11 12 2 M5 15 Q9 12 12 15 T19 15",
    "M3 9 Q3 3 9 3 H15 Q21 3 21 9 V16 Q21 21 16 21 H8 Q3 21 3 16 Z M7 10 Q12 4 17 10 M12 13 L10 9")

@Composable fun CityIcon(id:Int,tint:Color,cyber:Boolean=circuit) {
    val path=remember(id,cyber){PathParser().parsePathString((if(cyber)circuits else coast)[id]).toPath()}
    Canvas(Modifier.size(26.dp)) {
        scale(size.width/26f,pivot=Offset.Zero) {
            translate(1f,1f) {
                drawPath(path,tint.copy(alpha=0.13f),style=Stroke(4f))
                drawPath(path,tint,style=Stroke(1.75f,cap=if(cyber)StrokeCap.Square else StrokeCap.Round,join=StrokeJoin.Round))
            }
        }
    }
}

@Composable fun CityNav(tabs:List<Pair<Int,String>>,current:Int,tight:Boolean,open:(Int)->Unit) {
    val c=MaterialTheme.colorScheme
    val cyber=circuit
    val shape=if(cyber)ArcadeCut(12.dp) else RoundedCornerShape(28.dp)
    Surface(Modifier.navigationBarsPadding().padding(horizontal=if(cyber)6.dp else 12.dp,vertical=6.dp).testTag("cityNav"),
        shape=shape,color=c.surface.copy(alpha=0.98f),border=BorderStroke(1.dp,c.primary.copy(alpha=0.45f))) {
        Row(Modifier.padding(5.dp),verticalAlignment=Alignment.CenterVertically) {
            tabs.forEach { (id,label) ->
                val on=id==current
                Column(Modifier.weight(1f).clip(shape).background(if(on)c.primary else Color.Transparent)
                    .selectable(on,role=Role.Tab){open(id)}.semantics { contentDescription=label }
                    .testTag("cityTab-$id").heightIn(min=54.dp).padding(vertical=5.dp),
                    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                    CityIcon(id,if(on)c.onPrimary else c.onSurfaceVariant)
                    if(!tight || on) Text(label,fontSize=10.sp,lineHeight=14.sp,fontWeight=FontWeight.Bold,
                        color=if(on)c.onPrimary else c.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable fun CityBackdrop() {
    val cyber=circuit
    val c=MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(c.tertiary.copy(alpha=0.12f),Color.Transparent,c.primary.copy(alpha=0.14f))))
        if(cyber)for(i in 0..18){
            val x=i*size.width/18
            drawLine(c.tertiary.copy(alpha=0.065f),Offset(x,0f),Offset(x,size.height),1.dp.toPx())
            val y=i*size.height/18
            drawLine(c.tertiary.copy(alpha=0.065f),Offset(0f,y),Offset(size.width,y),1.dp.toPx())
        } else repeat(9) { i ->
            drawCircle(c.primary.copy(alpha=0.08f),size.width*(0.36f+i*0.055f),Offset(size.width,size.height*0.27f),style=Stroke(2.dp.toPx()))
        }
    }
}

private fun DrawScope.panorama(cyber:Boolean) {
    val w=size.width;val h=size.height
    val gold=Color(0xFFFFEA56);val teal=Color(0xFF54FFF1);val ink=Color(0xFF171332)
    drawRect(Brush.verticalGradient(if(cyber)listOf(Color(0xFF071326),Color(0xFF086277)) else
        listOf(Color(0xFF492987),Color(0xFFEB518A),Color(0xFFFFB66C),Color(0xFF2886AA))))
    val sun=Offset(w*0.73f,h*0.47f)
    val r=min(w*0.19f,h*0.37f)
    drawCircle(Brush.radialGradient(listOf((if(cyber)teal else gold).copy(alpha=0.65f),Color.Transparent),sun,r*1.9f),r*1.9f,sun)
    if(cyber) {
        drawCircle(teal,r,sun,style=Stroke(1.5.dp.toPx()))
        drawArc(gold,-110f,140f,false,sun-Offset(r,r)*1.12f,Size(r*2.24f,r*2.24f),style=Stroke(3.dp.toPx()))
        repeat(24) { i ->
            val angle=i*PI/12
            val dir=Offset(cos(angle).toFloat(),sin(angle).toFloat())
            drawLine(teal,sun+dir*r*0.84f,sun+dir*r*0.94f,1.dp.toPx())
        }
    } else {
        drawCircle(Brush.verticalGradient(listOf(Color(0xFFFFF6B5),Color(0xFFFF855C)),sun.y-r,sun.y+r),r,sun)
        repeat(5){i->val y=sun.y+r*i/6;drawLine(Color(0xFFFF8082),Offset(sun.x-r,y),Offset(sun.x+r,y),h*0.016f)}
    }
    repeat(26) { i ->
        val x=w*i/26;val y=h*(if(cyber)0.32f+(i*19%13)*0.039f else 0.61f+(i*7%9)*0.018f)
        val width=w/25
        drawRect(if(cyber)Color(0xFF081B2E) else ink,Offset(x,y),Size(width,h-y))
        if(cyber) {
            drawLine(if(i%3==0)gold else teal,Offset(x,y),Offset(x,y+h*0.14f),1.4.dp.toPx())
            if(i%3==0)drawLine(teal,Offset(x+width/2,y),Offset(x+width/2,y-h*0.14f),1.dp.toPx())
            repeat(4){j->drawLine(teal.copy(alpha=0.6f),Offset(x+width*0.3f,y+h*(0.05f+j*0.06f)),Offset(x+width*0.78f,y+h*(0.05f+j*0.06f)),1.dp.toPx())}
        }
    }
    if(!cyber) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF58ECE5),ink),h*0.79f,h),Offset(0f,h*0.79f),Size(w,h*0.21f))
        repeat(13){i->val x=w*(0.67f+i*11%7*0.014f);val y=h*(0.8f+i*0.014f)
            drawLine(gold.copy(alpha=0.73f),Offset(x,y),Offset(x+w*0.06f,y),1.dp.toPx())}
        for(i in 0..1) {
            val top=Offset(w*(0.84f+i*0.12f),h*(0.22f+i*0.19f))
            drawPath(Path().apply { moveTo(top.x,top.y);quadraticTo(top.x-0.05f*w,h*0.64f,top.x+0.04f*w,h) },ink,style=Stroke(h*0.036f))
            for(j in -3..3) {
                val x=top.x+j*r*0.24f;val y=top.y+r*(abs(j)*0.26f-0.22f)
                drawPath(Path().apply { moveTo(top.x,top.y);quadraticTo(x,top.y-r*0.55f,x,y);quadraticTo(x,top.y-r*0.29f,top.x,top.y) },ink)
            }
        }
    }
    drawRect(Brush.horizontalGradient(listOf(Color(0xFF090F23),Color(0xC0090F23),Color.Transparent),0f,w*0.76f))
}

@Composable fun CitySketch(id:String,modifier:Modifier) {
    val cyber=id==LAYOUT_CYBER
    Box(modifier.clip(if(cyber)ArcadeCut(8.dp) else RoundedCornerShape(16.dp))) {
        Canvas(Modifier.matchParentSize()){panorama(cyber)}
        Row(Modifier.align(Alignment.BottomStart).padding(6.dp)) {
            CityIcon(0,Color.White,cyber);CityIcon(2,Color.White,cyber)
        }
    }
}

@Composable fun CityHeader(day:DayState) {
    val cyber=circuit
    Box(Modifier.fillMaxWidth().clip(rounded(22.dp)).testTag("cityHeader")) {
        Canvas(Modifier.matchParentSize()){panorama(cyber)}
        Column(Modifier.fillMaxWidth(0.62f).padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text(if(cyber)"VITA // CORE" else "VitaCore",fontWeight=FontWeight.Black,fontSize=19.sp,
                fontStyle=if(cyber)FontStyle.Normal else FontStyle.Italic,fontFamily=if(cyber)FontFamily.Monospace else FontFamily.SansSerif,
                color=if(cyber)Color(0xFFFFEA56) else Color(0xFFFFDFBD))
            Text(dayMonth(day.date,true),color=Color.White,style=MaterialTheme.typography.labelLarge)
            Text(count(day.entries.size,"запись","записи","записей","entry","entries"),color=Color(0xFF9CFFF4),style=MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable fun CityMeter(value:Float) {
    val cyber=circuit;val c=MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxWidth().height(9.dp)) {
        val radius=CornerRadius(if(cyber)0f else size.height/2)
        drawRoundRect(c.surfaceContainerHighest,cornerRadius=radius)
        drawRoundRect(Brush.horizontalGradient(listOf(c.primary,c.tertiary)),size=Size(size.width*value.coerceIn(0f,1f),size.height),cornerRadius=radius)
        if(cyber)repeat(29){i->val x=size.width*(i+1)/30;drawLine(c.surface,Offset(x,0f),Offset(x-3.dp.toPx(),size.height),2.dp.toPx())}
    }
}