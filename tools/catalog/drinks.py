"""Drinks sold in Azerbaijan that the catalog lacked: soft and energy drinks, local beers, semi-sweet wines and cocktails.

Values are per 100 ml and the density is taken as 1 g/ml, so a logged 330 ml can matches its label exactly.
- Beers of Carlsberg Azerbaijan (Xırdalan, Tuborg, Carlsberg, Afsana, Kul Ice, 1664) carry the figures printed on
  carlsbergazerbaijan.az product pages (read 2026-11-29); a field the page does not print stays unknown.
- Soft and energy drinks carry label figures found for the region (Coca-Cola Türkiye for Schweppes, Migros Türkiye for
  7UP, Open Food Facts and retailer labels for the rest). Recipes differ between countries, so the card says so.
- Semi-sweet wines are estimates from typical strength and sugar: kcal = ABV × 0.789 × 7 + sugar × 4.
- Cocktails are modelled from catalog ingredients in a standard bar recipe (ml); liqueurs missing from the catalog are
  estimated the same way as the wines.

Run: python tools/catalog/drinks.py  (writes tools/catalog/drinks-foods.json, read by build_catalog.py)
"""
import json
from pathlib import Path

HERE = Path(__file__).parent
CATALOG = HERE.parent.parent / 'app/src/main/assets/catalog/foods.json'
KEYS = ('kcal', 'protein', 'fat', 'carbs', 'fiber')

def alcohol_kcal(abv, sugar):
    return round(abv * 0.789 * 7 + sugar * 4, 1)

def per(kcal, carbs=None, protein=None, fat=0.0):
    return {'kcal': kcal, 'protein': protein, 'fat': fat, 'carbs': carbs, 'fiber': None if carbs is None else 0.0}

def glass(*ml):
    return [{'name': f'{n} мл', 'nameEn': f'{n} ml', 'grams': n} for n in ml]

CAN, BOTTLE = (('Банка 330 мл', 'Can 330 ml', 330), ('Бутылка 500 мл', 'Bottle 500 ml', 500))
def portions(*items):
    return [{'name': ru, 'nameEn': en, 'grams': g} for ru, en, g in items]

CARLSBERG_AZ = ('Carlsberg Azerbaijan, страница продукта на carlsbergazerbaijan.az (на 100 мл, прочитано 29.11.2026). Поля, которых нет на странице, не заполнены.',
                'Carlsberg Azerbaijan product page on carlsbergazerbaijan.az (per 100 ml, read 2026-11-29). Fields the page does not print are left empty.')
def regional(ru, en):
    return (f'Этикетка: {ru} Рецептура в разных странах отличается — точнее отсканировать штрихкод своей банки.',
            f'Label: {en} The recipe differs between countries; scanning your can\'s barcode is more precise.')

def cci_az(ru, en):
    return (f'Coca-Cola Азербайджан, coca-cola.com/az (на 100 мл, прочитано 09.12.2026): {ru}',
            f'Coca-Cola Azerbaijan, coca-cola.com/az (per 100 ml, read 2026-12-09): {en}')
SODA = portions(CAN, BOTTLE, ('Бутылка 1 л', 'Bottle 1 l', 1000))

