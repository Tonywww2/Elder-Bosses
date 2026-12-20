"""Join source TAE/HKX, attack parameters and FLVER attachments for the live boss."""
from __future__ import annotations
import copy
import bisect
from decimal import Decimal
import hashlib
import json
import shutil
from pathlib import Path
import numpy as np
from scipy.spatial.transform import Rotation
from ornament_motion import add_ornament_motion, PREFIX as ORNAMENT_PREFIX
from animation_literals import preserve_decimal_constants
from bake_mesh_skin import B, interp, reduce
ROOT=Path(__file__).resolve().parents[3]
WORK=ROOT/'tools/malenia-source'
REFERENCE=ROOT/'docs/assets/reference/elden_ring/malenia'
ASSETS=ROOT/'src/main/resources/assets/elder_bosses'

def read(p):return json.loads(p.read_text(encoding='utf-8-sig'))
def write(p,v):
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_text(json.dumps(v,allow_nan=False,separators=(',',':'))+'\n',encoding='utf-8')

# Ordered chains from Marenia212000_Act and observed SpEffect follow-ups.
# Winged sweep remains explicitly labelled as the existing project adaptation.
CHAINS={
 'single_slash':[[3000],[3024],[3009]],
 'double_slash':[[3000,3001,3002,3003,3004],[3000,3001,3002,3003,3013],[3000,3001,3020,3014],[3000,3005,3006],[3000,3001,3002,3027,3006],[3000,3027,3013]],
 'rapid_slashes':[[3030],[3033],[3034]],
 'running_slash':[[3008]],
 'upward_combo':[[3011,3012]],
 'kick':[[3022]],
 'thrust':[[3016],[3016,3031]],
 'grab_impale':[[3015]],
 'retreat_slash':[[3007],[3025,3028],[3026,3029],[3020],[3021],[3035],[3036]],
 'waterfowl_dance':[[3010]],
 'scarlet_aeonia':[[3019]],
 'scarlet_plunge':[[1003030],[1003033]],
 'flying_slash':[[3017],[3017,3032],[1003031],[1003032]],
 'scarlet_phantoms':[[3037]],
 'winged_sweep':[[1003033]],
}

TRANSITION_ADAPTER={'kind':'minecraft_kneel_wing_unfold_stand', 'source_clip':20001,
                    'native_kneel_seconds':4.0, 'kneel_end_fraction':.24,
                    'stand_start_fraction':.70, 'stand_end_fraction':.96,
                    'wings_start_fraction':.26, 'wings_end_fraction':.60,
                    'source_workspace_unchanged':True}
DEATH_ADAPTER={'kind':'minecraft_full_body_collapse_and_hold', 'source_clip':20001,
               'native_collapse_end_seconds':6.0, 'duration_seconds':8.0,
               'replaces_unresolved_additive_clip':9000, 'source_workspace_unchanged':True}

def adapt_death(animation):
    """Use a complete native collapse, not the unresolved 9000 additive layer."""
    cut=DEATH_ADAPTER['native_collapse_end_seconds'];duration=DEATH_ADAPTER['duration_seconds']
    for tracks in animation['bones'].values():
        for channel,keys in tracks.items():
            ordered=sorted((float(t),v) for t,v in keys.items());times=[t for t,_ in ordered]
            i=max(0,bisect.bisect_right(times,cut)-1)
            terminal=copy.deepcopy(ordered[i][1])
            if i<len(ordered)-1 and times[i]<cut:
                weight=(cut-times[i])/(times[i+1]-times[i])
                terminal=[float(a)+(float(b)-float(a))*weight for a,b in zip(ordered[i][1],ordered[i+1][1])]
                terminal=[format(Decimal(str(v)),'f') if 0<abs(v)<1e-6 else v for v in terminal]
            result={f'{t:.8f}':copy.deepcopy(v) for t,v in ordered if t<cut}
            result[f'{cut:.8f}']=terminal
            result[f'{duration:.8f}']=copy.deepcopy(terminal)
            tracks[channel]=result
    animation['animation_length']=duration
    animation['minecraft_presentation_adapter']=DEATH_ADAPTER

