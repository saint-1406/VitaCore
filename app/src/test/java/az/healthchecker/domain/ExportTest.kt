package az.healthchecker.domain
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class ExportTest {
    private val zone=ZoneId.of("Asia/Baku")
    private val food=Food("f","Плов; с курицей",per100g=Nutrients(180.0,9.0,6.0,22.0,1.2))
    private fun entry(date:String,grams:Double)=makeEntry("e-$date",food,Quantity(grams,Measure.GRAMS),date,null,LocalDate.parse(date).atTime(13,0).atZone(zone).toInstant(),zone)
    private val snap=UserSnapshot(profile=Profile("male",35,182.0,110.5,104.6,1.375),goals=listOf(DailyGoals("2026-01-01",2530.0,135.0,3350.0)),
        entries=listOf(entry("2026-11-01",500.0),entry("2026-12-01",350.0)),
        weights=listOf(makeWeight("2026-11-01",110.2,Instant.parse("2026-11-01T03:00:00Z"),zone),makeWeight("2026-12-01",104.6,Instant.parse("2026-12-01T03:00:00Z"),zone)))

    @Test fun periodIncludesBothEndsAndWatchDaysStayWithinHealthConnectsMonth() {
        val p=ExportPeriod("2026-11-05","2026-11-10")
        assertTrue(p.has("2026-11-05"));assertTrue(p.has("2026-11-10"));assertFalse(p.has("2026-11-11"));assertTrue(ExportPeriod().has("1999-01-01"))
        val today=LocalDate.parse("2026-12-06")
        assertEquals(7,ExportPeriod("2026-11-30","2026-12-06").watchDays(today));assertEquals(30,ExportPeriod().watchDays(today));assertEquals(30,ExportPeriod("2025-01-01").watchDays(today))
    }

    @Test fun russianTablesUseSemicolonsDecimalCommasAndQuoteTheSeparator() {
        val t=exportTables(snap,null,null,ExportPeriod(),setOf(ExportPart.FOOD,ExportPart.WEIGHT),en=false,zone=zone)
        val food=t["food.csv"]!!.lines()
        assertEquals("Дата;Время;Продукт;Количество;Единица;Граммы;Ккал;Белки, г;Жиры, г;Углеводы, г;Клетчатка, г;Вода, мл",food[0])
        // 500 g × 180 kcal per 100 g = 900 kcal, 45 g protein; the name with ";" is quoted.
        assertEquals("2026-11-01;13:00;\"Плов; с курицей\";500;г;500;900;45;30;110;6;",food[1])
        assertTrue(t["weight.csv"]!!.contains("2026-11-01;07:00;110,2"))
        assertTrue(t["daily_totals.csv"]!!.contains("2026-12-01;630;31,5;21;77;4,2;0;2530;135;3350;1"))
        assertTrue(t.keys.containsAll(listOf("food.csv","daily_totals.csv","weight.csv","README.txt")))
        assertFalse(t.containsKey("workouts.csv"))
    }

    @Test fun englishTablesUseDecimalPointsAndAPeriodLeavesOtherDaysOut() {
        val t=exportTables(snap,null,null,ExportPeriod("2026-12-01","2026-12-06"),setOf(ExportPart.FOOD,ExportPart.WEIGHT,ExportPart.PROFILE),en=true,zone=zone)
        val food=t["food.csv"]!!.trim().lines()
        assertEquals(2,food.size);assertTrue(food[1].startsWith("2026-12-01;13:00;"))
        assertEquals(listOf("Date;Time;Weight, kg","2026-12-01;07:00;104.6"),t["weight.csv"]!!.trim().lines())
        assertTrue(t["profile.csv"]!!.contains("Height, cm;182"))
        assertTrue(t["README.txt"]!!.contains("2026-12-01 — 2026-12-06"))
        // data.json carries the same period and parts only.
        val json=snap.forExport(ExportPeriod("2026-12-01","2026-12-06"),setOf(ExportPart.WEIGHT))
        assertEquals(listOf("2026-12-01"),json.weights.map{it.date});assertTrue(json.entries.isEmpty());assertNull(json.profile)
    }

    @Test fun watchSleepIsDatedByTheMorningItEnds() {
        val night=WatchSleep(Instant.parse("2026-12-04T19:40:00Z"),Instant.parse("2026-12-05T03:10:00Z"),430,"Mi Fitness")
        val t=exportTables(UserSnapshot(),null,WatchData(sleep=listOf(night),steps=mapOf("2026-12-05" to 6472)),ExportPeriod(),setOf(ExportPart.WATCH),en=true,zone=zone)
        assertEquals("2026-12-05;2026-12-04 23:40;07:10;430;Mi Fitness",t["watch_sleep.csv"]!!.trim().lines()[1])
        assertEquals("2026-12-05;6472",t["watch_steps.csv"]!!.trim().lines()[1])
    }

    @Test fun dailySubtotalsDistinguishUnknownNutrientsFromMeasuredZero() {
        val known=entry("2026-12-01",100.0)
        val unknown=known.copy(id="unknown",nutrients=Nutrients(50.0,fat=0.0,carbs=0.0))
        val tables=exportTables(snap.copy(entries=listOf(known,unknown)),null,null,ExportPeriod(),setOf(ExportPart.FOOD),en=true)
        val rows=tables.getValue("daily_totals.csv").trim().lines().map{it.split(';')}
        val header=rows[0];val row=rows[1]
        assertEquals("1.2",row[5]) // known fibre subtotal is retained, never presented as complete
        assertTrue(header.containsAll(listOf("Fibre complete","Protein complete","Kcal complete","Fat complete")))
        assertEquals("no",row[header.indexOf("Fibre complete")])
        assertEquals("no",row[header.indexOf("Protein complete")])
        assertEquals("yes",row[header.indexOf("Kcal complete")])
        assertEquals("yes",row[header.indexOf("Fat complete")])
        assertTrue(tables.getValue("README.txt").contains("subtotal"))
    }

    @Test fun exportedNamesCannotBeInterpretedAsSpreadsheetFormulas() {
        val csv=Csv(false)
        csv.row("=1+1"," +1+1","@SUM(A1)","-1+1",-12.5,"ordinary; name")
        assertEquals("'=1+1;' +1+1;'@SUM(A1);'-1+1;-12.5;\"ordinary; name\"\r\n",csv.toString())
    }

    @Test fun nonFiniteNumbersAreExportedAsUnknown() {
        val csv=Csv(false)
        csv.row(Double.POSITIVE_INFINITY,Float.NaN,Double.NEGATIVE_INFINITY,0.0)
        assertEquals(";;;0\r\n",csv.toString())
    }

    @Test fun medicinesOnlyExportIncludesPillDosesAndTheirLabelSnapshots() {
        val pill=SUPPLEMENT_CATALOG.first()
        val dose=makeEntry("pill",pill,pillQuantity(pill,2.0),"2026-12-01",null,Instant.parse("2026-12-01T08:00:00Z"),zone)
        val s=snap.copy(entries=snap.entries+dose,customFoods=listOf(pill.copy(id="custom:pill")))
        val parts=setOf(ExportPart.MEDS)
        val t=exportTables(s,null,null,ExportPeriod(),parts,en=true,zone=zone)
        assertFalse(t.containsKey("food.csv"))
        assertTrue(t.containsKey("supplement_intakes.csv"))
        val row=t.getValue("supplement_intakes.csv").trim().lines()[1]
        assertTrue(row.startsWith("2026-12-01;12:00;"))
        assertTrue(row.contains(";2;"))
        assertTrue(row.contains("EPA"))
        val exported=s.forExport(ExportPeriod(),parts)
        assertEquals(listOf(dose),exported.entries)
        assertEquals(1,exported.customFoods.size)
        assertEquals(listOf(dose),s.forExport(ExportPeriod("2026-12-01","2026-12-01"),setOf(ExportPart.MEDS,ExportPart.FOOD)).entries.filter{it.supplement!=null})
        assertTrue(s.forExport(ExportPeriod("2026-12-02"),parts).entries.isEmpty())
    }
}
