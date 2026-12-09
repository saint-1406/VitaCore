package az.healthchecker.domain
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Shopping: purchases read from Azerbaijani e-kassa receipts (or added by hand) to see how much goes on food.
 *
 * A receipt's QR code links to monitoring.e-kassa.gov.az with the receipt's fiscal ID. The public service gives the
 * receipt as a picture; the app reads it on the phone ([parseReceipt] works on the recognised words and their
 * positions) and keeps only the purchase: shop, date, items with quantity, price and sum, and a category per item.
 */
@Serializable enum class ShopCategory(val food:Boolean) {
    FRUIT_VEG(true),DAIRY(true),MEAT_FISH(true),BAKERY(true),GROCERY(true),SWEETS(true),DRINKS(true),READY(true),NON_FOOD(false);
    val label:String get() = when(this) {
        FRUIT_VEG->tr("Овощи и фрукты","Fruit & veg");DAIRY->tr("Молочное и яйца","Dairy & eggs");MEAT_FISH->tr("Мясо и рыба","Meat & fish")
        BAKERY->tr("Хлеб и выпечка","Bakery");GROCERY->tr("Бакалея","Groceries");SWEETS->tr("Сладости и снеки","Sweets & snacks")
        DRINKS->tr("Напитки","Drinks");READY->tr("Готовая еда","Ready meals");NON_FOOD->tr("Не еда","Non-food")
    }
}

/**
 * One receipt line. [foodId] links it to a catalog food (matched by name or chosen by the user); [kcal100] is that
 * food's energy per 100 g and [grams] the weight bought, from the pack size in the name or the weighed kilograms.
 */
@Serializable data class PurchaseItem(val name:String,val quantity:Double,val price:Double,val total:Double,val category:ShopCategory,val unit:String?=null,
    val foodId:String?=null,val foodName:String?=null,val kcal100:Double?=null,val grams:Double?=null) {
    /** Energy of everything bought on this line, when both the food and the weight are known. */
    val kcal:Double? get() = if(kcal100!=null&&grams!=null)kcal100*grams/100 else null
    val weighed:Boolean get() = unit?.uppercase()?.let{"KG" in it||"KQ" in it||"КГ" in it}==true
}

private val packSize=Regex("""(\d+(?:[.,]\d+)?)\s*(KQ|KG|КГ|QR|GR|Q|G|Г|ML|МЛ|LT|L|Л)(?![A-ZА-ЯƏÜÖŞÇĞİ])""")
/** The pack size printed in a receipt name ("LAYS CIPS 70 Q", "COCA-COLA 0.5 L"): amount in grams or millilitres, and whether it is a volume. */
fun packSize(name:String):Pair<Double,Boolean>? {
    val m=packSize.find(name.uppercase())?:return null
    val v=m.groupValues[1].replace(',','.').toDoubleOrNull()?.takeIf{it>0}?:return null
    return when(m.groupValues[2]){"KQ","KG","КГ"->v*1000 to false;"QR","GR","Q","G","Г"->v to false;"ML","МЛ"->v to true;else->v*1000 to true}
}
/** Grams bought on a line: weighed kilograms, or the pack size times the count; millilitres use the food's density. */
fun purchaseGrams(item:PurchaseItem,density:Double?):Double? {
    if(item.weighed)return item.quantity*1000
    val (size,volume)=packSize(item.name)?:return null
    return size*item.quantity*(if(volume)density?:1.0 else 1.0)
}
/** The line linked to [food] (or unlinked for null), with its energy and weight worked out again. */
fun PurchaseItem.withFood(food:Food?,name:String?=food?.name):PurchaseItem =
    if(food==null)copy(foodId=null,foodName=null,kcal100=null,grams=null)
    else copy(foodId=food.id,foodName=name,kcal100=food.per100g.kcal,grams=purchaseGrams(this,food.density))

