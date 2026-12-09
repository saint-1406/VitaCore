package az.healthchecker.ui.shopping
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import az.healthchecker.domain.*
import az.healthchecker.ui.AppViewModel
import az.healthchecker.ui.Panel
import az.healthchecker.ui.SectionTitle
import az.healthchecker.ui.dayMonth
import az.healthchecker.ui.dashboard.OverviewCard
import az.healthchecker.barcode.ScanKind
import az.healthchecker.ui.diary.openQrLink
import az.healthchecker.barcode.scanOptions
import az.healthchecker.ui.number
import az.healthchecker.ui.kit.Button
import az.healthchecker.ui.kit.FilledTonalButton
import az.healthchecker.ui.kit.OutlinedButton
import az.healthchecker.ui.kit.TextButton
import com.journeyapps.barcodescanner.ScanContract
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.UUID

/** Category colours for the donut and the legend: distinct hues that read on light and dark surfaces. */
private fun ShopCategory.color():Color = when(this) {
    ShopCategory.FRUIT_VEG->Color(0xFF4CAF50);ShopCategory.DAIRY->Color(0xFF42A5F5);ShopCategory.MEAT_FISH->Color(0xFFE5534B)
    ShopCategory.BAKERY->Color(0xFFD4A04C);ShopCategory.GROCERY->Color(0xFF8D7BD8);ShopCategory.SWEETS->Color(0xFFEC6FA9)
    ShopCategory.DRINKS->Color(0xFF26B5B0);ShopCategory.READY->Color(0xFFFF9F43);ShopCategory.NON_FOOD->Color(0xFF9AA0A6)
}

private fun monthName(m:YearMonth):String = m.month.getDisplayName(TextStyle.FULL_STANDALONE,Lang.locale).replaceFirstChar{it.uppercase()}+" "+m.year

