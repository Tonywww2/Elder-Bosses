"""Resize the pinned v11 arena horizontally and export fixed, equivalent loader templates.

Python 3.10+ and nbtlib; --write publishes after validation, otherwise verifies production.
The source archive is immutable. Re-running never scales already enlarged geometry.
"""
from pathlib import Path
from collections import Counter
import gzip
import hashlib
import io
import json
import math
import sys
import zipfile
import nbtlib as nbt
from divine_court import court, eroded_ash

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
RESOURCES = ROOT / 'src/main/resources'
STAGE = ROOT / 'build/arena-v14'
MOD = 'elder_bosses:'
FULL = {MOD + name for name in ('weathered_divine_stone', 'divine_flagstone',
        'cracked_divine_flagstone', 'divine_masonry', 'divine_foundation', 'divine_pillar', 'root_relief_stone')}
AIR = 'minecraft:air'
VOID = 'minecraft:structure_void'


def sha(raw):
    return hashlib.sha256(raw).hexdigest()


def decode(raw):
    return nbt.File.parse(io.BytesIO(gzip.decompress(raw)))


def encode(tag):
    stream = io.BytesIO()
    tag.write(stream)
    return gzip.compress(stream.getvalue(), mtime=0)


def vector(values):
    return nbt.List[nbt.Int](values)


def marker_positions(root):
    return {str(b['nbt']['metadata']): tuple(map(int, b['pos'])) for b in root['blocks'] if 'nbt' in b}