/** Food energy of a purchase: the sum over linked lines with a known weight, and how many food lines that covers. */
data class PurchaseEnergy(val kcal:Double,val counted:Int,val foodItems:Int)
fun purchaseEnergy(items:List<PurchaseItem>):PurchaseEnergy {
    val food=items.filter{it.category.food}
    val known=food.mapNotNull{it.kcal}
    return PurchaseEnergy(known.sum(),known.size,food.size)
}

@Serializable data class Purchase(
    val id:String,val store:String,val date:String,val items:List<PurchaseItem>,val total:Double,
    /** The e-kassa fiscal ID when the purchase came from a receipt; one receipt is saved once. */
    val fiscalId:String?=null,val time:String?=null,val instant:String,val zoneId:String,
) {
    val foodTotal:Double get() = items.filter{it.category.food}.sumOf{it.total}
}

const val MAX_PURCHASES=20_000
const val MAX_PURCHASE_ITEMS=300

fun validatePurchase(p:Purchase) {
    LocalDate.parse(p.date)
    require(p.id.length in 1..100&&p.store.length<=200&&p.items.size<=MAX_PURCHASE_ITEMS&&(p.fiscalId?.length?:0)<=40)
    require(p.total.isFinite()&&p.total in 0.0..1_000_000.0){tr("Неверная сумма покупки","Invalid purchase total")}
    p.items.forEach{require((it.grams==null||it.grams.isFinite()&&it.grams in 0.0..10_000_000.0)&&(it.kcal100==null||it.kcal100.isFinite()&&it.kcal100 in 0.0..1000.0)&&(it.foodId?.length?:0)<=200&&(it.foodName?.length?:0)<=300&&it.name.length in 1..200&&it.quantity.isFinite()&&it.quantity in 0.0..100_000.0&&it.price.isFinite()&&it.price in 0.0..1_000_000.0&&it.total.isFinite()&&it.total in 0.0..1_000_000.0){tr("Неверная позиция чека","Invalid receipt item")}}
}

// ── Receipt QR ───────────────────────────────────────────────────────────────────────────────────────────────────
private val fiscalPattern=Regex("""^[A-Za-z0-9]{8,20}$""")
/** The fiscal ID from an e-kassa receipt link (…?doc=ID, or the ID as the last part of the path) or a typed ID. */
fun receiptFiscalId(raw:String):String? {
    val t=raw.trim()
    if(fiscalPattern.matches(t))return t
    if(!Regex("""^https?://([a-z0-9-]+\.)*e-?kassa\.(gov\.)?az(/|$|#|\?)""",RegexOption.IGNORE_CASE).containsMatchIn(t))return null
    Regex("""[?&#](?:doc|fiscalId|fiscal_id|id)=([A-Za-z0-9]{8,20})""",RegexOption.IGNORE_CASE).find(t)?.let{return it.groupValues[1]}
    return t.substringBefore('?').trimEnd('/').substringAfterLast('/').takeIf{fiscalPattern.matches(it)}
}
/** The public picture of the receipt: the same thing the QR link shows in a browser. */
fun receiptImageUrl(fiscalId:String):String {
    require(fiscalPattern.matches(fiscalId))
    return "https://monitoring.e-kassa.gov.az/pks-monitoring/2.0.0/documents/$fiscalId"
}
fun receiptPageUrl(fiscalId:String)="https://monitoring.e-kassa.gov.az/#/index?doc=$fiscalId"

// ── Reading the receipt picture ──────────────────────────────────────────────────────────────────────────────────
/** One recognised word and its box on the picture, in pixels. */
data class OcrWord(val text:String,val left:Int,val top:Int,val right:Int,val bottom:Int) {
    val cx:Int get() = (left+right)/2
    val cy:Int get() = (top+bottom)/2
    val height:Int get() = bottom-top
}
data class ParsedReceipt(val store:String?,val date:String?,val time:String?,val items:List<PurchaseItem>,val total:Double?) {
    val itemsSum:Double get() = items.sumOf{it.total}
    /** The items add up to the printed total (to the qəpik). */
    val consistent:Boolean get() = total!=null&&abs(itemsSum-total)<0.011
}

