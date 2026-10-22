"""Read Windows process counters and collect NMT/histograms at fixture checkpoints."""
import argparse
import ctypes
from ctypes import wintypes
import json
from pathlib import Path
import subprocess
import time

class Counters(ctypes.Structure):
    _fields_ = [("cb", wintypes.DWORD), ("PageFaultCount", wintypes.DWORD)] + [(k, ctypes.c_size_t) for k in (
        "PeakWorkingSetSize", "WorkingSetSize", "QuotaPeakPagedPoolUsage", "QuotaPagedPoolUsage",
        "QuotaPeakNonPagedPoolUsage", "QuotaNonPagedPoolUsage", "PagefileUsage", "PeakPagefileUsage", "PrivateUsage")]

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory",type=Path)
    parser.add_argument("--jdk",default="C:/Program Files/Java/jdk-17.0.5")
    args=parser.parse_args();folder=args.directory
    kernel=ctypes.WinDLL("kernel32");psapi=ctypes.WinDLL("psapi")
    kernel.OpenProcess.argtypes=[wintypes.DWORD,wintypes.BOOL,wintypes.DWORD];kernel.OpenProcess.restype=wintypes.HANDLE
    psapi.GetProcessMemoryInfo.argtypes=[wintypes.HANDLE,ctypes.POINTER(Counters),wintypes.DWORD]
    kernel.CloseHandle.argtypes=[wintypes.HANDLE]
    deadline=time.monotonic()+180
    while not (folder/'client.pid').exists():
        if time.monotonic()>deadline:raise RuntimeError('Client did not become ready')
        time.sleep(.2)
    pid=int((folder/'client.pid').read_text());handle=kernel.OpenProcess(0x1000|0x10,False,pid)
    if not handle:raise RuntimeError('Cannot open client process')
    seen=set();points=[];peak_ws=peak_private=0;start=time.monotonic()
    jcmd=Path(args.jdk)/'bin/jcmd.exe'
    while True:
        c=Counters();c.cb=ctypes.sizeof(c)
        if not psapi.GetProcessMemoryInfo(handle,ctypes.byref(c),c.cb):break
        row={'seconds':time.monotonic()-start,'working_set':c.WorkingSetSize,'private':c.PrivateUsage,
             'peak_working_set':c.PeakWorkingSetSize,'peak_commit':c.PeakPagefileUsage}
        peak_ws=max(peak_ws,c.PeakWorkingSetSize);peak_private=max(peak_private,c.PrivateUsage)
        with (folder/'process-timeline.jsonl').open('a') as f:f.write(json.dumps(row)+'\n')
        try:data=json.loads((folder/'memory-results.json').read_text())
        except (FileNotFoundError,json.JSONDecodeError):data={}
        for point in data.get('checkpoints',[]):
            identity=f"{point['world']}-{point['label']}"
            if identity in seen:continue
            seen.add(identity);points.append(dict(row,label=point['label'],world=point['world']))
            if point['label'] in ['title','world-idle-1200','reload-3','disconnected-3','disconnect-final']:
                for command,name in [('VM.native_memory summary','nmt'),('GC.class_histogram','histogram')]:
                    path=folder/f'{identity}-{name}.txt'
                    with path.open('w') as output:
                        subprocess.run([str(jcmd),str(pid),*command.split()],stdout=output,stderr=subprocess.STDOUT,timeout=45)
            print(identity,'working MiB',round(c.WorkingSetSize/2**20,2),'private MiB',round(c.PrivateUsage/2**20,2),flush=True)
        if data.get('complete'):break
        time.sleep(.2)
    kernel.CloseHandle(handle)
    (folder/'process-summary.json').write_text(json.dumps({'peak_working_set':peak_ws,'sampled_peak_private':peak_private,'checkpoints':points},indent=2))
    print('Process monitoring complete',flush=True)

if __name__=='__main__':main()
