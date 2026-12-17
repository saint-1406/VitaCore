package az.healthchecker.domain

import org.junit.Assert.*
import org.junit.Test

class NutritionSeriesTest {
    private val end = "2026-01-02"
    private val entry = DiaryEntry("a","a","A",Quantity(100.0,Measure.GRAMS),100.0,
        Nutrients(120.0, fiber = null),instant="2026-01-02T10:00:00Z",zoneId="UTC",localDate=end)
    private val snapshot = UserSnapshot(entries=listOf(entry),completedDays=setOf("2026-01-01"),
        goals=listOf(DailyGoals("2025-12-31",1800.0), DailyGoals(end,2000.0)))

    @Test fun acrossYearBoundaryUsesHistoricalGoalsAndRealZeros() {
        val days = snapshot.nutritionDays(end,7)
        assertEquals(snapshot.week(end),days)
        val points = days.map(NutritionMetric.ENERGY::point)
        assertEquals(1800.0,points[5].goal)
        assertEquals(2000.0,points.last().goal)
        assertEquals(listOf(0.0,120.0),points.completeValues())
    }

    @Test fun missingFibreIsNeitherZeroNorAnExactTotal() {
        val points = snapshot.nutritionDays(end,30).map(NutritionMetric.FIBRE::point)
        assertEquals(30,points.size)
        assertNull(points.first().amount)
        assertEquals(NutrientTotal(0.0,false),points.last().amount)
        assertEquals(listOf(0.0),points.completeValues())
        assertNull(points.last().goal)
    }
}