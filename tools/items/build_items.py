"""Compile hand-authored texel grids directly into 16x16 PNGs; no image inputs or scaling.

python tools/items/build_items.py [--check] [--processed] [--packaged]
Uses only the Python standard library. Enlarged contact sheets are previews only.
"""
from pathlib import Path
import hashlib
import json
import re
import struct
import sys
import zlib
import zipfile

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent
ASSETS = ROOT / 'src/main/resources/assets/elder_bosses'
SOURCE = HERE / 'pixel_sprites.json'
HANDHELD = {'consecrated_prosthetic_blade', 'young_lion_greatsword', 'vortex_of_putrescence'}


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def relative(path):
    return path.relative_to(ROOT).as_posix()


def write_json(path, data):
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')


def png_bytes(width, height, pixels):
    def chunk(name, data):
        return struct.pack('>I', len(data)) + name + data + struct.pack('>I', zlib.crc32(name + data))
    raw = b''.join(b'\0' + bytes(component for pixel in pixels[y * width:(y + 1) * width] for component in pixel)
                   for y in range(height))
    return (b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', width, height, 8, 6, 0, 0, 0))
            + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))


def read_sprites():
    source = json.loads(SOURCE.read_text(encoding='utf-8'))
    assert source['size'] == 16 and source['transparent'] == '.'
    sprites = {}
    for item in source['sprites']:
        name = item['id']
        assert name not in sprites, f'Duplicate item: {name}'
        rows = item['rows']
        assert len(rows) == 16, f'{name}: expected 16 rows'
        for y, row in enumerate(rows):
            assert len(row) == 16, f'{name}: row {y} has {len(row)} texels, expected 16: {row}'
        palette = {'.': (0, 0, 0, 0)}
        for key, color in source['palettes'][item['palette']].items():
            palette[key] = (*bytes.fromhex(color.removeprefix('#')), 255)
        pixels = [palette[key] for row in rows for key in row]
        sprites[name] = (item, pixels)
    return source, sprites


def sprite(name):
    """The rune authoring entry point also consumes this exact native-size source."""
    return read_sprites()[1][name][1]


# Small lettering is only used on the enlarged inspection sheet, never in runtime textures.
FONT = {
    'A': '010/101/111/101/101', 'B': '110/101/110/101/110', 'C': '011/100/100/100/011',
    'D': '110/101/101/101/110', 'E': '111/100/110/100/111', 'F': '111/100/110/100/100',
    'G': '011/100/101/101/011', 'H': '101/101/111/101/101', 'I': '111/010/010/010/111',
    'J': '001/001/001/101/010', 'K': '101/101/110/101/101', 'L': '100/100/100/100/111',
    'M': '101/111/111/101/101', 'N': '101/111/111/111/101', 'O': '010/101/101/101/010',
    'P': '110/101/110/100/100', 'Q': '010/101/101/111/011', 'R': '110/101/110/101/101',
    'S': '011/100/010/001/110', 'T': '111/010/010/010/010', 'U': '101/101/101/101/111',
    'V': '101/101/101/101/010', 'W': '101/101/111/111/101', 'X': '101/101/010/101/101',
    'Y': '101/101/010/010/010', 'Z': '111/001/010/100/111', ' ': '000/000/000/000/000',
    '/': '001/001/010/100/100', '1': '010/110/010/010/111', '6': '011/100/111/101/111',
}
LABELS = ['GOLD NEEDLE', 'ROT REMEMBRANCE', 'MALENIA BLADE', 'WINGED HELM', 'AEONIA CORE',
          'HALIGTREE ROOT', 'GOD AND LORD', 'RADAHN SWORD', 'LIGHT CIRCLET', 'GATE FRAGMENT',
          'RUNE FRAGMENT', 'GREAT RUNE ARC', 'MIQUELLA RUNE', 'RADAHN RUNE', 'MALENIA RUNE',
          'REMEMBRANCE OF PUTRESCENCE', 'CONGEALED PUTRESCENCE', 'PUTRESCENCE CLEAVER', 'VORTEX OF PUTRESCENCE']


