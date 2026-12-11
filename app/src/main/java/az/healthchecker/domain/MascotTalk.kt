package az.healthchecker.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import kotlin.math.roundToInt

/**
 * What the anime mascot says at the top of the overview. The first line is about the day (food against the goal);
 * after it come lines that fit the moment (time of day, weekday, season, water, protein, steps, streak, workout) and a
 * large pool of general ones: tips, facts, jokes and app hints. The overview shows one and the next on every tap.
 */
data class MascotMood(
    val date:LocalDate,val hour:Int,val entries:Int,val kcal:Double,val kcalGoal:Double?,
    val protein:Double=0.0,val proteinGoal:Double?=null,val waterMl:Double=0.0,val waterGoal:Double?=null,
    val steps:Int=0,val streak:Int=0,val todayDone:Boolean=false,val workoutToday:Boolean=false,val restDay:Boolean=false,
)
data class MascotLine(val text:String,val happy:Boolean=false)

private fun n(x:Double)=x.roundToInt().toString()

/** The line about today's food against the calorie goal; [happy] when the goal is met. */
fun mascotStatus(m:MascotMood):MascotLine {
    val goal=m.kcalGoal;val kcal=m.kcal
    return when {
        m.entries==0&&m.waterMl<=0.0->MascotLine(tr("Охаё! ✿ Начнём день с завтрака и стакана воды?","Ohayo! ✿ Shall we start with breakfast and a glass of water?"))
        goal==null->MascotLine(tr("Ганбаттэ! Записывай еду — я всё посчитаю ✿","Ganbatte! Log your food and I'll count it all ✿"))
        kcal>goal*1.05->MascotLine(tr("Чуть больше цели — ничего, завтра новый день!","A bit over the goal — it's fine, tomorrow is a new day!"))
        kcal>=goal*0.95->MascotLine(tr("Сугой! Цель по калориям выполнена ✨","Sugoi! Calorie goal reached ✨"),true)
        else->MascotLine(tr("Ганбаттэ! До цели ещё ${n(goal-kcal)} ккал ✿","Ganbatte! ${n(goal-kcal)} kcal to go ✿"))
    }
}