# (id, Russian, English, search words, per 100 ml, portions, (source ru, en))
LABELLED = [
    # Coca-Cola Azerbaijan: Coca-Cola, Fanta and Sprite with the figures printed on coca-cola.com/az
    ('drink-coca-cola', 'Газировка Coca-Cola', 'Coca-Cola', 'кока-кола кока кола coca cola coca-cola кокакола coke кола cola qazlı içki', per(42.0, 10.6, 0.0),
     SODA, cci_az('Coca-Cola.', 'Coca-Cola.')),
    ('drink-coca-cola-zero', 'Газировка Coca-Cola Zero без сахара', 'Coca-Cola Zero Sugar', 'кока-кола кока кола зеро без сахара coca cola zero şəkərsiz coke zero кола cola', per(0.2, 0.0, 0.0),
     SODA, cci_az('Coca-Cola Şəkərsiz (без сахара), энергия на странице 0,2.', 'Coca-Cola Şəkərsiz (zero sugar); the page prints energy as 0.2.')),
    ('drink-fanta-orange', 'Газировка Fanta апельсин', 'Fanta Orange', 'фанта fanta апельсин апельсиновая portağal orange', per(32.3, 7.8, 0.0),
     SODA, cci_az('Fanta Portağal.', 'Fanta Portağal (orange).')),
    ('drink-fanta-exotic', 'Газировка Fanta Экзотик', 'Fanta Exotic', 'фанта fanta экзотик exotic ekzotik тропик', per(26.0, 6.4, 0.0),
     SODA, cci_az('Fanta Ekzotik.', 'Fanta Ekzotik (exotic).')),
    ('drink-fanta-duchess', 'Газировка Fanta Дюшес', 'Fanta Duchess (pear)', 'фанта fanta дюшес düşes duchess груша armud', per(49.0, 12.3, 0.0),
     SODA, cci_az('Fanta Düşes.', 'Fanta Düşes (duchess pear).')),
    ('drink-fanta-pomegranate', 'Газировка Fanta гранат', 'Fanta Pomegranate', 'фанта fanta гранат nar pomegranate', per(41.1, 10.1, 0.0),
     SODA, cci_az('Fanta Nar.', 'Fanta Nar (pomegranate).')),
    ('drink-fanta-apple', 'Газировка Fanta яблоко', 'Fanta Apple', 'фанта fanta яблоко alma apple', per(52.0, 12.9, 0.0),
     SODA, cci_az('Fanta Alma.', 'Fanta Alma (apple).')),
    ('drink-sprite', 'Газировка Sprite лимон и лайм', 'Sprite Lemon-Lime', 'спрайт sprite лимон лайм limon laym лимонад', per(40.0, 10.0, 0.0),
     SODA, cci_az('Sprite Limon və Laym.', 'Sprite Limon və Laym (lemon and lime).')),
    # Soft and energy drinks
    ('drink-pepsi', 'Газировка Pepsi', 'Pepsi', 'пепси pepsi кола cola qazlı içki', per(43.0, 10.9, 0.0),
     portions(CAN, ('Бутылка 1 л', 'Bottle 1 l', 1000)), regional('Pepsi, классическая (≈43 ккал на 100 мл). В Турции продаётся версия со сниженным сахаром — 28 ккал.', 'Pepsi, classic (about 43 kcal per 100 ml). Türkiye sells a reduced-sugar version with 28 kcal.')),
    ('drink-pepsi-zero', 'Газировка Pepsi Zero без сахара', 'Pepsi Zero Sugar', 'пепси зеро без сахара pepsi zero max şəkərsiz', per(1.0, 0.0, 0.0),
     portions(CAN, ('Бутылка 1 л', 'Bottle 1 l', 1000)), regional('Pepsi Zero Sugar, подсластители вместо сахара.', 'Pepsi Zero Sugar, sweeteners instead of sugar.')),
    ('drink-7up', 'Газировка 7UP', '7UP', '7up 7 ап севен ап seven up лимонад лимон лайм', per(44.0, 10.9, 0.0),
     portions(CAN, ('Бутылка 1 л', 'Bottle 1 l', 1000)), regional('7UP (Seven Up), Migros Türkiye.', '7UP (Seven Up), Migros Türkiye.')),
    ('drink-mirinda', 'Газировка Mirinda апельсин', 'Mirinda Orange', 'миринда mirinda апельсин portağal', per(49.0, 12.2, 0.0),
     portions(CAN, ('Бутылка 1 л', 'Bottle 1 l', 1000)), regional('Mirinda Orange, Open Food Facts.', 'Mirinda Orange, Open Food Facts.')),
    ('drink-schweppes-tonic', 'Тоник Schweppes Indian Tonic', 'Schweppes Indian Tonic', 'швепс schweppes тоник tonic индиан', per(37.0, 8.9, 0.0),
     portions(CAN, ('Бутылка 1 л', 'Bottle 1 l', 1000)), regional('Schweppes Indian Tonic, Coca-Cola Türkiye.', 'Schweppes Indian Tonic, Coca-Cola Türkiye.')),
    ('drink-schweppes-bitter-lemon', 'Биттер лемон Schweppes Bitter Lemon', 'Schweppes Bitter Lemon', 'швепс schweppes биттер лемон bitter lemon', per(21.0, 5.0, 0.0),
     portions(CAN, ('Бутылка 1 л', 'Bottle 1 l', 1000)), regional('Schweppes Bitter Lemon, Coca-Cola Türkiye.', 'Schweppes Bitter Lemon, Coca-Cola Türkiye.')),
    ('drink-adrenaline-rush', 'Энергетик Adrenaline Rush', 'Adrenaline Rush energy drink', 'адреналин раш adrenaline rush энергетик energy', per(54.0, 12.5, 0.0),
     portions(('Банка 250 мл', 'Can 250 ml', 250), ('Банка 449 мл', 'Can 449 ml', 449)), regional('Adrenaline Rush, классический.', 'Adrenaline Rush, classic.')),
    ('drink-hell-classic', 'Энергетик Hell Classic', 'Hell Energy Classic', 'хелл hell энергетик energy классик', per(46.0, 10.9, 0.0),
     portions(('Банка 250 мл', 'Can 250 ml', 250), ('Банка 500 мл', 'Can 500 ml', 500)), regional('Hell Energy Classic (Венгрия, ≈46 ккал). В Великобритании продаётся версия с меньшим сахаром — 19 ккал.', 'Hell Energy Classic (Hungary, about 46 kcal). The UK sells a lower-sugar version with 19 kcal.')),
]