def adapt_phase_transition(animation):
    """Retiming of the intact native kneel, including its baked skin controls.

    Stop before the native prone collapse. Hold the kneel while wings unfold,
    then reverse that same prefix to stand before the opening takeoff. No
    individual body/root channels are frozen, re-posed or independently mixed.
    """
    duration=animation['animation_length']; kneel=TRANSITION_ADAPTER['native_kneel_seconds']
    down=duration*TRANSITION_ADAPTER['kneel_end_fraction']
    rise=duration*TRANSITION_ADAPTER['stand_start_fraction']
    standing=duration*TRANSITION_ADAPTER['stand_end_fraction']
    for tracks in animation['bones'].values():
        for channel,keys in tracks.items():
            ordered=sorted((float(t),v) for t,v in keys.items())
            times=[t for t,_ in ordered]
            def sample(t):
                index=bisect.bisect_right(times,t)-1
                if index<0:return copy.deepcopy(ordered[0][1])
                if index==len(ordered)-1 or times[index]==t:return copy.deepcopy(ordered[index][1])
                left,right=ordered[index],ordered[index+1]
                weight=(t-left[0])/(right[0]-left[0])
                out=[float(a)+(float(b)-float(a))*weight for a,b in zip(left[1],right[1])]
                return [format(Decimal(str(v)),'f') if 0<abs(v)<1e-6 else v for v in out]
            knots=sorted({0.0,kneel}|{t for t in times if 0<t<kneel})
            result={f'{t/kneel*down:.8f}':sample(t) for t in knots}
            result[f'{rise:.8f}']=sample(kneel)
            for t in reversed(knots):result[f'{rise+(kneel-t)/kneel*(standing-rise):.8f}']=sample(t)
            result[f'{duration:.8f}']=sample(0)
            tracks[channel]=result
    animation['minecraft_presentation_adapter']=TRANSITION_ADAPTER

def adapt_rapid_grip(animation):
    """Keep the rigid hilt in the palm while preserving the authored blade rotation."""
    bones={b['name']:b for b in read(WORK/'geo/malenia.geo.json')['minecraft:geometry'][0]['bones']}
    hand,blade=bones['frame_114'],bones['frame_108']
    assert hand['parent']==blade['parent']=='src_107_R_Forearm'
    offset=np.subtract(hand['pivot'],blade['pivot'])

    def rotation(angles):
        return B@Rotation.from_euler('xyz',(angles+hand['rotation'])*[-1,-1,1],degrees=True).as_matrix()@B

    # 3034 starts mid-combo, so calibrate all three variants from the closed grip
    # at the start of 3030. Both pivots are expressed relative to the forearm.
    reference=read(WORK/'animations/source_0003030.animation.json')
    rest=next(iter(reference['animations'].values()))['bones']
    def first(name,channel):
        return interp(rest[name][channel],[0.],[0,0,0])[0]
    grip=rotation(first('frame_114','rotation')).T@(
        first('frame_108','position')-offset-first('frame_114','position'))

    tracks=animation['bones']['frame_114']
    knots=np.array(sorted({float(t) for c in ('rotation','position') for t in tracks[c]}))
    angles=interp(tracks['rotation'],knots,[0,0,0])
    # Subdivide fast wrist turns so linear position playback follows the arc.
    steps=np.maximum(1,np.ceil(np.abs(np.diff(angles,axis=0)).sum(axis=1)/5).astype(int))
    times=np.concatenate([np.linspace(a,b,n,endpoint=False) for a,b,n in zip(knots,knots[1:],steps)]+[knots[-1:]])
    positions=offset+interp(tracks['position'],times,[0,0,0])+rotation(interp(tracks['rotation'],times,[0,0,0]))@grip
    animation['bones']['frame_108']['position']=reduce(times,positions,.001)

def runtime_animation(hid,rig,known_bones):
    source=20001 if hid==9000 else hid
    document=read(WORK/f'animations/source_{source:07d}.animation.json')
    animation=next(iter(document['animations'].values()))
    animation['bones']={name:tracks for name,tracks in animation['bones'].items() if name in known_bones}
    for b in rig['bones']:
        tracks=animation['bones'].setdefault(b['transform_bone_name'],{})
        for channel,neutral in [('rotation',[0,0,0]),('position',[0,0,0]),('scale',[1,1,1])]:
            tracks.setdefault(channel,{'0.00000000':neutral})
    if hid==20001:adapt_phase_transition(animation)
    if hid==9000:adapt_death(animation)
    if [hid] in CHAINS['rapid_slashes']:adapt_rapid_grip(animation)
    add_ornament_motion(animation)
    result={'format_version':'1.8.0','animations':{f'animation.malenia.source_{hid:07d}':animation}}
    preserve_decimal_constants(result)
    return result

