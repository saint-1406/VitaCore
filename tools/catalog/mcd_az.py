"""Generate the offline serving-based catalog from the official Baku menu snapshot."""
import csv
import json
import re
from pathlib import Path

HERE = Path(__file__).resolve().parent
OUTPUT = HERE.parents[1] / "app/src/main/assets/catalog/mcd-az.json"
TERMS = {
    "Big Mac": "биг мак бигмак", "Big Tasty": "биг тейсти биг тести бигтейсти биг тэйсти",
    "Big Arch": "биг арч", "File-o-Fish": "филе о фиш", "Happy Meal": "хэппи мил хеппи мил",
    "McChicken": "макчикен мак чикен", "McCrispy": "маккриспи мак криспи",
    "McNuggets": "наггетсы нагетсы макнаггетс nuggets", "McFlurry": "макфлурри мороженое",
    "McSundae": "мороженое", "Chicken Tenders": "стрипсы", "McCafé": "маккафе mccafe кофе",
    "Coca-Cola": "кока кола кока-кола coke", "Zero": "зеро", "Sprite": "спрайт",
    "Fanta": "фанта", "Bonaqua": "вода бонаква", "Fuse Tea": "холодный чай фьюз",
    "Latte": "латте", "Double": "двойной", "Triple": "тройной", "Muffin with": "макмаффин",
    "French Fries": "картошка фри kartof fri", "Wedges": "картошка по деревенски",
}
SIZES = {"S":"маленькая small", "M":"средняя medium", "L":"большая large", "XL":"очень большая extra large"}


def menu():
    with (HERE / "mcd-az.psv").open(encoding="utf8") as stream:
        for r in csv.DictReader(stream, delimiter="|"):
            size, product = r["size"], r["product"]
            ml = int(size[:-2]) if size.endswith("ml") else None
            def name(lang):
                base = re.sub(r" \((?:\d+ ml|0\.1L)\)$", "", r[lang]).replace("®", "").replace("™", "")
                suffix = size.replace("pc", " шт." if lang == "ru" else " pcs").replace("ml", " мл" if lang == "ru" else " ml")
                return base + (" · " + suffix if suffix else "") + (" · McDonald’s Баку" if lang == "ru" else " · McDonald’s Baku")
            aliases = ["макдоналдс макдональдс макдак mcdonalds mcd az bakı азербайджан"]
            aliases.extend(v for k, v in TERMS.items() if k in r["en"])
            if size in SIZES:
                aliases.append(SIZES[size])
            if ml:
                aliases.extend([size, f"{ml}мл", f"{ml/1000:g} L"])
            nutrients = {k: float(r[k]) if r[k] else None for k in ("kcal","protein","fat","carbs")}
            section = int(r["section"])
            category = "fastfood"
            if section == 5:
                category = "drinks"
            elif section == 6:
                category = "coffee" if is_cafe_drink(r["product"]) else "sweets"
            elif section == 7:
                category = "sweets"
            link = "https://www.mcdonalds.az/" + r["card"]
            if r["card"].endswith(("/119", "/297", "/97")):
                link = "https://www.mcdonalds.az/en/products/" + product
            yield dict(id="mcdaz:" + product + (":" + size if size else ""), name=name("ru").replace("Cоус","Соус").replace("Конус Мороженное","Мороженое в рожке"), nameEn=name("en"),
                       category=category, common=True, aliases=aliases, per100g={}, perServing=nutrients,
                       servingMl=ml, isWater=product=="74", source="McDonald’s Azerbaijan · " + link)


def is_cafe_drink(product):
    return product in "317 313 198 197 172 304 28 87 167 166 169 89 170 171 91 123 173 174 175".split()


if __name__ == "__main__":
    foods = list(menu())
    assert len(foods) == len({f["id"] for f in foods}) == len({f["name"] for f in foods})
    OUTPUT.write_text(json.dumps(foods, ensure_ascii=False, separators=(",",":")),encoding="utf8")
