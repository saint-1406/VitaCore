package az.healthchecker.ui.theme
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** True while the After Dark theme is on screen; icons, the tab bar and the overview read it. */
val LocalAfterDark = staticCompositionLocalOf { false }
/** Shorthand for [LocalAfterDark] inside composables. */
val afterDark:Boolean @Composable @ReadOnlyComposable get() = LocalAfterDark.current

/** The neon icon in After Dark, the usual Material one otherwise. */
@Composable @ReadOnlyComposable fun themed(standard:ImageVector,neon:ImageVector):ImageVector = if(LocalAfterDark.current)neon else standard

/** After Dark's pink, for the pulse; its cold lilac for sleep is the scheme's secondary. */
val NeonPink = Color(0xFFFF80C8)

/** A soft violet glow at the top of the plain After Dark background, like light from a sign above. */
@Composable fun AfterDarkGlow(modifier:Modifier=Modifier) {
    Canvas(modifier.fillMaxSize()) {
        drawRect(Brush.radialGradient(listOf(Color(0xFF7B3FD0).copy(alpha=0.30f),Color(0xFF7B3FD0).copy(alpha=0.08f),Color.Transparent),
            center=Offset(size.width*0.5f,-size.height*0.04f),radius=size.width*0.95f))
        drawRect(Brush.radialGradient(listOf(NeonPink.copy(alpha=0.10f),Color.Transparent),center=Offset(size.width*0.95f,size.height*0.02f),radius=size.width*0.5f))
    }
}

/**
 * The overview title as a neon sign: a lavender-to-pink glow behind crisp milk-white letters. It switches on once when
 * the screen appears (a short flicker); with animations off in the system it is simply on.
 */
@Composable fun NeonTitle(text:String,modifier:Modifier=Modifier) {
    val still=reducedMotion()
    val light=remember{Animatable(if(still)1f else 0f)}
    LaunchedEffect(Unit){ if(!still)light.animateTo(1f,keyframes{durationMillis=900;0.55f at 120;0.15f at 220;0.85f at 380;0.4f at 470;1f at 700}) }
    val c=MaterialTheme.colorScheme
    val style=MaterialTheme.typography.displaySmall.copy(fontWeight=FontWeight.SemiBold,letterSpacing=0.5.sp)
    Box(modifier.semantics{heading()}.testTag("neonTitle")) {
        // Two blurred copies are the glow of the tubes; the letters on top stay sharp at any light level.
        Text(text,style=style.copy(brush=Brush.horizontalGradient(listOf(c.primary,NeonPink))),modifier=Modifier.alpha(light.value).blur(10.dp,BlurredEdgeTreatment.Unbounded))
        Text(text,style=style.copy(brush=Brush.horizontalGradient(listOf(c.primary,NeonPink))),modifier=Modifier.alpha(light.value*0.9f).blur(3.dp,BlurredEdgeTreatment.Unbounded))
        Text(text,style=style.copy(color=c.onBackground.copy(alpha=0.35f+0.65f*light.value),shadow=Shadow(c.primary.copy(alpha=0.6f*light.value),blurRadius=12f)))
    }
}

/** A progress line whose filled part is a glowing lavender-to-pink tube; the track stays a dim, unlit tube. */
@Composable fun NeonBar(progress:Float,modifier:Modifier=Modifier,height:Dp=6.dp) {
    val c=MaterialTheme.colorScheme
    val p=progress.coerceIn(0f,1f)
    Box(modifier.height(height+8.dp)) {
        Canvas(Modifier.fillMaxSize().blur(5.dp,BlurredEdgeTreatment.Unbounded)) {
            val h=height.toPx();val y=(size.height-h)/2
            if(p>0f)drawRoundRect(Brush.horizontalGradient(listOf(c.primary,NeonPink),endX=size.width),Offset(0f,y),Size(size.width*p,h),CornerRadius(h/2),alpha=0.85f)
        }
        Canvas(Modifier.fillMaxSize()) {
            val h=height.toPx();val y=(size.height-h)/2
            drawRoundRect(c.surfaceVariant,Offset(0f,y),Size(size.width,h),CornerRadius(h/2))
            if(p>0f)drawRoundRect(Brush.horizontalGradient(listOf(c.primary,NeonPink),endX=size.width),Offset(0f,y),Size((size.width*p).coerceAtLeast(h),h),CornerRadius(h/2))
        }
    }
}
