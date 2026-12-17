import json
import unittest

from kfc import CATALOG, build, pieces


class KfcPortionsTest(unittest.TestCase):
    def test_counted_chicken_and_cheese_offer_one_piece_first(self):
        foods = {f['id']: f for f in json.loads(CATALOG.read_text(encoding='utf-8'))}
        output = {f['id']: f for f in build(foods)}
        for suffix, grams in [('wings-spicy', 25), ('strips-original', 34), ('strips-spicy', 31),
                              ('cheese-sticks', 18), ('cheese-pops', 12)]:
            with self.subTest(food=suffix):
                portions = output['local:kfc-' + suffix]['portions']
                self.assertEqual(grams, portions[0]['grams'])
                self.assertTrue(portions[0]['name'].startswith('1 шт.'))
                self.assertEqual(3 * grams, portions[1]['grams'])
        self.assertEqual(225, 9 * output['local:kfc-wings-spicy']['portions'][0]['grams'])

    def test_existing_single_piece_is_not_duplicated(self):
        self.assertEqual([1, 2, 3], [p[2] for p in pieces(1, 2, 3)])


if __name__ == '__main__':
    unittest.main()
