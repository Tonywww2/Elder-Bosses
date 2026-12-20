"""Verify or export divine stone textures and their rotated model variants."""
import hashlib
import json
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / 'tools/blocks'))
import build_blocks


def outputs():
    images = build_blocks.read_tiles('divine')
    resources = {}
    for name in ('weathered_divine_stone', 'divine_flagstone', 'cracked_divine_flagstone'):
        variants = []
        for suffix in ('', '_2', '_3'):
            model = name + suffix
            assert model in images, model
            resources[f'models/block/{model}.json'] = {
                'parent': 'minecraft:block/cube_all',
                'textures': {'all': 'elder_bosses:block/' + model},
            }
            for angle in (0, 90, 180, 270):
                variants.append({'model': 'elder_bosses:block/' + model, 'y': angle, 'weight': 1 if suffix else 2})
        resources[f'blockstates/{name}.json'] = {'variants': {'': variants}}
    return images, resources


def main():
    images, resources = outputs()
    write = '--write' in sys.argv
    build_blocks.export(images, check=not write)
    report = {name: hashlib.sha256(data).hexdigest() for name, data in images.items()}
    for name, data in resources.items():
        target = build_blocks.ASSETS / name
        if write:
            target.write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8')
        else:
            assert json.loads(target.read_text(encoding='utf-8')) == data, str(target)
    print(json.dumps({'textures': len(images), 'model_resources': len(resources), 'sha256': report}, indent=2))


if __name__ == '__main__':
    main()
