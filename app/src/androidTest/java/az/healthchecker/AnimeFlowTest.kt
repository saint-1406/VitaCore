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

/** The anime layout: chosen in Appearance, its own overview with the mascot, kept after a restart, gone with a colour. */
class AnimeFlowTest {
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
        waitTag("layout-anime")
    }
    private fun backToOverview(){app.onNodeWithContentDescription("Назад").performClick();app.onNodeWithContentDescription("Назад").performClick();app.onNodeWithText("Обзор").performClick()}

    @Test fun animeLayoutShowsTheMascotSurvivesARestartAndStandardTakesItAway() {
        launch();waitText("Начать без расчёта");app.onNodeWithText("Начать без расчёта").performClick();waitText("Обзор")
        app.onAllNodesWithTag("animeTitle").assertCountEquals(0)
        openAppearance()
        app.onNodeWithTag("layout-anime").performScrollTo().assertIsNotSelected().performClick()
        app.waitUntil(10000){runCatching{app.onNodeWithTag("layout-anime").assertIsSelected()}.isSuccess}
        // The default mint gives way to the Sakura colour.
        app.onNodeWithTag("appearanceNow").assertTextContains("Сакура",substring=true)
        app.onNodeWithContentDescription("Назад").performClick();app.onNodeWithContentDescription("Назад").performClick()
        app.onNodeWithTag("animeTab-0").performClick()
        // The manga title, the mascot greeting the empty day, the candy bar and the four sticker tiles.
        waitTag("animeTitle")
        // Greetings are randomised. Check the clickable bubble and its actual text child.
        app.onNodeWithTag("mascotBubble").assertHasClickAction()
        app.onNodeWithTag("mascotMessage",useUnmergedTree=true).assertIsDisplayed()
        app.onNodeWithTag("animeBar",useUnmergedTree=true).assertExists()
        app.onNodeWithTag("overviewList").performScrollToNode(hasTestTag("dayTiles"))
        listOf("dayTile-steps","dayTile-pulse","dayTile-sleep","dayTile-workouts").forEach{app.onNodeWithTag(it).assertExists()}
        // A glass of water changes what the mascot says.
        app.onNodeWithTag("overviewList").performScrollToNode(hasTestTag("waterButton"))
        app.onNodeWithTag("waterButton").performClick()
        app.onNodeWithTag("overviewList").performScrollToNode(hasTestTag("mascotBubble"))
        app.waitUntil(30000){runCatching{app.onNodeWithTag("waterLine",useUnmergedTree=true).assertTextContains("250",substring=true)}.isSuccess}
        app.onNodeWithTag("mascotBubble").performClick()
        app.onNodeWithTag("mascotMessage",useUnmergedTree=true).assertIsDisplayed()
        // A new start keeps the theme.
        launch();waitTag("animeTitle")
        openAppearance()
        app.onNodeWithTag("layout-standard").performScrollTo().performClick()
        app.waitUntil(10000){runCatching{app.onNodeWithTag("layout-anime").assertIsNotSelected()}.isSuccess}
        backToOverview()
        app.onAllNodesWithTag("animeNavBar").assertCountEquals(0)
        waitTag("watchCard")
        app.onAllNodesWithTag("animeTitle").assertCountEquals(0)
        app.onAllNodesWithTag("mascotBubble").assertCountEquals(0)
    }
}
