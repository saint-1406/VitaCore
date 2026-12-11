package az.healthchecker.domain
import az.healthchecker.backup.BackupCodec
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class SupplementsTest {
    private val zone=ZoneId.of("Asia/Baku")
    private fun food(id:String)=SUPPLEMENT_CATALOG.first{it.id==id}
    private fun take(id:String,units:Double,date:String="2026-12-11",time:String="2026-12-11T05:00:00Z")=
        makeEntry(java.util.UUID.randomUUID().toString(),food(id),pillQuantity(food(id),units),date,null,Instant.parse(time),zone)

    @Test fun catalogSupplementsAreValidAndMarkedAsPills() {
        assertEquals(3,SUPPLEMENT_CATALOG.size)
        SUPPLEMENT_CATALOG.forEach{f->
            assertTrue(f.id.startsWith("supp:"));assertEquals(FoodCategory.SUPPLEMENTS.id,f.category);validateSupplement(f.supplement!!)
            // The same checks custom foods pass, so a copy saved by the user is accepted too.
            validateSnapshot(UserSnapshot(customFoods=listOf(f.copy(id="custom:"+f.id.removePrefix("supp:")))))
        }
        assertEquals(normalizeBarcode("5060244091726"),food("supp:grassberg-omega3-premium-1200").barcode)
        assertEquals(2.0,food("supp:doppelherz-glucosamin-curcuma").supplement!!.dose,0.0)
    }

    @Test fun entryKeepsThePillAndCountsUnits() {
        val e=take("supp:grassberg-omega3-premium-1200",1.0)
        assertNotNull(e.supplement);assertEquals(1.0,e.units(),1e-9);assertEquals(MealSlot.PILLS,mealSlot(e))
        // One capsule of fish oil is about 13 kcal; it still counts in the day.
        assertEquals(12.8,e.nutrients.kcal!!,0.1)
        validateSnapshot(UserSnapshot(entries=listOf(e)))
    }

    @Test fun substancesAddUpAcrossProducts() {
        val day=listOf(take("supp:doppelherz-glucosamin-curcuma",2.0),take("supp:doppelherz-system-fur-sie",1.0),take("supp:grassberg-omega3-premium-1200",1.0))
        val totals=substanceTotals(day).associateBy{it.name}
        assertEquals(10.0,totals.getValue("Витамин D").amount,1e-9);assertEquals(StrengthUnit.MCG,totals.getValue("Витамин D").unit);assertEquals(2,totals.getValue("Витамин D").products)
        assertEquals(10.0,totals.getValue("Цинк").amount,1e-9)
        assertEquals(200.0,totals.getValue("Витамин C").amount,1e-9)
        assertEquals(1000.0,totals.getValue("Глюкозамина сульфат").amount,1e-9)
        assertEquals(3,pillsOn(day).size)
    }

    @Test fun recentSupplementsAndFoodEntriesStayApart() {
        val pill=take("supp:doppelherz-system-fur-sie",1.0,"2026-12-01","2026-12-01T05:00:00Z")
        val bread=makeEntry(java.util.UUID.randomUUID().toString(),Food("custom:bread","Хлеб",per100g=Nutrients(250.0,8.0,2.0,50.0)),Quantity(50.0,Measure.GRAMS),"2026-12-10",null,Instant.parse("2026-12-10T08:00:00Z"),zone)
        val s=UserSnapshot(entries=listOf(pill,bread))
        assertEquals(listOf("supp:doppelherz-system-fur-sie"),s.recentSupplements("2026-12-11"))
        assertNull(bread.supplement)
        val review=s.yearReview(2026,zone)
        assertEquals(1,review.medicationIntakes);assertEquals(1,review.foodEntries)
    }

    @Test fun backupKeepsPills() {
        val e=take("supp:grassberg-omega3-premium-1200",1.0)
        val s=UserSnapshot(entries=listOf(e),customFoods=listOf(food("supp:doppelherz-system-fur-sie").copy(id="custom:fur-sie")))
        assertEquals(s,BackupCodec.decode(BackupCodec.encode(s)))
    }
}
