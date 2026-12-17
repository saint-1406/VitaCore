package az.healthchecker.ui.dashboard

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import az.healthchecker.domain.*
import az.healthchecker.ui.number
import az.healthchecker.ui.KCAL
import az.healthchecker.ui.theme.AnimeIcon
import az.healthchecker.ui.theme.AnimeIcons
import az.healthchecker.ui.theme.Glyph
import az.healthchecker.ui.theme.Mascot
import az.healthchecker.ui.theme.reducedMotion
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The overview card that invites to the year's recap in December and January. */
@Composable fun YearRecapCard(year:Int,open:()->Unit) {
    OverviewCard(Modifier.clickable(onClick=open).testTag("yearCard"),accent=true) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            AnimeIcon(AnimeIcons.Sparkle,null,size=40.dp)
            Column(Modifier.weight(1f)) {
                Text(tr("Ваш $year год","Your $year"),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                Text(tr("Итоги года с картинками: еда, вода, тренировки, шаги и находки","The year's recap with pictures: food, water, workouts, steps and findings"),
                    style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Outlined.ChevronRight,null,Modifier.size(20.dp))
        }
    }
}

private class Slide(val key:String,val content:@Composable ()->Unit)

/** "Your year": slides of the year's recap, one per topic with something to show, swiped or tapped through. */
@Composable fun YearScreen(snapshot:UserSnapshot,startYear:Int?=null,back:()->Unit) {
    val today=LocalDate.now()
    val years=remember(snapshot,today){snapshot.reviewYears(today)}
    var year by rememberSaveable{mutableIntStateOf(startYear?.takeIf{it in years}?:yearRecapOffer(today)?.takeIf{it in years}?:years.first())}
    val review=remember(snapshot,year,Lang.en){snapshot.yearReview(year)}
    val slides=remember(review,Lang.en){slidesFor(review,snapshot.profile)}
    val pager=rememberPagerState{slides.size}
    val scope=rememberCoroutineScope()
    LaunchedEffect(year){pager.scrollToPage(0)}
    val c=MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().testTag("yearScreen")) {
        Row(Modifier.padding(start=8.dp,end=16.dp,top=8.dp),verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=back){Icon(Icons.AutoMirrored.Outlined.ArrowBack,tr("Назад","Back"))}
            Text(tr("Ваш год","Your year"),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
        }
        if(years.size>1)Row(Modifier.padding(horizontal=16.dp).fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            years.forEach{y->FilterChip(y==year,{year=y},{Text("$y")},modifier=Modifier.testTag("year-$y"))}
        }
        // Story-style progress: one segment per slide.
        Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            repeat(slides.size){i->Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(if(i<=pager.currentPage)c.primary else c.surfaceContainerHighest))}
        }
        HorizontalPager(pager,Modifier.weight(1f).fillMaxWidth().testTag("yearPager"),key={slides[it].key}) {page->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=20.dp).testTag("yearSlide-${slides[page].key}"),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)){slides[page].content()}
        }
        Row(Modifier.fillMaxWidth().padding(16.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            Text("${pager.currentPage+1} / ${slides.size}",style=MaterialTheme.typography.labelLarge,color=c.onSurfaceVariant)
            if(pager.currentPage<slides.size-1)Button(onClick={scope.launch{pager.animateScrollToPage(pager.currentPage+1)}},modifier=Modifier.testTag("yearNext")){Text(tr("Дальше","Next"))}
            else OutlinedButton(onClick=back){Text(tr("Готово","Done"))}
        }
    }
}

private fun monthName(m:Int)=Month.of(m).getDisplayName(TextStyle.FULL_STANDALONE,Lang.locale)
private fun dayMonthText(date:String)=LocalDate.parse(date).let{"${it.dayOfMonth} "+it.month.getDisplayName(TextStyle.FULL,Lang.locale)}
private fun kg(x:Double,d:Int=1)=number(x,d)+" "+tr("кг","kg")
/** Just the word of a count: дня / days. */
private fun word(n:Int,one:String,few:String,many:String,enOne:String,enMany:String)=count(n,one,few,many,enOne,enMany).substringAfter(' ')
private fun thousands(x:Long)=String.format(Lang.locale,"%,d",x).replace(',',' ')

