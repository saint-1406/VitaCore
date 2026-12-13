package az.healthchecker.domain
import kotlinx.serialization.Serializable
import java.time.LocalDate

/**
 * Purchases saved by the Shopping tab of 1.33–1.36. The tab is gone (receipts could not be read reliably), but saved
 * purchases stay in the database and in backups (schema 13–14) so nothing the user saved is lost.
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

/** "12.50 ₼" */
fun manat(x:Double):String = String.format(java.util.Locale.US,"%.2f",x)+" ₼"
