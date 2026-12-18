package az.healthchecker.domain

import org.junit.Assert.*
import org.junit.Test

class PhotoRecognitionTest {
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