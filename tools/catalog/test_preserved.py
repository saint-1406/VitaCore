import json
import re
import unittest
from pathlib import Path


class PreservedTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.foods={x['id']:x for x in json.loads((Path(__file__).resolve().parents[2]/'app/src/main/assets/catalog/foods.json').read_text(encoding='utf8'))}

    def test_translations(self):
        for food in self.foods.values():
            self.assertFalse(re.search('[А-Яа-яЁё]', food['nameEn']),food['id'])
            self.assertRegex(food['name'],'[А-Яа-яЁё]')

    def test_marinade_and_pack(self):
        onion=self.foods['local:pickle-onion']
        self.assertEqual(48.69,onion['per100g']['kcal'])
        self.assertEqual(1.53,onion['per100g']['fiber'])
        self.assertEqual('fruitveg',onion['category'])
        pack=self.foods['local:dried-biltong']
        self.assertIsNone(pack['per100g']['fiber'])
        self.assertAlmostEqual(97.6,pack['portions'][0]['grams']*pack['per100g']['kcal']/100)
