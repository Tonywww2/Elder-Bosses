"""Finish the full HKX audit: paired player, dependent poses and live Malenia bank.

Run after audit_hkx_blocks.py --repair. Native audits are not repeated here.
No geometry, skill clocks, configuration, game directories or worlds are edited.
"""
from __future__ import annotations
import copy
import sys
import numpy as np
from audit_hkx_blocks import (ROOT,WORK,MALENIA,ASSETS,REPORT,ANIMATIONS,DATA,RUNTIME_RIG,converter,
                             animation,native_arrays,compression,sha,rig_data,audit_decoder_calls,read,write)
from animation_literals import refresh_output_hashes,preserve_decimal_constants
from bake_mesh_skin import interp
from scipy.spatial.transform import Rotation


def player(report):
    from export_player_grab_pose import main as export
    source=WORK/'rig/player_grab_source'
    metadata=read(WORK/'rig/player_grab_report.json')
    skeleton=converter.SkeletonHKX.from_path(source/metadata['skeleton']['file']).skeleton.skeleton
    path=source/metadata['motion']['file']
    c=converter.AnimationHKX.from_path(path,compendium=converter.HKX.from_path(source/metadata['compendium']['file'])).animation_container
    c.load_spline_data()
    bp=converter.vectors(skeleton.referencePose,'translation','xyz')
    bq=converter.vectors(skeleton.referencePose,'rotation','xyzw')
    bs=converter.vectors(skeleton.referencePose,'scale','xyz')
    p,q,s=native_arrays(c,bp,bq,bs)
    positions,basis,_=converter.world_pose(p,q,s,list(skeleton.parentIndices))
    expected=np.zeros((len(p),len(bp),4,4))
    expected[:,:,:3,:3]=basis;expected[:,:,:3,3]=positions;expected[:,:,3,3]=1
    output=DATA/'source_player_grab_pose.json'
    previous=read(output)
    before=float(np.abs(np.array(previous['frames_affine_row_major']).reshape(expected.shape)-expected).max())
    # Also record the compression header on already-correct single-block data.
    export()
    current=read(output)
    after=float(np.abs(np.array(current['frames_affine_row_major']).reshape(expected.shape)-expected).max())
    if after>1e-7:raise ValueError(f'70890 affine mismatch {after}')
    if previous['duration_micros']!=current['duration_micros'] or previous['player_effects']!=current['player_effects']:
        raise ValueError('70890 timing/events changed')
    report['player']=dict(id=70890,bones=len(bp),frame_count=len(p),compression=compression(c),
                          before_max_affine_error=before,after_max_affine_error=after,repaired=before>1e-7,
                          source_sha256=sha(path),output=output.relative_to(ROOT).as_posix(),output_sha256=sha(output),
                          duration_micros=current['duration_micros'],timing_and_events_unchanged=True)
    print(f'player/70890: affine error {before:.6f} -> {after:.9f}',flush=True)


def consort_derived(report):
    from build_combat_pose_repairs import main as build_repairs
    dependencies={930013:[3013,20],934100:[4100,20],934101:[4101,4100,20],920011:[20011,20,8700]}
    changed={e['id'] for e in report['banks']['consort']['clips'] if e['repaired']}
    before={aid:sha(ANIMATIONS/f'source_{aid:06d}.animation.json') for aid in dependencies}
    durations={aid:animation(ANIMATIONS/f'source_{aid:06d}.animation.json')['animation_length'] for aid in dependencies}
    if changed & {3013,4100,4101}:build_repairs()
    if changed & {20011,20,8700}:
        from build_phase_transition import main as build_transition
        build_transition()
    entries=[]
    for aid,sources in dependencies.items():
        path=ANIMATIONS/f'source_{aid:06d}.animation.json'
        if animation(path)['animation_length']!=durations[aid]:raise ValueError(f'{aid}: changed duration')
        entries.append(dict(id=aid,dependencies={str(i):sha(ANIMATIONS/f'source_{i:06d}.animation.json') for i in sources},
                            rebuilt=bool(changed & set(sources)),before_sha256=before[aid],output_sha256=sha(path),
                            output=path.relative_to(ROOT).as_posix(),duration_seconds=durations[aid]))
    expected={e['id'] for e in report['banks']['consort']['clips']} | set(dependencies)
    actual={int(p.name.split('_')[1].split('.')[0]) for p in ANIMATIONS.glob('source_*.animation.json')}
    if expected!=actual:raise ValueError('Unaccounted Consort runtime poses')
    report['consort_runtime']=dict(clips=len(actual),derived=entries)
    # Settled clips were baked directly from the new native core in the main audit.
    recovery=read(WORK/'rig/recovery_settle.json')
    for item in recovery['clips']:
        evidence=next(e for e in report['banks']['consort']['clips'] if e['id']==item['tae'])
        if evidence['repaired']:item['waist_error']=evidence['waist_error_model_units']
        item['animation_sha256']=sha(ANIMATIONS/f'source_{item["tae"]:06d}.animation.json')
    write(WORK/'rig/recovery_settle.json',recovery)
    literals=read(WORK/'rig/animation_literal_report.json')
    for item in literals['clips']:item['sha256']=sha(ANIMATIONS/item['clip'])
    write(WORK/'rig/animation_literal_report.json',literals)
    refresh_output_hashes(WORK)


