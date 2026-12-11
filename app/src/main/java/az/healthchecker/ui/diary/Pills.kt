package az.healthchecker.ui.diary
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import az.healthchecker.domain.*
import az.healthchecker.ui.*
import az.healthchecker.ui.kit.Button
import az.healthchecker.ui.kit.OutlinedButton
import az.healthchecker.ui.kit.TextButton

// Substance rows survive rotation as one string: name, amount and unit per row.
internal fun packSubstances(list:List<Triple<String,String,StrengthUnit>>)=list.joinToString("\u0002"){"${it.first}\u0001${it.second}\u0001${it.third.name}"}
internal fun unpackSubstances(s:String)=s.split("\u0002").filter{it.isNotEmpty()}.map{r->r.split("\u0001").let{Triple(it[0],it.getOrElse(1){""},StrengthUnit.entries.find{u->u.name==it.getOrNull(2)}?:StrengthUnit.MG)}}
internal fun substancesFrom(rows:List<Triple<String,String,StrengthUnit>>):List<ActiveSubstance> =
    rows.filter{it.first.isNotBlank()}.map{(n,a,u)->ActiveSubstance(n.trim(),a.takeIf{it.isNotBlank()}?.let(::parseQuantity),u)}

/** Editable rows of active substances: name, optional amount per unit and its unit. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun SubstanceFields(packed:String,change:(String)->Unit) {
    val rows=unpackSubstances(packed)
    rows.forEachIndexed{i,(n,a,u)->
        fun update(row:Triple<String,String,StrengthUnit>){change(packSubstances(rows.toMutableList().also{it[i]=row}))}
        Panel {
            Row(verticalAlignment=Alignment.CenterVertically){
                OutlinedTextField(n,{update(Triple(it.take(200),a,u))},label={Text(tr("Вещество","Substance"))},singleLine=true,modifier=Modifier.weight(1f))
                IconButton(onClick={change(packSubstances(rows.filterIndexed{j,_->j!=i}))}){Icon(Icons.Outlined.DeleteOutline,tr("Убрать вещество","Remove the substance"))}
            }
            OutlinedTextField(a,{update(Triple(n,it.take(12),u))},label={Text(tr("Количество (необязательно)","Amount (optional)"))},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth())
            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){StrengthUnit.entries.forEach{s->FilterChip(selected=u==s,onClick={update(Triple(n,a,s))},label={Text(strengthLabel(s))})}}
        }
    }
    if(rows.size<40)TextButton(onClick={change(packSubstances(rows+Triple("","",StrengthUnit.MG)))}){Icon(Icons.Outlined.Add,null);Spacer(Modifier.width(6.dp));Text(tr("Добавить вещество","Add a substance"))}
}

/** "Витамин C 80 мг" for [units] pills. */
fun substanceAmount(s:ActiveSubstance,units:Double=1.0):String = s.name+(s.amount?.let{" ${amountText(it*units)} ${strengthLabel(s.unit)}"}?:"")
private fun amountText(v:Double):String = if(v>=100||v%1.0==0.0)number(v) else if(v>=1)number(v,1).trimEnd('0').trimEnd(',','.') else number(v,2).trimEnd('0').trimEnd(',','.')
/** The first few substances of a pill, for one-line rows. */
fun supplementLine(s:Supplement,units:Double=1.0,limit:Int=3):String = s.substances.take(limit).joinToString(", "){substanceAmount(it,units)}+if(s.substances.size>limit)tr(" и ещё ${s.substances.size-limit}"," and ${s.substances.size-limit} more") else ""

/**
 * The amount form for a vitamin: how many capsules or tablets, what they contain and the label's notes.
 * Pills are always counted in pieces, so there is no grams switch.
 */
