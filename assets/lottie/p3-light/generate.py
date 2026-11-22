"""Build font-independent P3 optical reader animations (standard Lottie shapes)."""
import json
import math
from pathlib import Path

ROOT = Path(__file__).resolve().parent
APP = ROOT.parents[2] / 'app/src/main/assets/lottie'
CYAN = [0, .9, 1, 1]
GOLD = [1, .77, .42, 1]
VIOLET = [.65, .57, 1, 1]
MUTED = [.23, .30, .36, 1]
GLYPHS = {
    'V': [[(0, 0), (.5, 1), (1, 0)]],
    'E': [[(1, 0), (0, 0), (0, 1), (1, 1)], [(0, .5), (.8, .5)]],
    'R': [[(0, 1), (0, 0), (.8, 0), (1, .15), (1, .35), (.8, .5), (0, .5)], [(.5, .5), (1, 1)]],
    'I': [[(0, 0), (1, 0)], [(.5, 0), (.5, 1)], [(0, 1), (1, 1)]],
    'T': [[(0, 0), (1, 0)], [(.5, 0), (.5, 1)]],
    'A': [[(0, 1), (.5, 0), (1, 1)], [(.23, .55), (.77, .55)]],
    'S': [[(1, 0), (.15, 0), (0, .15), (0, .4), (.15, .5), (.85, .5), (1, .6), (1, .85), (.85, 1), (0, 1)]],
    'L': [[(0, 0), (0, 1), (1, 1)]],
    'U': [[(0, 0), (0, .8), (.2, 1), (.8, 1), (1, .8), (1, 0)]],
    'X': [[(0, 0), (1, 1)], [(1, 0), (0, 1)]],
    'M': [[(0, 1), (0, 0), (.5, .55), (1, 0), (1, 1)]],
}


def fixed(v):
    return {'a': 0, 'k': v}


def anim(pairs):
    return {'a': 1, 'k': [dict(t=t, s=v, **({'e': pairs[i+1][1], 'o': {'x': [.33], 'y': [0]}, 'i': {'x': [.67], 'y': [1]}} if i < len(pairs)-1 else {})) for i, (t, v) in enumerate(pairs)]}


def transform():
    return {'ty': 'tr', 'p': fixed([0, 0]), 'a': fixed([0, 0]), 's': fixed([100, 100]), 'r': fixed(0), 'o': fixed(100)}


def path(points, color, width=2, opacity=100):
    return {'ty': 'gr', 'it': [
        {'ty': 'sh', 'ks': fixed({'v': points, 'i': [[0, 0]]*len(points), 'o': [[0, 0]]*len(points), 'c': False})},
        {'ty': 'st', 'c': fixed(color), 'o': fixed(opacity), 'w': fixed(width), 'lc': 2, 'lj': 2}, transform()]}


def shape(kind, x, y, w, h, color, fill=False):
    geometry = {'ty': kind, 'p': fixed([x, y]), 's': fixed([w, h]), 'd': 1}
    if kind == 'rc':
        geometry['r'] = fixed(12)
    paint = {'ty': 'fl', 'c': fixed(color), 'o': fixed(100), 'r': 1} if fill else {'ty': 'st', 'c': fixed(color), 'o': fixed(100), 'w': fixed(1.2), 'lc': 2, 'lj': 2}
    return {'ty': 'gr', 'it': [geometry, paint, transform()]}


def layer(name, shapes, opacity=None):
    return {'ddd': 0, 'ty': 4, 'nm': name, 'sr': 1, 'ip': 0, 'op': 120, 'st': 0,
            'ks': {'o': opacity or fixed(100), 'r': fixed(0), 'p': fixed([0, 0, 0]), 'a': fixed([0, 0, 0]), 's': fixed([100, 100, 100])}, 'shapes': shapes}


def letters(word, parity=None, y=148, size=36, color=CYAN):
    advance = size * 1.65
    start = 320 - ((len(word)-1)*advance + size)/2
    result = []
    for i, char in enumerate(word):
        if char == ' ' or (parity is not None and i % 2 != parity):
            continue
        for stroke in GLYPHS[char]:
            points = [[round(start+i*advance+x*size, 3), round(y+z*size*1.4, 3)] for x, z in stroke]
            result.extend([path(points, color, 9, 7), path(points, color, 3, 100)])
    return result


