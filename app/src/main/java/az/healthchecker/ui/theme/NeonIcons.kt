package az.healthchecker.ui.theme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The After Dark icons: neon tubes on a 24 dp grid, one stroke width, round ends, and small gaps where tubes would
 * meet. Drawn as stroke-only vectors, so Icon's tint colours them like any Material icon.
 */
object NeonIcons {
    private fun neon(name:String,vararg paths:String,width:Float=1.7f):ImageVector {
        val b=ImageVector.Builder(name,24.dp,24.dp,24f,24f)
        paths.forEach{d->b.addPath(PathParser().parsePathString(d).toNodes(),fill=null,stroke=SolidColor(Color.Black),strokeLineWidth=width,strokeLineCap=StrokeCap.Round,strokeLineJoin=StrokeJoin.Round)}
        return b.build()
    }
    private fun sparkle(x:Float,y:Float,r:Float)="M$x ${y-r}Q${x+r*0.18f} ${y-r*0.18f} ${x+r} ${y}Q${x+r*0.18f} ${y+r*0.18f} $x ${y+r}Q${x-r*0.18f} ${y+r*0.18f} ${x-r} ${y}Q${x-r*0.18f} ${y-r*0.18f} $x ${y-r}Z"

    /** Retro bathroom scale: a body split at the top and bottom, a half-round dial and its needle. */
    val Weight=neon("NeonWeight",
        "M10.6 3.6H7.6C5.9 3.6 4.7 5 4.9 6.7L6 18C6.2 19.4 7.3 20.4 8.7 20.4H10.6",
        "M13.4 3.6H16.4C18.1 3.6 19.3 5 19.1 6.7L18 18C17.8 19.4 16.7 20.4 15.3 20.4H13.4",
        "M8 12.4A4 4 0 0 1 16 12.4","M12 12.4L14.1 9.7")
    /** A restaurant cloche with a gap in its dome, a split plate and a little four-pointed spark. */
    val Nutrition=neon("NeonNutrition",
        "M4.5 16.6A7.5 7.5 0 0 1 16.6 10.7","M18.3 12.3A7.5 7.5 0 0 1 19.5 16.6",
        "M10.9 7.9A1.1 1.1 0 1 1 13.1 7.9A1.1 1.1 0 1 1 10.9 7.9Z",
        "M3 19.6H13.2","M15.6 19.6H21",sparkle(19.6f,4.4f,2.2f))
    /** A running shoe in profile with two laces and a split sole. */
    val Steps=neon("NeonSteps",
        "M3.6 15.4V10C3.6 9.3 4.3 8.9 4.9 9.2L7.4 10.4C8 10.7 8.7 10.5 9 9.9L9.7 8.4C10 7.8 10.7 7.6 11.3 8L15.3 10.7C16.1 11.2 17 11.5 17.9 11.6L19.4 11.8C20.6 12 21.4 13 21.4 14.2V14.6C21.4 15.1 21 15.4 20.5 15.4H3.6Z",
        "M3.2 18.4H13.6","M16.2 18.4H18.4C19.8 18.4 20.9 17.8 21.4 16.9",
        "M11.6 10.4L12.8 9.4","M13.6 11.7L14.8 10.7")
    /** A heart open at its top cusp with a short cardiogram across it (drawn pink by the caller). */
    val Heart=neon("NeonHeart",
        "M10.7 5.7C9 4 6.2 4.1 4.6 5.8C3 7.5 3 10.2 4.7 11.9L12 19.2L19.3 11.9C21 10.2 21 7.5 19.4 5.8C17.8 4.1 15 4 13.3 5.7",
        "M6.4 12.2H9.2L10.6 9.6L12.6 14.6L14 12.2H17.6")
    /** A crescent moon with a small spark. */
    val Sleep=neon("NeonSleep",
        "M7.83 6.09A7.6 7.6 0 1 0 17.91 16.17A7.2 7.2 0 0 1 7.83 6.09Z",sparkle(18.4f,5.2f,2.2f))
    /** A dumbbell with two short motion strokes above and below. */
    val Workouts=neon("NeonWorkouts",
        "M6.4 7.6H7.6A1.2 1.2 0 0 1 8.8 8.8V15.2A1.2 1.2 0 0 1 7.6 16.4H6.4A1.2 1.2 0 0 1 5.2 15.2V8.8A1.2 1.2 0 0 1 6.4 7.6Z",
        "M16.4 7.6H17.6A1.2 1.2 0 0 1 18.8 8.8V15.2A1.2 1.2 0 0 1 17.6 16.4H16.4A1.2 1.2 0 0 1 15.2 15.2V8.8A1.2 1.2 0 0 1 16.4 7.6Z",
        "M5.2 10H3.6V14H5.2","M18.8 10H20.4V14H18.8","M8.8 12H15.2","M9.8 4.6H14.8","M9.2 19.4H13.2")
    /** A house with a round-topped doorway and split walls. */
    val Home=neon("NeonHome",
        "M3.8 11.4L12 4.4L20.2 11.4","M6 10V19.6H10.1","M13.9 19.6H18V10",
        "M10.1 19.6V15.6A1.9 1.9 0 0 1 13.9 15.6V19.6")
    /** Two horizontal sliders. */
    val Settings=neon("NeonSettings",
        "M3.8 8.4H12.8","M17.2 8.4H20.2","M12.8 8.4A2.2 2.2 0 1 1 17.2 8.4A2.2 2.2 0 1 1 12.8 8.4Z",
        "M3.8 15.6H6.8","M11.2 15.6H20.2","M6.8 15.6A2.2 2.2 0 1 1 11.2 15.6A2.2 2.2 0 1 1 6.8 15.6Z")
    /** An open book with a split spine (the diary). */
    val Diary=neon("NeonDiary",
        "M12 6.6C10.3 5.3 7.8 4.9 4.5 5.3V18.2C7.8 17.8 10.3 18.2 12 19.5C13.7 18.2 16.2 17.8 19.5 18.2V5.3C16.2 4.9 13.7 5.3 12 6.6Z",
        "M12 6.6V11.6","M12 14.4V19.5")
    /** A compass ring open at two points with a diamond needle (findings). */
    val Explore=neon("NeonExplore",
        "M12 3.5A8.5 8.5 0 0 1 20.4 10.6","M20.4 13.4A8.5 8.5 0 0 1 12 20.5A8.5 8.5 0 0 1 3.5 12A8.5 8.5 0 0 1 9.4 3.9",
        "M15 9L13.3 13.3L9 15L10.7 10.7Z")
    /** A head and shoulders (profile). */
    val Profile=neon("NeonProfile",
        "M8.8 8.4A3.2 3.2 0 1 1 15.2 8.4A3.2 3.2 0 1 1 8.8 8.4Z",
        "M5.4 19.6C5.8 16 8.5 13.8 12 13.8C13.6 13.8 15 14.2 16.1 15","M17.6 16.6C18.1 17.5 18.4 18.5 18.6 19.6")
    /** A water drop with a highlight. */
    val Water=neon("NeonWater",
        "M12 3.8C9.2 7.3 6.8 10.3 6.8 13.6A5.2 5.2 0 0 0 17.2 13.6C17.2 10.3 14.8 7.3 12 3.8Z","M9.6 14.2A2.6 2.6 0 0 0 11.6 16.6")
}

/**
 * An After Dark icon: the tube itself and, when [glow] is on, a soft blurred copy behind it (Android 12+; older phones
 * show the tube alone). Labels and numbers never glow — only icons and active marks do.
 */
@Composable fun NeonIcon(icon:ImageVector,description:String?,tint:Color=LocalContentColor.current,size:Dp=24.dp,glow:Boolean=true,modifier:Modifier=Modifier) {
    Box(modifier.size(size+6.dp),contentAlignment=Alignment.Center) {
        if(glow)Icon(icon,null,tint=tint.copy(alpha=0.75f),modifier=Modifier.size(size).blur(4.dp,androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded))
        Icon(icon,description,tint=tint,modifier=Modifier.size(size))
    }
}
