package az.healthchecker.domain
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class YearReviewTest {
    private val n=Nutrients(500.0,30.0,10.0,50.0)
    private fun e(id:String,date:String,name:String="Плов",water:Double=0.0)=
        DiaryEntry(id,"f",name,Quantity(100.0,Measure.GRAMS),100.0,if(water>0)Nutrients() else n,water,"${date}T10:00:00Z","UTC",date)
    private fun w(id:String,date:String,sets:Int?=null,reps:Int?=null,load:Double?=null,name:String="Присед")=
        WorkoutEntry(id,"x",name,ExerciseKind.STRENGTH,emptyList(),sets,reps,null,load,10.0,5.0,70.0,50.0,"${date}T10:00:00Z","UTC",date)

    @Test fun countsOnlyTheChosenYear() {
        val snap=UserSnapshot(
            entries=listOf(e("a","2026-03-01"),e("b","2026-03-01",name="Чай"),e("c","2026-03-02"),e("old","2025-12-31"),e("wa","2026-03-02",water=2500.0)),
            goals=listOf(DailyGoals("2026-01-01",kcal=1000.0,waterMl=2000.0)),
            workouts=listOf(w("w1","2026-03-02",3,10,40.0),w("w2","2026-05-05",name="Планка")),
            steps=listOf(StepDay("2026-03-01",manual=12000),StepDay("2026-03-02",sensor=3000),StepDay("2025-06-01",manual=99999)),
            weights=listOf(WeightEntry("2026-01-10",80.0,"2026-01-10T08:00:00Z","UTC"),WeightEntry("2026-11-10",76.5,"2026-11-10T08:00:00Z","UTC")),
        )
        val r=snap.yearReview(2026,ZoneOffset.UTC)
        assertEquals(3,r.foodEntries);assertEquals(2,r.foodDays);assertEquals(1500.0,r.kcal,1e-9)
        assertEquals("Плов" to 2,r.topFoods.first())
        assertEquals(2500.0,r.waterMl,1e-9);assertEquals(1,r.waterGoalDays)
        // 1 March: 1000 kcal on a 1000 goal; 2 March: 500 kcal, outside 10%.
        assertEquals(1,r.goalDays)
        assertEquals(2,r.workoutDays);assertEquals(1200.0,r.liftedKg,1e-9)
        assertEquals(15000L,r.steps);assertEquals("2026-03-01" to 12000,r.bestStepDay)
        assertEquals(-3.5,r.weightChange!!,1e-9)
        // Active: 10 Jan, 1–2 Mar, 5 May, 10 Nov; the best run is 1–2 March.
        assertEquals(5,r.activeDays);assertEquals(2,r.bestStreak);assertEquals(3,r.topMonth)
        assertFalse(r.empty)
    }

    @Test fun anEmptyYearAndTheYearsOnOffer() {
        val snap=UserSnapshot(entries=listOf(e("a","2024-05-01")),purchases=listOf(Purchase("p","Bazar","2025-02-02",emptyList(),12.5,instant="2025-02-02T10:00:00Z",zoneId="UTC")))
        assertTrue(snap.yearReview(2023).empty)
        assertEquals(listOf(2026,2025,2024),snap.reviewYears(LocalDate.parse("2026-12-11"),ZoneOffset.UTC))
        assertEquals(1,snap.yearReview(2025).purchases)
        assertEquals(2026,yearRecapOffer(LocalDate.parse("2026-12-01")))
        assertEquals(2026,yearRecapOffer(LocalDate.parse("2027-01-31")))
        assertNull(yearRecapOffer(LocalDate.parse("2027-02-01")))
    }

    @Test fun completedDaysKeepTheirPastYearSelectable() {
        val snap=UserSnapshot(completedDays=setOf("2025-06-01"))
        assertEquals(listOf(2026,2025),snap.reviewYears(LocalDate.parse("2026-12-16"),ZoneOffset.UTC))
        assertEquals(1,snap.yearReview(2025,ZoneOffset.UTC).activeDays)
        assertFalse(snap.yearReview(2025,ZoneOffset.UTC).empty)
    }

    @Test fun medicineOnlyYearsAreSelectableAndNotEmpty() {
        val snap=UserSnapshot(medicationIntakes=listOf(MedicationIntake("i","m","Medicine",1.0,"2025-06-01T10:00:00Z","UTC","2025-06-01")))
        assertEquals(listOf(2026,2025),snap.reviewYears(LocalDate.parse("2026-12-16"),ZoneOffset.UTC))
        val review=snap.yearReview(2025,ZoneOffset.UTC)
        assertEquals(1,review.medicationIntakes)
        assertFalse(review.empty)
    }

    @Test fun placeOnlyYearsAreSelectableAndNotEmpty() {
        val timestamp=java.time.Instant.parse("2025-06-01T10:00:00Z").toEpochMilli()
        val snap=UserSnapshot(explore=ExploreSnapshot(places=listOf(SavedPlace("p","Place",GeoPoint(40.0,49.0),createdAt=timestamp))))
        assertEquals(listOf(2026,2025),snap.reviewYears(LocalDate.parse("2026-12-16"),ZoneOffset.UTC))
        val review=snap.yearReview(2025,ZoneOffset.UTC)
        assertEquals(1,review.places)
        assertFalse(review.empty)
    }

    @Test fun unknownCaloriesDoNotAwardACalorieGoalDay() {
        val known=e("known","2026-06-01").copy(nutrients=Nutrients(1000.0,30.0,10.0,50.0))
        val unknown=e("unknown","2026-06-01").copy(nutrients=Nutrients(kcal=null))
        val snap=UserSnapshot(entries=listOf(known,unknown),goals=listOf(DailyGoals("2026-01-01",kcal=1000.0)))
        assertEquals(0,snap.yearReview(2026,ZoneOffset.UTC).goalDays)
        assertEquals(1,snap.copy(entries=listOf(known)).yearReview(2026,ZoneOffset.UTC).goalDays)
    }
}