def main():
    writing = '--write' in sys.argv
    spec = json.loads((HERE / 'resize.json').read_text())
    source = HERE / spec['source_archive']
    assert sha(source.read_bytes()) == spec['source_sha256'], 'Resize source archive changed'
    scale, radius = spec['horizontal_scale'], spec['combat_floor_radius']
    assert scale == 1.5 and radius == 68 and spec['height_scale'] == 1
    # Resample cell boundaries about the central block. Shared part boundaries use
    # the same global mapping, so the 1/2-block repetitions cannot open seams.
    def edge(value): return math.floor((value - .5) * scale + 1)
    def point(value): return math.copysign(math.floor(abs(value) * scale + .5), value)
    def anchor(position): return (int(point(position[0])), position[1], int(point(position[2])))
    def minimum(position): return (edge(position[0]), position[1], edge(position[2]))
    def maximum(position): return (edge(position[0] + 1) - 1, position[1], edge(position[2] + 1) - 1)

    STAGE.mkdir(parents=True, exist_ok=True)
    staged, hashes, counts = {}, {}, Counter()
    stonework, gate_cells = court()
    gate_top = max(y for x, y, z in gate_cells)
    foundations, floor, anchor_space, altar_positions = {}, set(), {}, set()
    with zipfile.ZipFile(source) as archive:
        baseline = json.loads(archive.read('production_manifest.json'))
        version = baseline['versions'][0]
        def read(name):
            raw = archive.read(name + '.nbt')
            assert sha(raw) == version['template_sha256'][name], 'Unpinned source template: ' + name
            return decode(raw)
        root = read('root')
        markers = marker_positions(root)
        old_origin = markers['anchor:arena_origin']
        local = {name: tuple(p[i] - old_origin[i] for i in range(3)) for name, p in markers.items()}
        local_min = tuple(-v for v in old_origin)
        new_min = minimum(local_min)
        new_origin = tuple(-v for v in new_min)
        local_max = tuple(int(root['size'][i]) - 1 - old_origin[i] for i in range(3))
        new_max = maximum(local_max)
        new_max = (new_max[0], gate_top, new_max[2])
        root['size'] = vector([new_max[i] - new_min[i] + 1 for i in range(3)])
        mapped = {}
        for block in root['blocks']:
            name = str(block['nbt']['metadata'])
            if name.startswith('part:') or name.endswith('_min'):
                position = minimum(local[name])
            elif name.endswith('_max'):
                position = maximum(local[name])
            else:
                position = anchor(local[name])
            if name in ('volume:protected_1_max', 'volume:restore_max'):
                position = (position[0], gate_top, position[2])
            mapped[name] = position
            block['pos'] = vector([position[i] + new_origin[i] for i in range(3)])
            # Structure marker NBT coordinates are kept consistent with its cell.
            for i, axis in enumerate(('x', 'y', 'z')):
                if axis in block['nbt']: block['nbt'][axis] = nbt.Int(position[i] + new_origin[i])
        anchors = {name[7:]: p for name, p in mapped.items() if name.startswith('anchor:')}
        gate_min, gate_max = mapped['volume:protected_1_min'], mapped['volume:protected_1_max']
        assert all(all(gate_min[i] <= p[i] <= gate_max[i] for i in range(3)) for p in gate_cells)
        assert all(x*x + (z+5)**2 > 72**2 and abs(x) > 1 for x, y, z in gate_cells), 'Gate obstructs the approach'
        # Only the two northern pieces carry blocks above the pinned template.
        # Keep these sparse, in a stable order, without inflating the other parts.
        crown = [p for p in stonework if p[1] > local_max[1]]
        assert crown and all(p in gate_cells for p in crown)
        altar = anchors['summon_altar']
        standing = {name: anchors[name] for name in ('arena_center', 'boss_spawn', 'phase_return', 'player_entry')}
        watched = {(x + dx, y + dy, z + dz) for x, y, z in standing.values()
                   for dx in range(-2, 3) for dy in range(-1, 6) for dz in range(-2, 3)}
        boxes = []
        for name in version['template_sha256']:
            if name == 'root': continue
            part = read(name)
            offset, new_offset = local['part:' + name], mapped['part:' + name]
            end = tuple(offset[i] + int(part['size'][i]) - 1 for i in range(3))
            new_end = maximum(end)
            upper = [(x,y,z) for x,y,z in crown if new_offset[0] <= x <= new_end[0] and new_offset[2] <= z <= new_end[2]]
            if upper:
                new_end = (new_end[0], max(y for x, y, z in upper), new_end[2])
            size = tuple(new_end[i] - new_offset[i] + 1 for i in range(3))
            boxes.append((name, new_offset, new_end))
            part['size'] = vector(size)
            palette = part['palette']
            names = [str(s['Name']) for s in palette]
            def index(block_name):
                if block_name not in names:
                    names.append(block_name)
                    palette.append(nbt.Compound({'Name': nbt.String(block_name)}))
                return names.index(block_name)
            air, masonry, paving = index(AIR), index(MOD + 'divine_masonry'), index(MOD + 'weathered_divine_stone')
            foundation = index(MOD + 'divine_foundation')
            details = {}
            def detail_index(material):
                if material in details: return details[material]
                base, _, attrs = material.partition('[')
                tag = nbt.Compound({'Name': nbt.String(AIR if material == 'air' else MOD + base)})
                if attrs:
                    tag['Properties'] = nbt.Compound({k: nbt.String(v) for k, v in
                        (pair.split('=') for pair in attrs[:-1].split(','))})
                if tag not in palette:
                    palette.append(tag)
                    names.append(str(tag['Name']))
                details[material] = palette.index(tag)
                return details[material]
            blocks = nbt.List[nbt.Compound]()
            for block in part['blocks']:
                x, y, z = (int(block['pos'][i]) + offset[i] for i in range(3))
                source_state = int(block['state'])
                for nx in range(edge(x), edge(x + 1)):
                    for nz in range(edge(z), edge(z + 1)):
                        state = source_state
                        # Keep a single functional altar at its transformed anchor.
                        if names[state] == MOD + 'consort_altar' and (nx, y, nz) != altar:
                            state = air
                        if names[state] == MOD + 'pale_sediment' and eroded_ash(nx, nz):
                            state = air
                            counts['eroded_sediment'] += 1
                        # Round the battle radius up to 68 with a fully supported rim.
                        if nx * nx + nz * nz <= radius * radius and spec['foundation_bottom_y'] <= y <= 0 and names[state] not in FULL:
                            state = paving if y == 0 else masonry if y == -1 else foundation
                            counts['rim_support_cells'] += 1
                        detail = stonework.pop((nx, y, nz), None) if y >= -8 else None
                        if detail is not None and (names[state] != VOID or (nx,y,nz) in gate_cells):
                            replacement = detail_index(detail)
                            if nx*nx + (nz+5)**2 <= 72**2 and y > 0:
                                assert names[state] not in (AIR, VOID) or names[replacement] == AIR, 'New combat obstruction'
                            if replacement != state: counts['court_changes'] += 1
                            state = replacement
                        elif detail is not None:
                            assert detail == 'air', 'Stonework outside the authored volume'
                        block_name = names[state]
                        # Omitted structure_void cells also leave the world untouched;
                        # avoid loading millions of no-op entries for the larger arena.
                        if block_name == VOID:
                            counts['omitted_structure_void'] += 1
                            continue
                        blocks.append(nbt.Compound({'pos': vector((nx - new_offset[0], y - new_offset[1], nz - new_offset[2])), 'state': nbt.Int(state)}))
                        if block_name.startswith(MOD): counts['authored_blocks'] += 1
                        elif block_name == AIR: counts['explicit_air'] += 1
                        if block_name == MOD + 'consort_altar':
                            counts['altars'] += 1
                            altar_positions.add((nx, y, nz))
                        if block_name in FULL:
                            foundations[nx, nz] = min(y, foundations.get((nx, nz), y))
                            if y == 0: floor.add((nx, nz))
                        if (nx, y, nz) in watched: anchor_space[nx, y, nz] = block_name
            for x, y, z in upper:
                state = detail_index(stonework.pop((x,y,z)))
                pos = vector((x-new_offset[0], y-new_offset[1], z-new_offset[2]))
                blocks.append(nbt.Compound({'pos': pos, 'state': nbt.Int(state)}))
                counts['authored_blocks'] += 1
                counts['court_changes'] += 1
            assert len(blocks) < 1_000_000 and all(0 < s <= 512 for s in size), 'Template budget exceeded'
            part['blocks'] = blocks
            for target in baseline['versions']:
                part['DataVersion'] = nbt.Int(target['data_version'])
                raw = encode(part)
                # The runtime NBT reader applies its own 64 MiB allocation budget.
                assert len(gzip.decompress(raw)) < 16 * 1024 * 1024
                path = STAGE / 'candidate' / target['resource_directory'] / (name + '.nbt')
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_bytes(raw)
                staged[RESOURCES / target['resource_directory'] / (name + '.nbt')] = path
                hashes.setdefault(target['target'], {})[name] = sha(raw)
            print(name, size, len(blocks), 'cells staged for both loaders', flush=True)
        for target in baseline['versions']:
            root['DataVersion'] = nbt.Int(target['data_version'])
            raw = encode(root)
            path = STAGE / 'candidate' / target['resource_directory'] / 'root.nbt'
            path.write_bytes(raw)
            staged[RESOURCES / target['resource_directory'] / 'root.nbt'] = path
            hashes[target['target']]['root'] = sha(raw)

    assert not stonework, 'Stonework outside the template pieces'
    for i, (name, lo, hi) in enumerate(boxes):
        for other, low, high in boxes[i + 1:]:
            assert any(hi[k] < low[k] or high[k] < lo[k] for k in range(3)), 'Overlapping parts: ' + name + '/' + other
    circle = {(x, z) for x in range(-radius, radius + 1) for z in range(-radius, radius + 1) if x*x + z*z <= radius*radius}
    assert circle <= floor, 'Enlarged combat floor has gaps'
    assert all(foundations[p] == spec['foundation_bottom_y'] for p in circle), 'Combat floor lost its deep foundation'
    assert counts['altars'] == 1 and altar_positions == {altar}, 'Altar must be unique and match its anchor'
    for name, (x, y, z) in standing.items():
        assert anchor_space[x, y-1, z] in FULL, 'Missing anchor support: ' + name
        assert all(anchor_space[x+dx, y+dy, z+dz] == AIR for dx in range(-2, 3) for dz in range(-2, 3) for dy in range(6)), 'Blocked standing anchor: ' + name
    lo, hi = mapped['volume:entry_min'], mapped['volume:entry_max']
    samples = sum(1 for x, z in foundations if lo[0] <= x <= hi[0] and lo[2] <= z <= hi[2]
                  or x % 8 == 0 and z % 8 == 0 or any((x+dx, z+dz) not in foundations for dx, dz in ((1,0),(-1,0),(0,1),(0,-1))))
    assert samples <= 4096, 'World generation sampling budget exceeded'
    report = {'revision': spec['revision'], 'horizontal_scale': scale, 'combat_floor_radius': radius,
              'combat_floor_cells': len(circle), 'foundation_columns': len(foundations), 'ground_samples': samples,
              'template_count_per_loader': len(boxes) + 1, 'anchors': anchors,
              'gate': {'top_y': gate_top, 'blocks': len(gate_cells), 'crown_blocks_above_source': len(crown)},
              **dict(counts),
              'parts_disjoint': True, 'standing_anchors_clear': True, 'world_tested': False}
    manifest = {**baseline, 'revision': spec['revision'], 'refinement_date': spec['date'],
                'combat_floor_radius': radius, 'horizontal_scale': scale,
                'resize_source_sha256': sha((HERE / 'resize.json').read_bytes()),
                'court_source_sha256': sha((HERE / 'divine_court.py').read_bytes()),
                'authored_blocks': counts['authored_blocks'], 'explicit_air': counts['explicit_air'],
                'foundation_columns': len(foundations), 'combat_floor_cells': len(circle),
                'v9_foundation_and_metadata_unchanged': False, 'v9_foundation_unchanged': False,
                'visual_acceptance': 'pending', 'natural_generation_in_world_verified': False,
                'spawn_revision': {'date': spec['date'], 'boss_spawn': anchors['boss_spawn'], 'height_above_arena': 4,
                                   'body_facing': 'arena_center', 'geometry_changed': True, 'existing_saves_modified': False},
                'versions': [{**v, 'template_sha256': hashes[v['target']]} for v in baseline['versions']]}
    for obsolete in ('expanded_floor_columns', 'floor_expansion_source_sha256'):
        manifest.pop(obsolete, None)
    current = json.loads((HERE / 'production_manifest.json').read_text())
    assert current['revision'] in ('promised_consort_arena_v13_divine_court', spec['revision'])
    # Do not overwrite edits made outside the declared production manifest.
    for version in current['versions']:
        for name, digest in version['template_sha256'].items():
            assert sha((RESOURCES / version['resource_directory'] / (name + '.nbt')).read_bytes()) == digest
    if writing:
        for target, candidate in staged.items(): target.write_bytes(candidate.read_bytes())
        (HERE / 'production_manifest.json').write_text(json.dumps(manifest, indent=2) + '\n')
        (HERE / 'resize_validation.json').write_text(json.dumps(report, indent=2) + '\n')
    else:
        for target, candidate in staged.items():
            assert target.read_bytes() == candidate.read_bytes(), 'Production differs from resize source: ' + str(target)
    print(json.dumps(report, indent=2))


if __name__ == '__main__':
    main()
