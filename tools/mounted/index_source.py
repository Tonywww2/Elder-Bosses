"""Index the untouched c5020 extraction; no retargeting, resampling or runtime output."""
from pathlib import Path
import csv
import hashlib
import json
import math
import os
import re
import struct
import sys

ROOT = Path(__file__).resolve().parents[2]
REFERENCE = ROOT / 'docs/assets/reference/elden_ring/putrescent_knight'
EXPANDED = REFERENCE / 'expanded/chr'
OUT = REFERENCE / 'analysis'
os.environ['USERPROFILE'] = str(ROOT / '.workspace-tools')
sys.path.insert(0, str(ROOT / '.workspace-tools/python'))
from soulstruct.havok import HKX
from soulstruct.havok.fromsoft.eldenring import AnimationHKX, SkeletonHKX


def read(path):
    return json.loads(path.read_text(encoding='utf-8-sig'))


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def relative(path):
    return path.relative_to(REFERENCE).as_posix()


def write(name, value):
    (OUT / name).write_text(json.dumps(value, ensure_ascii=False, indent=2, allow_nan=False) + '\n', encoding='utf-8')


def table(name, fields, rows):
    with (OUT / name).open('w', encoding='utf-8-sig', newline='') as handle:
        writer = csv.DictWriter(handle, fieldnames=fields, extrasaction='ignore')
        writer.writeheader()
        writer.writerows(rows)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    archives = read(REFERENCE / 'extraction_manifest.json')
    for archive in archives:
        raw = REFERENCE / 'raw' / archive['Source'].lstrip('/')
        if raw.stat().st_size != archive['Bytes'] or digest(raw) != archive['SHA256'].lower():
            raise ValueError(f'Raw archive mismatch: {raw}')

    entries = []
    for binder in sorted(EXPANDED.glob('*bnd')):
        for row in read(binder / '_binder_entries.json'):
            path = binder / row['File']
            if path.stat().st_size != row['Bytes']:
                raise ValueError(f'Expanded entry size mismatch: {path}')
            entries.append({'binder': binder.name, 'id': row['ID'], 'source_name': row['Name'],
                            'path': relative(path), 'bytes': path.stat().st_size, 'sha256': digest(path)})

    skeleton_path = EXPANDED / 'c5020.anibnd/skeleton.hkx'
    skeleton = SkeletonHKX.from_path(skeleton_path).skeleton.skeleton
    count = len(skeleton.bones)
    if len(skeleton.parentIndices) != count or len(skeleton.referencePose) != count:
        raise ValueError('Incomplete source skeleton')
    bones = []
    for index, (bone, parent, pose) in enumerate(zip(skeleton.bones, skeleton.parentIndices, skeleton.referencePose)):
        parent = int(parent)
        if parent < -1 or parent >= count or parent == index:
            raise ValueError(f'Invalid parent for bone {index}')
        bones.append({'index': index, 'name': bone.name, 'parent_index': parent,
                      'parent_name': skeleton.bones[parent].name if parent >= 0 else None,
                      'bind_local_translation_xyz': [float(getattr(pose.translation, a)) for a in 'xyz'],
                      'bind_local_quaternion_xyzw': [float(getattr(pose.rotation, a)) for a in 'xyzw'],
                      'bind_local_scale_xyz': [float(getattr(pose.scale, a)) for a in 'xyz']})
    for bone in bones:
        ancestors = set()
        index = bone['index']
        while index >= 0:
            if index in ancestors:
                raise ValueError('Cyclic skeleton')
            ancestors.add(index)
            index = bones[index]['parent_index']
    write('skeleton.json', {'character': 'c5020', 'source': relative(skeleton_path), 'sha256': digest(skeleton_path),
                            'coordinate_space': 'Unmodified Havok source local TRS; no Minecraft axis/unit conversion',
                            'bone_count': count, 'bones': bones})
    table('skeleton.csv', ['index', 'name', 'parent_index', 'parent_name'], bones)

    main_entries = read(EXPANDED / 'c5020.anibnd/_binder_entries.json')
    declared = {row['File'].removesuffix('.blf') for row in main_entries if row['File'].endswith('.blf')}
    folders = sorted(EXPANDED.glob('c5020_div*.anibnd'))
    if {p.name.removesuffix('.anibnd') for p in folders} != declared:
        raise ValueError('Animation divisions differ from the main binder BLF declarations')
    dictionary = ROOT / '.workspace-tools/source-analysis/uxm/UXM Selective Unpack 2.4.2.0/res/EldenRingDictionary.txt'
    known = set(re.findall(r'^/chr/c5020(?:_div\d+)?\.anibnd\.dcx$', dictionary.read_text(encoding='utf-8-sig'), re.M))
    extracted = {row['Source'] for row in archives if row['Source'].endswith('.anibnd.dcx')}
    if known != extracted:
        raise ValueError(f'Animation archive coverage differs from the dictionary: {known ^ extracted}')

    clips = []
    for folder in folders:
        compendiums = list(folder.glob('*.compendium'))
        if len(compendiums) != 1:
            raise ValueError(f'Expected one matching compendium: {folder}')
        compendium_path = compendiums[0]
        compendium = HKX.from_path(compendium_path)
        for path in sorted(folder.glob('a*.hkx')):
            match = re.fullmatch(r'a(\d{3})_(\d{6})\.hkx', path.name)
            if match is None:
                raise ValueError(f'Unknown animation filename: {path}')
            container = AnimationHKX.from_path(path, compendium=compendium).animation_container
            track_bones = [int(i) for i in container.get_track_bone_indices()]
            if len(track_bones) != container.track_count or any(i < 0 or i >= count for i in track_bones):
                raise ValueError(f'Invalid bone binding: {path}')
            duration = float(container.hkx_animation.duration)
            if not math.isfinite(duration) or duration <= 0 or container.frame_count < 2:
                raise ValueError(f'Invalid animation clock: {path}')
            clips.append({'id': int(match[1]) * 1_000_000 + int(match[2]), 'file': path.name,
                          'path': relative(path), 'binder': folder.name, 'sha256': digest(path),
                          'compendium': relative(compendium_path), 'compendium_sha256': digest(compendium_path),
                          'duration_seconds': duration, 'frame_count': container.frame_count,
                          'samples_per_second': (container.frame_count - 1) / duration,
                          'transform_tracks': container.track_count, 'track_bone_indices': track_bones,
                          'animation_type': type(container.hkx_animation).__name__})
        print(f'Indexed {folder.name}: {len(list(folder.glob("a*.hkx")))} animations', flush=True)
    clips.sort(key=lambda row: row['id'])
    lookup = {row['id']: row for row in clips}
    if len(lookup) != len(clips):
        raise ValueError('Duplicate source animation IDs')

    # Preserve TAE identity separately from HKX identity, including imported/unused same-ID files.
    tae_path = EXPANDED / 'c5020.anibnd/c5020.tae'
    data = tae_path.read_bytes()
    if data[:4] != b'TAE ' or struct.unpack_from('<i', data, 8)[0] != 0x1000D:
        raise ValueError('Unsupported TAE header')
    tae_count = struct.unpack_from('<i', data, 0x54)[0]
    offset = struct.unpack_from('<q', data, 0x58)[0]
    tae_rows = []
    for i in range(tae_count):
        identity, body = struct.unpack_from('<qq', data, offset + i * 16)
        mini = struct.unpack_from('<q', data, body + 24)[0]
        if struct.unpack_from('<q', data, mini)[0] != 0:
            raise ValueError(f'Unresolved TAE header kind: {identity}')
        imported = bool(data[mini + 25])
        target = struct.unpack_from('<i', data, mini + 28)[0] if imported else identity
        if target not in lookup:
            raise ValueError(f'TAE {identity} refers to missing HKX {target}')
        tae_rows.append({'tae_id': identity, 'hkx_id': target, 'imports_hkx': imported,
                         'hkx_path': lookup[target]['path'], 'event_count': struct.unpack_from('<i', data, body + 32)[0]})
    used = {row['hkx_id'] for row in tae_rows}
    write('animations.json', {'character': 'c5020', 'count': len(clips), 'clips': clips})
    table('animations.csv', ['id', 'file', 'binder', 'duration_seconds', 'frame_count', 'samples_per_second', 'transform_tracks', 'path'], clips)
    write('tae_bindings.json', {'source': relative(tae_path), 'sha256': digest(tae_path), 'count': tae_count, 'bindings': tae_rows})
    table('tae_bindings.csv', ['tae_id', 'hkx_id', 'imports_hkx', 'event_count', 'hkx_path'], tae_rows)
    write('inventory.json', {'character': 'c5020', 'raw_archives': archives, 'expanded_entry_count': len(entries),
                             'animation_binders': sorted(extracted), 'declared_divisions': sorted(declared),
                             'skeleton_bones': count, 'animations': len(clips), 'tae_entries': tae_count,
                             'all_tae_bindings_resolved': True, 'retained_hkx_without_tae_reference': sorted(set(lookup) - used),
                             'entries': entries})
    print(f'Complete: {len(clips)} animations, {count} bones, {tae_count} TAE entries; all references resolved')


if __name__ == '__main__':
    main()