private fun slidesFor(r:YearReview,profile:Profile?):List<Slide> = buildList {
    add(Slide("intro"){
        Scene(null,listOf(AnimeIcons.Sakura,AnimeIcons.Sparkle,AnimeIcons.Heart),mascot=true)
        Kicker(tr("Ваш","Your"));Big("${r.year}")
        if(r.empty)Caption(tr("За этот год пока нет записей. Записывайте еду, воду и тренировки — и здесь появятся итоги ✿","Nothing logged this year yet. Log food, water and workouts and your recap will appear here ✿"))
        else {
            Caption(tr("Вот каким был ваш год в VitaCore. Листайте дальше ✿","This is how your year in VitaCore went. Swipe on ✿"))
            Facts(listOfNotNull(
                tr("Активных дней","Active days") to "${r.activeDays}",
                (tr("Самая длинная серия","Longest streak") to count(r.bestStreak,"день","дня","дней","day","days")).takeIf{r.bestStreak>0},
                r.topMonth?.let{tr("Самый активный месяц","Most active month") to monthName(it)+" · "+count(r.topMonthDays,"день","дня","дней","day","days")},
            ))
        }
    })
    if(r.foodEntries>0)add(Slide("food"){
        Scene(AnimeIcons.Nutrition,listOf(AnimeIcons.Sakura,AnimeIcons.Heart,AnimeIcons.Sparkle))
        Kicker(tr("Еда","Food"));Big(thousands(r.foodEntries.toLong()));Caption(word(r.foodEntries,"запись еды","записи еды","записей еды","food entry","food entries")+tr(" за "," over ")+count(r.foodDays,"день","дня","дней","day","days"))
        Facts(listOfNotNull(
            tr("Всего калорий","Calories in all") to "≈ ${thousands(r.kcal.toLong())} $KCAL",
            (tr("В среднем в день с едой","Average per logged day") to "${number(r.kcal/r.foodDays)} $KCAL").takeIf{r.foodDays>0},
            (tr("Белка за год","Protein in the year") to kg(r.protein/1000)).takeIf{r.protein>0},
            (tr("Дней в пределах цели","Days on target") to "${r.goalDays}").takeIf{r.goalDays>0},
        ))
        if(r.topFoods.isNotEmpty()){
            Kicker(tr("Любимое","Favourites"))
            r.topFoods.forEachIndexed{i,(name,n)->Fact("${i+1}. $name",count(n,"раз","раза","раз","time","times"))}
        }
    })
    if(r.waterMl>0)add(Slide("water"){
        Scene(AnimeIcons.Water,listOf(AnimeIcons.Sparkle,AnimeIcons.Water,AnimeIcons.Sakura))
        Kicker(tr("Вода","Water"));Big(number(r.waterMl/1000,if(r.waterMl<10_000)1 else 0)+" "+tr("л","L"));Caption(tr("выпито и записано за год","drunk and logged in the year"))
        Facts(listOfNotNull(
            tr("Это примерно","That's about") to count((r.waterMl/250).toInt(),"стакан","стакана","стаканов","glass","glasses"),
            (tr("Или ванн по 150 л","Or 150 L bathtubs") to number(r.waterMl/150_000,1)).takeIf{r.waterMl>=15_000},
            (tr("Дней с нормой воды","Days at the water goal") to "${r.waterGoalDays}").takeIf{r.waterGoalDays>0},
        ))
    })
    if(r.exercises>0)add(Slide("training"){
        Scene(AnimeIcons.Workouts,listOf(AnimeIcons.Sparkle,AnimeIcons.Heart,AnimeIcons.Sparkle))
        Kicker(tr("Тренировки","Workouts"));Big("${r.workoutDays}");Caption(word(r.workoutDays,"тренировочный день","тренировочных дня","тренировочных дней","training day","training days"))
        Facts(listOfNotNull(
            tr("Упражнений выполнено","Exercises done") to "${r.exercises}",
            tr("Время в движении","Time moving") to if(r.minutes>=120)number(r.minutes/60,1)+" "+tr("ч","h") else number(r.minutes)+" "+tr("мин","min"),
            (tr("Сожжено на тренировках","Burned in workouts") to "≈ ${thousands(r.burnedKcal.toLong())} $KCAL").takeIf{r.burnedKcal>0},
            (tr("Поднято за год","Lifted in the year") to if(r.liftedKg>=1000)number(r.liftedKg/1000,1)+" "+tr("т","t") else kg(r.liftedKg,0)).takeIf{r.liftedKg>0},
            r.topExercise?.let{(name,n)->tr("Любимое упражнение","Favourite exercise") to "$name · $n"},
        ))
    })
    if(r.steps>0)add(Slide("steps"){
        Scene(AnimeIcons.Steps,listOf(AnimeIcons.Sakura,AnimeIcons.Sparkle,AnimeIcons.Heart))
        Kicker(tr("Шаги","Steps"));Big(thousands(r.steps));Caption(tr("шагов за год","steps in the year"))
        val km=profile?.let{r.steps*stepLengthMeters(it)/1000}
        Facts(listOfNotNull(
            km?.let{tr("Это примерно","That's about") to number(it)+" "+tr("км","km")},
            km?.takeIf{it>=42.2}?.let{tr("Марафонов","Marathons") to number(it/42.195,1)},
            (tr("В среднем в день","Average per day") to thousands(r.steps/r.stepDays)).takeIf{r.stepDays>0},
            r.bestStepDay?.let{(d,n)->tr("Рекордный день","Best day") to dayMonthText(d)+" · "+thousands(n.toLong())},
        ))
    })
    if(r.weighIns>0)add(Slide("body"){
        Scene(AnimeIcons.Weight,listOf(AnimeIcons.Heart,AnimeIcons.Sparkle,AnimeIcons.Sakura))
        Kicker(tr("Тело","Body"))
        val ch=r.weightChange
        if(ch!=null){Big((if(ch>0)"+" else if(ch<0)"−" else "")+kg(kotlin.math.abs(ch)));Caption(tr("изменение веса за год","weight change in the year"))}
        else {Big(kg(r.weightLast!!));Caption(tr("ваш вес по последнему взвешиванию","your weight at the last weigh-in"))}
        Facts(listOfNotNull(
            tr("Взвешиваний","Weigh-ins") to "${r.weighIns}",
            r.weightFirst?.takeIf{r.weighIns>=2}?.let{tr("Первое","First") to kg(it)},
            r.weightLast?.takeIf{r.weighIns>=2}?.let{tr("Последнее","Last") to kg(it)},
        ))
    })
    if(r.purchases>0)add(Slide("shopping"){
        Scene(AnimeIcons.Shopping,listOf(AnimeIcons.Sparkle,AnimeIcons.Sakura,AnimeIcons.Heart))
        Kicker(tr("Покупки","Shopping"));Big(manat(r.spent));Caption(count(r.purchases,"покупка за год","покупки за год","покупок за год","purchase in the year","purchases in the year"))
        Facts(listOfNotNull(
            (tr("Из них на еду","Of that on food") to manat(r.foodSpent)+if(r.spent>0)" · ${number(r.foodSpent/r.spent*100)}%" else "").takeIf{r.foodSpent>0},
            r.topStore?.let{(s,n)->tr("Любимый магазин","Favourite shop") to "$s · $n"},
        ))
    })
    if(r.findings+r.walks+r.places>0)add(Slide("explore"){
        Scene(AnimeIcons.Explore,listOf(AnimeIcons.Sakura,AnimeIcons.Sparkle,AnimeIcons.Heart))
        Kicker(tr("Находки","Findings"))
        if(r.findings>0){Big("${r.findings}");Caption(tr("находок сохранено","findings saved"))} else {Big(number(r.walkMeters/1000,1)+" "+tr("км","km"));Caption(tr("пройдено на прогулках","walked on recorded walks"))}
        Facts(listOfNotNull(
            (tr("Прогулок записано","Walks recorded") to "${r.walks} · "+number(r.walkMeters/1000,1)+" "+tr("км","km")).takeIf{r.walks>0},
            (tr("Мест отмечено","Places saved") to "${r.places}").takeIf{r.places>0},
        ))
    })
    if(!r.empty)add(Slide("final"){
        Scene(AnimeIcons.Heart,listOf(AnimeIcons.Sakura,AnimeIcons.Sparkle,AnimeIcons.Sakura),mascot=true)
        Kicker(tr("Итог","In short"));Big(tr("Сугой!","Sugoi!"))
        Caption(tr("Каждая запись — шаг заботы о себе. Спасибо, что этот год был с VitaCore. Увидимся в ${r.year+1}! ✿",
            "Every entry is a step of self-care. Thank you for spending this year with VitaCore. See you in ${r.year+1}! ✿"))
        Facts(listOfNotNull(
            tr("Активных дней","Active days") to "${r.activeDays}",
            (tr("Записей еды","Food entries") to "${r.foodEntries}").takeIf{r.foodEntries>0},
            (tr("Литров воды","Litres of water") to number(r.waterMl/1000)).takeIf{r.waterMl>0},
            (tr("Тренировочных дней","Training days") to "${r.workoutDays}").takeIf{r.workoutDays>0},
            (tr("Шагов","Steps") to thousands(r.steps)).takeIf{r.steps>0},
            (tr("Приёмов витаминов и лекарств","Vitamin and medicine doses") to "${r.medicationIntakes}").takeIf{r.medicationIntakes>0},
        ))
    })
}