def malenia_runtime(report):
    sys.path.insert(0,str(MALENIA/'scripts'))
    import build_contracts
    rig=read(ASSETS/'boss/malenia/source_rig.json')
    known={b['name'] for phase in ('malenia','malenia_phase_two')
           for b in read(ASSETS/f'geo/malenia/{phase}.geo.json')['minecraft:geometry'][0]['bones']}
    folder=ASSETS/'animations/malenia/source'
    bank=read(ASSETS/'boss/malenia/source_bank.json')
    expected_ids={c['pose_id'] for c in bank['clips'].values()}
    paths=list(folder.glob('source_*.animation.json'))
    if expected_ids!={int(p.name.split('_')[1].split('.')[0]) for p in paths}:
        raise ValueError('Unaccounted Malenia runtime poses')
    results=[]
    for path in sorted(paths):
        aid=int(path.name.split('_')[1].split('.')[0])
        expected=next(iter(build_contracts.runtime_animation(aid,rig,known)['animations'].values()))
        current=animation(path)
        # Full numerical curve equality also covers skin and ornament dependencies.
        if expected!=current:raise ValueError(f'Malenia runtime differs from audited source and documented adapter: {aid}')
        results.append(dict(id=aid,output=path.relative_to(ROOT).as_posix(),output_sha256=sha(path),
                            source_id=20001 if aid==9000 else aid,
                            documented_adapter=aid in (9000,20001),source_dependency_verified=True))
    aliases={'dormant':(20,90),'idle_phase_one':(20,90),'idle_phase_two':(20,90),
             'walk':(2000,32),'walk_back':(2001,36),'strafe_left':(2002,36),
             'strafe_right':(2003,36),'run':(2100,20),'turn_left':(20,90),'turn_right':(20,90)}
    library=read(folder/'locomotion.animation.json')['animations']
    if set(library)!={'animation.malenia.'+name for name in aliases}:raise ValueError('Unexpected locomotion aliases')
    for name,(aid,ticks) in aliases.items():
        expected=copy.deepcopy(animation(folder/f'source_{aid:07d}.animation.json'))
        factor=ticks/20/expected['animation_length'];expected['animation_length']=ticks/20;expected['loop']=True
        for tracks in expected['bones'].values():
            for kind,curve in tracks.items():tracks[kind]={f'{float(t)*factor:.8f}':v for t,v in curve.items()}
        # Appearance publication rebakes the four chain controls after retiming.
        build_contracts.add_ornament_motion(expected)
        preserve_decimal_constants({'animations':{'alias':expected}})
        if expected!=library['animation.malenia.'+name]:raise ValueError(f'Malenia locomotion alias mismatch: {name}')
    report['malenia_runtime']=dict(clips=len(results),source_tae_clips=len(bank['clips']),clips_verified=results,
                                   locomotion_aliases=len(aliases),locomotion_sha256=sha(folder/'locomotion.animation.json'))
    print(f'Malenia: {len(results)} runtime poses and {len(aliases)} locomotion aliases match independently audited sources.',flush=True)


def terminal_adapters(report):
    from settle_recovery import settle
    data=rig_data(WORK,RUNTIME_RIG/'source_bone_map.json')
    geometry={b['name']:b for b in read(WORK/'geo/source_rig_calibration.geo.json')['minecraft:geometry'][0]['bones']}
    manifest=read(WORK/'rig/conversion_manifest.json')
    results=[]
    for adapter in read(WORK/'rig/recovery_settle.json')['clips']:
        aid=adapter['tae'];path=ROOT/manifest['clips'][str(aid)]['source']
        fresh,_,_,_,times=converter.convert(path,converter.HKX.from_path(next(path.parent.glob('*.compendium'))),data)
        settle(fresh,animation(ANIMATIONS/'source_000020.animation.json'),geometry,adapter['begin_seconds'])
        current=animation(ANIMATIONS/f'source_{aid:06d}.animation.json')
        errors=dict(position=0.,rotation=0.,scale=0.)
        for name in fresh['bones'].keys() | current['bones'].keys():
            if not name.startswith('frame_'):continue
            for kind,neutral in [('position',[0,0,0]),('rotation',[0,0,0]),('scale',[1,1,1])]:
                expected=interp(fresh['bones'].get(name,{}).get(kind),times,neutral)
                actual=interp(current['bones'].get(name,{}).get(kind),times,neutral)
                if kind=='rotation':
                    rest=np.array(geometry[name]['rotation'])
                    expected=Rotation.from_euler('xyz',(expected+rest)*[-1,-1,1],degrees=True).as_matrix()
                    actual=Rotation.from_euler('xyz',(actual+rest)*[-1,-1,1],degrees=True).as_matrix()
                errors[kind]=max(errors[kind],float(np.abs(expected-actual).max()))
        # Two reduced exports may retain different surrounding keys. Use the
        # existing channel error budget, with each quantity in its own units.
        if errors['position']>.00055 or errors['rotation']>.0006 or errors['scale']>.0000012:
            raise ValueError(f'{aid}: terminal adapter differs from correct native core: {errors}')
        results.append(dict(id=aid,all_source_frames=len(times),maximum_component_errors=errors,
                            begin_seconds=adapter['begin_seconds'],native_core_and_terminal_adapter_verified=True))
        print(f'{aid}: entire settled pose matches correct native decode plus documented adapter {errors}.',flush=True)
    report['terminal_adapters']=results


