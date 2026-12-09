package az.healthchecker.ui.theme
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.outlined.Close
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** True while the anime ("Сакура") theme is on screen; icons, cards, the tab bar and the overview read it. */
val LocalAnime = staticCompositionLocalOf { false }
/** Shorthand for [LocalAnime] inside composables. */
val anime:Boolean @Composable @ReadOnlyComposable get() = LocalAnime.current

/** Rounder corners everywhere: soft, sticker-like cards and buttons. */
val AnimeShapes = Shapes(extraSmall=RoundedCornerShape(8.dp),small=RoundedCornerShape(14.dp),medium=RoundedCornerShape(20.dp),large=RoundedCornerShape(26.dp),extraLarge=RoundedCornerShape(32.dp))

/** The dark "manga ink" of outlines, eyes and mouths. Icons keep it in dark mode too, like stickers. */
val AnimeInk = Color(0xFF2A2238)
/** Cheek blush and petals. */
val AnimeBlush = Color(0xFFFF8FAE)
private val Rice = Color(0xFFFFFDFE)

/** The light scheme is on (the anime theme follows the light/dark mode). */
@Composable @ReadOnlyComposable private fun lightPage():Boolean = MaterialTheme.colorScheme.background.luminance()>0.4f
/** Lines around cards: ink by day, a soft pink line on the night sky where black ink would vanish. */
val animeLine:Color @Composable @ReadOnlyComposable get() = if(lightPage())AnimeInk else MaterialTheme.colorScheme.primary.copy(alpha=0.55f)

/**
 * A manga panel: a hard shadow offset to the bottom right (pink by day, deep ink at night) drawn behind whatever comes
 * next in the chain. Put it before the card's own border and background.
 */
@Composable fun Modifier.animePanel(radius:Dp=20.dp):Modifier {
    val shadow=if(lightPage())MaterialTheme.colorScheme.primary.copy(alpha=0.22f) else Color.Black.copy(alpha=0.5f)
    return this.drawBehind{ drawRoundRect(shadow,Offset(3.dp.toPx(),4.dp.toPx()),size,CornerRadius(radius.toPx())) }
}

// ── Sticker icons ───────────────────────────────────────────────────────────────────────────────────────────────
/** How a layer of a [Glyph] is painted. */
/** LINE follows the outline colour (light on the night sky); FACE is a line drawn on the body, always in ink. */
enum class GlyphPaint { BODY, ACCENT, PETAL, PAPER, LINE, FACE, INK, BLUSH, SHINE }
class GlyphLayer(val d:String,val paint:GlyphPaint)
/**
 * An anime sticker icon on a 24 dp grid: a pastel body (the tint lightened) with a dark ink outline, often a face —
 * dot eyes with a highlight, blush and a small mouth. Painted in its own colours, so Icon's tint is not used.
 */
class Glyph(val name:String,val layers:List<GlyphLayer>) {
    fun vector(tint:Color,outline:Color=AnimeInk):ImageVector {
        val body=lerp(tint,Color.White,0.58f)
        val b=ImageVector.Builder(name,24.dp,24.dp,24f,24f)
        layers.forEach{l->
            val nodes=PathParser().parsePathString(l.d).toNodes()
            val line=outline
            fun filled(fill:Color,outline:Boolean,width:Float=1.5f)=b.addPath(nodes,fill=SolidColor(fill),stroke=if(outline)SolidColor(line) else null,strokeLineWidth=width,strokeLineCap=StrokeCap.Round,strokeLineJoin=StrokeJoin.Round)
            when(l.paint){
                GlyphPaint.BODY->filled(body,true)
                GlyphPaint.ACCENT->filled(tint,true,1.2f)
                GlyphPaint.PETAL->filled(AnimeBlush,true,1.1f)
                GlyphPaint.PAPER->filled(Rice,true,1.2f)
                GlyphPaint.INK->filled(AnimeInk,false)
                GlyphPaint.BLUSH->filled(AnimeBlush.copy(alpha=0.85f),false)
                GlyphPaint.SHINE->filled(Color.White,false)
                GlyphPaint.FACE->b.addPath(nodes,fill=null,stroke=SolidColor(AnimeInk),strokeLineWidth=1.3f,strokeLineCap=StrokeCap.Round,strokeLineJoin=StrokeJoin.Round)
                GlyphPaint.LINE->b.addPath(nodes,fill=null,stroke=SolidColor(line),strokeLineWidth=1.4f,strokeLineCap=StrokeCap.Round,strokeLineJoin=StrokeJoin.Round)
            }
        }
        return b.build()
    }
}

