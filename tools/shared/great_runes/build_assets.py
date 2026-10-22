"""Rebuild four rune items and the Curios slot from shared, hand-authored 16px texels."""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / 'tools/items'))
import build_items as items

ASSETS = ROOT / 'src/main/resources/assets/elder_bosses'
IDS = ['great_rune_arc', 'miquella_great_rune', 'radahn_great_rune', 'malenia_great_rune']


def main():
    for name in IDS:
        pixels = items.sprite(name)
        (ASSETS / f'textures/item/{name}.png').write_bytes(items.png_bytes(16, 16, pixels))
    # Use the same native-size silhouette; this icon is resolved through Curios' block atlas.
    slot = [(157, 153, 144, 255) if pixel[3] else (0, 0, 0, 0) for pixel in items.sprite('great_rune_arc')]
    path = ASSETS / 'textures/slot/great_rune.png'
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(items.png_bytes(16, 16, slot))
    print('Rebuilt four hand-drawn 16px rune items and the 16px special-slot icon; no resampling.')


if __name__ == '__main__':
    main()
