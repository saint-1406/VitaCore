package az.healthchecker.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * "Your year": a recap of one calendar year worked out from everything saved (diary, water, workouts, steps, weight,
 * purchases and findings). Nothing is stored; edits are always reflected.
 */
data class YearReview(
    val year:Int,
    /** Days with any entry (food, water, workout, weight or a completed day) and the longest run of them in the year. */
    val activeDays:Int,val bestStreak:Int,
    /** The month (1–12) with the most active days, or null without any. */
    val topMonth:Int?,val topMonthDays:Int,
    val foodDays:Int,val foodEntries:Int,val kcal:Double,val protein:Double,
    /** Days whose calories ended within 10% of that day's goal. */
    val goalDays:Int,
    /** The most logged foods: name and how many times. */
    val topFoods:List<Pair<String,Int>>,
    val waterMl:Double,val waterGoalDays:Int,
    val workoutDays:Int,val exercises:Int,val minutes:Double,val burnedKcal:Double,
    /** Weight moved in strength sets: sets × reps × load. */
    val liftedKg:Double,val topExercise:Pair<String,Int>?,
    val steps:Long,val stepDays:Int,val bestStepDay:Pair<String,Int>?,
    val weightFirst:Double?,val weightLast:Double?,val weighIns:Int,
    val purchases:Int,val spent:Double,val foodSpent:Double,val topStore:Pair<String,Int>?,
    val findings:Int,val walks:Int,val walkMeters:Double,val places:Int,
    val medicationIntakes:Int,
) {
    val weightChange:Double? get() = if(weightFirst!=null&&weightLast!=null&&weighIns>=2)weightLast-weightFirst else null
    val empty:Boolean get() = activeDays==0&&purchases==0&&findings==0&&walks==0&&places==0&&steps==0L&&medicationIntakes==0
}

/** Years that have anything to recap, newest first; [today]'s year is always included. */
fun UserSnapshot.reviewYears(today:LocalDate,zone:ZoneId=ZoneId.systemDefault()):List<Int> {
    val years=sortedSetOf(today.year)
    fun add(date:String){date.take(4).toIntOrNull()?.takeIf{it in 2000..today.year}?.let(years::add)}
    entries.forEach{add(it.localDate)};workouts.forEach{add(it.localDate)};weights.forEach{add(it.date)};steps.filter{it.steps>0}.forEach{add(it.date)}
    purchases.forEach{add(it.date)}
    completedDays.forEach(::add);medicationIntakes.forEach{add(it.localDate)}
    explore?.let{e->e.findings.forEach{f->if(f.createdAt>0)years.add(yearOf(f.createdAt,zone))};e.walks.forEach{w->years.add(yearOf(w.startedAt,zone))};e.places.forEach{p->if(p.createdAt>0)years.add(yearOf(p.createdAt,zone))}}
    return years.filter{it<=today.year}.sortedDescending()
}
private fun yearOf(millis:Long,zone:ZoneId)=Instant.ofEpochMilli(millis).atZone(zone).year

fun UserSnapshot.yearReview(year:Int,zone:ZoneId=ZoneId.systemDefault()):YearReview {
    val prefix="$year-"
    fun inYear(date:String)=date.startsWith(prefix)
    val food=entries.filter{inYear(it.localDate)}
    // Pills are counted with medicine doses, not as meals.
    val meals=food.filter{it.supplement==null&&(it.waterMl<=0.0||it.nutrients.kcal?.let{k->k>0}==true)}
    val byDay=food.groupBy{it.localDate}
    fun goalOn(d:String)=goals.filter{it.effectiveFrom<=d}.maxByOrNull{it.effectiveFrom}
    val goalDays=byDay.count{(d,e)->val g=goalOn(d)?.kcal?:return@count false;val kcal=summarize(e).kcal;g>0&&kcal.complete&&kcal.value in g*0.9..g*1.1}
    val waterGoalDays=byDay.count{(d,e)->e.sumOf{it.waterMl}>=(goalOn(d)?.waterMl?:2000.0)}
    val topFoods=meals.groupBy{it.name.trim()}.filterKeys{it.isNotEmpty()}.map{(k,v)->k to v.size}.sortedWith(compareByDescending<Pair<String,Int>>{it.second}.thenBy{it.first}).take(5)

    val active=activeDays().filter(::inYear).toSet()
    val best=active.sorted().fold(Triple(0,0,null as LocalDate?)){(best,run,prev),s->
        val d=LocalDate.parse(s);val r=if(prev!=null&&prev.plusDays(1)==d)run+1 else 1;Triple(maxOf(best,r),r,d)
    }.first
    val months=active.groupingBy{it.substring(5,7).toInt()}.eachCount()
    val topMonth=months.maxWithOrNull(compareBy<Map.Entry<Int,Int>>{it.value}.thenByDescending{it.key})

    val w=workouts.filter{inYear(it.localDate)}
    val lifted=w.sumOf{e->val l=e.loadKg?:0.0;if(l>0&&e.reps!=null)(e.sets?:1)*e.reps*l else 0.0}
    val topExercise=w.groupBy{it.name}.maxWithOrNull(compareBy<Map.Entry<String,List<WorkoutEntry>>>{it.value.size}.thenBy{it.key})?.let{it.key to it.value.size}

    val st=steps.filter{inYear(it.date)&&it.steps>0}
    val bestStep=st.maxByOrNull{it.steps}?.let{it.date to it.steps}

    val wt=weights.filter{inYear(it.date)}.sortedWith(compareBy({it.date},{it.instant}))

    val p=purchases.filter{inYear(it.date)}
    val topStore=p.filter{it.store.isNotBlank()}.groupBy{it.store.trim()}.maxWithOrNull(compareBy<Map.Entry<String,List<Purchase>>>{it.value.size}.thenBy{it.key})?.let{it.key to it.value.size}

    val ex=explore
    val findings=ex?.findings?.count{it.createdAt>0&&yearOf(it.createdAt,zone)==year}?:0
    val walks=ex?.walks?.filter{yearOf(it.startedAt,zone)==year&&it.distanceMeters>0}.orEmpty()
    val places=ex?.places?.count{it.createdAt>0&&yearOf(it.createdAt,zone)==year}?:0

    return YearReview(year,active.size,best,topMonth?.key,topMonth?.value?:0,
        meals.map{it.localDate}.toSet().size,meals.size,food.sumOf{it.nutrients.kcal?:0.0},food.sumOf{it.nutrients.protein?:0.0},goalDays,topFoods,
        food.sumOf{it.waterMl},waterGoalDays,
        w.map{it.localDate}.toSet().size,w.size,w.sumOf{it.minutes},w.sumOf{it.kcal?:0.0},lifted,topExercise,
        st.sumOf{it.steps.toLong()},st.size,bestStep,
        wt.firstOrNull()?.kg,wt.lastOrNull()?.kg,wt.size,
        p.size,p.sumOf{it.total},p.sumOf{it.foodTotal},topStore,
        findings,walks.size,walks.sumOf{it.distanceMeters},places,
        medicationIntakes.count{inYear(it.localDate)}+food.count{it.supplement!=null})
}

/** The recap is offered on the overview from 1 December to 31 January; in January it is about the year just ended. */
fun yearRecapOffer(today:LocalDate):Int? = when {
    today.monthValue==12->today.year
    today.monthValue==1->today.year-1
    else->null
}