private fun f(v:Float)=String.format(Locale.US,"%.2f",v)
private fun circle(cx:Float,cy:Float,r:Float)="M${f(cx-r)} ${f(cy)}A${f(r)} ${f(r)} 0 1 0 ${f(cx+r)} ${f(cy)}A${f(r)} ${f(r)} 0 1 0 ${f(cx-r)} ${f(cy)}Z"
private fun oval(cx:Float,cy:Float,rx:Float,ry:Float)="M${f(cx-rx)} ${f(cy)}A${f(rx)} ${f(ry)} 0 1 0 ${f(cx+rx)} ${f(cy)}A${f(rx)} ${f(ry)} 0 1 0 ${f(cx-rx)} ${f(cy)}Z"
/** A four-pointed anime sparkle. */
internal fun sparklePath(x:Float,y:Float,r:Float):String {
    val k=r*0.2f
    return "M${f(x)} ${f(y-r)}Q${f(x+k)} ${f(y-k)} ${f(x+r)} ${f(y)}Q${f(x+k)} ${f(y+k)} ${f(x)} ${f(y+r)}Q${f(x-k)} ${f(y+k)} ${f(x-r)} ${f(y)}Q${f(x-k)} ${f(y-k)} ${f(x)} ${f(y-r)}Z"
}
/** A five-petal sakura flower, each petal with the notch at its tip. */
internal fun sakuraPath(cx:Float,cy:Float,r:Float):String = buildString {
    // One petal pointing up, in its own coordinates, then turned five times.
    val petal=listOf(0f to 0f,-0.55f to -0.42f,-0.3f to -1f,0f to -0.8f,0.3f to -1f,0.55f to -0.42f)
    for(k in 0 until 5){
        val a=(2*PI*k/5).toFloat();val ca=cos(a);val sa=sin(a)
        fun p(i:Int):String{val(x,y)=petal[i];return "${f(cx+(x*ca-y*sa)*r)} ${f(cy+(x*sa+y*ca)*r)}"}
        append("M${p(0)}Q${p(1)} ${p(2)}L${p(3)}L${p(4)}Q${p(5)} ${p(0)}Z")
    }
}
private fun g(name:String,vararg layers:Pair<GlyphPaint,String>)=Glyph(name,layers.map{GlyphLayer(it.second,it.first)})
private fun face(lx:Float,rx:Float,y:Float,eye:Float=0.9f,mouth:String?,blushDy:Float=1.8f,blushDx:Float=1.6f):Array<Pair<GlyphPaint,String>> = buildList {
    add(GlyphPaint.INK to circle(lx,y,eye));add(GlyphPaint.INK to circle(rx,y,eye))
    add(GlyphPaint.SHINE to circle(lx+eye*0.35f,y-eye*0.35f,eye*0.38f));add(GlyphPaint.SHINE to circle(rx+eye*0.35f,y-eye*0.35f,eye*0.38f))
    add(GlyphPaint.BLUSH to oval(lx-blushDx,y+blushDy,1f,0.6f));add(GlyphPaint.BLUSH to oval(rx+blushDx,y+blushDy,1f,0.6f))
    mouth?.let{add(GlyphPaint.FACE to it)}
}.toTypedArray()

