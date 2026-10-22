"""Archive completed client A/B measurements outside disposable build output."""
import hashlib
import json
from pathlib import Path
import re
from zipfile import ZipFile, ZIP_DEFLATED

ROOT=Path(__file__).resolve().parents[3]
WORK=ROOT/'build/memory-client'
OUTPUT=ROOT/'artifacts/memory-20261013'
COMPARISONS={'forge':('1.20.1-forge','ab1-without','postfix-with'),
             'neoforge':('1.21.1-neoforge','ab1-without','ab1-with')}

def read_case(version,name):
    folder=WORK/version/name
    result=json.loads((folder/'memory-results.json').read_text())
    if not result['complete']:raise ValueError(f'Incomplete run: {folder}')
    point=next(p for p in result['checkpoints'] if p['world']==1 and p['label']=='world-idle-1200')
    gc=(folder/'gc.log').read_text(errors='replace')
    pauses=re.findall(r'(\d+)M->(\d+)M\((\d+)M\)',gc)
    data={'directory':folder.relative_to(ROOT).as_posix(),'java':result['java'],
          'idle_heap_bytes':point['heap_used'],'idle_nonheap_bytes':point['nonheap_used'],
          'gc_observed_heap_peak_mib':max(int(a) for a,b,c in pauses),
          'checkpoints':result['checkpoints']}
    if (folder/'process-summary.json').exists():data['process']=json.loads((folder/'process-summary.json').read_text())
    return data