private val number=Regex("""^\d{1,7}(?:[.,]\d{1,3})?$""")
private fun num(s:String)=s.replace(',','.').toDoubleOrNull()
private fun norm(s:String)=s.uppercase().replace('Ə','E').replace('Ş','S').replace('Ç','C').replace('Ğ','G').replace('İ','I').replace('Ö','O').replace('Ü','U')
private val headerWords=setOf("PRODUCT","MEHSUL","MEHSULUN","TOVAR","ТОВАР","НАИМЕНОВАНИЕ")
private val totalWords=setOf("TOTAL","CEMI","YEKUN","ИТОГО","CEM")
private val vatLine=Regex("""^\*?\s*(VAT|EDV|НДС)""")
private val unitWord=Regex("""^\((PC|PCS|KG|KQ|EDED|ED|L|LT|M|ШТ|КГ)\)?$|^\(?(PC|PCS|KG|KQ|EDED|ШТ|КГ)\)$""")

/** Rows of words: words whose centres lie within half a line height of each other, top to bottom, left to right. */
fun ocrRows(words:List<OcrWord>):List<List<OcrWord>> {
    if(words.isEmpty())return emptyList()
    val h=words.map{it.height}.sorted()[words.size/2].coerceAtLeast(1)
    val rows=mutableListOf<MutableList<OcrWord>>()
    for(w in words.sortedBy{it.cy}){
        val row=rows.lastOrNull()
        if(row!=null&&abs(w.cy-row.map{it.cy}.average())<=h*0.55)row+=w else rows+=mutableListOf(w)
    }
    return rows.map{r->r.sortedBy{it.left}}
}

/**
 * The purchase from the recognised words of an e-kassa receipt picture [width] pixels wide. Item rows lie between
 * the table header (Product / Məhsul…) and the Total line; a row with numbers on the right starts an item (quantity,
 * price, sum, matched to the header's columns) and the rows under it continue a long name until its VAT line.
 */
