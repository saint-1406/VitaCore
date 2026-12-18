package az.healthchecker.domain
import kotlinx.serialization.Serializable

/**
 * What makes a food a pill: its form and what one unit (one capsule, one tablet) contains. A supplement is searched,
 * starred and logged like any other food; its diary entry counts units instead of grams and is shown as a pill.
 * [dose] is how many units the label says to take at once; [notes] are the label's warnings.
 */
@Serializable data class Supplement(val form:MedForm=MedForm.TABLET,val substances:List<ActiveSubstance> = emptyList(),val dose:Double=1.0,
    val kind:MedKind=MedKind.VITAMIN,val notes:String="")

/** One unit's weight in grams, the portion every supplement carries first. */
val Food.unitGrams:Double get() = portions.firstOrNull()?.grams?:1.0
/** How many capsules or tablets an entry is. */
fun DiaryEntry.units():Double = if(quantity.unit==Measure.PIECES)quantity.value else requireNotNull(grams)/(quantity.portionGrams?:1.0)
/** The quantity of [units] pills of [food]. */
fun pillQuantity(food:Food,units:Double):Quantity = Quantity(units,Measure.PIECES,food.unitGrams)

/** A substance summed over the day: "Vitamin D 10 mcg" from two products. */
data class SubstanceTotal(val name:String,val amount:Double,val unit:StrengthUnit,val products:Int)
/** Each named substance with a known amount, summed over the day's pill entries; same name and unit add up. */
fun substanceTotals(entries:List<DiaryEntry>):List<SubstanceTotal> =
    entries.mapNotNull{e->e.supplement?.let{e to it}}.flatMap{(e,s)->s.substances.filter{it.amount!=null}.map{Triple(it,it.amount!!*e.units(),e.foodId)}}
        .groupBy{(s,_,_)->s.name.trim().lowercase()+"|"+s.unit}
        .map{(_,list)->SubstanceTotal(list.first().first.name.trim(),list.sumOf{it.second},list.first().first.unit,list.map{it.third}.distinct().size)}
        .sortedWith(compareByDescending<SubstanceTotal>{it.products}.thenBy{it.name.lowercase()})

/** The day's pills: one line per product with the units taken. */
data class PillDay(val foodId:String,val name:String,val units:Double,val times:Int)
fun pillsOn(entries:List<DiaryEntry>):List<PillDay> = entries.filter{it.supplement!=null}.groupBy{it.foodId}
    .map{(id,list)->PillDay(id,list.first().name,list.sumOf{it.units()},list.size)}

/** Supplements taken in the last [days] days, most recent first: the diary offers them as one-tap "Taken" buttons. */
fun UserSnapshot.recentSupplements(today:String,days:Int=45):List<String> {
    val from=java.time.LocalDate.parse(today).minusDays(days.toLong()).toString()
    return entries.filter{it.supplement!=null&&it.localDate>=from&&it.localDate<=today}.sortedByDescending{it.instant}.map{it.foodId}.distinct()
}

private fun s(name:String,amount:Double,unit:StrengthUnit=StrengthUnit.MG)=ActiveSubstance(name,amount,unit)
private val MCG=StrengthUnit.MCG

/**
 * Supplements the app knows from their labels. Ids start with "supp:"; they live next to the food catalog and are
 * found by search, by the "Vitamins" shelf and by barcode.
 */
