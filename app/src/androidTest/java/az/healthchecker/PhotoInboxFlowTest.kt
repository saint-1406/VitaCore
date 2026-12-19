package az.healthchecker
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
class PhotoInboxFlowTest {
    @get:Rule val app=createEmptyComposeRule()
    private var scenario:ActivityScenario<MainActivity>?=null
    private val context get()=ApplicationProvider.getApplicationContext<Context>()
    private val inbox get()=File(context.filesDir,"photo-inbox")
    @Before fun reset(){context.deleteDatabase("healthchecker.db");context.getSharedPreferences("app",Context.MODE_PRIVATE).edit().clear().commit();inbox.deleteRecursively()}
    @After fun close(){scenario?.close();inbox.deleteRecursively()}
    private fun launch(){scenario?.close();scenario=ActivityScenario.launch(MainActivity::class.java)}
    private fun waitText(text:String,timeout:Long=90000)=app.waitUntil(timeout){app.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()}
    private fun waitTag(tag:String,timeout:Long=30000)=app.waitUntil(timeout){app.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
    private fun skipOnboarding(){launch();waitText("Начать без расчёта");app.onNodeWithText("Начать без расчёта").performClick();waitText("Обзор")}
    /** A photo "taken" just now, as the camera would leave it in the inbox. */
    private fun seedPhoto() {
        val bitmap=Bitmap.createBitmap(800,600,Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply{drawColor(Color.WHITE);drawText("Oats 100 g: 12,3 g protein",40f,300f,Paint().apply{textSize=48f})}
        inbox.mkdirs();File(inbox,"food-${System.currentTimeMillis()}.jpg").outputStream().use{bitmap.compress(Bitmap.CompressFormat.JPEG,90,it)}
    }
    private fun openInboxPhoto() {
        app.onNodeWithText("Дневник").performClick()
        app.onNodeWithTag("diaryList").performScrollToNode(hasTestTag("photoInbox"))
        waitTag("inboxPhoto");app.onAllNodesWithTag("inboxPhoto").assertCountEquals(1)
        app.onNodeWithTag("inboxPhoto").performClick()
        waitTag("photoView")
    }

    @Test fun explicitCameraReadsLabelText() {
        val instrumentation=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName,android.Manifest.permission.CAMERA)
        skipOnboarding()
        app.onNodeWithText("Дневник").performClick()
        app.onNodeWithTag("diaryList").performScrollToNode(hasTestTag("readLabel"))
        val file=File(context.cacheDir,"camera/shot.jpg").apply{parentFile!!.mkdirs()}
        val bitmap=Bitmap.createBitmap(1100,480,Bitmap.Config.ARGB_8888)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{textSize=56f;typeface=android.graphics.Typeface.MONOSPACE}
        Canvas(bitmap).apply{
            drawColor(Color.WHITE)
            drawText("MILK 100 ml",50f,120f,paint)
            drawText("PROTEIN 12.5 g",50f,240f,paint)
            drawText("ENERGY 345 kcal",50f,360f,paint)
        }
        file.outputStream().use{bitmap.compress(Bitmap.CompressFormat.JPEG,95,it)}
        bitmap.recycle()
        val monitor=instrumentation.addMonitor(android.content.IntentFilter(android.provider.MediaStore.ACTION_IMAGE_CAPTURE),
            android.app.Instrumentation.ActivityResult(android.app.Activity.RESULT_OK,null),true)
        try {
            app.onNodeWithTag("readLabel").performClick()
            waitTag("ocrResult",60000)
            app.onNodeWithTag("ocrResult").assert(hasText("345",substring=true))
            app.onNodeWithText("Копировать").assertExists()
            app.onNodeWithTag("fillLabel").performClick()
            waitTag("labelBasis")
            app.onNodeWithTag("labelBasis").performTextReplacement("100")
            app.onNodeWithText("Сохранить продукт").performScrollTo().performClick()
            val repo=az.healthchecker.data.HealthRepository(context)
            app.waitUntil(30000){kotlinx.coroutines.runBlocking{repo.exportSnapshot().customFoods.size==1}}
            val saved=kotlinx.coroutines.runBlocking{repo.exportSnapshot().customFoods.single()}
            org.junit.Assert.assertEquals(345.0,saved.per100g.kcal!!,0.0)
        } finally { instrumentation.removeMonitor(monitor) }
    }
    @Test fun receiptRowsGoToInventoryOrDiary() {
        val bitmap=Bitmap.createBitmap(1000,460,Bitmap.Config.ARGB_8888)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{textSize=58f;typeface=android.graphics.Typeface.MONOSPACE}
        Canvas(bitmap).apply{
            drawColor(Color.WHITE)
            drawText("MILK       2.30",70f,100f,paint)
            drawText("BANANA     1.50",70f,210f,paint)
            drawText("TOTAL      3.80",70f,320f,paint)
        }
        inbox.mkdirs()
        File(inbox,"food-${System.currentTimeMillis()}.jpg").outputStream().use{bitmap.compress(Bitmap.CompressFormat.JPEG,95,it)}
        bitmap.recycle()
        skipOnboarding()
        val repo=az.healthchecker.data.HealthRepository(context)
        val draft=kotlinx.coroutines.runBlocking{
            val food=az.healthchecker.domain.Food("custom:draft","Draft",per100g=az.healthchecker.domain.Nutrients(100.0))
            val item=az.healthchecker.domain.MealItem(food,az.healthchecker.domain.Quantity(30.0,az.healthchecker.domain.Measure.GRAMS))
            repo.appendMealItems(listOf(item),java.time.LocalDate.now().toString())
        }
        for(stock in listOf(true,false)){
            if(stock)openInboxPhoto() else {
                // The inventory confirmation overlays the bottom of the diary for a few seconds.
                app.waitUntil(30000){app.onAllNodesWithText("В инвентаре",substring=true).fetchSemanticsNodes().isEmpty()}
                app.onNodeWithTag("diaryList").performScrollToNode(hasTestTag("photoInbox"))
                app.onNodeWithTag("inboxPhoto").performScrollTo().performClick()
                waitTag("photoView")
            }
            waitTag("reviewReceipt",60000)
            app.onNodeWithTag("reviewReceipt").performClick()
            waitTag("receiptRow1")
            app.waitUntil(30000){app.onAllNodesWithText("банан",substring=true,ignoreCase=true).fetchSemanticsNodes().isNotEmpty()}
            app.onNodeWithTag("receiptRow1").performClick()
            waitTag("quantity")
            app.onNodeWithTag("quantity").performTextReplacement("125")
            app.onNodeWithTag("savePortion").performScrollTo().performClick()
            app.onNodeWithTag(if(stock)"receiptStock" else "receiptEat").performClick()
            app.onNodeWithTag("confirmReceipt").performClick()
            waitTag("diaryList")
            val state=kotlinx.coroutines.runBlocking{repo.exportSnapshot()}
            org.junit.Assert.assertEquals(1,state.pantry.size)
            org.junit.Assert.assertEquals(if(stock)0 else 1,state.entries.size)
            org.junit.Assert.assertEquals(125.0,state.pantry.single().quantity.value,0.0)
        }
        kotlinx.coroutines.runBlocking{
            org.junit.Assert.assertEquals(draft,repo.mealDraft())
            val snapshot=repo.exportSnapshot()
            val codec=az.healthchecker.backup.BackupCodec
            org.junit.Assert.assertEquals(snapshot.pantry,codec.decode(codec.encode(snapshot)).pantry)
            repo.takeStock(snapshot.pantry.single(),java.time.LocalDate.now().toString())
            org.junit.Assert.assertTrue(repo.exportSnapshot().pantry.isEmpty())
            org.junit.Assert.assertEquals(2,repo.exportSnapshot().entries.size)
        }
    }

    @Test fun foodFromAPhotoIsLoggedOnItsDayAndThePhotoDeleted() {
        seedPhoto();skipOnboarding()
        // The overview reminds about photos waiting to be logged.
        app.onNodeWithTag("photosWaiting").performScrollTo().assert(hasText("1 фото ждёт внесения",substring=true))
        openInboxPhoto()
        app.onNodeWithTag("foodSearch").performTextInput("овсяные хлопья сух")
        waitText("Овсяные хлопья, сухие",30000);app.onAllNodesWithText("Овсяные хлопья, сухие").onFirst().performClick()
        app.onNodeWithTag("quantity").performTextReplacement("50")
        app.onNodeWithText("Добавить в дневник").performScrollTo().performClick()
        waitTag("photoLogged");app.onNodeWithTag("photoLogged").assertTextEquals("Внесено с этого фото: 1")
        // The photo stays on screen while the next food is searched.
        app.onNodeWithTag("photoView").assertIsDisplayed()
        app.onNodeWithTag("photoDone").performClick()
        app.onNodeWithTag("confirmDeletePhoto").performClick()
        app.waitUntil(30000){runCatching{app.onNodeWithTag("diaryList").performScrollToNode(hasText("Овсяные хлопья, сухие"))}.isSuccess}
        app.onNodeWithText("Отменить").assertExists()
        // With no photos left the card goes; the camera stays beside "Log food".
        app.waitUntil(10000){app.onAllNodesWithTag("photoInbox").fetchSemanticsNodes().isEmpty()}
        app.onNodeWithTag("diaryList").performScrollToNode(hasTestTag("photoMenu"))
        app.onNodeWithTag("photoMenu").performClick();app.onNodeWithTag("photoFromGallery").assertExists();app.onNodeWithTag("shootMedicine").assertExists()
    }

    @Test fun medicinePhotoBecomesACardAndATakenDoseAndCanBeKept() {
        seedPhoto();skipOnboarding()
        openInboxPhoto()
        app.onNodeWithTag("photoKindMedicine").performClick()
        waitTag("photoNewMedicine");app.onNodeWithTag("photoNewMedicine").performClick()
        waitTag("medName")
        app.onNodeWithText("Витамин").performScrollTo().performClick()
        app.onNodeWithTag("medName").performScrollTo().performTextInput("Витамин D3")
        app.onNodeWithTag("saveMedication").performScrollTo().performClick()
        waitTag("photoTake");app.onNodeWithTag("photoTake").performClick()
        waitTag("photoLogged");app.onNodeWithTag("photoLogged").assertTextEquals("Внесено с этого фото: 1")
        app.onNodeWithTag("photoDone").performClick()
        app.onNodeWithText("Оставить").performClick()
        app.waitUntil(30000){app.onAllNodesWithTag("diaryList").fetchSemanticsNodes().isNotEmpty()}
        // Kept as a medicine photo; the dose is marked for today.
        app.onNodeWithTag("diaryList").performScrollToNode(hasTestTag("photoInbox"))
        app.onAllNodesWithTag("inboxPhoto").assertCountEquals(1)
        app.onNodeWithContentDescription("Фото лекарства, ",substring=true).assertExists()
        app.onNodeWithTag("diaryList").performScrollToNode(hasText("Витамин D3"))
        waitText("Принято: 1 из 1")
    }
}
