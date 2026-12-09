package az.healthchecker.ui.dashboard
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import az.healthchecker.domain.*
import az.healthchecker.ui.Panel
import az.healthchecker.ui.SectionTitle
import az.healthchecker.ui.dayMonth
import java.time.LocalDate

private val FlameTop=Color(0xFFFFC53D)
private val FlameBottom=Color(0xFFFF5A1F)

/** A flame painted with a warm gradient; grey when the streak is not alive. */
@Composable fun StreakFlame(size:Dp,lit:Boolean=true,modifier:Modifier=Modifier) {
    val off=MaterialTheme.colorScheme.outlineVariant
    Icon(Icons.Filled.LocalFireDepartment,null,modifier.size(size)
        .graphicsLayer{compositingStrategy=CompositingStrategy.Offscreen}
        .drawWithContent{drawContent();drawRect(if(lit)Brush.verticalGradient(listOf(FlameTop,FlameBottom)) else Brush.verticalGradient(listOf(off,off)),blendMode=BlendMode.SrcAtop)},
        tint=Color.Black)
}

private fun weekLetter(date:String):String {
    val d=LocalDate.parse(date).dayOfWeek.value
    return if(Lang.en)listOf("M","T","W","T","F","S","S")[d-1] else listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс")[d-1]
}

/** Monday to Sunday: a flame for each logged day, an outlined circle for today, a dot for the rest. */
@Composable fun StreakWeek(streak:Streak,today:String,modifier:Modifier=Modifier) {
    val c=MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().testTag("streakWeek"),horizontalArrangement=Arrangement.SpaceBetween) {
        streak.week.forEach{(date,done)->
            Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Text(weekLetter(date),style=MaterialTheme.typography.labelSmall,color=if(date==today)c.onSurface else c.onSurfaceVariant,fontWeight=if(date==today)FontWeight.Bold else null)
                Box(Modifier.size(30.dp).clip(CircleShape).background(if(done)FlameBottom.copy(alpha=0.14f) else c.surfaceContainerHighest)
                    .then(if(date==today)Modifier.border(1.5.dp,if(done)FlameBottom else c.outline,CircleShape) else Modifier)
                    .semantics{contentDescription=dayMonth(date)+": "+if(done)tr("есть записи","logged") else tr("нет записей","not logged")},contentAlignment=Alignment.Center){
                    if(done)StreakFlame(18.dp) else if(date>today)Box(Modifier.size(4.dp).clip(CircleShape).background(c.outlineVariant))
                }
            }
        }
    }
}

/** From the milestone reached to the next one: a bar and "N days to the next milestone". */
@Composable fun MilestoneBar(streak:Streak) {
    val c=MaterialTheme.colorScheme
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        MilestoneBadge(streak.reached,true)
        Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(50)).background(c.surfaceContainerHighest)) {
            Box(Modifier.fillMaxWidth(streak.progress).fillMaxHeight().clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(listOf(FlameTop,FlameBottom))))
        }
        MilestoneBadge(streak.next,false)
    }
    Text(count(streak.toNext,"день","дня","дней","day","days")+tr(" до следующей вехи"," to unlock your next milestone"),
        style=MaterialTheme.typography.bodyMedium,color=c.onSurfaceVariant,modifier=Modifier.fillMaxWidth().testTag("streakToNext"),textAlign=TextAlign.Center)
}

@Composable private fun MilestoneBadge(days:Int,reached:Boolean) {
    val c=MaterialTheme.colorScheme
    Box(Modifier.size(40.dp).clip(CircleShape).background(if(reached&&days>0)FlameBottom.copy(alpha=0.16f) else c.surfaceContainerHighest)
        .border(1.5.dp,if(reached&&days>0)FlameBottom else c.outlineVariant,CircleShape),contentAlignment=Alignment.Center) {
        Text(if(days==0)"0" else "$days",style=MaterialTheme.typography.labelLarge,fontWeight=FontWeight.Bold,color=if(reached&&days>0)FlameBottom else c.onSurfaceVariant)
    }
}

/** The overview's streak card: the flame with the number of days, this week and the way to the next milestone. */
@Composable fun StreakCard(snapshot:UserSnapshot,open:()->Unit) {
    val today=LocalDate.now().toString()
    val streak=remember(snapshot,today){snapshot.streak(today)}
    OverviewCard(Modifier.clickable(onClick=open).testTag("streakCard")) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            StreakFlame(44.dp,streak.current>0)
            Column(Modifier.weight(1f)) {
                Text(count(streak.current,"день подряд","дня подряд","дней подряд","day streak","day streak").let{if(Lang.en)"${streak.current}-day streak" else it},
                    style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,modifier=Modifier.testTag("streakDays"))
                Text(when {
                    streak.current==0->tr("Запишите что-нибудь сегодня, чтобы начать серию","Log anything today to start a streak")
                    !streak.todayDone->tr("Запишите что-нибудь сегодня, чтобы не прервать серию","Log anything today to keep the streak")
                    else->tr("Сегодня засчитан · рекорд ","Today counts · best ")+count(streak.best,"день","дня","дней","day","days")
                },style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Outlined.ChevronRight,null,Modifier.size(20.dp))
        }
        StreakWeek(streak,today)
        MilestoneBar(streak)
    }
}

