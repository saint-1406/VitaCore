"""Label data and explicit per-100-g recipe estimates. No guessed serving weights."""
def preserved():
    for key, ru, en, grams, kcal, protein, fat, carbs, ref in [
        ('bresaola', 'Брезаола, вяленая говядина Beretta', 'Beretta dry-cured beef bresaola',70,165,34,3,0.5,330753329),
        ('biltong', 'Билтонг, вяленая говядина Ember Original', 'Ember Original dried beef biltong',40,244,51.8,4.3,2.1,323303298),
    ]:
        url=f'https://www.tesco.com/shop/en-GB/products/{ref}'
        yield dict(id='local:dried-'+key,name=ru,nameEn=en,source='Этикетка · '+url,sourceEn='Label · '+url,
                   portions=[dict(name='упаковка',nameEn='pack',grams=grams)],
                   per100g=dict(kcal=kcal,protein=protein,fat=fat,carbs=carbs,fiber=None))
    for key, ru, en, az, base in [
        ('onion','Лук маринованный','Pickled onion','soğan turşusu',170000),
        ('garlic','Чеснок маринованный','Pickled garlic','sarımsaq turşusu',169230),
        ('tomato','Красные помидоры маринованные','Pickled red tomatoes','pomidor turşusu',170457),
        ('carrot','Морковь маринованная','Pickled carrots','kök turşusu',170393),
        ('cucumber','Огурцы маринованные','Pickled cucumbers','xiyar turşusu корнишоны gherkins',168409),
        ('pepper','Красный перец маринованный','Pickled red pepper','bibər turşusu',170108),
        ('cabbage','Капуста в уксусном маринаде','Vinegar pickled cabbage','kələm turşusu',169975),
    ]:
        yield dict(id='local:pickle-'+key,name=ru+' с уксусом и сахаром',nameEn=en+' with vinegar and sugar',
                   aliases=[az],source='Оценка USDA на 100 г · 90 г овощей, 6 г уксуса, 3 г сахара, 1 г соли',
                   sourceEn='USDA estimate per 100 g · 90 g vegetables, 6 g vinegar, 3 g sugar, 1 g salt',
                   basis=dict(ingredients=[('usda:'+str(base),90),('usda:172237',6),('usda:169655',3),('usda:173468',1)]))

# Preserve brands and package text while translating the type and units.
TYPES = dict(pair.split('=') for pair in """Шоколад=Chocolate
Сыр=Cheese
Снеки и сладости=Snacks and sweets
Бакалея=Groceries
Макароны=Pasta
Йогурт=Yogurt
Печенье=Cookies
Чипсы=Chips
Газированный напиток=Soft drink
Молоко=Milk
Вафли=Wafers
Молочное и завтрак=Dairy and breakfast
Мороженое=Ice cream
Кофе=Coffee
Хлебцы=Crispbread
Мясо, птица, рыба=Meat, poultry and fish
Соус=Sauce
Сухарики=Croutons
Творог=Quark
Какао=Cocoa
Рис=Rice
Сырок=Curd snack
Шоколадный батончик=Chocolate bar
Батончик=Snack bar
Пирожное=Pastry
Чечевица=Lentils
Масло=Oil or butter
Мука=Flour
Напиток=Drink
Овсяные хлопья=Rolled oats
Сок=Juice
Чай=Tea
Крекеры=Crackers
Морепродукты=Seafood
Орехи=Nuts
Хлеб=Bread
Замороженные овощи=Frozen vegetables
Кетчуп=Ketchup
Мармелад=Jelly sweets
Сметана=Sour cream
Сосиски=Frankfurters
Фрукты и овощи=Fruit and vegetables
Варёная колбаса=Cooked sausage
Колбаса=Sausage
Консервы=Canned food
Конфеты=Candy
Сахар=Sugar
Варенье=Jam
Выпечка=Baked goods
Замороженные фрукты=Frozen fruit
Кекс=Muffin
Оливковое масло=Olive oil
Продукт для диабетиков=Diabetic food
Рыбные консервы=Canned fish
Сливочное масло=Butter
Сухой завтрак=Breakfast cereal
Энергетик=Energy drink
Айран=Ayran
Гречка=Buckwheat
Для выпечки=Baking ingredient
Замороженные морепродукты=Frozen seafood
Замороженные полуфабрикаты=Frozen prepared food
Кефир=Kefir
Оливки=Olives
Торт=Cake
Тунец=Tuna""".splitlines())


def enrich(food):
    en=food['nameEn'].replace('Оrео','Oreo')
    for ru, word in [('безалкогольное','alcohol-free'),('нефильтрованное','unfiltered'),('гранат','pomegranate'),
                     ('лимон','lemon'),('мл','ml'),('кг','kg'),('г','g'),('л','L'),('шт','pcs')]:
        en=en.replace(ru,word)
    if food['id'].startswith('store:'):
        en=TYPES[food['name'].split(' · ')[0]]+' · '+en
    food['nameEn']=en
    name=food['name'].lower().replace('ё','е')
    for needle, tags in [
        ('маринов','маринад маринованный маринованные pickles pickled marinated turşu'),
        ('вялен','вяленый вяленный вяленные сушеный dried cured quru qurudulmuş'),
        ('сушен','сушка сухой dried dehydrated qurudulmuş'),
        ('джерки','вяленое мясо вяленная вяленая jerky dried meat'),
        ('копчен','копчение smoked hisə verilmiş'),('консерв','консерва банка canned tinned konserv'),
        ('творог','творожок quark curd kəsmik'),('курин','курица chicken toyuq'),
        ('говяж','говядина beef mal əti'),('говядин','говяжье beef mal əti'),
        ('фасол','бобы beans lobya'),('овсян','овес геркулес oats yulaf'),
        ('огур','огурец cucumber xiyar'),('помидор','томат tomato pomidor'),
        ('баклажан','eggplant aubergine badımcan'),('кабач','кабачок цукини zucchini courgette'),
        ('йогурт','yogurt yoghurt yoğurt'),('греч','гречка buckwheat qarabaşaq'),
    ]:
        if needle in name:
            food['aliases'].append(tags)
    food['aliases']=list(dict.fromkeys(food['aliases']))