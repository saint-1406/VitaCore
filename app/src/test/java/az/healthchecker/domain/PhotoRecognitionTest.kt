package az.healthchecker.domain

import org.junit.Assert.*
import org.junit.Test

class PhotoRecognitionTest {
    @Test fun labelKeepsDecimalsAndDoesNotConfuseEnergyUnitsOrSugar(){
        val r=interpretPhoto(null,"Йогурт 2,5%\nПищевая ценность на 100 г\n350 кДж / 83 ккал\nБелки 4,5 г\nЖиры 2,5 г\nУглеводы 10,6 г\nСахар 8 г")
        assertEquals(LabelReading("Йогурт 2,5%",Nutrients(83.0,4.5,2.5,10.6),100.0,false),r.label)
        assertFalse(r.receipt)
    }
    @Test fun liquidAndServingLabels(){
        val milk=parseLabel("Süd\nHər 100 ml\nEnerji 61 kkal\nZülal 3.2 q\nYağ 3.5 q\nKarbohidratlar 4.2 q")!!
        assertEquals(LabelReading("Süd",Nutrients(61.0,3.2,3.5,4.2),100.0,true),milk)
        val bar=parseLabel("Bar\nServing size 50 g\nCalories 240\nProtein 10g\nTotal fat 12g\nSaturated fat 5g\nTotal carbohydrates 23g")!!
        assertEquals(Nutrients(480.0,20.0,24.0,46.0),labelPerHundred(bar.nutrients,bar.amount!!))
    }
    @Test fun unknownBasisAndMultipleColumnsRequireReview(){
        val unknown=parseLabel("Chocolate\n220 kcal\nProtein 15%\nFat <1g")!!
        assertNull(unknown.amount)
        assertEquals(Nutrients(220.0),unknown.nutrients)
        val ambiguous=parseLabel("Per 100 g per serving 50 g\n200 kcal 100 kcal\nFat 10 g 5 g\nProtein 2 g")!!
        assertNull(ambiguous.amount)
        assertEquals(Nutrients(),ambiguous.nutrients)
        assertThrows(IllegalArgumentException::class.java){labelPerHundred(Nutrients(250.0),10.0)}
    }
    @Test fun identicalReceiptLinesCanBeSelectedSeparately(){
        assertEquals(listOf("BANANA","BANANA"),interpretPhoto(null,"BANANA 1.00\nBANANA 1.00\nTOTAL 2.00").items)
    }
    @Test fun receiptDoesNotTurnMoneyIntoGrams() {
        val result=interpretPhoto(null,"1. Süd 1L 2.30\nПомидоры 1,25 кг 4,50\nCəmi 6.80 AZN\nTOTAL 6.80","apple")
        assertTrue(result.receipt)
        assertNull(result.visual)
        assertEquals(listOf("Süd","Помидоры"),result.items)
    }
    @Test fun receiptLinkIsNotOpenedOrAssumedToContainItems() {
        val result=interpretPhoto("https://e-kassa.gov.az/check?id=123","")
        assertTrue(result.receipt)
        assertTrue(result.items.isEmpty())
        assertFalse(interpretPhoto("https://example.org","").receipt)
    }
    @Test fun duplicateLinesAndBlankImages() {
        assertEquals(listOf("Milk"),interpretPhoto(null,"Milk\nMILK\n1234").items)
        assertEquals(PhotoReading(),interpretPhoto(null,""))
    }
    @Test fun equivalentGramsVolumeAndPiecesHaveSameNutrition() {
        val food=Food("test","Test",per100g=Nutrients(120.0,4.0,6.0,10.0,1.5),density=1.2)
        val expected=CalculatedPortion(150.0,Nutrients(180.0,6.0,9.0,15.0,2.25))
        for(q in listOf(Quantity(125.0,Measure.ML),Quantity(150.0,Measure.GRAMS),Quantity(2.5,Measure.PIECES,60.0))) {
            assertEquals(expected,calculate(food,q))
        }
        assertThrows(IllegalArgumentException::class.java){calculate(food,Quantity(Double.MIN_VALUE,Measure.GRAMS))}
        assertThrows(IllegalArgumentException::class.java){calculate(food.copy(per100g=Nutrients(Double.MAX_VALUE)),Quantity(500.0,Measure.GRAMS))}
    }
}