def preview(sprites, light=False):
    width, height = 5 * 176, ((len(sprites) + 4) // 5) * 208 + 40
    background = (239, 234, 222, 255) if light else (22, 29, 39, 255)
    card = (255, 251, 239, 255) if light else (33, 43, 55, 255)
    ink = (76, 64, 49, 255) if light else (232, 210, 164, 255)
    pixels = [background] * (width * height)

    def box(x, y, w, h, color):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                pixels[yy * width + xx] = color

    def text(value, x, y, scale=1):
        for char in value:
            for yy, row in enumerate(FONT[char].split('/')):
                for xx, bit in enumerate(row):
                    if bit == '1':
                        box(x + xx * scale, y + yy * scale, scale, scale, ink)
            x += 4 * scale

    text('ELDER BOSSES / NATIVE 16X16', 22, 14, 2)
    for index, (_, image) in enumerate(sprites.values()):
        x, y = index % 5 * 176 + 8, index // 5 * 208 + 42
        box(x, y, 160, 194, card)
        for sy in range(16):
            for sx in range(16):
                color = image[sy * 16 + sx]
                if color[3]:
                    box(x + 16 + sx * 8, y + 9 + sy * 8, 8, 8, color)
                    box(x + 72 + sx, y + 145 + sy, 1, 1, color)
        text(LABELS[index], x + (160 - len(LABELS[index]) * 4) // 2, y + 176)
    (HERE / ('preview-light.png' if light else 'preview.png')).write_bytes(png_bytes(width, height, pixels))


def build():
    source, sprites = read_sprites()
    outputs = []
    for name, (item, pixels) in sprites.items():
        path = ASSETS / 'textures/item' / (name + '.png')
        path.write_bytes(png_bytes(16, 16, pixels))
        outputs.append({**{key: item[key] for key in ('id', 'label', 'category', 'design')},
                        'texture': relative(path), 'model': relative(ASSETS / 'models/item' / (name + '.json')),
                        'size': [16, 16], 'palette_colors': len(set(pixels) - {(0, 0, 0, 0)}), 'sha256': sha(path)})
    write_json(HERE / 'manifest.json', {'revision': source['revision'], 'generator': 'manual texel grids',
               'source': relative(SOURCE), 'source_sha256': sha(SOURCE), 'size': [16, 16],
               'processing': 'One authored character per texel on a 16x16 canvas including negative space. No image input, resizing, smoothing or automated silhouette edits.',
               'scope': f'All {len(sprites)} standalone item textures. Block items retain their existing 3D block models.',
               'outputs': outputs, 'review': 'Native and enlarged dark/light contact sheets; no in-game test requested.'})
    preview(sprites)
    preview(sprites, light=True)


def validate():
    _, sprites = read_sprites()
    registry = (ROOT / 'src/main/java/com/tonywww/elder_bosses/platforms/registry/ModItems.java').read_text(encoding='utf-8')
    registered = set(re.findall(r'(?:ITEMS\.(?:register|registerItem)|(?<!\.)\bregister|registerBlock)\(\s*"([^"]+)"', registry))
    manifest = json.loads((HERE / 'manifest.json').read_text(encoding='utf-8'))
    assert sha(SOURCE) == manifest['source_sha256']
    assert set(sprites) <= registered
    assert set(sprites) == {path.stem for path in (ASSETS / 'textures/item').glob('*.png')}, 'Standalone item coverage differs'
    files = set()

    def model_files(model_id, stack=()):
        if model_id.startswith('minecraft:'):
            return
        assert model_id.startswith('elder_bosses:') and model_id not in stack, f'Invalid/cyclic model {model_id}'
        path = ASSETS / 'models' / (model_id.split(':', 1)[1] + '.json')
        assert path.is_file(), f'Missing model: {path}'
        files.add(path)
        doc = json.loads(path.read_text(encoding='utf-8'))
        if 'parent' in doc:
            model_files(doc['parent'], (*stack, model_id))
        for texture_id in doc.get('textures', {}).values():
            if texture_id.startswith('#'):
                continue
            # Shared block models may legitimately reference vanilla water.
            if texture_id.startswith('minecraft:'):
                continue
            assert texture_id.startswith('elder_bosses:'), f'Vanilla placeholder: {path}'
            texture = ASSETS / 'textures' / (texture_id.split(':', 1)[1] + '.png')
            assert texture.is_file(), f'Missing texture: {texture}'
            files.add(texture)

    for name in registered:
        model_files('elder_bosses:item/' + name)
    for item in manifest['outputs']:
        name = item['id']
        path = ROOT / item['texture']
        pixels = sprites[name][1]
        assert path.read_bytes() == png_bytes(16, 16, pixels), f'Runtime PNG differs from authored texels: {name}'
        assert sha(path) == item['sha256']
        assert 4 <= item['palette_colors'] <= 12, f'Unexpected palette: {name}'
        opaque = {(x, y) for y in range(16) for x in range(16) if pixels[y * 16 + x][3]}
        # Sword tips, narrow rune stems and wing tips can reach the boundary.
        assert 20 <= len(opaque) < 256, f'Empty or solid item: {name}'
        for edge in (0, 15):
            assert sum(x == edge for x, y in opaque) <= 4, f'Clipped side: {name}'
            assert sum(y == edge for x, y in opaque) <= 4, f'Clipped end: {name}'
        assert all(any((x + dx, y + dy) in opaque for dx in (-1, 0, 1) for dy in (-1, 0, 1) if (dx, dy) != (0, 0)) for x, y in opaque), f'Isolated texel: {name}'
        model = json.loads((ROOT / item['model']).read_text(encoding='utf-8'))
        assert model['textures']['layer0'] == 'elder_bosses:item/' + name
        assert model['parent'] == ('minecraft:item/handheld' if name in HANDHELD else 'minecraft:item/generated')
    if '--processed' in sys.argv:
        for version in ('1.20.1-forge', '1.21.1-neoforge'):
            for path in files:
                packed = ROOT / 'versions' / version / 'build/resources/main/assets/elder_bosses' / path.relative_to(ASSETS)
                assert packed.is_file() and sha(packed) == sha(path), f'Processed asset mismatch: {packed}'
    if '--packaged' in sys.argv:
        for version in ('1.20.1-forge', '1.21.1-neoforge'):
            jars = [p for p in (ROOT / 'versions' / version / 'build/libs').glob('elder_bosses-*.jar') if not p.name.endswith('-sources.jar')]
            assert len(jars) == 1, f'Expected one release JAR: {version}'
            with zipfile.ZipFile(jars[0]) as archive:
                for item in manifest['outputs']:
                    path = ROOT / item['texture']
                    resource = path.relative_to(ROOT / 'src/main/resources').as_posix()
                    assert archive.read(resource) == path.read_bytes(), f'Packaged sprite differs: {version}/{resource}'
    report = {'registered_items': len(registered), 'standalone_textures': len(sprites), 'native_16px': len(sprites),
              'block_item_models': len(registered - set(sprites)), 'resolved_resources': len(files),
              'processed_resources_checked': '--processed' in sys.argv, 'release_jars_checked': '--packaged' in sys.argv, 'passed': True}
    write_json(HERE / 'validation.json', report)
    print(json.dumps(report, indent=2))


if __name__ == '__main__':
    if '--check' not in sys.argv:
        build()
    validate()