/** The Shopping tab: food spending of the month, the budget, categories, the trend and the purchases. */
@Composable fun ShoppingScreen(vm:AppViewModel,snapshot:UserSnapshot) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val receipt by vm.receipt.collectAsStateWithLifecycle()
    val pending by vm.pendingReceipt.collectAsStateWithLifecycle()
    val context=LocalContext.current
    var monthText by rememberSaveable{mutableStateOf(YearMonth.now().toString())}
    val month=YearMonth.parse(monthText)
    var opened by rememberSaveable{mutableStateOf<String?>(null)}
    var manual by rememberSaveable{mutableStateOf(false)}
    var budgetDialog by rememberSaveable{mutableStateOf(false)}
    var typeId by rememberSaveable{mutableStateOf(false)}
    var scanError by remember{mutableStateOf<String?>(null)}
    val scanner=rememberLauncherForActivityResult(ScanContract()){r->r.contents?.let{scanError=null;vm.loadReceipt(it)}}
    val scope=rememberCoroutineScope()
    val photo=rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()){uri->if(uri!=null)scope.launch{
        try{val code=az.healthchecker.barcode.readBarcodePhoto(context,uri,ScanKind.QR);scanError=null;vm.loadReceipt(code)}
        catch(e:kotlinx.coroutines.CancellationException){throw e}
        catch(e:Exception){scanError=tr("QR-код на фото не найден. Выберите чёткое фото QR-кода чека.","No QR code found on the photo. Choose a clear photo of the receipt QR code.")}
    }}
    LaunchedEffect(pending){pending?.let{vm.pendingReceipt.value=null;vm.loadReceipt(it)}}
    val r=receipt
    if(r!=null){ReceiptReview(vm,r);return}
    val purchase=snapshot.purchases.find{it.id==opened}
    if(purchase!=null){PurchaseDetail(vm,purchase){opened=null};return}
    if(manual){ManualPurchase(vm){manual=false};return}

    val spending=remember(snapshot.purchases,month){monthSpending(snapshot.purchases,month)}
    val trend=remember(snapshot.purchases,month){spendingTrend(snapshot.purchases,month)}
    val c=MaterialTheme.colorScheme
    LazyColumn(Modifier.fillMaxSize().testTag("shoppingList"),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text(tr("Покупки","Shopping"),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
                IconButton(onClick={monthText=month.minusMonths(1).toString()}){Icon(Icons.Outlined.ChevronLeft,tr("Прошлый месяц","Previous month"))}
                Text(monthName(month),style=MaterialTheme.typography.titleSmall,modifier=Modifier.testTag("shoppingMonth"))
                IconButton(onClick={monthText=month.plusMonths(1).toString()},enabled=month<YearMonth.now()){Icon(Icons.Outlined.ChevronRight,tr("Следующий месяц","Next month"))}
            }
        }
        // Total: the month's food spending on a primary-coloured card, with the actions.
        item {
            Surface(shape=RoundedCornerShape(24.dp),color=c.primary,contentColor=c.onPrimary,modifier=Modifier.fillMaxWidth()) {
                Column(Modifier.background(Brush.linearGradient(listOf(c.primary,c.primary.copy(alpha=0.78f)))).padding(20.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    Text(tr("Потрачено на еду","Spent on food"),style=MaterialTheme.typography.labelLarge)
                    Text(manat(spending.food),fontSize=36.sp,fontWeight=FontWeight.Bold,modifier=Modifier.testTag("shoppingFood"))
                    Text(count(spending.purchases.size,"покупка","покупки","покупок","purchase","purchases")+(if(spending.other>0)tr(" · не еда ",", non-food ")+manat(spending.other) else ""),style=MaterialTheme.typography.bodySmall)
                    Row(Modifier.padding(top=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
                        Surface(onClick={runCatching{scanner.launch(scanOptions(ScanKind.QR,tr("Наведите камеру на QR-код чека","Point the camera at the receipt QR code")))}.onFailure{scanError=tr("Не удалось открыть камеру","Could not open the camera")}},shape=RoundedCornerShape(50),color=c.onPrimary,contentColor=c.primary,modifier=Modifier.testTag("scanReceipt")) {
                            Row(Modifier.padding(horizontal=14.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){Icon(Icons.Outlined.QrCodeScanner,null,Modifier.size(18.dp));Text(tr("Сканировать чек","Scan receipt"),fontWeight=FontWeight.SemiBold)}
                        }
                        // Round icon buttons: a QR photo from the gallery, type the fiscal ID, add a purchase by hand.
                        Surface(onClick={photo.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))},shape=CircleShape,color=c.onPrimary.copy(alpha=0.18f),contentColor=c.onPrimary,modifier=Modifier.size(42.dp).testTag("receiptPhoto")) {
                            Box(contentAlignment=Alignment.Center){Icon(Icons.Outlined.PhotoLibrary,tr("QR-код чека с фото","Receipt QR code from a photo"),Modifier.size(20.dp))}
                        }
                        Surface(onClick={typeId=true},shape=CircleShape,color=c.onPrimary.copy(alpha=0.18f),contentColor=c.onPrimary,modifier=Modifier.size(42.dp).testTag("typeFiscalId")) {
                            Box(contentAlignment=Alignment.Center){Icon(Icons.Outlined.Keyboard,tr("Ввести фискальный ID","Type the fiscal ID"),Modifier.size(20.dp))}
                        }
                        Surface(onClick={manual=true},shape=CircleShape,color=c.onPrimary.copy(alpha=0.18f),contentColor=c.onPrimary,modifier=Modifier.size(42.dp).testTag("addPurchase")) {
                            Box(contentAlignment=Alignment.Center){Icon(Icons.Outlined.Add,tr("Добавить покупку вручную","Add a purchase by hand"),Modifier.size(22.dp))}
                        }
                    }
                }
            }
        }
        scanError?.let{e->item{Text(e,color=c.error)}}
        item{BudgetCard(settings.foodBudget,spending.food,month){budgetDialog=true}}
        if(spending.byCategory.isNotEmpty())item{CategoryCard(spending)}
        if(trend.any{it.second>0})item{TrendCard(trend,month)}
        item{SectionTitle(tr("Последние покупки","Recent purchases"))}
        if(spending.purchases.isEmpty())item {
            Text(tr("В этом месяце покупок нет. Отсканируйте QR-код с кассового чека — приложение загрузит чек из e-kassa и разберёт товары, цены и количество.",
                "No purchases this month. Scan the QR code on a till receipt: the app loads it from e-kassa and reads the items, prices and quantities."),style=MaterialTheme.typography.bodyMedium,color=c.onSurfaceVariant)
        }
        items(spending.purchases,key={it.id}){p->PurchaseRow(p){opened=p.id}}
    }
    if(budgetDialog)BudgetDialog(settings.foodBudget,{budgetDialog=false}){vm.foodBudget(it);budgetDialog=false}
    if(typeId)FiscalIdDialog({typeId=false}){typeId=false;vm.loadReceipt(it)}
}

