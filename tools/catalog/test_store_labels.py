import unittest

from categories import store_category
from build_catalog import extra_food
from stores.match import kind, reviewed_nutrition


class StoreLabelsTest(unittest.TestCase):
    def test_store_barcode_survives_catalog_normalization(self):
        item = {'id': 'store:04607065580728', 'name': 'Макароны', 'nameEn': 'Noodles',
                'source': 'Open Food Facts', 'barcode': '04607065580728',
                'per100g': {'kcal': 418, 'protein': 9.5, 'fat': 12, 'carbs': 68, 'fiber': None}}
        food = extra_food(item, {})
        self.assertEqual(item['barcode'], food.get('barcode'))

    def test_known_mixed_basis_label_is_quarantined_without_guessing(self):
        values = {'kcal': 15, 'protein': 0.4, 'fat': 0.1, 'carbs': 3.1, 'fiber': 12.3}
        nutrition, hidden, note = reviewed_nutrition('04607065714086', values)
        self.assertEqual({key: None for key in values}, nutrition)
        self.assertTrue(hidden)
        self.assertIn('https://www.hlebprom.ru/', note)
        self.assertEqual(15, values['kcal'])
        untouched, hidden, note = reviewed_nutrition('other', values)
        self.assertEqual(values, untouched)
        self.assertFalse(hidden)
        food = extra_food({'id': 'store:04607065714086', 'name': 'Хлебцы', 'nameEn': 'Crispbread',
                           'source': note, 'per100g': nutrition, 'hidden': True}, {})
        self.assertTrue(food['hidden'])
        self.assertIsNone(food['per100g']['kcal'])

    def test_product_type_wins_over_dairy_flavour(self):
        cases = [
            ('DOSHIRAK ERISTƏ 110 Q PENDİRLİ', 'Макароны', 'grains'),
            ('Doshirak Erıstə 110 г Pendirli', 'Макароны', 'grains'),
            ('PENDİRLİ ƏRİŞTƏ 110 Q', 'Макароны', 'grains'),
            ('OREO SÜDLÜ PEÇENYE 228 Q', 'Печенье', 'sweets'),
            ('SANDVICH YOQURT BİSKVİT 220 Q ZERO SUGAR', 'Печенье', 'sweets'),
            ('TUC KREKER 110 Q PENDİRLİ', 'Крекеры', 'snacks'),
            ('OBERTOS QRENKI 100 Q PENDİRLİ', 'Сухарики', 'snacks'),
            ('SNAQER BATON 34 Q SÜDLÜ', 'Батончик', 'snacks'),
        ]
        for name, expected_kind, expected_category in cases:
            with self.subTest(name=name):
                actual = kind({'name': name})
                self.assertEqual(expected_kind, actual)
                self.assertEqual(expected_category, store_category(actual + ' · ' + name))

    def test_dairy_and_wafer_names_keep_their_product_type(self):
        for name, expected in [('MİLLA SÜD 1 L', 'Молоко'), ('AKTİVİA YOQURT 110 Q', 'Йогурт'),
                               ('VAFİLİ RULET QATILAŞDIRILMIŞ SÜD', 'Рулет'),
                               ('SCHAR QLUTENSİZ BİSKVİT 165 Q ŞOKOLADLI', 'Кекс'),
                               ('TONDI CHOCOPIE PEÇENYE 180 Q', 'Пирожное')]:
            with self.subTest(name=name):
                self.assertEqual(expected, kind({'name': name}))


if __name__ == '__main__':
    unittest.main()