/** Lines that fit this moment: the day's numbers, the time, the weekday and the season. */
fun mascotSituation(m:MascotMood):List<MascotLine> = buildList {
    fun say(ru:String,en:String,happy:Boolean=false)=add(MascotLine(tr(ru,en),happy))
    val h=m.hour
    // Time of day.
    when(h) {
        in 5..8->{say("Раннее утро — самое тихое время дня. Потянись как кошка ✿","Early morning is the quietest time of day. Stretch like a cat ✿")
            say("Доброе утро! Стакан воды после сна — лёгкий старт ☀","Good morning! A glass of water after sleep is an easy start ☀")}
        in 9..11->{say("Утро в разгаре! Белок на завтрак помогает дольше не хотеть есть","The morning is in full swing! Protein at breakfast keeps you full for longer")
            say("Окно, свет, движение — утренний набор бодрости ☀","A window, light and a bit of movement — the morning energy kit ☀")}
        in 12..14->{say("Время обеда! Половина тарелки овощей — и ты супергерой 🥗","Lunchtime! Half a plate of vegetables and you're a superhero 🥗")
            say("После обеда 10 минут прогулки — отличный ход ✿","A 10-minute walk after lunch is a great move ✿")}
        in 15..17->{say("Послеобеденная сонливость? Вода и пара приседаний разбудят лучше сладкого","Afternoon slump? Water and a few squats wake you up better than sweets")
            say("Полдник — хороший момент для фруктов или йогурта ✿","Afternoon snack time — a good moment for fruit or yoghurt ✿")}
        in 18..21->{say("Вечер! Лёгкий ужин и спокойная прогулка — красота 🌙","Evening! A light dinner and a calm walk — lovely 🌙")
            say("Самое время подвести итоги дня в дневнике ✿","A good time to wrap up the day in the diary ✿")}
        in 22..23->{say("Поздно уже… Экран потемнее, и скоро спать 🌙","It's late… Dim the screen, sleep soon 🌙")
            say("Хороший сон — половина успеха. Оясуми! 💤","Good sleep is half the success. Oyasumi! 💤")}
        else->{say("Ночь на дворе! Даже супергероям нужен сон 💤","It's the middle of the night! Even superheroes need sleep 💤")
            say("Ночной перекус? Лучше вода или что-то лёгкое 🌙","A night snack? Water or something light is better 🌙")}
    }
    // Weekday.
    when(m.date.dayOfWeek) {
        DayOfWeek.MONDAY->{say("Понедельник — новая глава! Что будет главной целью недели?","Monday — a new chapter! What's this week's main goal?")
            say("Неделя начинается! Маленький шаг сегодня лучше большого плана на потом ✿","The week begins! A small step today beats a big plan for later ✿")}
        DayOfWeek.WEDNESDAY->say("Среда — половина недели позади. Держимся! ✿","Wednesday — half the week is done. Keep going! ✿")
        DayOfWeek.FRIDAY->{say("Пятница! Отпразднуем неделю прогулкой? 🎉","Friday! Celebrate the week with a walk? 🎉")
            say("Пятничное настроение — это хорошо. Только воду не забывай ✿","Friday mood is great. Just don't forget water ✿")}
        DayOfWeek.SATURDAY,DayOfWeek.SUNDAY->{say("Выходной! Время для долгой прогулки или нового рецепта ✿","Day off! Time for a long walk or a new recipe ✿")
            say("Выходные — лучший момент приготовить еду на неделю вперёд 🍱","The weekend is the best time to cook for the week ahead 🍱")}
        else->{}
    }
    // Season and dates.
    val d=m.date;val month=d.month
    when(month) {
        Month.DECEMBER,Month.JANUARY,Month.FEBRUARY->{say("Зима! Тёплый чай и прогулка в шарфе — уютно ❄","Winter! Warm tea and a walk in a scarf — cosy ❄")
            say("Зимой пить хочется меньше, а воде всё равно рады ❄","In winter you feel less thirsty, but your body still loves water ❄")}
        Month.MARCH,Month.APRIL,Month.MAY->{say("Весна! Сакура цветёт, и мы тоже 🌸","Spring! The sakura blooms, and so do we 🌸")
            say("Весной так приятно гулять — посчитаем шаги? 🌸","Spring walks are so nice — shall we count steps? 🌸")}
        Month.JUNE,Month.JULY,Month.AUGUST->{say("Лето! В жару воды нужно больше — бутылку с собой ☀","Summer! In the heat you need more water — take a bottle ☀")
            say("Летом гуляй утром или вечером, когда не так жарко ☀","In summer walk in the morning or evening when it's cooler ☀")}
        else->{say("Осень — время супов и уютных вечеров 🍂","Autumn — time for soups and cosy evenings 🍂")
            say("Осенью темнеет рано — прогулку лучше днём 🍂","It gets dark early in autumn — walk during the day 🍂")}
    }
    if(d.dayOfMonth==1)say("Первый день месяца — отличный момент начать что-то новое ✨","The first day of the month — a great moment to start something new ✨")
    if((month==Month.DECEMBER&&d.dayOfMonth>=20)||(month==Month.JANUARY&&d.dayOfMonth<=7)){
        say("Скоро Новый год! Загляни в «Ваш год» — там итоги 🎆","New Year is near! Have a look at Your year for the recap 🎆")
        say("Праздники — это радость, а не экзамен. Наслаждайся! 🎄","Holidays are for joy, not an exam. Enjoy! 🎄")
    }
    if(month==Month.MARCH&&d.dayOfMonth in 15..25)say("Новруз! Шакербура, пахлава и весна — Байрамыныз мубарек! 🌱","Novruz! Shakarbura, pakhlava and spring — happy holiday! 🌱")
    // The day's numbers.
    val waterGoal=m.waterGoal?:2000.0
    if(m.waterMl>=waterGoal)say("Вода на сегодня выпита! Ты как цветок после дождя 💧","Today's water is done! You're like a flower after rain 💧",true)
    else if(h>=14&&m.waterMl<waterGoal/3)say("Воды сегодня маловато. Стаканчик? 💧","Not much water today. A glass? 💧")
    else if(m.waterMl>0)say("Вода: ${n(m.waterMl)} из ${n(waterGoal)} мл. Ещё немного! 💧","Water: ${n(m.waterMl)} of ${n(waterGoal)} ml. A bit more! 💧")
    m.proteinGoal?.takeIf{it>0}?.let{g->
        if(m.protein>=g)say("Белок на сегодня набран — мышцы говорят спасибо 💪","Protein for today is done — your muscles say thanks 💪",true)
        else if(h>=17&&m.protein<g*0.6)say("Белка пока ${n(m.protein)} из ${n(g)} г. Яйца, творог или курица выручат","Protein so far ${n(m.protein)} of ${n(g)} g. Eggs, cottage cheese or chicken can help")
    }
    when {
        m.steps>=10_000->say("${m.steps} шагов! Сугой, ноги-ракеты 🚀","${m.steps} steps! Sugoi, rocket legs 🚀",true)
        m.steps>=5_000->say("Уже ${m.steps} шагов — половина пути до десяти тысяч ✿","Already ${m.steps} steps — halfway to ten thousand ✿")
        h>=18&&m.steps in 1..2_999->say("Шагов сегодня немного. Вечерняя прогулка? 🌙","Not many steps today. An evening walk? 🌙")
    }
    when {
        m.streak>=100->say("${m.streak} дней подряд! Это уже легенда ✨","${m.streak} days in a row! That's legendary ✨",true)
        m.streak>=30->say("Серия ${m.streak} дней — целый месяц заботы о себе 🔥","A ${m.streak}-day streak — a whole month of self-care 🔥",true)
        m.streak>=7->say("${m.streak} дней подряд! Огонёк серии горит ярко 🔥","${m.streak} days in a row! The streak flame burns bright 🔥")
        m.streak>=3->say("Серия ${m.streak} дня — так держать! 🔥","A ${m.streak}-day streak — keep it up! 🔥")
    }
    if(m.streak>0&&!m.todayDone&&h>=17)say("Не забудь записать что-нибудь сегодня, чтобы серия не прервалась 🔥","Remember to log something today to keep the streak 🔥")
    if(m.workoutToday)say("Тренировка сегодня есть — горжусь тобой! 💪","You trained today — I'm proud of you! 💪",true)
    else if(m.restDay)say("День отдыха — мышцы растут именно сейчас 😴","Rest day — this is when muscles grow 😴")
    else if(h in 16..20)say("Может, короткая тренировка? Даже 10 минут считаются ✿","Maybe a short workout? Even 10 minutes count ✿")
}

