#!/usr/bin/env python3
"""Checks the word pictures and generates their Kotlin data (ART-13).

Run from the project root:
    python tools/gen_pictures.py                    check and generate
    python tools/gen_pictures.py --sheet out.html   also write a page with every picture and its words, to look at

Input:  content/images/pictures.txt   the drawings (original work; the format is described in the file)
        content/images/words.tsv      picture <tab> English <tab> Chinese <tab> Malay word ids, without "<lang>_w_"
Output: content/src/commonMain/kotlin/com/polyglot/academy/content/images/GeneratedPictures.kt
"""
import html, os, re, sys

root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
IMG = os.path.join(root, 'content', 'images')
OUT = os.path.join(root, 'content', 'src', 'commonMain', 'kotlin', 'com', 'polyglot', 'academy', 'content', 'images', 'GeneratedPictures.kt')
LANGS = ('en', 'zh', 'ms')
# The only list of picture colours; it goes into the generated file. T is the tile behind the picture.
COLOURS = dict(r='#D9534F', R='#A23A37', o='#F08A32', y='#F7C948', Y='#C98A12', g='#5BB567', G='#2F7A43', b='#4A90D9', B='#2B5C94',
               s='#BFE0F5', q='#2FA39A', p='#F4AEBB', D='#E58A9C', v='#8A63B8', n='#A86F3D', N='#6B4226', t='#E6C08F', f='#E2AE86', c='#FBF0D9',
               w='#FFFFFF', l='#D9DEE3', a='#94A1AC', k='#37414A', T='#E4EEF0')
ARGS = {'c': 3, 'e': 4, 'b': 5}


def fail(message):
    sys.exit('gen_pictures: ' + message)


def path_points(name, d):
    tokens = re.findall(r'[A-Za-z]|-?\d+(?:\.\d+)?', d)
    if re.sub(r'[A-Za-z]|-?\d+(?:\.\d+)?|\s', '', d):
        fail(f'{name}: unexpected text in path {d!r}')
    need, i, pts = {'M': 2, 'L': 2, 'Q': 4, 'C': 6, 'Z': 0}, 0, []
    if not tokens or tokens[0] != 'M':
        fail(f'{name}: a path starts with M')
    while i < len(tokens):
        cmd = tokens[i]
        if cmd not in need:
            fail(f'{name}: path command {cmd!r} is not one of M L Q C Z')
        nums = tokens[i + 1:i + 1 + need[cmd]]
        if len(nums) != need[cmd] or any(t.isalpha() for t in nums):
            fail(f'{name}: {cmd} needs {need[cmd]} numbers in {d!r}')
        if nums:
            pts.append((float(nums[-2]), float(nums[-1])))
        i += 1 + need[cmd]
    return pts


def parse(name, shape):
    m = re.fullmatch(r'(-?)([cebpl]) (\w) (.+)', shape)
    if not m:
        fail(f'{name}: cannot read {shape!r}')
    bare, kind, colour, rest = m.groups()
    if colour not in COLOURS:
        fail(f'{name}: unknown colour {colour!r}')
    if kind in ARGS:
        v = [float(x) for x in rest.split()]
        if len(v) != ARGS[kind]:
            fail(f'{name}: {kind} needs {ARGS[kind]} numbers: {shape!r}')
        x0, y0, x1, y1 = {'c': lambda: (v[0] - v[2], v[1] - v[2], v[0] + v[2], v[1] + v[2]),
                          'e': lambda: (v[0] - v[2], v[1] - v[3], v[0] + v[2], v[1] + v[3]),
                          'b': lambda: (v[0], v[1], v[0] + v[2], v[1] + v[3])}[kind]()
        pts, arg = [(x0, y0), (x1, y1)], v
    elif kind == 'l':
        width, d = rest.split(' ', 1)
        pts, arg = path_points(name, d), (float(width), d)
    else:
        pts, arg = path_points(name, rest), rest
    if any(not (-1 <= x <= 65 and -1 <= y <= 65) for x, y in pts):
        fail(f'{name}: {shape!r} leaves the 64 x 64 grid')
    return bool(bare), kind, colour, arg


def ids(entry):
    """The word's id, and the id of the same word in the hand-written lessons: reviews and lessons use that one."""
    lesson = entry[10].strip() if len(entry) > 10 else ''
    return entry[1] + (' ' + lesson if lesson else '')