object AnimeIcons {
    /** A smiling house. */
    val Home=g("AnimeHome",GlyphPaint.BODY to "M5 10.6L12 4.6L19 10.6V18.8A1.7 1.7 0 0 1 17.3 20.5H6.7A1.7 1.7 0 0 1 5 18.8Z",
        GlyphPaint.LINE to "M3.2 11.6L12 4L20.8 11.6",*face(9.6f,14.4f,14.1f,mouth="M11.1 15.9Q12 16.9 12.9 15.9"))
    /** A ring-bound notebook with a sakura on the cover (the diary). */
    val Diary=g("AnimeDiary",GlyphPaint.BODY to "M6.5 3.5H17.3A1.7 1.7 0 0 1 19 5.2V18.8A1.7 1.7 0 0 1 17.3 20.5H6.5Z",
        GlyphPaint.LINE to "M6.5 3.5V20.5",GlyphPaint.LINE to "M4.6 7.2H6.5",GlyphPaint.LINE to "M4.6 12H6.5",GlyphPaint.LINE to "M4.6 16.8H6.5",
        GlyphPaint.PETAL to sakuraPath(12.9f,11.6f,3.6f),GlyphPaint.INK to circle(12.9f,11.6f,0.7f))
    /** A dumbbell with a sparkle above it. */
    val Workouts=g("AnimeWorkouts",
        GlyphPaint.LINE to "M8.4 12.5H15.6",GlyphPaint.LINE to "M4.4 10.7H2.9V14.3H4.4",GlyphPaint.LINE to "M19.6 10.7H21.1V14.3H19.6",
        GlyphPaint.BODY to "M6 7.5H6.8A1.6 1.6 0 0 1 8.4 9.1V15.9A1.6 1.6 0 0 1 6.8 17.5H6A1.6 1.6 0 0 1 4.4 15.9V9.1A1.6 1.6 0 0 1 6 7.5Z",
        GlyphPaint.BODY to "M17.2 7.5H18A1.6 1.6 0 0 1 19.6 9.1V15.9A1.6 1.6 0 0 1 18 17.5H17.2A1.6 1.6 0 0 1 15.6 15.9V9.1A1.6 1.6 0 0 1 17.2 7.5Z",
        GlyphPaint.ACCENT to sparklePath(12f,5.6f,2.6f))
    /** A round compass with a star needle (findings). */
    val Explore=g("AnimeExplore",GlyphPaint.BODY to circle(12f,12f,8.4f),
        GlyphPaint.ACCENT to "M12 5.4L13.5 10.5L18.6 12L13.5 13.5L12 18.6L10.5 13.5L5.4 12L10.5 10.5Z",GlyphPaint.SHINE to circle(12f,12f,1.1f))
    /** A cat-eared head with sparkling eyes (profile). */
    val Profile=g("AnimeProfile",GlyphPaint.BODY to "M5.2 11.2L5.8 4.6L10 7.6Q12 7 14 7.6L18.2 4.6L18.8 11.2Q19.6 20.4 12 20.4Q4.4 20.4 5.2 11.2Z",
        GlyphPaint.BLUSH to "M6.8 7.4L7.1 9.6L8.6 8.4Z",GlyphPaint.BLUSH to "M17.2 7.4L16.9 9.6L15.4 8.4Z",
        *face(9.3f,14.7f,13.4f,eye=1.05f,mouth="M10.8 15.7Q11.4 16.5 12 15.7Q12.6 16.5 13.2 15.7"))
    /** A rice ball with a nori strip and a face (food). */
    val Nutrition=g("AnimeNutrition",GlyphPaint.BODY to "M12 3.8C13 3.8 13.6 4.4 14.2 5.4L19.7 15.2C20.8 17.3 19.5 19.9 17.1 19.9H6.9C4.5 19.9 3.2 17.3 4.3 15.2L9.8 5.4C10.4 4.4 11 3.8 12 3.8Z",
        GlyphPaint.INK to "M9.2 15.4H14.8V19.9H9.2Z",*face(10.2f,13.8f,11.7f,eye=0.8f,mouth="M11.4 13Q12 13.6 12.6 13",blushDy=1.5f,blushDx=1.4f))
    /** A water drop with a face. */
    val Water=g("AnimeWater",GlyphPaint.BODY to "M12 3.4C9.2 7 6.4 10.2 6.4 14A5.6 5.6 0 0 0 17.6 14C17.6 10.2 14.8 7 12 3.4Z",
        GlyphPaint.SHINE to oval(9.2f,11f,0.7f,1.3f),*face(10.2f,13.8f,14.4f,eye=0.8f,mouth="M11.4 16.1Q12 16.7 12.6 16.1",blushDy=1.5f,blushDx=1.3f))
    /** A shopping bag with handles and a happy face. */
    val Shopping=g("AnimeShopping",GlyphPaint.LINE to "M9 8.2V6.6A3 3 0 0 1 15 6.6V8.2",
        GlyphPaint.BODY to "M5.6 8.2H18.4L17.5 19.2A1.6 1.6 0 0 1 15.9 20.6H8.1A1.6 1.6 0 0 1 6.5 19.2Z",
        GlyphPaint.SHINE to oval(8.2f,11f,0.6f,1.2f),*face(9.8f,14.2f,13.6f,eye=0.8f,mouth="M11.4 15.9Q12 16.5 12.6 15.9",blushDy=1.5f,blushDx=1.3f))
    /** A bathroom scale with a dial and a face. */
    val Weight=g("AnimeWeight",GlyphPaint.BODY to "M7 4H17A3 3 0 0 1 20 7V17A3 3 0 0 1 17 20H7A3 3 0 0 1 4 17V7A3 3 0 0 1 7 4Z",
        GlyphPaint.PAPER to "M8 10.6A4 4 0 0 1 16 10.6Z",GlyphPaint.FACE to "M12 10.6L13.7 8.3",
        *face(9.6f,14.4f,14.4f,eye=0.8f,mouth="M11.4 16.4Q12 17 12.6 16.4",blushDy=1.4f,blushDx=1.4f))
    /** A sneaker with a white sole and a sparkle. */
    val Steps=g("AnimeSteps",
        GlyphPaint.BODY to "M3.6 15.4V10C3.6 9.3 4.3 8.9 4.9 9.2L7.4 10.4C8 10.7 8.7 10.5 9 9.9L9.7 8.4C10 7.8 10.7 7.6 11.3 8L15.3 10.7C16.1 11.2 17 11.5 17.9 11.6L19.4 11.8C20.6 12 21.4 13 21.4 14.2V15.4Z",
        GlyphPaint.PAPER to "M3.6 15.4H21.4V16.4A1.6 1.6 0 0 1 19.8 18H5.2A1.6 1.6 0 0 1 3.6 16.4Z",
        GlyphPaint.FACE to "M11.6 10.4L12.8 9.4",GlyphPaint.FACE to "M13.6 11.7L14.8 10.7",GlyphPaint.ACCENT to sparklePath(5.6f,5f,2.2f))
    /** A heart with a face. */
    val Heart=g("AnimeHeart",GlyphPaint.BODY to "M12 19.6L4.9 12.6C3 10.7 3 7.7 4.9 5.9C6.7 4.2 9.6 4.3 11.3 6.1L12 6.8L12.7 6.1C14.4 4.3 17.3 4.2 19.1 5.9C21 7.7 21 10.7 19.1 12.6Z",
        GlyphPaint.SHINE to oval(6.9f,8.2f,0.8f,1.2f),*face(9.5f,14.5f,10.7f,eye=0.85f,mouth="M11.3 12.6Q12 13.3 12.7 12.6",blushDy=1.6f,blushDx=1.5f))
    /** A sleeping crescent moon with a "z z". */
    val Sleep=g("AnimeSleep",GlyphPaint.BODY to "M7.83 6.09A7.6 7.6 0 1 0 17.91 16.17A7.2 7.2 0 0 1 7.83 6.09Z",
        GlyphPaint.FACE to "M5.9 14.2Q6.9 15.1 7.9 14.2",GlyphPaint.BLUSH to oval(7.3f,16.6f,1f,0.6f),
        GlyphPaint.LINE to "M14.8 3.6H17.8L14.8 6.6H17.8",GlyphPaint.LINE to "M19.3 8.4H20.9L19.3 10H20.9")
    /** A sakura flower. */
    val Sakura=g("AnimeSakura",GlyphPaint.PETAL to sakuraPath(12f,12f,8.6f),GlyphPaint.INK to circle(12f,12f,1.4f))
    /** A sparkle. */
    val Sparkle=g("AnimeSparkle",GlyphPaint.ACCENT to sparklePath(12f,12f,8.5f))
}