def main():
    OUTPUT.mkdir(parents=True,exist_ok=True)
    report={'date':'2026-10-13','method':{
        'scope':'Actual Minecraft client + integrated server. Same platform dependencies retained; project classes/resources removed in baseline.',
        'jvm':'Xms256M, Xmx8G, G1, NativeMemoryTracking=summary, OmitStackTraceInFastThrow disabled',
        'scene':'Seed 7 flat worlds, render distance 4, simulation distance 5, max 60 FPS; first world idle 60 seconds, three resource reloads, three world sessions.',
        'metric':'HeapMXBean at 60-second idle checkpoint, 20 client ticks after explicit full GC. One independent A/B pair per platform, no statistical confidence interval.',
        'sampling':'Heap every 100 ms after title initialization; Windows process counters every 200 ms. GC log covers initial loading too. Histograms/NMT collected near named checkpoints; transitions can occur before attachment, so they are not exact synchronous checkpoint snapshots.',
        'extensions':'Mod-only boss spawn/render/discard cycles and three-rune Curios front/back/inventory preview. These are not a full fight or long-session stress test.',
        'forge_final_scope':'Main steady-state numbers use postfix-with. Only controller_speed disconnect cleanup was added afterward and verified separately in retention-final-with; it does not change the idle/loading metric.'},'comparisons':{}}
    for platform,(version,before,after) in COMPARISONS.items():
        a,b=read_case(version,before),read_case(version,after)
        report['comparisons'][platform]={'without':a,'with':b,'idle_increment_bytes':b['idle_heap_bytes']-a['idle_heap_bytes']}
    retention=WORK/'1.20.1-forge/retention-final-with/memory-results.json'
    if retention.exists():
        r=json.loads(retention.read_text());report['retention_fix']={'complete':r['complete'],'last':r['checkpoints'][-1]}
    compat=WORK/'1.20.1-forge/player-buffer-final-compat'
    if (compat/'memory-results.json').exists():
        r=json.loads((compat/'memory-results.json').read_text());report['render_compatibility']={'complete':r['complete'],'last':r['checkpoints'][-1]}
        report['render_compatibility']['scope']='Unmodified Embeddium 0.3.31, Oculus 1.8.0 with shaders off, Flerovium 1.2.16 and Curios 5.14.1. EMF/ETF/Fresh Moves are not part of this successful target.'
        for f in ['halo-buffer-probe.json','halo-buffer-probe-legacy.json']:
            if (compat/f).exists():report['render_compatibility'][f]=json.loads((compat/f).read_text())
    report['blocked_emf_etf_compatibility']={
        'versions':'EMF 3.2.4, ETF 7.1, Fresh Moves 3.1 No Animated Eyes',
        'reason':'Release EMF/ETF omit refmaps and target SRG literals. The named development JVM could not reliably apply their mixins. Test-only mapping attempts still failed on a shoulder-parrot injection; no complete compatible runtime was validated.',
        'scope':'Development-fixture failures, not reproductions of the supplied player-render exception. Third-party releases and project release dependencies were not modified.'}
    report['shader_regression']={}
    for platform in ['forge','neo']:
        p=WORK/f'{platform}-shader-regression.log'
        if p.exists():
            text=p.read_text(errors='replace');lines=[line for line in text.splitlines() if 'SHADER_CHECK PASS:' in line]
            report['shader_regression'][platform]={'passed':bool(lines) and 'BUILD SUCCESSFUL' in text,'result':lines[-1] if lines else None,
                                                  'scope':'Existing isolated Photon fixture; all 9 custom programs, halo capture/replay/GUI, model-view restore, world effects and framebuffer checks.'}
    report['crash']={'exception':'ArrayIndexOutOfBoundsException during LocalPlayer rendering, no internal throw-site stack in supplied report',
                     'heap_used_bytes':8824815616-4290650968,'heap_max_bytes':12482248704,
                     'interpretation':'Not an OutOfMemoryError. Exact original throw site remains unconfirmed.',
                     'fix':'Verified shared-vertex-buffer format corruption is removed by isolated rune buffers; exceptions retain our render entry point for future diagnosis.'}
    report['limits']=['Small controlled development installation, not the supplied hundreds-of-mods pack.',
                      'Steady overhead is dominated by eager animation objects. High load/reload peaks leave less headroom in large packs; no OOM in these 8-GiB runs.',
                      'NeoForge retains one client world in both baseline and project runs. This is not an additional project-only world retention in this experiment; the shared cause was not resolved here.',
                      'No observed monotonic per-reload increase equivalent to another animation bank; a few short cycles cannot exclude long-session or real-fight leaks.',
                      'Process working set, private commit, used heap and VRAM are different measurements. Driver/VRAM totals were not measured.']
    report['source_sha256']={}
    for p in [ROOT/'tools/shared/memory_client.init.gradle',*sorted((ROOT/'tools/shared/memory/client').rglob('*')),
              ROOT/'src/main/java/com/tonywww/elder_bosses/platforms/client/PlatformAnimationQueryCleanup.java',
              ROOT/'src/main/java/com/tonywww/elder_bosses/platforms/client/GreatRuneHaloRenderer.java',
              ROOT/'src/main/java/com/tonywww/elder_bosses/platforms/client/GreatRuneArcRenderer.java']:
        if p.is_file():report['source_sha256'][p.relative_to(ROOT).as_posix()]=hashlib.sha256(p.read_bytes()).hexdigest()
    (OUTPUT/'summary.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
    # Preserve raw measurements and logs, excluding game data, compiled classes and bundled mods.
    cases=[('1.20.1-forge',x) for x in ['ab1-without','ab1-with','postfix-with','retention-final-with','player-render-final-compat','player-buffer-final-compat']]
    cases += [('1.21.1-neoforge',x) for x in ['ab1-without','ab1-with']]
    with ZipFile(OUTPUT/'raw-measurements.zip','w',ZIP_DEFLATED,compresslevel=6) as archive:
        for version,name in cases:
            folder=WORK/version/name
            if not folder.exists():continue
            for p in sorted(folder.iterdir()):
                if p.is_file() and p.suffix in ['.json','.jsonl','.txt','.log']:archive.write(p,f'{version}/{name}/{p.name}')
            if (folder/'logs/latest.log').exists():archive.write(folder/'logs/latest.log',f'{version}/{name}/latest.log')
        for p in sorted(WORK.glob('*launch*.log')):archive.write(p,'launch/'+p.name)
        for p in sorted(WORK.glob('*-shader-regression.log')):archive.write(p,'shader-regression/'+p.name)
        for platform in ['forge','neo']:
            folder=ROOT/f'build/shader-compat/compat-memory-fix-20261013-{platform}-photon_v1.2a/screenshots'
            for name in ['shader-check-160.png','shader-check-210.png']:
                p=folder/name
                if p.exists():archive.write(p,f'shader-regression/{platform}/{name}')
        for p in sorted(WORK.glob('*geckolib-loader.txt')):archive.write(p,p.name)
        for name in ['dev-remap.json','entity-model-features-versions.json','entitytexturefeatures-versions.json']:
            p=ROOT/'build/crash-investigation'/name
            if p.exists():archive.write(p,'compatibility-attempts/'+name)
    for name,row in report['comparisons'].items():
        print(name,'idle MiB',round(row['without']['idle_heap_bytes']/2**20,2),'->',round(row['with']['idle_heap_bytes']/2**20,2),
              'increment MiB',round(row['idle_increment_bytes']/2**20,2),'heap peaks MiB',row['without']['gc_observed_heap_peak_mib'],'->',row['with']['gc_observed_heap_peak_mib'])
    print('Archived report:',OUTPUT)

if __name__=='__main__':main()
