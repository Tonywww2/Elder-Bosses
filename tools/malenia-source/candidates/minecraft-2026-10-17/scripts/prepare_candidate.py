"""Build an isolated appearance candidate; never publishes to game resources."""
import json
import hashlib
import math
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[1]
WORK = OUT.parents[1]
REPO = WORK.parents[1]
sys.path[:0] = [str(WORK / 'scripts'), str(REPO / 'tools/consort-source/scripts')]
# Locate the existing binding helpers without copying their implementation.
if not any((Path(p) / 'bind_model.py').is_file() for p in sys.path):
    sys.path.insert(0, str(next((REPO / 'tools').rglob('bind_model.py')).parent))
from refine_appearance import pack_uv, box
from bind_model import json_euler, mul, norm, point, sub


def prepare(phase):
    doc = json.loads((WORK / 'geo' / f'{phase}.geo.json').read_text(encoding='utf-8'))
    geo = doc['minecraft:geometry'][0]
    original_bones = [{k: v for k, v in b.items() if k != 'cubes'} for b in geo['bones']]
    layout = json.loads((WORK / 'appearance' / f'{phase}.atlas.json').read_text(encoding='utf-8'))
    maps = {(f['bone'], f['index']): f for f in layout['faces']}
    before = sum(len(b.get('cubes', [])) for b in geo['bones'])
    for bone in geo['bones']:
        for i, c in enumerate(bone.get('cubes', [])):
            f = maps[bone['name'], i]
            for k in ['material', 'label', 'profile', 'outline', 'wing_span', 'helmet_frame']:
                if k in f: c['_' + k] = f[k]
            if 'surface' in f: c['_surface_matrix'] = f['surface']['matrix']
            if 'strand_offset' in f:
                density = 6 if f['material'] == 'chain' or f.get('profile') else 3 if any(x in f['label'] for x in ['face','visor','feather','clasp']) else 2
                c['_strand_offset'] = f['strand_offset'] / density
        if bone['name'] == 'helm' and bone.get('cubes'):
            # The broad wing already supplies the complete silhouette. Retain
            # its root cover and real metal rim, remove two stacked surface scales.
            bone['cubes'] = [c for c in bone['cubes'] if not (c['_label'].startswith('wing_covert_') and not c['_label'].endswith('_0'))]
        if bone['name'] == 'upper_arm_l' and phase == 'malenia':
            # Four wider diagonal sleeve planes around the unchanged core.
            kept = []
            for c in bone['cubes']:
                if c['_label'].startswith('shoulder_sleeve_fold_'):
                    if int(c['_label'].split('_')[-1]) % 2 == 0: continue
                    width = c['size'][0] * 1.58
                    c['origin'][0] -= (width - c['size'][0]) / 2
                    c['size'][0] = width
                    c.pop('_profile', None)
                kept.append(c)
            bone['cubes'] = kept
        if bone['name'] == 'src_105_R_UpperArm':
            plate = next(c for c in bone['cubes'] if c['_label'] == 'upper_arm_plate')
            # Recover the existing bind frame from the original plate, so the
            # new shoulder follows precisely the same source joint and animation.
            from scipy.spatial.transform import Rotation
            bind = Rotation.from_euler('xyz', plate['rotation'], degrees=True).as_matrix().tolist()
            pivot = plate['pivot']
            kept = [c for c in bone['cubes'] if not c['_label'].startswith('pauldron_cap_')]
            for k in range(6):
                angle = (k + .5) * math.pi / 3
                cs, sn = math.cos(angle), math.sin(angle)
                start, end = [-.65, 1.45*cs, 1.45*sn], [2.45, 1.87*cs, 1.87*sn]
                tangent = [0, sn, -cs]
                delta = sub(end,start); length = norm(delta); axis = [v/length for v in delta]
                normal = [axis[1]*tangent[2]-axis[2]*tangent[1],axis[2]*tangent[0]-axis[0]*tangent[2],axis[0]*tangent[1]-axis[1]*tangent[0]]
                frame = mul(bind, [[axis[j],tangent[j],normal[j]] for j in range(3)])
                offset = point(bind,start); anchor = [pivot[j]+offset[j] for j in range(3)]
                kept.append(box([anchor[0]-.08,anchor[1]-1.14,anchor[2]-.19],
                                [length+.16,2.28,.38], 'gold', f'pauldron_main_facet_{k}', json_euler(frame), anchor))
            # Closed shoulder end prevents seeing into the shell from above.
            kept.append(box([pivot[0]-.76,pivot[1]-1.45,pivot[2]-1.45], [.32,2.9,2.9],
                            'gold','pauldron_top',plate['rotation'],pivot))
            for c in kept:
                if c['_label']=='pauldron_medallion':
                    c.pop('_profile',None)  # square inset, painted angular insignia
            bone['cubes'] = kept
    assert original_bones == [{k: v for k, v in b.items() if k != 'cubes'} for b in geo['bones']]
    atlas = pack_uv(geo)
    (OUT / 'geo' / f'{phase}.geo.json').write_text(json.dumps(doc, separators=(',',':')), encoding='utf-8')
    (OUT / 'appearance' / f'{phase}.atlas.json').write_text(json.dumps(atlas,indent=2),encoding='utf-8')
    print(f'{phase}: {before} -> {sum(len(b.get("cubes",[])) for b in geo["bones"])} cubes; {len(geo["bones"])} unchanged bones')


if __name__ == '__main__':
    recorded = json.loads((OUT / 'source-hashes.json').read_text(encoding='utf-8'))
    for phase in ['malenia', 'malenia_phase_two']:
        path = WORK / 'geo' / f'{phase}.geo.json'
        key = str(path.relative_to(REPO))
        expected = recorded.get(key) or recorded.get(key.replace('\\', '/'))
        if expected != hashlib.sha256(path.read_bytes()).hexdigest():
            raise SystemExit('Candidate inputs have changed or been promoted. Use the main authoring pipeline.')
    for phase in ['malenia','malenia_phase_two']: prepare(phase)
