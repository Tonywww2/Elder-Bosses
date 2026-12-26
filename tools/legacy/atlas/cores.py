"""Offline-only overlays for reachability and isometric previews of the two arena seams.

Export a city *before* calling overlay(c). This mutates the review canvas and
disables further export. The runtime always places the original NBT structures.
"""
import sys

from city import ROOT, RESOURCES

sys.path.insert(0, str(ROOT / 'tools/consort/arena'))
from resize_arena import decode, marker_positions

ARENAS = {
    'enir_ilim': ('promised_consort', 'root', (616, 345, 136)),
    'haligtree': ('malenia', 'worldgen_root', (664, -30, 424)),
}


def _review_only():
    raise RuntimeError('Cannot export a city with its arena overlay. Export the clean city first.')


def _state(tag):
    name = str(tag['Name'])
    # Mirrors PlatformArenaPiece. Explicit air clears the authored opening.
    if name in ('minecraft:structure_block', 'minecraft:structure_void'):
        return None
    name = name.removeprefix('minecraft:').removeprefix('elder_bosses:')
    props = tag.get('Properties')
    if props:
        name += '[' + ','.join(f'{k}={v}' for k,v in sorted(props.items())) + ']'
    return name


def overlay(c):
    """Paint actual unrotated parts. Return named anchors in absolute atlas coordinates."""
    folder, root, origin = ARENAS[c.name]
    source = RESOURCES / 'data/elder_bosses/structures/arena' / folder
    markers = marker_positions(decode((source / (root+'.nbt')).read_bytes()))
    delta = tuple(a-b for a,b in zip(origin, markers['anchor:arena_origin']))
    anchors = {}
    c.export = _review_only
    for marker, local in markers.items():
        x,y,z = (a+b for a,b in zip(delta,local))
        if marker.startswith('anchor:'):
            anchors[marker[7:]] = (x,y,z)
        if not marker.startswith('part:'):
            continue
        template = decode((source / (marker[5:]+'.nbt')).read_bytes())
        palette = [_state(state) for state in template['palette']]
        for cell in template['blocks']:
            state = palette[int(cell['state'])]
            if state is not None:
                i,j,k = cell['pos']
                c.set(x+int(i), y+int(j), z+int(k), state)
        del template
    for x,y,z,u,h,v,state in c.data['seams']:
        c.box(x+480,y,z+384,u+480,h,v+384,c.blocks[state])
    return anchors
