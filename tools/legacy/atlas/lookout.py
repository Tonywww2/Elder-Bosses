"""Offline camera for the atlas. Usage and limitations live in LOOKOUT.md."""
from __future__ import annotations

import argparse
from dataclasses import dataclass, replace
from functools import lru_cache
import importlib
from io import BytesIO
import json
from pathlib import Path
import shutil
import struct
import subprocess
import sys
from zipfile import ZipFile
import zlib

import numpy as np
from PIL import Image, ImageFilter

from city import City, ROOT, RESOURCES, full


OUT = ROOT / 'build/legacy/views'
HERE = Path(__file__).resolve().parent
DIRECTIONS = ('west', 'east', 'down', 'up', 'north', 'south')
UV_AXES = ((3,-2),(-3,-2),(1,-3),(1,3),(-1,-2),(1,-2))
ILLUMINATED = {'lantern':15, 'soul_lantern':11, 'sea_lantern':15, 'torch':14, 'glowstone':15,
               'shroomlight':15,'ochre_froglight':15,'verdant_froglight':15,'pearlescent_froglight':15,
               'end_rod':14, 'soul_torch':10, 'light':15, 'legacy_rest':11, 'magma_block':4}


@dataclass(frozen=True)
class Camera:
    district: str
    eye: tuple[float, float, float]
    target: tuple[float, float, float]
    fov: float = 82
    reach: int = 144
    fog: float = .009
    sun: tuple[float, float, float] = (.63, .83, -.4)
    warm: float = .12
    exposure: float = 1.18


VIEWS = {
    'h10': Camera('elphael',(575,137.5,330),(547,124.7,289),80,174,.0056,(.90,.56,.48),.08,.57),
    'h13': Camera('elphael',(581,68,637.9),(613,68,634.5),88,104,.0048,exposure=.58),
    'h14': Camera('elphael',(687,67,547),(748,55,529),78,166,.006,(.76,.55,.36),.08,.69),
    'h15': Camera('elphael',(748.5,48.1,532.4),(751,48.4,505),80,92,.004,exposure=.96),
    't02': Camera('belurat',(324.1,29.3,595.8),(313.45,26.7,580),83,132,.006,(.45,.84,-.25),.96,.60),
}


def client_archive(path):
    if path:
        return Path(path)
    home = Path.home()
    choices = [home/'.gradle/caches/fabric-loom/1.20.1/minecraft-client.jar',
               home/'AppData/Roaming/.minecraft/versions/1.20.1/1.20.1.jar',
               home/'.minecraft/versions/1.20.1/1.20.1.jar',
               home/'.gradle/caches/fabric-loom/1.21.1/minecraft-client.jar']
    for choice in choices:
        if choice.is_file():
            return choice
    raise FileNotFoundError('Supply the local Minecraft client JAR via --client-jar.')


def rasterizer():
    cpp = HERE/'lookout.cpp'
    exe = OUT/('lookout.exe' if sys.platform=='win32' else 'lookout')
    if not exe.exists() or cpp.stat().st_mtime > exe.stat().st_mtime:
        compiler = shutil.which('g++') or shutil.which('clang++')
        if not compiler:
            raise FileNotFoundError('A C++17 compiler is required to build the local camera.')
        OUT.mkdir(parents=True,exist_ok=True)
        subprocess.run([compiler,'-std=c++17','-O3','-pthread',str(cpp),'-o',str(exe)],check=True)
    return exe


def load_district(district):
    if district.endswith('.ebmap'):
        file=Path(district)
        atlas=City(file.stem,(0,0,0))
        atlas.blocks=json.loads(file.with_suffix('.json').read_text('utf8'))['palette']
        with file.open('rb') as stream:
            magic,n=struct.unpack('>4sI',stream.read(8))
            if magic!=b'EBC1':
                raise ValueError('Unsupported atlas version')
            for _ in range(n):
                cx,cz,size=struct.unpack('>hhi',stream.read(8))
                chunk=zlib.decompress(stream.read(size))
                for offset in range(1,len(chunk),8193):
                    data=np.frombuffer(chunk,dtype='<u2',count=4096,offset=offset+1).reshape(16,16,16)
                    atlas.sections[(cx+30,chunk[offset]-8,cz+24)]=data
        return atlas
    atlas=City(district,(0,0,0))
    for module in district.split(','):
        if not module.isidentifier() or not (HERE/(module+'.py')).is_file():
            raise ValueError('Expected one or more atlas modules, or an .ebmap path')
        importlib.import_module(module).build(atlas)
    return atlas