BEER_PORTIONS = portions(('Банка / бутылка 450 мл', 'Can / bottle 450 ml', 450), BOTTLE, ('Бокал 400 мл', 'Glass 400 ml', 400))
# (id, name, strength %, kcal, carbs, protein, extra search words)
BEERS = [
    ('xirdalan-original', 'Xırdalan Original', 4.8, 37.0, 1.7, 0.6, 'хырдалан ксырдалан xirdalan оригинал'),
    ('xirdalan-draft', 'Xırdalan Draft Premium', 4.9, 42.0, 4.6, 0.6, 'хырдалан xirdalan драфт draft премиум'),
    ('xirdalan-unfiltered', 'Xırdalan нефильтрованное', 4.5, 38.0, 2.2, 0.6, 'хырдалан xirdalan non filtered süzülməmiş нефильтрованное'),
    ('xirdalan-weissbier', 'Xırdalan Weissbier', 4.9, 46.0, 4.7, None, 'хырдалан xirdalan вайсбир пшеничное wheat'),
    ('xirdalan-9', 'Xırdalan 9', 7.0, 54.0, 5.8, None, 'хырдалан xirdalan крепкое strong 9'),
    ('xirdalan-12', 'Xırdalan 12', 9.0, 66.0, 6.9, None, 'хырдалан xirdalan крепкое strong 12'),
    ('xirdalan-00', 'Xırdalan 0.0 безалкогольное', 0.0, 30.0, 3.5, None, 'хырдалан xirdalan 0.0 безалкогольное alkoqolsuz'),
    ('xirdalan-mix-lemon', 'Xırdalan Beer Mix лимон', 2.9, 42.0, 4.6, None, 'хырдалан xirdalan beer mix пивной микс лимон limon'),
    ('xirdalan-mix-pomegranate', 'Xırdalan Beer Mix гранат', 2.9, 42.0, 4.6, None, 'хырдалан xirdalan beer mix пивной микс гранат nar'),
    ('carlsberg', 'Carlsberg', 4.8, 41.0, 2.7, 0.7, 'карлсберг carlsberg'),
    ('tuborg-green', 'Tuborg Green', 4.6, 40.0, 2.6, None, 'туборг tuborg грин green'),
    ('tuborg-gold', 'Tuborg Gold', 5.6, 46.0, 4.7, None, 'туборг tuborg голд gold'),
    ('tuborg-ice', 'Tuborg Ice', 3.9, 30.0, 3.5, None, 'туборг tuborg айс ice'),
    ('afsana', 'Afsana', 4.2, 33.0, 1.6, None, 'афсана afsana'),
    ('afsana-strong', 'Afsana Strong', 7.2, 50.0, 1.8, 0.6, 'афсана afsana стронг strong крепкое'),
    ('kul-ice', 'Kul Ice', 4.5, 38.0, 4.2, None, 'кул айс kul ice kulice'),
    ('kul-ice-lime', 'Kul Ice Lime', 4.5, 42.0, 4.6, None, 'кул айс kul ice лайм lime'),
    ('1664-blanc', 'Kronenbourg 1664 Blanc', 4.3, 47.2, 4.2, None, '1664 бланк blanc кроненбург kronenbourg пшеничное'),
]

