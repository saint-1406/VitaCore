"""What a workout video trains, as shares of its work: upper body (of it, arms), abs and core, legs and glutes.

The library filter ranks videos by these shares, so "Upper body" lists the videos that are mostly upper body first, and the
area tags follow the shares instead of loose title words ("Lower Back Safe" is not an upper-body workout).

Two sources, each giving shares that add up to 1 over upper / abs / legs:
- the title (and description): the areas it names — "Arms & Abs" is half upper, half abs; "full body" spreads evenly;
- the timeline: each exercise's muscles weighted by its work time. A timeline of real moves (timing "exact", "chapters",
  "list") is trusted as much as the title; parts named only roughly ("sections") count less; a single whole-session
  segment ("whole") says nothing about the body area.
"""
import re
from collections import Counter

AREAS = ('upper', 'abs', 'legs')
UPPER_MUSCLES = {'CHEST', 'BACK', 'SHOULDERS', 'ARMS'}
LEG_MUSCLES = {'LEGS', 'GLUTES'}

ARMS = re.compile(r'\b(arms?|biceps?|triceps?|arme|armen)\b|рук[иа]?\b', re.I)
# "Back" as a body part, not "lower back safe", "back pain" or "back to basics".
UPPER = re.compile(r'\b(upper ?body|upperbody|chest|shoulders?|oberkörper|schultern?|brust)\b|(?<!unteren )(?<!untere )(?<!unterer )\brücken|(?<!lower )(?<!low )\bback\b(?! (to|pain|safe|friendly|on))|верх', re.I)
ABS = re.compile(r'\b(abs?|core|six ?pack|sixpack|belly|obliques?|waist|bauch|taille)\b|пресс|живот', re.I)
LEGS = re.compile(r'\b(legs?|glutes?|booty|butt|bum|thighs?|lower ?body|hips?|beine|po|oberschenkel)\b|ног[иа]|ягодиц', re.I)
FULL = re.compile(r'\b(full ?body|total ?body|whole ?body|ganzkörper)\b|всё тело|все тело', re.I)
WEIGHT = {'exact': 1.0, 'chapters': 1.0, 'list': 1.0, 'sections': 0.3, 'whole': 0.0}


def title_shares(text):
    """Shares from the areas a title names; arms count as upper body. None when it names no area."""
    arms, upper, abs_, legs, full = (bool(rx.search(text)) for rx in (ARMS, UPPER, ABS, LEGS, FULL))
    w = {'upper': 0.0, 'abs': 0.0, 'legs': 0.0}
    if full:
        for a in AREAS: w[a] += 1
    if arms or upper: w['upper'] += 2
    if abs_: w['abs'] += 2
    if legs: w['legs'] += 2
    total = sum(w.values())
    if not total: return None
    s = {a: w[a] / total for a in AREAS}
    # Of the upper body, how much is arms: a title about arms alone, arms with chest or back, or upper body in general.
    s['arms'] = s['upper'] * (0.8 if arms and not upper else 0.5 if arms else 0.25)
    return s


def timeline_shares(video, catalog):
    """Shares from the muscles of the exercises, weighted by their work time. None without body-area work."""
    w = Counter()
    for seg in video['segments']:
        e = catalog.get(seg['exerciseId'])
        if not e: continue
        work = seg.get('work') or seg['end'] - seg['start']
        muscles = e['muscles']
        for m in muscles:
            part = work / len(muscles)
            if m in UPPER_MUSCLES: w['upper'] += part
            if m == 'ARMS': w['arms'] += part
            if m == 'CORE': w['abs'] += part
            if m in LEG_MUSCLES: w['legs'] += part
    total = sum(w[a] for a in AREAS)
    if not total: return None
    return {a: w[a] / total for a in AREAS + ('arms',)}


def focus(video, catalog):
    """The blended shares, rounded; empty when neither the title nor the timeline names a body area."""
    t = title_shares(video['title'] + ' ' + video.get('about', ''))
    weight = WEIGHT.get(video.get('timing', 'exact'), 1.0)
    # Rough parts ("sections") only refine what the title says; alone they would guess an area from generic sessions.
    m = timeline_shares(video, catalog) if weight >= 1 or (weight and t) else None
    if t and m: s = {k: (t[k] + weight * m[k]) / (1 + weight) for k in t}
    else: s = t or m
    if not s: return {}
    return {k: round(v, 2) for k, v in s.items() if round(v, 2) > 0}


BODY_TAGS = {'upper': 'upper', 'abs': 'abs', 'legs': 'legs', 'arms': 'arms'}
# A full-body video spreads about a third to each area: it is found under "Full body", not under every area.
TAG_SHARE = {'upper': 0.4, 'abs': 0.4, 'legs': 0.4, 'arms': 0.3}


def named_areas(text):
    """The areas a title names outright ("Arms & Abs": upper, arms, abs); "full body" alone names none."""
    named = set()
    if ARMS.search(text): named |= {'upper', 'arms'}
    if UPPER.search(text): named.add('upper')
    if ABS.search(text): named.add('abs')
    if LEGS.search(text): named.add('legs')
    return named


def apply(videos, catalog):
    """Adds "focus" to every video and makes its area tags follow it: a tag when the title names the area or the area has
    40 % of the work (arms 30 %)."""
    for v in videos:
        f = focus(v, catalog)
        if f: v['focus'] = f
        else: v.pop('focus', None)
        tags = [t for t in v.get('tags', []) if t not in BODY_TAGS.values()]
        # A title that names the area keeps the tag; the share then only decides how high the video is listed.
        named = named_areas(v['title'] + ' ' + v.get('about', ''))
        for area, tag in BODY_TAGS.items():
            if f.get(area, 0) >= TAG_SHARE[area] or area in named: tags.append(tag)
        v['tags'] = tags
    return videos
