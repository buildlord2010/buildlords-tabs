#!/usr/bin/env python3
"""BuildLord's Tabs veri üreticisi.

Kaynaklar (geliştirme sırasında bir kez çalıştırıldı, sonuç data.json içine gömüldü):
 - Sancak harf tarifleri: 256Arts/Minecraft-Letter-Banners (CC0)
 - Kafa dokuları: Random-MC/MinecraftHeads (Minecraft-Heads.com herkese açık API verisi)
"""
import json, re, os, sys, collections

LB = sys.argv[1]      # Minecraft-Letter-Banners klasörü
HD = sys.argv[2]      # heads.json yolu
OUT = sys.argv[3]

# ---------------- Sancaklar ----------------
FILE2CHAR = {
 'apostrophe': "'", 'backslash': '\\', 'bracket_left': '[', 'bracket_right': ']', 'caret': '^',
 'colon': ':', 'comma': ',', 'equals': '=', 'exclamation': '!', 'hyphen': '-', 'paren_left': '(',
 'paren_right': ')', 'percent': '%', 'period': '.', 'pipe': '|', 'plus': '+', 'quote': '"',
 'semicolon': ';', 'slash': '/', 'underscore': '_',
}
glyph_dir = os.path.join(LB, 'data/letterbanners/function/letters')
glyphs = {}
for f in os.listdir(glyph_dir):
    name = f[:-len('.mcfunction')]
    if name == 'space':
        continue
    ch = FILE2CHAR.get(name, name.upper())
    txt = open(os.path.join(glyph_dir, f), encoding='utf-8').read()
    layers = re.findall(r'pattern:"minecraft:([a-z_]+)",color:"\$\((fg|bg)\)"', txt)
    assert layers, f
    glyphs[ch] = [list(x) for x in layers]

order = [chr(c) for c in range(ord('A'), ord('Z')+1)] + [str(i) for i in range(10)]
order += [c for c in "!.,:;-+=/\\'\"()[]%^_|" if c in glyphs]
glyph_list = [{'c': c, 'l': glyphs[c]} for c in order if c in glyphs]

