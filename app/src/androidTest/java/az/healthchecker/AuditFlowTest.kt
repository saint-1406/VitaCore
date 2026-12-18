package az.healthchecker

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import az.healthchecker.catalog.CatalogImporter
import az.healthchecker.data.ExploreRepository
import az.healthchecker.data.HealthRepository
import az.healthchecker.domain.*
import az.healthchecker.ui.diary.PortionEditor
import kotlinx.coroutines.runBlocking
import org.junit.*
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

/** Synthetic data only: year-route integration and the multi-piece portion that caused overcounting. */
class AuditFlowTest {
    @get:Rule val app=createEmptyComposeRule()
    private var scenario:ActivityScenario<MainActivity>?=null
    private val context get()=ApplicationProvider.getApplicationContext<Context>()
    @Before fun reset(){context.deleteDatabase("healthchecker.db")}
    @After fun close(){scenario?.close()}
    private fun waitTag(tag:String)=app.waitUntil(90000){app.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}

    @Test fun oldestYearIsSelectableAndIncludesSavedFindingsAndPlaces() {
        val oldest=LocalDate.now().year-6
        runBlocking {
            val health=HealthRepository(context)
            health.finishOnboarding()
            (oldest+1 until LocalDate.now().year).forEach{health.completeDay("$it-06-01",true)}
            val timestamp=LocalDate.of(oldest,6,1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            val explore=ExploreRepository(context)
            explore.saveFinding(Finding(UUID.randomUUID().toString(),"Test find",createdAt=timestamp,updatedAt=timestamp))
            explore.savePlace(SavedPlace(UUID.randomUUID().toString(),"Test place",GeoPoint(40.0,49.0),createdAt=timestamp))
        }
        scenario=ActivityScenario.launch(MainActivity::class.java)
        waitTag("waterButton")
        app.onNodeWithText("Профиль").performClick()
        app.onNodeWithTag("open-profile-year").performScrollTo().performClick()
        waitTag("year-$oldest")
        app.onNodeWithTag("year-$oldest").performScrollTo().performClick()
        waitTag("yearNext")
        app.onNodeWithTag("yearNext").performClick()
        waitTag("yearSlide-explore")
        app.onNodeWithTag("yearSlide-explore").assertIsDisplayed()
        app.onNodeWithText("находок сохранено").assertExists()
        app.onNodeWithText("Мест отмечено").assertExists()
    }

    @Test fun nineWingsUseOnePieceInsteadOfNineThreePiecePortions() {
        val food=CatalogImporter(context).byId("local:kfc-wings-spicy")!!
        var saved:Quantity?=null
        scenario=ActivityScenario.launch(MainActivity::class.java)
        scenario!!.onActivity{activity->activity.setContent {
            MaterialTheme { PortionEditor(food,Quantity(9.0,Measure.PIECES,75.0),"audit-wings","","Save",false,{}){saved=it} }
        }}
        waitTag("selectedPortion")
        app.onNodeWithTag("selectedPortion").assertTextContains("3 шт.",substring=true)
        app.onNodeWithText("1 шт.",substring=true).performScrollTo().performClick()
        app.onNodeWithTag("selectedPortion").assertTextContains("1 шт.",substring=true)
        app.onNodeWithTag("savePortion").performScrollTo().performClick()
        app.runOnIdle {
            org.junit.Assert.assertEquals(9.0,saved!!.value,0.0)
            org.junit.Assert.assertEquals(25.0,saved!!.portionGrams!!,0.0)
            val c=calculate(food,saved!!)
            org.junit.Assert.assertEquals(225.0,c.grams!!,0.0)
            org.junit.Assert.assertEquals(642.3975,c.nutrients.kcal!!,0.001)
        }
    }

    private fun captureReport(name: String) {
        if (androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("captureReport") != "true") return
        app.waitForIdle()
        val bitmap = requireNotNull(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            context.openFileOutput(name,Context.MODE_PRIVATE).use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
            }
        } finally {
            bitmap.recycle()
        }
    }

    @Test fun nutritionReportSeparatesPartialFibreAndMissingDays() {
        val date=LocalDate.of(2026,1,2)
        val entries=(0..6).map { i ->
            val day=date.minusDays(i.toLong()).toString()
            DiaryEntry("$i","a","Test",Quantity(100.0,Measure.GRAMS),100.0,
                Nutrients(1350.0+(i*357)%900,fiber=if(i==1)null else 12.0+i),instant=day+"T10:00:00Z",zoneId="UTC",localDate=day)
        }
        val snapshot=UserSnapshot(entries=entries,goals=listOf(DailyGoals("2025-12-01",1900.0)))
        scenario=ActivityScenario.launch(MainActivity::class.java)
        scenario!!.onActivity { activity -> activity.setContent {
            MaterialTheme { androidx.compose.material3.Surface {
                az.healthchecker.ui.dashboard.NutritionDetails(snapshot,date.toString())
            } }
        } }
        waitTag("nutritionDetails")
        app.onNodeWithTag("nutritionDetails").performClick()
        waitTag("coverage")
        app.onNodeWithTag("coverage").assertTextContains("7/7",substring=true)
        app.onNodeWithTag("dailyPlot").performTouchInput { click(center) }
        app.onNodeWithTag("plotValue").assertTextContains("1521",substring=true)
        captureReport("chart.png")
        app.onNodeWithTag("metric-FIBRE").performClick()
        app.onNodeWithTag("coverage").assertTextContains("6/7",substring=true)
        app.onNodeWithTag("range30").performClick()
        app.onNodeWithTag("coverage").assertTextContains("6/30",substring=true)
        app.onNodeWithText("?").performScrollTo().assertIsDisplayed()
        captureReport("table.png")
    }
}