/** The sticker icon of a bottom tab. */
fun animeTabGlyph(id:Int):Glyph = when(id){0->AnimeIcons.Home;1->AnimeIcons.Diary;2->AnimeIcons.Workouts;4->AnimeIcons.Explore;5->AnimeIcons.Shopping;else->AnimeIcons.Profile}

/** An anime sticker icon painted in [tint]'s pastel with ink lines; [size] is the 24-unit grid's size. */
@Composable fun AnimeIcon(glyph:Glyph,description:String?,tint:Color=MaterialTheme.colorScheme.primary,size:Dp=24.dp,modifier:Modifier=Modifier) {
    // On the night sky the outline turns light, like the white edge of a die-cut sticker; faces stay in ink.
    val outline=if(lightPage())AnimeInk else Color(0xFFF6EEF5)
    val vector=remember(glyph,tint,outline){glyph.vector(tint,outline)}
    Icon(vector,description,modifier.size(size),tint=Color.Unspecified)
}

/** The tint an inactive tab's sticker gets: a greyed lilac, so the open tab's pink stands out. */
val animeIdle:Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.outline

// ── Backdrop ────────────────────────────────────────────────────────────────────────────────────────────────────
private class Petal(val x:Float,val y:Float,val speed:Int,val size:Float,val sway:Int,val phase:Float,val spin:Int)

