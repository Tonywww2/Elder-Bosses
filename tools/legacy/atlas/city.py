"""Block-coordinate drawing primitives for the two authored region templates."""
from __future__ import annotations

from collections import defaultdict
from pathlib import Path
import json
import math
import re
import struct
import zlib

import numpy as np

ROOT = Path(__file__).resolve().parents[3]
RESOURCES = ROOT / 'src/main/resources'
OUT = RESOURCES / 'data/elder_bosses/legacy_regions'
CATALOG = {b['id']: b for b in json.loads((Path(__file__).parents[1]/'blocks/blocks.json').read_text('utf8'))}
CUSTOM = set(CATALOG) | {
    'weathered_divine_stone', 'pale_sediment', 'divine_flagstone', 'cracked_divine_flagstone',
    'divine_masonry', 'divine_foundation', 'divine_stone_slab', 'divine_stone_stairs',
    'divine_balustrade', 'divine_pillar', 'root_relief_stone', 'haligtree_root', 'haligtree_silt',
    'haligtree_silt_slab', 'haligtree_white_petals', 'haligtree_root_fragment', 'rune_fragment'
}


def full(b):
    if ':' in b:
        return b
    return ('elder_bosses:' if b.split('[')[0] in CUSTOM else 'minecraft:') + b


def point(p):
    x, y, z = map(int, p)
    return [x-480, y, z-384]


def ordered(a):
    return tuple(min(i,j) for i,j in zip(a[:3],a[3:])) + tuple(max(i,j) for i,j in zip(a[:3],a[3:]))


def volume(a):
    a = ordered(a)
    return point(a[:3]) + point(a[3:])


