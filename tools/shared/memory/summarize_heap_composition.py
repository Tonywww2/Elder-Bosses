"""Summarize MAT retained graphs, JFR allocation samples, NMT and GL inventories without overlapping budgets."""
import csv
import hashlib
import json
from pathlib import Path
import re
import zipfile

ROOT=Path(__file__).resolve().parents[3]
DEST=ROOT/'artifacts/memory-composition-20261013'
CASES={'forge':('1.20.1-forge','prof2'),'neoforge':('1.21.1-neoforge','prof3')}
STAGES=['title','world-idle','bosses-active','reload-3','disconnected']

def read(path):return json.loads(path.read_text(encoding='utf-8'))
def mib(n):return n/2**20
def gecko(data,field):
    return next((x for x in data['static_owners'] if x['owner'].endswith('GeckoLibCache') and x['field']==field),{})
def arena(data):
    values={x['value_id']:x['retained_bytes'] for owner in data['static_owners'] if owner['owner'].endswith('ArenaWorldgen') for x in owner.get('entries',[]) if 'value_id' in x}
    return sum(values.values())
def nmt(path):
    text=path.read_text(encoding='utf-8')
    rows={k:{'reserved_bytes':int(r)*1024,'committed_bytes':int(c)*1024} for k,r,c in re.findall(r'^-\s+(.+?) \(reserved=(\d+)KB, committed=(\d+)KB\)',text,re.M)}
    return {'categories':rows,'nonheap_committed_bytes':sum(v['committed_bytes'] for k,v in rows.items() if k!='Java Heap')}
def gc_peak(path):
    points=re.findall(r' (\d+)M->(\d+)M\(',path.read_text(encoding='utf-8'))
    return max(int(a) for pair in points for a in pair) if points else None
def histogram(path):
    rows=[]
    for line in path.read_text(encoding='utf-8').splitlines():
        m=re.match(r'\s*\d+:\s+(\d+)\s+(\d+)\s+(.+?)(?: \([^)]*\))?$',line)
        if m:rows.append({'class':m[3],'count':int(m[1]),'shallow_bytes':int(m[2])})
    return rows
def sha(path):
    with path.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()

