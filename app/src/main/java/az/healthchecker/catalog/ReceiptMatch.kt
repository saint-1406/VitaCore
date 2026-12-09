package az.healthchecker.catalog
import az.healthchecker.domain.Food

/** Pack sizes, units and packaging words that say nothing about which food a receipt line is. */
private val RECEIPT_NOISE=setOf("q","qr","gr","g","kq","kg","ml","l","lt","sm","ed","eded","pc","pcs","pet","tnk","suse","qab","paket","dt","шт","кг","г","мл","л")

/**
 * Everyday Azerbaijani receipt words (folded like search: ə→e, ş→s, ç→c, ö→o, ü→u, ğ→g, ı→i) and the plain raw food in
 * the catalog each one means. Used when the line names a plain food rather than a branded product.
 */
private val GENERIC=mapOf(
    "pomidor" to "usda:170457","xiyar" to "usda:168409","kartof" to "usda:170026","kartoska" to "usda:170026","sogan" to "usda:170000",
    "yerkoku" to "usda:170393","kelem" to "usda:169975","biber" to "usda:170108","badimcan" to "usda:169228","sarimsaq" to "usda:169230",
    "alma" to "usda:171688","armud" to "usda:169118","banan" to "usda:173944","limon" to "usda:167746","portagal" to "usda:169097",
    "mandarin" to "usda:169105","nar" to "usda:169134","uzum" to "usda:174683","gilas" to "usda:171719","ciyelek" to "usda:167762",
    "erik" to "usda:169949","heyva" to "usda:168163","qarpiz" to "usda:167765","yemis" to "usda:169092",
    "yumurta" to "usda:171287","toyuq" to "usda:171077","hindusa" to "usda:171505","mal" to "usda:168608","qiyme" to "usda:168608",
    "quzu" to "usda:174370","qoyun" to "usda:174370","kolbasa" to "usda:172013","sosiska" to "local:typical-sosiski-store",
    "sud" to "local:typical-milk-2-5","kefir" to "local:typical-kefir-2-5","qatiq" to "usda:171284","kesmik" to "local:typical-tvorog-5",
    "smetana" to "local:typical-smetana-20","pendir" to "usda:173420","yag" to "usda:173430",
    "corek" to "usda:174924","lavas" to "local:typical-lavash-store","makaron" to "usda:169736","duyu" to "usda:168877","un" to "usda:169761",
    "seker" to "usda:169655","duz" to "usda:173468","bal" to "usda:169640","cay" to "usda:173227","qehve" to "usda:171890","su" to "usda:173647",
    "dondurma" to "local:typical-plombir","sokolad" to "local:typical-milk-chocolate","cips" to "fndds:2709422","qoz" to "usda:170187","findiq" to "usda:170581",
)

/** The words of a receipt line that can name a food: no sizes, units or numbers. */
fun receiptWords(name:String):List<String> = searchWords(name).filter{w->w.length>=2&&w.none(Char::isDigit)&&w !in RECEIPT_NOISE}

/** A food's own words for receipt matching: names and aliases, without the shop shelf text that follows an emoji in store aliases. */
class ReceiptEntry(val food:Food,val order:Int,val preferred:Boolean) {
    private val words=(searchWords(food.name)+searchWords(food.nameEn?:"")+food.aliases.flatMap{a->searchWords(a.takeWhile{c->!c.isSurrogate()&&c.code !in 0x2000..0x2BFF})}).toSet()
    fun has(term:String,stem:String):Boolean = words.any{it.startsWith(term)||stem!=term&&it.startsWith(stem)}
}

/**
 * The catalog food a receipt line most likely is.
 *  0. A line starting with an everyday Azerbaijani food word is that plain food, looked up by id with [generic].
 *  1. A product by brand: the line whole, then with trailing words dropped (receipt names lead with brand and product),
 *     at least two words, each starting a word of the food's names or aliases.
 *  2. Otherwise a plain food from an everyday Azerbaijani word in the line ("POMIDOR KG" → tomato), looked up by id with [generic].
 *  3. Otherwise a one-word line matched the same way as in 1.
 */
fun matchReceiptFood(name:String,entries:List<ReceiptEntry>,generic:(String)->Food?):Food? {
    val words=receiptWords(name)
    if(words.isEmpty())return null
    fun best(terms:List<String>):Food? {
        val stems=terms.map(::searchStem)
        return entries.filter{e->terms.indices.all{e.has(terms[it],stems[it])}}
            .minWithOrNull(compareBy({if(it.preferred)0 else 1},{it.food.name.length},{it.order}))?.food
    }
    // A line that starts with a plain food word ("TOYUQ FILE", "POMIDOR KG") is that food, not a product that mentions it.
    GENERIC[words[0]]?.let{id->generic(id)?.let{return it}}
    for(k in words.size downTo 2)best(words.take(k))?.let{return it}
    words.firstNotNullOfOrNull{GENERIC[it]}?.let{id->generic(id)?.let{return it}}
    return if(words.size==1&&words[0].length>=3)best(words) else null
}