def presentation_only(hid):
    """Regenerate only the changed presentation and its current hash entries."""
    rig=read(ASSETS/'boss/malenia/source_rig.json')
    known={b['name'] for phase in ('malenia','malenia_phase_two')
           for b in read(ASSETS/f'geo/malenia/{phase}.geo.json')['minecraft:geometry'][0]['bones']}
    target=ASSETS/f'animations/malenia/source/source_{hid:07d}.animation.json'
    write(target,runtime_animation(hid,rig,known))
    bank_path=ASSETS/'boss/malenia/source_bank.json';bank=read(bank_path)
    entry=bank['clips'][str(hid)]
    entry['minecraft_presentation_adapter']=TRANSITION_ADAPTER if hid==20001 else DEATH_ADAPTER
    if hid==9000:
        entry['original_duration_seconds']=read(WORK/'rig/clips/source_0009000.json')['duration_seconds']
        entry['duration']=DEATH_ADAPTER['duration_seconds']
    write(bank_path,bank)
    manifest_path=WORK/'rig/runtime_manifest.json';manifest=read(manifest_path)
    manifest['source_data_sha256']=hashlib.sha256(bank_path.read_bytes()).hexdigest();write(manifest_path,manifest)
    assets_path=WORK/'current_assets.json';assets=read(assets_path)
    for path in (target,bank_path):
        entry=next(f for f in assets['files'] if f['runtime']==path.relative_to(ROOT).as_posix())
        entry['sha256']=hashlib.sha256(path.read_bytes()).hexdigest()
    write(assets_path,assets)
    print('Regenerated presentation',hid,'and current hashes only')

def appearance_only(ornaments=False):
    """Publish the two meshes/atlases without touching any native animation."""
    assets_path=WORK/'current_assets.json';manifest=read(assets_path)
    paths=[]
    for phase in ('malenia','malenia_phase_two'):
        path=ASSETS/f'geo/malenia/{phase}.geo.json';old=read(path)
        new=read(WORK/f'geo/{phase}.geo.json')
        old_bones={b['name']:{k:v for k,v in b.items() if k!='cubes'} for b in old['minecraft:geometry'][0]['bones']}
        new_bones={b['name']:{k:v for k,v in b.items() if k!='cubes'} for b in new['minecraft:geometry'][0]['bones']}
        if ornaments:
            core=lambda bones:{n:b for n,b in bones.items() if not n.startswith(ORNAMENT_PREFIX)}
            assert core(old_bones)==core(new_bones), 'Ornaments must preserve every existing source/skin control'
            expected={name for row in read(WORK/'rig/ornament_controls.json')['chains'] for name in row['controls']}
            assert {n for n in new_bones if n.startswith(ORNAMENT_PREFIX)}==expected
        else:
            assert old_bones==new_bones, 'Appearance publication must preserve every joint and control'
        if phase=='malenia':
            for b in new['minecraft:geometry'][0]['bones']:
                if b['name'].startswith('phase_two_') or '__phase_two_' in b['name']:b.pop('cubes',None)
        write(path,new);paths.append(path)
        texture=ASSETS/f'textures/entity/malenia/{phase}.png'
        shutil.copyfile(WORK/f'textures/{phase}.png',texture);paths.append(texture)
        entry=next(m for m in manifest['models'] if m['phase']==phase)
        entry['bones']=len(new_bones)
        entry['cubes']=sum(len(b.get('cubes',[])) for b in new['minecraft:geometry'][0]['bones'])
    if ornaments:
        report=[]
        for path in sorted((ASSETS/'animations/malenia/source').glob('*.animation.json')):
            document=read(path)
            for name,animation in document['animations'].items():
                core=lambda:{n:v for n,v in animation['bones'].items() if not n.startswith(ORNAMENT_PREFIX)}
                before=copy.deepcopy(core())
                bends=add_ornament_motion(animation)
                assert before==core(), 'Ornaments changed a body or skin track'
                report.append({'animation':name,'body_tracks_unchanged':True,'bends':bends})
            preserve_decimal_constants(document);write(path,document);paths.append(path)
        write(WORK/'rig/ornament_motion.json',{'kind':'minecraft_chain_pose_adapter','controls':4,'animations':report})
    for path in paths:
        relative=path.relative_to(ROOT).as_posix()
        entry=next((f for f in manifest['files'] if f['runtime']==relative),None)
        if entry is None:entry={'runtime':relative};manifest['files'].append(entry)
        entry['sha256']=hashlib.sha256(path.read_bytes()).hexdigest()
    write(assets_path,manifest)
    print('Published both appearances; source/skin transforms unchanged; ornaments updated:',ornaments)