fun parseReceipt(words:List<OcrWord>,width:Int):ParsedReceipt {
    val rows=ocrRows(words)
    fun text(r:List<OcrWord>)=r.joinToString(" "){it.text}
    val header=rows.indexOfFirst{r->r.any{norm(it.text).trim(':','.') in headerWords}}
    val all=rows.map(::text)
    // Shop: the object name (two lines when it wraps), else the taxpayer name.
    val store=all.indexOfFirst{norm(it).startsWith("OBJECT NAME")||norm(it).startsWith("OBYEKTIN ADI")||norm(it).startsWith("OBYEKT ADI")}.takeIf{it>=0}?.let{i->
        var s=all[i].substringAfter(':').trim()
        if(i+1<all.size&&':' !in all[i+1]&&s.count{it=='('}>s.count{it==')'})s+=all[i+1].trim()
        s.replace(Regex("""\s*\(\s*"""),"(").replace(Regex("""\s*\)"""),")").replace("("," (").trim()
    }?.takeIf{it.isNotBlank()}
    val date=all.firstNotNullOfOrNull{Regex("""\b(\d{2})[./](\d{2})[./](\d{4})\b""").find(it)}?.let{m->
        runCatching{LocalDate.of(m.groupValues[3].toInt(),m.groupValues[2].toInt(),m.groupValues[1].toInt()).toString()}.getOrNull()}
    val time=all.firstNotNullOfOrNull{Regex("""\b(\d{2}):(\d{2})(?::\d{2})?\b""").find(it)}?.value
    if(header<0)return ParsedReceipt(store,date,time,emptyList(),null)
    val hr=rows[header]
    // Column centres from the header words, else the usual layout of the e-kassa picture.
    fun col(vararg names:String,fallback:Double)=hr.firstOrNull{w->names.any{norm(w.text).startsWith(it)}}?.cx?.toDouble()?:(width*fallback)
    val qtyX=col("QUANTITY","SAY","MIQDAR","КОЛ",fallback=0.70)
    val priceX=col("PRICE","QIYMET","ЦЕНА",fallback=0.83)
    val sumX=col("TOTAL","CEMI","MEBLEG","СУММА",fallback=0.94)
    val split=qtyX-(priceX-qtyX)*1.2
    val end=(header+1 until rows.size).firstOrNull{i->rows[i].firstOrNull()?.let{norm(it.text).trim(':') in totalWords&&it.cx<width*0.4}==true}?:rows.size
    // A name line and how far right it reaches: names wrap by width, so a line reaching the right edge was cut mid-word.
    data class Draft(val name:MutableList<Pair<String,Int>>,val unit:String?,val nums:Map<String,Double>)
    val drafts=mutableListOf<Draft>();var open=false
    for(i in header+1 until end){
        val r=rows[i];val t=norm(text(r))
        if(vatLine.containsMatchIn(t.trim())){open=false;continue}
        if(t.all{it=='-'||it=='*'||it==' '||it=='='||it=='_'})continue
        val right=r.filter{it.cx>split&&number.matches(it.text)}
        val left=r.filter{it !in right}
        val unit=left.firstOrNull{unitWord.matches(norm(it.text))}
        val nameWords=left.filter{it!=unit}
        val name=nameWords.joinToString(" "){it.text}.trim()
        val reach=nameWords.maxOfOrNull{it.right}?:0
        if(right.size>=2){
            val nums=mutableMapOf<String,Double>()
            right.forEach{w->
                val k=listOf("q" to qtyX,"p" to priceX,"s" to sumX).minBy{abs(w.cx-it.second)}.first
                num(w.text)?.let{nums.putIfAbsent(k,it)}
            }
            drafts+=Draft(mutableListOf(name to reach),unit?.text?.trim('(',')')?.lowercase(),nums);open=true
        } else if(open&&name.isNotEmpty())drafts.last().name+=name to reach
    }
    val edge=drafts.flatMap{it.name}.maxOfOrNull{it.second}?:0
    val items=drafts.mapNotNull{d->
        val parts=d.name.filter{it.first.isNotEmpty()}
        if(parts.isEmpty())return@mapNotNull null
        val sb=StringBuilder(parts[0].first)
        for(k in 1 until parts.size)sb.append(if(parts[k-1].second>=edge*0.85)"" else " ").append(parts[k].first)
        val name=sb.toString().replace(Regex("""\s+""")," ").trim()
        var q=d.nums["q"];var p=d.nums["p"];var s=d.nums["s"]
        if(s==null&&q!=null&&p!=null)s=round2(q*p)
        if(p==null&&q!=null&&s!=null&&q>0)p=round2(s/q)
        if(q==null&&p!=null&&s!=null&&p>0)q=round3(s/p)
        if(name.isEmpty()||s==null)null
        else PurchaseItem(name.take(200),q?:1.0,p?:s,s,categorize(name),d.unit)
    }
    val total=rows.getOrNull(end)?.let{r->r.lastOrNull{number.matches(it.text)&&it.cx>width*0.6}?.text?.let(::num)}
    return ParsedReceipt(store,date,time,items,total)
}
private fun round2(x:Double)=(x*100).roundToLong()/100.0
private fun round3(x:Double)=(x*1000).roundToLong()/1000.0