@Composable private fun Kicker(text:String)=Text(text.uppercase(Lang.locale),style=MaterialTheme.typography.labelLarge,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary,letterSpacing=2.sp)
@Composable private fun Big(text:String)=Text(text,fontSize=48.sp,lineHeight=52.sp,fontWeight=FontWeight.Black,textAlign=TextAlign.Center,modifier=Modifier.testTag("yearBig"))
@Composable private fun Caption(text:String)=Text(text,style=MaterialTheme.typography.bodyLarge,textAlign=TextAlign.Center,color=MaterialTheme.colorScheme.onSurfaceVariant)
@Composable private fun Facts(rows:List<Pair<String,String>>)=Column(Modifier.fillMaxWidth().padding(top=6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){rows.forEach{(k,v)->Fact(k,v)}}
@Composable private fun Fact(label:String,value:String) {
    val c=MaterialTheme.colorScheme
    Surface(shape=MaterialTheme.shapes.large,color=c.surfaceContainerHigh,modifier=Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal=14.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Text(label,style=MaterialTheme.typography.bodyMedium,color=c.onSurfaceVariant,modifier=Modifier.weight(1f))
            Text(value,style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.Bold,textAlign=TextAlign.End)
        }
    }
}

/**
 * A slide's illustration: a glowing disc with slowly turning rays and a dotted orbit, the topic's sticker (or the
 * mascot) large in the middle and small stickers floating around it.
 */
