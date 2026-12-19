package az.healthchecker.ui.diary
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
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
@Composable fun CustomFoodEditor(vm:AppViewModel,startPill:Boolean=false,prefill:LabelReading?=null,onSaved:((Food)->Unit)?=null,back:()->Unit) {
    val draft=prefill?.nutrients
    var basis by rememberSaveable{mutableStateOf(prefill?.amount?.let(::plain).orEmpty())}
    var name by rememberSaveable{mutableStateOf(prefill?.name.orEmpty())};var kcal by rememberSaveable{mutableStateOf(draft?.kcal?.let(::plain).orEmpty())};var protein by rememberSaveable{mutableStateOf(draft?.protein?.let(::plain).orEmpty())};var fat by rememberSaveable{mutableStateOf(draft?.fat?.let(::plain).orEmpty())};var carbs by rememberSaveable{mutableStateOf(draft?.carbs?.let(::plain).orEmpty())};var fiber by rememberSaveable{mutableStateOf(draft?.fiber?.let(::plain).orEmpty())};var portion by rememberSaveable{mutableStateOf("")}
    // A drink is copied per 100 ml from its label and logged in millilitres; its weight per 100 ml is optional (water-like 100 g).
    var drink by rememberSaveable{mutableStateOf(prefill?.liquid==true)};var weight100 by rememberSaveable{mutableStateOf("")}
    // A vitamin or pill: its form, what one piece contains and how many to take.
    var pill by rememberSaveable{mutableStateOf(startPill)};var pillForm by rememberSaveable{mutableStateOf(MedForm.TABLET.name)};var pillKind by rememberSaveable{mutableStateOf(MedKind.VITAMIN.name)}
    var substances by rememberSaveable{mutableStateOf("")};var pillDose by rememberSaveable{mutableStateOf("1")};var pillNotes by rememberSaveable{mutableStateOf("")}
    val id=rememberSaveable{"custom:"+UUID.randomUUID()}
    var error by remember{mutableStateOf<String?>(null)}
    val busy by vm.busy.collectAsState()
    fun optional(s:String,max:Double):Double? {if(s.isBlank())return null;val n=s.replace(',','.').toDoubleOrNull();require(n!=null && n.isFinite() && n in 0.0..max){tr("Проверьте значения на этикетке","Check the values from the label")};return n}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(24.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        val per=if(drink)tr("100 мл","100 ml") else tr("100 г","100 g")
        TextButton(onClick=back){Text(tr("Назад","Back"))}
        if(pill)SectionTitle(tr("Свой витамин","Your own vitamin"),tr("Перепишите состав одной таблетки или капсулы с упаковки.","Copy what one tablet or capsule contains from the package."))
        else if(prefill!=null)SectionTitle(tr("Проверьте этикетку","Review label"),tr("Сверьте название, значения и размер порции. Пустые поля не распознаны.","Check the name, numbers and serving size. Blank fields could not be read."))
        else SectionTitle(tr("Свой продукт","Your own food"),tr("Перепишите пищевую ценность на $per с упаковки. Неизвестные поля оставьте пустыми.","Copy the nutrition per $per from the package. Leave unknown fields empty."))
        OutlinedTextField(name,{name=it.take(200)},label={Text(tr("Название и бренд","Name and brand"))},modifier=Modifier.fillMaxWidth())
        // Food, drink or pill: a drink's label gives values per 100 ml, a pill's per piece.
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.horizontalScroll(rememberScrollState())){
            (if(prefill!=null)listOf("food" to tr("Граммы","Grams"),"drink" to tr("Миллилитры","Millilitres")) else listOf("food" to tr("Еда · 100 г","Food · 100 g"),"drink" to tr("Напиток · 100 мл","Drink · 100 ml"),"pill" to tr("Витамин · 1 шт.","Vitamin · 1 pc"))).forEach{(k,label)->
                val on=when(k){"pill"->pill;"drink"->!pill&&drink;else->!pill&&!drink}
                FilterChip(selected=on,onClick={pill=k=="pill";drink=k=="drink"},label={Text(label)},modifier=Modifier.heightIn(min=48.dp).testTag(when(k){"pill"->"customPill";"drink"->"customDrink";else->"customSolid"}))}
        }
        if(prefill!=null)OutlinedTextField(basis,{basis=it.take(12)},label={Text(if(drink)tr("Значения на сколько мл?","Values per how many ml?") else tr("Значения на сколько граммов?","Values per how many grams?"))},
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth().testTag("labelBasis"))
        if(pill)CustomPillFields(pillForm,{pillForm=it},pillKind,{pillKind=it},substances,{substances=it},pillDose,{pillDose=it},portion,{portion=it},kcal,{kcal=it},pillNotes,{pillNotes=it})
        else         listOf(Triple(tr("Калории, ккал","Calories, kcal"),kcal,{s:String->kcal=s}),Triple(tr("Белки, г","Protein, g"),protein,{s:String->protein=s}),Triple(tr("Жиры, г","Fat, g"),fat,{s:String->fat=s}),Triple(tr("Углеводы, г","Carbs, g"),carbs,{s:String->carbs=s}),Triple(tr("Клетчатка, г","Fibre, g"),fiber,{s:String->fiber=s}),Triple(if(drink)tr("Объём бутылки / порции, мл (необязательно)","Bottle / serving volume, ml (optional)") else tr("Вес пачки / штуки, г (необязательно)","Pack / piece weight, g (optional)"),portion,{s:String->portion=s}))
            .plus(if(drink)listOf(Triple(tr("Вес 100 мл, г (необязательно, обычно ≈100)","Weight of 100 ml, g (optional, usually ≈100)"),weight100,{s:String->weight100=s}))else emptyList()).forEach{(label,value,change)->OutlinedTextField(value,{change(it.take(24))},label={Text(label)},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true,modifier=Modifier.fillMaxWidth())}
        error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
        Button(onClick={runCatching{require(name.isNotBlank()){tr("Введите название","Enter the name")}
            if(pill)return@runCatching buildPill(id,name,MedForm.valueOf(pillForm),MedKind.valueOf(pillKind),substancesFrom(unpackSubstances(substances)),parseQuantity(pillDose),optional(portion,50.0),optional(kcal,1000.0),pillNotes)
            val max=if(prefill!=null)100000.0 else 100.0
            val energy=optional(kcal,max*10)?:error(tr("Укажите калории","Enter the calories"));val values=Nutrients(energy,optional(protein,max),optional(fat,max),optional(carbs,max),optional(fiber,max))
            val label=if(prefill==null)values else labelPerHundred(values,parseQuantity(basis))
            if(!drink)Food(id,name.trim(),per100g=label,portions=if(portion.isBlank())emptyList()else listOf(Portion("Пачка / штука",parseQuantity(portion),"Pack / piece")))
            else {
                // Values per 100 ml become values per 100 g through the drink's density.
                val density=(optional(weight100,2000.0)?.also{require(it in 50.0..200.0){tr("Вес 100 мл обычно от 50 до 200 г","100 ml usually weighs 50–200 g")}}?:100.0)/100
                Food(id,name.trim(),per100g=label.times(1/density),density=density,portions=if(portion.isBlank())emptyList()else listOf(Portion("Бутылка / порция",parseQuantity(portion)*density,"Bottle / serving")))
            }}.onSuccess{food->vm.saveReviewedFood(food){if(onSaved==null)back() else onSaved(food)}}.onFailure{error=it.message}},enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)){Text(if(pill)tr("Сохранить витамин","Save vitamin") else tr("Сохранить продукт","Save food"))}
    }
}