def svg(shapes):
    out = []
    for bare, kind, colour, a in shapes:
        fill = COLOURS[colour]
        line = '' if bare else f' stroke="{COLOURS["k"]}" stroke-width="1.8" stroke-linejoin="round"'
        if kind == 'c': out.append(f'<circle cx="{a[0]}" cy="{a[1]}" r="{a[2]}" fill="{fill}"{line}/>')
        elif kind == 'e': out.append(f'<ellipse cx="{a[0]}" cy="{a[1]}" rx="{a[2]}" ry="{a[3]}" fill="{fill}"{line}/>')
        elif kind == 'b': out.append(f'<rect x="{a[0]}" y="{a[1]}" width="{a[2]}" height="{a[3]}" rx="{a[4]}" fill="{fill}"{line}/>')
        elif kind == 'p': out.append(f'<path d="{a}" fill="{fill}"{line}/>')
        else: out.append(f'<path d="{a[1]}" fill="none" stroke="{fill}" stroke-width="{a[0]}" stroke-linecap="round" stroke-linejoin="round"/>')
    return '<svg viewBox="0 0 64 64">' + ''.join(out) + '</svg>'


def read_tsv(path):
    with open(path, encoding='utf-8') as f:
        return [line.rstrip('\r\n').split('\t') for line in f if line.strip() and not line.startswith('#')]


pictures, raw = {}, {}
for line in open(os.path.join(IMG, 'pictures.txt'), encoding='utf-8'):
    line = line.strip()
    if not line or line.startswith('#'):
        continue
    name, _, body = (p.strip() for p in line.partition('|'))
    if not re.fullmatch('[a-z]+', name) or name in pictures:
        fail(f'bad or repeated picture name {name!r}')
    raw[name] = ';'.join(s.strip() for s in body.split(';') if s.strip())
    pictures[name] = [parse(name, s) for s in raw[name].split(';')]

entries = {}
for lang in LANGS:
    for row in read_tsv(os.path.join(root, 'content', 'wordlists', f'{lang}.words.tsv'))[1:]:
        entries[row[1]] = row
words, shown = {}, {name: [] for name in pictures}
for row in read_tsv(os.path.join(IMG, 'words.tsv')):
    name, cells = row[0], (row[1:] + [''] * 3)[:3]
    if name not in pictures:
        fail(f'words.tsv: no picture named {name!r}')
    for lang, cell in zip(LANGS, cells):
        for short in filter(None, (x.strip() for x in cell.split(','))):
            word = short if short.startswith(f'{lang}_') else f'{lang}_w_{short}'
            entry = entries.get(word)
            if entry is None:
                fail(f'words.tsv: {name}: no word {word!r} in the {lang} list')
            if word in words:
                fail(f'words.tsv: {word} has two pictures: {words[word]} and {name}')
            words[word] = name
            shown[name].append(entry)
unused = [n for n, w in shown.items() if not w]
if unused:
    fail('pictures without a word: ' + ' '.join(unused))

os.makedirs(os.path.dirname(OUT), exist_ok=True)
with open(OUT, 'w', encoding='utf-8', newline='\n') as f:
    f.write('// GENERATED by tools/gen_pictures.py from content/images — do not edit by hand.\n'
            'package com.polyglot.academy.content.images\n\n'
            '/** Original word pictures (ART-13) as "name|shapes", and "picture<space>word ids" rows (word-list and lesson ids). */\nobject GeneratedPictures {\n')
    f.write('    val colours: Map<Char, Long> = mapOf(' + ', '.join(f"'{k}' to 0xFF{v[1:]}" for k, v in COLOURS.items()) + ')\n')
    f.write('    val shapes: List<String> = listOf(\n' + ''.join(f'        "{n}|{s}",\n' for n, s in raw.items()) + '    )\n')
    f.write('    val words: List<String> = listOf(\n' + ''.join(f'        "{n} {" ".join(ids(e) for e in w)}",\n' for n, w in shown.items()) + '    )\n}\n')

if '--sheet' in sys.argv:
    cards = ''.join(f'<div><b>{n}</b>{svg(pictures[n])}<p>' + '<br>'.join(html.escape(f'{e[2]}: {e[5]} · {e[6]}') for e in shown[n]) + '</p></div>' for n in pictures)
    with open(sys.argv[sys.argv.index('--sheet') + 1], 'w', encoding='utf-8') as f:
        f.write('<!doctype html><meta charset="utf-8"><style>body{margin:8px;display:grid;grid-template-columns:repeat(10,1fr);gap:6px;font:11px sans-serif}'
                f'div{{text-align:center}}svg{{width:112px;background:{COLOURS["T"]};border-radius:12px;display:block;margin:auto}}p{{margin:2px;line-height:1.25}}</style>' + cards)
per = ', '.join(f'{lang} {sum(w.startswith(lang) for w in words)}' for lang in LANGS)
print(f'{len(pictures)} pictures, {len(words)} words ({per}), {os.path.getsize(OUT)} bytes')
