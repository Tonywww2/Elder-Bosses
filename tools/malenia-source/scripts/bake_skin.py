"""Bake only geometry controls; verify midpoint errors without editing source TRS."""
from pathlib import Path
import copy
import sys
import hashlib
ROOT=Path(__file__).resolve().parents[3]
WORK=ROOT/'tools/malenia-source'
sys.path.insert(0,str(ROOT/'tools/consort/scripts'))
import bake_mesh_skin as skin
from animation_literals import preserve_decimal_constants

def main():
    rig=skin.read(WORK/'rig/source_bone_map.json')
    geometry=skin.read(WORK/'geo/source_rig_calibration.geo.json')['minecraft:geometry'][0]
    source=skin.Source(rig,geometry,(0,7,8,65,66,67),(8,65,66,67))
    controls=skin.read(WORK/'rig/mesh_refinement.json')['skin_controls']
    reports=[]
    for path in sorted((WORK/'animations').glob('source_*.animation.json')):
        aid=int(path.name.split('_')[1].split('.')[0])
        if aid>=40000 and aid<1000000 or aid in (2000000,2002000,2030000):continue
        document=skin.read(path);animation=next(iter(document['animations'].values()))
        animation['bones']={k:v for k,v in animation['bones'].items() if not k.startswith('mesh_skin_')}
        digest=skin.digest(animation['bones']);extra=set()
        for attempt in range(16):
            out,error,count,pending=skin.bake(animation,controls,source,60,extra)
            if error<=.04:break
            extra.update(pending)
        if error>.04:raise ValueError(f'{path.name}: skin error {error}')
        animation['bones'].update(out)
        assert skin.digest({k:v for k,v in animation['bones'].items() if not k.startswith('mesh_skin_')})==digest
        preserve_decimal_constants(document);skin.write(path,document)
        info_path=WORK/f'rig/clips/source_{aid:07d}.json'
        info=skin.read(info_path);info['output_sha256']=hashlib.sha256(path.read_bytes()).hexdigest();skin.write(info_path,info)
        reports.append({'id':aid,'error_model_units':error,'samples':count,'source_tracks_unchanged':True})
        print(aid,'skin error',round(error,6),flush=True)
    skin.write(WORK/'rig/mesh_skin_bake.json',{'controls':len(controls),'clips':reports})
    manifest=skin.read(WORK/'rig/conversion_manifest.json')
    for identity in manifest['clips']:
        manifest['clips'][identity]=skin.read(WORK/f'rig/clips/source_{int(identity):07d}.json')
    skin.write(WORK/'rig/conversion_manifest.json',manifest)

if __name__=='__main__':main()
