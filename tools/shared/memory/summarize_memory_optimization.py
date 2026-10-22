"""Collect the optimization's independent MAT/JFR/NMT/GL evidence; preserve the historical baseline."""
import argparse
import csv
import json
from pathlib import Path
import zipfile
from summarize_heap_composition import ROOT, read, gecko, arena, nmt, gc_peak, sha

DEST=ROOT/'artifacts/memory-optimization-20261013'

def point(folder, stage):
    data=read(folder/(stage+'-composition.json'))
    resources=read(folder/(stage+'-resources.json'))
    histogram={row['class']:row for row in data['class_histogram']}
    owners=[row for row in data['static_owners'] if row['owner'].startswith('com.tonywww.elder_bosses')]
    return dict(heap_bytes=data['heap_bytes'],objects=data['objects'],
        gecko_animations=gecko(data,'ANIMATIONS'),gecko_models=gecko(data,'MODELS'),
        arena_definitions_retained_bytes=arena(data),template_payload_retained_bytes=data['structure_templates']['retained_bytes'],
        template_count=len(data['structure_templates']['templates']),
        project_static_owners=owners,source_pose_groups=data['source_pose_instance_groups'],
        native_image_pixel_bytes=data['native_images']['native_bytes'],
        registered_texture_storage_bytes=resources['registered_texture_storage_bytes'],
        particle_atlas=next(row for row in resources['textures'] if row['resource']=='minecraft:textures/atlas/particles.png'),
        cleared_types={name:histogram.get(name,{'count':0})['count'] for name in [
            'com.tonywww.elder_bosses.animation.CompactAnimation$Bank',
            'com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceFfx$Node',
            'net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate$StructureBlockInfo']},
        worlds_and_servers=data['worlds_and_servers'],nmt=nmt(folder/(stage+'-nmt.txt')))

