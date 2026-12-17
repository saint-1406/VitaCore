package az.healthchecker.domain

import java.time.LocalDate

/** One pass over the diary. Keep empty dates on the axis, including across year boundaries. */
internal fun UserSnapshot.nutritionDays(endDate: String, count: Int): List<DayState> {
    require(count > 0)
    val end = LocalDate.parse(endDate)
    val start = end.minusDays(count - 1L).toString()
    val grouped = entries.asSequence().filter { it.localDate in start..endDate }.groupBy { it.localDate }
    return (count - 1 downTo 0).map { offset ->
        val date = end.minusDays(offset.toLong()).toString()
        val items = grouped[date].orEmpty().sortedByDescending { it.instant }
        DayState(date, items, summarize(items), goals.filter { it.effectiveFrom <= date }.maxByOrNull { it.effectiveFrom }, date in completedDays)
    }
}

internal data class NutritionPoint(val date: String, val amount: NutrientTotal?, val goal: Double?)

internal enum class NutritionMetric {
    ENERGY, PROTEIN, FAT, CARBS, FIBRE, WATER;

    fun point(day: DayState): NutritionPoint {
        val summary = day.summary
        val target = day.goals
        val (total, goal) = when (this) {
            ENERGY -> summary.kcal to target?.kcal
            PROTEIN -> summary.protein to target?.protein
            FAT -> summary.fat to target?.fat
            CARBS -> summary.carbs to target?.carbs
            FIBRE -> summary.fiber to null
            WATER -> NutrientTotal(summary.waterMl, true) to target?.waterMl
        }
        return NutritionPoint(day.date, total.takeIf { isLogged(day) }, goal)
    }
}

internal fun List<NutritionPoint>.completeValues() = mapNotNull { it.amount?.takeIf { a -> a.complete }?.value }