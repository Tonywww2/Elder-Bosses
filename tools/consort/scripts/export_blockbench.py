"""Export an editable GeckoLib project from the bound geometry and body atlas."""
import base64
import json
import uuid

from paths import GEOMETRY, TEXTURES, WORK


def uid(name):
    return str(uuid.uuid5(uuid.NAMESPACE_URL, 'elder_bosses:promised_consort/'+name))


def transform(node):
    x, y, z = node.get('pivot', (0, 0, 0))
    rx, ry, rz = node.get('rotation', (0, 0, 0))
    return dict(origin=[-x, y, z], rotation=[-rx, -ry, rz])


def element(name, index, cube):
    x, y, z = cube['origin']
    w, h, d = cube['size']
    faces = {}
    for side in ('north', 'east', 'south', 'west', 'up', 'down'):
        # Inactive end caps must stay disabled when the project is opened.
        if side not in cube['uv']:
            faces[side] = dict(uv=[0, 0, 0, 0], texture=None)
            continue
        mapping = cube['uv'][side]
        u, v = mapping['uv']
        du, dv = mapping['uv_size']
        uv = [u+du, v+dv, u, v] if side in ('up', 'down') else [u, v, u+du, v+dv]
        faces[side] = dict(uv=uv, texture=0)
    result = dict(name=f'{name}_{index:02d}', uuid=uid(f'{name}/{index}'), type='cube',
                  box_uv=False, autouv=0, color=3, export=True, faces=faces, **transform(cube))
    result['from'] = [-x-w, y, z]
    result['to'] = [-x, y+h, z+d]
    if 'inflate' in cube:
        result['inflate'] = cube['inflate']
    return result


def main():
    model = json.loads(GEOMETRY.read_text(encoding='utf-8'))['minecraft:geometry'][0]
    desc = model['description']
    width, height = desc['texture_width'], desc['texture_height']
    atlas = TEXTURES/'promised_consort.png'
    data = base64.b64encode(atlas.read_bytes()).decode('ascii')
    texture = dict(name=atlas.name, id='0', uuid=uid('atlas'), width=width, height=height,
                   uv_width=width, uv_height=height, internal=True, visible=True, path='',
                   source='data:image/png;base64,'+data)
    groups, roots, cubes = [], [], []
    tree = {b['name']: dict(uuid=uid(b['name']), children=[]) for b in model['bones']}
    for bone in model['bones']:
        name = bone['name']
        groups.append(dict(name=name, uuid=uid(name), export=True, visibility=True,
                           isOpen=False, children=[], **transform(bone)))
        children = tree[bone['parent']]['children'] if 'parent' in bone else roots
        children.append(tree[name])
        for i, cube in enumerate(bone.get('cubes', [])):
            block = element(name, i, cube)
            cubes.append(block)
            tree[name]['children'].append(block['uuid'])
    project = dict(meta=dict(format_version='5.0', model_format='geckolib_model', box_uv=False),
                   name='Promised Consort', model_identifier=desc['identifier'].removeprefix('geometry.'),
                   geckolib_modid='elder_bosses', geckolib_model_type='Entity',
                   visible_box=[desc['visible_bounds_width'], desc['visible_bounds_height'],
                                desc['visible_bounds_offset'][1]],
                   resolution=dict(width=width, height=height), elements=cubes, groups=groups,
                   outliner=roots, textures=[texture])
    path = WORK/'blockbench/promised_consort.bbmodel'
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(project, separators=(',', ':'), allow_nan=False), encoding='utf-8')
    print(f'{path.name}: {len(cubes)} cubes in {len(groups)} groups')


if __name__ == '__main__':
    main()
