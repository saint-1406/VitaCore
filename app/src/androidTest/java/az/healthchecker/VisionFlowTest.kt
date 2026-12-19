package az.healthchecker

import android.content.Context
import android.graphics.*
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import az.healthchecker.barcode.PhotoAnalyzer
import az.healthchecker.catalog.ExerciseCatalog
import az.healthchecker.ui.training.ExerciseModel
import com.google.zxing.*
import kotlinx.coroutines.runBlocking
import org.junit.*
import java.io.File

class VisionFlowTest {
    @get:Rule val app=createEmptyComposeRule()
    private val context get()=ApplicationProvider.getApplicationContext<Context>()

    private fun read(bitmap:Bitmap)=runBlocking {
        val file=File.createTempFile("test-scan",".png",context.cacheDir)
        try {
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
            PhotoAnalyzer.read(context,file)
        } finally { bitmap.recycle();file.delete() }
    }

    @Test fun realFriesPhotoSuggestsFries() {
        val bitmap=InstrumentationRegistry.getInstrumentation().context.assets.open("fries.jpg").use{
            BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply{inSampleSize=4})!!
        }
        val result=read(bitmap)
        Assert.assertTrue(result.toString(),(result.alternatives+result.visual).any{it=="картофель фри"||it=="french fries"})
    }

    @Test fun nativeEnginesAndReceipt() {
        val bitmap=Bitmap.createBitmap(1000,460,Bitmap.Config.ARGB_8888)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=Color.BLACK;textSize=58f;typeface=Typeface.MONOSPACE }
        Canvas(bitmap).apply {
            drawColor(Color.WHITE)
            drawText("MILK       2.30",70f,100f,paint)
            drawText("BANANA     1.50",70f,210f,paint)
            drawText("TOTAL      3.80",70f,320f,paint)
        }
        PhotoAnalyzer.classify(context,bitmap)
        val result=read(bitmap)
        Assert.assertTrue(result.toString(),result.receipt)
        Assert.assertTrue(result.toString(),result.items.size>=2)
        Assert.assertNull(result.visual)
    }

    @Test fun photoDetectsBothCodeTypes() {
        for((format,content) in listOf(BarcodeFormat.QR_CODE to "Milk\nEggs",BarcodeFormat.EAN_13 to "4006381333931")) {
            val matrix=MultiFormatWriter().encode(content,format,640,480)
            val bitmap=Bitmap.createBitmap(640,480,Bitmap.Config.ARGB_8888)
            for(y in 0 until 480) for(x in 0 until 640) bitmap.setPixel(x,y,if(matrix[x,y])Color.BLACK else Color.WHITE)
            Assert.assertEquals(if(format==BarcodeFormat.QR_CODE)content else "04006381333931",read(bitmap).code)
        }
    }

    @Test fun rotateAndPause() {
        val motion=ExerciseCatalog.shared(context).figure("squat")!!
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> activity.setContent { MaterialTheme { Column(Modifier.statusBarsPadding().padding(16.dp)){ ExerciseModel(motion,false) } } } }
            app.waitUntil(30000){app.onAllNodesWithTag("modelPause").fetchSemanticsNodes().isNotEmpty()}
            app.onNodeWithTag("modelPause").performClick()
            app.onNodeWithTag("modelPause").assertTextEquals("Пуск")
            app.onNodeWithTag("model3d").performTouchInput { swipeLeft() }
            app.onNodeWithText("45° ↷").performClick()
            app.onNodeWithTag("pose-1").performClick()
            app.onNodeWithTag("phaseCue").assertTextContains("встаньте",substring=true)
            app.onNodeWithTag("model3d").assertIsDisplayed()
            if(InstrumentationRegistry.getArguments().getString("captureReport")=="true"){
                val shot=InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
                context.openFileOutput("model.png",Context.MODE_PRIVATE).use { shot.compress(Bitmap.CompressFormat.PNG,100,it) }
                shot.recycle()
            }
        }
    }
}