@Composable private fun BudgetCard(budget:Double,spent:Double,month:YearMonth,edit:()->Unit) {
    val c=MaterialTheme.colorScheme
    OverviewCard(Modifier.clickable(onClick=edit).testTag("budgetCard")) {
        if(budget<=0){
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.Savings,null,tint=c.primary)
                Column(Modifier.weight(1f)){Text(tr("Бюджет на еду","Food budget"),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold);Text(tr("Задайте сумму на месяц — покажем остаток и сколько можно тратить в день","Set a monthly amount to see what is left and how much a day that allows"),style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)}
                Icon(Icons.Outlined.ChevronRight,null)
            }
            return@OverviewCard
        }
        val b=budgetState(budget,spent,LocalDate.now(),month)
        val tone=if(b.under)c.primary else c.error
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(tone.copy(alpha=0.14f)),contentAlignment=Alignment.Center){Icon(if(b.under)Icons.Outlined.Savings else Icons.Outlined.Warning,null,tint=tone)}
            Column(Modifier.weight(1f)) {
                Text(if(b.under)tr("В рамках бюджета","Under budget") else tr("Бюджет превышен","Over budget"),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold,color=tone,modifier=Modifier.testTag("budgetStatus"))
                Text(if(b.under)tr("Осталось ","Left: ")+manat(b.left)+(if(b.daysLeft>0)tr(" · ≈",", about ")+manat(b.perDay)+tr(" в день"," a day") else "")
                    else tr("Сверх бюджета на ","Over by ")+manat(-b.left),style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
            }
            Text(manat(budget),style=MaterialTheme.typography.labelLarge,color=c.onSurfaceVariant)
        }
        LinearProgressIndicator({b.share},Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),color=tone,trackColor=c.surfaceContainerHighest,drawStopIndicator={})
    }
}

