"""Compile EBA2 curves: float64 clocks, float32 XYZ, with every authored key retained."""
import argparse
import hashlib
import json
import math
from pathlib import Path
import struct

ROOT=Path(__file__).resolve().parents[2]
BASE=ROOT/'src/main/resources/assets/elder_bosses'
def utf(text):
    encoded=text.encode('ascii')
    if len(encoded)>65535:raise ValueError('Animation identifier too long')
    return struct.pack('>H',len(encoded))+encoded
def compile_file(path):
    source=path.read_bytes();document=json.loads(source);tracks=[];indices={};clips=[];points=0;maximum_error=0.0
    for name,animation in document['animations'].items():
        if set(animation)-{'loop','animation_length','bones','minecraft_presentation_adapter'}:raise ValueError(f'Unsupported events/metadata: {path}: {name}')
        bones=[]
        for bone,channels in animation['bones'].items():
            if set(channels)-{'rotation','position','scale'}:raise ValueError(f'Unsupported bone channel: {bone}')
            ids=[]
            for channel in ['rotation','position','scale']:
                value=channels.get(channel)
                if value is None:ids.append(-1);continue
                if not isinstance(value,dict):raise ValueError('Expected numeric timestamp channels')
                entries=sorted((float(t),v) for t,v in value.items());data=bytearray();previous=-1
                for time,vector in entries:
                    if time<=previous or len(vector)!=3:raise ValueError('Invalid curve')
                    values=tuple(map(float,vector))
                    if not math.isfinite(time) or not all(map(math.isfinite,values)):raise ValueError(f'Nonfinite curve: {path}: {bone}')
                    packed_values=struct.pack('>3f',*values)
                    stored=struct.unpack('>3f',packed_values)
                    if not all(map(math.isfinite,stored)):raise ValueError(f'Float32 overflow: {path}: {bone}')
                    maximum_error=max(maximum_error,*(abs(a-b) for a,b in zip(values,stored)))
                    previous=time;data+=struct.pack('>d',time)+packed_values
                points+=len(entries);packed=struct.pack('>i',len(entries))+data
                # Equal complete curves share one array, including timestamps and signed zero.
                index=indices.get(bytes(packed))
                if index is None:index=len(tracks);indices[bytes(packed)]=index;tracks.append(packed)
                ids.append(index)
            bones.append((bone,ids))
        loop=animation.get('loop',False);loop_id={False:0,True:1,'hold_on_last_frame':2}[loop]
        clips.append((name,float(animation['animation_length']),loop_id,bones))
    output=bytearray(b'EBA2'+hashlib.sha256(source).digest()+struct.pack('>i',len(clips)))
    for name,duration,loop,bones in clips:
        output+=utf(name)+struct.pack('>dBi',duration,loop,len(bones))
        for bone,ids in bones:output+=utf(bone)+struct.pack('>3i',*ids)
    output+=struct.pack('>i',len(tracks))
    for track in tracks:output+=track
    relative=path.relative_to(BASE/'animations');target=BASE/'animation_curves'/str(relative).replace('.animation.json','.ebanim')
    target.parent.mkdir(parents=True,exist_ok=True)
    if not target.exists() or target.read_bytes()!=output:target.write_bytes(output)
    return {'source':str(path.relative_to(ROOT)),'binary':str(target.relative_to(ROOT)),'sha256':hashlib.sha256(source).hexdigest(),'keys':points,'unique_tracks':len(tracks),'bytes':len(output),'max_xyz_error':maximum_error}
def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--report',type=Path,default=ROOT/'artifacts/animation-curves/compilation.json')
    args=parser.parse_args()
    files=sorted((BASE/'animations/entity/promised_consort').glob('source_*.animation.json'))+sorted((BASE/'animations/malenia/source').glob('*.animation.json'))
    assert len(files)==137
    rows=[compile_file(p) for p in files]
    args.report.parent.mkdir(parents=True,exist_ok=True)
    args.report.write_text(json.dumps(rows,indent=2)+'\n',encoding='utf-8')
    print('Compiled',len(rows),'EBA2 files;',sum(r['keys'] for r in rows),'retained keys;',round(sum(r['bytes'] for r in rows)/2**20,2),'MiB; max XYZ error',max(r['max_xyz_error'] for r in rows))
if __name__=='__main__':main()