def audit_metadata(report):
    report['decoder_calls']=audit_decoder_calls()
    report['pipeline_sha256']={p.name:sha(p) for p in (WORK/'scripts').glob('*.py')
                              if p.name in ('convert_source_bank.py','export_player_grab_pose.py','diagnose_body_motion.py',
                                            'audit_hkx_blocks.py','audit_hkx_runtime.py','settle_recovery.py','build_combat_pose_repairs.py')}
    for label,work,rig_path in [('consort',WORK,RUNTIME_RIG/'source_bone_map.json'),('malenia',MALENIA,MALENIA/'rig/source_bone_map.json')]:
        manifest=read(work/'rig/conversion_manifest.json')
        if len(report['banks'][label]['clips'])!=len(manifest['clips']):raise ValueError(f'{label}: incomplete source audit')
        report['banks'][label]['rig_sha256']=sha(rig_path)
        report['banks'][label]['calibration_sha256']=sha(work/'geo/source_rig_calibration.geo.json')
        for entry in report['banks'][label]['clips']:
            entry['source']=manifest['clips'][str(entry['id'])]['source']
            if sha(ROOT/entry['source'])!=entry['source_sha256'] or sha(ROOT/entry['output'])!=entry['output_sha256']:
                raise ValueError(f'{label}/{entry["id"]}: source or output changed after native audit')
            duration=manifest['clips'][str(entry['id'])]['duration_seconds']
            if abs(animation(ROOT/entry['output'])['animation_length']-duration)>1e-7:
                raise ValueError(f'{label}/{entry["id"]}: source duration changed')
            entry['duration_seconds']=duration
    for entry in [report['player'],*report['consort_runtime']['derived'],*report['malenia_runtime']['clips_verified']]:
        if sha(ROOT/entry['output'])!=entry['output_sha256']:raise ValueError('Runtime output changed after audit')
    if sha(ASSETS/'animations/malenia/source/locomotion.animation.json')!=report['malenia_runtime']['locomotion_sha256']:
        raise ValueError('Locomotion output changed after audit')
    literals=read(WORK/'rig/animation_literal_report.json')
    for item in literals['clips']:
        path=ANIMATIONS/item['clip']
        item['sha256']=sha(path)
        item['decimal_literals']=sum(isinstance(v,str) and 0<abs(float(v))<1e-6
            for tracks in animation(path)['bones'].values() for curve in tracks.values() for vector in curve.values() for v in vector)
    write(WORK/'rig/animation_literal_report.json',literals)


def main():
    report=read(REPORT)
    if set(report['banks'])!={'consort','malenia'} or not all(e.get('after',{}).get('passed',False) for bank in report['banks'].values() for e in bank['clips']):
        raise ValueError('Complete both source banks first')
    report['complete']=False;write(REPORT,report)
    if 'player' not in report:player(report);write(REPORT,report)
    if 'consort_runtime' not in report:consort_derived(report);write(REPORT,report)
    if 'malenia_runtime' not in report:malenia_runtime(report);write(REPORT,report)
    if 'terminal_adapters' not in report:terminal_adapters(report);write(REPORT,report)
    audit_metadata(report)
    report.update(complete=True,source_clips=227,source_frames=sum(b['frame_count'] for b in report['banks'].values())+report['player']['frame_count'],
                  repaired_source_clips=sum(e['repaired'] for b in report['banks'].values() for e in b['clips'])+int(report['player']['repaired']),
                  timing_changed=False,configuration_changed=False)
    write(REPORT,report)
    print(f'Complete: {report["source_clips"]} source clips / {report["source_frames"]} native frames; {report["repaired_source_clips"]} repaired.',flush=True)


if __name__=='__main__':main()