def main():
    parser=argparse.ArgumentParser();parser.add_argument('--neo-actions',default='actions4');args=parser.parse_args()
    baseline=read(ROOT/'artifacts/memory-composition-20261013/summary.json')
    summary={'date':'2026-10-13','metric':'MAT reachable-object sum after live full-GC dump; not JVM committed or OS resident memory.',
        'baseline':'artifacts/memory-composition-20261013/summary.json',
        'controlled_scope':'Same flat-world/dependencies fixture as historical baseline; 8 GiB heap. final1 is after code/atlas fixes and before the optional 13 texture downscales; these PNGs are not loaded in idle.',
        'action_scope':'Final downscaled assets; phase-two consort actions 18/14/20, real clones, Malenia phase transition, four phantom pose samples, both arena definitions first-use and datapack reload, 3 client resource reloads, disconnect. Forge Xmx8G, Neo Xmx4G. Not a long-session/modpack stress test.',
        'cases':{},'comparison':{},'heap_dumps':[],'release_jars':[]}
    folders=[]
    for platform,version,action_label in [('forge','1.20.1-forge','actions2'),('neoforge','1.21.1-neoforge',args.neo_actions)]:
        cases={};summary['cases'][platform]=cases
        for name,label,stages in [('controlled','final1',['title','world-idle','bosses-active','reload-3','disconnected']),
                                  ('actions',action_label,['world-idle','actions-warm','reload-3','disconnected'])]:
            folder=ROOT/'build/memory-client'/version/(label+'-with');folders.append(folder)
            result=read(folder/'memory-results.json');assert result['complete']
            cases[name]={'directory':str(folder.relative_to(ROOT)),'java':result['java'],
                'points':{stage:point(folder,stage) for stage in stages},'gc_observed_heap_peak_mib':gc_peak(folder/'gc.log'),
                'jfr_allocation_categories':list(csv.DictReader((folder/'allocation-categories.csv').open(encoding='utf-8')))}
            if name=='actions':
                cases[name]['exercise']=read(folder/'action-exercise.json');cases[name]['arena_validation']=read(folder/'arena-lazy-validation.json')
                warm=cases[name]['points']['actions-warm'];out=cases[name]['points']['disconnected']
                assert warm['template_count']==45,'Expected a single set of arena templates after reload'
                assert out['template_count']==0 and all(v==0 for v in out['cleared_types'].values()),'Transient assets survived disconnect'
            for stage in stages:
                path=folder/(stage+'.hprof');print('Hashing',path.relative_to(ROOT),flush=True)
                summary['heap_dumps'].append({'path':str(path.relative_to(ROOT)),'bytes':path.stat().st_size,'sha256':sha(path)})
        before=baseline['cases'][platform]['with']['points']['world-idle'];control=baseline['cases'][platform]['without']['points']['world-idle'];after=cases['controlled']['points']['world-idle']
        summary['comparison'][platform]={'without_heap_bytes':control['heap_bytes'],'before_heap_bytes':before['heap_bytes'],'after_heap_bytes':after['heap_bytes'],
            'before_added_heap_bytes':before['heap_bytes']-control['heap_bytes'],'after_added_heap_bytes':after['heap_bytes']-control['heap_bytes'],
            'saved_heap_bytes':before['heap_bytes']-after['heap_bytes'],'before_native_pixels_bytes':before['native_image_pixel_bytes'],
            'after_native_pixels_bytes':after['native_image_pixel_bytes'],'before_registered_texture_bytes':before['texture_storage_bytes'],
            'after_registered_texture_bytes':after['registered_texture_storage_bytes'],
            'before_gc_peak_mib':baseline['cases'][platform]['with']['gc_observed_heap_peak_mib'],'after_gc_peak_mib':cases['controlled']['gc_observed_heap_peak_mib']}
    for path in ROOT.glob('versions/*/build/libs/elder_bosses-*.jar'):
        if path.name.endswith('-sources.jar'):continue
        with zipfile.ZipFile(path) as jar:
            names=jar.namelist();assert not any('memorycheck' in name or 'shader_check' in name for name in names)
            assert len([name for name in names if name.endswith('.ebanim')])==137
            assert 'assets/elder_bosses/boss/promised_consort/source_fxr_contracts.json' not in names
            assert not any('/textures/particle/promised_consort/' in name for name in names)
        summary['release_jars'].append({'path':str(path.relative_to(ROOT)),'bytes':path.stat().st_size,'sha256':sha(path)})
    summary['validations']={name:read(DEST/(name+'.json')) for name in ['curve-validation-forge','curve-validation-neoforge','fx-validation-forge','fx-validation-neoforge','texture-downscale']}
    (DEST/'summary.json').write_text(json.dumps(summary,ensure_ascii=False,indent=2),encoding='utf-8')
    with zipfile.ZipFile(DEST/'analysis-evidence.zip','w',zipfile.ZIP_DEFLATED,compresslevel=6) as archive:
        for folder in folders:
            for path in folder.iterdir():
                if path.is_file() and path.suffix in ['.json','.jsonl','.csv','.txt','.jfr','.log']:
                    archive.write(path,str(path.relative_to(ROOT)))
            for path in (folder/'screenshots').glob('*.png'):archive.write(path,str(path.relative_to(ROOT)))
        for path in (ROOT/'tools/shared/memory').glob('*'):
            if path.is_file():archive.write(path,str(path.relative_to(ROOT)))
        for path in DEST.glob('*.json'):archive.write(path,str(path.relative_to(ROOT)))
        for name in ['forge-final1.log','neo-final1.log','forge-actions2.log','neo-actions4.log',
                     'forge-memory-opt-shaders.log','neo-memory-opt-shaders.log','release-build.log']:
            path=ROOT/'build/memory-client'/name;archive.write(path,str(path.relative_to(ROOT)))
        for path in (ROOT/'build/shader-compat').glob('compat-memory-opt20261013-*/screenshots/*.png'):
            archive.write(path,str(path.relative_to(ROOT)))
        for path in (ROOT/'gradle').glob('*.gradle'):archive.write(path,str(path.relative_to(ROOT)))
        for name in ['compile_animation_curves.py','compile_fx_programs.py','CompileVfxTextures.java','memory_client.init.gradle']:
            path=ROOT/'tools/shared'/name;archive.write(path,str(path.relative_to(ROOT)))
        report=ROOT/'docs/performance/memory-optimization-20261013.md'
        if report.exists():archive.write(report,str(report.relative_to(ROOT)))
    with zipfile.ZipFile(DEST/'analysis-evidence.zip') as archive:assert archive.testzip() is None
    print('Wrote',DEST,flush=True)

if __name__=='__main__':main()
