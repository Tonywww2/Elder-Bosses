"""Rebuild only 3017/3028 from native compression blocks, with independent witnesses.

No timing edits or pose joins. Original HKX, geometry, config and other clips are
read-only. The native witness path uses the block clock in the HKX header, not
the converter's decoder argument or its emitted animation as the reference.
"""
import copy
import hashlib
import numpy as np
from scipy.spatial.transform import Rotation
import convert_source_bank as converter
from bake_mesh_skin import Source, bake, read, write
from animation_literals import preserve_decimal_constants, refresh_output_hashes
from paths import WORK, RUNTIME_RIG, ANIMATIONS


def main():
    rig=read(RUNTIME_RIG/'source_bone_map.json')['bones']
    calibration=read(WORK/'geo/source_rig_calibration.geo.json')['minecraft:geometry'][0]
    geometry={b['name']:b for b in calibration['bones']}
    parents=[b['source_parent_index'] for b in rig]
    bp=np.array([b['bind_local_translation'] for b in rig])
    bq=np.array([b['bind_local_quaternion_xyzw'] for b in rig])
    data=(parents,bp,bq,[b['transform_bone_name'] for b in rig],np.array([b['bind_world_position'] for b in rig]),
          Rotation.from_quat([b['bind_world_quaternion_xyzw'] for b in rig]).as_matrix(),
          np.array([geometry[b['transform_bone_name']]['rotation'] for b in rig]))
    skin_source=Source(read(RUNTIME_RIG/'source_bone_map.json'),calibration)
    controls=read(WORK/'rig/mesh_refinement.json')['skin_controls']
    manifest=read(WORK/'rig/conversion_manifest.json')
    skin_report=read(WORK/'rig/mesh_skin_bake.json')
    literal_path=WORK/'rig/animation_literal_report.json'
    literal_report=read(literal_path) if literal_path.exists() else None
    report={'cause':'transform_track_count passed as max_frames_per_block; stale v2 clips',
            'native_reference':'HKX blockDuration/frameDuration, independent of converter block indexing',
            'timing_changed':False,'bone_indices':converter.VISIBLE,'clips':{}}
    for identity in (3017,3028):
        folder=converter.REFERENCE/'c5220_div00.anibnd'
        path=folder/f'a000_{identity:06d}.hkx'
        compendium=converter.HKX.from_path(next(folder.glob('*.compendium')))
        container=converter.AnimationHKX.from_path(path,compendium=compendium).animation_container
        container.load_spline_data();header=container.hkx_animation
        tracks=list(container.get_track_bone_indices());root_track=tracks.index(7)
        # Reproduce the erroneous call exactly, without using it for output.
        wrong=container.spline_data.to_interleaved_transforms(container.frame_count,container.track_count)
        wrong_root=[frame[root_track].translation.y for frame in wrong]
        native=[]
        stride=round(header.blockDuration/header.frameDuration)
        for index in range(container.frame_count):
            block=min(int(index*header.frameDuration/header.blockDuration),len(container.spline_data.blocks)-1)
            local=index-block*stride
            native.append([t.get_trs_transform_at_frame(local) for t in container.spline_data.blocks[block]])
        positions=np.tile(bp,(len(native),1,1));quats=np.tile(bq,(len(native),1,1));scales=np.ones_like(positions)
        for track,bone in enumerate(tracks):
            transforms=[frame[track] for frame in native]
            positions[:,bone]=converter.vectors(transforms,'translation','xyz')
            quats[:,bone]=converter.vectors(transforms,'rotation','xyzw')
            scales[:,bone]=converter.vectors(transforms,'scale','xyz')
        reference,_,_=converter.world_pose(positions,quats,scales,parents)
        animation,info,_,converted,times=converter.convert(path,compendium,data)
        native_error=float(np.linalg.norm(reference[:,converter.VISIBLE]-converted[:,converter.VISIBLE],axis=2).max())
        if native_error>.0025:raise ValueError(f'{identity}: independent native pose error {native_error}')
        extra=set()
        for attempt in range(16):
            skin,error,count,pending=bake(animation,controls,skin_source,60,extra)
            if error<=.04:break
            extra.update(pending)
        if error>.04:raise ValueError(f'{identity}: waist bake error {error}')
        core=copy.deepcopy(animation['bones']);animation['bones'].update(skin)
        document={'format_version':'1.8.0','animations':{f'animation.promised_consort.source_{identity:06d}':animation}}
        literal_count=preserve_decimal_constants(document)
        output=ANIMATIONS/f'source_{identity:06d}.animation.json';write(output,document)
        info['output_sha256']=hashlib.sha256(output.read_bytes()).hexdigest()
        if literal_report is not None:
            literal_report['clips']=[c for c in literal_report['clips'] if c['clip']!=output.name]
            literal_report['clips'].append({'clip':output.name,'decimal_literals':literal_count,'sha256':info['output_sha256']})
        write(WORK/f'rig/clips/source_{identity:06d}.json',info);manifest['clips'][str(identity)]=info
        skin_report['clips']=[c for c in skin_report['clips'] if c['clip']!=output.name]
        skin_report['clips'].append({'clip':output.name,'sample_rate':60,'samples':count,
            'midpoint_corner_error_model_units':error,'animation_sha256':info['output_sha256'],
            'core_source_channel_sha256':hashlib.sha256(converter.json.dumps(core,sort_keys=True,separators=(',',':')).encode()).hexdigest()})
        selected=sorted(set([0,len(times)-1,*range(240,min(410,len(times)),3),253,254,255,256,257,376,377,378,379,380]))
        report['clips'][str(identity)]={'source_sha256':info['source_sha256'],'output_sha256':info['output_sha256'],
            'compression':info['compression'],'duration_seconds':info['duration_seconds'],
            'wrong_decode_root_y_min_max':[float(min(wrong_root)),float(max(wrong_root))],
            'native_root_y_min_max':[float(positions[:,7,1].min()),float(positions[:,7,1].max())],
            'maximum_native_joint_error':native_error,'maximum_waist_error_model_units':error,
            'times':times[selected].tolist(),'source':reference[selected][:,converter.VISIBLE].round(8).tolist()}
        print(f'{identity}: wrong Root max {max(wrong_root):.6f}; native {positions[:,7,1].max():.6f}; '
              f'joint error {native_error:.6f}; waist {error:.6f}',flush=True)
    skin_report['clips']=[c for c in skin_report['clips'] if c['clip']!='source_930017.animation.json']
    skin_report['max_midpoint_corner_error_model_units']=max(c['midpoint_corner_error_model_units'] for c in skin_report['clips'])
    if literal_report is not None:
        literal_report['clips']=[c for c in literal_report['clips'] if c['clip']!='source_930017.animation.json']
        literal_report['clips'].sort(key=lambda c:c['clip'])
        write(literal_path,literal_report)
    write(WORK/'rig/conversion_manifest.json',manifest);write(WORK/'rig/mesh_skin_bake.json',skin_report)
    write(WORK/'rig/gravity_meteor_conversion.json',report)
    refresh_output_hashes(WORK)


if __name__=='__main__':main()