def main():
    tae={c['animation_id']:c for c in read(REFERENCE/'analysis/c2120_tae_event_report.json')}
    motion={c['animation_id']:c for c in read(REFERENCE/'analysis/c2120_motion_report.json')}
    params=read(REFERENCE/'dependencies/params/c2120_param_report.json')['Params']
    behaviors={r['Cells']['behaviorJudgeId']:r['Cells'] for r in params['BehaviorParam']['Rows']}
    attacks={r['ID']:r['Cells'] for r in params['AtkParam_Npc']['Rows']}
    bullets={r['ID']:r['Cells'] for r in params['Bullet']['Rows']}
    rig=read(WORK/'rig/source_bone_map.json')
    write(ASSETS/'boss/malenia/source_rig.json',rig)
    anchors=read(WORK/'rig/attachments.json')
    geometry={phase:read(WORK/f'geo/{phase}.geo.json') for phase in ('malenia','malenia_phase_two')}
    known_bones={b['name'] for g in geometry.values() for b in g['minecraft:geometry'][0]['bones']}
    locomotion={}
    runtime_ids={clip for options in CHAINS.values() for chain in options for clip in chain}
    runtime_ids.update({20,2000,2001,2002,2003,2100,4100,8100,9000,20001,20002,3038})
    runtime_ids.update(i+1000000 for i in (3000,3001,3004,3005,3006,3010,3011,3012,3025,3026))
    clips={}
    for aid,c in tae.items():
        if aid not in runtime_ids:continue
        hid=aid
        seen=set()
        while hid not in motion:
            if hid in seen or hid not in tae:raise ValueError(f'Unresolved TAE/HKX {aid} -> {hid}')
            seen.add(hid);hid=tae[hid]['mini_header'].get('import_hkx_source_animation_id',-1)
            if hid<0:break
        if hid not in motion:continue
        write(ASSETS/f'animations/malenia/source/source_{hid:07d}.animation.json',runtime_animation(hid,rig,known_bones))
        events=[]
        for e in c['events']:
            if e['type'] not in (0,1,2,5,66,67,95,96,129,224,304):continue
            f=e['fields'];entry={'index':e['index'],'type':e['type'],'start':e['start_frame']/30,'end':e['end_frame']/30 if e['end_frame']<1000000 else -1,'fields':f}
            judge=f.get('Behavior Judge ID');behavior=behaviors.get(judge)
            if judge is not None:
                entry['judge']=judge
                if not behavior:
                    if e['type'] in (1,304):raise ValueError(f'Missing behavior {aid}:{judge}')
                    # Phase-two TAE retains bullet references 700/720/730, but
                    # the local regulation has no c2120 behavior rows for them.
                    # Preserve that gap as evidence rather than invent a row.
                    entry['unresolved_common_behavior']=True;events.append(entry);continue
                entry['behavior']=behavior
                if behavior['refType']==0:
                    entry['attack']=attacks.get(behavior['refId'])
                elif behavior['refType']==1:
                    entry['bullet']=bullets.get(behavior['refId'])
                if entry.get('attack') is None and entry.get('bullet') is None:
                    entry['unresolved_parameter']=behavior['refId']
                    if e['type']==1 and judge==350:
                        # The live lateral-cut TAE must still make contact.
                        # This is an explicit MC adapter, not a recovered 350 row.
                        entry['attack']=attacks[behaviors[340]['refId']]
                        entry['minecraft_contact_adapter_from_judge']=340
            events.append(entry)
        clips[str(aid)]={'pose_id':hid,'original_hkx_id':hid,'duration':motion[hid]['duration_seconds'],
                         'root_motion':motion[hid]['root_motion'],'events':events,
                         'source_sha256':motion[hid]['sha256']}
        if hid==20001:clips[str(aid)]['minecraft_presentation_adapter']=TRANSITION_ADAPTER
        if hid==9000:
            clips[str(aid)]['minecraft_presentation_adapter']=DEATH_ADAPTER
            clips[str(aid)]['original_duration_seconds']=clips[str(aid)]['duration']
            clips[str(aid)]['duration']=DEATH_ADAPTER['duration_seconds']
    # Only names of presentation states are retained. Every alias contains
    # freshly converted native curves, never hand-authored legacy animation.
    aliases={'dormant':(20,90),'idle_phase_one':(20,90),'idle_phase_two':(20,90),
             'walk':(2000,32),'walk_back':(2001,36),'strafe_left':(2002,36),
             'strafe_right':(2003,36),'run':(2100,20),'turn_left':(20,90),'turn_right':(20,90)}
    for name,(aid,ticks) in aliases.items():
        a=read(ASSETS/f'animations/malenia/source/source_{aid:07d}.animation.json')['animations'][f'animation.malenia.source_{aid:07d}']
        scale=ticks/20/a['animation_length'];a['animation_length']=ticks/20;a['loop']=True
        for tracks in a['bones'].values():
            for channel,keys in tracks.items():
                tracks[channel]={f'{float(t)*scale:.8f}':value for t,value in keys.items()}
        locomotion['animation.malenia.'+name]=a
    write(ASSETS/'animations/malenia/source/locomotion.animation.json',{'format_version':'1.8.0','animations':locomotion})
    # Only live body/state/actor poses belong in the mod. Keep all 146 source
    # conversions in the authoring workspace, and share imported HKX curves.
    live_poses={c['pose_id'] for c in clips.values()}
    folder=(ASSETS/'animations/malenia/source').resolve()
    assert folder.is_relative_to(ROOT.resolve())
    for path in folder.glob('source_*.animation.json'):
        if int(path.name.split('_')[1].split('.')[0]) not in live_poses:path.unlink()
    # Phase two uses these TAE variants even when the underlying HKX is imported.
    phase_variants={str(i):i+1000000 for i in (3000,3001,3004,3005,3006,3010,3011,3012,3025,3026)}
    write(ASSETS/'boss/malenia/source_bank.json',{'character':'c2120','fps':30,'clips':clips,'attachments':anchors,
          'chains':CHAINS,'phase_two_variants':phase_variants,'phase_two_waterfowl':3038,
          'project_added_skills':['winged_sweep'],'source_attack_damage_is_evidence_only':True,
          'source_state_info_filters':[355,356,312],'adaptation':'Minecraft damage, effects, multiplayer targeting and configurable timing remain project rules.'})
    for phase in ('malenia','malenia_phase_two'):
        g=geometry[phase]
        if phase=='malenia':
            for b in g['minecraft:geometry'][0]['bones']:
                if b['name'].startswith('phase_two_') or '__phase_two_' in b['name']:b.pop('cubes',None)
        write(ASSETS/f'geo/malenia/{phase}.geo.json',g)
        shutil.copyfile(WORK/f'textures/{phase}.png',ASSETS/f'textures/entity/malenia/{phase}.png')
    write(WORK/'rig/runtime_manifest.json',{'clips':len(clips),'chains':CHAINS,'phase_two_variants':phase_variants,'project_added_skills':['winged_sweep'],'source_data_sha256':hashlib.sha256((ASSETS/'boss/malenia/source_bank.json').read_bytes()).hexdigest()})
    aggregate=read(WORK/'rig/conversion_manifest.json')
    for identity in aggregate['clips']:
        aggregate['clips'][identity]=read(WORK/f'rig/clips/source_{int(identity):07d}.json')
    write(WORK/'rig/conversion_manifest.json',aggregate)
    files=[]
    paths=[ASSETS/'boss/malenia/source_rig.json',ASSETS/'boss/malenia/source_bank.json',
           ASSETS/'geo/malenia/malenia.geo.json',ASSETS/'geo/malenia/malenia_phase_two.geo.json']
    paths+=sorted((ASSETS/'animations/malenia/source').glob('*.animation.json'))
    paths+=[ASSETS/f'textures/entity/malenia/{phase}.png' for phase in ('malenia','malenia_phase_two')]
    for p in paths:
        files.append({'runtime':p.relative_to(ROOT).as_posix(),'sha256':hashlib.sha256(p.read_bytes()).hexdigest()})
    write(WORK/'current_assets.json',{'schema':1,'character':'c2120','role':'active_source_migration',
          'source_bones':rig['source_bone_count'],'source_clips':146,'live_tae_clips':len(clips),'live_pose_banks':len(live_poses),
          'old_animation_inputs':0,'models':[{'phase':name,'bones':len(g['minecraft:geometry'][0]['bones']),
          'cubes':sum(len(b.get('cubes',[])) for b in g['minecraft:geometry'][0]['bones'])} for name,g in geometry.items()],
          'files':files})
    print('Integrated source bank:',len(clips),'TAE clips')

if __name__=='__main__':
    import sys
    if '--transition-only' in sys.argv:presentation_only(20001)
    elif '--death-only' in sys.argv:presentation_only(9000)
    elif '--appearance-only' in sys.argv:appearance_only()
    elif '--ornaments-only' in sys.argv:appearance_only(ornaments=True)
    else:main()