@Composable fun PillPortionEditor(food:Food,initial:Quantity?,id:String,subtitle:String,confirmLabel:String,busy:Boolean,back:()->Unit,confirm:(Quantity)->Unit) {
    val s=food.supplement!!
    val start=initial?.takeIf{it.unit==Measure.PIECES}?.value?:s.dose
    var amount by rememberSaveable(id){mutableStateOf(plain(start))}
    val units=runCatching{parseQuantity(amount)}.getOrNull()?.takeIf{it<=100}
    val q=units?.let{pillQuantity(food,it)}
    val kcal=q?.let{runCatching{calculate(food,it).nutrients.kcal}.getOrNull()}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        IconButton(onClick=back){Icon(Icons.AutoMirrored.Outlined.ArrowBack,tr("Назад","Back"))}
        SectionTitle(food.displayName,subtitle)
        ProductPhotoPreview(food.productPhoto)
        Text(medKindLabel(s.kind)+" · "+formLabel(s.form).lowercase(Lang.locale)+" · "+tr("по этикетке ","label dose ")+doseLabel(s.form,s.dose),style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            FilledTonalIconButton(onClick={units?.let{if(it>1)amount=plain(it-1)}},enabled=(units?:0.0)>1){Icon(Icons.Outlined.Remove,tr("Меньше","Fewer"))}
            OutlinedTextField(amount,{amount=it.take(5)},label={Text(tr("Сколько, ","How many, ")+doseUnit(s.form))},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true,modifier=Modifier.weight(1f).testTag("quantity"))
            FilledTonalIconButton(onClick={amount=plain((units?:0.0)+1)},enabled=(units?:0.0)<100){Icon(Icons.Outlined.Add,tr("Больше","More"))}
        }
        if(q==null)Text(tr("Введите число от 1 до 100","Enter a number from 1 to 100"),color=MaterialTheme.colorScheme.error)
        Button(onClick={q?.let(confirm)},enabled=q!=null&&!busy,modifier=Modifier.fillMaxWidth().heightIn(min=54.dp).testTag("savePortion")){Icon(Icons.Outlined.Medication,null);Spacer(Modifier.width(8.dp));Text(confirmLabel)}
        Panel {
            Text(tr("В ЭТОМ ПРИЁМЕ","IN THIS DOSE"),style=MaterialTheme.typography.labelMedium)
            if(s.substances.isEmpty())Text(tr("Состав не указан","No ingredients given"),style=MaterialTheme.typography.bodyMedium)
            s.substances.forEach{Text(substanceAmount(it,units?:0.0),style=MaterialTheme.typography.bodyMedium)}
            if((kcal?:0.0)>0.5)Text("${number(kcal)} $KCAL",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if(s.notes.isNotBlank())Text(s.notes,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Text(food.displaySource+". "+tr("Приложение не проверяет дозировки и совместимость. Следуйте этикетке и совету врача.","The app does not check doses or interactions. Follow the label and your doctor's advice."),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * The diary's vitamins: one chip per supplement taken lately (a tap logs the label dose, a tick shows it is taken today),
 * a chip to find another, and the day's substances added up across products.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun VitaminsCard(vm:AppViewModel,snapshot:UserSnapshot,entries:List<DiaryEntry>,date:String,findVitamin:()->Unit) {
    val loaded by vm.catalogCount.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val today=remember(entries){pillsOn(entries).associateBy{it.foodId}}
    val starred=remember(snapshot.favoriteFoods,snapshot.customFoods,loaded){snapshot.favoriteFoods.mapNotNull{vm.food(it)}.filter{it.supplement!=null}.map{it.id}}
    val offered=remember(snapshot.entries,starred,loaded,date){(snapshot.recentSupplements(date)+starred).distinct().mapNotNull{vm.food(it)}.filter{it.supplement!=null}.take(8)}
    val totals=remember(entries){substanceTotals(entries)}
    var expanded by rememberSaveable(date){mutableStateOf(false)}
    Column(Modifier.testTag("vitamins"),verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Text(tr("Витамины","Vitamins")+if(today.isNotEmpty())" · "+tr("принято ","taken ")+today.size else "",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=4.dp))
        LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            items(offered,key={it.id}){food->
                val s=food.supplement!!
                val taken=today[food.id]
                FilterChip(selected=taken!=null,onClick={vm.takePill(food,date)},enabled=!busy,
                    label={Text(food.displayName+" · "+doseLabel(s.form,taken?.units?:s.dose),maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.widthIn(max=220.dp))},
                    leadingIcon={Icon(if(taken!=null)Icons.Outlined.CheckCircle else Icons.Outlined.Medication,null,Modifier.size(16.dp))},modifier=Modifier.testTag("takePill"))
            }
            item{AssistChip(onClick=findVitamin,label={Text(if(offered.isEmpty())tr("Записать витамин или таблетку","Log a vitamin or pill") else tr("Другой","Another"))},leadingIcon={Icon(Icons.Outlined.Add,null,Modifier.size(16.dp))},modifier=Modifier.testTag("findVitamin"))}
        }
        if(totals.isNotEmpty()){
            val shown=if(expanded)totals else totals.take(4)
            Text(tr("За день: ","Today: ")+shown.joinToString(" · "){substanceAmount(ActiveSubstance(it.name,it.amount,it.unit))}+if(!expanded&&totals.size>4)tr(" · ещё ${totals.size-4}"," · ${totals.size-4} more") else "",
                style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.clickable{expanded=!expanded}.testTag("substanceTotals"))
        }
    }
}

/** The form for one's own vitamin: name, form, what one unit contains and how many to take at once. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun CustomPillFields(form:String,setForm:(String)->Unit,kind:String,setKind:(String)->Unit,substances:String,setSubstances:(String)->Unit,dose:String,setDose:(String)->Unit,
    weight:String,setWeight:(String)->Unit,kcal:String,setKcal:(String)->Unit,notes:String,setNotes:(String)->Unit) {
    FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){MedKind.entries.forEach{k->FilterChip(selected=kind==k.name,onClick={setKind(k.name)},label={Text(medKindLabel(k))})}}
    Text(tr("Форма","Form"),style=MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf(MedForm.TABLET,MedForm.CAPSULE,MedForm.GUMMY,MedForm.POWDER,MedForm.OTHER).forEach{f->FilterChip(selected=form==f.name,onClick={setForm(f.name)},label={Text(formLabel(f))})}}
    Text(tr("Состав одной ","What one ")+doseUnit(MedForm.valueOf(form))+tr(" содержит"," contains"),style=MaterialTheme.typography.titleSmall)
    Text(tr("Перепишите с этикетки, например «Витамин D 5 мкг». Одинаковые названия в разных витаминах сложатся за день.","Copy from the label, e.g. “Vitamin D 5 mcg”. The same names in different products add up over the day."),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    SubstanceFields(substances,setSubstances)
    Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
        OutlinedTextField(dose,{setDose(it.take(5))},label={Text(tr("За раз, ","Per dose, ")+doseUnit(MedForm.valueOf(form)))},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.weight(1f).testTag("pillDose"))
        OutlinedTextField(kcal,{setKcal(it.take(8))},label={Text(tr("Ккал в 1 шт.","Kcal per piece"))},placeholder={Text("0")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.weight(1f))
    }
    OutlinedTextField(weight,{setWeight(it.take(8))},label={Text(tr("Вес одной штуки, г (необязательно)","Weight of one piece, g (optional)"))},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth())
    OutlinedTextField(notes,{setNotes(it.take(2000))},label={Text(tr("Как принимать, предупреждения (необязательно)","How to take, warnings (optional)"))},modifier=Modifier.fillMaxWidth().heightIn(min=80.dp))
}

/** A pill food from the form; per 100 g values follow from the piece weight (1 g when unknown). */
fun buildPill(id:String,name:String,form:MedForm,kind:MedKind,substances:List<ActiveSubstance>,dose:Double,weight:Double?,kcal:Double?,notes:String):Food {
    require(name.isNotBlank()){tr("Введите название","Enter the name")}
    val grams=weight?:1.0
    require(grams.isFinite()&&grams>0&&grams<=50){tr("Вес одной штуки — от 0 до 50 г","One piece weighs 0–50 g")}
    val energy=kcal?:0.0
    require(energy.isFinite()&&energy>=0&&energy*100/grams<=1000){tr("Слишком много калорий для такого веса","Too many calories for this weight")}
    val s=Supplement(form,substances,dose,kind,notes.trim()).also(::validateSupplement)
    val unit=when(form){MedForm.CAPSULE->"Капсула" to "Capsule";MedForm.TABLET->"Таблетка" to "Tablet";else->"Штука" to "Piece"}
    return Food(id,name.trim(),aliases=listOf("витамин таблетка бад vitamin pill supplement"),per100g=Nutrients(energy*100/grams,0.0,0.0,0.0,0.0),portions=listOf(Portion(unit.first,grams,unit.second)),
        source="Свой витамин",sourceEn="Your vitamin",supplement=s)
}