val SUPPLEMENT_CATALOG:List<Food> = listOf(
    // 90 capsules, 166.5 g: 1.85 g each; 1.2 g of fish oil ≈ 11 kcal, the gelatine shell ≈ 0.5 g of protein.
    Food("supp:grassberg-omega3-premium-1200","Grassberg Omega-3 Premium 1200 мг",listOf("омега 3 рыбий жир fish oil omega grassberg граcсберг"),
        Nutrients(692.0,27.0,64.9,0.0,0.0),listOf(Portion("Капсула",1.85,"Capsule")),source="Этикетка Grassberg",nameEn="Grassberg Omega-3 Premium 1200 mg",
        sourceEn="Grassberg label",barcode="05060244091726",category=FoodCategory.SUPPLEMENTS.id,
        supplement=Supplement(MedForm.CAPSULE,listOf(s("Концентрат рыбьего жира",1200.0),s("Омега-3: EPA (эйкозапентаеновая)",420.0),s("Омега-3: DHA (докозагексаеновая)",300.0)),1.0,MedKind.SUPPLEMENT,
            "1 капсула в день, запивая водой. Не превышать суточную дозу. При беременности, болезни или приёме лекарств — посоветоваться с врачом.")),
    // 40 capsules, 44.1 g: 1.1 g each; the label gives no energy, it is negligible.
    Food("supp:doppelherz-glucosamin-curcuma","Doppelherz aktiv Глюкозамин 1000 + Куркума + витамин C",listOf("доппельгерц доппельхерц глюкозамин хондроитин куркума суставы doppelherz glucosamin curcuma"),
        Nutrients(0.0,0.0,0.0,0.0,0.0),listOf(Portion("Капсула",1.1,"Capsule")),source="Этикетка Doppelherz",nameEn="Doppelherz aktiv Glucosamine 1000 + Curcuma + Vitamin C",
        sourceEn="Doppelherz label",category=FoodCategory.SUPPLEMENTS.id,
        supplement=Supplement(MedForm.CAPSULE,listOf(s("Витамин C",40.0),s("Витамин E",6.0),s("Марганец",0.5),s("Магний",30.0),s("Витамин D",2.5,MCG),s("Медь",0.15),
            s("Селен",15.0,MCG),s("Цинк",2.5),s("Глюкозамина сульфат",500.0),s("Хондроитина сульфат",75.0),s("Экстракт куркумы",75.0),s("Куркумин",3.7)),2.0,MedKind.SUPPLEMENT,
            "2 капсулы в день, не разжёвывая, с жидкостью. Содержит креветки (глюкозамин) и говяжий желатин. При нарушенной толерантности к глюкозе — следить за сахаром; при приёме антикоагулянтов — только после врача. От 3,5 мг цинка в день не принимать другие добавки с цинком. Не для беременных, кормящих, детей и подростков.")),
    // 30 depot tablets; the label gives neither weight nor energy, 1.5 g is a typical tablet.
    Food("supp:doppelherz-system-fur-sie","Doppelherz system Für Sie — витамины и минералы для женщин",listOf("доппельгерц доппельхерц мультивитамины для женщин фюр зи doppelherz fur sie für sie multivitamin a-z"),
        Nutrients(0.0,0.0,0.0,0.0,0.0),listOf(Portion("Таблетка",1.5,"Tablet")),source="Этикетка Doppelherz",nameEn="Doppelherz system Für Sie — vitamins and minerals for women",
        sourceEn="Doppelherz label",category=FoodCategory.SUPPLEMENTS.id,
        supplement=Supplement(MedForm.TABLET,listOf(s("Кальций",320.0),s("Магний",100.0),s("Витамин C",120.0),s("Экстракт клюквы",100.0),s("Витамин E",16.0),s("Коллаген гидролизат",30.0),
            s("Арония, порошок сока",30.0),s("Железо",7.5),s("Ниацин (B3)",16.0),s("Пантотеновая кислота (B5)",6.0),s("Витамин B12",6.0,MCG),s("Цинк",5.0),s("Витамин A",400.0,MCG),
            s("Марганец",1.0),s("Витамин B6",1.82),s("Витамин D",5.0,MCG),s("Витамин B2",1.82),s("Витамин B1",1.43),s("Медь",0.5),s("Витамин K",24.5,MCG),s("Фолиевая кислота",300.0,MCG),
            s("Йод",100.0,MCG),s("Хром",20.0,MCG),s("Биотин",100.0,MCG),s("Селен",27.5,MCG),s("Молибден",25.0,MCG)),1.0,MedKind.VITAMIN,
            "1 таблетка в день во время еды. Не превышать суточную дозу. При беременности, болезни или приёме лекарств — посоветоваться с врачом."))
)

fun validateSupplement(s:Supplement) {
    require(s.substances.size<=40&&s.substances.all{it.name.isNotBlank()&&it.name.length<=200&&(it.amount==null||it.amount.isFinite()&&it.amount>0&&it.amount<=1_000_000)}){tr("Проверьте состав","Check the ingredients")}
    require(s.dose.isFinite()&&s.dose>0&&s.dose<=100){tr("Проверьте, сколько принимать за раз","Check the amount per dose")}
    require(s.notes.length<=2000){tr("Слишком длинный текст","The text is too long")}
}