// ── Categories ───────────────────────────────────────────────────────────────────────────────────────────────────
// Keywords for names on Azerbaijani receipts (Azerbaijani, Russian and brand names, written without diacritics).
private val keywords:List<Pair<ShopCategory,List<String>>> = listOf(
    ShopCategory.NON_FOOD to listOf("TORBA","PAKET","SAMPUN","SHAMPOO","SABUN","SALFET","KAGIZ","TUALET","DIS PASTA","DIS FIRCA","PAMPERS","HUGGIES","ARIEL","PERSIL","FAIRY","DOMESTOS","COLGATE","GILLETTE","DEZODORANT","BATAREYA","SIQARET","SIGARET","MARLBORO","WINSTON","PARLIAMENT","KENT ","LOSYON","KREM ","YUYUCU","TEMIZLEYICI","GEL ","PAMBIQ","LAMPA","QAB YUYAN","OTBELIVATEL","PANTENE","HEAD&SHOULDERS","NIVEA","ALWAYS","ORAL B","PRONTO","FOLQA","PLYONKA","KISE","ПАКЕТ","ШАМПУНЬ","МЫЛО","САЛФЕТ"),
    ShopCategory.DRINKS to listOf("COLA","FANTA","SPRITE","PEPSI","MIRINDA","7UP","SIRAB","BADAMLI","SOK ","SIRE","JUICE","CAY","KOFE","QEHVE","COFFEE","NESCAFE","JACOBS","LIMONAD","ENERJI","ENERGY","RED BULL","BURN","PIVE","PIVO","BEER","SERAB","VINO","ARAQ","KOMPOT","ICKI","MINERAL","AQUA","NESTEA","LIPTON","FUSE","CAPPY","PULPY","NATAKHTARI","БОРЖОМИ","СОК","ЧАЙ","КОФЕ","ВОДА"),
    ShopCategory.SWEETS to listOf("CIPS","CHIPS","LAYS","PRINGLES","CHEETOS","DORITOS","SNICKERS","MARS","TWIX","BOUNTY","KITKAT","KIT KAT","SOKOLAD","SHOKOLAD","CHOCO","KONFET","PECENYE","PECENE","VAFLI","VAFLE","TORT","KEKS","DONDURMA","ICE CREAM","TUM ","TOXUM","SEMECKA","PATRON","KRAKER","SAQQIZ","ORBIT","MENTOS","HALVA","BISKVIT","MILKA","ALPEN","OREO","BARNI","KINDER","NUTELLA","MARMELAD","JELE","LUKUM","PAXLAVA","SEKERBURA","BAR ","POPKORN","ПЕЧЕНЬЕ","ШОКОЛАД","КОНФЕТ","ЧИПСЫ"),
    ShopCategory.DAIRY to listOf("SUD ","SUDU","MILK","PENDIR","CHEESE","QATIQ","KEFIR","AYRAN","YOQURT","YOGURT","KESMIK","XAMA","KAYMAQ","YUMURTA","EGG","MOLOKO","SMETANA","TVOROG","BRINZA","MOTAL","SUZME","ATILLA","PALSUD","ACTIVIA","DANONE","МОЛОКО","СЫР","КЕФИР","ЯЙЦ","ТВОРОГ"),
    ShopCategory.MEAT_FISH to listOf("TOYUQ","CHICKEN","KOLBASA","SOSISKA","SOSIS","BALIQ","FISH","MAL ETI","QOYUN","KIYMA","FARS","SALYAMI","VETCINA","TUNA","KURU","KREVET","DANA","QUZU","BUD ","FILE","ET ","SUCUK","SUJUK","КОЛБАС","КУРИЦ","МЯСО","РЫБА","ФАРШ"),
    ShopCategory.BAKERY to listOf("COREK","BREAD","BATON","LAVAS","BULKA","SIMIT","PIROJKI","TENDIR","XLEB","BULOCKA","KRUASAN","CROISSANT","LEPYOSKA","ХЛЕБ","БАТОН","ЛАВАШ"),
    ShopCategory.FRUIT_VEG to listOf("ALMA","APPLE","BANAN","POMIDOR","XIYAR","KARTOF","SOGAN","LIMON","PORTAGAL","NAR ","UZUM","KELEM","KOK ","MEYVE","TEREVEZ","GOYERTI","ARMUD","SAFTALI","ERIK","QARPIZ","YEMIS","MANDARIN","KIVI","BADIMCAN","BIBER","SARIMSAQ","GOBELEK","AVOKADO","ЯБЛОК","БАНАН","ПОМИДОР","ОГУР","КАРТОФ","ЛУК"),
    ShopCategory.READY to listOf("PIZZA","PITSA","DONER","BURGER","SENDVIC","SANDWICH","SALAT","QUTAB","DOLMA","PLOV","SUSHI","LAHMACUN","SHAURMA","ШАУРМА","ПИЦЦА"),
    ShopCategory.GROCERY to listOf("DUYU","RICE","MAKARON","PASTA","UN ","QARABASAQ","GRECKA","SEKER","DUZ ","YAG","OIL","SOUS","KETCUP","MAYONEZ","KONSERV","MERCI","NOXUD","LOBYA","YULAF","OVSYAN","BAL ","MURABBE","CEM ","DOSHIRAK","ROLTON","SPAQETTI","ЗЕРН","РИС","МАКАРОН","САХАР","СОЛЬ","МАСЛО","МУКА"),
)
/** The category guessed from an item name; unknown names count as groceries (food), the user can change it. */
fun categorize(name:String):ShopCategory {
    val n=" "+norm(name).replace(Regex("[^A-Z0-9А-ЯЁ&+]+")," ")+" "
    for((c,words) in keywords)if(words.any{w->n.contains(" "+w)||(w.length>=5&&n.contains(w))})return c
    return ShopCategory.GROCERY
}

