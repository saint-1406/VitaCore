@file:OptIn(ExperimentalSerializationApi::class)
package az.healthchecker.domain
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
// Fields added after schema 2 are written only when set, so older records keep their exact shape.
@Serializable data class Nutrients(val kcal: Double? = null, val protein: Double? = null, val fat: Double? = null, val carbs: Double? = null, @EncodeDefault(EncodeDefault.Mode.NEVER) val fiber: Double? = null)
@Serializable data class Portion(val name: String, val grams: Double, @EncodeDefault(EncodeDefault.Mode.NEVER) val nameEn: String? = null)
/**
 * [name] is Russian, [nameEn] the English name of catalog foods; the user's own foods have one name. [common] marks everyday catalog foods.
 * [hidden] catalog foods (rare meat cuts, baby food…) are not offered by search but still resolve by id for older records.
 */
@Serializable data class Food(val id: String, val name: String, val aliases: List<String> = emptyList(), val per100g: Nutrients, val portions: List<Portion> = emptyList(), val density: Double? = null, val source: String = "Пользователь", val isWater: Boolean = false, val recipe: Recipe? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val nameEn: String? = null, @EncodeDefault(EncodeDefault.Mode.NEVER) val sourceEn: String? = null, @EncodeDefault(EncodeDefault.Mode.NEVER) val common: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val barcode:String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val productPhoto:String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val hidden:Boolean = false,
    /** Shelf in the food search ([FoodCategory.id]); catalog foods only. */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val category:String? = null,
    /** Set for vitamins and supplements: logged in capsules or tablets and shown as a pill (schema 15). */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val supplement:Supplement? = null,
    /** Official values per menu serving. No conversion to mass without a published weight. */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val perServing:Nutrients? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val servingMl:Double? = null)
val Food.labelNutrition get() = perServing ?: per100g
@Serializable enum class Measure { GRAMS, PIECES, ML, SERVINGS }
@Serializable data class Quantity(val value: Double, val unit: Measure, val portionGrams: Double? = null)
data class CalculatedPortion(val grams: Double?, val nutrients: Nutrients)
/** Every nutrient multiplied; an unknown value stays unknown. */
fun Nutrients.times(k:Double):Nutrients = Nutrients(kcal?.times(k),protein?.times(k),fat?.times(k),carbs?.times(k),fiber?.times(k))
