"""Read c2120 TAE, skeleton and original motion with existing local ER decoders."""
from __future__ import annotations
import hashlib
import importlib.util
import json
import os
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
SOURCE = ROOT / 'docs/assets/reference/elden_ring/malenia/expanded'
OUT = ROOT / 'docs/assets/reference/elden_ring/malenia/analysis'
os.environ['USERPROFILE'] = str(ROOT / '.workspace-tools')

def write(name, value):
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / name).write_text(json.dumps(value, indent=2, allow_nan=False) + '\n', encoding='utf-8')

def main():
    path = ROOT / 'tools/consort/scripts/inspect_c5220_tae.py'
    spec = importlib.util.spec_from_file_location('er_tae_reader', path)
    tae = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(tae)
    tae.TAE = SOURCE / 'c2120.anibnd/c2120.tae'
    tae.OUT = OUT / 'c2120_tae_event_report.json'
    tae.main()
    from soulstruct.havok import HKX
    from soulstruct.havok.fromsoft.eldenring import AnimationHKX, SkeletonHKX
    skeleton_path = SOURCE / 'c2120.anibnd/skeleton.hkx'
    skeleton = SkeletonHKX.from_path(skeleton_path).skeleton.skeleton
    bones = []
    for i, (bone, pose) in enumerate(zip(skeleton.bones, skeleton.referencePose)):
        bones.append({'index': i, 'name': bone.name, 'parent': int(skeleton.parentIndices[i]),
                      'translation': [float(getattr(pose.translation, a)) for a in 'xyz'],
                      'rotation': [float(getattr(pose.rotation, a)) for a in 'xyzw'],
                      'scale': [float(getattr(pose.scale, a)) for a in 'xyz']})
    write('c2120_skeleton.json', {'source': skeleton_path.relative_to(ROOT).as_posix(),
                                'sha256': hashlib.sha256(skeleton_path.read_bytes()).hexdigest(), 'bones': bones})
    clips = []
    for folder in sorted(SOURCE.glob('c2120_div*.anibnd')):
        compendium = HKX.from_path(next(folder.glob('*.compendium')))
        for path in sorted(folder.glob('a*_*.hkx')):
            container = AnimationHKX.from_path(path, compendium=compendium).animation_container
            animation = container.hkx_animation
            motion = animation.extractedMotion
            root = None if motion is None else {
                'duration_seconds': float(motion.duration),
                'up': [float(x) for x in motion.up], 'forward': [float(x) for x in motion.forward],
                'samples_xyzw': [[float(x) for x in sample] for sample in motion.referenceFrameSamples]}
            group, number = path.stem[1:].split('_')
            clips.append({'animation_id': int(group) * 1_000_000 + int(number), 'file': path.relative_to(ROOT).as_posix(),
                          'sha256': hashlib.sha256(path.read_bytes()).hexdigest(),
                          'duration_seconds': float(animation.duration), 'frame_count': container.frame_count,
                          'track_count': container.track_count, 'root_motion': root})
    write('c2120_motion_report.json', clips)
    print(f'Read {len(bones)} source bones, {len(clips)} original clips; output: {OUT}', flush=True)

if __name__ == '__main__':
    main()
