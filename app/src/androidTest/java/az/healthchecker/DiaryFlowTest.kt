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
class DiaryFlowTest {
    @get:Rule val app=createEmptyComposeRule()
    private var scenario:ActivityScenario<MainActivity>?=null
    // Each test starts from a fresh diary; relaunching closes the activity so data must come back from disk.
    @Before fun reset(){ApplicationProvider.getApplicationContext<Context>().deleteDatabase("healthchecker.db")}
    @After fun close(){scenario?.close()}
    private fun launch(){scenario?.close();scenario=ActivityScenario.launch(MainActivity::class.java)}
    private fun waitText(text:String,timeout:Long=90000)=app.waitUntil(timeout){app.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()}
    private fun skipOnboarding(){launch();waitText("Начать без расчёта");app.onNodeWithText("Начать без расчёта").performClick();waitText("Обзор")}
    private fun addFood(query:String,name:String,fill:()->Unit) {
        app.onNodeWithContentDescription("Добавить еду").performClick()
        app.onNodeWithTag("foodSearch").performTextInput(query)
        // Results sit in a lazy list and the catalog has grown: scroll to the food rather than expect it on screen.
        app.waitUntil(30000){runCatching{app.onNodeWithTag("foodResultsList").performScrollToNode(hasText(name))}.isSuccess}
        app.onAllNodesWithText(name).onFirst().performClick()
        fill()
        app.onNodeWithText("Добавить в дневник").performScrollTo().performClick()
        waitText("Записать еду")
    }
    /** Diary rows sit in a lazy list: scroll to one before looking at it. */
    private fun diary(text:String)=app.waitUntil(30000){runCatching{app.onNodeWithTag("diaryList").performScrollToNode(hasText(text,substring=true))}.isSuccess}
    @Test fun menuSizesStayDistinctInDiary() {
        skipOnboarding()
        app.onNodeWithText("Дневник").performClick()
        for(size in listOf("S","XL")){
            app.onNodeWithTag("diaryList").performScrollToNode(hasTestTag("logFoodButton"))
            addFood("макдональдс фри","Картофель Фри · $size · McDonald’s Баку"){
                app.onNodeWithTag("quantity").assert(hasText("1"))
                app.onNodeWithText("Граммы").assertDoesNotExist()
            }
        }
        val context=ApplicationProvider.getApplicationContext<Context>()
        val entries=kotlinx.coroutines.runBlocking{az.healthchecker.data.HealthRepository(context).exportSnapshot().entries}
        org.junit.Assert.assertEquals(mapOf("mcdaz:41:S" to 114.1,"mcdaz:41:XL" to 293.4),
            entries.associate{it.foodId to it.nutrients.kcal})
    }
    @Test fun drinksAreLoggedInMillilitres() {
        skipOnboarding()
        app.onNodeWithText("Дневник").performClick()
        // A catalog beer opens in millilitres at its can, 355 ml.
        app.onNodeWithContentDescription("Добавить еду").performClick()
        app.onNodeWithTag("foodSearch").performTextInput("пиво лёгкое")
        app.waitUntil(30000){runCatching{app.onNodeWithTag("foodResultsList").performScrollToNode(hasText("Пиво лёгкое (лайт)"))}.isSuccess}
        app.onAllNodesWithText("Пиво лёгкое (лайт)").onFirst().performClick()
        waitText("Миллилитры")
        app.onNodeWithText("Миллилитры").assertIsSelected()
        app.onNodeWithTag("quantity").assert(hasText("355"))
        app.onNodeWithText("Граммы").assertExists();app.onNodeWithText("Штуки").assertExists()
        app.onNodeWithContentDescription("Назад").performClick()
        // Local beer is found by its Latin name and opens at its 450 ml can: 450 ml × 37 kcal per 100 ml = 167 kcal.
        waitText("Записать еду");app.onNodeWithContentDescription("Добавить еду").performClick()
        app.onNodeWithTag("foodSearch").performTextInput("xirdalan original")
        app.waitUntil(30000){runCatching{app.onNodeWithTag("foodResultsList").performScrollToNode(hasText("Пиво Xırdalan Original"))}.isSuccess}
        app.onAllNodes(hasText("Пиво Xırdalan Original") and hasAnyAncestor(hasTestTag("foodResultsList"))).onFirst().performClick()
        waitText("Миллилитры");app.onNodeWithTag("quantity").assert(hasText("450"))
        waitText("167 ккал")
        app.onNodeWithContentDescription("Назад").performClick()
        // An own drink is copied per 100 ml: 40 kcal, a 330 ml bottle, 100 ml weighing 105 g.
        // Back from the amount form returns to the diary: open the search again.
        waitText("Записать еду");app.onNodeWithContentDescription("Добавить еду").performClick()
        waitText("Свой продукт по этикетке")
        app.onNodeWithText("Свой продукт по этикетке").performClick()
        app.onNodeWithTag("customDrink").performClick()
        app.onNodeWithText("Название и бренд").performTextInput("Морс домашний")
        app.onNodeWithText("Калории, ккал").performTextInput("40")
        app.onNodeWithText("Объём бутылки / порции, мл (необязательно)").performScrollTo().performTextInput("330")
        app.onNodeWithText("Вес 100 мл, г (необязательно, обычно ≈100)").performScrollTo().performTextInput("105")
        app.onNodeWithText("Сохранить продукт").performScrollTo().performClick()
        app.onNodeWithTag("foodSearch").performTextReplacement("Морс домашний")
        app.waitUntil(30000){runCatching{app.onNodeWithTag("foodResultsList").performScrollToNode(hasText("Морс домашний"))}.isSuccess}
        app.onAllNodes(hasText("Морс домашний") and hasAnyAncestor(hasTestTag("foodResultsList"))).onFirst().performClick()
        waitText("Объём, мл")
        app.onNodeWithText("Миллилитры").assertIsSelected()
        app.onNodeWithTag("quantity").assert(hasText("330"))
        // 330 ml × 40 kcal per 100 ml = 132 kcal, 346,5 g.
        waitText("132 ккал")
        app.onNodeWithText("Добавить в дневник").performScrollTo().performClick()
        waitText("Записать еду")
        diary("330 мл");app.onAllNodesWithText("330 мл",substring=true).onFirst().assertExists()
    }
    @Test fun eggsAndOatsSumEditAndSurviveRestart() {
        skipOnboarding()
        app.onNodeWithText("Дневник").performClick()
        addFood("yumurta","Яйцо куриное, варёное"){app.onNodeWithText("Штуки").performClick();app.onNodeWithTag("quantity").performTextReplacement("2")}
        addFood("овсяные хлопья сух","Овсяные хлопья, сухие"){app.onNodeWithTag("quantity").performTextReplacement("50")}
        diary("2 записи");app.onNodeWithText("2 записи").assertExists()
        app.onNodeWithText("Обзор").performClick()
        // 2 × 50 г яйца × 155/100 + 50 г хлопьев × 379/100 = 344,5 ккал.
        app.waitUntil(30000){runCatching{app.onNodeWithTag("kcalLine",useUnmergedTree=true).assertTextContains("345",substring=true)}.isSuccess}
        app.onNodeWithText("Дневник").performClick()
        app.onNodeWithTag("diaryList").performScrollToNode(hasContentDescription("Изменить запись: Овсяные хлопья, сухие"));app.onNodeWithContentDescription("Изменить запись: Овсяные хлопья, сухие").performClick()
        app.onNodeWithTag("quantity").performTextReplacement("100,0")
        app.onNodeWithText("Сохранить изменения").performScrollTo().performClick()
        waitText("Записать еду")
        diary("2 записи");app.onNodeWithText("2 записи").assertExists()
        launch()
        waitText("Обзор")
        app.waitUntil(30000){runCatching{app.onNodeWithTag("kcalLine",useUnmergedTree=true).assertTextContains("534",substring=true)}.isSuccess}
    }
    @Test fun deletedEntryCanBeRestored() {
        skipOnboarding()
        app.onNodeWithText("Дневник").performClick()
        diary("+250 мл воды");app.onNodeWithText("+250 мл воды").performClick()
        diary("Вода питьевая")
        // The button can end up half under the navigation bar after scrolling: press it through its action, not a touch.
        app.onNodeWithTag("diaryList").performScrollToNode(hasContentDescription("Удалить Вода питьевая"))
        app.onNodeWithContentDescription("Удалить Вода питьевая").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        waitText("Запись удалена")
        diary("0 записей");app.onNodeWithText("0 записей").assertExists()
        app.onNodeWithText("Отменить").performClick()
        diary("1 запись")
        app.onNodeWithText("Обзор").performClick()
        app.waitUntil(30000){runCatching{app.onNodeWithTag("waterLine",useUnmergedTree=true).assertTextContains("250",substring=true)}.isSuccess}
    }
    @Test fun profileKeepsInitialWeightAndManualGoal() {
        launch();waitText("Начать без расчёта")
        app.onNodeWithText("Возраст, лет").performScrollTo().performTextInput("30")
        app.onNodeWithText("Рост, см").performScrollTo().performTextInput("180")
        app.onNodeWithText("Текущий вес, кг").performScrollTo().performTextInput("80")
        app.onNodeWithText("Рассчитать и подставить калории").performScrollTo().performClick()
        app.onNodeWithText("Калории, ккал").assert(hasText("2136"))
        app.onNodeWithText("Сохранить и начать").performScrollTo().performClick()
        waitText("Обзор")
        app.waitUntil(30000){runCatching{app.onNodeWithTag("kcalLine",useUnmergedTree=true).assertTextContains("/ 2136",substring=true)}.isSuccess}
        app.onNodeWithText("Профиль").performClick()
        app.onNodeWithTag("open-profile-body").performScrollTo().performClick()
        app.onNodeWithText("Текущий вес, кг").performScrollTo().performTextReplacement("75")
        app.onNodeWithTag("saveBody").performScrollTo().performClick()
        waitText("Сохранено")
        launch();waitText("Обзор")
        app.onNodeWithText("Профиль").performClick()
        app.onNodeWithTag("open-profile-body").performScrollTo().performClick()
        app.onNodeWithText("Текущий вес, кг").assert(hasText("75"))
        app.onNodeWithText("Начальный вес: 80,0 кг").assertExists()
        // Saving the body never touches the goals.
        app.onNodeWithTag("back").performClick()
        app.onNodeWithTag("open-profile-targets").performScrollTo().performClick()
        app.onNodeWithText("Калории, ккал").assert(hasText("2136"))
    }
}
