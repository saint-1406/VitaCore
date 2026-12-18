package az.healthchecker.domain
import org.junit.Assert.*
import org.junit.Test

class VolumeTest {
    private val n=Nutrients(42.0,0.0,0.0,10.6)
    private fun food(nameEn:String,category:String?,vararg portions:Portion)=Food("usda:x","Напиток",per100g=n,portions=portions.toList(),nameEn=nameEn,category=category)

    @Test fun volumePortionsGiveTheDensityAndIceOrPowderDosesAreSkipped() {
        val cola=food("Soft drink, cola","drinks",Portion("1 жидк. унция (30 мл) со льдом",20.0,"1 fl oz (with ice)"),
            Portion("1 жидк. унция (30 мл)",31.0,"1 fl oz"),Portion("1 банка (355 мл)",368.0,"1 can (12 fl oz)"))
        val d=densityFromPortions(cola)!!
        assertEquals(1.04,d,0.01)
        assertEquals(500.0,portionMl(Portion("1 бутылка (500 мл)",520.0,"1 bottle (16.9 fl oz or 500 ml)"))!!,0.01)
        assertEquals(29.57,portionMl(Portion("жидк. унция",30.0,"fl oz"))!!,0.01)
        assertNull(portionMl(Portion("Обычная порция на 30 мл напитка",5.0,"Guideline amount per fl oz of beverage")))
        val loaded=cola.withVolume()
        assertTrue(loaded.isDrink)
        // A can, not the one-ounce unit, is the usual serving.
        assertEquals(355.0,servingMl(loaded),0.5)
        assertEquals(100.0*d,calculate(loaded,Quantity(100.0,Measure.ML)).grams!!,0.01)
    }

    @Test fun readyDrinksWithoutVolumePortionsAreWaterLikeButPowdersAndFoodsGetNoMillilitres() {
        val redBull=food("Red Bull 355 ml","drinks").withVolume()
        assertEquals(1.0,redBull.density!!,0.0)
        assertEquals(250.0,servingMl(redBull),0.0)
        assertNull(food("Cocoa powder, not reconstituted","coffee",Portion("1 ст. ложка",5.4,"1 tbsp")).withVolume().density)
        assertNotNull(food("Hot chocolate / cocoa, dry mix , made with non-dairy milk","drinks").withVolume().density)
        assertNull(food("Bread, white","grains",Portion("ломтик",25.0,"slice")).withVolume().density)
        // Milk measured by the cup gets millilitres but still opens in grams: it is not on a drink shelf.
        val milk=food("Milk, whole","dairy",Portion("чашка",244.0,"cup (8 fl oz)")).withVolume()
        assertEquals(1.03,milk.density!!,0.01)
        assertFalse(milk.isDrink)
    }

    @Test fun ownDrinksAndWaterOpenInMillilitres() {
        assertTrue(WATER_FOOD.isDrink)
        assertEquals(250.0,servingMl(WATER_FOOD),0.0)
        val own=Food("custom:1","Компот",per100g=n,density=1.0,portions=listOf(Portion("Бутылка / порция",330.0,"Bottle / serving")))
        assertTrue(own.isDrink)
        assertEquals(330.0,servingMl(own),0.0)
        assertFalse(Food("custom:2","Сыр",per100g=n).isDrink)
    }
}