// ── Spending ─────────────────────────────────────────────────────────────────────────────────────────────────────
data class MonthSpending(val month:YearMonth,val food:Double,val other:Double,val byCategory:Map<ShopCategory,Double>,val purchases:List<Purchase>)

fun monthSpending(purchases:List<Purchase>,month:YearMonth):MonthSpending {
    val list=purchases.filter{YearMonth.from(LocalDate.parse(it.date))==month}.sortedWith(compareByDescending<Purchase>{it.date}.thenByDescending{it.time?:""}.thenByDescending{it.instant})
    val by=list.flatMap{it.items}.groupBy{it.category}.mapValues{(_,v)->v.sumOf{it.total}}.filterValues{it>0}
    return MonthSpending(month,by.filterKeys{it.food}.values.sum(),by[ShopCategory.NON_FOOD]?:0.0,by,list)
}

/** Food spending of the last [count] months up to [month], oldest first. */
fun spendingTrend(purchases:List<Purchase>,month:YearMonth,count:Int=6):List<Pair<YearMonth,Double>> =
    (count-1 downTo 0).map{month.minusMonths(it.toLong())}.map{m->m to monthSpending(purchases,m).food}

/** The month's food budget against the spending so far: what is left and how much a day that allows. */
data class BudgetState(val budget:Double,val spent:Double,val daysLeft:Int) {
    val left:Double get() = budget-spent
    val under:Boolean get() = left>=0
    val perDay:Double get() = if(daysLeft>0)(left/daysLeft).coerceAtLeast(0.0) else 0.0
    val share:Float get() = if(budget<=0)1f else (spent/budget).toFloat().coerceIn(0f,1f)
}
fun budgetState(budget:Double,spent:Double,today:LocalDate,month:YearMonth):BudgetState {
    val daysLeft=when { month==YearMonth.from(today)->month.lengthOfMonth()-today.dayOfMonth+1; month.isAfter(YearMonth.from(today))->month.lengthOfMonth(); else->0 }
    return BudgetState(budget,spent,daysLeft)
}

/** "12.50 ₼" */
fun manat(x:Double):String = String.format(java.util.Locale.US,"%.2f",x)+" ₼"

/** Reading a receipt: downloading and recognising, ready for review, or failed (with the picture when it came). */
sealed interface ReceiptState {
    val fiscalId:String
    data class Loading(override val fiscalId:String):ReceiptState
    data class Ready(override val fiscalId:String,val parsed:ParsedReceipt,val image:ByteArray):ReceiptState
    data class Failed(override val fiscalId:String,val message:String,val image:ByteArray?=null):ReceiptState
}
