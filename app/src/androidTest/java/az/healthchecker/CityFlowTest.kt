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

class CityFlowTest {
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

    @Test fun urbanLayoutsSwitchAndPersist() {
        clearLook()
        kotlinx.coroutines.runBlocking {
            az.healthchecker.data.HealthRepository(context).finishOnboarding()
            az.healthchecker.data.SettingsRepository(context).appearance(az.healthchecker.domain.Appearance(mode="dark",seasonal=false))
        }
        launch()
        waitTag("waterButton")
        for(id in listOf("cyber","miami")){
            openAppearance()
            app.onNodeWithTag("layout-$id").performScrollTo().performClick()
            app.waitUntil(30000){runCatching{app.onNodeWithTag("layout-$id").assertIsSelected()}.isSuccess}
            app.onNodeWithContentDescription("Назад").performClick()
            app.onNodeWithContentDescription("Назад").performClick()
            app.onNodeWithTag("cityTab-0").performClick()
            waitTag("cityHeader")
            app.onNodeWithTag("waterButton").assertExists()
            app.waitForIdle()
            val registry=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
            if(androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("captureReport")=="true"){
                val shot=registry.uiAutomation.takeScreenshot()
                context.openFileOutput("$id.png",Context.MODE_PRIVATE).use { shot.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }
                shot.recycle()
            }
        }
        launch()
        waitTag("cityHeader")
        app.onNodeWithTag("cityTab-1").performClick()
        waitTag("diaryList")
    }
}
