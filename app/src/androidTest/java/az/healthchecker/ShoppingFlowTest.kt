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

/** The Shopping tab offline: a manual purchase, the food total, the budget and deletion; and the day streak card. */
class ShoppingFlowTest {
    @get:Rule val app=createEmptyComposeRule()
    private var scenario:ActivityScenario<MainActivity>?=null
    private val context get()=ApplicationProvider.getApplicationContext<Context>()
    private fun clearBudget(){kotlinx.coroutines.runBlocking{az.healthchecker.data.SettingsRepository(context).foodBudget(0.0)}}
    @Before fun reset(){context.deleteDatabase("healthchecker.db");context.getSharedPreferences("app",Context.MODE_PRIVATE).edit().clear().commit();clearBudget()}
    @After fun close(){scenario?.close();clearBudget()}
    private fun waitText(text:String,timeout:Long=90000)=app.waitUntil(timeout){app.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()}
    private fun waitTag(tag:String,timeout:Long=30000)=app.waitUntil(timeout){app.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}

    @Test fun manualPurchaseCountsAsFoodAndTheBudgetShowsWhatIsLeft() {
        scenario=ActivityScenario.launch(MainActivity::class.java)
        waitText("Начать без расчёта");app.onNodeWithText("Начать без расчёта").performClick();waitText("Обзор")
        // The streak card starts at zero and opens the achievements.
        waitTag("streakCard")
        app.onNodeWithTag("streakDays",useUnmergedTree=true).assertTextContains("0 дней",substring=true)
        app.onNodeWithTag("streakCard").performClick();waitTag("streakBig")
        app.onNodeWithTag("streaksList").performScrollToNode(hasTestTag("achievement-food"))
        app.onNodeWithContentDescription("Назад").performClick()

        app.onNodeWithText("Покупки").performClick();waitTag("shoppingFood")
        app.onNodeWithTag("shoppingFood").assertTextEquals("0.00 ₼")
        app.onNodeWithTag("addPurchase").performClick()
        app.onNodeWithTag("manualStore").performTextInput("Bazar")
        app.onNodeWithTag("manualAmount").performTextInput("12,50")
        app.onNodeWithTag("saveManualPurchase").performClick()
        app.waitUntil(10000){runCatching{app.onNodeWithTag("shoppingFood").assertTextEquals("12.50 ₼")}.isSuccess}
        app.onNodeWithTag("shoppingList").performScrollToNode(hasTestTag("purchaseRow"))
        app.onAllNodesWithTag("purchaseRow").assertCountEquals(1)

        app.onNodeWithTag("shoppingList").performScrollToNode(hasTestTag("budgetCard"))
        app.onNodeWithTag("budgetCard").performClick()
        app.onNodeWithTag("budgetInput").performTextInput("100")
        app.onNodeWithTag("budgetSave").performClick()
        app.waitUntil(30000){app.onAllNodesWithTag("budgetStatus",useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()}
        app.onNodeWithTag("budgetStatus",useUnmergedTree=true).assertTextEquals("В рамках бюджета")

        app.onNodeWithTag("shoppingList").performScrollToNode(hasTestTag("purchaseRow"))
        app.onNodeWithTag("purchaseRow").performClick()
        app.onNodeWithTag("deletePurchase").performClick()
        app.waitUntil(10000){runCatching{app.onNodeWithTag("shoppingFood").assertTextEquals("0.00 ₼")}.isSuccess}

        // A typed fiscal ID that is not one gives no Load button.
        app.onNodeWithTag("typeFiscalId").performClick()
        app.onNodeWithTag("fiscalIdInput").performTextInput("abc")
        app.onNodeWithTag("fiscalIdLoad").assertIsNotEnabled()
    }
}
