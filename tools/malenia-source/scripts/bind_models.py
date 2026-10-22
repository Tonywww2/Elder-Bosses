"""Bind both Minecraft meshes to c2120, then generate the current appearance/UVs.

Source joints drive the limbs and weapon. Torso strips use affine skin controls;
no original animation is altered and no legacy animation is read.
"""
from __future__ import annotations
import copy
import hashlib
import json
import math
import sys
from pathlib import Path
import numpy as np

ROOT = Path(__file__).resolve().parents[3]
WORK = ROOT/'tools/malenia-source'
sys.path.insert(0,str(ROOT/'tools/consort/scripts'))
from bind_model import align, json_euler, norm, sub, point, IDENTITY
from refine_mesh import crop_y
from refine_appearance import refine_model

def read(p): return json.loads(p.read_text(encoding='utf-8-sig'))
def write(p,v):
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_text(json.dumps(v,indent=2,allow_nan=False)+'\n',encoding='utf-8')

def main():
    rig=read(WORK/'rig/source_bone_map.json')
    source={b['source_index']:b for b in rig['bones']}
    mapping={'root':0,'control':7,'pelvis':8,'body':65,'chest':67,'neck':94,'head':95,
             'upper_arm_l':71,'forearm_l':73,'hand_l':76,'fingers_l':76,
             'prosthetic_arm_r':105,'prosthetic_forearm_r':107,'prosthetic_hand_r':114,
             'blade_mount':108,'blade':108,'blade_root':108,'blade_tip':108,
             'prosthetic_leg_l':10,'prosthetic_shin_l':12,'foot_l':16,
             'thigh_r':38,'shin_r':39,'prosthetic_foot_r':43,
             'wing_root_l':133,'wing_root_r':138,'aeonia_core':0}
    chains={'upper_arm_l':'forearm_l','forearm_l':'hand_l',
            'prosthetic_arm_r':'prosthetic_forearm_r','prosthetic_forearm_r':'prosthetic_hand_r',
            'prosthetic_leg_l':'prosthetic_shin_l','prosthetic_shin_l':'foot_l',
            'thigh_r':'shin_r','shin_r':'prosthetic_foot_r'}
    mapping['prosthetic_fingers_r']=114
    mapping['thumb_l']=77
    mapping['thumb_l_tip']=78
    mapping['prosthetic_thumb_r']=115
    chains['thumb_l']='thumb_l_tip'
    for finger in range(4):
        mapping[f'finger_l_{finger}']=80+finger*3
        mapping[f'finger_l_tip_{finger}']=81+finger*3
        chains[f'finger_l_{finger}']=f'finger_l_tip_{finger}'
    model=read(WORK/'rig/source_model_attachments.json')
    by_name={b['source_name']:b for b in rig['bones']}
    anchors={}
    for d in model['dummies']:
        parent=model['bones'][d['parent_bone_index']] if d['parent_bone_index']>=0 else None
        identity=parent is None or parent['parent_index']==-1 and max(map(abs,parent['translation']+parent['rotation_radians']))<1e-6
        bone=model['bones'][d['attach_bone_index']] if d['attach_bone_index']>=0 else None
        matched=by_name.get(bone['name']) if bone else None
        if identity:
            anchors[str(d['reference_id'])]={'bone':matched['source_index'] if matched else 0,'point':d['position']}
    write(WORK/'rig/attachments.json',anchors)
    controls=[]
    reports=[]
    for phase in ('malenia','malenia_phase_two'):
        inp=ROOT/f'tools/malenia/geo/{phase}.geo.json'
        # Saved binding inputs are independent of later production resource writes.
        write(WORK/f'inputs/{phase}.geo.json',read(inp))
        old=read(inp)['minecraft:geometry'][0]
        old_bones={b['name']:b for b in old['bones']}
        new=copy.deepcopy(read(WORK/'geo/source_rig_calibration.geo.json'))
        geo=new['minecraft:geometry'][0]
        for b in geo['bones']: b.pop('cubes',None)
        transforms={};indices=dict(mapping);records=[]
        for b in old['bones']:
            name=b['name'];index=indices.get(name)
            if index is None:
                index=indices[b['parent']];indices[name]=index
                transforms[name]=transforms[b['parent']]
            if name not in transforms:
                anchor=b['pivot'];target=source[index]['geometry_pivot'];rotation=IDENTITY;scale=.70
                if name in chains:
                    child=chains[name];first=sub(old_bones[child]['pivot'],anchor);second=sub(source[indices[child]]['geometry_pivot'],target)
                    rotation=align(first,second);scale=norm(second)/norm(first)
                elif name in ('hand_l','prosthetic_hand_r'):
                    rotation=transforms['forearm_l' if name=='hand_l' else 'prosthetic_forearm_r'][2]
                elif name=='prosthetic_fingers_r':
                    rotation=transforms['prosthetic_hand_r'][2]
                elif name.startswith('finger_l_tip_'):
                    rotation=transforms['finger_l_'+name.rsplit('_',1)[1]][2]
                elif name in ('foot_l','prosthetic_foot_r'):
                    scale=target[1]/anchor[1]
                elif name.startswith('blade'):
                    anchor=old_bones['prosthetic_hand_r']['pivot'];target=source[108]['geometry_pivot']
                    tip=[x*16 for x in anchors['10']['point']]
                    direction=sub(old_bones['blade_tip']['pivot'],anchor)
                    rotation=align(direction,sub(tip,target));scale=norm(sub(tip,target))/norm(direction)
                transforms[name]=(anchor,target,rotation,scale)
            anchor,target,rotation,scale=transforms[name]
            def fit(p):return [round(target[k]+scale*(p[k]-anchor[k]),8) for k in range(3)]
            cubes=copy.deepcopy(b.get('cubes',[]))
            for cube in cubes:
                cube['origin']=fit(cube['origin']);cube['size']=[round(v*scale,8) for v in cube['size']]
                if 'pivot' in cube:cube['pivot']=fit(cube['pivot'])
                if 'inflate' in cube:cube['inflate']*=scale
            # Keep the public presentation marker names, with correct source parents.
            bone={'name':name,'parent':source[index]['target_name'],'pivot':target,'rotation':json_euler(rotation)}
            if cubes:bone['cubes']=cubes
            if name in ('blade_root','blade_tip'):
                original=old_bones[name]['pivot']
                offset=point(rotation,sub(original,anchor))
                bone['pivot']=[round(target[k]+scale*offset[k],8) for k in range(3)]
                bone.pop('rotation',None)
            if name=='aeonia_core':bone.pop('cubes',None) # world bloom owns the flower, never an actor-local duplicate
            if name.startswith('petal_'):bone.pop('cubes',None)
            geo['bones'].append(bone)
            records.append({'mesh':name,'source_index':index,'scale':scale})
        # One continuous rest-space map for pelvis, abdomen, chest and neck.
        levels=[(30,8),(33.6,65),(37.8,66),(42,67),(48,94)]
        def torso(p):
            a,b=levels[0],levels[1]
            for lo,hi in zip(levels,levels[1:]):
                a,b=lo,hi
                if p[1]<=hi[0]:break
            t=(p[1]-a[0])/(b[0]-a[0]);pa=source[a[1]]['geometry_pivot'];pb=source[b[1]]['geometry_pivot']
            return [p[0]*.70,pa[1]+t*(pb[1]-pa[1]),p[2]*.70+pa[2]+t*(pb[2]-pa[2])]
        joints=[8,65,66,67]
        def weights(y):
            for a,b in zip(joints,joints[1:]):
                lo,hi=source[a]['geometry_pivot'][1],source[b]['geometry_pivot'][1]
                if y<=lo:return {a:1}
                if y<hi:
                    t=(y-lo)/(hi-lo);return {a:1-t,b:t}
            return {67:1}
        meshes={b['name']:b for b in geo['bones']}
        phase_controls=[]
        for name in ('pelvis','body','chest','neck','phase_two_body','armor_torso','armor_waist'):
            meshes[name].pop('cubes',None)
            for ci,cube in enumerate(old_bones[name].get('cubes',[])):
                if 'rotation' in cube or name.startswith('armor'):
                    parts=[cube]
                else:
                    lo=cube['origin'][1];hi=lo+cube['size'][1];n=max(1,math.ceil((torso([0,hi,0])[1]-torso([0,lo,0])[1])/.65))
                    parts=[crop_y(cube,lo+(hi-lo)*i/n,lo+(hi-lo)*(i+1)/n) for i in range(n)]
                for pi,part in enumerate(parts):
                    c=copy.deepcopy(part);origin=torso(c['origin']);end=torso([c['origin'][k]+c['size'][k] for k in range(3)])
                    c['origin']=origin;c['size']=[end[k]-origin[k] for k in range(3)]
                    if 'pivot' in c:c['pivot']=torso(c['pivot'])
                    center=[(origin[k]+end[k])/2 for k in range(3)]
                    if len(parts)>1:c['origin'][1]-=.12;c['size'][1]+=.24
                    influences=weights(center[1]);key=f'mesh_skin_{phase}__{name}_{ci:02d}_{pi:02d}'
                    if len(influences)==1:
                        geo['bones'].append({'name':key,'parent':source[next(iter(influences))]['target_name'],'pivot':center,'cubes':[c]})
                    else:
                        geo['bones'].append({'name':key,'parent':source[7]['target_name'],'pivot':center})
                        parent=key;shears=[]
                        for plane,axis in (('xy',2),('xz',1),('yz',0)):
                            for suffix,angle in (('stretch',-45),('basis',45)):
                                child=key+'_'+plane+'_'+suffix;rotation=[0,0,0];rotation[axis]=angle
                                geo['bones'].append({'name':child,'parent':parent,'pivot':center,'rotation':rotation});shears.append(child);parent=child
                        geo['bones'][-1]['cubes']=[c]
                        phase_controls.append({'name':key,'shear_bones':shears,'pivot':center,'weights':{str(k):v for k,v in influences.items()},'cube_half_size':[v/2 for v in c['size']]})
        controls.append(phase_controls)
        geo['description'].update(identifier='geometry.elder_bosses.'+phase,
                texture_width=old['description']['texture_width'],texture_height=old['description']['texture_height'],
                visible_bounds_width=24,visible_bounds_height=20,visible_bounds_offset=[0,4,0])
        refine_model(phase,new,old,source,records)
        write(WORK/f'geo/{phase}.geo.json',new)
        reports.append({'phase':phase,'input_sha256':hashlib.sha256(inp.read_bytes()).hexdigest(),'bones':len(geo['bones']),'skin_controls':len(phase_controls),'bindings':records})
    # Both meshes need independently derived controls; phase-specific names avoid collisions.
    merged={}
    for cs in controls:
        for c in cs:
            previous=merged.get(c['name'])
            if previous and previous!=c:raise ValueError('Phase meshes require separate skin curves: '+c['name'])
            merged[c['name']]=c
    write(WORK/'rig/mesh_refinement.json',{'version':'c2120_continuous_torso_v1','skin_controls':list(merged.values()),'phases':reports})
    print('Bound both models; affine skin controls:',len(merged))

if __name__=='__main__':main()