/**
 * The anime sky behind every screen: a pink-to-blue wash, manga halftone dots in two corners and, with decorations on,
 * sakura petals drifting down (they stand still when the system turns animations off).
 */
@Composable fun SakuraSky(petals:Boolean,modifier:Modifier=Modifier) {
    val c=MaterialTheme.colorScheme;val light=lightPage()
    val top=WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topPx=with(LocalDensity.current){top.toPx()}
    val still=reducedMotion()
    val t=if(petals&&!still){
        val motion=rememberInfiniteTransition("sakura")
        motion.animateFloat(0f,1f,infiniteRepeatable(tween(26000,easing=LinearEasing)),"petals").value
    } else 0.35f
    val drift=remember{List(16){i->val r=Random(i*6151+29);Petal(r.nextFloat(),r.nextFloat(),1+r.nextInt(2),7f+r.nextFloat()*6f,1+r.nextInt(2),r.nextFloat()*6.28f,if(r.nextBoolean())1 else -1)}}
    val petal=if(light)Color(0xFFF59BBD) else Color(0xFFFF8FB8)
    Canvas(modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(0f to c.primaryContainer.copy(alpha=if(light)0.55f else 0.35f),0.45f to Color.Transparent,1f to c.secondaryContainer.copy(alpha=if(light)0.45f else 0.3f)))
        halftone(Offset(size.width,topPx),c.primary.copy(alpha=if(light)0.13f else 0.16f),-1f)
        halftone(Offset(0f,size.height),c.secondary.copy(alpha=if(light)0.12f else 0.14f),1f)
        if(petals)drift.forEach{p->
            val y=((p.y+t*p.speed)%1f)*(size.height+40.dp.toPx())-20.dp.toPx()
            val x=(p.x+0.04f*sin(2*PI.toFloat()*t*p.sway*3+p.phase))*size.width
            val s=p.size.dp.toPx()
            withTransform({translate(x,y);rotate(p.phase*57f+p.spin*t*720f,Offset.Zero)}){
                drawPath(petalShape(s),petal.copy(alpha=if(light)0.6f else 0.42f))
            }
        }
    }
}
/** A quarter of manga screentone dots shrinking away from [corner]: [dir] −1 spreads left and down, 1 right and up. */
private fun DrawScope.halftone(corner:Offset,color:Color,dir:Float) {
    val step=13.dp.toPx();val n=9
    for(i in 0 until n)for(j in 0 until n){
        val d=hypot(i.toFloat(),j.toFloat())/n
        if(d>=1f)continue
        val x=corner.x+dir*(i+0.5f)*step;val y=corner.y-dir*(j+0.5f)*step
        drawCircle(color,step*0.36f*(1-d),Offset(x,y))
    }
}
/** One falling petal with a notch at its wide end. */
private fun petalShape(s:Float):Path = Path().apply {
    moveTo(0f,s*0.5f)
    cubicTo(-s*0.55f,s*0.1f,-s*0.42f,-s*0.45f,-s*0.12f,-s*0.5f);lineTo(0f,-s*0.34f);lineTo(s*0.12f,-s*0.5f)
    cubicTo(s*0.42f,-s*0.45f,s*0.55f,s*0.1f,0f,s*0.5f);close()
}

