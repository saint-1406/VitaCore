package az.healthchecker.catalog
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import az.healthchecker.domain.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class) @Config(sdk=[34])
class CatalogImporterTest {
    private val catalog by lazy{CatalogImporter(ApplicationProvider.getApplicationContext<Context>())}
    private fun ids(query:String,custom:List<Food> = emptyList())=catalog.search(query,custom).map{it.id}
    @Test fun bakuPizzaSizesAndNutrition() {
        val menu=catalog.foods.filter{it.id.startsWith("local:pizza-")}
        assertEquals(194,menu.distinctBy{it.id}.size)
        assertEquals(194,menu.distinctBy{it.name}.size)
        assertTrue("local:pizza-papa-classic-pepperoni-23" in ids("papa jons pepperoni 23"))
        assertTrue("local:pizza-mizza-marqarita-25" in ids("пицца мицца маргарита 25"))
        assertTrue("local:pizza-dodo-pepperoni-30" in ids("додо пепперони"))
        assertEquals(550.0,catalog.byId("local:pizza-dodo-pepperoni-30")!!.portions.first().grams,0.0)
        menu.forEach { f ->
            val (whole,slice)=f.portions
            val q=Quantity(whole.grams/slice.grams,Measure.PIECES,slice.grams)
            assertEquals(f.per100g.kcal!!*whole.grams/100,calculate(f,q).nutrients.kcal!!,0.001)
            assertTrue(f.source.contains("FNDDS"))
        }
    }

    @Test fun cookedPizzaKeepsNutritionAcrossSlices() {
        val parts=listOf("usda:169761" to 160,"usda:173647" to 100,"usda:170846" to 120)
            .map{(id,g)->ingredientOf(catalog.byId(id)!!,Quantity(g.toDouble(),Measure.GRAMS))}
        val pizza=buildDish("custom:dish:test","Test",Recipe(parts,320.0,8,"pizza"))
        val two=calculate(pizza,Quantity(2.0,Measure.PIECES,pizza.portions.last().grams))
        assertEquals(80.0,two.grams!!,0.001)
        assertEquals(parts.sumOf{it.nutrients.kcal!!}/4,two.nutrients.kcal!!,0.001)
        assertEquals(parts.sumOf{it.nutrients.protein!!}/4,two.nutrients.protein!!,0.001)
    }

