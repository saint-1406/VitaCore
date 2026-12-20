package az.healthchecker.ui.diary

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import az.healthchecker.domain.*
import az.healthchecker.ui.*
import kotlin.math.cos
import kotlin.math.sin

private data class Part(val id:String,val grams:Int,val ru:String,val en:String)
private val dough=listOf(
    Part("usda:169761",160,"Мука","Flour"), Part("usda:173647",100,"Вода","Water"),
    Part("fndds:2710186",6,"Масло","Oil"), Part("fndds:2710005",2,"Дрожжи","Yeast"),
    Part("usda:173468",3,"Соль","Salt")
)
private val sauces=listOf(
    Part("usda:172880",60,"Томатный","Tomato"), Part("usda:174523",40,"Барбекю","BBQ"),
    Part("fndds:2710175",25,"Песто","Pesto"), Part("fndds:2710212",30,"Ранч","Ranch")
)
private val cheeses=listOf(
    Part("usda:170846",120,"Моцарелла","Mozzarella"), Part("usda:173414",50,"Чеддер","Cheddar"),
    Part("fndds:2705728",20,"Пармезан","Parmesan")
)
private val toppings=listOf(
    Part("fndds:2706185",60,"Пепперони","Pepperoni"), Part("fndds:2705956",90,"Курица","Chicken"),
    Part("fndds:2705878",60,"Ветчина","Ham"), Part("usda:169251",60,"Грибы","Mushrooms"),
    Part("usda:170457",70,"Помидор","Tomato"), Part("usda:170108",40,"Перец","Bell pepper"),
    Part("fndds:2710089",25,"Оливки","Olives"), Part("usda:169124",60,"Ананас","Pineapple"),
    Part("usda:170000",25,"Лук","Onion"), Part("fndds:2706311",60,"Тунец","Tuna")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun PizzaBuilder(vm:AppViewModel,d: DishDraft,totals:DishTotals?,edit:(Int)->Unit) {
    val count by vm.catalogCount.collectAsStateWithLifecycle()
    val selected=d.ingredients.map{it.foodId}.toSet()
    val cuts=d.servings.toIntOrNull()?.takeIf{it in 1..100}
    Panel {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
            PizzaPreview(selected,cuts)
            Column(Modifier.weight(1f)) {
                Text(tr("Вся пицца","Whole pizza"))
                Text("${number(totals?.nutrients?.kcal)} $KCAL",style=MaterialTheme.typography.headlineSmall)
                if(cuts!=null && totals!=null) {
                    val slice=totals.nutrients.times(1.0/cuts)
                    Text(tr("Кусок","Slice")+" 1/$cuts · ${number(totals.totalGrams/cuts,1)} $G")
                    Text("${number(slice.kcal)} $KCAL",color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.titleLarge)
                    Text(macrosLine(slice),style=MaterialTheme.typography.bodySmall)
                }
            }
        }
        Text(tr("Равных кусков","Equal slices"),style=MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            listOf(4,6,8,10,12).forEach { n ->
                FilterChip(cuts==n,{vm.editDish{it.copy(servings=n.toString())}},{Text("$n")})
            }
        }
        Text(tr("Стартовые веса для пиццы около 30 см. Нажмите на выбранный продукт, чтобы изменить вес. Удаление доступно в списке ниже.",
            "Starting amounts for a roughly 30 cm pizza. Tap a selected item to change its weight. Remove it in the list below."),style=MaterialTheme.typography.bodySmall)
        if(count==0) LinearProgressIndicator(Modifier.fillMaxWidth())
        else {
            val base=dough.mapNotNull { part -> vm.food(part.id)?.let{ingredientOf(it,Quantity(part.grams.toDouble(),Measure.GRAMS))} }
            if(dough.none{it.id in selected} && base.size==dough.size) {
                AssistChip({vm.editDish{it.copy(ingredients=it.ingredients+base)}},
                    {Text(tr("+ Тесто из 5 ингредиентов · 271 г","+ Dough from 5 ingredients · 271 g"))},
                    Modifier.testTag("pizzaDough"),enabled=d.ingredients.size<=95)
            }
            listOf(tr("Тесто","Dough") to dough,tr("Соус","Sauce") to sauces,
                tr("Сыр","Cheese") to cheeses,tr("Начинка","Toppings") to toppings).forEach { (label,parts) ->
                Text(label,style=MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    parts.forEach partLoop@{ part ->
                        val food=vm.food(part.id)?:return@partLoop
                        val index=d.ingredients.indexOfFirst{it.foodId==part.id}
                        val grams=d.ingredients.getOrNull(index)?.grams?:part.grams.toDouble()
                        FilterChip(index>=0,{
                            if(index>=0) edit(index) else vm.putIngredient(null,food,Quantity(grams,Measure.GRAMS))
                        },{Text(tr(part.ru,part.en)+" · ${number(grams,1)} $G")},
                            Modifier.testTag("pizza-"+part.id),enabled=index>=0||d.ingredients.size<100)
                    }
                }
            }
        }
    }
}

@Composable private fun PizzaPreview(ids:Set<String>,cuts:Int?) {
    val colors=listOf(0xFFB33123,0xFFECA863,0xFFE07779,0xFF946351,0xFFF84A32,0xFF67A34C,0xFF403235,0xFFFFBF13,0xFFA65996,0xFFBB7864)
    Canvas(Modifier.size(96.dp)) {
        val r=size.minDimension/2
        fun point(angle:Double,length:Float)=center+Offset(cos(angle).toFloat(),sin(angle).toFloat())*length
        drawCircle(Color(0xFFC67B37),r)
        drawCircle(if(sauces.any{it.id in ids})Color(0xFFB9361B) else Color(0xFFEDB766),r*.9f)
        if(cheeses.any{it.id in ids}) drawCircle(Color(0xFFFFDB83),r*.82f)
        toppings.forEachIndexed { i,part ->
            if(part.id in ids) repeat(8) { k ->
                drawCircle(Color(colors[i]),r*.095f,point(k*Math.PI/4+i*.55,r*(if((k+i)%2==0).38f else .68f)))
            }
        }
        if(cuts!=null && cuts in 2..24) repeat(cuts) {
            drawLine(Color(0x99532C19),center,point(it*2*Math.PI/cuts-Math.PI/2,r),1.5.dp.toPx())
        }
    }
}
