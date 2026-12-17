package az.healthchecker.ui.dashboard

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import az.healthchecker.domain.*
import az.healthchecker.ui.G
import az.healthchecker.ui.KCAL
import az.healthchecker.ui.number
import az.healthchecker.ui.shortDate
import kotlin.math.*

private val NutritionMetric.title get() = when (this) {
    NutritionMetric.ENERGY -> tr("Калории","Calories")
    NutritionMetric.PROTEIN -> tr("Белок","Protein")
    NutritionMetric.FAT -> tr("Жиры","Fat")
    NutritionMetric.CARBS -> tr("Углеводы","Carbs")
    NutritionMetric.FIBRE -> tr("Клетчатка","Fibre")
    NutritionMetric.WATER -> tr("Вода","Water")
}
private val NutritionMetric.unit get() = when (this) {
    NutritionMetric.ENERGY -> KCAL
    NutritionMetric.WATER -> tr("мл","ml")
    else -> G
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun NutritionDetails(snapshot: UserSnapshot, date: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().testTag("nutritionDetails")) {
        Icon(Icons.Outlined.BarChart, null)
        Spacer(Modifier.width(8.dp))
        Text(tr("Графики и таблица","Charts and table"))
    }
    if (open) ModalBottomSheet(onDismissRequest = { open = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        NutritionReport(snapshot,date) { open = false }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun NutritionReport(snapshot: UserSnapshot, date: String, close: () -> Unit) {
    var length by rememberSaveable { mutableIntStateOf(7) }
    var metric by rememberSaveable { mutableStateOf(NutritionMetric.ENERGY) }
    val days = remember(snapshot,date,length) { snapshot.nutritionDays(date,length) }
    val points = remember(days,metric) { days.map(metric::point) }
    val values = points.completeValues()
    val decimals = if (metric.unit == G) 1 else 0
    val c = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)
        .padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("Питание","Nutrition"),style = type.headlineSmall,fontWeight = FontWeight.Bold)
                Text(period(days.first().date,date),style = type.bodySmall,color = c.onSurfaceVariant)
            }
            IconButton(onClick = close) { Icon(Icons.Outlined.Close,tr("Закрыть","Close")) }
        }
        Row(Modifier.fillMaxWidth().background(c.surfaceVariant,RoundedCornerShape(16.dp)).padding(4.dp)) {
            for (n in listOf(7,30)) {
                val active = n == length
                Surface(onClick = { length = n }, shape = RoundedCornerShape(12.dp),
                    color = if (active) c.surface else androidx.compose.ui.graphics.Color.Transparent,
                    modifier = Modifier.weight(1f).testTag("range$n").semantics { selected = active }) {
                    Text("$n " + tr("дней","days"),Modifier.padding(vertical = 11.dp),textAlign = TextAlign.Center,
                        style = type.labelLarge,color = if (active) c.primary else c.onSurfaceVariant)
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NutritionMetric.entries.forEach { item ->
                FilterChip(selected = metric == item,onClick = { metric = item },label = { Text(item.title) },
                    modifier = Modifier.testTag("metric-$item"))
            }
        }
        Text(tr("Среднее за день","Daily average") + "  ·  " + tr("учтено дней","days included") + "  ${values.size}/$length",
            style = type.labelLarge,color = c.onSurfaceVariant,modifier = Modifier.testTag("coverage"))
        Text(number(values.takeIf { it.isNotEmpty() }?.average(),decimals) + " " + metric.unit,
            style = type.headlineLarge,fontWeight = FontWeight.Bold,color = c.primary)
        DailyPlot(points,metric.unit,decimals)
        HorizontalDivider()
        Text(metric.title + ", " + metric.unit,style = type.titleMedium,fontWeight = FontWeight.SemiBold)
        if (points.any { it.amount?.complete == false }) {
            Text(tr("≥ — известная часть, ? — значение неизвестно. Такие дни исключены из среднего.","≥ means partial, ? means unknown. These days are excluded from the average."),
                style = type.bodySmall,color = c.onSurfaceVariant)
        }
        val hasGoal = points.any { it.goal != null }
        @Composable fun TableRow(day: String, amount: String, goal: String, header: Boolean) {
            val style = (if (header) type.labelMedium else type.bodyMedium).copy(fontFeatureSettings = "tnum")
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
                .background(if (header) c.surfaceVariant else androidx.compose.ui.graphics.Color.Transparent,RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp,vertical = 10.dp)) {
                Text(day,Modifier.weight(1f),style = style)
                Text(amount,Modifier.weight(1.2f),style = style,textAlign = TextAlign.End,fontWeight = FontWeight.SemiBold)
                if (hasGoal) Text(goal,Modifier.weight(1f),style = style,textAlign = TextAlign.End,color = c.onSurfaceVariant)
            }
        }
        Column {
            TableRow(tr("Дата","Date"),tr("Записано","Logged"),tr("Цель","Goal"),true)
            points.asReversed().forEachIndexed { i,p ->
                if (i > 0) HorizontalDivider(color = c.outlineVariant.copy(alpha = 0.55f))
                TableRow(shortDate(p.date),p.display(decimals),number(p.goal,decimals),false)
            }
        }
    }
}