/** General lines: tips, facts, motivation, jokes and app hints. */
fun mascotGeneral():List<MascotLine> = GENERAL.map{(ru,en)->MascotLine(tr(ru,en))}

/** Every line for the moment: the status first, then the moment's lines, then the general pool. */
fun mascotLines(m:MascotMood):List<MascotLine> = listOf(mascotStatus(m))+mascotSituation(m)+mascotGeneral()

/**
 * The line to show for [turn]: turn 0 favours the day's status and the moment's lines; later turns walk a shuffled
 * order of all lines seeded by [seed], so taps bring new lines without quick repeats.
 */
fun pickMascotLine(lines:List<MascotLine>,situational:Int,turn:Int,seed:Long):MascotLine {
    if(lines.isEmpty())return MascotLine("✿")
    val rnd=java.util.Random(seed)
    if(turn==0){
        // The status line half of the time, otherwise one about this moment.
        return if(rnd.nextBoolean()||situational==0)lines[0] else lines[1+rnd.nextInt(situational)]
    }
    val order=(1 until lines.size).shuffled(kotlin.random.Random(seed)).ifEmpty{listOf(0)}
    return lines[order[(turn-1)%order.size]]
}

private val GENERAL:List<Pair<String,String>> = listOf(
    // Food and nutrition.
    "Овощи разных цветов — разные витамины. Собери радугу на тарелке 🌈" to "Vegetables of different colours bring different vitamins. Eat the rainbow 🌈",
    "Клетчатка любит тебя: овощи, бобовые, цельные злаки ✿" to "Fibre loves you: vegetables, beans and whole grains ✿",
    "Ешь медленно: сигнал сытости приходит минут через двадцать 🍙" to "Eat slowly: the feeling of fullness takes about twenty minutes to arrive 🍙",
    "Белок в каждом приёме пищи — простой способ дольше быть сытым" to "Protein at every meal is an easy way to stay full longer",
    "Орехи полезны, но калорийны — горсть, а не пакет 🥜" to "Nuts are good but calorie-dense — a handful, not a bag 🥜",
    "Соусы прячут много калорий. Записывай их тоже ✿" to "Sauces hide plenty of calories. Log them too ✿",
    "Голод иногда маскируется под жажду. Сначала вода, потом решаем 💧" to "Hunger sometimes hides thirst. Water first, then decide 💧",
    "Фрукт целиком сытнее, чем сок из него 🍎" to "A whole fruit is more filling than its juice 🍎",
    "Гречка, булгур, овсянка — крупы, которые долго держат сытость" to "Buckwheat, bulgur and oats keep you full for a long time",
    "Готовить дома — значит знать, что в тарелке 🍳" to "Cooking at home means knowing what's on your plate 🍳",
    "Сладкое не враг. Главное — сколько и как часто 🍡" to "Sweets aren't the enemy. It's about how much and how often 🍡",
    "Йогурт без сахара плюс ягоды — десерт, который за тебя 🍓" to "Plain yoghurt with berries — a dessert that's on your side 🍓",
    "Бобовые — белок и клетчатка в одной ложке 🫘" to "Beans and lentils — protein and fibre in one spoon 🫘",
    "Рыба пару раз в неделю — хорошая привычка 🐟" to "Fish a couple of times a week is a good habit 🐟",
    "Читаешь этикетки? Смотри на размер порции — там бывают сюрпризы" to "Reading labels? Check the serving size — there can be surprises",
    "Перекус по плану лучше, чем внезапный набег на холодильник ✿" to "A planned snack beats a surprise raid on the fridge ✿",
    "Специи добавляют вкус без калорий: куркума, зира, сумах ✨" to "Spices add flavour without calories: turmeric, cumin, sumac ✨",
    "Суп перед едой помогает съесть меньше основного блюда 🍲" to "Soup before a meal helps you eat less of the main course 🍲",
    "Взвешивать еду пару дней — лучший способ научиться видеть порции на глаз" to "Weighing food for a few days teaches you to judge portions by eye",
    "Тарелка поменьше — порция кажется больше. Маленький трюк ✿" to "A smaller plate makes a portion look bigger. A little trick ✿",
    "Зелень — почти без калорий и с кучей витаминов 🌿" to "Herbs and greens have almost no calories and lots of vitamins 🌿",
    "Яйцо — маленький сундучок белка 🥚" to "An egg is a tiny treasure chest of protein 🥚",
    "Чай с лимоном вместо третьей ложки сахара — уже победа ☕" to "Tea with lemon instead of a third spoon of sugar — that's a win ☕",
    "Ужин за пару часов до сна — и спится легче 🌙" to "Dinner a couple of hours before bed helps you sleep easier 🌙",
    "Не обязательно есть идеально. Достаточно чаще есть хорошо ✿" to "You don't have to eat perfectly. Just eat well more often ✿",
    // Water.
    "Бутылка воды на столе — и пить получается само собой 💧" to "A water bottle on the desk makes drinking happen by itself 💧",
    "Добавь в воду мяту, лимон или огурец — вкусно и без сахара 🍋" to "Add mint, lemon or cucumber to water — tasty and sugar-free 🍋",
    "Тело взрослого человека примерно на 60% состоит из воды 💧" to "An adult body is roughly 60% water 💧",
    "Кофе и чай тоже дают воду, но про обычную воду не забывай ☕" to "Coffee and tea give water too, but don't forget plain water ☕",
    "После тренировки — обязательно попей 💧" to "After a workout, be sure to drink 💧",
    // Movement.
    "Лестница вместо лифта — маленькая тренировка без абонемента 🏃" to "Stairs instead of the lift — a tiny workout without a gym pass 🏃",
    "Каждый час встань и пройдись пару минут. Спина скажет спасибо" to "Every hour stand up and walk for a couple of minutes. Your back will thank you",
    "Растяжка перед сном помогает расслабиться 🧘" to "Stretching before bed helps you relax 🧘",
    "Мышцы растут во время отдыха, а не только на тренировке 💪" to "Muscles grow while you rest, not just while you train 💪",
    "Лучшая тренировка — та, которую ты правда сделаешь ✿" to "The best workout is the one you'll actually do ✿",
    "Разговор по телефону? Отличный повод походить 📞" to "On a phone call? A great excuse to walk around 📞",
    "Приседания пока греется чайник — тренировка ниндзя 🥷" to "Squats while the kettle boils — ninja training 🥷",
    "Техника важнее веса. Сначала правильно, потом тяжело 💪" to "Technique beats weight. Right first, heavy later 💪",
    "Разминка — это не потеря времени, а страховка суставов" to "A warm-up isn't wasted time, it's insurance for your joints",
    "Прогулка после еды помогает сахару в крови оставаться ровнее 🚶" to "A walk after eating helps keep blood sugar steadier 🚶",
    "Планка 30 секунд — и ты уже молодец 🔥" to "A 30-second plank — and you're already doing great 🔥",
    "Танцевать под любимую песню — тоже кардио 💃" to "Dancing to your favourite song counts as cardio 💃",
    "Прогресс не всегда виден на весах. Посмотри, как сидит одежда ✿" to "Progress doesn't always show on the scale. Check how your clothes fit ✿",
    "Отдых между подходами — часть тренировки, не ленись отдыхать 😌" to "Rest between sets is part of training — don't skip it 😌",
    "Хочешь стать сильнее — понемногу добавляй вес или повторы 📈" to "Want to get stronger? Add a little weight or a few reps over time 📈",
    // Sleep and rest.
    "Сон 7–9 часов — секретная суперспособность 💤" to "7–9 hours of sleep is a secret superpower 💤",
    "Ложиться в одно и то же время — лучший будильник для тела 🌙" to "Going to bed at the same time is the best alarm for your body 🌙",
    "Недосып усиливает аппетит. Сон — тоже часть питания 💤" to "Too little sleep boosts appetite. Sleep is part of nutrition too 💤",
    "Прохладная тёмная комната — идеальная спальня 🌙" to "A cool, dark room is the ideal bedroom 🌙",
    "Кофе после обеда может мешать сну. Попробуй травяной чай ☕" to "Coffee after lunch can disturb sleep. Try herbal tea ☕",
    // Mind and mood.
    "Глубокий вдох на 4 счёта, выдох на 6 — и стало спокойнее 🌸" to "Breathe in for 4, out for 6 — and things feel calmer 🌸",
    "Улыбнись! Даже маленькая улыбка поднимает настроение ✿" to "Smile! Even a small smile lifts the mood ✿",
    "Назови три хорошие вещи за сегодня. Я начну: ты здесь ✨" to "Name three good things about today. I'll start: you're here ✨",
    "Маленькие шаги каждый день дают большие результаты 🐾" to "Small steps every day add up to big results 🐾",
    "Не сравнивай себя с другими. Сравнивай с собой вчерашним ✿" to "Don't compare yourself to others. Compare with yesterday's you ✿",
    "Ошибся — не страшно. Следующий приём пищи — новый шанс" to "Slipped up? No problem. The next meal is a new chance",
    "Ты делаешь больше, чем тебе кажется ✨" to "You're doing more than you think ✨",
    "Солнечный свет днём помогает лучше спать ночью ☀" to "Daylight in the daytime helps you sleep better at night ☀",
    "Отложи телефон на пять минут и просто посмотри в окно 🌤" to "Put the phone down for five minutes and just look out of the window 🌤",
    "Правило 20-20-20: каждые 20 минут смотри 20 секунд вдаль 👀" to "The 20-20-20 rule: every 20 minutes look into the distance for 20 seconds 👀",
    "Расправь плечи и подними голову — вот так, сугой! ✿" to "Roll your shoulders back and lift your head — like that, sugoi! ✿",
    "Позвони кому-нибудь близкому. Это тоже забота о здоровье 💌" to "Call someone close. That's health care too 💌",
    "Привычке нужно время. Будь терпелив к себе 🌱" to "Habits take time. Be patient with yourself 🌱",
    "Сделано лучше, чем идеально ✿" to "Done is better than perfect ✿",
    "Отдыхать — не значит сдаваться. Это значит заряжаться 🔋" to "Resting isn't giving up. It's recharging 🔋",
    "Даже супергерои иногда берут выходной 🦸" to "Even superheroes take a day off sometimes 🦸",
    "Сегодня отличный день, чтобы быть к себе добрее 💗" to "Today is a great day to be kinder to yourself 💗",
    "Мотивация приходит и уходит, а привычка остаётся ✿" to "Motivation comes and goes, habits stay ✿",
    // Facts.
    "Факт: у осьминога три сердца 🐙" to "Fact: an octopus has three hearts 🐙",
    "Факт: мёд может храниться очень долго — его находили в древних гробницах 🍯" to "Fact: honey keeps for a very long time — it's been found in ancient tombs 🍯",
    "Факт: в теле взрослого человека около 600 мышц 💪" to "Fact: an adult body has about 600 muscles 💪",
    "Факт: сердце за сутки делает около 100 тысяч ударов ❤" to "Fact: the heart beats about 100,000 times a day ❤",
    "Факт: огурец почти на 95% состоит из воды 🥒" to "Fact: a cucumber is about 95% water 🥒",
    "Факт: банан с ботанической точки зрения — ягода 🍌" to "Fact: botanically, a banana is a berry 🍌",
    "Факт: а клубника, наоборот, не ягода 🍓" to "Fact: a strawberry, on the other hand, isn't a berry 🍓",
    "Факт: кошки спят 12–16 часов в сутки. Завидую 😺" to "Fact: cats sleep 12–16 hours a day. I'm jealous 😺",
    "Факт: самая сильная мышца по размеру — жевательная 😬" to "Fact: for its size, the jaw muscle is one of the strongest 😬",
    "Факт: кости человека прочнее, чем кажется — их прочность сравнивают с бетоном 🦴" to "Fact: bones are tougher than they look — they're often compared to concrete 🦴",
    "Факт: сакура цветёт всего одну-две недели в году 🌸" to "Fact: the sakura blooms for only a week or two a year 🌸",
    "Факт: морковь изначально была фиолетовой 🥕" to "Fact: carrots were originally purple 🥕",
    "Факт: в Азербайджане растёт больше десятка сортов граната 🍎" to "Fact: Azerbaijan grows more than a dozen pomegranate varieties 🍎",
    "Факт: колибри умеют летать назад — редкий для птиц трюк 🐦" to "Fact: hummingbirds can fly backwards — a rare trick for birds 🐦",
    "Факт: мозг составляет около 2% веса тела, но тратит около 20% энергии 🧠" to "Fact: the brain is about 2% of body weight but uses about 20% of its energy 🧠",
    "Факт: 10 000 шагов — это примерно 7–8 километров 👣" to "Fact: 10,000 steps is about 7–8 kilometres 👣",
    "Факт: у жирафа и у человека одинаковое число шейных позвонков — семь 🦒" to "Fact: giraffes and people have the same number of neck vertebrae — seven 🦒",
    "Факт: апельсин — не самый богатый витамином C фрукт. Киви и болгарский перец богаче 🥝" to "Fact: oranges aren't the richest in vitamin C. Kiwi and bell peppers have more 🥝",
    "Факт: авокадо — тоже ягода. Ботаники любят сюрпризы 🥑" to "Fact: an avocado is a berry too. Botanists love surprises 🥑",
    "Факт: пингвины могут прыгать почти на два метра вверх 🐧" to "Fact: penguins can jump almost two metres up 🐧",
    // Jokes and anime flavour.
    "Я бы тоже потренировался, но у меня лапки 🐾" to "I'd train too, but I only have paws 🐾",
    "Моя суперсила — помнить, сколько ты выпил воды 💧" to "My superpower is remembering how much water you drank 💧",
    "Нян! Просто хотел сказать, что ты молодец 😺" to "Nyan! Just wanted to say you're doing great 😺",
    "Если что, я ничего не ел. Это не мои крошки 🍪" to "Just so you know, I didn't eat anything. Those aren't my crumbs 🍪",
    "Уровень повышен! Ты открыл навык «Забота о себе» ✨" to "Level up! You've unlocked the Self-care skill ✨",
    "В аниме тренировка длится одну песню. В жизни — чуть дольше 😅" to "In anime, training lasts one song. In real life, a bit longer 😅",
    "Сила дружбы и стакан воды — непобедимое комбо 💧" to "The power of friendship and a glass of water — an unbeatable combo 💧",
    "Сэмпай, ты заметил? Я считаю твои шаги! 👣" to "Senpai, did you notice? I'm counting your steps! 👣",
    "Онигири — идеальная еда: удобно, вкусно, мило 🍙" to "Onigiri is the perfect food: handy, tasty and cute 🍙",
    "Каждый герой начинал с первой серии ✿" to "Every hero started with episode one ✿",
    "Финальная форма — это не цель. Главное — путь 🌸" to "The final form isn't the goal. The journey is 🌸",
    "Пью воду. Чувствую себя персонажем, который восстановил HP 💧" to "Drinking water. Feels like restoring HP 💧",
    "Мой любимый спорт — подбадривать тебя 📣" to "My favourite sport is cheering you on 📣",
    "Где мой чай? Ах да, я же нарисованный ☕" to "Where's my tea? Oh right, I'm drawn ☕",
    "Кот-тренер говорит: сначала потянуться, потом подремать 😼" to "Coach Cat says: first stretch, then nap 😼",
    "Сегодня ты главный герой. Как и вчера. И завтра ✨" to "Today you're the main character. Like yesterday. And tomorrow ✨",
    "Отсканируй меня… ой, я не чек 😳" to "Scan me… oops, I'm not a receipt 😳",
    "Вода, сон, движение — три магических камня здоровья 💎" to "Water, sleep, movement — the three magic stones of health 💎",
    "Ура! Ты открыл приложение. Это уже маленькая победа 🎉" to "Yay! You opened the app. That's already a small win 🎉",
    "Я верю в тебя больше, чем в доставку пиццы 🍕" to "I believe in you more than in pizza delivery 🍕",
    "Плов — это не еда, это праздник. Только порцию запиши 😉" to "Plov isn't food, it's a celebration. Just log the portion 😉",
    "Чай в армуду — и разговор идёт лучше ☕" to "Tea in an armudu glass makes any talk better ☕",
    "Бакинский ветер — бесплатный тренажёр для прогулок 🌬" to "The Baku wind is a free resistance trainer for walks 🌬",
    "Ганбаттэ! Это значит «выкладывайся», но с улыбкой ✿" to "Ganbatte! It means \"do your best\", with a smile ✿",
    "Итадакимас! Приятного аппетита по-японски 🍱" to "Itadakimasu! Enjoy your meal, the Japanese way 🍱",
    // App hints.
    "Совет: нажми на меня — скажу что-нибудь ещё ✿" to "Tip: tap me and I'll say something else ✿",
    "Совет: сфотографируй еду сейчас, а внесёшь потом — «Фото на потом» 📷" to "Tip: snap your food now and log it later with Photos for later 📷",
    "Совет: QR-код с чека сразу покажет, сколько ушло на еду 🧾" to "Tip: a receipt QR code shows how much went on food 🧾",
    "Совет: свои блюда можно собрать из ингредиентов в «Инвентаре» 🍲" to "Tip: build your own dishes from ingredients in the Inventory 🍲",
    "Совет: избранные продукты добавляются в один тап ⭐" to "Tip: favourite foods go in with a single tap ⭐",
    "Совет: резервная копия бережёт твои записи. Проверь, что она включена 💾" to "Tip: the backup keeps your records safe. Check it's turned on 💾",
    "Совет: в «Находках» можно запомнить, где продаётся любимый продукт 🧭" to "Tip: Findings remembers where your favourite product is sold 🧭",
    "Совет: штрихкод на упаковке быстро найдёт продукт ✿" to "Tip: the barcode on a pack finds the food quickly ✿",
    "Совет: загляни в «Серию и достижения» — там есть награды 🏆" to "Tip: look at Streak and achievements — there are rewards there 🏆",
    "Совет: в профиле есть «Ваш год» — итоги с картинками ✨" to "Tip: the profile has Your year — a recap with pictures ✨",
    "Совет: напоминания помогут не забыть про воду и еду 🔔" to "Tip: reminders help you remember water and food 🔔",
    "Совет: все записи можно выгрузить в таблицы для Excel 📊" to "Tip: every record can be exported to Excel tables 📊",
)
