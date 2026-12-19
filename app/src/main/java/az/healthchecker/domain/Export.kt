package az.healthchecker.domain
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The data export: everything the app recorded, for all time or a chosen period, as tables a spreadsheet opens (CSV) plus
 * the same records in JSON. Unlike the backup it is meant to be read by people and other programs, not restored.
 */
enum class ExportPart { FOOD, WEIGHT, WORKOUTS, STEPS, MEDS, PROFILE, WALKS, WATCH }

/** Days from [from] to [to], both included; null ends are open (all time). */
data class ExportPeriod(val from:String?=null,val to:String?=null) {
    fun has(date:String):Boolean = (from==null||date>=from)&&(to==null||date<=to)
    fun has(instant:Instant,zone:ZoneId):Boolean = has(instant.atZone(zone).toLocalDate().toString())
    /** How many days back Health Connect should be read for it (it keeps about 30 days for an app). */
    fun watchDays(today:LocalDate):Int {
        val start=from?.let(LocalDate::parse)?:today.minusDays(29)
        return (today.toEpochDay()-start.toEpochDay()+1).toInt().coerceIn(1,30)
    }
}

/**
 * CSV the way a spreadsheet on the phone's language opens it at once: ";" between fields, and in Russian a decimal comma
 * (Excel with Russian settings reads "1.5" as a date or text). Fields with the separator, quotes or line breaks are quoted.
 */
class Csv(private val decimalComma:Boolean) {
    private val rows=StringBuilder()
    fun row(vararg cells:Any?) {
        rows.append(cells.joinToString(";"){cell(it)}).append("\r\n")
    }
    private fun cell(v:Any?):String {
        val s=when(v){
            null->""
            is Double->if(v.isFinite())num(v) else ""
            is Float->if(v.isFinite())num(v.toDouble()) else ""
            else->v.toString()
        }
        // Quoting alone does not stop spreadsheet programs interpreting a name as a formula.
        val safe=if(v is String&&s.trimStart().firstOrNull() in listOf('=','+','-','@'))"'"+s else s
        return if(safe.any{it==';'||it=='"'||it=='\n'||it=='\r'})"\""+safe.replace("\"","\"\"")+"\"" else safe
    }
    private fun num(v:Double):String {
        val t=if(v==Math.rint(v)&&kotlin.math.abs(v)<1e15)v.toLong().toString() else String.format(Locale.ROOT,"%.2f",v).trimEnd('0').trimEnd('.')
        return if(decimalComma)t.replace('.',',') else t
    }
    override fun toString()=rows.toString()
}

private val TIME=DateTimeFormatter.ofPattern("HH:mm")
private fun time(instant:String,zoneId:String):String = runCatching{Instant.parse(instant).atZone(ZoneId.of(zoneId)).format(TIME)}.getOrDefault("")
private fun time(instant:Instant,zone:ZoneId):String = instant.atZone(zone).format(TIME)

/**
 * The export's files by name (CSV tables and README.txt), for [period] and the chosen [parts]. [foodName] gives a diary
 * entry's name in the app's language; [watch] is what Health Connect returned for the period, or null.
 */