# Semi-sweet wines (estimates): (id, Russian, English, strength %, sugar g/100 ml, search words, portions)
WINE_GLASS = portions(('Бокал 150 мл', 'Glass 150 ml', 150), ('Бутылка 750 мл', 'Bottle 750 ml', 750))
WINES = [
    ('alco-wine-red-semisweet', 'Вино красное полусладкое', 'Red wine, semi-sweet', 11.0, 4.0, 'вино красное полусладкое şərab qırmızı yarımşirin', WINE_GLASS),
    ('alco-wine-white-semisweet', 'Вино белое полусладкое', 'White wine, semi-sweet', 11.0, 4.0, 'вино белое полусладкое şərab ağ yarımşirin', WINE_GLASS),
    ('alco-wine-pomegranate', 'Гранатовое вино полусладкое', 'Pomegranate wine, semi-sweet', 11.0, 5.0, 'гранатовое вино nar şərabı гранат pomegranate wine азербайджанское', WINE_GLASS),
    ('alco-sparkling-semisweet', 'Шампанское полусладкое', 'Sparkling wine, semi-sweet', 11.5, 4.5, 'шампанское игристое полусладкое şampan sparkling', portions(('Бокал 150 мл', 'Glass 150 ml', 150), ('Бутылка 750 мл', 'Bottle 750 ml', 750))),
]

# Cocktail ingredients missing from the catalog, per 100 ml (estimated from strength and sugar).
CAMPARI = {'kcal': alcohol_kcal(25, 24), 'protein': 0.0, 'fat': 0.0, 'carbs': 24.0, 'fiber': 0.0}
APEROL = {'kcal': alcohol_kcal(11, 20), 'protein': 0.0, 'fat': 0.0, 'carbs': 20.0, 'fiber': 0.0}
VERMOUTH = {'kcal': alcohol_kcal(15, 15), 'protein': 0.0, 'fat': 0.0, 'carbs': 15.0, 'fiber': 0.0}
WATER = {k: 0.0 for k in KEYS}
RUM, VODKA, GIN, WHISKY = 'fndds:2710703', 'fndds:2710704', 'fndds:2710702', 'fndds:2710700'
COLA, SPRITE, SODA, CRAN = 'usda:174852', 'usda:173206', 'usda:174842', 'usda:173214'
LIME, ORANGE, PEACH, SUGAR = 'usda:168156', 'fndds:2709188', 'fndds:2709346', 'usda:169655'
LIQUEUR, COFFEE_LIQ, CREAM_LIQ = 'fndds:2710623', 'fndds:2710625', 'fndds:2710624'
SPARKLING, RED_WINE, COFFEE, WHIPPED = 'fndds:2710687', 'usda:173190', 'usda:171890', 'fndds:2705598'

