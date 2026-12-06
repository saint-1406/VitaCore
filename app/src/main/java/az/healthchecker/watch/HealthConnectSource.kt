package az.healthchecker.watch
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import az.healthchecker.domain.*
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId

/** Whether Health Connect can be used on this phone, and whether the user let the app read from it. */
enum class WatchStatus { UNSUPPORTED, INSTALL, UPDATE, NOT_CONNECTED, PARTIAL, CONNECTED }

/**
 * Reads steps, sleep, workouts and heart rate that a watch's app (Mi Fitness for Xiaomi watches) writes to Health
 * Connect, and weigh-ins from a smart scale. Read-only, on demand while the app is open: no background reading,
 * nothing is written back.
 */
object HealthConnectSource {
    const val PROVIDER="com.google.android.apps.healthdata"
    val permissions:Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(WeightRecord::class))
    /** Days of history shown; Health Connect itself lets an app read 30 days back from the first permission. */
    const val DAYS=7
    /** Weigh-ins are read further back: the energy expenditure looks at 4 weeks of weight. */
    const val WEIGHT_DAYS=30

    fun sdkStatus(context:Context):Int = HealthConnectClient.getSdkStatus(context,PROVIDER)
    suspend fun status(context:Context):WatchStatus = when(sdkStatus(context)) {
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> if(installed(context))WatchStatus.UPDATE else WatchStatus.INSTALL
        HealthConnectClient.SDK_AVAILABLE -> granted(context).let{g->when{g.containsAll(permissions)->WatchStatus.CONNECTED;g.any{it in permissions}->WatchStatus.PARTIAL;else->WatchStatus.NOT_CONNECTED}}
        else -> WatchStatus.UNSUPPORTED
    }
    private fun installed(context:Context):Boolean = runCatching{context.packageManager.getPackageInfo(PROVIDER,0);true}.getOrDefault(false)
    suspend fun granted(context:Context):Set<String> = HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions()

    /** Play Store page of Health Connect (Android 9–13 install it as an app; 14+ have it built in). */
    fun installIntent():Intent = Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id=$PROVIDER&url=healthconnect%3A%2F%2Fonboarding")).setPackage("com.android.vending").putExtra("overlay",true).putExtra("callerId","az.healthchecker.app")
    /** Health Connect's own screen: which apps write and read, and the permissions given to this app. */
    fun settingsIntent():Intent = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)

    /**
     * Reads [days] days up to [today] (7 for the screens; the export asks for more, Health Connect itself allows about 30
     * days before the first permission). Each kind is read on its own: a failure or a missing permission for one kind
     * leaves the others, and every kind reports what it found in [WatchData.checks].
     */
    suspend fun read(context:Context,today:LocalDate=LocalDate.now(),zone:ZoneId=ZoneId.systemDefault(),days:Int=DAYS):WatchData {
        val client=HealthConnectClient.getOrCreate(context);val granted=granted(context)
        val from=today.minusDays((days-1).toLong());val start=from.atStartOfDay(zone).toInstant();val now=Instant.now()
        val endOfToday=today.plusDays(1).atStartOfDay(zone).toInstant()
        val labels=Labels(context.packageManager)
        var data=WatchData()
        val checks=ArrayList<HcCheck>()
        // One kind: skipped without its permission; an exception becomes the kind's error instead of hiding everything.
        suspend fun kind(k:HcKind,permission:String,block:suspend ()->HcCheck) {
            if(permission !in granted){checks+=HcCheck(k,false);return}
            checks+=try{block()}catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){HcCheck(k,true,error=e.message?:e.javaClass.simpleName)}
        }
        kind(HcKind.STEPS,HealthPermission.getReadPermission(StepsRecord::class)) {
            val perDay=client.aggregateGroupByPeriod(AggregateGroupByPeriodRequest(setOf(StepsRecord.COUNT_TOTAL),
                TimeRangeFilter.between(from.atStartOfDay(),today.plusDays(1).atStartOfDay()),Period.ofDays(1)))
            val totals=perDay.mapNotNull{d->d.result[StepsRecord.COUNT_TOTAL]?.takeIf{it>0}?.let{d.startTime.toLocalDate().toString() to it}}.toMap()
            val sources=perDay.flatMap{d->d.result.dataOrigins.map{it.packageName}}.toMutableSet()
            // Health Connect's total counts only apps on its priority list for steps. An app missing from it (Mi Fitness
            // before it is ordered there) leaves the total empty, so such days fall back to the raw records — the
            // largest single source of the day, never the sum of sources.
            val raw=if(totals.size<days)readAll(client,StepsRecord::class,start,now).also{r->sources+=r.map{it.metadata.dataOrigin.packageName}} else emptyList()
            val bySource=stepsBySource(raw.map{RawSteps(it.startTime.atZone(zone).toLocalDate().toString(),it.metadata.dataOrigin.packageName,it.count)})
            data=data.copy(steps=(bySource+totals).mapValues{it.value.coerceIn(0,MAX_STEPS_PER_DAY.toLong()).toInt()},stepSources=sources.map(labels).toSet())
            HcCheck(HcKind.STEPS,true,data.steps.count{it.value>0},data.steps.filter{it.value>0}.keys.maxOrNull()?.let{LocalDate.parse(it).atStartOfDay(zone).toInstant()},data.stepSources)
        }
        kind(HcKind.SLEEP,HealthPermission.getReadPermission(SleepSessionRecord::class)) {
            // A night that started the evening before the first day still belongs to that day. The window reaches a day
            // past now: a watch app whose clock or time zone is off can write a night that seems to end in the future,
            // and every page is read, not only the first.
            val nights=readAll(client,SleepSessionRecord::class,start.minusSeconds(18*3600),endOfToday.plusSeconds(24*3600))
            data=data.copy(sleep=nights.map{n->
                val awake=n.stages.filter{it.stage in AWAKE_STAGES}.map{it.startTime to it.endTime}
                WatchSleep(n.startTime,n.endTime,asleepMinutes(n.startTime,n.endTime,awake),labels(n.metadata.dataOrigin.packageName))
            }.filter{it.date(zone)>=from.toString()}.sortedByDescending{it.end})
            HcCheck(HcKind.SLEEP,true,nights.size,nights.maxOfOrNull{it.endTime},nights.map{labels(it.metadata.dataOrigin.packageName)}.toSet(),ahead=nights.count{it.endTime.isAfter(now.plusSeconds(600))})
        }
        val heart=HealthPermission.getReadPermission(HeartRateRecord::class) in granted
        kind(HcKind.WORKOUTS,HealthPermission.getReadPermission(ExerciseSessionRecord::class)) {
            val sessions=readAll(client,ExerciseSessionRecord::class,start,endOfToday)
            data=data.copy(workouts=sessions.map{s->
                val avg=if(heart)runCatching{client.aggregate(AggregateRequest(setOf(HeartRateRecord.BPM_AVG),TimeRangeFilter.between(s.startTime,s.endTime)))[HeartRateRecord.BPM_AVG]?.toInt()}.getOrNull() else null
                WatchWorkout(s.startTime,s.endTime,activity(s.exerciseType),s.title?.takeIf{it.isNotBlank()},avg,labels(s.metadata.dataOrigin.packageName))
            }.sortedByDescending{it.start})
            HcCheck(HcKind.WORKOUTS,true,sessions.size,sessions.maxOfOrNull{it.endTime},data.workouts.map{it.source}.toSet(),ahead=sessions.count{it.endTime.isAfter(now.plusSeconds(600))})
        }
        kind(HcKind.HEART,HealthPermission.getReadPermission(HeartRateRecord::class)) {
            // The day's average for each of the days, for the overview of any date.
            val perDay=client.aggregateGroupByPeriod(AggregateGroupByPeriodRequest(setOf(HeartRateRecord.BPM_AVG),
                TimeRangeFilter.between(from.atStartOfDay(),today.plusDays(1).atStartOfDay()),Period.ofDays(1)))
            data=data.copy(heartByDay=perDay.mapNotNull{d->d.result[HeartRateRecord.BPM_AVG]?.let{d.startTime.toLocalDate().toString() to it.toInt()}}.toMap())
            val r=client.aggregate(AggregateRequest(setOf(HeartRateRecord.BPM_MIN,HeartRateRecord.BPM_AVG,HeartRateRecord.BPM_MAX),TimeRangeFilter.between(today.atStartOfDay(zone).toInstant(),now)))
            val min=r[HeartRateRecord.BPM_MIN];val avg=r[HeartRateRecord.BPM_AVG];val max=r[HeartRateRecord.BPM_MAX]
            if(min!=null&&avg!=null&&max!=null)data=data.copy(heartToday=HeartRange(min.toInt(),avg.toInt(),max.toInt()),heartSources=r.dataOrigins.map{labels(it.packageName)}.toSet())
            HcCheck(HcKind.HEART,true,data.heartByDay.size,data.heartByDay.keys.maxOrNull()?.let{LocalDate.parse(it).atStartOfDay(zone).toInstant()},data.heartSources+perDay.flatMap{d->d.result.dataOrigins.map{labels(it.packageName)}})
        }
        kind(HcKind.WEIGHT,HealthPermission.getReadPermission(WeightRecord::class)) {
            val since=today.minusDays((maxOf(WEIGHT_DAYS,days)-1).toLong()).atStartOfDay(zone).toInstant()
            val weights=readAll(client,WeightRecord::class,since,endOfToday)
            data=data.copy(weights=weights.map{ScaleWeight(it.time,it.weight.inKilograms,labels(it.metadata.dataOrigin.packageName))}.sortedByDescending{it.time})
            HcCheck(HcKind.WEIGHT,true,weights.size,weights.maxOfOrNull{it.time},data.weights.map{it.source}.toSet())
        }
        return data.copy(checks=checks)
    }

    /** Every page of one kind of record in a time range (up to 30 pages of 1000). */
    private suspend fun <T:androidx.health.connect.client.records.Record> readAll(client:HealthConnectClient,type:kotlin.reflect.KClass<T>,start:Instant,end:Instant):List<T> {
        val out=ArrayList<T>();var token:String?=null
        repeat(30){
            val page=client.readRecords(ReadRecordsRequest(type,TimeRangeFilter.between(start,end),pageSize=1000,pageToken=token))
            out+=page.records;token=page.pageToken;if(token==null)return out
        }
        return out
    }
    private val AWAKE_STAGES=setOf(SleepSessionRecord.STAGE_TYPE_AWAKE,SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED,SleepSessionRecord.STAGE_TYPE_OUT_OF_BED)
    private fun activity(type:Int):WatchActivity = when(type) {
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> WatchActivity.WALK
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> WatchActivity.RUN
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING,ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> WatchActivity.BIKE
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> WatchActivity.SWIM
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING,ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS -> WatchActivity.STRENGTH
        ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> WatchActivity.YOGA
        ExerciseSessionRecord.EXERCISE_TYPE_PILATES -> WatchActivity.PILATES
        ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING -> WatchActivity.STRETCH
        ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> WatchActivity.HIKE
        ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL -> WatchActivity.ELLIPTICAL
        ExerciseSessionRecord.EXERCISE_TYPE_ROWING,ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE -> WatchActivity.ROWING
        ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> WatchActivity.HIIT
        else -> WatchActivity.OTHER
    }
    /** The installed app's name for a package, cached per read. */
    private class Labels(private val pm:PackageManager):(String)->String {
        private val cache=HashMap<String,String>()
        override fun invoke(p:String):String = cache.getOrPut(p){sourceName(p,runCatching{pm.getApplicationLabel(pm.getApplicationInfo(p,0)).toString()}.getOrNull())}
    }
}