// ── Overview pieces ─────────────────────────────────────────────────────────────────────────────────────────────
/**
 * The overview's title in pop-manga lettering: pink letters with a white and an ink outline, tilted a little, with a
 * sparkle. The letters stay plain text for TalkBack.
 */
@Composable fun AnimeTitle(text:String,modifier:Modifier=Modifier) {
    val c=MaterialTheme.colorScheme
    val style=MaterialTheme.typography.displaySmall.copy(fontWeight=FontWeight.Black,letterSpacing=0.5.sp)
    Row(modifier.semantics{heading()}.testTag("animeTitle"),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        Box(Modifier.rotate(-3f)) {
            Text(text,style=style.copy(color=AnimeInk,drawStyle=Stroke(width=with(LocalDensity.current){7.dp.toPx()},join=StrokeJoin.Round)))
            Text(text,style=style.copy(color=Color.White,drawStyle=Stroke(width=with(LocalDensity.current){4.5.dp.toPx()},join=StrokeJoin.Round)))
            Text(text,style=style.copy(brush=Brush.verticalGradient(listOf(c.primary,lerp(c.primary,c.tertiary,0.55f)))))
        }
        Column(verticalArrangement=Arrangement.spacedBy(2.dp)){
            AnimeIcon(AnimeIcons.Sparkle,null,tint=Color(0xFFFFD45C),size=22.dp)
            AnimeIcon(AnimeIcons.Sakura,null,size=16.dp,modifier=Modifier.padding(start=10.dp))
        }
    }
}

/** How the mascot looks: [happy] closes its eyes into smiles. */
@Composable fun Mascot(happy:Boolean,modifier:Modifier=Modifier) {
    val still=reducedMotion()
    val bob=if(still)0f else rememberInfiniteTransition("mascot").animateFloat(0f,1f,infiniteRepeatable(tween(1600,easing=FastOutSlowInEasing),RepeatMode.Reverse),"bob").value
    Canvas(modifier.size(68.dp).testTag("animeMascot")) {
        val w=size.width;val h=size.height;val dy=-3.dp.toPx()*bob
        val line=Stroke(2.dp.toPx(),join=StrokeJoin.Round,cap=StrokeCap.Round)
        translate(0f,dy) {
            // Ears behind the head, pink inside.
            for(side in listOf(-1f,1f)){
                val ear=Path().apply{moveTo(w/2+side*w*0.34f,h*0.44f);lineTo(w/2+side*w*0.3f,h*0.12f);lineTo(w/2+side*w*0.08f,h*0.32f);close()}
                drawPath(ear,Rice);drawPath(ear,AnimeInk,style=line)
                drawPath(Path().apply{moveTo(w/2+side*w*0.3f,h*0.38f);lineTo(w/2+side*w*0.28f,h*0.2f);lineTo(w/2+side*w*0.16f,h*0.32f);close()},AnimeBlush)
            }
            // A round mochi body.
            val body=Path().apply{addOval(androidx.compose.ui.geometry.Rect(w*0.12f,h*0.26f,w*0.88f,h*0.94f))}
            drawPath(body,Rice);drawPath(body,AnimeInk,style=line)
            val ey=h*0.58f;val ex=w*0.15f
            if(happy)for(side in listOf(-1f,1f)){
                drawPath(Path().apply{moveTo(w/2+side*ex-w*0.06f,ey+h*0.02f);quadraticTo(w/2+side*ex,ey-h*0.07f,w/2+side*ex+w*0.06f,ey+h*0.02f)},AnimeInk,style=line)
            } else for(side in listOf(-1f,1f)){
                drawOval(AnimeInk,Offset(w/2+side*ex-w*0.045f,ey-h*0.07f),Size(w*0.09f,h*0.12f))
                drawCircle(Color.White,w*0.022f,Offset(w/2+side*ex+w*0.012f,ey-h*0.035f))
            }
            for(side in listOf(-1f,1f))drawOval(AnimeBlush.copy(alpha=0.8f),Offset(w/2+side*w*0.27f-w*0.07f,h*0.68f),Size(w*0.14f,h*0.07f))
            // A small "ω" mouth.
            drawPath(Path().apply{moveTo(w*0.44f,h*0.69f);quadraticTo(w*0.47f,h*0.74f,w*0.5f,h*0.69f);quadraticTo(w*0.53f,h*0.74f,w*0.56f,h*0.69f)},AnimeInk,style=Stroke(1.6.dp.toPx(),cap=StrokeCap.Round))
            // A sakura behind one ear.
            val fc=Offset(w*0.77f,h*0.2f);val fr=w*0.11f
            for(k in 0 until 5){val a=(2*PI*k/5-PI/2).toFloat();drawCircle(AnimeBlush,fr*0.48f,Offset(fc.x+cos(a)*fr*0.55f,fc.y+sin(a)*fr*0.55f))}
            drawCircle(Color(0xFFFFD45C),fr*0.3f,fc)
        }
    }
}

