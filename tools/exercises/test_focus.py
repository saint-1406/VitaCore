import unittest
import focus as f

CATALOG = {'curl': {'muscles': ['ARMS']}, 'crunch': {'muscles': ['CORE']}, 'squat': {'muscles': ['LEGS', 'GLUTES']}}


def video(title, timing='whole', segments=()):
    return {'title': title, 'timing': timing, 'tags': ['dumbbells'], 'segments': [{'start': a, 'end': b, 'exerciseId': e} for a, b, e in segments]}


class FocusTest(unittest.TestCase):
    def test_title_words_name_the_areas_and_lower_back_is_not_upper_body(self):
        self.assertEqual({'upper', 'arms', 'abs'}, f.named_areas('20 Min Arms & Abs Workout'))
        self.assertEqual({'abs'}, f.named_areas('10 Min Abs & Core Workout - Lower Back Safe (NO BACK PAIN)'))
        self.assertEqual(set(), f.named_areas('DAY 13 Back to Basics - 30 MIN FULL BODY HIIT'))
        self.assertEqual(set(), f.named_areas('Yoga für den unteren Rücken'))
        self.assertEqual({'abs', 'legs'}, f.named_areas('Yoga Flow | Bauch Beine Po'))

    def test_an_arms_video_ranks_above_a_full_body_one_and_full_body_gets_no_area_tag(self):
        arms, full = video('12 Minute Tricep Workout'), video('30 MIN FULL BODY Workout')
        f.apply([arms, full], CATALOG)
        self.assertGreater(arms['focus']['arms'], full['focus']['arms'])
        self.assertEqual(1.0, arms['focus']['upper'])
        self.assertEqual(['dumbbells', 'upper', 'arms'], arms['tags'])
        self.assertEqual(['dumbbells'], full['tags'])

    def test_a_real_timeline_weighs_as_much_as_the_title(self):
        # "Arms & Abs" named in the title, but three quarters of the work is crunches: abs leads, both tags stay.
        v = video('Arms & Abs', 'chapters', [(0, 60, 'curl'), (60, 240, 'crunch')])
        f.apply([v], CATALOG)
        self.assertGreater(v['focus']['abs'], v['focus']['upper'])
        self.assertIn('upper', v['tags']); self.assertIn('abs', v['tags'])

    def test_rough_sections_do_not_invent_an_area_for_a_title_that_names_none(self):
        v = video('25 MIN HIIT Workout', 'sections', [(0, 600, 'squat')])
        f.apply([v], CATALOG)
        self.assertNotIn('focus', v); self.assertEqual(['dumbbells'], v['tags'])


if __name__ == '__main__': unittest.main()
