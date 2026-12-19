package az.healthchecker.domain

data class PhotoReading(val code:String?=null, val items:List<String> = emptyList(),
    val receipt:Boolean=false, val visual:String?=null,val label:LabelReading?=null,val alternatives:List<String> = emptyList())

private val ignoredLine=Regex("""(?i)^(итог[оа]?|всего|сумма|оплата|скидка|наличными|кассир|сдача|ндс|total|subtotal|change|cash|card|tax|vat|discount|cəmi|yekun|ödəniş|nağd|qalıq|ədv|vöen|kassa|azn|receipt|чек|http[s]?|www)\b""")
private val price=Regex("""\d+[.,]\d{2}\s*(?:₼|AZN|₽|руб\.?)?\s*$""",RegexOption.IGNORE_CASE)
private val numbers=Regex("""\s+(?:\d++(?:[.,]\d++)?\s*+(?:[xх×*]|кг|г|мл|шт|kg|ml|əd|g|l)?\s*+)++(?:₼|AZN|₽|руб\.?)?\s*$""",RegexOption.IGNORE_CASE)
private val bullets=Regex("""^\s*(?:\d{1,3}[.)]?\s+|[-•*]+)?\s*""")

fun interpretPhoto(code:String?, text:String, visual:String?=null):PhotoReading {
    val qr=code?.let { runCatching { parseQr(it) }.getOrNull() }
    val lines=text.take(12000).lineSequence().map { it.take(180).trim() }.filter { it.isNotEmpty() }.toList()
    val label=parseLabel(text)
    val receipt=(qr as? QrContent.Text)?.receipt==true || label==null && lines.count { price.containsMatchIn(it) }>=2 ||
        lines.any { ignoredLine.containsMatchIn(it.lowercase().replace('ё','е')) && price.containsMatchIn(it) }
    val items=lines.map { it.replace(bullets,"").replace(numbers,"").trim(' ','-','.',':','|') }
        .filter { it.count(Char::isLetter)>=2 && !ignoredLine.containsMatchIn(it.lowercase().replace('ё','е')) }
        .map { it.take(90) }.let{if(receipt)it else it.distinctBy(String::lowercase)}.take(60)
    return PhotoReading(code?.take(MAX_QR_TEXT_LENGTH),items,receipt,visual.takeUnless { receipt || label!=null },label.takeUnless{receipt})
}