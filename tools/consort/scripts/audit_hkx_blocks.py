"""Audit every source frame against the HKX block clock, optionally repairing exports.

The reference selects compressed blocks using blockDuration/frameDuration;
it never calls to_interleaved_transforms. Existing presentation adapters are
checked separately, rather than treating their intentional edits as corruption.
Run with Python 3.13 and the workspace Soulstruct/NumPy/SciPy dependencies.
"""
from __future__ import annotations
import argparse
import ast
import copy
import hashlib
import numpy as np
from scipy.spatial.transform import Rotation
import convert_source_bank as converter
from bake_mesh_skin import Source, bake, fit_wrist_guards, interp, read, write
from animation_literals import preserve_decimal_constants
from paths import ROOT, WORK, RUNTIME_RIG, ANIMATIONS, DATA

MALENIA = ROOT/'tools/malenia-source'
ASSETS = ROOT/'src/main/resources/assets/elder_bosses'
REPORT = WORK/'rig/hkx_block_audit.json'
MALENIA_VISIBLE = (0,7,8,10,11,12,16,18,38,39,43,45,65,66,67,69,71,73,76,94,95,101,105,106,107,108,114,133,137,138,142)


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def audit_decoder_calls():
    calls=[]
    for path in (ROOT/'tools').rglob('*.py'):
        tree=ast.parse(path.read_text(encoding='utf-8-sig'))
        for node in ast.walk(tree):
            if not isinstance(node,ast.Call) or not isinstance(node.func,ast.Attribute):continue
            if node.func.attr not in ('to_interleaved_transforms','to_interleaved_transforms_mp'):continue
            relative=path.relative_to(ROOT).as_posix()
            if relative=='tools/consort/scripts/convert_source_bank.py' and len(node.args)==2 and isinstance(node.args[1],ast.Name) and node.args[1].id=='maximum':
                purpose='production decoder: maxFramesPerBlock from HKX header'
            elif relative=='tools/consort/scripts/rebuild_gravity_meteor.py' and len(node.args)==2 and isinstance(node.args[1],ast.Attribute) and node.args[1].attr=='track_count':
                purpose='deliberate old-bug reproduction only; never exported'
            else:raise ValueError(f'Unreviewed spline decoder call: {relative}:{node.lineno}')
            calls.append(dict(file=relative,line=node.lineno,purpose=purpose))
    if len(calls)!=2:raise ValueError('Expected one shared production decoder and one isolated bug reproduction')
    return calls


def animation(path):
    return next(iter(read(path)['animations'].values()))


def rig_data(work, rig_path):
    rig = read(rig_path)['bones']
    calibration = read(work/'geo/source_rig_calibration.geo.json')['minecraft:geometry'][0]
    geometry = {b['name']: b for b in calibration['bones']}
    return (list(b['source_parent_index'] for b in rig),
            np.array([b['bind_local_translation'] for b in rig]),
            np.array([b['bind_local_quaternion_xyzw'] for b in rig]),
            [b['transform_bone_name'] for b in rig],
            np.array([b['bind_world_position'] for b in rig]),
            Rotation.from_quat([b['bind_world_quaternion_xyzw'] for b in rig]).as_matrix(),
            np.array([geometry[b['transform_bone_name']]['rotation'] for b in rig]))