/** The mascot and its speech bubble with [message]; the bubble is a white panel with an ink tail pointing at it. */
@Composable fun MascotBubble(message:String,happy:Boolean,modifier:Modifier=Modifier) {
    val c=MaterialTheme.colorScheme;val line=animeLine
    Row(modifier.fillMaxWidth().testTag("mascotBubble"),verticalAlignment=Alignment.CenterVertically) {
        Mascot(happy)
        Canvas(Modifier.size(12.dp,16.dp).offset(x=1.5.dp)) {
            val tail=Path().apply{moveTo(size.width,0f);lineTo(0f,size.height*0.55f);lineTo(size.width,size.height);close()}
            drawPath(tail,c.surface)
            drawPath(Path().apply{moveTo(size.width,0f);lineTo(0f,size.height*0.55f);lineTo(size.width,size.height)},line,style=Stroke(1.5.dp.toPx(),join=StrokeJoin.Round))
        }
        Surface(shape=RoundedCornerShape(18.dp),color=c.surface,border=BorderStroke(1.5.dp,line),modifier=Modifier.weight(1f).animePanel(18.dp)) {
            Text(message,style=MaterialTheme.typography.bodyLarge,fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(horizontal=14.dp,vertical=10.dp).testTag("mascotMessage"))
        }
    }
}

/**
 * A candy progress bar: an ink-outlined tube filled pink to lilac with light diagonal stripes and a gloss, and a star
 * riding the end of the filled part.
 */
@Composable fun AnimeBar(progress:Float,modifier:Modifier=Modifier,height:Dp=12.dp) {
    val c=MaterialTheme.colorScheme;val line=animeLine
    val p=progress.coerceIn(0f,1f)
    val sparkle=remember{PathParser().parsePathString(sparklePath(0f,0f,1f)).toPath()}
    Canvas(modifier.height(height+8.dp)) {
        val h=height.toPx();val y=(size.height-h)/2;val r=h/2;val stroke=1.5.dp.toPx()
        drawRoundRect(c.surfaceVariant,Offset(0f,y),Size(size.width,h),CornerRadius(r))
        val w=if(p>0f)(size.width*p).coerceAtLeast(h) else 0f
        if(w>0f){
            clipPath(Path().apply{addRoundRect(RoundRect(0f,y,w,y+h,CornerRadius(r)))}){
                drawRect(Brush.horizontalGradient(listOf(c.primary,c.tertiary),endX=size.width),Offset(0f,y),Size(w,h))
                var x=-h
                while(x<w){drawLine(Color.White.copy(alpha=0.25f),Offset(x,y+h),Offset(x+h,y),h*0.32f);x+=h*1.1f}
                drawRoundRect(Color.White.copy(alpha=0.4f),Offset(r*0.7f,y+h*0.2f),Size((w-r*1.4f).coerceAtLeast(0f),h*0.16f),CornerRadius(h))
            }
        }
        drawRoundRect(line,Offset(0f,y),Size(size.width,h),CornerRadius(r),style=Stroke(stroke))
        if(w>0f)withTransform({translate((w-r).coerceAtLeast(r),size.height/2);scale(size.height*0.55f,size.height*0.55f,Offset.Zero)}){
            drawPath(sparkle,Color(0xFFFFD45C),style=Fill)
            drawPath(sparkle,AnimeInk,style=Stroke(stroke/(size.height*0.55f)*1.6f))
        }
    }
}

/** Lets non-composable-receiver call sites reach [animePanel] (it reads the theme, so it stays @Composable). */
object AnimePanelScope { @Composable fun Modifier.panelShadow(radius:Dp):Modifier = animePanel(radius) }

