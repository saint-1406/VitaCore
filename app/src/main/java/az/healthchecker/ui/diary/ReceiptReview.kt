package az.healthchecker.ui.diary

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import az.healthchecker.domain.*
import az.healthchecker.ui.*
import az.healthchecker.ui.kit.Button
import az.healthchecker.ui.kit.OutlinedButton
import az.healthchecker.ui.kit.TextButton
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable private data class CheckedLine(val foodId:String,val quantity:Quantity,val id:String)

/** Keep the OCR row index, including duplicates. Never use printed prices as quantities. */
@Composable fun ReceiptReview(vm:AppViewModel,lines:List<String>,date:String,back:()->Unit,done:()->Unit) {
    val busy by vm.busy.collectAsState()
    var encoded by rememberSaveable{mutableStateOf("{}")}
    val checked=remember(encoded){Json.decodeFromString<Map<Int,CheckedLine>>(encoded)}
    var current by rememberSaveable{mutableIntStateOf(-1)}
    var foodId by rememberSaveable{mutableStateOf("")}
    var creating by rememberSaveable{mutableStateOf(false)}
    var confirm by rememberSaveable{mutableStateOf<Boolean?>(null)}
    fun cancel(){
        when {
            creating->creating=false
            foodId.isNotEmpty()->{foodId=""}
            current>=0->{current=-1}
            !busy->back()
        }
    }
    BackHandler { cancel() }
    if(current in lines.indices){
        val line=lines[current]
        val selected=vm.food(foodId)
        if(creating)CustomFoodEditor(vm,onSaved={creating=false;foodId=it.id}){creating=false}
        else if(selected!=null){
            val previous=checked[current]?.takeIf{it.foodId==selected.id}
            PortionEditor(selected,previous?.quantity,"receipt:$current:$foodId",line,
                tr("Подтвердить количество","Confirm amount"),busy,::cancel){q->
                encoded=Json.encodeToString(checked+(current to CheckedLine(selected.id,q,UUID.randomUUID().toString())))
                current=-1;foodId=""
            }
        }else FoodSearchScreen(vm,line,::cancel,{foodId=it.id},{creating=true},null,{},initialQuery=line,foodsOnly=true)
        return
    }
    val batch=checked.toSortedMap().values.mapNotNull{c->vm.food(c.foodId)?.let{MealItem(foodSnapshot(it),c.quantity,c.id)}}
    val valid=batch.isNotEmpty() && batch.size==checked.size && !busy
    Column(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        TextButton(onClick=::cancel,enabled=!busy){Text(tr("Назад к фото","Back to photo"))}
        SectionTitle(tr("Товары из чека","Receipt items"),tr("Выберите строки, проверьте товар и количество. Цены не учитываются.","Choose rows and verify each food and amount. Prices are ignored."))
        LazyColumn(Modifier.weight(1f).testTag("receiptRows"),verticalArrangement=Arrangement.spacedBy(8.dp)){
            itemsIndexed(lines){i,line->
                val row=checked[i]
                val chosen=row?.let{vm.food(it.foodId)}
                var suggestion by remember(line){mutableStateOf<Food?>(null)}
                LaunchedEffect(line){suggestion=vm.receiptSuggestion(line)}
                fun pick(){current=i;foodId=chosen?.id?:suggestion?.id.orEmpty()}
                OutlinedCard(onClick=::pick,enabled=!busy,modifier=Modifier.fillMaxWidth().testTag("receiptRow$i")){
                    Row(Modifier.padding(8.dp),verticalAlignment=Alignment.CenterVertically){
                        Checkbox(row!=null,{if(it)pick() else encoded=Json.encodeToString(checked-i)},enabled=!busy)
                        Column(Modifier.weight(1f)){
                            Text(line,style=MaterialTheme.typography.labelLarge)
                            val match=chosen?:suggestion
                            Text(match?.displayName?:tr("Выбрать в каталоге","Choose in catalog"),color=MaterialTheme.colorScheme.primary)
                            if(chosen!=null){
                                val c=calculate(chosen,row.quantity)
                                Text(quantityLabel(row.quantity,c.grams)+" · "+number(c.nutrients.kcal)+" "+KCAL)
                            }
                        }
                        TextButton(onClick={current=i;foodId=""},enabled=!busy){Text(tr("Поиск","Search"))}
                    }
                }
            }
        }
        Text(tr("Выбрано ","Selected ")+checked.size+" / "+lines.size+" · "+dayMonth(date,true))
        Button(onClick={confirm=false},enabled=valid,modifier=Modifier.fillMaxWidth().testTag("receiptEat")){Text(tr("Записать как съеденное","Log as eaten"))}
        OutlinedButton(onClick={confirm=true},enabled=valid,modifier=Modifier.fillMaxWidth().testTag("receiptStock")){Text(tr("Добавить в инвентарь","Add to inventory"))}
    }
    confirm?.let { stock->
        AlertDialog(onDismissRequest={confirm=null},title={Text(if(stock)tr("В инвентарь?","Add to inventory?") else tr("В дневник?","Log in diary?"))},
            text={Text(tr("Товаров: ","Items: ")+batch.size+"\n"+if(stock)tr("Профиль → Инвентарь. Дневник останется без изменений.","Profile → Inventory. The diary stays unchanged.") else dayMonth(date,true))},
            confirmButton={TextButton(onClick={confirm=null;vm.receipt(batch,date,stock,done)},enabled=valid,modifier=Modifier.testTag("confirmReceipt")){Text(tr("Сохранить","Save"))}},
            dismissButton={TextButton(onClick={confirm=null}){Text(tr("Отмена","Cancel"))}})
    }
}