fun exportTables(s:UserSnapshot,explore:ExploreSnapshot?,watch:WatchData?,period:ExportPeriod,parts:Set<ExportPart>,
    foodName:(DiaryEntry)->String={it.name},en:Boolean=Lang.en,zone:ZoneId=ZoneId.systemDefault(),now:Instant=Instant.now()):LinkedHashMap<String,String> {
    val out=LinkedHashMap<String,String>()
    fun csv()=Csv(!en)
    fun h(ru:String,english:String)=if(en)english else ru
    if(ExportPart.FOOD in parts){
        val entries=s.entries.filter{period.has(it.localDate)}.sortedBy{it.instant}
        out["food.csv"]=csv().apply{
            row(h("Дата","Date"),h("Время","Time"),h("Продукт","Food"),h("Количество","Amount"),h("Единица","Unit"),h("Граммы","Grams"),h("Ккал","Kcal"),h("Белки, г","Protein, g"),h("Жиры, г","Fat, g"),h("Углеводы, г","Carbs, g"),h("Клетчатка, г","Fibre, g"),h("Вода, мл","Water, ml"))
            entries.forEach{e->row(e.localDate,time(e.instant,e.zoneId),foodName(e),e.quantity.value,when(e.quantity.unit){Measure.SERVINGS->h("порц.","servings");Measure.GRAMS->h("г","g");Measure.ML->h("мл","ml");Measure.PIECES->h("шт","pcs")},
                e.grams,e.nutrients.kcal,e.nutrients.protein,e.nutrients.fat,e.nutrients.carbs,e.nutrients.fiber,e.waterMl.takeIf{it>0})}
        }.toString()
        val byDay=entries.groupBy{it.localDate}
        out["daily_totals.csv"]=csv().apply{
            row(h("Дата","Date"),h("Ккал","Kcal"),h("Белки, г","Protein, g"),h("Жиры, г","Fat, g"),h("Углеводы, г","Carbs, g"),h("Клетчатка, г","Fibre, g"),h("Вода, мл","Water, ml"),
                h("Цель, ккал","Goal, kcal"),h("Цель белка, г","Protein goal, g"),h("Цель воды, мл","Water goal, ml"),h("Записей","Entries"),
                h("Ккал: все данные","Kcal complete"),h("Белки: все данные","Protein complete"),h("Жиры: все данные","Fat complete"),h("Углеводы: все данные","Carbs complete"),h("Клетчатка: все данные","Fibre complete"))
            // One grouping pass: exporting a long diary must not rescan every entry for every day.
            byDay.forEach{(d,dayEntries)->val t=summarize(dayEntries)
                val goal=s.goals.filter{it.effectiveFrom<=d}.maxByOrNull{it.effectiveFrom}
                fun flag(n:NutrientTotal)=if(n.complete)h("да","yes") else h("нет","no")
                row(d,t.kcal.value,t.protein.value,t.fat.value,t.carbs.value,t.fiber.value,t.waterMl,goal?.kcal,goal?.protein,goal?.waterMl,dayEntries.size,
                    flag(t.kcal),flag(t.protein),flag(t.fat),flag(t.carbs),flag(t.fiber))}
        }.toString()
        if(s.customFoods.isNotEmpty())out["own_foods.csv"]=csv().apply{
            row(h("Продукт","Food"),h("Ккал на 100 г","Kcal per 100 g"),h("Белки","Protein"),h("Жиры","Fat"),h("Углеводы","Carbs"),h("Клетчатка","Fibre"),h("Плотность, г/мл","Density, g/ml"),h("Порции","Portions"))
            s.customFoods.forEach{f->row(f.name,f.per100g.kcal,f.per100g.protein,f.per100g.fat,f.per100g.carbs,f.per100g.fiber,f.density,f.portions.joinToString(", "){"${it.name} ${it.grams}"})}
        }.toString()
    }
    if(ExportPart.WEIGHT in parts)out["weight.csv"]=csv().apply{
        row(h("Дата","Date"),h("Время","Time"),h("Вес, кг","Weight, kg"))
        s.weights.filter{period.has(it.date)}.sortedBy{it.date}.forEach{w->row(w.date,time(w.instant,w.zoneId),w.kg)}
    }.toString()
    if(ExportPart.WORKOUTS in parts){
        out["workouts.csv"]=csv().apply{
            row(h("Дата","Date"),h("Время","Time"),h("Упражнение","Exercise"),h("Тип","Kind"),h("Мышцы","Muscles"),h("Подходы","Sets"),h("Повторы","Reps"),h("Секунды","Seconds"),h("Вес снаряда, кг","Load, kg"),h("Минуты","Minutes"),"MET",h("Ккал","Kcal"))
            s.workouts.filter{period.has(it.localDate)}.sortedBy{it.instant}.forEach{w->row(w.localDate,time(w.instant,w.zoneId),w.name,w.kind.name.lowercase(),w.muscles.joinToString(", "){it.name.lowercase()},w.sets,w.reps,w.seconds,w.loadKg,w.minutes,w.met,w.kcal)}
        }.toString()
        out["training_days.csv"]=csv().apply{
            row(h("Дата","Date"),h("Тренировка","Trained"))
            s.trainingDays.filterKeys{period.has(it)}.toSortedMap().forEach{(d,t)->row(d,if(t)h("да","yes") else h("день отдыха","rest day"))}
        }.toString()
    }
    if(ExportPart.STEPS in parts)out["steps.csv"]=csv().apply{
        row(h("Дата","Date"),h("Шаги","Steps"),h("Источник","Source"))
        s.steps.filter{period.has(it.date)&&it.steps>0}.sortedBy{it.date}.forEach{d->row(d.date,d.steps,if(d.manual!=null)h("вручную","by hand") else h("телефон","phone"))}
    }.toString()
    if(ExportPart.MEDS in parts){
        out["medications.csv"]=csv().apply{
            row(h("Название","Name"),h("Вид","Kind"),h("Форма","Form"),h("Доза","Dose"),h("Раз в день","Times a day"),h("Время приёма","Times"),h("Начало","Start"),h("Конец","End"),h("Действующие вещества","Active substances"))
            s.medications.forEach{m->row(m.name,m.kind.name.lowercase(),m.form.name.lowercase(),m.dose,m.timesPerDay,m.times.joinToString(", "),m.startDate,m.endDate,
                m.substances.joinToString(", "){a->a.name+(a.amount?.let{" "+it+" "+a.unit.name.lowercase()}?:"")})}
        }.toString()
        out["medication_intakes.csv"]=csv().apply{
            row(h("Дата","Date"),h("Время","Time"),h("Название","Name"),h("Доза","Dose"))
            s.medicationIntakes.filter{period.has(it.localDate)}.sortedBy{it.instant}.forEach{i->row(i.localDate,time(i.instant,i.zoneId),i.name,i.dose)}
        }.toString()
        out["supplement_intakes.csv"]=csv().apply{
            row(h("Дата","Date"),h("Время","Time"),h("Название","Name"),h("Штук","Units"),h("Форма","Form"),h("Вещества в приёме","Substances in dose"),h("Примечания с этикетки","Label notes"))
            s.entries.filter{it.supplement!=null&&period.has(it.localDate)}.sortedBy{it.instant}.forEach{e->
                val pill=e.supplement!!;val units=e.units()
                row(e.localDate,time(e.instant,e.zoneId),foodName(e),units,pill.form.name.lowercase(),
                    pill.substances.joinToString(", "){a->a.name+(a.amount?.let{" ${it*units} ${a.unit.name.lowercase()}"}?:"")},pill.notes)
            }
        }.toString()
    }
    if(ExportPart.PROFILE in parts){
        out["profile.csv"]=csv().apply{
            row(h("Параметр","Field"),h("Значение","Value"))
            s.profile?.let{p->row(h("Пол","Sex"),p.sex);row(h("Возраст","Age"),p.age);row(h("Рост, см","Height, cm"),p.heightCm);row(h("Начальный вес, кг","Starting weight, kg"),p.initialWeight)
                row(h("Текущий вес, кг","Current weight, kg"),p.currentWeight);row(h("Коэффициент активности","Activity factor"),p.activity)}
        }.toString()
        out["goals.csv"]=csv().apply{
            row(h("Действует с","From"),h("Ккал","Kcal"),h("Белки, г","Protein, g"),h("Жиры, г","Fat, g"),h("Углеводы, г","Carbs, g"),h("Вода, мл","Water, ml"),h("Задано вручную","Set by hand"))
            s.goals.sortedBy{it.effectiveFrom}.forEach{g->row(g.effectiveFrom,g.kcal,g.protein,g.fat,g.carbs,g.waterMl,if(g.manual)h("да","yes") else h("нет","no"))}
        }.toString()
    }
    if(ExportPart.WALKS in parts&&explore!=null){
        out["walks.csv"]=csv().apply{
            row(h("Дата","Date"),h("Начало","Start"),h("Название","Name"),h("Минуты","Minutes"),h("Км","Km"),h("Точек","Points"))
            explore.walks.map{it to Instant.ofEpochMilli(it.startedAt)}.filter{(_,t)->period.has(t,zone)}.sortedBy{it.first.startedAt}
                .forEach{(w,t)->row(t.atZone(zone).toLocalDate().toString(),time(t,zone),w.name,w.durationMs/60000.0,w.distanceMeters/1000.0,w.pointCount)}
        }.toString()
        out["places.csv"]=csv().apply{
            row(h("Название","Name"),h("Вид","Kind"),h("Широта","Latitude"),h("Долгота","Longitude"),h("Заметка","Note"))
            explore.places.forEach{p->row(p.name,p.kind.name.lowercase(),p.point.latitude,p.point.longitude,p.note)}
        }.toString()
        out["findings.csv"]=csv().apply{
            row(h("Название","Name"),h("Бренд","Brand"),h("Штрихкод","Barcode"),h("Категория","Category"),h("Заметки","Notes"),h("Избранное","Favourite"))
            explore.findings.forEach{f->row(f.name,f.brand,f.barcode,f.category.name.lowercase(),f.notes,if(f.favorite)h("да","yes") else "")}
        }.toString()
    }
    if(ExportPart.WATCH in parts&&watch!=null){
        out["watch_sleep.csv"]=csv().apply{
            row(h("Дата (утро)","Date (morning)"),h("Уснул","Fell asleep"),h("Проснулся","Woke up"),h("Сон, мин","Asleep, min"),h("Источник","Source"))
            watch.sleep.filter{period.has(it.date(zone))}.sortedBy{it.end}.forEach{n->row(n.date(zone),n.start.atZone(zone).toLocalDateTime().toString().replace('T',' ').take(16),time(n.end,zone),n.asleepMinutes,n.source)}
        }.toString()
        out["watch_steps.csv"]=csv().apply{
            row(h("Дата","Date"),h("Шаги","Steps"))
            watch.steps.filterKeys{period.has(it)}.toSortedMap().forEach{(d,n)->row(d,n)}
        }.toString()
        out["watch_heart.csv"]=csv().apply{
            row(h("Дата","Date"),h("Средний пульс, уд/мин","Average pulse, bpm"))
            watch.heartByDay.filterKeys{period.has(it)}.toSortedMap().forEach{(d,n)->row(d,n)}
        }.toString()
        out["watch_workouts.csv"]=csv().apply{
            row(h("Дата","Date"),h("Начало","Start"),h("Минуты","Minutes"),h("Вид","Activity"),h("Название","Title"),h("Средний пульс","Average pulse"),h("Источник","Source"))
            watch.workouts.filter{period.has(it.start,zone)}.sortedBy{it.start}.forEach{w->row(w.start.atZone(zone).toLocalDate().toString(),time(w.start,zone),w.minutes,w.activity.name.lowercase(),w.title,w.avgHeartRate,w.source)}
        }.toString()
        out["watch_weight.csv"]=csv().apply{
            row(h("Дата","Date"),h("Время","Time"),h("Вес, кг","Weight, kg"),h("Источник","Source"))
            watch.weights.filter{period.has(it.time,zone)}.sortedBy{it.time}.forEach{w->row(w.time.atZone(zone).toLocalDate().toString(),time(w.time,zone),w.kg,w.source)}
        }.toString()
    }
    val span=when{period.from==null&&period.to==null->h("всё время","all time");else->(period.from?:"…")+" — "+(period.to?:"…")}
    out["README.txt"]=buildString{
        appendLine(h("Экспорт данных VitaCore","VitaCore data export"))
        appendLine(h("Создан: ","Made: ")+now.atZone(zone).toLocalDateTime().toString().replace('T',' ').take(16))
        appendLine(h("Период: ","Period: ")+span)
        appendLine()
        appendLine(h("Таблицы CSV открываются в Excel, Google Таблицах и LibreOffice: разделитель «;», кодировка UTF-8"+(if(!en)", дробная часть через запятую." else "."),
            "The CSV tables open in Excel, Google Sheets and LibreOffice: \";\" separates fields, UTF-8 encoding."))
        appendLine(h("data.json — выбранные сохранённые записи для других программ. Данные часов находятся в watch_*.csv. Восстанавливать приложение нужно из резервной копии, а не из экспорта.",
            "data.json holds the selected saved records for other programs. Watch readings are in watch_*.csv. Restore the app from a backup, not from an export."))
        if(ExportPart.FOOD in parts)appendLine(h("В daily_totals.csv числовой итог — сумма известных значений. Если в столбце «все данные» стоит «нет», это неполная сумма: пустое значение продукта не равно нулю. Даже «да» не означает, что записана вся еда за день.",
            "In daily_totals.csv each number is a subtotal of known values. A complete flag of no means some entries have unknown values; a blank is not zero. Even yes does not mean all food eaten that day was logged."))
        if(ExportPart.MEDS in parts)appendLine(h("supplement_intakes.csv содержит витамины и БАД из дневника, включая состав приёма. Те же записи могут быть в food.csv; их не нужно складывать повторно.",
            "supplement_intakes.csv contains diary vitamin and supplement doses, including their substances. The same entries can also appear in food.csv; do not count them twice."))
        if(ExportPart.WATCH in parts)appendLine(h("Данные часов (watch_*.csv) взяты из Health Connect; он отдаёт приложению около 30 последних дней.",
            "Watch data (watch_*.csv) comes from Health Connect, which gives an app about the last 30 days."))
        appendLine()
        out.keys.filter{it!="README.txt"}.forEach{appendLine(it)}
    }
    return out
}

