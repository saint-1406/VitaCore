package az.healthchecker
import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import az.healthchecker.domain.ExportPart
import az.healthchecker.domain.ExportPeriod
import az.healthchecker.ui.AppViewModel
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipFile

/** Profile → data export: the screen with its period and parts, and the ZIP it writes. */
class ExportFlowTest {
    @get:Rule val app=createEmptyComposeRule()
    private var scenario:ActivityScenario<MainActivity>?=null
    private val context get()=ApplicationProvider.getApplicationContext<Context>()
    @Before fun reset(){context.deleteDatabase("healthchecker.db")}
    @After fun close(){scenario?.close()}
    private fun waitText(text:String,timeout:Long=90000)=app.waitUntil(timeout){app.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()}
    private fun waitTag(tag:String,timeout:Long=30000)=app.waitUntil(timeout){app.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}

    @Test fun exportScreenChoosesAPeriodAndTheZipHoldsTablesAndJson() {
        scenario=ActivityScenario.launch(MainActivity::class.java)
        waitText("Начать без расчёта");app.onNodeWithText("Начать без расчёта").performClick();waitText("Обзор")
        // Something to export: a glass of water today.
        app.onNodeWithTag("waterButton").performScrollTo().performClick()
        app.waitUntil(30000){runCatching{app.onNodeWithTag("waterLine",useUnmergedTree=true).assertTextContains("250",substring=true)}.isSuccess}
        app.onNodeWithText("Профиль").performClick()
        app.onNodeWithTag("open-profile-export").performScrollTo().performClick()
        waitTag("exportScreen")
        app.onNodeWithTag("exportPeriod").assertTextContains("Все записи",substring=true)
        app.onNodeWithTag("exportSpan-WEEK").performClick()
        app.onNodeWithTag("exportPeriod").assertTextContains(" — ",substring=true)
        app.onNodeWithTag("exportPart-WATCH").performScrollTo().performClick()
        app.onNodeWithTag("exportButton").performScrollTo().assertIsEnabled()
        // The writing itself, into a file instead of the system's save dialog.
        val zip=File(context.cacheDir,"export-test.zip").apply{delete()}
        var message:String?=null
        val today=LocalDate.now()
        scenario!!.onActivity{a->ViewModelProvider(a)[AppViewModel::class.java].exportData(Uri.fromFile(zip),ExportPeriod(today.minusDays(6).toString(),today.toString()),
            ExportPart.entries.toSet()-ExportPart.WATCH){message=it}}
        app.waitUntil(30000){message!=null}
        assertTrue(message,message!!.startsWith("Экспорт сохранён"))
        ZipFile(zip).use{z->
            val names=z.entries().toList().map{it.name}
            assertTrue(names.toString(),names.containsAll(listOf("food.csv","daily_totals.csv","weight.csv","workouts.csv","README.txt","data.json")))
            val food=z.getInputStream(z.getEntry("food.csv")).readBytes()
            // UTF-8 with a byte-order mark, so Excel shows Cyrillic.
            assertEquals(0xEF.toByte(),food[0])
            assertTrue(String(food,Charsets.UTF_8).contains("Вода питьевая"))
            assertTrue(String(z.getInputStream(z.getEntry("data.json")).readBytes(),Charsets.UTF_8).contains("\"app\": \"VitaCore\""))
        }
    }
}
