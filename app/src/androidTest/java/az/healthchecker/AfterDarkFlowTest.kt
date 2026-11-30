package az.healthchecker
import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The After Dark theme: chosen in Appearance, its own overview, kept after a restart, and gone again with a colour. */
class AfterDarkFlowTest {
    @get:Rule val app=createEmptyComposeRule()
    private var scenario:ActivityScenario<MainActivity>?=null
    private val context get()=ApplicationProvider.getApplicationContext<Context>()
    private fun clearLook(){kotlinx.coroutines.runBlocking{az.healthchecker.data.SettingsRepository(context).appearance(az.healthchecker.domain.Appearance())}}
    @Before fun reset(){context.deleteDatabase("healthchecker.db");context.getSharedPreferences("app",Context.MODE_PRIVATE).edit().clear().commit();clearLook()}
    @After fun close(){scenario?.close();clearLook()}
    private fun launch(){scenario?.close();scenario=ActivityScenario.launch(MainActivity::class.java)}
    private fun waitText(text:String,timeout:Long=90000)=app.waitUntil(timeout){app.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()}
    private fun waitTag(tag:String,timeout:Long=90000)=app.waitUntil(timeout){app.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
    private fun openAppearance(){
        app.onNodeWithText("Профиль").performClick()
        app.onNodeWithTag("open-profile-look").performScrollTo().performClick()
        app.onNodeWithTag("openAppearance").performScrollTo().performClick()
        waitTag("theme-afterdark")
    }
    private fun backToOverview(){app.onNodeWithContentDescription("Назад").performClick();app.onNodeWithContentDescription("Назад").performClick();app.onNodeWithText("Обзор").performClick()}

    @Test fun afterDarkIsChosenShapesTheOverviewSurvivesARestartAndAColourTakesItAway() {
        launch();waitText("Начать без расчёта");app.onNodeWithText("Начать без расчёта").performClick();waitText("Обзор")
        // The standard look first: no neon title, the watch card in place.
        app.onAllNodesWithTag("neonTitle").assertCountEquals(0)
        openAppearance()
        app.onNodeWithTag("theme-afterdark").performScrollTo().assertIsNotSelected().performClick()
        app.waitUntil(10000){runCatching{app.onNodeWithTag("theme-afterdark").assertIsSelected()}.isSuccess}
        app.onNodeWithTag("appearanceNow").assertTextContains("After Dark",substring=true)
        backToOverview()
        // The neon "Today" sign, weight and food, then the four day tiles before the week.
        waitTag("neonTitle")
        app.onNodeWithTag("overviewList").performScrollToNode(hasTestTag("dayTiles"))
        listOf("dayTile-steps","dayTile-pulse","dayTile-sleep","dayTile-workouts").forEach{app.onNodeWithTag(it).assertExists()}
        // Each tile names its figure and says what it is or why it is missing (watch off, still syncing, no data).
        app.onNodeWithTag("dayTile-pulse").assert(hasText("Пульс",substring=true)).assert(hasText("уд/мин",substring=true) or hasText("Часы не подключены",substring=true) or hasText("Нет данных",substring=true) or hasText("Ждём данные",substring=true))
        // Food details still open from the food card and close again.
        app.onNodeWithTag("energyCard").performScrollTo().performClick()
        waitTag("energySheet");app.onNodeWithTag("closeEnergy").performClick()
        app.waitUntil(10000){app.onAllNodesWithTag("energySheet").fetchSemanticsNodes().isEmpty()}
        // A tap on a week bar shows that day.
        val today=java.time.LocalDate.now().toString()
        app.onNodeWithTag("overviewList").performScrollToNode(hasTestTag("weekBar-$today"))
        app.onNodeWithTag("weekBar-$today").performClick()
        app.onNodeWithTag("weekTip").assertTextContains("нет записей",substring=true)
        // A new start keeps the theme.
        launch();waitTag("neonTitle")
        // Choosing a colour brings the usual overview back.
        openAppearance()
        app.onNodeWithTag("palette-ocean").performScrollTo().performClick()
        app.waitUntil(10000){runCatching{app.onNodeWithTag("theme-afterdark").assertIsNotSelected()}.isSuccess}
        backToOverview()
        waitTag("watchCard")
        app.onAllNodesWithTag("neonTitle").assertCountEquals(0)
        app.onAllNodesWithTag("dayTiles").assertCountEquals(0)
    }
}