    @Test fun bakuMenuKeepsOfficialServingSizesAndNulls() {
        val menu=catalog.foods.filter{it.id.startsWith("mcdaz:")}
        assertEquals(181,menu.size)
        assertEquals(128,menu.distinctBy{it.id.split(":")[1]}.size)
        assertEquals(181,menu.distinctBy{it.name}.size)
        assertEquals(79,menu.count{it.servingMl!=null})
        assertEquals(8,menu.count{it.perServing?.kcal==null})
        assertEquals(141,menu.count{it.perServing?.run{kcal!=null && protein!=null && fat!=null && carbs!=null}==true})
        assertTrue(ids("макдональдс фри").containsAll(listOf("mcdaz:41:S","mcdaz:41:XL")))
        assertTrue("mcdaz:29:9pc" in ids("наггетсы 9"))
        assertTrue("mcdaz:89:300ml" in ids("mcdonalds latte 300"))
        assertFalse("usda:170720" in ids("big mac"))
        assertNotNull(catalog.byId("usda:170720"))
        assertFalse("fndds:2706916" in ids("big mac"))
        assertNotNull(catalog.byId("fndds:2706916"))
        assertEquals(181,catalog.search("макдональдс",emptyList(),limit=200).count{it.perServing!=null})
        val entries=menu.map { f ->
            assertNull(f.density)
            assertEquals(Nutrients(),f.per100g)
            assertThrows(IllegalArgumentException::class.java){calculate(f,Quantity(100.0,Measure.GRAMS))}
            makeEntry(java.util.UUID.randomUUID().toString(),f,Quantity(1.0,Measure.SERVINGS),
                "2026-12-18",null,java.time.Instant.EPOCH,java.time.ZoneOffset.UTC).also{
                assertNull(it.grams)
                assertEquals(f.perServing,it.nutrients)
            }
        }
        val snapshot=UserSnapshot(entries=entries)
        val codec=az.healthchecker.backup.BackupCodec
        assertEquals(snapshot,codec.decode(codec.encode(snapshot)))
        assertFalse(summarize(entries).kcal.complete)
        assertEquals(400.0,entries.single{it.foodId=="mcdaz:74:400ml"}.waterMl,0.0)
        assertEquals(Nutrients(289.1,16.0,9.78,34.89),catalog.byId("mcdaz:10")!!.perServing)
        assertEquals(62.95,catalog.byId("mcdaz:196")!!.perServing!!.fat!!,0.0)
        assertEquals(492.2,calculate(catalog.byId("mcdaz:41:L")!!,Quantity(2.0,Measure.SERVINGS)).nutrients.kcal!!,0.001)
    }
    @Test fun barcodeLookupUsesCuratedStoreCardsAndWithholdsQuarantinedNutrition() {
        val noodles=catalog.byBarcode("4607065580728")!!
        assertEquals("store:04607065580728",noodles.id)
        assertTrue(noodles.name.startsWith("Макароны"))
        assertEquals(418.0,noodles.per100g.kcal!!,0.0)
        assertNull(catalog.byBarcode("4607065714086"))
        assertTrue(catalog.byId("store:04607065714086")!!.hidden)
        assertNull(catalog.byId("store:04607065714086")!!.per100g.kcal)
        assertEquals("supp:grassberg-omega3-premium-1200",catalog.byBarcode("5060244091726")!!.id)
    }
    @Test fun hiddenReferenceFoodsResolveButAreNotOffered() {
        // Baby food, near-identical American meat cuts and Alaska Native foods stay readable for old records only.
        listOf("usda:173487","usda:171215","usda:169794").forEach{id->assertTrue(id,catalog.byId(id)!!.hidden)}
        assertFalse(ids("медведь").contains("usda:169794"));assertTrue(ids("babyfood gerber").isEmpty())
        assertTrue(catalog.foods.count{!it.hidden}>9000)
        assertEquals("Ананас, свежий, все сорта",catalog.byId("usda:169124")!!.name)
    }
    @Test fun everydayDishesFromBakuAndPreparedFoodsAreFound() {
        listOf("плов","şah plov","долма","dolma","дюшбара","кутаб","qutab","борщ","пельмени","лаваш","təndir","шаурма","пахлава","шекербура","довга","айран","сырники","оливье")
            .forEach{q->assertTrue(q,ids(q).any{it.startsWith("local:dish-")})}
        assertTrue(ids("латте").contains("fndds:2710386"))
        assertTrue(ids("кефир 2,5").contains("local:typical-kefir-2-5"));assertTrue(ids("творог 5").contains("local:typical-tvorog-5"))
        assertTrue(ids("aktivia").any{it.startsWith("store:")})
        assertTrue(catalog.foods.count{it.id.startsWith("store:")}>500)
        assertTrue(ids("пицца пепперони").contains("fndds:2708639"))
        catalog.foods.filter{it.id.startsWith("local:dish-")}.forEach{assertTrue(it.id,it.per100g.kcal!!>0&&it.portions.isNotEmpty())}
    }
    @Test fun bundledCatalogHasSourcedFoodsAndWater() {
        assertTrue(catalog.foods.size>12000);assertEquals(catalog.foods.size,catalog.foods.map{it.id}.toSet().size)
        val water=catalog.foods.single{it.isWater && it.perServing==null};assertEquals("usda:173647",water.id);assertEquals(1.0,water.density!!,0.0)
    }
    @Test fun azerbaijaniAndRussianSpellingsFindTheSameEgg() {
        listOf("yumurta","YUMURTA","вареное яйцо","варёное яйцо").forEach{assertTrue(it,"usda:173424" in ids(it))}
        assertTrue("usda:171284" in ids("QATIQ"))
    }
    @Test fun azerbaijaniDrinksAndSpiritBrandsAreFound() {
        assertTrue("local:alco-beer-xirdalan-original" in ids("хырдалан"));assertTrue("local:alco-beer-tuborg-green" in ids("tuborg"))
        assertTrue("fndds:2710699" in ids("hennessy"));assertTrue("fndds:2710700" in ids("jameson"));assertTrue("fndds:2710704" in ids("absolut"))
        assertTrue("local:alco-rum-cola" in ids("куба либре"));assertTrue("local:drink-pepsi" in ids("пепси"))
        assertTrue("local:drink-coca-cola" in ids("кока-кола"));assertTrue("local:drink-fanta-orange" in ids("фанта"));assertTrue("local:drink-sprite" in ids("спрайт"));assertTrue("local:drink-fanta-duchess" in ids("дюшес"))
        // Drinks open in millilitres: the catalog gives them a density of 1 g/ml.
        assertEquals(1.0,catalog.byId("local:alco-beer-xirdalan-original")!!.density!!,0.0)
    }
    @Test fun rawAndCookedOatsStaySeparate() { val oats=ids("овсяные хлопья");assertTrue("usda:173904" in oats);assertFalse(catalog.foods.single{it.id=="usda:173904"}.name==catalog.foods.single{it.id=="usda:173905"}.name) }
    @Test fun everyFoodHasRussianAndEnglishNames() {
        val cyrillic=Regex("[а-яё]",RegexOption.IGNORE_CASE)
        catalog.foods.forEach{f->assertTrue(f.id,cyrillic.containsMatchIn(f.name));assertFalse(f.id,f.nameEn.isNullOrBlank());f.portions.forEach{p->assertFalse(f.id,p.nameEn.isNullOrBlank())}}
        assertTrue(catalog.foods.count{it.per100g.fiber!=null}>11000)
    }
    @Test fun searchWorksInBothLanguagesWithEverydayFoodsFirst() {
        assertTrue("usda:173424" in ids("boiled egg"));assertTrue("usda:173424" in ids("hard-boiled eggs"))
        assertEquals("usda:171478",ids("грудка варёная").first());assertEquals("usda:171478",ids("отварная куриная грудка").first())
        assertTrue(ids("эспрессо").take(3).containsAll(listOf("usda:171891","local:espresso-double")))
        assertEquals("local:espresso-double",ids("эспрессо двойной").first())
        assertTrue(ids("avocado").first().let{catalog.byId(it)!!.name.startsWith("Авокадо")})
        assertTrue(ids("говядина").isNotEmpty()&&ids("beef").isNotEmpty())
    }
    @Test fun bakuRestaurantDishesKeepTheGivenNumbers() {
        val khinkali=catalog.byId("local:xengel-soyutma")!!
        val one=calculate(khinkali,Quantity(1.0,Measure.PIECES,85.0)).nutrients
        assertEquals(170.0,one.kcal!!,0.01);assertEquals(7.8,one.protein!!,0.01);assertEquals(6.3,one.fat!!,0.01);assertTrue(one.carbs!!>15&&one.fiber!!>0)
        val tenderloin=calculate(catalog.byId("local:can-eti-nar-qovurma")!!,Quantity(325.0,Measure.GRAMS)).nutrients
        assertEquals(550.0,tenderloin.kcal!!,0.1);assertEquals(48.0,tenderloin.protein!!,0.1);assertEquals(30.0,tenderloin.fat!!,0.1)
        assertEquals(60.0,calculate(catalog.byId("local:tempura-krevetka")!!,Quantity(1.0,Measure.PIECES,25.0)).nutrients.kcal!!,0.01)
        assertEquals(171.0,calculate(catalog.byId("local:puste-antep")!!,Quantity(30.0,Measure.GRAMS)).nutrients.kcal!!,0.01)
        assertEquals(140.0,calculate(catalog.byId("local:sosiska-assorti")!!,Quantity(50.0,Measure.GRAMS)).nutrients.kcal!!,0.01)
        listOf("xəngəl","хинкали","Can əti nar qovurma","düşbərə","дюшбара","popkorn","темпура","sosiska","püstə","фисташки антеп").forEach{q->assertTrue(q,ids(q).any{it.startsWith("local:")})}
    }
    @Test fun sushiPiecesKeepTheGivenEstimates() {
        fun piece(id:String):Nutrients { val f=catalog.byId(id)!!;return calculate(f,Quantity(1.0,Measure.PIECES,f.portions.first().grams)).nutrients }
        // Middle of the user's ranges per piece; fat is what the energy leaves after protein and carbohydrate.
        val philadelphia=piece("local:sushi-philadelphia")
        assertEquals(57.5,philadelphia.kcal!!,0.01);assertEquals(2.5,philadelphia.protein!!,0.01);assertEquals(6.0,philadelphia.carbs!!,0.01)
        assertEquals((57.5-4*2.5-4*6.0)/9,philadelphia.fat!!,0.01)
        assertEquals(30.0,piece("local:sushi-sake-maki").kcal!!,0.01);assertEquals(80.0,piece("local:sushi-hot-salmon").kcal!!,0.01)
        assertEquals(45.0,piece("local:sushi-chuka").kcal!!,0.01);assertEquals(1.0,piece("local:sushi-chuka").protein!!,0.01)
        // A whole roll is eight pieces.
        val roll=catalog.byId("local:sushi-california")!!
        assertEquals(8*50.0,calculate(roll,Quantity(1.0,Measure.PIECES,roll.portions[1].grams)).nutrients.kcal!!,0.1)
        assertEquals(32,catalog.foods.count{it.id.startsWith("local:sushi-")})
        catalog.foods.filter{it.id.startsWith("local:sushi-")}.forEach{assertNotNull(it.id,it.per100g.fiber);assertTrue(it.id,it.common)}
    }
    @Test fun sushiIsFoundInRussianEnglishAndAzerbaijani() {
        assertEquals("local:sushi-philadelphia",ids("филадельфия").first());assertEquals("local:sushi-philadelphia",ids("filadelfiya").first())
        assertEquals("local:sushi-california",ids("kaliforniya").first());assertEquals("local:sushi-hot-ebi",ids("горячий эби").first())
        assertTrue(ids("суши").take(20).all{it.startsWith("local:sushi-")})
        assertTrue(ids("ролл").first().startsWith("local:sushi-"))
        listOf("гункан","сашими лосось","нигири","маки","tekka","мисо суп","чука").forEach{q->assertTrue(q,ids(q).first().startsWith("local:sushi-"))}
        assertEquals("usda:174277",ids("соевый соус").first());assertEquals("usda:171831",ids("васаби").first())
    }
    @Test fun kfcItemsKeepTheOfficialEnergyAndAreFoundInEveryLanguage() {
        fun portion(id:String,index:Int=0):Nutrients { val f=catalog.byId(id)!!;return calculate(f,Quantity(1.0,Measure.PIECES,f.portions[index].grams)).nutrients }
        // KFC Ukraine's published weight and energy are kept; fat is what protein and carbohydrate leave.
        val sanders=portion("local:kfc-sanders-original")
        assertEquals(470.2,sanders.kcal!!,0.5);assertEquals((sanders.kcal!!-4*sanders.protein!!-4*sanders.carbs!!)/9,sanders.fat!!,0.05)
        assertEquals(512.0,portion("local:kfc-twister-original").kcal!!,0.5)
        fun ninePieces(id:String):Nutrients { val f=catalog.byId(id)!!;return calculate(f,Quantity(9.0,Measure.PIECES,f.portions.first().grams)).nutrients }
        assertEquals(3*214.13,ninePieces("local:kfc-wings-spicy").kcal!!,2.0)
        assertEquals(3*255.2,ninePieces("local:kfc-strips-spicy").kcal!!,2.0)
        assertEquals(55,catalog.foods.count{it.id.startsWith("local:kfc-")})
        catalog.foods.filter{it.id.startsWith("local:kfc-")}.forEach{assertNotNull(it.id,it.per100g.fiber);assertTrue(it.id,it.common);assertTrue(it.id,it.source.contains("kfc.az"))}
        // Receipt names in Azerbaijani, menu names in Russian and English.
        listOf("tvister acılı" to "local:kfc-twister-spicy","sanders burger acılı" to "local:kfc-sanders-spicy","tauer burger" to "local:kfc-tower-original",
            "dabl krispi" to "local:kfc-double-crispy-original","qanad acılı" to "local:kfc-wings-spicy","sarımsaqlı sous" to "local:kfc-sauce-garlic",
            "pendirli sous" to "local:kfc-sauce-cheese","стрипсы острые" to "local:kfc-strips-spicy","боксмастер" to "local:kfc-boxmaster-original",
            "böyük fri" to "local:kfc-fries","картофель фри kfc" to "local:kfc-fries","freşer burger" to "local:kfc-fresher-burger-original").forEach{(q,id)->assertTrue("$q → ${ids(q).take(5)}",id in ids(q).take(3))}
    }
    @Test fun everyFoodIsOnAShelfAndShelvesNarrowTheSearch() {
        assertTrue(catalog.foods.all{FoodCategory.of(it.category)!=null})
        FoodCategory.entries.filter{it!=FoodCategory.SUPPLEMENTS}.forEach{c->assertTrue(c.id,catalog.search("",emptyList(),category=c).size==50)}
        // The vitamins shelf holds the label-copied supplements, and the user's own vitamins join it.
        assertEquals(SUPPLEMENT_CATALOG.map{it.id}.toSet(),catalog.search("",emptyList(),category=FoodCategory.SUPPLEMENTS).map{it.id}.toSet())
        val ownPill=Food("custom:d3","Витамин D3",per100g=Nutrients(0.0),portions=listOf(Portion("Таблетка",1.0)),supplement=Supplement())
        assertTrue("custom:d3" in catalog.search("",listOf(ownPill),category=FoodCategory.SUPPLEMENTS).map{it.id})
        assertTrue("supp:grassberg-omega3-premium-1200" in catalog.search("омега 3",emptyList()).take(5).map{it.id})
        fun shelf(c:FoodCategory,q:String="")=catalog.search(q,emptyList(),category=c).map{it.id}
        assertTrue(shelf(FoodCategory.FAST_FOOD).take(20).all{catalog.byId(it)!!.common});assertTrue(shelf(FoodCategory.FAST_FOOD).take(20).count{it.startsWith("local:kfc-")}>=10)
        assertTrue("local:kfc-twister-spicy" in shelf(FoodCategory.FAST_FOOD,"твистер"))
        assertTrue("local:espresso-double" in shelf(FoodCategory.COFFEE,"эспрессо"))
        assertTrue(shelf(FoodCategory.ALCOHOL,"вино").isNotEmpty());assertTrue(shelf(FoodCategory.COFFEE,"вино").none{catalog.byId(it)!!.name.contains("Вино")})
        assertTrue("usda:173647" in shelf(FoodCategory.DRINKS,"вода"))
        assertEquals("ingredients",catalog.byId("usda:171009")!!.category)  // mayonnaise
        assertEquals("dairy",catalog.byId("local:typical-kefir-1")!!.category)
        // The user's own foods have no shelf: they stay under "All" and "My foods".
        val own=Food("custom:1","Мой твистер",per100g=Nutrients(200.0))
        assertFalse("custom:1" in catalog.search("твистер",listOf(own),category=FoodCategory.FAST_FOOD).map{it.id})
        assertTrue("custom:1" in catalog.search("твистер",listOf(own)).map{it.id})
        // Favourites keep the shelf too.
        assertEquals(listOf("local:kfc-fries"),catalog.search("",emptyList(),filter=FoodFilter.FAVORITES,favorites=setOf("local:kfc-fries","usda:171009"),category=FoodCategory.FAST_FOOD).map{it.id})
    }
    @Test fun emptyQueryIsLimitedAndCustomFoodsComeFirst() {
        val custom=Food("custom:1","Лаваш Bakı",per100g=Nutrients(250.0))
        val result=ids("",listOf(custom));assertEquals(50,result.size);assertEquals("custom:1",result.first())
        assertTrue(ids("бессмыслица-xyz").isEmpty())
    }
    @Test fun favoritesAndOwnFoodsAreFilteredBeforeLimitingResults() {
        val last=catalog.foods.last()
        assertEquals(listOf(last.id),catalog.search("",emptyList(),limit=1,filter=FoodFilter.FAVORITES,favorites=setOf(last.id)).map{it.id})
        val own=Food("custom:one","Свой продукт",per100g=Nutrients(100.0))
        assertEquals(listOf(own),catalog.search("",listOf(own),filter=FoodFilter.OWN))
    }
}
