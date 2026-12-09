"""Anime exercise illustrations for the "Anime" layout, taken from the user's earlier QuestFit prototype.

The pictures were generated for QuestFit (start and end pose of one exercise on a 1254 × 1254 canvas). They are
matched to the app's exercise ids by looking at each picture; a picture may serve several ids (the Bulgarian split
squat with and without dumbbells). Output: 640 px WebP files in assets/exercises/anime and anime.json (id → file).

Run: python tools/exercises/anime_art.py <folder with the QuestFit res/*.png files>
"""
import json, sys
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'app/src/main/assets/exercises/anime'
# QuestFit resource name -> (output name, exercise ids)
ART = {
    '0f': ('db_squat', ['db_squat']),
    'QF': ('goblet_squat', ['db_goblet_squat']),
    'zG': ('sumo_squat', ['db_sumo_squat']),
    '6D': ('deadlift', ['db_deadlift']),
    'sQ': ('romanian_deadlift', ['db_rdl']),
    'Cy': ('bulgarian_split_squat', ['bulgarian_split_squat', 'db_bulgarian']),
    'uv': ('reverse_lunge', ['reverse_lunge', 'split_squat']),
    'W2': ('side_lunge', ['side_lunge']),
    'zl': ('wall_sit', ['wall_sit']),
    'z-': ('calf_raise', ['db_calf_raise']),
    'Od': ('glute_bridge', ['glute_bridge', 'hip_raise']),
    'eE': ('single_leg_bridge', ['single_leg_bridge']),
    '20': ('bent_row', ['db_bent_row']),
    'bX': ('one_arm_row', ['db_one_arm_row']),
    'mx': ('renegade_row', ['db_renegade_row']),
    'CN': ('rear_fly', ['db_rear_fly']),
    'V6': ('shrug', ['db_shrug']),
    'Hl': ('lateral_raise', ['db_lateral_raise']),
    'Yy': ('front_raise', ['db_front_raise']),
    'gN': ('shoulder_press', ['db_shoulder_press']),
    'LR': ('biceps_curl', ['db_biceps_curl']),
    'r3': ('hammer_curl', ['db_hammer_curl']),
    '8D': ('overhead_triceps', ['db_overhead_triceps']),
    'nU': ('kickback', ['db_kickback']),
    'kQ': ('floor_press', ['db_floor_press']),
    'Ff': ('floor_fly', ['db_floor_fly']),
    'x-': ('pullover', ['db_pullover']),
    'Jd': ('farmer_walk', ['db_farmer_hold']),
    'i_': ('pushup', ['pushup']),
    'EP': ('wide_pushup', ['wide_pushup']),
    'zX': ('knee_pushup', ['knee_pushup']),
    't1': ('pike_pushup', ['pike_pushup']),
    'jL': ('plank', ['plank']),
    'AW': ('crunch', ['crunch']),
    'AI': ('superman', ['superman']),
    '3P': ('snow_angel', ['snow_angel']),
}

def main(src):
    OUT.mkdir(parents=True, exist_ok=True)
    mapping = {}
    for key, (name, ids) in ART.items():
        im = Image.open(Path(src) / f'{key}.png').convert('RGB').resize((640, 640), Image.LANCZOS)
        im.save(OUT / f'{name}.webp', 'WEBP', quality=78, method=6)
        for i in ids: mapping[i] = f'{name}.webp'
    (OUT.parent / 'anime.json').write_text(json.dumps(dict(sorted(mapping.items())), indent=1), encoding='utf-8')
    print(len(ART), 'pictures', len(mapping), 'exercises', sum(f.stat().st_size for f in OUT.glob('*.webp')) // 1024, 'KB')

if __name__ == '__main__':
    main(sys.argv[1])
