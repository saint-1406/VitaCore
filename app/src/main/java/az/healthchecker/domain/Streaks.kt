package az.healthchecker.domain
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Day streaks and achievements. Nothing is stored: everything is worked out from the diary, so edits and deletions
 * are always reflected.
 *
 * A day counts for the streak when anything was logged on it: food or water, a workout, the weight, or the day was
 * marked complete. Today not being logged yet does not break the streak; it only ends after a whole day is missed.
 */
fun UserSnapshot.activeDays():Set<String> = buildSet {
    entries.forEach{add(it.localDate)};workouts.forEach{add(it.localDate)};weights.forEach{add(it.date)};addAll(completedDays)
}

/** Milestones of the streak, in days. */
val STREAK_MILESTONES=listOf(3,7,14,30,60,100,150,200,365,500,730,1000)

data class Streak(
    /** Days in a row up to today (or up to yesterday when today is not logged yet). */
    val current:Int,
    /** The longest run of days ever. */
    val best:Int,
    val todayDone:Boolean,
    /** Monday to Sunday of the current week: date and whether it counted. */
    val week:List<Pair<String,Boolean>>,
    /** The milestone already reached (0 before the first) and the next one. */
    val reached:Int,val next:Int,
) {
    val toNext:Int get() = next-current
    /** Share of the way from the last milestone to the next. */
    val progress:Float get() = if(next<=reached)1f else ((current-reached).toFloat()/(next-reached)).coerceIn(0f,1f)
}

fun streakOf(days:Set<String>,today:String):Streak {
    val t=LocalDate.parse(today)
    val done=today in days
    var d=if(done)t else t.minusDays(1)
    var current=0
    while(d.toString() in days){current++;d=d.minusDays(1)}
    // Longest run: walk the sorted dates once (future dates from a wrong clock are ignored).
    var best=0;var run=0;var prev:LocalDate?=null
    for(s in days.filter{it<=today}.sorted()){
        val x=runCatching{LocalDate.parse(s)}.getOrNull()?:continue
        run=if(prev!=null&&prev.plusDays(1)==x)run+1 else 1
        best=maxOf(best,run);prev=x
    }
    val monday=t.with(DayOfWeek.MONDAY)
    val week=(0L..6L).map{monday.plusDays(it).toString().let{s->s to (s in days)}}
    val reached=STREAK_MILESTONES.lastOrNull{it<=current}?:0
    val next=STREAK_MILESTONES.firstOrNull{it>current}?:(current/1000+1)*1000
    return Streak(current,maxOf(best,current),done,week,reached,next)
}

fun UserSnapshot.streak(today:String):Streak = streakOf(activeDays(),today)

enum class AchievementGroup { STREAK, FOOD, WATER, TRAINING, STEPS, BODY }

/** An achievement with its progress: [value] of [target]; it is unlocked once the value reaches the target. */
data class Achievement(val id:String,val group:AchievementGroup,val title:String,val description:String,val value:Int,val target:Int) {
    val unlocked:Boolean get() = value>=target
    val progress:Float get() = (value.toFloat()/target).coerceIn(0f,1f)
}

/**
 * The achievement goals. Each group has steps of growing difficulty; days are counted once even when several
 * entries were logged that day.
 */
fun UserSnapshot.achievements(today:String):List<Achievement> {
    val s=streak(today)
    val foodDays=entries.filter{it.waterMl<=0.0}.map{it.localDate}.toSet().size
    val byDay=entries.groupBy{it.localDate}
    val waterDays=byDay.count{(d,e)->
        val goal=goals.filter{it.effectiveFrom<=d}.maxByOrNull{it.effectiveFrom}?.waterMl?:2000.0
        e.sumOf{it.waterMl}>=goal
    }
    val proteinDays=byDay.count{(d,e)->
        val goal=goals.filter{it.effectiveFrom<=d}.maxByOrNull{it.effectiveFrom}?.protein?:return@count false
        goal>0&&e.sumOf{it.nutrients.protein?:0.0}>=goal
    }
    val workoutDays=workouts.map{it.localDate}.toSet().size
    val records=workouts.groupBy{it.exerciseId}.values.sumOf{h->recordsAtTheTime(h.sortedWith(compareBy({it.localDate},{it.instant}))).size}
    val stepDays=steps.count{it.steps>=10_000}
    val weighDays=weights.map{it.date}.toSet().size
    val list=mutableListOf<Achievement>()
    fun add(id:String,g:AchievementGroup,ru:String,en:String,dru:String,den:String,value:Int,targets:List<Int>)=targets.forEach{n->
        list+=Achievement("$id-$n",g,tr(ru,en).replace("%n","$n"),tr(dru,den).replace("%n","$n"),value,n)
    }
    add("streak",AchievementGroup.STREAK,"Серия %n дней","%n-day streak","%n дней подряд с записями","%n days in a row with entries",s.best,listOf(7,30,100,365))
    add("food",AchievementGroup.FOOD,"Дневник: %n дней","Diary: %n days","Записать еду в %n разных днях","Log food on %n different days",foodDays,listOf(1,10,50,200))
    add("protein",AchievementGroup.FOOD,"Белок: %n дней","Protein: %n days","Набрать норму белка %n раз","Reach the protein goal %n times",proteinDays,listOf(5,30,100))
    add("water",AchievementGroup.WATER,"Вода: %n дней","Water: %n days","Выпить дневную норму воды %n раз","Drink the daily water goal %n times",waterDays,listOf(3,30,100))
    add("workout",AchievementGroup.TRAINING,"Тренировки: %n","Workouts: %n","Тренироваться в %n разных днях","Train on %n different days",workoutDays,listOf(1,10,50,150))
    add("record",AchievementGroup.TRAINING,"Рекорды: %n","Records: %n","Поставить %n личных рекордов","Set %n personal records",records,listOf(1,10,50))
    add("steps",AchievementGroup.STEPS,"10 000 шагов × %n","10,000 steps × %n","Пройти 10 000 шагов за день %n раз","Walk 10,000 steps in a day %n times",stepDays,listOf(1,10,50))
    add("weigh",AchievementGroup.BODY,"Взвешивания: %n","Weigh-ins: %n","Записать вес в %n разных днях","Log the weight on %n different days",weighDays,listOf(1,10,50))
    return list
}