/** Anime type: extra-bold, slightly airy headings over the usual readable body text. */
fun animeTypography(base:androidx.compose.material3.Typography=androidx.compose.material3.Typography()):androidx.compose.material3.Typography {
    fun androidx.compose.ui.text.TextStyle.head(w:FontWeight=FontWeight.ExtraBold)=copy(fontWeight=w,letterSpacing=(fontSize.value*0.01f).sp)
    return base.copy(displayLarge=base.displayLarge.head(FontWeight.Black),displayMedium=base.displayMedium.head(FontWeight.Black),displaySmall=base.displaySmall.head(FontWeight.Black),
        headlineLarge=base.headlineLarge.head(),headlineMedium=base.headlineMedium.head(),headlineSmall=base.headlineSmall.head(),
        titleLarge=base.titleLarge.head(FontWeight.Bold),titleMedium=base.titleMedium.head(FontWeight.Bold),titleSmall=base.titleSmall.head(FontWeight.Bold),
        labelLarge=base.labelLarge.copy(fontWeight=FontWeight.Bold),labelMedium=base.labelMedium.copy(fontWeight=FontWeight.Bold))
}

/**
 * The anime tab bar: a floating ink-outlined pill above the screen edge. Each tab is a sticker; the open one sits on a
 * pink bubble with its name, the others show the name small underneath (only the open one when space is tight).
 */
@Composable fun AnimeNavBar(tabs:List<Pair<Int,String>>,current:Int,tight:Boolean,open:(Int)->Unit) {
    val c=MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal=12.dp,vertical=8.dp)) {
        Surface(shape=RoundedCornerShape(28.dp),color=c.surface,border=BorderStroke(1.5.dp,animeLine),modifier=Modifier.fillMaxWidth().animePanel(28.dp).testTag("animeNavBar")) {
            Row(Modifier.fillMaxWidth().padding(horizontal=6.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
                tabs.forEach{(id,label)->
                    val on=id==current
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(if(on)c.primaryContainer else Color.Transparent)
                        .clickableTab(on,label){open(id)}.padding(vertical=6.dp).testTag("animeTab-$id"),horizontalAlignment=Alignment.CenterHorizontally) {
                        AnimeIcon(animeTabGlyph(id),null,tint=if(on)c.primary else animeIdle,size=if(on)28.dp else 26.dp)
                        if(on||!tight)Text(label,style=MaterialTheme.typography.labelSmall,fontWeight=if(on)FontWeight.ExtraBold else FontWeight.Medium,color=if(on)c.onPrimaryContainer else c.onSurfaceVariant,maxLines=1,
                            softWrap=false,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
private fun Modifier.clickableTab(on:Boolean,label:String,click:()->Unit):Modifier =
    semantics{role=androidx.compose.ui.semantics.Role.Tab;selected=on;contentDescription=label}.clickable(onClick=click)

/** An anime notice: the mascot's speech bubble — white, ink-outlined, with the undo as a pink pill. */
@Composable fun AnimeSnackbar(text:String,undo:(()->Unit)?,close:()->Unit) {
    val c=MaterialTheme.colorScheme
    Row(Modifier.padding(16.dp).fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Mascot(happy=true,modifier=Modifier.size(44.dp))
        Surface(shape=RoundedCornerShape(20.dp),color=c.surface,contentColor=c.onSurface,border=BorderStroke(1.5.dp,animeLine),modifier=Modifier.weight(1f).animePanel(20.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.padding(start=14.dp)) {
                Text(text,style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.SemiBold,maxLines=3,modifier=Modifier.weight(1f).padding(vertical=12.dp).testTag("noticeText"))
                if(undo!=null)androidx.compose.material3.TextButton(onClick=undo,colors=androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor=c.primary),modifier=Modifier.testTag("undoNotice")){Text(az.healthchecker.domain.tr("Отменить","Undo"),fontWeight=FontWeight.ExtraBold)}
                androidx.compose.material3.IconButton(onClick=close){Icon(androidx.compose.material.icons.Icons.Outlined.Close,az.healthchecker.domain.tr("Закрыть","Close"))}
            }
        }
    }
}