# (id, Russian, English, search words, [(ingredient, ml or g)], recipe in words (ru, en), serving name (ru, en))
COCKTAILS = [
    ('alco-rum-cola', 'Ром с колой (Куба либре)', 'Rum and cola (Cuba Libre)', 'ром кола куба либре cuba libre rum cola bacardi бакарди',
     [(RUM, 50), (COLA, 150), (LIME, 10)], ('ром 50 мл, кола 150 мл, сок лайма 10 мл', 'rum 50 ml, cola 150 ml, lime juice 10 ml'), ('Стакан', 'Glass')),
    ('alco-negroni', 'Коктейль «Негрони»', 'Negroni', 'негрони negroni кампари campari джин вермут',
     [(GIN, 30), (CAMPARI, 30), (VERMOUTH, 30), (WATER, 20)], ('джин 30 мл, Кампари 30 мл, красный вермут 30 мл, талый лёд ≈20 мл', 'gin 30 ml, Campari 30 ml, sweet vermouth 30 ml, melted ice about 20 ml'), ('Бокал', 'Glass')),
    ('alco-cosmopolitan', 'Коктейль «Космополитен»', 'Cosmopolitan', 'космополитен cosmopolitan космо водка клюква',
     [(VODKA, 40), (LIQUEUR, 15), (CRAN, 30), (LIME, 15)], ('водка 40 мл, апельсиновый ликёр 15 мл, клюквенный морс 30 мл, сок лайма 15 мл', 'vodka 40 ml, orange liqueur 15 ml, cranberry juice drink 30 ml, lime juice 15 ml'), ('Бокал', 'Glass')),
    ('alco-aperol-spritz', 'Апероль шприц', 'Aperol Spritz', 'апероль шприц спритц aperol spritz',
     [(SPARKLING, 90), (APEROL, 60), (SODA, 30)], ('просекко 90 мл, Апероль 60 мл, содовая 30 мл', 'prosecco 90 ml, Aperol 60 ml, soda 30 ml'), ('Бокал', 'Glass')),
    ('alco-b52', 'Шот «B-52»', 'B-52 shot', 'б52 б-52 b52 b-52 шот shot',
     [(COFFEE_LIQ, 20), (CREAM_LIQ, 20), (LIQUEUR, 20)], ('кофейный ликёр 20 мл, сливочный ликёр 20 мл, апельсиновый ликёр 20 мл', 'coffee liqueur 20 ml, cream liqueur 20 ml, orange liqueur 20 ml'), ('Шот', 'Shot')),
    ('alco-sex-on-the-beach', 'Коктейль «Секс на пляже»', 'Sex on the Beach', 'секс на пляже sex on the beach водка персик',
     [(VODKA, 40), (LIQUEUR, 20), (ORANGE, 40), (CRAN, 40)], ('водка 40 мл, персиковый ликёр 20 мл, апельсиновый сок 40 мл, клюквенный морс 40 мл', 'vodka 40 ml, peach schnapps 20 ml, orange juice 40 ml, cranberry juice drink 40 ml'), ('Стакан', 'Glass')),
    ('alco-blue-lagoon', 'Коктейль «Голубая лагуна»', 'Blue Lagoon', 'голубая лагуна blue lagoon блю кюрасао curacao водка',
     [(VODKA, 40), (LIQUEUR, 20), (SPRITE, 120)], ('водка 40 мл, ликёр блю кюрасао 20 мл, лимонад (Sprite) 120 мл', 'vodka 40 ml, blue curaçao 20 ml, lemon-lime soda 120 ml'), ('Стакан', 'Glass')),
    ('alco-caipirinha', 'Коктейль «Кайпиринья»', 'Caipirinha', 'кайпиринья caipirinha кашаса cachaca',
     [(RUM, 50), (LIME, 30), (SUGAR, 10), (WATER, 30)], ('кашаса 50 мл, сок лайма 30 мл, сахар 10 г, талый лёд ≈30 мл', 'cachaça 50 ml, lime juice 30 ml, sugar 10 g, melted ice about 30 ml'), ('Стакан', 'Glass')),
    ('alco-bellini', 'Коктейль «Беллини»', 'Bellini', 'беллини bellini просекко персик',
     [(SPARKLING, 100), (PEACH, 50)], ('просекко 100 мл, персиковое пюре 50 мл', 'prosecco 100 ml, peach purée 50 ml'), ('Бокал', 'Glass')),
    ('alco-mulled-wine', 'Глинтвейн', 'Mulled wine', 'глинтвейн mulled wine глювайн glühwein горячее вино',
     [(RED_WINE, 180), (ORANGE, 20), (SUGAR, 10)], ('красное вино 180 мл, апельсиновый сок 20 мл, сахар 10 г; при нагреве часть спирта испаряется, поэтому калорий может быть немного меньше', 'red wine 180 ml, orange juice 20 ml, sugar 10 g; heating drives off some alcohol, so the energy may be a little lower'), ('Кружка', 'Mug')),
    ('alco-irish-coffee', 'Ирландский кофе', 'Irish coffee', 'ирландский кофе irish coffee виски кофе',
     [(COFFEE, 120), (WHISKY, 40), (SUGAR, 8), (WHIPPED, 30)], ('кофе 120 мл, виски 40 мл, сахар 8 г, взбитые сливки 30 г', 'coffee 120 ml, whiskey 40 ml, sugar 8 g, whipped cream 30 g'), ('Бокал', 'Glass')),
    ('drink-virgin-mojito', 'Мохито безалкогольный', 'Virgin mojito', 'мохито безалкогольный virgin mojito alkoqolsuz мята лайм',
     [(LIME, 30), (SUGAR, 10), (SPRITE, 150)], ('сок лайма 30 мл, сахар 10 г, лимонад (Sprite) 150 мл, мята', 'lime juice 30 ml, sugar 10 g, lemon-lime soda 150 ml, mint'), ('Стакан', 'Glass')),
]