private fun groupIcon(g:AchievementGroup):ImageVector = when(g) {
    AchievementGroup.STREAK->Icons.Outlined.LocalFireDepartment
    AchievementGroup.FOOD->Icons.Outlined.Restaurant
    AchievementGroup.WATER->Icons.Outlined.WaterDrop
    AchievementGroup.TRAINING->Icons.Outlined.FitnessCenter
    AchievementGroup.STEPS->Icons.AutoMirrored.Outlined.DirectionsWalk
    AchievementGroup.BODY->Icons.Outlined.MonitorWeight
}

/** The streak in full (flame, week, milestones, best run) and every achievement goal with its progress. */
@Composable fun StreaksScreen(snapshot:UserSnapshot,back:()->Unit) {
    val today=LocalDate.now().toString()
    val streak=remember(snapshot,today){snapshot.streak(today)}
    val achievements=remember(snapshot,today,Lang.en){snapshot.achievements(today)}
    val c=MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(start=8.dp,end=16.dp,top=8.dp),verticalAlignment=Alignment.CenterVertically){
            IconButton(onClick=back){Icon(Icons.AutoMirrored.Outlined.ArrowBack,tr("Назад","Back"))}
            Text(tr("Серия и достижения","Streak and achievements"),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("streaksList"),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            item{Panel {
                Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally) {
                    StreakFlame(96.dp,streak.current>0)
                    Text("${streak.current}",fontSize=56.sp,fontWeight=FontWeight.Black,modifier=Modifier.testTag("streakBig"))
                    Text(tr("дней подряд","day streak"),style=MaterialTheme.typography.titleMedium,color=c.onSurfaceVariant)
                }
                StreakWeek(streak,today,Modifier.padding(top=8.dp))
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
                    Stat(tr("Рекорд","Best"),count(streak.best,"день","дня","дней","day","days"))
                    Stat(tr("Активных дней","Active days"),"${snapshot.activeDays().count{it<=today}}")
                }
            }}
            item{Panel {
                SectionTitle(tr("Вехи","Milestones"))
                MilestoneBar(streak)
                // The whole ladder of milestones: reached ones lit, the next one outlined.
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    STREAK_MILESTONES.take(7).forEach{m->
                        val reached=streak.best>=m
                        Column(horizontalAlignment=Alignment.CenterHorizontally){
                            StreakFlame(22.dp,reached)
                            Text("$m",style=MaterialTheme.typography.labelMedium,fontWeight=if(m==streak.next)FontWeight.Bold else null,color=if(reached)c.onSurface else c.onSurfaceVariant)
                        }
                    }
                }
                Text(tr("Серия идёт, пока каждый день есть хоть одна запись: еда, вода, тренировка или вес. Сегодняшний день можно закрыть до полуночи.",
                    "The streak goes on while every day has at least one entry: food, water, a workout or the weight. Today can be logged until midnight."),
                    style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
            }}
            item{SectionTitle(tr("Достижения","Achievements"),tr("Открыто ","Unlocked ")+"${achievements.count{it.unlocked}} / ${achievements.size}")}
            achievements.groupBy{it.group}.forEach{(group,list)->
                item(key=group.name){AchievementRow(group,list)}
            }
        }
    }
}

@Composable private fun Stat(label:String,value:String)=Column(horizontalAlignment=Alignment.CenterHorizontally){
    Text(value,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
    Text(label,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
}

/** One group of achievements: a badge per step, the next step to work on with its progress. */
@Composable private fun AchievementRow(group:AchievementGroup,list:List<Achievement>) {
    val c=MaterialTheme.colorScheme
    val next=list.firstOrNull{!it.unlocked}
    OverviewCard(Modifier.testTag("achievement-${group.name.lowercase()}")) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(c.primaryContainer),contentAlignment=Alignment.Center){Icon(groupIcon(group),null,tint=c.onPrimaryContainer)}
            Column(Modifier.weight(1f)) {
                Text((next?:list.last()).title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                Text(if(next==null)tr("Все ступени открыты ✨","Every step unlocked ✨") else next.description,style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
            }
            Text("${minOf((next?:list.last()).value,(next?:list.last()).target)}/${(next?:list.last()).target}",style=MaterialTheme.typography.labelLarge,color=c.primary)
        }
        LinearProgressIndicator({(next?:list.last()).progress},Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),trackColor=c.surfaceContainerHighest,drawStopIndicator={})
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            list.forEach{a->
                Surface(shape=RoundedCornerShape(50),color=if(a.unlocked)c.primary else c.surfaceContainerHighest,contentColor=if(a.unlocked)c.onPrimary else c.onSurfaceVariant,
                    border=if(a==next)BorderStroke(1.dp,c.primary) else null,modifier=Modifier.semantics{contentDescription=a.title+": "+if(a.unlocked)tr("открыто","unlocked") else tr("закрыто","locked")}) {
                    Row(Modifier.padding(horizontal=10.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        if(a.unlocked)Icon(Icons.Outlined.EmojiEvents,null,Modifier.size(14.dp))
                        Text("${a.target}",style=MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