/** The records of [s] within [period] for data.json: the export's parts only, without exercise pictures. */
fun UserSnapshot.forExport(period:ExportPeriod,parts:Set<ExportPart>):UserSnapshot = UserSnapshot(
    profile=profile.takeIf{ExportPart.PROFILE in parts},goals=if(ExportPart.PROFILE in parts)goals else emptyList(),
    entries=entries.filter{period.has(it.localDate)&&(ExportPart.FOOD in parts||ExportPart.MEDS in parts&&it.supplement!=null)},
    customFoods=if(ExportPart.FOOD in parts)customFoods else if(ExportPart.MEDS in parts)customFoods.filter{it.supplement!=null} else emptyList(),onboarded=onboarded,
    workouts=if(ExportPart.WORKOUTS in parts)workouts.filter{period.has(it.localDate)} else emptyList(),
    trainingDays=if(ExportPart.WORKOUTS in parts)trainingDays.filterKeys{period.has(it)} else emptyMap(),
    medications=if(ExportPart.MEDS in parts)medications else emptyList(),
    medicationIntakes=if(ExportPart.MEDS in parts)medicationIntakes.filter{period.has(it.localDate)} else emptyList(),
    steps=if(ExportPart.STEPS in parts)steps.filter{period.has(it.date)} else emptyList(),
    weights=if(ExportPart.WEIGHT in parts)weights.filter{period.has(it.date)} else emptyList(),
    pantry=if(ExportPart.FOOD in parts)pantry else emptyList(),
    savedMeals=if(ExportPart.FOOD in parts)savedMeals else emptyList(),
    setup=setup.takeIf{ExportPart.PROFILE in parts})
