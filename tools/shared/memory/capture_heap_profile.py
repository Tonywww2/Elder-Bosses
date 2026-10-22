"""Capture synchronous live-object dumps/NMT at isolated client fixture handshakes."""
import argparse
import json
from pathlib import Path
import subprocess
import time

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('directory',type=Path)
    p.add_argument('--jdk',required=True,type=Path)
    p.add_argument('--skip-heaps',action='store_true',help='Keep histograms/NMT without repeating HPROF captures')
    p.add_argument('--transient-histogram',action='store_true',help='Capture -all without GC during a reload above 4 GiB')
    args=p.parse_args();folder=args.directory.resolve();jcmd=args.jdk/'bin/jcmd.exe'
    folder.mkdir(parents=True,exist_ok=True);log=[];deadline=time.monotonic()+240
    while not (folder/'client.pid').exists():
        if time.monotonic()>deadline:raise TimeoutError('Client startup timed out')
        time.sleep(.25)
    pid=int((folder/'client.pid').read_text());deadline=time.monotonic()+900;transient=False;timeline_position=0
    while time.monotonic()<deadline:
        timeline=folder/'memory-timeline.jsonl'
        if args.transient_histogram and not transient and timeline.exists():
            with timeline.open() as stream:
                stream.seek(timeline_position);lines=stream.readlines();timeline_position=stream.tell()
            for line in lines:
                try:sample=json.loads(line)
                except json.JSONDecodeError:continue
                if sample.get('stage')=='reloading' and sample['heap_used']>=4*2**30:
                    (folder/'transient-trigger.json').write_text(json.dumps(sample,indent=2))
                    result=subprocess.run([str(jcmd),str(pid),'GC.class_histogram','-all'],text=True,encoding='utf-8',errors='replace',stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=180)
                    (folder/'transient-all-histogram.txt').write_text(result.stdout,encoding='utf-8')
                    if result.returncode:raise RuntimeError(result.stdout)
                    transient=True;print('TRANSIENT HISTOGRAM CAPTURED; includes not-yet-collected objects',flush=True);break
        request=folder/'snapshot-request.json'
        if request.exists():
            info=json.loads(request.read_text());label=info['label'];assert info['pid']==pid
            print('CAPTURE',pid,label,flush=True);start=time.monotonic()
            commands=[('gc',['GC.run']),('histogram',['GC.class_histogram'])]
            if not args.skip_heaps:commands.append(('heap',['GC.heap_dump',str(folder/(label+'.hprof'))]))
            commands.extend([('nmt',['VM.native_memory','summary']),('threads',['Thread.print'])])
            for name,command in commands:
                result=subprocess.run([str(jcmd),str(pid),*command],text=True,encoding='utf-8',errors='replace',stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=180)
                (folder/(label+'-'+name+'.txt')).write_text(result.stdout,encoding='utf-8')
                if result.returncode:raise RuntimeError(result.stdout)
            log.append(dict(label=label,pid=pid,seconds=time.monotonic()-start,heap_bytes=None if args.skip_heaps else (folder/(label+'.hprof')).stat().st_size))
            (folder/'capture-log.json').write_text(json.dumps(log,indent=2))
            request.unlink();print('CAPTURED',log[-1],flush=True)
        try:data=json.loads((folder/'memory-results.json').read_text())
        except (FileNotFoundError,json.JSONDecodeError):data={}
        if data.get('complete'):
            if args.transient_histogram and not transient:raise RuntimeError('Reload threshold was not reached; no transient histogram captured')
            print('PROFILE COMPLETE',flush=True);return
        time.sleep(.25)
    raise TimeoutError('Profile fixture did not finish')

if __name__=='__main__':main()
