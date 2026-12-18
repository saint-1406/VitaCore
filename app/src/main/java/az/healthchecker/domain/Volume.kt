package az.healthchecker.domain
import java.util.Locale

/*
 * Millilitres for drinks. The catalog rarely states a density, but most drinks list volume portions with their weight
 * ("1 can (12 fl oz)" = 368 g); those give grams per millilitre. Ready drinks with no such portion are taken as
 * water-like (1 g/ml, within a few percent for juice, soda, milk or beer). Powders and dry mixes get no millilitres.
 */
private const val FL_OZ_ML=29.5735
private val ML=Regex("(\\d+(?:[.,]\\d+)?)\\s*ml\\b")
private val FL_OZ=Regex("(?:(\\d+(?:[.,]\\d+)?)\\s*)?fl\\.?\\s*oz\\b")
// Weighed with ice, drained or as a dosing guide (grams of powder per ounce of drink): not the drink's own weight.
private val NOT_THE_DRINK=Regex("with ice|со льдом|drained|без жидкости|guideline|обычная порция на")
private val POWDER=Regex("powder|порош|dry mix|сухая смесь|сухой смес|not reconstituted|undiluted|неразбавл|leaves|листов|beans|зёрн|зерн|granules|гранул")
private val PREPARED=Regex("prepared|made with|(?<!not )reconstituted|(?<!un)diluted|приготовлен|(?<!не)разбавлен|разведён|на воде|на молоке|ready-to-drink|готов")
private val DRINK_SHELVES=setOf(FoodCategory.DRINKS.id,FoodCategory.COFFEE.id,FoodCategory.ALCOHOL.id)

/** Millilitres in a portion named in a volume, or null when its name gives no volume. */
fun portionMl(p:Portion):Double? {
    val name=listOfNotNull(p.nameEn,p.name).joinToString(" ").lowercase(Locale.ROOT)
    if(NOT_THE_DRINK.containsMatchIn(name))return null
    ML.find(name)?.let{return it.groupValues[1].replace(',','.').toDoubleOrNull()}
    // Russian names: "(355 мл)".
    Regex("(\\d+(?:[.,]\\d+)?)\\s*мл").find(name)?.let{return it.groupValues[1].replace(',','.').toDoubleOrNull()}
    FL_OZ.find(name)?.let{m->val n=m.groupValues[1].takeIf{it.isNotEmpty()}?.replace(',','.')?.toDoubleOrNull()?:1.0;return n*FL_OZ_ML}
    if(Regex("жидк\\.?\\s*унци").containsMatchIn(name))return FL_OZ_ML
    return null
}

private fun Food.lowerNames()=listOfNotNull(nameEn,name).joinToString(" ").lowercase(Locale.ROOT)
private fun Food.powderLike():Boolean {val n=lowerNames();return POWDER.containsMatchIn(n)&&!PREPARED.containsMatchIn(n)}

/** Grams per millilitre from the food's volume portions, or null; implausible readings (a powder dose) are skipped. */
fun densityFromPortions(food:Food):Double? {
    val readings=food.portions.mapNotNull{p->portionMl(p)?.takeIf{it>0}?.let{p.grams/it}}.filter{it in 0.6..1.6}.sorted()
    return readings.takeIf{it.isNotEmpty()}?.get(readings.size/2)
}

/** The food with a density whenever it can honestly be measured in millilitres. */
fun Food.withVolume():Food {
    if(perServing!=null||density!=null||recipe!=null)return this
    val d=densityFromPortions(this)?:if(category in DRINK_SHELVES&&!powderLike())1.0 else null
    return if(d==null)this else copy(density=d)
}

/** A drink opens in millilitres: water, catalog drinks, and the user's own or scanned foods given in millilitres. */
val Food.isDrink:Boolean get()=density!=null&&(isWater||category==null||category in DRINK_SHELVES&&!powderLike())

/** Usual serving of a drink in millilitres: a glass, can or bottle when listed, otherwise its first portion, else 250. */
fun servingMl(food:Food):Double {
    val d=food.density?:return 250.0
    val ml=food.portions.map{p->portionMl(p)?:p.grams/d}
    return ml.firstOrNull{it in 100.0..600.0}?:ml.firstOrNull()?:250.0
}