private fun NutritionPoint.display(decimals: Int) = when {
    amount == null -> "—"
    amount.complete -> number(amount.value,decimals)
    amount.value == 0.0 -> "?"
    else -> "≥ " + number(floor(amount.value * 10.0.pow(decimals)) / 10.0.pow(decimals),decimals)
}

/** Keep the calendar spacing even for days with no entries. Goal ticks follow historical targets. */
@Composable internal fun DailyPlot(points: List<NutritionPoint>, unit: String, decimals: Int) {
    if (points.isEmpty()) return
    val c = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val peak = points.maxOf { max(it.amount?.value ?: 0.0,it.goal ?: 0.0) }.coerceAtLeast(1.0)
    val step = 10.0.pow(floor(log10(peak))) / 5
    val top = ceil(peak / step) * step
    var index by remember(points.size,points.last().date) { mutableIntStateOf(points.indexOfLast { it.amount != null }.takeIf { it >= 0 } ?: points.lastIndex) }
    fun describe(p: NutritionPoint): String {
        val value = when {
            p.amount == null -> tr("нет записей","no entries")
            p.display(decimals) == "?" -> tr("нет данных","unknown")
            else -> p.display(decimals) + " " + unit
        }
        return shortDate(p.date) + "  ·  " + value + (p.goal?.let { tr("  /  цель ","  /  goal ") + number(it,decimals) + " " + unit } ?: "")
    }
    val caption = describe(points[index])
    Text(caption,style = type.labelLarge,color = c.primary,modifier = Modifier.testTag("plotValue"))
    Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.height(172.dp),verticalArrangement = Arrangement.SpaceBetween,horizontalAlignment = Alignment.End) {
            for (level in listOf(top,top/2,0.0)) {
                Text(number(level,if (abs(round(level)-level)<0.001) 0 else 1),style = type.labelSmall,color = c.onSurfaceVariant)
            }
        }
        Canvas(Modifier.weight(1f).height(156.dp).testTag("dailyPlot")
            .pointerInput(points.size) { detectTapGestures { index = (it.x / size.width * points.size).toInt().coerceIn(points.indices) } }
            .semantics {
                contentDescription = caption
                customActions = listOf(
                    CustomAccessibilityAction(tr("Предыдущий день","Previous day")) { if (index > 0) { index--; true } else false },
                    CustomAccessibilityAction(tr("Следующий день","Next day")) { if (index < points.lastIndex) { index++; true } else false }
                )
            }) {
            val dx = size.width / points.size
            val width = min(dx * 0.66f,30.dp.toPx())
            fun y(value: Double) = size.height * (1f - (value/top).toFloat())
            repeat(5) { n ->
                val h = size.height * n / 4
                drawLine(c.outlineVariant.copy(alpha = if (n % 2 == 0) 0.75f else 0.35f),Offset(0f,h),Offset(size.width,h),1.dp.toPx())
            }
            points.forEachIndexed { i,p ->
                val x = (i + 0.5f) * dx
                val color = if (i == index) c.primary else c.primary.copy(alpha = 0.55f)
                if (i == index) drawRoundRect(c.primary.copy(alpha = 0.09f),Offset(i*dx,0f),Size(dx,size.height),CornerRadius(6.dp.toPx()))
                val amount = p.amount
                if (amount != null) {
                    val h = max(size.height - y(amount.value),2.dp.toPx())
                    drawRoundRect(Brush.verticalGradient(listOf(color,color.copy(alpha = color.alpha*0.72f))),
                        Offset(x-width/2,size.height-h),Size(width,h),CornerRadius(min(6.dp.toPx(),width/3)))
                    if (!amount.complete) drawCircle(c.tertiary,3.dp.toPx(),Offset(x,size.height-h))
                }
                p.goal?.let { drawLine(c.onSurface,Offset(x-dx*0.41f,y(it)),Offset(x+dx*0.41f,y(it)),1.5.dp.toPx()) }
            }
        }
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
        listOf(points.first(),points[points.size/2],points.last()).forEach {
            Text(shortDate(it.date),style = type.labelSmall,color = c.onSurfaceVariant)
        }
    }
    val legend = buildList {
        if (points.any { it.goal != null }) add(tr("━ цель","━ goal"))
        if (points.any { it.amount?.complete == false }) add(tr("● неполные данные","● partial data"))
        if (points.any { it.amount == null }) add(tr("пробел — нет записей","gap — no entries"))
    }
    if (legend.isNotEmpty()) Text(legend.joinToString("   "),style = type.bodySmall,color = c.onSurfaceVariant)
}