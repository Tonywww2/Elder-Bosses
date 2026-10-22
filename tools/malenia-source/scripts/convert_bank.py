"""Convert the untouched c2120 bank; shared TRS math, character-specific evidence."""
from __future__ import annotations
import hashlib
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
WORK = ROOT / 'tools/malenia-source'
sys.path.insert(0, str(ROOT / 'tools/consort/scripts'))
import convert_source_bank as conversion
from animation_literals import preserve_decimal_constants

def main():
    conversion.WORK = WORK
    conversion.REFERENCE = ROOT / 'docs/assets/reference/elden_ring/malenia/expanded'
    conversion.CHARACTER_ID = 'c2120'
    conversion.FEET = (16, 43)
    conversion.RUNTIME_RIG = WORK / 'rig'
    conversion.PREVIEWS = ROOT / 'build/malenia-source/previews'
    conversion.VISIBLE = (0,7,8,10,11,12,16,18,38,39,43,45,65,66,67,69,71,73,76,94,95,101,105,106,107,108,114,133,137,138,142)
    conversion.EDGES = ((8,10),(10,11),(11,12),(12,16),(16,18),(8,38),(38,39),(39,43),(43,45),(7,65),(65,66),(66,67),(67,94),(94,95),(67,69),(69,71),(71,73),(73,76),(67,101),(101,105),(105,106),(106,107),(107,114),(107,108),(67,133),(133,137),(67,138),(138,142))
    for directory in (WORK/'rig/clips',WORK/'animations',WORK/'geo',conversion.PREVIEWS):
        directory.mkdir(parents=True, exist_ok=True)
    skeleton = conversion.SkeletonHKX.from_path(conversion.REFERENCE/'c2120.anibnd/skeleton.hkx').skeleton.skeleton
    conversion.BONE_NAMES = [b.name for b in skeleton.bones]
    rig = conversion.rig(skeleton)
    manifest = {}
    witnesses = (3000,3008,3011,3017,3019,3025,3030,1003030)
    for folder in sorted(conversion.REFERENCE.glob('c2120_div*.anibnd')):
        compendium = conversion.HKX.from_path(next(folder.glob('*.compendium')))
        for path in sorted(folder.glob('a*_*.hkx')):
            group, number = path.stem[1:].split('_')
            aid = int(group)*1_000_000+int(number)
            target = WORK/f'animations/source_{aid:07d}.animation.json'
            metadata = WORK/f'rig/clips/source_{aid:07d}.json'
            if target.exists() and metadata.exists():
                info = conversion.read(metadata)
                if info.get('converter_contract_version')==conversion.CONVERTER_VERSION and info['source_sha256']==hashlib.sha256(path.read_bytes()).hexdigest() and info['output_sha256']==hashlib.sha256(target.read_bytes()).hexdigest():
                    manifest[str(aid)] = info
                    continue
            animation, info, original, converted, times = conversion.convert(path,compendium,rig)
            document = {'format_version':'1.8.0','animations':{f'animation.malenia.source_{aid:07d}':animation}}
            preserve_decimal_constants(document)
            conversion.write(target, document, compact=True)
            info['output_sha256'] = hashlib.sha256(target.read_bytes()).hexdigest()
            conversion.write(metadata, info, compact=True)
            manifest[str(aid)] = info
            if aid in witnesses:
                conversion.contact_sheet(aid,original,converted,times)
            print(f'{aid}: {info["duration_seconds"]:.3f}s error={info["max_visible_joint_error_world_units"]:.6f}',flush=True)
    conversion.write(WORK/'rig/conversion_manifest.json',{'character':'c2120','source_clip_count':len(manifest),'old_animation_inputs':[], 'body_center_motion_preserved':True,'clips':manifest},compact=True)
    print(f'Converted {len(manifest)} clips',flush=True)

if __name__=='__main__': main()