/** Analytics: a donut of the month's spending by category with the food total inside, and the legend. */
@Composable private fun CategoryCard(s:MonthSpending) {
    val c=MaterialTheme.colorScheme
    val parts=s.byCategory.entries.sortedByDescending{it.value}
    val sum=parts.sumOf{it.value}
    OverviewCard(Modifier.testTag("categoryCard")) {
        Text(tr("Аналитика","Analytics"),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(132.dp).semantics{contentDescription=parts.joinToString{"${it.key.label} ${manat(it.value)}"}},contentAlignment=Alignment.Center) {
                val track=c.surfaceContainerHighest
                Canvas(Modifier.fillMaxSize()) {
                    val w=18.dp.toPx();val inset=w/2;val arc=Size(size.width-w,size.height-w)
                    drawArc(track,0f,360f,false,Offset(inset,inset),arc,style=Stroke(w))
                    var start=-90f
                    parts.forEach{(k,v)->
                        val sweep=(v/sum*360).toFloat()
                        drawArc(k.color(),start+1f,(sweep-2f).coerceAtLeast(0.5f),false,Offset(inset,inset),arc,style=Stroke(w,cap=StrokeCap.Butt))
                        start+=sweep
                    }
                }
                Column(horizontalAlignment=Alignment.CenterHorizontally){
                    Text(manat(s.food),style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.Bold)
                    Text(tr("еда","food"),style=MaterialTheme.typography.labelSmall,color=c.onSurfaceVariant)
                }
            }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                parts.forEach{(k,v)->
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(k.color()))
                        Text(k.label,style=MaterialTheme.typography.bodySmall,modifier=Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text("${(v/sum*100).toInt()}%",style=MaterialTheme.typography.labelMedium,color=c.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** Spending trend: food spending of the last six months as bars, the chosen month highlighted. */
@Composable private fun TrendCard(trend:List<Pair<YearMonth,Double>>,month:YearMonth) {
    val c=MaterialTheme.colorScheme
    val max=trend.maxOf{it.second}.coerceAtLeast(1.0)
    OverviewCard(Modifier.testTag("trendCard")) {
        Row(verticalAlignment=Alignment.CenterVertically){
            Text(tr("Траты на еду","Food spending"),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f))
            val prev=trend.getOrNull(trend.size-2)?.second?:0.0;val now=trend.last().second
            if(prev>0)Text((if(now>=prev)"▲ " else "▼ ")+"${(kotlin.math.abs(now-prev)/prev*100).toInt()}%",style=MaterialTheme.typography.labelMedium,color=if(now>prev)c.error else c.primary)
        }
        Row(Modifier.fillMaxWidth().height(140.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.Bottom) {
            trend.forEach{(m,v)->
                Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Bottom) {
                    if(v>0)Text(if(v>=100)"${v.toInt()}" else String.format(java.util.Locale.US,"%.1f",v),style=MaterialTheme.typography.labelSmall,color=c.onSurfaceVariant)
                    val on=m==month
                    Canvas(Modifier.width(22.dp).height((96*(v/max)).coerceAtLeast(3.0).dp)) {
                        drawRoundRect(if(on)c.primary else c.primary.copy(alpha=0.35f),cornerRadius=CornerRadius(6.dp.toPx()))
                    }
                    Text(m.month.getDisplayName(TextStyle.SHORT_STANDALONE,Lang.locale).take(3),style=MaterialTheme.typography.labelSmall,fontWeight=if(on)FontWeight.Bold else null)
                }
            }
        }
    }
}

@Composable private fun PurchaseRow(p:Purchase,open:()->Unit) {
    val c=MaterialTheme.colorScheme
    val main=p.items.groupBy{it.category}.maxByOrNull{(_,v)->v.sumOf{it.total}}?.key?:ShopCategory.GROCERY
    Surface(onClick=open,shape=RoundedCornerShape(18.dp),color=c.surfaceContainer,modifier=Modifier.fillMaxWidth().testTag("purchaseRow")) {
        Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(main.color().copy(alpha=0.18f)),contentAlignment=Alignment.Center){
                Text(p.store.firstOrNull{it.isLetter()}?.uppercase()?:"₼",fontWeight=FontWeight.Bold,color=main.color())
            }
            Column(Modifier.weight(1f)) {
                Text(p.store.ifBlank{tr("Покупка","Purchase")},style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(dayMonth(p.date)+(p.time?.let{" · "+it.take(5)}?:"")+" · "+count(p.items.size,"товар","товара","товаров","item","items"),style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
            }
            Column(horizontalAlignment=Alignment.End) {
                Text("−"+manat(p.total),style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.Bold)
                if(p.foodTotal<p.total-0.005)Text(tr("еда ","food ")+manat(p.foodTotal),style=MaterialTheme.typography.labelSmall,color=c.onSurfaceVariant)
            }
        }
    }
}

/** A category chooser shown as a chip with the category colour. */
@Composable private fun CategoryChip(category:ShopCategory,change:(ShopCategory)->Unit) {
    var open by remember{mutableStateOf(false)}
    Box {
        AssistChip(onClick={open=true},label={Text(category.label,style=MaterialTheme.typography.labelSmall)},leadingIcon={Box(Modifier.size(8.dp).clip(CircleShape).background(category.color()))},modifier=Modifier.height(30.dp).testTag("itemCategory"))
        DropdownMenu(open,{open=false}){ShopCategory.entries.forEach{k->DropdownMenuItem(text={Text(k.label)},leadingIcon={Box(Modifier.size(10.dp).clip(CircleShape).background(k.color()))},onClick={open=false;change(k)})}}
    }
}

@Composable private fun ItemRow(item:PurchaseItem,change:(ShopCategory)->Unit,remove:(()->Unit)?,pick:()->Unit) {
    val c=MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().testTag("receiptItem"),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
            Text(item.name,style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.SemiBold)
            Text(number(item.quantity)+(item.unit?.let{" $it"}?:"")+" × "+manat(item.price),style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
            if(item.category.food)FoodLine(item,pick)
            CategoryChip(item.category,change)
        }
        Text(manat(item.total),style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.Bold)
        if(remove!=null)IconButton(onClick=remove){Icon(Icons.Outlined.Close,tr("Убрать позицию","Remove item"))}
    }
}

/** The catalog food a line is linked to and its calories; tapping it changes the food or the weight. */
@Composable private fun FoodLine(item:PurchaseItem,pick:()->Unit) {
    val c=MaterialTheme.colorScheme
    val text=when {
        item.foodId==null->tr("Подобрать продукт для калорий","Pick a food for calories")
        item.kcal!=null->(item.foodName?:"")+" · ≈ "+number(item.kcal)+tr(" ккал"," kcal")+" ("+number(item.grams)+tr(" г)"," g)")
        item.kcal100!=null->(item.foodName?:"")+" · "+number(item.kcal100)+tr(" ккал/100 г — укажите вес"," kcal/100 g — enter the weight")
        else->(item.foodName?:"")+tr(" · калорийность неизвестна"," · calories unknown")
    }
    Row(Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick=pick).padding(vertical=4.dp).testTag("itemFood"),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        Icon(if(item.foodId==null)Icons.Outlined.Search else Icons.Outlined.LocalFireDepartment,null,Modifier.size(16.dp),tint=if(item.foodId==null)c.onSurfaceVariant else c.primary)
        Text(text,style=MaterialTheme.typography.bodySmall,color=if(item.foodId==null)c.onSurfaceVariant else c.primary,fontWeight=if(item.kcal!=null)FontWeight.SemiBold else null,maxLines=2,overflow=TextOverflow.Ellipsis)
    }
}

/** Food energy of a purchase, or a hint when no line is linked to a food yet. */
@Composable private fun EnergyLine(items:List<PurchaseItem>) {
    val c=MaterialTheme.colorScheme
    val e=remember(items){purchaseEnergy(items)}
    if(e.foodItems==0)return
    if(e.counted>0) {
        Row(verticalAlignment=Alignment.CenterVertically){
            Text(tr("Калорийность еды","Food energy"),modifier=Modifier.weight(1f))
            Text("≈ "+number(e.kcal)+tr(" ккал"," kcal"),fontWeight=FontWeight.Bold,color=c.primary,modifier=Modifier.testTag("purchaseKcal"))
        }
        if(e.counted<e.foodItems)Text(tr("Посчитано для ${e.counted} из ${e.foodItems} продуктов — остальные можно подобрать вручную","Counted for ${e.counted} of ${e.foodItems} foods — pick the rest by hand"),style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
    } else Text(tr("Калорийность: нажмите «Подобрать продукт» у товара, чтобы посчитать её по базе продуктов","Calories: tap “Pick a food” on an item to count them from the food database"),style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant,modifier=Modifier.testTag("purchaseKcal"))
}

/** Choose the catalog food for a receipt line and the weight bought; the calories follow from them. */
@Composable private fun FoodPickDialog(vm:AppViewModel,item:PurchaseItem,close:()->Unit,done:(PurchaseItem)->Unit) {
    var query by remember{mutableStateOf(az.healthchecker.catalog.receiptWords(item.name).take(2).joinToString(" "))}
    var chosen by remember{mutableStateOf(item.foodId?.let(vm::food))}
    var grams by remember{mutableStateOf(item.grams?.let{number(it)}?:"")}
    var found by remember{mutableStateOf<List<Food>>(emptyList())}
    LaunchedEffect(query){kotlinx.coroutines.delay(250);found=vm.search(query).take(30)}
    val typed=grams.replace(',','.').toDoubleOrNull()?.takeIf{it>0&&it<=10_000_000}
    AlertDialog(onDismissRequest=close,
        title={Text(tr("Продукт и вес","Food and weight"))},
        text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(item.name,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(query,{query=it.take(100)},label={Text(tr("Поиск в базе","Search the database"))},singleLine=true,modifier=Modifier.fillMaxWidth().testTag("pickFoodQuery"))
            Column(Modifier.heightIn(max=240.dp).verticalScroll(rememberScrollState())) {
                found.forEach{f->
                    val on=f.id==chosen?.id
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if(on)MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .clickable{chosen=f;if(grams.isBlank())purchaseGrams(item,f.density)?.let{grams=number(it)}}.padding(8.dp).testTag("pickFood"),verticalAlignment=Alignment.CenterVertically) {
                        Text(f.displayName,style=MaterialTheme.typography.bodyMedium,modifier=Modifier.weight(1f),maxLines=2,overflow=TextOverflow.Ellipsis)
                        Text(number(f.per100g.kcal)+tr(" ккал"," kcal"),style=MaterialTheme.typography.bodySmall)
                    }
                }
                if(found.isEmpty())Text(tr("Ничего не найдено — сократите запрос","Nothing found — shorten the search"),style=MaterialTheme.typography.bodySmall)
            }
            OutlinedTextField(grams,{grams=it.take(10)},label={Text(tr("Куплено, г","Bought, g"))},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth().testTag("pickFoodGrams"))
        }},
        confirmButton={TextButton(onClick={chosen?.let{f->done(item.withFood(f,f.displayName).let{if(typed!=null)it.copy(grams=typed) else it})}},enabled=chosen!=null,modifier=Modifier.testTag("pickFoodSave")){Text(tr("Готово","Done"))}},
        dismissButton={Row{
            if(item.foodId!=null)TextButton(onClick={done(item.withFood(null))}){Text(tr("Отвязать","Unlink"))}
            TextButton(onClick=close){Text(tr("Отмена","Cancel"))}
        }})
}