def main():
    DEST.mkdir(parents=True,exist_ok=True);summary={'date':'2026-10-13','method':{
        'tools':['Eclipse MAT 1.17.0 retained-set/dominator/GC-root API','JDK jcmd live HPROF/class_histogram/NMT','JDK Flight Recorder profile ObjectAllocationSample','OpenGL glGetTexLevelParameter','NativeImage pixel-address/size fields in HPROF'],
        'scenario':'Actual isolated clients, identical dependencies within each platform A/B, flat seed 7, render 4/simulation 5, Xms256M/Xmx8G/G1. Title, idle, spawned dormant bosses + three active rune accessories, 3 resource reloads, disconnect.',
        'metric':'MAT reachable-object shallow sum after jcmd full-GC live dump. This is not HeapMXBean pre-dump used bytes or OS resident memory.',
        'native_images':'Unique nonzero NativeImage.pixels addresses, sum of size fields; native allocation payload outside Java heap, excludes allocator overhead.',
        'gl':'Allocated TextureManager 2D levels and channel bit widths, including mipmaps. Storage bytes, not VRAM residency or driver/process working-set measurement.',
        'jfr':'Sampling estimates of cumulative allocation, not retained heap; complete profile includes initial load and 3 reloads.',
        'bounds':'One successful independent A/B profile pair per platform; not full combat, long-session or modpack stress coverage. Raw bosses-active label represents dormant spawned bosses.'},'cases':{},'breakdown':{}}
    folders=[];dump_paths=[]
    for platform,(version,label) in CASES.items():
        data_by_mode={};summary['cases'][platform]={}
        for mode in ['without','with']:
            folder=ROOT/'build/memory-client'/version/(label+'-'+mode);folders.append(folder)
            result=read(folder/'memory-results.json');assert result['complete'];points={}
            for stage in STAGES:
                raw=read(folder/(stage+'-composition.json'));data_by_mode[mode,stage]=raw
                resources=read(folder/(stage+'-resources.json'));animation=gecko(raw,'ANIMATIONS')
                points[stage]={'heap_bytes':raw['heap_bytes'],'objects':raw['objects'],'animation_cache_retained_bytes':animation.get('retained_bytes',0),
                    'animation_groups':animation.get('resource_groups_exact_retained',{}),'model_cache_retained_bytes':gecko(raw,'MODELS').get('retained_bytes',0),
                    'arena_definitions_retained_bytes':arena(raw),'template_payload_retained_bytes':raw.get('structure_templates',{}).get('retained_bytes',0),
                    'native_image_pixel_bytes':raw['native_images']['native_bytes'],'texture_storage_bytes':resources['registered_texture_storage_bytes'],
                    'worlds_and_servers':[{'class':w['class'],'retained_bytes':w['retained_bytes'],'paths':w['paths']} for w in raw['worlds_and_servers']],
                    'nmt':nmt(folder/(stage+'-nmt.txt')),'evidence':str((folder/(stage+'-composition.json')).relative_to(ROOT))}
                dump_paths.append(folder/(stage+'.hprof'))
            allocation=list(csv.DictReader((folder/'allocation-categories.csv').open(encoding='utf-8')))
            summary['cases'][platform][mode]={'directory':str(folder.relative_to(ROOT)),'java':result['java'],'points':points,
                'gc_observed_heap_peak_mib':gc_peak(folder/'gc.log'),'jfr_allocation_categories':allocation}
        with_data=data_by_mode['with','world-idle'];without_data=data_by_mode['without','world-idle'];animation=gecko(with_data,'ANIMATIONS');models=gecko(with_data,'MODELS')
        assert sum(row['shallow_bytes'] for row in animation['retained_histogram'])==animation['retained_bytes'], 'MAT histogram must partition the retained set exactly'
        animation_groups=animation['resource_groups_exact_retained'];model_groups=models['resource_groups_exact_retained']
        animation_bytes=sum(v['retained_bytes'] for k,v in animation_groups.items() if k in ['promised_consort','malenia'])
        model_bytes=sum(v['retained_bytes'] for k,v in model_groups.items() if k in ['promised_consort','malenia'])
        delta=with_data['heap_bytes']-without_data['heap_bytes'];arena_bytes=arena(with_data)
        summary['breakdown'][platform]={'heap_delta_bytes':delta,'animations_bytes':animation_bytes,'animation_share_of_delta':animation_bytes/delta,
            'models_bytes':model_bytes,'arena_bytes':arena_bytes,'remaining_delta_bytes':delta-animation_bytes-model_bytes-arena_bytes,
            'animation_retained_histogram':animation['retained_histogram'],
            'native_pixel_delta_bytes':with_data['native_images']['native_bytes']-without_data['native_images']['native_bytes'],
            'animation_resources':animation['entries'],'model_resources':models['entries'],
            'top_project_particle_images':[r for r in with_data['sprite_native_pixels'] if r['resource'].startswith('elder_bosses:')][:25]}
    warm=ROOT/'build/memory-client/1.20.1-forge/cacheprof2-with';folders.append(warm)
    warm_data=read(warm/'source-caches-warm-composition.json');warm_out=read(warm/'disconnected-composition.json')
    summary['source_cache_exercise']={'scope':'Forge only. Sequential traversal of 81 consort TAE entries (resolved hkx IDs) and 62 Malenia clip entries. LRU limits remain 8/2/24. No natural combat or maximum possible combination claim.',
        'heap_bytes':warm_data['heap_bytes'],'pose_groups':warm_data['source_pose_instance_groups'],'after_disconnect_pose_groups':warm_out['source_pose_instance_groups'],
        'after_disconnect_worlds':warm_out['worlds_and_servers'],'directory':str(warm.relative_to(ROOT))}
    dump_paths.extend(warm/(s+'.hprof') for s in ['source-caches-warm','disconnected'])
    peak=ROOT/'build/memory-client/1.20.1-forge/peakprof1-with';folders.append(peak);rows=histogram(peak/'transient-all-histogram.txt')
    summary['reload_transient']={'scope':'Forge; GC.class_histogram -all, no extra GC before this capture, includes unreachable/not-yet-collected objects. Trigger and histogram attach are different instants.',
        'trigger':read(peak/'transient-trigger.json'),'object_bytes':sum(r['shallow_bytes'] for r in rows),'object_count':sum(r['count'] for r in rows),'histogram':rows,
        'gc_observed_heap_peak_mib':gc_peak(peak/'gc.log'),'directory':str(peak.relative_to(ROOT))}
    jars=[]
    for path in ROOT.glob('versions/*/build/libs/elder_bosses-*.jar'):
        if path.name.endswith('sources.jar'):continue
        groups={}
        with zipfile.ZipFile(path) as archive:
            for item in archive.infolist():
                name=item.filename;group='animations' if '/animations/' in name else 'textures' if '/textures/' in name else 'sounds' if '/sounds/' in name else 'structures' if name.endswith('.nbt') else 'classes' if name.endswith('.class') else 'other'
                row=groups.setdefault(group,{'entries':0,'uncompressed_bytes':0,'compressed_bytes':0});row['entries']+=1;row['uncompressed_bytes']+=item.file_size;row['compressed_bytes']+=item.compress_size
        jars.append({'path':str(path.relative_to(ROOT)),'sha256':sha(path),'bytes':path.stat().st_size,'groups':groups})
    summary['unchanged_release_jars']=jars
    manifest=[]
    for index,path in enumerate(dump_paths):
        print('Hashing heap',index+1,'/',len(dump_paths),path.relative_to(ROOT),flush=True)
        manifest.append({'path':str(path.relative_to(ROOT)),'bytes':path.stat().st_size,'sha256':sha(path)})
    summary['heap_dumps']=manifest
    summary['production_changes']='None during composition investigation. Only opt-in diagnostic fixture/tools and reports changed.'
    (DEST/'summary.json').write_text(json.dumps(summary,ensure_ascii=False,indent=2),encoding='utf-8')
    with zipfile.ZipFile(DEST/'analysis-evidence.zip','w',zipfile.ZIP_DEFLATED,compresslevel=6) as archive:
        for folder in folders:
            for path in sorted(folder.iterdir()):
                if path.is_file() and path.suffix in ['.json','.jsonl','.csv','.txt','.jfr','.log']:
                    archive.write(path,str(path.relative_to(ROOT)))
        for path in sorted((ROOT/'tools/shared/memory').glob('*')):
            if path.is_file():archive.write(path,str(path.relative_to(ROOT)))
        archive.write(ROOT/'tools/shared/memory_client.init.gradle','tools/shared/memory_client.init.gradle')
        report=ROOT/'docs/performance/memory-composition-20261013.md';archive.write(report,str(report.relative_to(ROOT)))
        for name in ['forge-prof2-with-launch.log','forge-prof2-without-launch.log','neo-prof3-with-launch.log','neo-prof3-without-launch.log','forge-cacheprof2-launch.log','forge-peakprof1-launch.log','animation-composition-v5.log']:
            path=ROOT/'build/memory-client'/name;archive.write(path,str(path.relative_to(ROOT)))
        archive.write(DEST/'summary.json','summary.json')
    print('Wrote',DEST,flush=True)

if __name__=='__main__':main()
