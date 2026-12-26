"""Preflight for authored block maps. Works on partial districts as well as the assembled atlas."""
from collections import deque
import numpy as np

from city import CATALOG


def coords(p):
    return p[0]+480,p[1],p[2]+384


def kind(s):
    b=s.split('[')[0].removeprefix('minecraft:')
    if b in ('air','water','grass','short_grass','light','cave_air','fire','vine','seagrass',
             'red_carpet','moss_carpet','snow','dandelion','lily_of_the_valley','allium','pink_petals',
             'blue_orchid','azure_bluet','white_tulip','red_tulip','fern','red_mushroom','brown_mushroom',
             'poppy','dead_bush','cobweb','tripwire','rail','lever','crimson_fungus','crimson_roots',
             'weeping_vines','soul_fire','lightning_rod','haligtree_white_petals','big_dripleaf_stem') or b.endswith(
             ('_carpet','torch','_button','_pressure_plate','_sign','_banner')):
        return 'air'
    if b in ('ladder','scaffolding','twisting_vines','twisting_vines_plant'):return 'climb'
    if b.endswith(('_wall','_fence','_fence_gate')) or b in ('chain','iron_bars','lantern','soul_lantern',
            'end_rod','pointed_dripstone','glass_pane') or CATALOG.get(b,{}).get('type')=='mechanism':return 'block'
    if b.endswith('_door') and 'open=true' in s:return 'air'
    return 'floor'


def audit(c, *,full=False, strict=False):
    problems=[]
    flags={m.get('flag') for m in c.markers.values()} | {'t_stage_clear','t_sand_clear','h_stage_clear','h_lamps'}
    def where(x,y,z):
        if -48<=x<1008 and -48<=z<816:return 'main'
        if -2032<=x< -1776 and 488<=z<760 and c.name=='haligtree':return 'snow'
        return 'out'
    def landing(name,p,height=2,remote=False):
        x,y,z=p
        if where(*p)=='out' or not -128<y<511:problems.append(f'{name}: outside at {p}')
        under=c.get(x,y-1,z)
        if not full and remote and under=='air' and c.get(x,y,z)=='air':return
        if kind(under) not in ('floor','climb'):problems.append(f'{name}: floor at {p} is {under}')
        for h in range(height):
            b=c.get(x,y+h,z)
            if kind(b) not in ('air','climb'):problems.append(f'{name}: obstructed at {(x,y+h,z)} by {b}')
    if full:landing('entry',c.entry)
    for k,p in c.waypoints.items():landing(k,p)
    occupied=set()
    for k,m in c.markers.items():
        x,y,z=coords(m['pos'])
        if (x,y,z) in occupied or c.get(x,y,z).split('[')[0]!=m['block']:
            problems.append(f'{k}: lost control at {(x,y,z)}, found {c.get(x,y,z)}')
        occupied.add((x,y,z))
        if 'target' in m:landing(k+' target',coords(m['target']),remote=True)
        if m['block']=='legacy_cache' and not m.get('reward'):problems.append(k+': empty cache')
    for k,g in c.gates.items():
        x1,y1,z1=coords(g['bounds'][:3])
        x2,y2,z2=coords(g['bounds'][3:])
        if (1+x2-x1)*(1+y2-y1)*(1+z2-z1)>1024:problems.append(k+': gate too large')
        if any(c.get(x,y,z)!='thorn_lattice' for x in range(x1,x2+1) for y in range(y1,y2+1)
               for z in range(z1,z2+1)):problems.append(k+': lost gate voxels')
    if full:
        for item in list(c.markers.values())+list(c.gates.values()):
            for flag in item['requires']:
                if flag not in flags:problems.append(item['id']+': missing '+flag)
    for k,m in c.posts.items():
        for name in ('home','patrol'):
            if name not in m:continue
            p=m[name]
            b=m['bounds']
            landing(k+' '+name,coords(p),3 if any(v in m['kind'] for v in ('captain','guard','claw')) else 2)
            if any(p[i]<b[i] or p[i]>b[i+3] for i in range(3)):problems.append(k+': outside encounter '+name)
            if any(all(s[i]<=p[i]<=s[i+3] for i in range(3)) for s in c.data['safe']):
                problems.append(k+': in sanctuary '+name)
    for p in problems:print(' !',p)
    if strict and problems:raise ValueError(f'{len(problems)} invalid elements')
    return problems


def key(x,y,z):
    return ((z+128)<<23)+((x+2304)<<10)+(y+128)


def walk(c,start=None,opened=True,stairs=True):
    """Approximate survival reach. Treat authored ladders and bell landings as vertical edges.
    Deliberately no flight, pearls, digging or parkour jumps. Smoke-test only, not physics."""
    category={s:kind(s) for s in c.blocks}
    flags=np.array([{'air':0,'floor':1,'block':2,'climb':3}[category[b]] for b in c.blocks],np.uint8)
    if opened and 'thorn_lattice' in c.ids:flags[c.ids['thorn_lattice']]=0
    feet=set()
    climb=set()
    pad=np.zeros((1,16,16),np.uint8)
    # Sample the solid block under each possible pair of foot/head cells.
    for (cx,cy,cz),s in c.sections.items():
        if not s.any():continue
        upper=c.sections.get((cx,cy+1,cz))
        a=np.concatenate([flags[s],flags[upper[:2]] if upper is not None else np.repeat(pad,2,axis=0)])
        free=(a==0)|(a==3)
        valid=((a[:-2]==1)|(a[1:-1]==3)|(a[:-2]==3)) & free[1:-1] & free[2:]
        for dst,mask in ((feet,valid),(climb,valid & ((a[1:-1]==3)|(a[:-2]==3)))):
            y,z,x=np.nonzero(mask)
            if len(x): dst.update(key(cx*16+x,cy*16+y+1,cz*16+z).tolist())
    links={}
    for m in c.markers.values():
        if m['block'] in ('legacy_rest','legacy_return') or 'target' not in m:continue
        x,y,z=coords(m['pos'])
        target=key(*coords(m['target']))
        for a in range(x-3,x+4):
            for b in range(y-2,y+3):
                for d in range(z-3,z+4):
                    if (a-x)**2+(b-y)**2+(d-z)**2<=12:
                        links.setdefault(key(a,b,d),[]).append(target)
    origin=key(*(start or c.entry))
    if origin not in feet:raise ValueError('Invalid starting tile '+str(start or c.entry))
    q=deque([origin])
    visited={origin}
    while q:
        k=q.popleft()
        for n in (k-1024,k+1024,k-(1<<23),k+(1<<23)):
            if n not in feet:
                if n+1 in feet:n+=1
                elif n-1 in feet:n-=1
                elif n-2 in feet:n-=2
                elif n-3 in feet:n-=3
                else:continue
            if n not in visited:
                visited.add(n)
                q.append(n)
        if stairs and k in climb:
            for n in (k-1,k+1):
                if n in feet and n not in visited:visited.add(n);q.append(n)
        for n in links.get(k,()):
            if n in feet and n not in visited:visited.add(n);q.append(n)
    missing=[name for name,p in c.waypoints.items() if key(*p) not in visited]
    print(f'{len(visited):,} connected standing cells, unreachable waypoints {missing}')
    return visited