def axes_for(variant):
    """Each signed entry is the world axis corresponding to a positive model axis."""
    x,y,z=1,2,3
    for _ in range(variant.get('y',0)//90):
        x,z=z,-x
    for _ in range(variant.get('x',0)//90):
        y,z=-z,y
    return x,y,z


def matches(when, props):
    if 'OR' in when:
        return any(matches(x,props) for x in when['OR'])
    if 'AND' in when:
        return all(matches(x,props) for x in when['AND'])
    return all(k not in props or str(props[k]) in str(v).split('|') for k,v in when.items())


def model_parts(data,props):
    """Resolve vanilla variant predicates and multipart blockstates before geometry baking."""
    parts=[]
    if 'variants' in data:
        for text,part in data['variants'].items():
            if matches(dict(token.split('=',1) for token in text.split(',') if token),props):
                parts.append(part)
                break
    for part in data.get('multipart',[]):
        if matches(part.get('when',{}),props):
            parts.append(part['apply'])
    return [variants if isinstance(variants,list) else [variants] for variants in parts]


def uv_axis(model_axis,axes,lo,hi,uv):
    index=abs(model_axis)-1
    a,b=lo[index],hi[index]
    if model_axis<0:
        a,b=1-b,1-a
    first,last=uv if uv else (16*a,16*b)
    scale=(last-first)/max(.0001,b-a)
    offset=first-scale*a
    if model_axis*axes[index] < 0:
        scale,offset=-scale,offset+scale
    return abs(axes[index])-1,scale,offset


class Resources:
    """Resolve the local resource tree and the installed client's block model parents."""
    def __init__(self,client):
        self.client=client
        self.images=[]
        self.boxes=[]
        self.states=[]
        self.texture_ids={}

    def read(self,kind,name,extension):
        ns,path=name.split(':',1) if ':' in name else ('minecraft',name)
        file=f'assets/{ns}/{kind}/{path}.{extension}'
        if ns=='minecraft':
            return self.client.read(file)
        return (RESOURCES/file).read_bytes()

    @lru_cache(None)
    def model(self,key):
        obj=json.loads(self.read('models',key,'json'))
        textures,elements=self.model(obj['parent']) if 'parent' in obj else ({},[])
        return {**textures,**obj.get('textures',{})},obj.get('elements',elements)

    def texture(self,key,textures):
        for _ in range(12):
            if not key.startswith('#'):
                break
            key=textures[key[1:]]
        if key not in self.texture_ids:
            image=Image.open(BytesIO(self.read('textures',key,'png'))).convert('RGBA')
            if image.height>image.width:  # First frame of animated blocks.
                image=image.crop((0,0,image.width,image.width))
            rgba=np.array(image.resize((16,16),Image.Resampling.NEAREST))
            if any(t in key for t in ('birch_leaves','oak_leaves','grass_block_top','grass_block_side_overlay',
                                      'short_grass','fern')):
                rgba[:,:,:3]=(rgba[:,:,:3]*np.array([.53,.76,.35])).astype(np.uint8)
            if 'water_still' in key:
                rgba[:,:,:3]=(rgba[:,:,:3]*np.array([.27,.55,.73])).astype(np.uint8)
            self.texture_ids[key]=len(self.images)
            self.images.append(rgba.tobytes())
        return self.texture_ids[key]

    def element(self,element,variant,textures):
        axes=axes_for(variant)
        lo=[v/16 for v in element['from']]
        hi=[v/16 for v in element['to']]
        bounds=[0.]*6
        for a,b,axis in zip(lo,hi,axes):
            i=abs(axis)-1
            lower,upper=(a,b) if axis>0 else (1-b,1-a)
            bounds[i]=max(0,min(.998,lower))
            bounds[i+3]=max(bounds[i]+.002,min(1,upper))
        faces=[(-1,0,1,0,0,0,0)]*6
        for direction,spec in element['faces'].items():
            f=DIRECTIONS.index(direction)
            dst=axes[f//2]*(1 if f%2 else -1)
            face=(abs(dst)-1)*2+int(dst>0)
            texture=self.texture(spec['texture'],textures)
            a,b=UV_AXES[f]
            for _ in range(spec.get('rotation',0)//90):
                a,b=b,-a
            uv=spec.get('uv')
            u,us,uo=uv_axis(a,axes,lo,hi,uv and uv[0::2])
            v,vs,vo=uv_axis(b,axes,lo,hi,uv and uv[1::2])
            faces[face]=(texture,u,v,us,uo,vs,vo)
        self.boxes.append(struct.pack('<6f',*bounds)+b''.join(struct.pack('<3i4f',*f) for f in faces))
        return (bounds==[0.,0.,0.,1.,1.,1.] and len(element['faces'])==6 and
                all(self.images[f[0]][3::4].count(255)==256 for f in faces))

    @lru_cache(None)
    def state(self,text):
        key,_,raw=full(text).partition('[')
        name=key.split(':')[-1]
        props=dict(half='bottom',type='bottom',shape='straight',axis='y',facing='north',lit='false',
                   hanging='false',north='false',south='false',west='false',east='false',up='true')
        props.update(dict(p.split('=',1) for p in raw.rstrip(']').split(',') if p))
        light=ILLUMINATED.get(name,0)
        if name in ('air','cave_air','light'):
            parts=[]
        else:
            data=json.loads(self.read('blockstates',key,'json'))
            parts=model_parts(data,props)
            if not parts and name.endswith(('_door','_trapdoor')):
                props['half']='lower'
                parts=model_parts(data,props)
            if not parts:
                raise ValueError(f'No matching model for {text}')
        weighted=[]
        for part in parts:
            weighted.append([v for v in part for _ in range(v.get('weight',1))])
        alternatives=[]
        for i in range(min(16,max((len(w) for w in weighted),default=1))):
            first=len(self.boxes)
            opaque=False
            for items in weighted:
                variant=items[i%len(items)]
                textures,elements=self.model(variant['model'])
                if not elements and name=='water':
                    textures={'all':'block/water_still'}
                    elements=[dict(**{'from':[0,0,0]},to=[16,14,16],
                                   faces={d:{'texture':'#all'} for d in DIRECTIONS})]
                for element in elements:
                    opaque |= self.element(element,variant,textures)
            glass='glass' in name or name=='water'
            wet=props.get('waterlogged')=='true'
            flags=int(opaque and not glass)+2*int(glass)+4*int(wet)
            alternatives.append(len(self.states))
            self.states.append(struct.pack('<4i',first,len(self.boxes)-first,light,flags))
        return [alternatives[i%len(alternatives)] for i in range(16)]

    def render(self,atlas,camera,width,height,samples):
        r=camera.reach
        origin=np.floor(camera.eye).astype(int)-r
        eye=np.asarray(camera.eye)-origin
        target=np.asarray(camera.target)-origin
        n=2*r
        world=np.zeros((n,n,n),dtype='<u2')
        choices=np.zeros((len(atlas.blocks),16),dtype='<u2')
        self.state('air')
        loaded={0}
        pattern=np.random.default_rng(723).integers(0,16,(16,16,16),dtype=np.uint8)
        for pos,section in atlas.sections.items():
            offset=np.asarray(pos)*16-origin
            if np.any(offset>=n) or np.any(offset<=-16):
                continue
            for block in np.unique(section):
                if block not in loaded:
                    choices[block]=self.state(atlas.blocks[block])
                    loaded.add(block)
            destination=tuple(slice(max(0,v),min(n,v+16)) for v in offset[[1,2,0]])
            source=tuple(slice(max(0,-v),min(16,n-v)) for v in offset[[1,2,0]])
            world[destination]=choices[section[source],pattern[source]]
        header=struct.pack('<7i13f',width,height,samples,n,len(self.states),len(self.boxes),len(self.images),
                           camera.fov,r-1,camera.fog,camera.warm,*eye,*target,*camera.sun)
        blob=b''.join([header,*self.states,*self.boxes,*self.images,world.data])
        result=subprocess.run([str(rasterizer())],input=blob,stdout=subprocess.PIPE,check=True)
        return np.frombuffer(result.stdout,'<f4').reshape(height,width,3)


def develop(rgb,exposure):
    """A small shoulder for bright stone and a restrained glow around luminous pixels."""
    rgb=rgb*exposure
    bright=np.clip((rgb-1.12)*.65,0,1)
    bloom=Image.fromarray((bright*255).astype('uint8')).filter(ImageFilter.GaussianBlur(max(2,len(rgb)/65)))
    rgb+=np.array(bloom,dtype='float32')*.0017
    y,x=np.ogrid[-1:1:len(rgb)*1j,-1:1:rgb.shape[1]*1j]
    rgb*=(1-.105*(x*x+y*y))[:,:,None]
    mapped=rgb*(2.51*rgb+.03)/(rgb*(2.43*rgb+.59)+.14)
    return Image.fromarray((np.power(np.clip(mapped,0,1),1/2.2)*255+.5).astype('uint8'))


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('views',nargs='*',metavar='VIEW',help='Preset names: '+', '.join(VIEWS))
    parser.add_argument('--district',help='Atlas module(s) separated by commas, or a local .ebmap')
    parser.add_argument('--eye',nargs=3,type=float,metavar=('U','Y','V'))
    parser.add_argument('--target',nargs=3,type=float,metavar=('U','Y','V'))
    parser.add_argument('--sun',nargs=3,type=float,metavar=('U','Y','V'))
    parser.add_argument('--fov',type=float)
    parser.add_argument('--reach',type=int)
    parser.add_argument('--fog',type=float)
    parser.add_argument('--exposure',type=float)
    parser.add_argument('--warm',type=float)
    parser.add_argument('--width',type=int,default=1600)
    parser.add_argument('--height',type=int,default=900)
    parser.add_argument('--samples',type=int,choices=(1,2,3,4),default=2)
    parser.add_argument('--client-jar',type=Path)
    parser.add_argument('--output',type=Path)
    args=parser.parse_args()
    custom={field:getattr(args,field) for field in Camera.__annotations__ if getattr(args,field) is not None}
    views=args.views or (['h10'] if custom or args.output else list(VIEWS))
    if args.output and len(views)>1:
        parser.error('--output accepts a single view')
    if not 1<=args.width<=8192 or not 1<=args.height<=8192:
        parser.error('Image dimensions must be in 1..8192')
    atlas=None
    previous=None
    with ZipFile(client_archive(args.client_jar)) as client:
        resources=Resources(client)
        for name in views:
            if name not in VIEWS:
                parser.error('Unknown preset: '+name)
            camera=replace(VIEWS[name],**custom)
            if not 8<=camera.reach<=224 or not 5<=camera.fov<=145 or camera.fog<0 or camera.exposure<=0:
                parser.error('Require reach 8..224, FOV 5..145, nonnegative fog and positive exposure')
            if np.linalg.norm(camera.sun)<1e-5 or np.linalg.norm((np.array(camera.target)-camera.eye)[::2])<1e-5:
                parser.error('Sun direction must be nonzero and camera must not point straight up or down')
            if previous!=camera.district:
                atlas=load_district(camera.district)
                previous=camera.district
            path=args.output or OUT/(name+'.png')
            path.parent.mkdir(parents=True,exist_ok=True)
            print(f'{path.name}: {camera.district}, {camera.eye} -> {camera.target}',flush=True)
            rgb=resources.render(atlas,camera,args.width,args.height,args.samples)
            develop(rgb,camera.exposure).save(path)


if __name__=='__main__':
    main()