/** The read receipt before saving: shop, date, items with categories, and a check against the printed total. */
@Composable private fun ReceiptReview(vm:AppViewModel,state:ReceiptState) {
    val c=MaterialTheme.colorScheme
    val context=LocalContext.current
    val busy by vm.busy.collectAsStateWithLifecycle()
    BackHandler{vm.closeReceipt()}
    var full by remember{mutableStateOf(false)}
    val image=when(state){is ReceiptState.Ready->state.image;is ReceiptState.Failed->state.image;else->null}
    val picture=remember(image){image?.let{runCatching{android.graphics.BitmapFactory.decodeByteArray(it,0,it.size)?.asImageBitmap()}.getOrNull()}}
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(start=8.dp,end=16.dp,top=8.dp),verticalAlignment=Alignment.CenterVertically){
            IconButton(onClick={vm.closeReceipt()}){Icon(Icons.AutoMirrored.Outlined.ArrowBack,tr("Назад","Back"))}
            Column{Text(tr("Чек","Receipt"),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold);Text(tr("Фискальный ID ","Fiscal ID ")+state.fiscalId,style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)}
        }
        when(state) {
            is ReceiptState.Loading->Column(Modifier.fillMaxWidth().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.testTag("receiptLoading"))
                Text(tr("Загружаю чек из e-kassa и распознаю товары…","Loading the receipt from e-kassa and reading the items…"))
                Text(tr("В e-kassa уходит только фискальный ID; распознавание идёт на телефоне.","Only the fiscal ID goes to e-kassa; the reading happens on the phone."),style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
            }
            is ReceiptState.Failed->Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text(state.message,color=c.error,modifier=Modifier.testTag("receiptError"))
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Button(onClick={vm.loadReceipt(state.fiscalId)}){Text(tr("Повторить","Retry"))}
                    OutlinedButton(onClick={openQrLink(context,receiptPageUrl(state.fiscalId))}){Text(tr("Открыть в браузере","Open in browser"))}
                }
                picture?.let{Image(it,null,Modifier.fillMaxWidth(),contentScale=ContentScale.FillWidth)}
            }
            is ReceiptState.Ready->{
                var items by remember(state){mutableStateOf(state.parsed.items)}
                var store by remember(state){mutableStateOf(state.parsed.store?:"")}
                var picking by remember(state){mutableStateOf<Int?>(null)}
                val total=state.parsed.total
                val sum=items.sumOf{it.total}
                LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("receiptReview"),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    item{Panel {
                        OutlinedTextField(store,{store=it.take(200)},label={Text(tr("Магазин","Shop"))},singleLine=true,modifier=Modifier.fillMaxWidth().testTag("receiptStore"))
                        Text((state.parsed.date?.let{dayMonth(it,true)}?:tr("дата не распознана — будет сегодня","date not read — today will be used"))+(state.parsed.time?.let{" · $it"}?:""),style=MaterialTheme.typography.bodyMedium)
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Text(tr("Итого","Total"),style=MaterialTheme.typography.titleMedium,modifier=Modifier.weight(1f))
                            Text(manat(total?:sum),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,modifier=Modifier.testTag("receiptTotal"))
                        }
                        val ok=total!=null&&kotlin.math.abs(sum-total)<0.011
                        Text(if(ok)tr("✓ Сумма позиций совпадает с итогом чека","✓ The items add up to the receipt total")
                            else tr("Сумма позиций ","The items add up to ")+manat(sum)+(total?.let{tr(" — не совпадает с итогом ",", not the total ")+manat(it)+tr(". Сверьте с картинкой чека.",". Check against the receipt picture.")}?:""),
                            style=MaterialTheme.typography.bodySmall,color=if(ok)c.primary else c.error,modifier=Modifier.testTag("receiptCheck"))
                        EnergyLine(items)
                        TextButton(onClick={full=true}){Icon(Icons.Outlined.Receipt,null);Spacer(Modifier.width(6.dp));Text(tr("Картинка чека","Receipt picture"))}
                    }}
                    item{SectionTitle(count(items.size,"товар","товара","товаров","item","items"),tr("Категорию можно поменять — «Не еда» не входит в траты на еду","Change a category if needed — Non-food is left out of food spending"))}
                    items(items.indices.toList()){i->
                        ItemRow(items[i],{k->items=items.toMutableList().also{l->l[i]=l[i].copy(category=k)}},{items=items.filterIndexed{j,_->j!=i}}){picking=i}
                        HorizontalDivider(Modifier.padding(top=6.dp),color=c.outlineVariant.copy(alpha=0.5f))
                    }
                }
                Row(Modifier.fillMaxWidth().padding(16.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick={vm.closeReceipt()},modifier=Modifier.weight(1f)){Text(tr("Отмена","Cancel"))}
                    Button(onClick={
                        val now=Instant.now();val zone=ZoneId.systemDefault()
                        vm.savePurchase(Purchase(UUID.randomUUID().toString(),store.trim(),state.parsed.date?:LocalDate.now().toString(),items,total?:sum,state.fiscalId,state.parsed.time,now.toString(),zone.id))
                    },enabled=items.isNotEmpty()&&!busy,modifier=Modifier.weight(1f).testTag("savePurchase")){Text(tr("Сохранить","Save"))}
                }
                picking?.let{i->items.getOrNull(i)?.let{item->FoodPickDialog(vm,item,{picking=null}){x->items=items.toMutableList().also{l->l[i]=x};picking=null}}}
            }
        }
    }
    if(full&&picture!=null)Dialog(onDismissRequest={full=false}){
        Surface(shape=RoundedCornerShape(16.dp)){Column(Modifier.verticalScroll(rememberScrollState()).clickable{full=false}){Image(picture,tr("Картинка чека","Receipt picture"),Modifier.fillMaxWidth(),contentScale=ContentScale.FillWidth)}}
    }
}