def cocktail(foods, parts):
    total = sum(ml for _, ml in parts)
    out = {}
    for k in KEYS:
        s = 0.0
        for ing, ml in parts:
            n = ing if isinstance(ing, dict) else foods[ing]['per100g']
            s += (n[k] or 0.0) * ml / 100
        out[k] = round(s * 100 / total, 2)
    return out, total

def build():
    foods = {f['id']: f for f in json.loads(CATALOG.read_text(encoding='utf-8'))}
    items = []
    def add(ident, ru, en, words, n, prt, src):
        items.append({'id': 'local:' + ident, 'name': ru, 'nameEn': en, 'aliases': [words], 'per100g': n, 'density': 1.0,
                      'portions': prt, 'source': src[0], 'sourceEn': src[1]})
    for ident, ru, en, words, n, prt, src in LABELLED:
        add(ident, ru, en, words, n, prt, src)
    for key, name, abv, kcal, carbs, protein, words in BEERS:
        strength = 'безалкогольное' if abv == 0 else f'{abv:g}%'.replace('.', ',')
        add('alco-beer-' + key, f'Пиво {name}', f'Beer, {name}', words + ' пиво pivə beer', per(kcal, carbs, protein), BEER_PORTIONS,
            (f'{CARLSBERG_AZ[0]} Крепость {strength}.', f'{CARLSBERG_AZ[1]} Strength {abv:g}%.'))
    for ident, ru, en, abv, sugar, words, prt in WINES:
        add(ident, ru, en, words, per(alcohol_kcal(abv, sugar), sugar, 0.1), prt,
            (f'Оценка: типичная крепость {abv:g}% и сахар {sugar:g} г на 100 мл (ккал = спирт × 7 + сахар × 4). У конкретной бутылки цифры отличаются.',
             f'Estimate: typical strength {abv:g}% and sugar {sugar:g} g per 100 ml (kcal = alcohol × 7 + sugar × 4). A given bottle differs.'))
    for ident, ru, en, words, parts, recipe, serving in COCKTAILS:
        n, total = cocktail(foods, parts)
        add(ident, ru, en, words, n, [{'name': f'{serving[0]} ({total} мл)', 'nameEn': f'{serving[1]} ({total} ml)', 'grams': total}],
            (f'Расчёт по стандартному рецепту из продуктов каталога (USDA): {recipe[0]}. В баре пропорции отличаются.',
             f'Calculated from a standard recipe with catalog (USDA) ingredients: {recipe[1]}. Bars vary the proportions.'))
    return items

if __name__ == '__main__':
    items = build()
    (HERE / 'drinks-foods.json').write_text(json.dumps(items, ensure_ascii=False, indent=1), encoding='utf-8')
    print(len(items), 'drinks')
