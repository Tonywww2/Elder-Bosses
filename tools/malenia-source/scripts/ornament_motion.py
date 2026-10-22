"""Small, deterministic chain bends derived from the current leg pose.

These four display controls do not drive source bones, contacts or root motion.
Bake after any presentation retiming so kneels, holds and locomotion stay in sync.
"""
from functools import lru_cache
from pathlib import Path
import json
import math
import sys
import numpy as np
from scipy.spatial.transform import Rotation

ROOT=Path(__file__).resolve().parents[3]
WORK=ROOT/'tools/malenia-source'
sys.path.insert(0,str(ROOT/'tools/consort/scripts'))
from bake_mesh_skin import B, Source, reduce

PREFIX='ornament_chain_'


@lru_cache(maxsize=1)
def context():
    read=lambda p:json.loads(p.read_text(encoding='utf-8'))
    rig=read(WORK/'rig/source_bone_map.json')
    base=read(WORK/'geo/source_rig_calibration.geo.json')['minecraft:geometry'][0]
    geometry=read(WORK/'geo/malenia.geo.json')['minecraft:geometry'][0]
    definitions=read(WORK/'rig/ornament_controls.json')
    bones={b['name']:b for b in geometry['bones']}
    indices=(0,7,8,10,11,12,16,38,39,43)
    return Source(rig,base,indices,(10,12,16,38,39,43)),bones,definitions


def add_ornament_motion(animation):
    source,bones,definitions=context()
    tracks=animation['bones']
    for name in list(tracks):
        if name.startswith(PREFIX):del tracks[name]
    duration=animation['animation_length']
    knots={0.,duration}
    for index in source.indices:
        for channel in tracks.get(f'frame_{index:03d}',{}).values():
            knots.update(float(t) for t in channel if 0<=float(t)<=duration)
    times=np.unique(np.concatenate((np.linspace(0,duration,max(2,math.ceil(duration*30)+1)),sorted(knots))))
    poses=source.poses(tracks,times)
    reports=[]
    for row in definitions['chains']:
        thigh,calf,foot=(10,12,16) if row['leg']=='l' else (38,39,43)
        def joint(index):
            matrix=poses[index]
            return np.einsum('nij,j->ni',matrix[:,:3,:3],source.bones[index]['geometry_pivot'])+matrix[:,:3,3]
        # Express the shin direction in the skirt's own frame. Root movement
        # and whole-body turns cancel here; only leg articulation bends chains.
        angles=np.array(bones[row['parent']].get('rotation',[0,0,0]))
        rest=B@Rotation.from_euler('xyz',angles*[-1,-1,1],degrees=True).as_matrix()@B
        direction=np.einsum('nij,nj->ni',np.linalg.inv(poses[thigh][:,:3,:3]@rest),joint(foot)-joint(calf))
        direction/=np.linalg.norm(direction,axis=1)[:,None]
        neutral=rest.T@(np.array(source.bones[foot]['geometry_pivot'])-source.bones[calf]['geometry_pivot'])
        neutral/=np.linalg.norm(neutral)
        # Use a direction component instead of wrapped Euler angles, keeping
        # extreme poses continuous and total bend at or below twelve degrees.
        bend=np.clip(direction[:,2]-neutral[2],-1,1)*definitions['max_bend_degrees']
        for name,weight in zip(row['controls'],(.4,.6)):
            values=np.zeros((len(times),3));values[:,0]=bend*weight
            tracks[name]={'rotation':reduce(times,values,.035)}
        reports.append({'leg':row['leg'],'min_degrees':round(float(bend.min()),5),
                        'max_degrees':round(float(bend.max()),5)})
    return reports