def parts(lo, hi):
    for sect in range(lo//16, hi//16+1):
        yield sect, slice(max(0, lo-sect*16), min(16, hi-sect*16+1))


def line(a, b):
    """Inclusive 3D segment. Floor interpolation works in both directions."""
    n = max(1, *(abs(i-j) for i,j in zip(a,b)))
    for k in range(n+1):
        yield tuple((i*(n-k)+j*k+n//2)//n for i,j in zip(a,b))


class City:
    def __init__(self, name, entry, yaw=180):
        self.name = name
        self.entry = entry
        self.blocks = ['air']
        self.ids = {'air': 0}
        self.sections = {}
        self.titles = {}
        self.markers = {}
        self.posts = {}
        self.gates = {}
        self.waypoints = {}
        self.data = dict(format=1, entry=point(entry), yaw=yaw, safe=[], rot=[], seams=[])

    def number(self, b):
        if b not in self.ids:
            if not isinstance(b, str) or not re.fullmatch(r'[a-z0-9_:]+(\[[a-z0-9_=,]+\])?', b):
                raise ValueError(f'Invalid block {b}')
            self.ids[b] = len(self.blocks)
            self.blocks.append(b)
        return self.ids[b]

    def _section(self, key, new):
        s = self.sections.get(key)
        if s is None and new:
            s = self.sections[key] = np.zeros((16,16,16), dtype='<u2')
        return s

    def set(self,x,y,z,b):
        block = self.number(b)
        s = self._section((x//16,y//16,z//16), block)
        if s is not None:
            s[y%16,z%16,x%16] = block

    def get(self,x,y,z):
        s = self.sections.get((x//16,y//16,z//16))
        return 'air' if s is None else self.blocks[s[y%16,z%16,x%16]]

    def box(self,x1,y1,z1,x2,y2,z2,b):
        x1,y1,z1,x2,y2,z2=ordered((x1,y1,z1,x2,y2,z2))
        block = self.number(b)
        for cx,x in parts(x1,x2):
            for cz,z in parts(z1,z2):
                for cy,y in parts(y1,y2):
                    s=self._section((cx,cy,cz),block)
                    if s is not None:
                        s[y,z,x]=block

    def deck(self,x,y,z,rx,rz,b):
        self.box(x-rx,y-1,z-rz,x+rx,y-1,z+rz,b)

    def disc(self,x,y,z,r,b,rz=None,inner=0):
        rz = r if rz is None else rz
        for dz in range(-rz,rz+1):
            d2=(dz*r/rz)**2 if rz else 0
            dx=int(math.sqrt(max(0,r*r-d2)))
            if inner and d2 < inner*inner:
                gap=math.ceil(math.sqrt(inner*inner-d2))
                if dx>=gap:
                    self.box(x-dx,y,z+dz,x-gap,y,z+dz,b)
                    self.box(x+gap,y,z+dz,x+dx,y,z+dz,b)
            else:
                self.box(x-dx,y,z+dz,x+dx,y,z+dz,b)

    def safe(self, bounds):
        self.data['safe'].append(volume(bounds))

    def rot(self, bounds):
        self.data['rot'].append(volume(bounds))

    def seam(self, bounds, state):
        """Small junctions in arena walls, applied after vanilla StructureStart placement."""
        x,y,z,u,h,v=ordered(bounds)
        if (u-x+1)*(h-y+1)*(v-z+1)>256:
            raise ValueError('Arena seam too large')
        self.data['seams'].append([*volume(bounds),self.number(state)])
        self.box(*bounds,state)

    def waypoint(self,name,x,y,z):
        if name in self.waypoints:
            raise ValueError('Duplicate waypoint '+name)
        self.waypoints[name]=(x,y,z)

    def marker(self,id,block,x,y,z,*,target=None,yaw=180,requires=(),flag=None,reward=None,title=None):
        if id in self.markers or CATALOG[block]['type']!='mechanism':
            raise ValueError(f'Invalid marker {id} ({block})')
        entry=dict(id=id, block=block, pos=point((x,y,z)), requires=list(requires))
        if flag:
            entry['flag']=flag
        if target is not None:
            entry.update(target=point(target),yaw=yaw)
            self.safe(tuple(v-n for v,n in zip(target,(4,2,4)))+tuple(v+n for v,n in zip(target,(4,3,4))))
        if block in ('legacy_rest','legacy_return','legacy_lift','belurat_gateway','ordina_gateway'):
            self.safe((x-4,y-2,z-4,x+4,y+3,z+4))
        if block=='legacy_rest' and (not title or not target):
            raise ValueError('A resting place requires a title and a landing: '+id)
        if title:
            self.titles[id]=title
            entry['title']=True
        if reward:
            entry['reward']=[dict(item=full(item),count=n) for item,n in reward]
        self.set(x,y,z,block)
        self.markers[id]=entry

    def gate(self,id,requires,box):
        if id in self.gates or not requires:
            raise ValueError('Invalid gate '+id)
        self.box(*box,'thorn_lattice')
        self.gates[id]=dict(id=id,requires=list(requires),bounds=volume(box))

    def post(self,id,kind,encounter,pos,bounds,yaw=0,patrol=None,once=False,tether=None):
        if id in self.posts:
            raise ValueError('Duplicate post '+id)
        entry=dict(id=id, kind=kind, encounter=encounter, home=point(pos),
                   bounds=volume(bounds),yaw=yaw,once=once)
        if patrol is not None:
            entry['patrol']=point(patrol)
        if tether is not None:
            entry['tether']=point(tether)
        self.posts[id]=entry

    def export(self):
        # Individually compressed chunky sections, exactly one entry per nonempty chunk.
        # Do not pre-expand volumes into NBT lists of one compound per voxel.
        chunks=defaultdict(list)
        count=0
        for (cx,cy,cz),s in sorted(self.sections.items()):
            n=int(np.count_nonzero(s))
            if not n:
                continue
            if not -8<=cy<32:
                raise ValueError(f'Outside build height {(cx,cy,cz)}')
            count+=n
            chunks[(cx-30,cz-24)].append(bytes([cy+8])+s.tobytes())
        OUT.mkdir(parents=True,exist_ok=True)
        file=OUT/(self.name+'.ebmap')
        with file.open('wb') as stream:
            stream.write(struct.pack('>4sI',b'EBC1',len(chunks)))
            for (x,z),data in sorted(chunks.items()):
                encoded=zlib.compress(bytes([len(data)])+b''.join(data),6)
                stream.write(struct.pack('>hhi',x,z,len(encoded)))
                stream.write(encoded)
        self.data.update(palette=[full(b) for b in self.blocks],markers=list(self.markers.values()),
                         gates=list(self.gates.values()),posts=list(self.posts.values()))
        (OUT/(self.name+'.json')).write_text(json.dumps(self.data,ensure_ascii=False,indent=2)+'\n','utf8')
        print(f'{self.name}: {len(chunks)} chunks, {len(self.blocks)} states, {count:,} blocks, '
              f'{file.stat().st_size:,} bytes, {len(self.posts)} guards, {len(self.markers)} interactions')
