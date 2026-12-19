package az.healthchecker.domain

/** OCR is a draft. Keep values in their printed units until the user checks the basis. */
data class LabelReading(val name:String, val nutrients:Nutrients, val amount:Double?, val liquid:Boolean)

private val servingBasis=Regex("""(?:на|per|hər|порци[яию]|serving(?: size)?|porsiya|ценност[ьи]|nutrition|dəyəri)\s*[:(]?\s*(\d{1,4}(?:[.,]\d+)?)\s*(мл|ml|г|g|q(?:r)?)\b""", RegexOption.IGNORE_CASE)
private val hundred=Regex("""\b(100)\s*(мл|ml|г|g|q(?:r)?)\b""", RegexOption.IGNORE_CASE)
private val portionWord=Regex("""порци|serving|porsiya""", RegexOption.IGNORE_CASE)
private val macro=Regex("""(?<![\p{L}])(?:бел(?:ок|ки|ков)|proteins?|zülal(?:lar)?|zulal|жир(?:ы|ов)?|(?:total )?fats?|yağ(?:lar)?|yag|углевод(?:ы|ов)?|(?:total )?carb(?:ohydrate)?s?|karbohidrat(?:lar)?|клетчатка|пищевые волокна|fib(?:re|er)|lif)(?!\p{L})""", RegexOption.IGNORE_CASE)
private val energy=Regex("""(\d+(?:[.,]\d+)?)\s*(?:ккал|kcal|kkal|calories)\b""", RegexOption.IGNORE_CASE)
private val energyFirst=Regex("""\b(?:ккал|kcal|kkal|calories)\s*[:–—-]?\s*(\d+(?:[.,]\d+)?)""", RegexOption.IGNORE_CASE)
private val heading=Regex("""пищевая ценность|энергет|состав|хранить|срок год|масса|изготов|упаков|ценност|nutri|ingredient|serving|net weight|energy|calorie|qida|tərkib|enerji|saturated|насыщен|сахар|sugar|doymuş|соль|salt|кдж|kj\b""", RegexOption.IGNORE_CASE)
private fun String.decimal()=replace(',','.').toDoubleOrNull()

fun parseLabel(raw:String):LabelReading? {
    val lines=raw.take(12000).lineSequence().map{it.take(240).trim()}.filter{it.isNotEmpty()}.toList()
    val text=lines.joinToString("\n")
    val bases=servingBasis.findAll(text).toList().ifEmpty{hundred.findAll(text).toList()}
    val basis=bases.firstOrNull()
    val multiple=bases.map{it.groupValues.drop(1).map(String::lowercase)}.distinct().size>1 ||
        lines.any { line ->
            val serving=portionWord.find(line)
            val unit=hundred.find(line)
            serving!=null && unit!=null && serving.range.first>unit.range.first
        }
    val amounts=List(5){mutableSetOf<Double>()}
    for((i,line) in lines.withIndex()){
        val kcal=energy.findAll(line).toList().ifEmpty{energyFirst.findAll(line).toList()}
        for(m in kcal)m.groupValues[1].decimal()?.let{amounts[0]+=it}
        val fields=macro.findAll(line).toList()
        fields.forEachIndexed { j,m ->
            val before=line.substring(0,m.range.first).lowercase()
            if(Regex("""saturated\s*$|насыщенн[а-я]*\s*$|trans\s*$|doymuş\s*$""", RegexOption.IGNORE_CASE).containsMatchIn(before))return@forEachIndexed
            val index=when(m.value.lowercase().removePrefix("total ").first()){
                'б','p','z'->1
                'у','c','k'->3
                'к','l'->4
                else->if(m.value.startsWith("fi",true))4 else 2
            }
            val rest=line.substring(m.range.last+1,fields.getOrNull(j+1)?.range?.first?:line.length)
            val tail=if(rest.isBlank() && fields.size==1)lines.getOrNull(i+1).orEmpty() else rest
            val value=Regex("""^\s*(?:\([gгq]\)|[, ]+[gгq]\b)?\s*[:|–—-]?\s*(\d+(?:[.,]\d+)?)(?![\d.,]|\s*(?:%|mg|мг|kcal|ккал))""", RegexOption.IGNORE_CASE).find(tail)
            if(value!=null && !tail.contains('<') && !Regex("""\d\s*[gгq]?\s+\d+(?:[.,]\d+)?\s*[gгq]\b""", RegexOption.IGNORE_CASE).containsMatchIn(tail)){
                value.groupValues[1].decimal()?.let{amounts[index]+=it}
            }
        }
    }
    if(amounts.count{it.isNotEmpty()}<2 && amounts[0].isEmpty())return null
    val name=lines.takeWhile{!heading.containsMatchIn(it) && !macro.containsMatchIn(it) && !energy.containsMatchIn(it)}
        .firstOrNull{it.count(Char::isLetter)>=3 && !servingBasis.containsMatchIn(it)}?.take(120).orEmpty()
    fun field(i:Int)=amounts[i].singleOrNull()?.takeUnless{multiple}
    return LabelReading(name,Nutrients(field(0),field(1),field(2),field(3),field(4)),
        basis?.groupValues?.get(1)?.decimal()?.takeUnless{multiple},
        basis?.groupValues?.get(2)?.lowercase() in listOf("ml","мл"))
}

fun labelPerHundred(label:Nutrients,amount:Double):Nutrients {
    require(amount.isFinite() && amount>0 && amount<=100000)
    val n=label.times(100/amount)
    require(n.kcal!=null && n.kcal in 0.0..1000.0 &&
        listOfNotNull(n.protein,n.fat,n.carbs,n.fiber).all{it in 0.0..100.0} &&
        listOfNotNull(n.protein,n.fat,n.carbs).sum()<=102.0){
        tr("Проверьте КБЖУ и размер порции","Check nutrition and serving size")
    }
    return n
}