/** A saved purchase: its items (categories can still be changed), the receipt link and deletion. */
@Composable private fun PurchaseDetail(vm:AppViewModel,p:Purchase,back:()->Unit) {
    val c=MaterialTheme.colorScheme
    val context=LocalContext.current
    BackHandler(onBack=back)
    var picking by remember(p.id){mutableStateOf<Int?>(null)}
    picking?.let{i->p.items.getOrNull(i)?.let{item->FoodPickDialog(vm,item,{picking=null}){x->vm.savePurchase(p.copy(items=p.items.toMutableList().also{l->l[i]=x}));picking=null}}}
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(start=8.dp,end=8.dp,top=8.dp),verticalAlignment=Alignment.CenterVertically){
            IconButton(onClick=back){Icon(Icons.AutoMirrored.Outlined.ArrowBack,tr("Назад","Back"))}
            Column(Modifier.weight(1f)){Text(p.store.ifBlank{tr("Покупка","Purchase")},style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,maxLines=2,overflow=TextOverflow.Ellipsis);Text(dayMonth(p.date,true)+(p.time?.let{" · $it"}?:""),style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)}
            IconButton(onClick={vm.deletePurchase(p);back()},modifier=Modifier.testTag("deletePurchase")){Icon(Icons.Outlined.DeleteOutline,tr("Удалить покупку","Delete purchase"))}
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            item{Panel {
                Row{Text(tr("Итого","Total"),modifier=Modifier.weight(1f));Text(manat(p.total),fontWeight=FontWeight.Bold)}
                Row{Text(tr("Из них еда","Of it food"),modifier=Modifier.weight(1f));Text(manat(p.foodTotal),color=c.primary,fontWeight=FontWeight.SemiBold)}
                EnergyLine(p.items)
                p.fiscalId?.let{id->TextButton(onClick={openQrLink(context,receiptPageUrl(id))}){Icon(Icons.Outlined.OpenInNew,null);Spacer(Modifier.width(6.dp));Text(tr("Чек в e-kassa","Receipt on e-kassa"))}}
            }}
            items(p.items.indices.toList()){i->
                ItemRow(p.items[i],{k->vm.savePurchase(p.copy(items=p.items.toMutableList().also{l->l[i]=l[i].copy(category=k)}))},null){picking=i}
                HorizontalDivider(Modifier.padding(top=6.dp),color=c.outlineVariant.copy(alpha=0.5f))
            }
        }
    }
}