@Composable private fun Scene(main:Glyph?,around:List<Glyph>,mascot:Boolean=false,size:Dp=230.dp) {
    val c=MaterialTheme.colorScheme
    val still=reducedMotion()
    val t=if(still)0f else rememberInfiniteTransition("yearScene").animateFloat(0f,1f,infiniteRepeatable(tween(24_000,easing=LinearEasing)),"spin").value
    val bob=if(still)0f else rememberInfiniteTransition("yearBob").animateFloat(0f,1f,infiniteRepeatable(tween(1800,easing=FastOutSlowInEasing),RepeatMode.Reverse),"bob").value
    Box(Modifier.padding(top=8.dp).size(size).testTag("yearScene"),contentAlignment=Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r=this.size.minDimension/2;val o=center
            drawCircle(Brush.radialGradient(listOf(c.primary.copy(alpha=0.32f),c.tertiary.copy(alpha=0.12f),Color.Transparent),o,r),r,o)
            rotate(t*360f,o) {
                for(k in 0 until 12){
                    val a=(2*PI*k/12).toFloat()
                    drawLine(c.primary.copy(alpha=0.16f),Offset(o.x+cos(a)*r*0.5f,o.y+sin(a)*r*0.5f),Offset(o.x+cos(a)*r*0.95f,o.y+sin(a)*r*0.95f),strokeWidth=r*0.06f,cap=androidx.compose.ui.graphics.StrokeCap.Round)
                }
            }
            drawCircle(c.primary.copy(alpha=0.35f),r*0.78f,o,style=Stroke(2.dp.toPx(),pathEffect=androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(),8.dp.toPx()))))
            // Twinkles at fixed spots.
            listOf(0.1f to 0.2f,0.85f to 0.15f,0.92f to 0.7f,0.15f to 0.85f,0.5f to 0.05f).forEachIndexed{i,(x,y)->
                val tw=0.5f+0.5f*sin((t*12+i)*2*PI.toFloat())
                drawCircle(c.tertiary.copy(alpha=0.35f+0.45f*tw),3.dp.toPx()*(0.7f+0.5f*tw),Offset(this.size.width*x,this.size.height*y))
            }
        }
        val lift=(-6*bob).dp
        if(mascot)Mascot(true,Modifier.size(size*0.5f).offset(y=lift))
        else if(main!=null)AnimeIcon(main,null,size=size*0.5f,modifier=Modifier.offset(y=lift))
        around.take(3).forEachIndexed{i,g->
            val a=(2*PI*(i/3.0+t)).toFloat()-PI.toFloat()/2
            val rr=size*0.39f
            AnimeIcon(g,null,tint=if(i==1)c.tertiary else c.primary,size=size*0.17f,modifier=Modifier.offset(x=rr*cos(a),y=rr*sin(a)+(4*bob*(if(i%2==0)1 else -1)).dp))
        }
    }
}
