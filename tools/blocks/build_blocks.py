"""Export native 16x16 block textures, or verify them with --check."""
import argparse
import json
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / 'items'))
from build_items import ASSETS, png_bytes

DEST = ASSETS / 'textures/block'


def read_tiles(group):
    source = json.loads((HERE / f'{group}.json').read_text(encoding='utf-8'))
    tiles = {}
    for name, tile in source['tiles'].items():
        palette = {key: (*bytes.fromhex(color.removeprefix('#')), 255)
                   for key, color in source['palettes'][tile['palette']].items()}
        if '.' in palette or any(len(color) != 4 for color in palette.values()):
            raise ValueError(f'{name}: expected RGB colors and a reserved transparency key')
        rows = tile['rows']
        if len(rows) != 16 or any(len(row) != 16 for row in rows):
            raise ValueError(f'{name}: expected a 16x16 grid')
        if name == 'haligtree_white_petals':
            palette['.'] = (0, 0, 0, 0)
            if not any('.' in row for row in rows):
                raise ValueError(f'{name}: missing cutout')
        pixels = [palette[key] for row in rows for key in row]
        tiles[name] = png_bytes(16, 16, pixels)
    return tiles


def export(tiles, check):
    if not check:
        DEST.mkdir(parents=True, exist_ok=True)
    for name, data in tiles.items():
        path = DEST / f'{name}.png'
        if not check:
            path.write_bytes(data)
        elif path.read_bytes() != data:
            raise ValueError(f'Out-of-date block texture: {path}')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    parser.add_argument('names', nargs='*', help='Optional texture IDs without extension')
    args = parser.parse_args()
    tiles = read_tiles('divine')
    shrines = read_tiles('shrines')
    if tiles.keys() & shrines.keys():
        raise ValueError('Duplicate block texture IDs')
    tiles.update(shrines)
    if args.names:
        tiles = {name: tiles[name] for name in args.names}
    else:
        extra = {path.stem for path in DEST.glob('*.png')} - tiles.keys()
        if extra:
            raise ValueError(f'Block textures missing from source: {sorted(extra)}')
    export(tiles, args.check)
    print(f'{"Checked" if args.check else "Wrote"} {len(tiles)} native 16x16 block textures.')


if __name__ == '__main__':
    main()