def build(name, word='', mode='idle', stage=0):
    color = GOLD if mode == 'bright' else VIOLET if mode == 'dark' else CYAN
    layers = []
    if mode == 'success':
        layers.append(layer('Confirmed phrase / decorative only', letters('VERITAS', y=113, size=26)+letters('LUX MEA', y=174, size=22), anim([(0, [0]), (35, [100]), (120, [100])])))
    elif word:
        layers.append(layer('Visible character layer / ' + mode, letters(word, 0 if mode == 'bright' else 1, color=color), anim([(0, [85]), (60, [100]), (120, [85])])))
        rails = []
        advance = 36*1.65
        start = 320-((len(word)-1)*advance+36)/2
        for i in range(len(word)):
            rails.append(path([[start+i*advance, 219], [start+i*advance+36, 219]], color if i % 2 == (0 if mode == 'bright' else 1) else MUTED, 2))
        layers.append(layer('Fixed character slots', rails))
    else:
        layers.append(layer('Dormant optical lattice', [path([[190+i*26, 158], [190+i*26, 182]], MUTED, 2) for i in range(11)], anim([(0, [30]), (60, [80]), (120, [30])])))
    beam = layer('Ambient scan / no gameplay timing', [path([[108, 0], [532, 0]], color, 2, 35)])
    beam['ks']['p'] = anim([(0, [0, 118, 0]), (60, [0, 235, 0]), (120, [0, 118, 0])])
    layers.append(beam)
    details = []
    for x, sign in [(90, 1), (550, -1)]:
        for y, dy in [(96, 1), (250, -1)]:
            details.append(path([[x, y+dy*20], [x, y], [x+sign*20, y]], color, 2))
    # Exposure indicator: radial sun and a crescent made of two open arcs.
    details.append(shape('el', 320, 63, 22, 22, color))
    if mode == 'bright':
        for i in range(8):
            a = i*math.pi/4
            details.append(path([[320+math.cos(a)*17, 63+math.sin(a)*17], [320+math.cos(a)*22, 63+math.sin(a)*22]], color, 1.5))
    elif mode == 'dark':
        details.append(shape('el', 326, 59, 19, 19, [.035, .045, .065, 1], True))
    for i in range(3):
        details.append(shape('rc', 292+i*28, 289, 17, 4, color if mode == 'success' or i == stage else MUTED, True))
    for i in range(17):
        x = 116+i*25.5
        details.append(path([[x, 269], [x, 274 if i % 4 else 279]], MUTED, 1))
    layers.append(layer('Optical housing / indices', details))
    layers.append(layer('Glass', [shape('rc', 320, 174, 460, 156, [.035, .045, .065, 1], True)]))
    layers.append(layer('Inset border', [shape('rc', 320, 174, 478, 174, MUTED)]))
    layers.append(layer('Outer housing', [shape('rc', 320, 174, 552, 278, [.16, .19, .23, 1]), shape('rc', 320, 174, 550, 276, [.065, .075, .095, 1], True)]))
    for i, item in enumerate(layers):
        item['ind'] = i+1
    return {'v': '5.12.2', 'fr': 30, 'ip': 0, 'op': 120, 'w': 640, 'h': 348, 'nm': name, 'ddd': 0, 'assets': [], 'layers': layers, 'markers': [{'tm': 0, 'cm': 'confirmed_success_only' if mode == 'success' else 'loop', 'dr': 120}]}


def main():
    assets = [build('p3_reader_idle_loop')]
    for stage, word in enumerate(['VERITAS', 'LUX', 'MEA']):
        for mode in ['bright', 'dark']:
            assets.append(build(f'p3_{word.lower()}_{mode}_loop', word, mode, stage))
    assets.append(build('p3_reader_success', mode='success'))
    for data in assets:
        serialized = json.dumps(data, separators=(',', ':'), allow_nan=False)+'\n'
        for directory in [ROOT, APP]:
            (directory / (data['nm']+'.json')).write_text(serialized, encoding='utf-8')
    print(f'Generated {len(assets)} shape-only assets and identical Android copies.')


if __name__ == '__main__':
    main()
