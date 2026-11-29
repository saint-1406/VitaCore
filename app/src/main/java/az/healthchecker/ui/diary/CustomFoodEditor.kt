package az.healthchecker.ui.diary
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import az.healthchecker.domain.*
import az.healthchecker.ui.*
import java.util.UUID
import az.healthchecker.ui.kit.TextButton
import az.healthchecker.ui.kit.Button
@Composable fun CustomFoodEditor(vm:AppViewModel,back:()->Unit) {
    var name by rememberSaveable{mutableStateOf("")};var kcal by rememberSaveable{mutableStateOf("")};var protein by rememberSaveable{mutableStateOf("")};var fat by rememberSaveable{mutableStateOf("")};var carbs by rememberSaveable{mutableStateOf("")};var fiber by rememberSaveable{mutableStateOf("")};var portion by rememberSaveable{mutableStateOf("")}
    // A drink is copied per 100 ml from its label and logged in millilitres; its weight per 100 ml is optional (water-like 100 g).
    var drink by rememberSaveable{mutableStateOf(false)};var weight100 by rememberSaveable{mutableStateOf("")}
    val id=rememberSaveable{"custom:"+UUID.randomUUID()}
    var error by remember{mutableStateOf<String?>(null)}
    val busy by vm.busy.collectAsState()
    fun optional(s:String,max:Double):Double? {if(s.isBlank())return null;val n=s.replace(',','.').toDoubleOrNull();require(n!=null && n.isFinite() && n in 0.0..max){tr("Проверьте значения на этикетке","Check the values from the label")};return n}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(24.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        val per=if(drink)tr("100 мл","100 ml") else tr("100 г","100 g")
        TextButton(onClick=back){Text(tr("Назад","Back"))};SectionTitle(tr("Свой продукт","Your own food"),tr("Перепишите пищевую ценность на $per с упаковки. Неизвестные поля оставьте пустыми.","Copy the nutrition per $per from the package. Leave unknown fields empty."))
        OutlinedTextField(name,{name=it.take(200)},label={Text(tr("Название и бренд","Name and brand"))},modifier=Modifier.fillMaxWidth())
        // Food or drink: a drink's label gives values per 100 ml, and the diary then offers millilitres.
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            listOf(false to tr("Еда · на 100 г","Food · per 100 g"),true to tr("Напиток · на 100 мл","Drink · per 100 ml")).forEach{(d,label)->
                FilterChip(selected=drink==d,onClick={drink=d},label={Text(label)},modifier=Modifier.heightIn(min=48.dp).testTag(if(d)"customDrink" else "customSolid"))}
        }
        listOf(Triple(tr("Калории, ккал","Calories, kcal"),kcal,{s:String->kcal=s}),Triple(tr("Белки, г","Protein, g"),protein,{s:String->protein=s}),Triple(tr("Жиры, г","Fat, g"),fat,{s:String->fat=s}),Triple(tr("Углеводы, г","Carbs, g"),carbs,{s:String->carbs=s}),Triple(tr("Клетчатка, г","Fibre, g"),fiber,{s:String->fiber=s}),Triple(if(drink)tr("Объём бутылки / порции, мл (необязательно)","Bottle / serving volume, ml (optional)") else tr("Вес пачки / штуки, г (необязательно)","Pack / piece weight, g (optional)"),portion,{s:String->portion=s}))
            .plus(if(drink)listOf(Triple(tr("Вес 100 мл, г (необязательно, обычно ≈100)","Weight of 100 ml, g (optional, usually ≈100)"),weight100,{s:String->weight100=s}))else emptyList()).forEach{(label,value,change)->OutlinedTextField(value,{change(it.take(24))},label={Text(label)},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true,modifier=Modifier.fillMaxWidth())}
        error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
        Button(onClick={runCatching{require(name.isNotBlank()){tr("Введите название","Enter the name")};val energy=optional(kcal,1000.0)?:error(tr("Укажите калории","Enter the calories"));val label=Nutrients(energy,optional(protein,100.0),optional(fat,100.0),optional(carbs,100.0),optional(fiber,100.0))
            if(!drink)Food(id,name.trim(),per100g=label,portions=if(portion.isBlank())emptyList()else listOf(Portion("Пачка / штука",parseQuantity(portion),"Pack / piece")))
            else {
                // Values per 100 ml become values per 100 g through the drink's density.
                val density=(optional(weight100,2000.0)?.also{require(it in 50.0..200.0){tr("Вес 100 мл обычно от 50 до 200 г","100 ml usually weighs 50–200 g")}}?:100.0)/100
                Food(id,name.trim(),per100g=label.times(1/density),density=density,portions=if(portion.isBlank())emptyList()else listOf(Portion("Бутылка / порция",parseQuantity(portion)*density,"Bottle / serving")))
            }}.onSuccess{vm.customFood(it,back)}.onFailure{error=it.message}},enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)){Text(tr("Сохранить продукт","Save food"))}
    }
}