DYES = [  # id, Türkçe ad, banner RGB
 ('white','Beyaz',0xF9FFFE), ('light_gray','Açık Gri',0x9D9D97), ('gray','Gri',0x474F52),
 ('black','Siyah',0x1D1D21), ('brown','Kahverengi',0x835432), ('red','Kırmızı',0xB02E26),
 ('orange','Turuncu',0xF9801D), ('yellow','Sarı',0xFED83D), ('lime','Açık Yeşil',0x80C71F),
 ('green','Yeşil',0x5E7C16), ('cyan','Camgöbeği',0x169C9C), ('light_blue','Açık Mavi',0x3AB3DA),
 ('blue','Mavi',0x3C44AA), ('purple','Mor',0x8932B8), ('magenta','Eflatun',0xC74EBD),
 ('pink','Pembe',0xF38BAA),
]
def lum(rgb):
    def ch(v):
        v /= 255
        return v/12.92 if v <= 0.03928 else ((v+0.055)/1.055)**2.4
    r, g, b = (rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255
    return 0.2126*ch(r) + 0.7152*ch(g) + 0.0722*ch(b)
def contrast(a, b):
    la, lb = lum(a), lum(b)
    hi, lo = max(la, lb), min(la, lb)
    return (hi+0.05)/(lo+0.05)
colors = []
for did, tr, rgb in DYES:
    fg = 'black' if contrast(rgb, 0x000000) >= contrast(rgb, 0xFFFFFF) else 'white'
    colors.append({'id': did, 'tr': tr, 'fg': fg})

# ---------------- Kafalar ----------------
heads = json.load(open(HD, encoding='utf-8'))

# -- Sekme 2: vanilla blok mini kafaları
def first_by_name(items, pref_tag):
    seen = collections.OrderedDict()
    for h in items:
        n = h['name'].strip()
        if n not in seen:
            seen[n] = h
        elif pref_tag in h['tags'] and pref_tag not in seen[n]['tags']:
            seen[n] = h
    return list(seen.values())

blocks = [h for h in heads if h['category'] == 'blocks' and 'Vanilla Block' in h['tags']
          and 'Vanilla Item' not in h['tags']]
inner = [h for h in blocks if 'Inner Layer Block' in h['tags']]
inner_names = {h['name'] for h in inner}
outer_only = [h for h in blocks if h['name'] not in inner_names and 'Outer Layer Block' in h['tags']]
chosen = first_by_name(sorted(inner + outer_only, key=lambda h: h['name']), 'Inner Layer Block')
chosen = [h for h in chosen if '(old design)' not in h['name'] and 'Barrier' not in h['name']]

def group_of(h):
    t = h['tags']
    for g, key in [('Ahşap','Wood'),('Taş','Stone'),('Maden','Ore'),('Metal','Metal'),
                   ('Değerli Taş','Gem'),('Yün','Wool')]:
        if key in t:
            return g
    return 'Diğer'
GORDER = ['Ahşap','Taş','Maden','Metal','Değerli Taş','Yün','Diğer']
block_heads = [{'n': h['name'], 'h': h['hash'], 'g': group_of(h)} for h in chosen]
block_heads.sort(key=lambda x: (GORDER.index(x['g']), x['n']))

# -- Sekme 3: harf kafaları
PUNCT = [  # (karakter, set içindeki ad)
 ('!','Exclamation Mark'),('?','Question Mark'),('.','Period'),(',','Comma'),(':','Colon'),
 (';','Semicolon'),('-','Minus'),('+','Plus'),('=','Equals'),('/','Slash'),('\\','Backslash'),
 ("'",'Apostrophe'),('"','Quote'),('(','Round Bracket (open)'),(')','Round Bracket (closed)'),
 ('[','Square Bracket (open)'),(']','Square Bracket (closed)'),('{','Curly Bracket (open)'),
 ('}','Curly Bracket (closed)'),('&','Ampersand'),('@','@'),('#','Octothorpe'),('%','Percent'),
 ('%','Percent Sign'),('$','Dollar'),('_','Underscore'),('*','Asterisk'),
]
TURK = ['Ç','Ö','Ü']
alpha = [h for h in heads if h['category'] == 'alphabet']

def build_set(tag, prefix):
    by = {}
    for h in alpha:
        if tag in h['tags'] and h['name'].startswith(prefix + ' '):
            by.setdefault(h['name'][len(prefix)+1:], h)  # ilk kayıt
    out = []
    for c in [chr(x) for x in range(ord('A'), ord('Z')+1)]:
        if c in by: out.append({'n': c, 'h': by[c]['hash']})
    for c in TURK:
        if c in by: out.append({'n': c, 'h': by[c]['hash']})
    for c in range(10):
        if str(c) in by: out.append({'n': str(c), 'h': by[str(c)]['hash']})
    used = set()
    for ch, nm in PUNCT:
        if nm in by and ch not in used:
            out.append({'n': ch, 'h': by[nm]['hash']}); used.add(ch)
    return out

letter_sets = []
letter_sets.append({'id': 'oak', 'tr': 'Meşe Tahtası', 'items': build_set('Font (Oak)', 'Oak Wood')})
letter_sets.append({'id': 'stone', 'tr': 'Taş', 'items': build_set('Font (Cleanstone)', 'Stone')})
for did, tr, _ in DYES:
    en = did.replace('_', ' ').title()
    letter_sets.append({'id': 'concrete_' + did, 'tr': 'Beton (' + tr + ')',
                        'items': build_set('Font (%s)' % en, en)})

data = {'colors': colors, 'glyphs': glyph_list, 'blocks': block_heads, 'letters': letter_sets}
os.makedirs(os.path.dirname(OUT), exist_ok=True)
json.dump(data, open(OUT, 'w', encoding='utf-8'), ensure_ascii=False, separators=(',', ':'))

print('glyph sayısı:', len(glyph_list))
print('renkler:', [(c['id'], c['fg']) for c in colors])
print('blok kafa sayısı:', len(block_heads), collections.Counter(b['g'] for b in block_heads))
for s in letter_sets:
    print(s['id'], len(s['items']), ''.join(i['n'] for i in s['items'][:60]))
print('dosya boyutu KB:', os.path.getsize(OUT)//1024)