/** A purchase without a receipt: shop, amount and category. */
@Composable private fun ManualPurchase(vm:AppViewModel,back:()->Unit) {
    var store by rememberSaveable{mutableStateOf("")}
    var amount by rememberSaveable{mutableStateOf("")}
    var category by rememberSaveable{mutableStateOf(ShopCategory.GROCERY)}
    var date by rememberSaveable{mutableStateOf(LocalDate.now().toString())}
    val busy by vm.busy.collectAsStateWithLifecycle()
    val value=amount.replace(',','.').toDoubleOrNull()?.takeIf{it>0&&it<1_000_000}
    BackHandler(onBack=back)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically){IconButton(onClick=back){Icon(Icons.AutoMirrored.Outlined.ArrowBack,tr("Назад","Back"))};Text(tr("Покупка вручную","Manual purchase"),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)}
        OutlinedTextField(store,{store=it.take(200)},label={Text(tr("Магазин или что купили","Shop or what was bought"))},singleLine=true,modifier=Modifier.fillMaxWidth().testTag("manualStore"))
        OutlinedTextField(amount,{amount=it.take(12)},label={Text(tr("Сумма, ₼","Amount, ₼"))},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth().testTag("manualAmount"))
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Text(tr("Категория","Category"));CategoryChip(category){category=it}
        }
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Text(dayMonth(date,true),modifier=Modifier.weight(1f))
            TextButton(onClick={date=LocalDate.parse(date).minusDays(1).toString()}){Text(tr("−1 день","−1 day"))}
            TextButton(onClick={date=LocalDate.parse(date).plusDays(1).toString()},enabled=date<LocalDate.now().toString()){Text(tr("+1 день","+1 day"))}
        }
        Button(onClick={
            val v=value?:return@Button
            val name=store.trim().ifBlank{category.label}
            vm.savePurchase(Purchase(UUID.randomUUID().toString(),store.trim(),date,listOf(PurchaseItem(name,1.0,v,v,category)),v,null,null,Instant.now().toString(),ZoneId.systemDefault().id),back)
        },enabled=value!=null&&!busy,modifier=Modifier.fillMaxWidth().testTag("saveManualPurchase")){Text(tr("Сохранить","Save"))}
    }
}

