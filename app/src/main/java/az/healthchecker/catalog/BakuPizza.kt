package az.healthchecker.catalog

import az.healthchecker.domain.Food
import az.healthchecker.domain.Portion
import java.text.Normalizer

/** Menu names and diameters from papajohns.az/en/menu and pizzamizza.az.
 * Dodo uses only classic 30 cm products with a weight on dodopizza.az/baku/product/.
 * Nutrition is a USDA FNDDS restaurant pizza analogue, never a restaurant claim.
 */
private enum class Chain(val title:String, val keywords:String) {
    PAPA("Papa Johns", "папа джонс пападжонс papa jons papa john's papajohns"),
    MIZZA("Pizza Mizza", "пицца мицца мизза пиццамицца pizzamizza pizza miza"),
    DODO("Додо Пицца", "додопицца dodo pizza dodopizza")
}

private enum class Style(val reference:Int, val typicalGrams:Int) {
    Cheese(2708616, 500), Pepperoni(2708640, 550), Veg(2708627, 550),
    Meat(2708651, 600), Mixed(2708664, 600)
}

internal fun bakuPizzas(foods:List<Food>):List<Food> {
    val profiles=Style.entries.associateWith { style ->
        foods.first { it.id=="fndds:"+style.reference }.per100g
    }
    return buildList {
        fun item(chain:Chain, title:String, ru:String, style:Style, vararg sizes:Int, weight:Int?=null) {
            val slug=Normalizer.normalize(title.lowercase().replace('ə','e').replace('ı','i').replace('с','c'), Normalizer.Form.NFD)
                .replace(Regex("\\p{M}"),"").replace(Regex("[^a-z0-9]+"),"-").trim('-')
            for(cm in sizes) {
                // Scale the typical cooked mass by area. Slice count is a suggested cut.
                val grams=weight ?: (style.typicalGrams*cm*cm+450)/900
                val cuts=when { cm<=17 -> 4; cm<=25 -> 6; else -> 8 }
                val brand=if(chain==Chain.DODO)"Dodo Pizza" else chain.title
                val mass=if(weight==null)"Вес примерный" else "Вес из меню, традиционное тесто"
                val massEn=if(weight==null)"Estimated weight" else "Menu weight, classic crust"
                add(Food(
                    id="local:pizza-"+chain.name.lowercase()+"-"+slug+"-"+cm,
                    name="Пицца $ru · ${chain.title} · $cm см",
                    nameEn="$title · $brand · $cm cm",
                    aliases=listOf(chain.keywords,"pizza пицца Баку Bakı Baku ${cm}см ${cm}cm",title),
                    category="fastfood", common=cm==30, per100g=profiles.getValue(style),
                    portions=listOf(Portion("Вся пицца",grams.toDouble(),"Whole pizza"),
                        Portion("Кусок (1/$cuts)",grams.toDouble()/cuts,"Slice (1/$cuts)")),
                    source="$mass. КБЖУ и клетчатка по аналогу USDA FNDDS ${style.reference}. Проверьте размер куска.",
                    sourceEn="$massEn. Estimated nutrition from USDA FNDDS ${style.reference}. Check your slice size."
                ))
            }
        }
        item(Chain.PAPA, "Hot N Spicy", "Хот энд Спайси", Style.Mixed, 17, 23, 30, 35)
        item(Chain.PAPA, "Spicy Garden Special", "Острый Гардэн Спешл", Style.Veg, 17, 23, 30, 35)
        item(Chain.PAPA, "Double Cheeseburger", "Двойной чизбургер", Style.Mixed, 23, 30, 35)
        item(Chain.PAPA, "Chicken Ranch", "Чикен Ранч", Style.Mixed, 17, 23, 30, 35)
        item(Chain.PAPA, "American Hot", "Американ Хот", Style.Mixed, 17, 23, 30, 35)
        item(Chain.PAPA, "Marinera", "Маринера", Style.Veg, 17, 23, 30, 35)
        item(Chain.PAPA, "Classic Pepperoni", "Классическая пепперони", Style.Pepperoni, 17, 23, 30, 35)
        item(Chain.PAPA, "Spicy Chicken Ranch", "Острый Чикен Ранч", Style.Mixed, 17, 23, 30, 35)
        item(Chain.PAPA, "Hawaiian", "Гавайская", Style.Mixed, 17, 23, 30, 35)
        item(Chain.PAPA, "All The Meats", "Мясная", Style.Meat, 23, 30, 35)
        item(Chain.PAPA, "Carnival", "Карнавал", Style.Mixed, 23, 30, 35)
        item(Chain.PAPA, "Crispy Cheese Chicken Ranch", "Сырная Чикен Ранч", Style.Mixed, 23, 30, 35)
        item(Chain.PAPA, "Spicy Italian", "Острая итальянская", Style.Mixed, 23, 30, 35)
        item(Chain.PAPA, "Margherita", "Маргарита", Style.Cheese, 17, 23, 30, 35)
        item(Chain.PAPA, "Super Papas", "Супер Папас", Style.Mixed, 23, 30, 35)
        item(Chain.PAPA, "Crispy Cheese Pepperoni", "Сырная пепперони", Style.Pepperoni, 23, 30, 35)
        item(Chain.PAPA, "All the Meats BBQ", "Мясная BBQ", Style.Meat, 23, 30, 35)
        item(Chain.PAPA, "Little Italy", "Маленькая Италия", Style.Mixed, 23, 30, 35)
        item(Chain.PAPA, "Chicken Buffalo", "Цыплёнок Баффало", Style.Meat, 23, 30, 35)
        item(Chain.PAPA, "Papa Mix", "Папа Микс", Style.Mixed, 35)
        item(Chain.PAPA, "Chicken Cheeseburger", "Куриный чизбургер", Style.Mixed, 23, 30, 35)
        item(Chain.PAPA, "Crispy Cheese Spicy Italian", "Сырная острая итальянская", Style.Mixed, 23, 30, 35)
        item(Chain.PAPA, "Cheddar Chicken Club", "Чеддер Чикен Клаб", Style.Meat, 23, 30, 35)
        item(Chain.PAPA, "4 Cheese", "Четыре сыра", Style.Cheese, 23, 30, 35)
        item(Chain.PAPA, "Mushroom Pizza", "Грибная", Style.Veg, 23, 30, 35)
        item(Chain.PAPA, "Greek", "Греческая", Style.Veg, 23, 30, 35)
        item(Chain.PAPA, "Grill Chicken Parmesan", "Курица гриль и пармезан", Style.Meat, 17, 23, 30, 35)
        item(Chain.PAPA, "New Orleans", "Новый Орлеан", Style.Mixed, 23, 30, 35)
        item(Chain.PAPA, "Cheddar Double Burger", "Чеддер Дабл Бургер", Style.Mixed, 23, 30, 35)
        item(Chain.PAPA, "Crispy 4 Сheese", "Хрустящие четыре сыра", Style.Cheese, 23, 30, 35)
        item(Chain.PAPA, "Chicken Parmesan", "Курица и пармезан", Style.Meat, 23, 30, 35)
        item(Chain.PAPA, "Western BBQ", "Вестерн BBQ", Style.Mixed, 17, 23, 30, 35)
        item(Chain.PAPA, "Garden Special", "Гардэн Спешл", Style.Veg, 17, 23, 30, 35)
        item(Chain.PAPA, "Mexican", "Мексиканская", Style.Mixed, 17, 23, 30, 35)
        item(Chain.PAPA, "Chicken BBQ", "Курица BBQ", Style.Meat, 17, 23, 30, 35)
        item(Chain.PAPA, "Rustic", "Деревенская", Style.Mixed, 17, 23, 30, 35)
        item(Chain.MIZZA, "Marqarita", "Маргарита", Style.Cheese, 25, 30, 35)
        item(Chain.MIZZA, "Vegetarian", "Вегетарианская", Style.Veg, 25, 30, 35)
        item(Chain.MIZZA, "Fungi Kon Pollo", "Фунги кон Полло", Style.Mixed, 25, 30, 35)
        item(Chain.MIZZA, "Havay", "Гавайская", Style.Mixed, 25, 30, 35)
        item(Chain.MIZZA, "Texas", "Техас", Style.Mixed, 25, 30, 35)
        item(Chain.MIZZA, "Klassiko", "Классико", Style.Mixed, 25, 30, 35)
        item(Chain.MIZZA, "Salyami", "Салями", Style.Meat, 25, 30, 35)
        item(Chain.MIZZA, "Mista", "Миста", Style.Mixed, 25, 30, 35)
        item(Chain.MIZZA, "Çiken Strips", "Чикен Стрипс", Style.Meat, 25, 30, 35)
        item(Chain.MIZZA, "Meksikana", "Мексиканская", Style.Mixed, 25, 30, 35)
        item(Chain.MIZZA, "Volkano", "Вулкано", Style.Mixed, 25, 30, 35)
        item(Chain.MIZZA, "Beş Pendir", "Пять сыров", Style.Cheese, 25, 30, 35)
        item(Chain.MIZZA, "Dörd Fəsil", "Четыре сезона", Style.Mixed, 30)
        item(Chain.MIZZA, "Sezar", "Цезарь", Style.Mixed, 25, 30, 35)
        item(Chain.MIZZA, "Pepperoni", "Пепперони", Style.Pepperoni, 25, 30, 35)
        item(Chain.MIZZA, "Amerikana", "Американа", Style.Mixed, 25, 30, 35)
        item(Chain.MIZZA, "Delyuks", "Делюкс", Style.Mixed, 25, 30, 35)
        item(Chain.MIZZA, "Tonno", "Тонно с тунцом", Style.Mixed, 25, 30, 35)
        item(Chain.MIZZA, "Mit Lovers", "Мясная", Style.Meat, 25, 30, 35)
        item(Chain.MIZZA, "Meqa Miks", "Мега Микс", Style.Mixed, 25, 30, 35)
        item(Chain.DODO, "Pepperoni", "Пепперони", Style.Pepperoni, 30, weight=550)
        item(Chain.DODO, "Marqarita", "Маргарита", Style.Cheese, 30, weight=590)
        item(Chain.DODO, "Ranç toyuq", "Цыплёнок Ранч", Style.Mixed, 30, weight=610)
        item(Chain.DODO, "Pepperoni Freş", "Пепперони Фреш", Style.Mixed, 30, weight=590)
        item(Chain.DODO, "Pesto toyuq", "Цыплёнок Песто", Style.Mixed, 30, weight=610)
        item(Chain.DODO, "Burger Pizza", "Бургер", Style.Mixed, 30, weight=630)
        item(Chain.DODO, "Krevetli blu çiz", "Креветки и блю чиз", Style.Mixed, 30, weight=520)
        item(Chain.DODO, "Pendirli", "Сырная", Style.Cheese, 30, weight=470)
        item(Chain.DODO, "Dodo", "Додо", Style.Mixed, 30, weight=720)
        item(Chain.DODO, "Pendirli toyuq", "Сырный цыплёнок", Style.Meat, 30, weight=620)
        item(Chain.DODO, "Arriva!", "Аррива", Style.Mixed, 30, weight=570)
        item(Chain.DODO, "Cahar Fəsil", "Четыре сезона", Style.Mixed, 30, weight=610)
        item(Chain.DODO, "Barbekü toyuq", "Цыплёнок барбекю", Style.Mixed, 30, weight=620)
        item(Chain.DODO, "Havay", "Гавайская", Style.Mixed, 30, weight=590)
        item(Chain.DODO, "Diablo", "Диабло", Style.Mixed, 30, weight=680)
    }
}
