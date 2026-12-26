"""Compile the native 16×16 grids and common 1.20.1 / 1.21.1 block assets."""
import argparse
import json
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / 'blocks'))
from build_blocks import ASSETS, read_tiles

MODEL = 'elder_bosses:block/'
TEXTURE = MODEL + 'legacy/'


def read(path):
    return json.loads(path.read_text(encoding='utf-8'))


def inherited(parent, **textures):
    return {'parent': 'minecraft:block/' + parent, 'textures': {
        key: TEXTURE + value for key, value in textures.items()
    }}


def variant(name):
    return {'model': MODEL + name}


def state_from(template, name):
    # Reuse the project's known direction, shape and uvlock mappings verbatim.
    path = ASSETS / 'blockstates' / (template + '.json')
    return json.loads(path.read_text(encoding='utf-8').replace(MODEL + template, MODEL + name))


def block_assets(block, tiles):
    name, kind = block['id'], block['type']
    base = block.get('base')
    item = name
    models = {}
    if kind == 'cube':
        models[name] = inherited('cube_all', all=name)
        if name == 'belurat_cornice':
            models[name] = inherited('cube_bottom_top', side=name, bottom='belurat_sandstone', top='belurat_sandstone')
        variants = variant(name)
        if name + '_2' in tiles:
            models[name + '_2'] = inherited('cube_all', all=name + '_2')
            variants = []
            for model, weight in ((name, 3), (name + '_2', 1)):
                rotations = (0, 90, 180, 270) if name.endswith(('marble', 'sandstone')) else (0,)
                variants.extend(dict(variant(model), weight=weight, y=y) for y in rotations)
        state = {'variants': {'': variants}}
    elif kind == 'pillar':
        models[name] = inherited('cube_column', side=name, end=name + '_top')
        state = state_from('divine_pillar', name)
    elif kind == 'stairs':
        for suffix, parent in (('', 'stairs'), ('_inner', 'inner_stairs'), ('_outer', 'outer_stairs')):
            models[name + suffix] = inherited(parent, side=base, top=base, bottom=base)
        state = state_from('divine_stone_stairs', name)
    elif kind == 'slab':
        models[name] = inherited('slab', side=base, top=base, bottom=base)
        models[name + '_top'] = inherited('slab_top', side=base, top=base, bottom=base)
        state = {'variants': {
            'type=bottom': variant(name),
            'type=top': variant(name + '_top'),
            'type=double': variant(base),
        }}
    elif kind == 'wall':
        for suffix in ('_post', '_side', '_side_tall'):
            models[name + suffix] = inherited('template_wall' + suffix, wall=base)
        item = name + '_inventory'
        models[item] = inherited('wall_inventory', wall=base)
        state = state_from('divine_balustrade', name)
    elif kind == 'mechanism':
        from mechanisms import mechanism
        for lit, suffix in ((False, ''), (True, '_lit')):
            models[name + suffix] = mechanism(name, lit, block['shape'])
        state = {'variants': {'lit=false': variant(name), 'lit=true': variant(name + '_lit')}}
    else:
        raise ValueError(kind)

    yield 'blockstates/' + name, state
    yield 'models/item/' + name, {'parent': MODEL + item}
    for model, body in models.items():
        for texture in body['textures'].values():
            if not texture.startswith(TEXTURE) or texture[len(TEXTURE):] not in tiles:
                raise ValueError(f'{model}: unknown tile {texture}')
        yield 'models/block/' + model, body


def generate():
    tiles = {}
    for group in ('masonry', 'fittings'):
        for name, data in read_tiles('../legacy/blocks/' + group).items():
            if name in tiles:
                raise ValueError(f'Duplicate tile {name}')
            tiles[name] = data
            yield 'textures/block/legacy/' + name + '.png', data
    for block in read(HERE / 'blocks.json'):
        for path, body in block_assets(block, tiles):
            yield path + '.json', (json.dumps(body, indent=2) + '\n').encode()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true', help='Compare runtime assets with editable sources')
    args = parser.parse_args()
    files = dict(generate())
    for relative, data in files.items():
        path = ASSETS / relative
        existing = path.read_bytes() if path.exists() else b''
        if path.suffix == '.json':
            existing = existing.replace(b'\r\n', b'\n')
        if existing != data:
            if args.check:
                raise ValueError(f'Out of date: {path}')
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(data)
    print(f'{"Checked" if args.check else "Wrote"} {len(files)} region block assets.')


if __name__ == '__main__':
    main()