@Composable private fun BudgetDialog(current:Double,close:()->Unit,save:(Double)->Unit) {
    var text by remember{mutableStateOf(if(current>0)number(current) else "")}
    val v=text.replace(',','.').trim().let{if(it.isEmpty())0.0 else it.toDoubleOrNull()}?.takeIf{it in 0.0..1_000_000.0}
    AlertDialog(onDismissRequest=close,title={Text(tr("Бюджет на еду в месяц","Monthly food budget"))},
        text={OutlinedTextField(text,{text=it.take(10)},label={Text("₼")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),supportingText={Text(tr("Пусто — без бюджета","Empty — no budget"))},modifier=Modifier.testTag("budgetInput"))},
        confirmButton={TextButton(onClick={v?.let(save)},enabled=v!=null,modifier=Modifier.testTag("budgetSave")){Text(tr("Сохранить","Save"))}},
        dismissButton={TextButton(onClick=close){Text(tr("Отмена","Cancel"))}})
}

@Composable private fun FiscalIdDialog(close:()->Unit,load:(String)->Unit) {
    var text by remember{mutableStateOf("")}
    AlertDialog(onDismissRequest=close,title={Text(tr("Фискальный ID чека","Receipt fiscal ID"))},
        text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(tr("Он напечатан внизу чека: «Fiscal ID» / «Fiskal İD».","It is printed at the bottom of the receipt: Fiscal ID / Fiskal İD."),style=MaterialTheme.typography.bodySmall)
            OutlinedTextField(text,{text=it.trim().take(20)},singleLine=true,modifier=Modifier.testTag("fiscalIdInput"))
        }},
        confirmButton={TextButton(onClick={load(text)},enabled=receiptFiscalId(text)!=null,modifier=Modifier.testTag("fiscalIdLoad")){Text(tr("Загрузить","Load"))}},
        dismissButton={TextButton(onClick=close){Text(tr("Отмена","Cancel"))}})
}