def native_arrays(container, bp, bq, bind_scale=None):
    header = container.hkx_animation
    stride = round(header.blockDuration/header.frameDuration)
    if stride+1 != int(header.maxFramesPerBlock) or abs(stride*header.frameDuration-header.blockDuration)>1e-5:
        raise ValueError('Inconsistent native compression block clock')
    count = container.frame_count
    p = np.tile(bp, (count,1,1)); q = np.tile(bq, (count,1,1))
    s = np.ones_like(p) if bind_scale is None else np.tile(bind_scale, (count,1,1))
    blocks = container.spline_data.blocks
    tracks = list(container.get_track_bone_indices())
    for track, bone in enumerate(tracks):
        values = [blocks[min(i//stride,len(blocks)-1)][track].get_trs_transform_at_frame(i-min(i//stride,len(blocks)-1)*stride)
                  for i in range(count)]
        p[:,bone] = converter.vectors(values,'translation','xyz')
        q[:,bone] = converter.vectors(values,'rotation','xyzw')
        s[:,bone] = converter.vectors(values,'scale','xyz')
    return p,q,s


def compare(current, arrays, data, times, visible, adapter_begin=None):
    parents,bp,bq,names,bind_p,bind_r,rest = data
    p,q,s = arrays
    r = np.zeros_like(p); t = np.zeros_like(p); scale = np.ones_like(p)
    for bone,name in enumerate(names):
        tracks = current['bones'].get(name,{})
        r[:,bone] = interp(tracks.get('rotation'),times,[0,0,0])
        t[:,bone] = interp(tracks.get('position'),times,[0,0,0])/16
        scale[:,bone] = interp(tracks.get('scale'),times,[1,1,1])
    matrices = Rotation.from_euler('xyz',((r+rest)*[-1,-1,1]).reshape(-1,3),degrees=True).as_matrix().reshape(*p.shape[:2],3,3)
    matrices = converter.REFLECTION @ matrices @ converter.REFLECTION
    native_r = Rotation.from_quat(q.reshape(-1,4)).as_matrix().reshape(*p.shape[:2],3,3)
    parent_bind = np.array([np.eye(3) if parent<0 else bind_r[parent] for parent in parents])
    expected = parent_bind[None] @ native_r
    expected_t = np.einsum('bij,nbj->nbi',parent_bind,p-bp)
    mask = np.ones(p.shape[:2],dtype=bool)
    if adapter_begin is not None:
        mask[times>=adapter_begin,:] = False
        mask[:,0] = True  # Master remains native even in terminal recovery.
    rotation_error = float(np.abs(matrices-expected)[mask].max())
    position_error = float(np.abs(t-expected_t)[mask].max()*16)
    scale_error = float(np.abs(scale-s)[mask].max())
    basis = (matrices*scale[:,:,None,:]) @ bind_r.transpose(0,2,1)[None]
    world_p = np.zeros_like(p); world_r = np.zeros_like(basis)
    for bone,parent in enumerate(parents):
        if parent<0:
            world_p[:,bone] = bind_p[bone]+t[:,bone]; world_r[:,bone] = basis[:,bone]
        else:
            offset = bind_p[bone]-bind_p[parent]+t[:,bone]
            world_p[:,bone] = world_p[:,parent]+np.einsum('nij,nj->ni',world_r[:,parent],offset)
            world_r[:,bone] = world_r[:,parent] @ basis[:,bone]
    native_p,_,_ = converter.world_pose(p,q,s,parents)
    frames = np.ones(len(times),dtype=bool) if adapter_begin is None else times<adapter_begin
    fk_error = float(np.linalg.norm(world_p[frames][:,visible]-native_p[frames][:,visible],axis=2).max())
    return dict(position_model_units=position_error,rotation_matrix=rotation_error,scale=scale_error,
                visible_fk_world_units=fk_error,
                passed=position_error<=.00055 and rotation_error<=.0006 and scale_error<=.0000012 and fk_error<=.0026), native_p


def compression(c):
    h=c.hkx_animation
    return dict(max_frames_per_block=int(h.maxFramesPerBlock),transform_track_count=c.track_count,
                block_count=len(c.spline_data.blocks),block_duration_seconds=float(h.blockDuration),
                frame_duration_seconds=float(h.frameDuration))


def bake_waist(current, source, controls):
    extra=set()
    for attempt in range(16):
        skin,error,count,pending=bake(current,controls,source,60,extra)
        if error<=.04:break
        extra.update(pending)
    if error>.04:raise ValueError(f'Waist interpolation error {error}')
    current['bones'].update(skin)
    return error,count


def witness(times, native, visible):
    # Every seam, adjacent frames, endpoints, and regularly spaced samples.
    selected={0,len(times)-1,*range(0,len(times),30)}
    for seam in range(255,len(times),255):
        selected.update(range(max(0,seam-2),min(len(times),seam+3)))
    indices=sorted(selected)
    return dict(times=times[indices].tolist(),source=native[indices][:,visible].round(8).tolist())


def audit_bank(label, work, rig_path, outputs, digits, visible, repair, report):
    manifest=read(work/'rig/conversion_manifest.json')
    data=rig_data(work,rig_path)
    recovery={c['tae']:c['begin_seconds'] for c in read(WORK/'rig/recovery_settle.json')['clips']} if label=='consort' else {}
    declared={ROOT/c['source'] for c in manifest['clips'].values()}
    reference=ROOT/('docs/assets/reference/elden_ring/promised_consort_radahn/expanded' if label=='consort' else 'docs/assets/reference/elden_ring/malenia/expanded')
    actual=set(reference.glob('*_div*.anibnd/a*_*.hkx'))
    if declared!=actual:raise ValueError(f'{label}: source inventory mismatch: {actual-declared}, {declared-actual}')
    entries=[]; compendia={}
    skin_report=read(work/'rig/mesh_skin_bake.json')
    source=Source(read(rig_path),read(work/'geo/source_rig_calibration.geo.json')['minecraft:geometry'][0]) if label=='consort' else None
    controls=read(work/'rig/mesh_refinement.json')['skin_controls'] if label=='consort' else None
    report['banks'][label]=dict(source_clips=len(declared),bones=len(data[0]),clips=entries)
    for identity,info in sorted(manifest['clips'].items(),key=lambda item:int(item[0])):
        aid=int(identity); path=ROOT/info['source']
        if path.parent not in compendia:compendia[path.parent]=converter.HKX.from_path(next(path.parent.glob('*.compendium')))
        c=converter.AnimationHKX.from_path(path,compendium=compendia[path.parent]).animation_container
        c.load_spline_data()
        native=native_arrays(c,data[1],data[2])
        times=np.linspace(0,float(c.hkx_animation.duration),c.frame_count)
        output=outputs/f'source_{aid:0{digits}d}.animation.json'
        if sha(path)!=info['source_sha256'] or sha(output)!=info['output_sha256']:
            raise ValueError(f'{label}/{aid}: stale source/output manifest hash')
        before,positions=compare(animation(output),native,data,times,visible,recovery.get(aid))
        entry=dict(id=aid,frame_count=c.frame_count,compression=compression(c),source=path.relative_to(ROOT).as_posix(),source_sha256=sha(path),
                   before=before,repaired=False,output=output.relative_to(ROOT).as_posix(),output_sha256=sha(output))
        if aid in recovery:entry['native_comparison_ends_at_seconds']=recovery[aid]
        if not before['passed'] and repair:
            if label!='consort':raise ValueError(f'Unexpected Malenia failure: {aid}: {before}')
            fresh,new_info,_,_,_=converter.convert(path,compendia[path.parent],data)
            # Keep the established terminal idle adapter, derived afresh from native poses.
            if aid in recovery:
                from settle_recovery import settle
                geo={b['name']:b for b in read(work/'geo/source_rig_calibration.geo.json')['minecraft:geometry'][0]['bones']}
                settle(fresh,animation(outputs/'source_000020.animation.json'),geo,recovery[aid])
            after,_=compare(fresh,native,data,times,visible,recovery.get(aid))
            if not after['passed']:raise ValueError(f'{label}/{aid}: repaired native mismatch {after}')
            core=copy.deepcopy(fresh['bones'])
            error,count=bake_waist(fresh,source,controls)
            fit_wrist_guards(fresh,aid)
            document={'format_version':'1.8.0','animations':{f'animation.promised_consort.source_{aid:06d}':fresh}}
            preserve_decimal_constants(document);write(output,document)
            new_info['output_sha256']=sha(output)
            manifest['clips'][identity]=new_info;write(work/f'rig/clips/source_{aid:06d}.json',new_info)
            skin_report['clips']=[item for item in skin_report['clips'] if item['clip']!=output.name]
            item=dict(clip=output.name,sample_rate=60,samples=count,midpoint_corner_error_model_units=error,
                      animation_sha256=sha(output),core_source_channel_sha256=hashlib.sha256(converter.json.dumps(core,sort_keys=True,separators=(',',':')).encode()).hexdigest())
            if aid in recovery:item['recovery_adapter']='settle_recovery.py'
            skin_report['clips'].append(item)
            entry.update(repaired=True,after=after,output_sha256=sha(output),waist_error_model_units=error,
                         witnesses=witness(times,positions,visible))
            print(f'{label}/{aid}: REPAIRED; before FK {before["visible_fk_world_units"]:.6f}, after {after["visible_fk_world_units"]:.6f}; waist {error:.6f}',flush=True)
        elif not before['passed']:
            print(f'{label}/{aid}: FAILED {before}',flush=True)
        else:
            entry['after']=before
            print(f'{label}/{aid}: OK ({c.frame_count} frames, {len(c.spline_data.blocks)} blocks)',flush=True)
        entries.append(entry)
        if repair and label=='consort':
            write(work/'rig/conversion_manifest.json',manifest)
            skin_report['max_midpoint_corner_error_model_units']=max(item['midpoint_corner_error_model_units'] for item in skin_report['clips'])
            write(work/'rig/mesh_skin_bake.json',skin_report)
        write(REPORT,report)
    report['banks'][label]['frame_count']=sum(e['frame_count'] for e in entries)
    report['banks'][label]['visible_bone_indices']=list(visible)


def main():
    parser=argparse.ArgumentParser();parser.add_argument('--repair',action='store_true')
    parser.add_argument('--bank',choices=('consort','malenia','all'),default='all')
    args=parser.parse_args()
    report=dict(schema_version=1,reference='Native HKX blockDuration/frameDuration; all source frames and all local TRS; visible FK',
                thresholds=dict(position_model_units=.00055,rotation_matrix=.0006,scale=.0000012,visible_fk_world_units=.0026),
                banks={},decoder_calls=audit_decoder_calls(),complete=False)
    if args.bank in ('all','consort'):
        audit_bank('consort',WORK,RUNTIME_RIG/'source_bone_map.json',ANIMATIONS,6,converter.VISIBLE,args.repair,report)
    if args.bank in ('all','malenia'):
        audit_bank('malenia',MALENIA,MALENIA/'rig/source_bone_map.json',MALENIA/'animations',7,MALENIA_VISIBLE,args.repair,report)
    report['complete']=all(e.get('after',{}).get('passed',False) for bank in report['banks'].values() for e in bank['clips'])
    write(REPORT,report)
    if not report['complete']:raise SystemExit('Audit failed; inspect hkx_block_audit.json')
    print('All requested source clips passed independent block-clock audit.',flush=True)


if __name__=='__main__':main()
