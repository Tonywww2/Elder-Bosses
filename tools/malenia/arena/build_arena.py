"""Author the Haligtree chamber offline. Runtime only places the exported NBT.

No third-party Python packages are required. Custom 16x textures are exported by
ExportTextures.java from archived imagegen originals; this exporter is deterministic.
"""
from pathlib import Path
import gzip
import hashlib
import json
import math
import struct
from collections import Counter

ROOT = Path(__file__).resolve().parents[3]
RES = ROOT / 'src/main/resources'
OUT = Path(__file__).resolve().parent
MIN = (-36, -4, -38)
MAX = (36, 37, 44)
AIR = 'minecraft:air'
FLOOR_Y = 3
ROOT_WOOD = 'elder_bosses:haligtree_root[axis=y]'
FLOWERS = 'elder_bosses:haligtree_white_petals'
AMBER = 'minecraft:ochre_froglight[axis=y]'
IVORY = 'minecraft:calcite'
PALE_WOOD = 'minecraft:stripped_birch_wood[axis=y]'
BRICK = 'minecraft:stone_bricks'
CARVED = 'minecraft:chiseled_stone_bricks'
SHALE = 'minecraft:deepslate_tiles'
voxels = {}


def noise(x, y, z):
    n = (x * 374761393 + y * 668265263 + z * 2147483647 + 7327) & 0xffffffff
    n = ((n ^ (n >> 13)) * 1274126177) & 0xffffffff
    return (n ^ (n >> 16)) / 0xffffffff


def put(x, y, z, block):
    if all(MIN[i] <= v <= MAX[i] for i, v in enumerate((x, y, z))):
        voxels[x, y, z] = block


def floor(x, z):
    # Fill the former basin up to the vestibule; only pool slabs sit half a block lower.
    return FLOOR_Y


def root_tube(points, radii, salt):
    # Curved centerlines are authored here, never recomputed in a game world.
    for i in range(len(points) - 1):
        a, b = points[i], points[i + 1]
        steps = max(1, int(math.dist(a, b) * 3))
        for j in range(steps + 1):
            t = j / steps
            cx, cy, cz = [a[k] + (b[k] - a[k]) * t for k in range(3)]
            radius = radii[i] + (radii[i + 1] - radii[i]) * t
            for x in range(math.floor(cx - radius), math.ceil(cx + radius) + 1):
                for y in range(math.floor(cy - radius), math.ceil(cy + radius) + 1):
                    for z in range(math.floor(cz - radius), math.ceil(cz + radius) + 1):
                        d = math.sqrt((x-cx)**2 + (y-cy)**2 + (z-cz)**2)
                        if d > radius + 0.15 * math.sin(y * 1.3 + salt):
                            continue
                        if math.hypot(x, z) <= 26 and y <= floor(x, z) + 19:
                            continue
                        axis = 'xyz'[max(range(3), key=lambda k: abs(b[k] - a[k]))]
                        material = 'elder_bosses:haligtree_root[axis=' + axis + ']'
                        # Broad lichen pockets, not independent checkerboard speckles.
                        vein = math.sin(x*.42 + z*.26 + salt) + math.sin(y*.44 - z*.17)
                        if vein > 1.55 and d > radius - .9:
                            material = 'minecraft:calcite'
                        put(x, y, z, material)


def root_sanctuary():
    # Split trunk enclosing a recessed, luminous seed. The whole carving stays
    # behind the rear shore, leaving the sightline from the pool open.
    for x in range(-10,11):
        for y in range(4,33):
            dy = y-4
            waist = .65*math.sin(dy*.34)
            a = abs(x-waist)
            reach = 8.3 + 1.2*math.sin(dy*.39+.55) - .125*dy
            for z in range(-34,-26):
                if a <= reach and z <= -27 - int(1.1+math.sin(.85*x+.2*y)):
                    rib = (a+.55*math.sin(dy*.5+x)) % 3.8
                    put(x,y,z,PALE_WOOD if rib<.8 else ROOT_WOOD)
                elif z <= -33 and a < 7:
                    put(x,y,z,'minecraft:deepslate')
    for side in (-1,1):
        # A fork above the hollow and a buttress sweeping out into each bank.
        root_tube([(side*13,4,-25),(side*9,8,-26),(side*7,14,-27),
                   (side*3,19,-28),(side*2,25,-29),(side*8,32,-29)],
                  [3.2,2.8,2.6,2.4,2.1,2.7],41+side)
        root_tube([(side*21,4,-19),(side*15,6,-24),(side*11,10,-26),
                   (side*12,16,-28),(side*17,23,-25),(side*16,31,-26)],
                  [1.7,2.1,2.4,2.1,1.7,2.6],47+side)
        for j in range(3):
            root_tube([(side*(4+j),4,-27),(side*(6+j),8,-27),
                       (side*(5+j),13,-27),(side*(1+j),18+j,-28)],
                      [1.2,.9,1.05,.8],60+j+side)
    # Carve through the fronts of the overlapping roots to a dark inner lining.
    # The forked vein in the lining is visible from both ends of the pool.
    for y in range(4,22):
        width = [4,4,5,6,6,6,6,6,6,5,5,4,4,3,3,2,1,0][y-4]
        for x in range(-width,width+1):
            for z in range(-32,-25):
                put(x,y,z,AIR)
            put(x,y,-33,'minecraft:deepslate')
        for side in (-1,1):
            x = side*(width+1)
            for z in range(-32,-26):
                put(x,y,z,PALE_WOOD if z==-28 else ROOT_WOOD)
            if (y+side)%7 in (1,2): put(x,y,-27,IVORY)
    for y,xs in enumerate(((0,),(-1,0,1),(-2,0,2),(-3,0,3),(-4,-2,0,2,4),
                            (-4,-1,0,1,4),(-3,0,3),(-2,0,2),(-1,0,1),(0,),(0,)),9):
        for x in xs:
            put(x,y,-32,AMBER if x!=0 or y>=17 else PALE_WOOD)
    # A low seat with two armrests and a split crown.
    for x in range(-4,5):
        for z in range(-30,-24):
            if abs(x)+z <= -23: put(x,3,z,'minecraft:stripped_birch_wood[axis=x]')
        for y in range(4, 5+[3,4,3,5,1][abs(x)]):
            put(x,y,-29,PALE_WOOD if abs(x)%2==0 else ROOT_WOOD)
        if abs(x)<=3:
            for z in (-28,-27):
                put(x,4,z,'minecraft:stripped_birch_wood[axis=x]')
                if abs(x)==3: put(x,5,z,IVORY)
    for side in (-1,1):
        for x,z in [(4,-27),(7,-26),(12,-24),(15,-22)]:
            put(side*x,4,z,ROOT_WOOD)
            put(side*x,5,z,AMBER if x in (4,12) else IVORY)
            put(side*x,6,z,FLOWERS)


def vestibule():
    # Light stone insets on a dark processional floor lead to the prayer tile.
    for z in range(26,45):
        for x in range(-5,6):
            d = abs(x) + abs(z-31)
            if d <= 3:
                surface = [IVORY, SHALE, IVORY, CARVED][d]
            elif abs(x) in (3,5):
                surface = CARVED if z%4==3 else SHALE
            else:
                surface = 'minecraft:polished_andesite' if abs(x)<3 else BRICK
            put(x,3,z,surface)
    # Deep arch mouldings grow into the tunnel walls.
    for z in (28,31,36,41):
        for x in range(-7,8):
            a = abs(x)
            soffit = [13,13,12,11,9,4,4,4][a]
            for y in range(soffit,16):
                if a>=5:
                    mat = CARVED if y in (5,9,12) else SHALE if y in (4,8,10) else BRICK
                else:
                    mat = CARVED if x==0 and y==soffit else IVORY if y==soffit else BRICK
                put(x,y,z,mat)
            if a<5:
                for dz in (-1,1):
                    for y in range(soffit+1,15): put(x,y,z+dz,SHALE if y==soffit+1 else BRICK)
        for side in (-1,1):
            for y in range(4,10):
                put(side*5,y,z-1,PALE_WOOD if y not in (4,8) else CARVED)
            put(side*5,7,z,AMBER)
    for s in (-1,1):
        root_tube([(s*10,4,26),(s*9,9,27),(s*7,14,28),(s*3,17,29),(s*2,24,31)],
                  [2.1,1.8,1.6,1.3,2.4],73+s)
        for z in (28,31,36,41):
            put(s*4,4,z,CARVED)
            put(s*4,5,z,AMBER)
            put(s*4,6,z,FLOWERS)


def architecture():
    for x in range(MIN[0], MAX[0]+1):
        for z in range(MIN[2], MAX[2]+1):
            r = math.hypot(x, z)
            angle = math.atan2(z, x)
            wall = 31 + 1.7*math.sin(angle*5+.5) + 1.1*math.sin(angle*9)
            # Concentric grain in the underside of the trunk. Every layer is
            # backed by solid roof, with no free-hanging vines above the pool.
            ring = math.hypot(x+2,(z+1)*1.12) + .85*math.sin(angle*3+r*.25) + .6*math.cos(.5*z)
            roof = 35 - int(max(0, r-6)*.29) - int(1.25*math.sin(ring*.81)+.6*math.sin(x*.47-z*.32))
            roof = min(36,roof)
            surface = floor(x, z)
            for y in range(MIN[1], MAX[1]+1):
                block = AIR
                # A sealed, irregular stone shell and solid fill below the level floor.
                inside_room = r < wall
                passage = abs(x) <= 5 and 27 <= z <= 44 and 4 <= y <= 11
                if y <= surface or not inside_room or y >= roof:
                    patch = math.sin(x*.23 + z*.08) + math.sin(z*.29-y*.22)
                    block = 'minecraft:deepslate' if patch < -.65 else 'minecraft:tuff'
                    if y == roof and r < 25:
                        if ring < 2.8: block = AMBER if ring < 1.7 else IVORY
                        elif ring % 7.8 < 2.6: block = ROOT_WOOD if ring % 7.8 < 2 else PALE_WOOD
                        elif ring % 7.8 < 3.6: block = 'minecraft:deepslate'
                    if y == surface and r < 29:
                        wet = math.sin(x*.21)+math.cos(z*.17)+math.sin((x+z)*.36)*.35
                        block = 'elder_bosses:haligtree_silt' if wet < 1.05 else 'minecraft:tuff'
                        if r < 13:
                            block = 'minecraft:gray_terracotta' if wet > .6 else 'elder_bosses:haligtree_silt'
                    if y < -1:
                        block = 'minecraft:deepslate'
                if passage:
                    block = AIR
                if abs(x) <= 5 and z >= 27 and y == 3:
                    block = 'minecraft:polished_andesite'
                put(x, y, z, block)

    # Wall-root buttresses remain; no separate root strands cross the hall overhead.
    roots = [
        ([(-29,5,-13),(-31,12,-16),(-23,22,-21),(-17,30,-24),(-8,35,-22)],[4,4,3.6,3,2]),
        ([(29,5,-7),(31,12,-9),(26,23,-18),(16,31,-25),(4,36,-29)],[4,4.6,4,3,2]),
        ([(-25,5,19),(-30,11,14),(-29,20,3),(-25,29,-2),(-16,34,6)],[3,3.7,3.8,3,1.8]),
        ([(26,5,19),(30,13,14),(29,23,3),(21,31,8),(12,35,15)],[3.2,4,3.3,3,1.5]),
        ([(-15,5,-28),(-14,14,-31),(-8,23,-30),(-12,31,-28),(-19,36,-22)],[4,5,5.5,4,3]),
        ([(15,5,-27),(14,14,-32),(8,23,-31),(11,32,-29),(20,36,-24)],[4,5,5,4,3]),
        ([(-7,7,-30),(-9,16,-30),(-4,26,-33),(1,36,-32)],[3,4,4,3]),
        ([(8,7,-31),(10,17,-31),(5,28,-33),(1,36,-32)],[3,3.5,4,3]),
        ([(-31,5,2),(-32,14,3),(-28,23,13),(-18,30,22),(-7,34,26)],[3,3,2.4,2,1]),
        ([(31,5,-24),(30,17,-26),(19,26,-22),(11,30,-17)],[3,3,2,1]),
    ]
    for index, (points, radii) in enumerate(roots):
        root_tube(points, radii, index)
    # Thin secondary tendrils follow the banks; none protrude into the duel floor.
    for i in range(14):
        a = i * math.tau / 14
        if abs(math.sin(a)-1) < .12:
            continue
        pts = [(math.cos(a)*r, y, math.sin(a)*r) for r,y in [(29,4),(31,8),(32,16)]]
        root_tube(pts, [1.2,1,.6], i+20)

    # Low, tapering roots run along the perimeter, enclosing pockets of flowers.
    for i,(start,end) in enumerate([(-174,-145),(-138,-105),(-80,-53),(-46,-14),
                                    (-12,20),(28,63),(111,136),(144,175)]):
        path=[]
        for j,(radius,height) in enumerate(((28,4),(28,6),(29,10),(30,15),(31,22))):
            a=math.radians(start+(end-start)*j/4)
            path.append((math.cos(a)*radius,height,math.sin(a)*radius))
        root_tube(path,[1.7,1.5,1.3,1.2,2.2],85+i)
    # Three visible dark alcoves are sealed at the floor by the root bank.
    for cx,cz in [(-28,-12),(29,-8),(-28,12)]:
        for x in range(cx-2,cx+3):
            for z in range(cz-2,cz+3):
                if math.hypot(x,z) < 28:
                    continue
                for y in range(10,17):
                    if ((x-cx)/2.5)**2 + ((y-13)/4)**2 < 1:
                        put(x,y,z,AIR)

    # Carve the recess last so the bank roots cannot bury its lamps.
    root_sanctuary()
    vestibule()
    # Grazing light picks out the pale bark and the far bank rather than
    # punctuating the floor with exposed square lamps.
    for i in range(12):
        a = i*math.pi/6 + .14
        x,z = round(23*math.cos(a)),round(23*math.sin(a))
        put(x,7,z,'minecraft:light[level=11,waterlogged=false]')
        put(x,16+i%3,z,'minecraft:light[level=10,waterlogged=false]')
    for x,z in ((-14,0),(14,0),(0,-14),(0,14)):
        put(x,29,z,'minecraft:light[level=11,waterlogged=false]')
    put(0,8,1,'minecraft:light[level=11,waterlogged=false]')
    for x,z in [(-7,-6),(8,-7),(-8,8),(8,8),(0,-16),(-15,1),(15,1),(0,16)]:
        put(x,6,z,'minecraft:light[level=11,waterlogged=false]')
    for x,y,z in ((-4,11,-24),(4,11,-24),(0,21,-23),(0,30,0)):
        put(x,y,z,'minecraft:light[level=14,waterlogged=false]')

    for x in range(-28,29):
        for z in range(-28,29):
            r = math.hypot(x,z)
            y = floor(x,z)+1
            if r > 28 or voxels.get((x,y,z)) != AIR:
                continue
            wet = (x/10.4)**2 + ((z-1.4)/8.4)**2
            if wet < 1 + .13*math.sin(x*.8+z*.4):
                # Real water above a bottom slab, contained by the full-block shore.
                put(x,y-1,z,'elder_bosses:haligtree_silt_slab[type=bottom,waterlogged=true]')
            else:
                # White drifts echo the waterline, with two winding, worn gaps.
                drift = math.sin(x*.26-z*.19)+math.cos(z*.31)+math.sin(x*.7+z*.23)*.38
                shore = math.sqrt(wet) - 1
                trail = abs(abs(x) - (12.2 + 1.7*math.sin(.32*z) - .047*z*z))
                bank = (.62 if r>17 else .41) + .31*drift + (.35 if shore<.26 else 0)
                if r < 26 and (r>19 or shore<.42) and abs(x)>2:
                    if drift+noise(x,5,z)>1.12: put(x,3,z,'minecraft:moss_block')
                    elif shore<.16: put(x,3,z,'minecraft:gray_terracotta')
                if trail<1.55 and abs(z)<15: bank *= .10
                if (abs(x)<2 and (z<-9 or z>15)) or (z>=25 and abs(x)<=5): continue
                if noise(x,1,z)<bank: put(x,y,z,FLOWERS)
    # Ensure all standing anchors are free, keeping the authored center surface.
    for x,y,z in ANCHORS.values():
        if y == 0:
            continue
        for dx in range(-1,2):
            for dz in range(-1,2):
                for dy in range(4):
                    if voxels.get((x+dx,y+dy,z+dz),'') != 'elder_bosses:haligtree_white_petals':
                        put(x+dx,y+dy,z+dz,AIR)


ANCHORS = {'arena_origin':(0,0,0),'arena_center':(0,FLOOR_Y+1,0),'boss_spawn':(0,FLOOR_Y+1,-11),
           'aeonia_opening':(0,FLOOR_Y+9,0),'player_entry':(0,FLOOR_Y+1,23),'fog_gate':(0,4,31),
           'exit_gate':(0,4,-25)}


# Small, explicit NBT encoder (big-endian, compound root). No runtime generator.
def payload(kind, value):
    if kind == 3:
        return struct.pack('>i', value)
    if kind == 8:
        data=value.encode('utf8'); return struct.pack('>H',len(data))+data
    if kind == 9:
        sub, values=value
        return bytes([sub])+struct.pack('>i',len(values))+b''.join(payload(sub,v) for v in values)
    if kind == 10:
        return b''.join(bytes([k])+payload(8,n)+payload(k,v) for n,(k,v) in value.items())+b'\0'
    raise ValueError(kind)


def state(name):
    base, _, suffix = name.partition('[')
    result={'Name':(8,base)}
    if suffix:
        result['Properties']=(10,{k:(8,v) for k,v in (p.split('=') for p in suffix[:-1].split(','))})
    return result


def template(size, entries, version):
    palette=list(dict.fromkeys(block for _,block,_ in entries))
    indices={n:i for i,n in enumerate(palette)}
    blocks=[]
    for pos,block,metadata in entries:
        item={'pos':(9,(3,list(pos))),'state':(3,indices[block])}
        if metadata:
            item['nbt']=(10,{'mode':(8,'DATA'),'metadata':(8,metadata),'id':(8,'minecraft:structure_block')})
        blocks.append(item)
    return {'DataVersion':(3,version),'size':(9,(3,list(size))),
            'palette':(9,(10,[state(p) for p in palette])),
            'blocks':(9,(10,blocks)),'entities':(9,(10,[]))}


def write_json(path, data):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf8')


def models():
    assets=RES/'assets/elder_bosses'
    def model(name,data): write_json(assets/f'models/block/{name}.json',data)
    def block(name,data):
        write_json(assets/f'blockstates/{name}.json',data)
        write_json(assets/f'models/item/{name}.json',{'parent':f'elder_bosses:block/{name}'})
    model('haligtree_root',{'parent':'minecraft:block/cube_column','textures':{
        'side':'elder_bosses:block/haligtree_root','end':'elder_bosses:block/haligtree_root'}})
    block('haligtree_root',{'variants':{'axis=y':{'model':'elder_bosses:block/haligtree_root'},
        'axis=z':{'model':'elder_bosses:block/haligtree_root','x':90},
        'axis=x':{'model':'elder_bosses:block/haligtree_root','x':90,'y':90}}})
    model('haligtree_silt',{'parent':'minecraft:block/cube_all','textures':{'all':'elder_bosses:block/haligtree_silt'}})
    block('haligtree_silt',{'variants':{'':{'model':'elder_bosses:block/haligtree_silt'}}})
    slab_textures={face:'elder_bosses:block/haligtree_silt' for face in ['bottom','top','side']}
    model('haligtree_silt_slab',{'parent':'minecraft:block/slab','textures':slab_textures})
    model('haligtree_silt_slab_top',{'parent':'minecraft:block/slab_top','textures':slab_textures})
    block('haligtree_silt_slab',{'variants':{
        'type=bottom':{'model':'elder_bosses:block/haligtree_silt_slab'},
        'type=top':{'model':'elder_bosses:block/haligtree_silt_slab_top'},
        'type=double':{'model':'elder_bosses:block/haligtree_silt'}}})
    model('haligtree_altar',{'parent':'minecraft:block/cube_bottom_top','textures':{
        'top':'elder_bosses:block/haligtree_altar','side':'elder_bosses:block/haligtree_root','bottom':'elder_bosses:block/haligtree_silt'}})
    block('haligtree_altar',{'variants':{'':{'model':'elder_bosses:block/haligtree_altar'}}})
    # Legacy surface retained solely so old worlds do not lose registered blocks.
    model('haligtree_shallow_water',{'render_type':'minecraft:translucent','ambientocclusion':False,
        'textures':{'particle':'minecraft:block/water_still','water':'minecraft:block/water_still'},
        'elements':[{'from':[0,.4,0],'to':[16,.4,16],'faces':{'up':{'texture':'#water','tintindex':0,'uv':[0,0,16,16]},
            'down':{'texture':'#water','tintindex':0,'uv':[0,0,16,16]}}}]})
    block('haligtree_shallow_water',{'variants':{'':{'model':'elder_bosses:block/haligtree_shallow_water'}}})
    # Asymmetric 7/9/11-plant clumps, each sprite containing a bloom and a bud.
    # Heights, spacing, widths and crossed-plane angles vary, without collision.
    clusters=[
        [(3,3,8,5),(8,3,11,6),(13,5,7,4),(5,8,9,5),(11,10,6,5),(3,13,6,4),(8,13,8,5)],
        [(3,3,7,4),(8,3,9,5),(13,3,6,4),(3,8,10,6),(8,8,7,4),(13,8,8,5),(3,13,6,4),(8,13,11,6),(13,13,7,4)],
        [(3,3,6,4),(7,3,8,4),(12,3,9,5),(4,7,10,5),(9,6,7,4),(13,7,6,4),(3,11,7,4),(7,10,9,5),(12,11,11,5),(6,14,6,3),(11,14,7,3)]]
    variants=[]
    for variant,plants in enumerate(clusters):
        name='haligtree_white_petals'+('' if variant==0 else '_'+str(variant+1))
        elements=[]
        for i,(x,z,h,w) in enumerate(plants):
            for axis in ['x','z']:
                lo,hi=([x-w/2,0,z],[x+w/2,h,z]) if axis=='x' else ([x,0,z-w/2],[x,h,z+w/2])
                faces=['north','south'] if axis=='x' else ['east','west']
                elements.append({'from':lo,'to':hi,'shade':False,
                    'rotation':{'origin':[x,0,z],'axis':'y','angle':[-22.5,0,22.5,45][(i+variant)%4]},
                    'faces':{f:{'texture':'#flower','uv':[0,0,16,16]} for f in faces}})
        model(name,{'render_type':'minecraft:cutout','ambientocclusion':False,
            'textures':{'particle':'elder_bosses:block/haligtree_white_petals','flower':'elder_bosses:block/haligtree_white_petals'},'elements':elements})
        variants += [{'model':'elder_bosses:block/'+name,'y':y} for y in [0,90,180,270]]
    block('haligtree_white_petals',{'variants':{'':variants}})
    for name in ['haligtree_root','haligtree_silt','haligtree_altar','haligtree_silt_slab','haligtree_white_petals','haligtree_shallow_water']:
        loot={'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':'elder_bosses:'+name}],
               'conditions':[{'condition':'minecraft:survives_explosion'}]}]}
        if name=='haligtree_silt_slab':
            loot['pools'][0]['entries'][0]['functions']=[{'function':'minecraft:set_count','count':2,
                'conditions':[{'condition':'minecraft:block_state_property','block':'elder_bosses:'+name,'properties':{'type':'double'}}]}]
        for folder in ['loot_tables','loot_table']:
            write_json(RES/f'data/elder_bosses/{folder}/blocks/{name}.json',loot)


def forest_threshold(scene):
    # A split, leaning stump encloses the stair void. Its broken lip and flared
    # roots follow the irregular forest edge, leaving a three-wide south door.
    for x in range(-7,8):
        for z in range(32,49):
            r = math.hypot(x,(z-39)*.92)
            a = math.atan2(z-39,x)
            inner = abs(x)<=4 and 35<=z<=43
            path = 2<=x<=4 and z>=39
            if not inner and not path:
                scene[x,57,z] = 'minecraft:moss_block' if noise(x,57,z)<.64 else 'minecraft:rooted_dirt'
            if path:
                scene[x,57,z] = 'minecraft:polished_andesite' if x==3 else BRICK
                continue
            if inner: continue
            bark = 6.5 + .5*math.sin(5*a+.6)+.4*math.cos(8*a)
            crest = 61 + round(1.45*math.cos(3*a-.9)-.25*x+.6*math.sin(z*.91))
            for y in range(58,65):
                if r+.30*(y-58) < bark and y<=crest:
                    scene[x,y,z] = PALE_WOOD if math.sin(13*a+.38*y)>.68 else ROOT_WOOD
    # The crown closes the shaft overhead and joins the leaning outer roots.
    # Keep four clear blocks above the landing and the final three steps.
    for x in range(-5,6):
        for z in range(34,45):
            arch = 62 if x>=2 else 59 + round(1.5*math.cos(.6*x+.25*z))
            top = 63 + round(.85*math.sin(x*.7+z*.41))
            for y in range(58,top+1):
                if y<arch and abs(x)<5 and z not in (34,44) and not (abs(x)<=1 and 36<=z<=42): continue
                if 2<=x<=4 and z==44 and y<62: continue
                mat = ROOT_WOOD if y<arch else 'elder_bosses:haligtree_root[axis=x]'
                if y==top and noise(x,61,z)>.4: mat='minecraft:moss_block'
                scene[x,y,z] = mat
            if top<64 and scene[x,top,z]=='minecraft:moss_block' and noise(x,62,z)>.54:
                scene[x,top+1,z]=FLOWERS
    # Upright jambs and a bough above the stair mouth, lit from underneath.
    for x in range(0,7):
        for z in (44,45):
            a = abs(x-3)
            for y in range(58 if a>=2 else 63-a,65):
                if y>64-(a//2): continue
                scene[x,y,z] = ROOT_WOOD if a>=2 else 'elder_bosses:haligtree_root[axis=x]'
            if a==2: scene[x,60,z] = PALE_WOOD
    # Low radiating root toes leave pockets of moss and flowers between them.
    for start,end in [((-4,44),(-6,47)),((-2,44),(0,47)),((-5,41),(-7,43)),
                      ((-4,34),(-6,32)),((2,34),(4,32)),((5,37),(7,35)),((5,44),(7,47))]:
        for i in range(9):
            t = i/8
            x,z = [round(a+(b-a)*t) for a,b in zip(start,end)]
            for dx in range(-1,2):
                for dz in range(-1,2):
                    u,v = x+dx,z+dz
                    if abs(u)>7 or not 32<=v<=48 or (2<=u<=4 and v>=39): continue
                    if abs(u)<=4 and 35<=v<=43: continue
                    for y in range(58,59+round(3*(1-t))-abs(dx)-abs(dz)):
                        scene[u,y,v] = ROOT_WOOD
    for x in (1,5):
        for z in (44,45):
            scene[x,59,z] = IVORY
            scene[x,60,z] = AMBER if z==44 else CARVED
            scene[x,61,z] = PALE_WOOD
        scene[x,58,46] = CARVED
        scene[x,59,46] = FLOWERS
    for x in range(1,6):
        if x in (1,5):
            scene[x,63,45] = 'minecraft:moss_block'
            scene[x,64,45] = FLOWERS if x==1 else AIR
        else:
            scene[x,63,45] = CARVED if x==3 else IVORY
            scene[x,64,45] = 'minecraft:moss_block'
    scene[0,63,45] = 'minecraft:moss_block'
    scene[0,64,45] = FLOWERS
    scene[6,63,45] = AIR
    scene[3,62,44] = AMBER
    for x in range(-7,8):
        for z in range(32,49):
            if scene[x,57,z] in ('minecraft:rooted_dirt','minecraft:moss_block') and scene[x,58,z]==AIR:
                if noise(x,58,z)<.64: scene[x,58,z]=FLOWERS


# Standing heights are measured at the player's feet. All coordinates are
# local to the unrotated natural template. No rooms are dug at runtime.
ANDESITE = 'minecraft:polished_andesite'
MOSS = 'minecraft:moss_block'
AGED = 'minecraft:mossy_stone_bricks'
GILT = 'minecraft:yellow_terracotta'
RED = 'minecraft:red_terracotta'
CRIMSON = 'minecraft:nether_wart_block'
ROSE = 'minecraft:shroomlight'
ROOT_X = 'elder_bosses:haligtree_root[axis=x]'
ROOT_Z = 'elder_bosses:haligtree_root[axis=z]'
BOOKS = 'minecraft:bookshelf'
DARK = 'minecraft:dark_oak_planks'
# Only the central stump clears the surface. The two vaulted extensions
# stop underground and omit untouched terrain above and behind the side rooms.
UPPER = ((-7,38,32, 7,64,48), (-15,38,32, -8,52,44), (8,38,32, 15,41,44))
UPPER_OFFSET = (-15,38,32)
UPPER_SIZE = (31,27,17)


def fill(scene,x0,x1,y0,y1,z0,z1,block):
    for x in range(x0,x1+1):
        for y in range(y0,y1+1):
            for z in range(z0,z1+1):
                scene[x,y,z] = block


def stairs(scene,x,z,feet,direction,steps,width=3):
    """A flight descending from the given landing. Stairs face uphill."""
    facing = 'north' if direction==1 else 'south'
    block = f'minecraft:stone_brick_stairs[facing={facing},half=bottom,shape=straight,waterlogged=false]'
    for j in range(steps):
        y = feet-1-j
        row = z+direction*j
        for u in range(x,x+width):
            scene[u,y,row] = block
            scene[u,y-1,row] = BRICK
            for dy in range(1,5):
                scene[u,y+dy,row] = AIR


def gallery(scene,x0,x1,y,z0,z1):
    # The bright runner on the shaft landings identifies the main descent.
    fill(scene,x0,x1,y,y+3,z0,z1,AIR)
    for x in range(x0,x1+1):
        for z in range(z0,z1+1):
            scene[x,y-1,z] = IVORY if z==z0 else ANDESITE
        if x in (-3,3):
            scene[x,y-1,z0] = CARVED


def arch(scene,x,y,z,accent):
    # A transverse arched opening in a wall normal to X.
    for dz in range(-2,3):
        height = (5,4,0)[abs(dz)]
        for dy in range(6):
            if dy<height: mat = AIR
            elif dy==height and dz==0: mat = accent
            elif abs(dz)==2: mat = CARVED if dy in (0,3) else ROOT_WOOD
            else: mat = IVORY if dy==height else BRICK
            scene[x,y+dy,z+dz] = mat


def lamp(scene,x,y,z,foot=CARVED):
    scene[x,y,z] = foot
    scene[x,y+1,z] = AMBER
    scene[x,y+2,z] = FLOWERS


def main_stair(scene):
    # Two-wide turning landings, a central root and openings into the side
    # vaults replace the old solid rectangular core. The top stump is unchanged.
    fill(scene,-5,5,4,37,32,44,BRICK)
    for x0,y0,z0,x1,y1,z1 in UPPER:
        fill(scene,x0,x1,y0,y1,z0,z1,BRICK)
    fill(scene,-7,7,58,64,32,48,AIR)
    for x in range(-7,8):
        for z in range(32,49):
            scene[x,57,z]='minecraft:rooted_dirt'
    forest_threshold(scene)
    fill(scene,-4,4,6,57,33,43,AIR)
    fill(scene,-4,1,58,58,35,43,ROOT_WOOD)
    scene[-3,58,36]=AMBER
    # Close off the back of the stump and tie the shell into the canopy.
    fill(scene,-4,4,59,59,33,34,ROOT_WOOD)
    fill(scene,2,4,57,57,39,43,ANDESITE)
    for z in range(39,44):
        scene[3,57,z]=IVORY
    gallery(scene,-4,4,55,33,34)
    gallery(scene,-1,4,55,35,35)
    fill(scene,-4,4,58,58,33,34,ROOT_X)
    scene[0,58,34]=AMBER
    scene[3,58,34]=AMBER
    stairs(scene,2,38,58,-1,3)
    for i in range(6):
        y = 55-i*7
        south = i%2==0
        stairs(scene,-4 if south else 2,35 if south else 41,y,1 if south else -1,7)
        z = 42 if south else 33
        gallery(scene,-4,4,y-7,z,z+1)
    # Stone bands and lamps frame the descending routes through the tree.
    for y in range(7,57):
        for x in range(-4,5):
            for z in (32,44):
                if y>=54 and z==32: mat=ROOT_WOOD
                elif abs(x) in (2,4): mat=ROOT_WOOD
                elif (y-5)%7==0: mat=SHALE
                elif noise(x,y,z)<.17: mat=AGED
                else: mat=BRICK
                scene[x,y,z]=mat
        for s in (-1,1):
            for z in range(33,44):
                if z in (35,39,42): mat = PALE_WOOD if y>36 else ROOT_WOOD
                elif (y-5)%7==0: mat=CARVED
                else: mat=BRICK if y>27 else AGED if noise(s,y,z)>.55 else SHALE
                scene[s*5,y,z]=mat
    for i in range(7):
        y=55-7*i
        z=32 if i%2==0 else 44
        for x in range(-3,4):
            scene[x,y+1,z] = AMBER if abs(x)==3 else CARVED if x==0 else BRICK
        if i<6:
            scene[-5 if i%2==0 else 5,y-2,38] = AMBER
    # A thin twisting trunk instead of a solid 3x7 dividing wall. Flanking
    # balusters follow each flight and leave sightlines between landings.
    for y in range(12,58):
        z=38+round(math.sin(y*.34))
        fill(scene,0,0,y,y,z,z+1,ROOT_WOOD)
        scene[0,y,z-1]=PALE_WOOD if y%9<4 else ROOT_WOOD
        if y%7==1:
            fill(scene,-1,1,y,y,z,z,ROOT_X)
            scene[0,y,z] = AMBER
    for i in range(6):
        for j in range(7):
            side = -1 if i%2==0 else 1
            z = 35+j if side<0 else 41-j
            h = 54-i*7-j
            fill(scene,side,side,h-1,h+1,z,z,ROOT_WOOD)
            scene[side,h+1,z] = IVORY if j%3 else CARVED
    for z in range(36,44):
        fill(scene,1,1,54,58,z,z,ROOT_WOOD)
    for i in range(7):
        z = 35 if i%2==0 else 41
        y = 55-7*i
        if i!=0:
            fill(scene,-1,1,y-1,y,z,z,ROOT_X)
            scene[0,y,z]=CARVED
        else:
            fill(scene,-1,1,y-1,y,36,36,ROOT_X)
    # Bridges end at the tree. Close off the foot of the shaft on the west.
    fill(scene,-4,-2,12,13,35,35,ROOT_X)
    # The stem rises to the top crown and grows out of the last vault.
    fill(scene,0,0,12,12,37,40,ROOT_WOOD)


def chapel(scene):
    # The upper west door opens onto a stair alongside the chapel. The lower
    # door shares the landing with the start of the descent to the ramparts.
    fill(scene,-14,-6,41,49,33,43,AIR)
    fill(scene,-8,-6,46,51,39,43,AIR)
    for z in range(33,44):
        for x in range(-14,-5):
            scene[x,40,z] = IVORY if x==-11 or z in (34,42) else ANDESITE
        for x in (-14,-9):
            if z in (33,37,41,43):
                fill(scene,x,x,41,48,z,z,PALE_WOOD)
                scene[x,41,z]=CARVED
        # Stone ribs over the nave, with warm clerestory lights.
        for x in range(-14,-8):
            a=abs(x+11)
            y=50-(0,0,1,3)[a]-(z in (33,37,41,43))
            fill(scene,x,x,y,50,z,z,BRICK)
            scene[x,y,z]=IVORY if z in (33,37,41,43) else ROOT_Z
    for z in (35,39,42):
        scene[-15,44,z] = AMBER
        scene[-15,43,z] = GILT
        scene[-15,45,z] = IVORY
    # Pews and a recessed sunburst above the prayer stone.
    for z in (36,38):
        for x in (-13,-12,-10,-9):
            scene[x,41,z]=DARK
    for x in range(-14,-7):
        for y in range(41,50):
            d=abs(x+11)+abs(y-45)
            scene[x,y,44] = AMBER if d==2 else GILT if x==-11 and 42<=y<=48 else SHALE
    fill(scene,-12,-10,41,41,42,42,IVORY)
    scene[-11,42,42]=CARVED
    for x in (-13,-10): lamp(scene,x,41,42)
    # A stepped balustrade separates the aisle from the descending stair.
    for z in range(35,44):
        top = min(48,42+z-35)
        fill(scene,-9,-9,41,top-1,z,z,ROOT_WOOD)
        scene[-9,top,z]=CARVED
    for z in (38,39,40):
        fill(scene,-9,-9,46,48,z,z,IVORY)
    stairs(scene,-8,41,48,-1,7)
    gallery(scene,-8,-5,48,42,43)
    gallery(scene,-8,-5,41,33,34)
    for y,z in [(48,42),(41,34)]:
        arch(scene,-5,y,z,AMBER)
    # Clerestory openings beside the main staircase.
    for z in (36,37,39,40):
        h=55-(z-35)
        scene[-5,h+1,z]=PALE_WOOD
        scene[-5,h+2,z]=AMBER if z in (37,40) else GILT
        h=41+(z-35)
        fill(scene,-5,-5,h+1,h+3,z,z,'minecraft:yellow_stained_glass')
        scene[-5,h,z] = CARVED


def archive(scene):
    # The east landing crosses a gallery above a double-height reading room.
    # Its branch stair descends along the west wall to rejoin the main route.
    fill(scene,6,24,27,36,33,43,AIR)
    fill(scene,11,24,27,36,31,32,AIR)
    fill(scene,6,14,37,40,33,43,AIR)
    fill(scene,6,14,41,41,33,43,BRICK)
    fill(scene,6,24,26,26,33,43,DARK)
    fill(scene,11,24,26,26,31,32,DARK)
    for x in range(6,25):
        for z in range(31,44):
            if x<11 and z<33: continue
            if x in (9,12,21) or z in (33,34,42): scene[x,26,z]=ANDESITE
            if 13<=x<=20 and 35<=z<=39:
                scene[x,26,z] = RED if z in (35,39) else 'minecraft:brown_terracotta'
        if x>=15:
            for z in range(31,44):
                y=36-max(0,abs(z-37)-3)
                fill(scene,x,x,y,36,z,z,ROOT_Z if x%4==0 else BRICK)
                if x%4==0: scene[x,y,z]=IVORY
    # The shelves are solid ordinary blocks, separated by structural uprights.
    for x in range(12,25):
        for z in (31,43):
            post=x%4==0
            fill(scene,x,x,27,33,z,z,ROOT_WOOD if post else BOOKS)
            scene[x,30,z] = AMBER if post else DARK
            scene[x,27,z] = CARVED if post else DARK
    for z in range(31,44):
        fill(scene,24,24,27,33,z,z,ROOT_WOOD if z%4==1 else BOOKS)
        scene[24,30,z] = AMBER if z%4==1 else DARK
    for x in (14,19):
        for z in (33,41):
            fill(scene,x,x,27,35,z,z,PALE_WOOD)
            for y in (27,32,35): scene[x,y,z]=CARVED
    for x in (14,15,17,18,19):
        for z in (36,38): scene[x,27,z]=DARK
    for x in range(13,21): scene[x,27,37]=ROOT_X
    for x in (13,20): scene[x,28,37]=AMBER
    # Open mezzanine with sightlines through the ribs and across the shelves.
    fill(scene,6,14,33,33,41,43,DARK)
    fill(scene,10,14,33,33,37,42,DARK)
    for x in range(10,15):
        scene[x,34,37]=CARVED
        scene[x,33,40]=IVORY
    for z in range(37,44):
        scene[14,34,z]=CARVED
    for x in (10,14):
        lamp(scene,x,34,37)
        fill(scene,x,x,27,32,37,37,ROOT_WOOD)
    fill(scene,6,9,27,36,33,41,AIR)
    fill(scene,6,9,27,32,42,43,BRICK)
    for z in range(35,42):
        fill(scene,6,6,27,33,z,z,AGED)
        fill(scene,10,10,27,28+z-35,z,z,ROOT_WOOD)
        scene[10,28+z-35,z] = IVORY
    stairs(scene,7,41,34,-1,7)
    gallery(scene,5,10,27,33,34)
    gallery(scene,5,10,34,42,43)
    arch(scene,5,34,42,AMBER)
    arch(scene,5,27,34,AMBER)
    for z in (36,37,39,40):
        h=28+(z-35)
        fill(scene,5,6,h,h+3,z,z,AIR)
        fill(scene,5,5,h+1,h+3,z,z,'minecraft:yellow_stained_glass')
        scene[5,h,z]=CARVED
    for x,z in ((9,42),(12,39),(16,34),(20,40)):
        scene[x,38 if x<14 else 32,z]=AMBER
        fill(scene,x,x,39 if x<14 else 33,40 if x<14 else 35,z,z,ROOT_WOOD)


def inner_wall(scene):
    # A root-filled ravine. From the north landing a bridge crosses the
    # high end, stairs trace the far wall and a lower arcade returns south.
    fill(scene,-26,-6,13,36,31,43,AIR)
    fill(scene,-26,-6,12,12,31,43,MOSS)
    for x in range(-26,-5):
        for z in range(31,44):
            if noise(x,12,z)<.3: scene[x,12,z]=AGED
            if noise(x,13,z)<.43: scene[x,13,z]=FLOWERS
            if x%5==0 or z in (31,43):
                h=36-max(0,abs(z-37)-3)
                fill(scene,x,x,h,36,z,z,ROOT_Z)
                scene[x,h,z]=IVORY if z in (33,41) else ROOT_Z
    # Arcade on the back wall, descending through visible layers of masonry.
    for x in range(-26,-5):
        for y in range(13,37):
            for z in (30,44):
                post=(x+25)%5==0
                mat=CARVED if post and y in (17,24,31) else PALE_WOOD if post else BRICK
                if not post and y in (17,24,31): mat = SHALE
                if (x+23)%5==0 and y in (15,22,29): mat=AMBER
                scene[x,y,z]=mat
    # Tall piers flare into arches carrying both traverses.
    fill(scene,-26,-25,26,27,32,32,ROOT_X)
    fill(scene,-26,-26,20,27,35,41,ROOT_Z)
    for lo,hi,y in ((32,35,27),(40,43,20)):
        for x in range(-24,-5):
            d=min(abs(x-base) for base in (-24,-15,-6))
            rise=(11,6,4,3,2)[d]
            for z in range(lo,hi+1):
                fill(scene,x,x,max(13,y-rise),y-1,z,z,BRICK)
                scene[x,y-1,z]=IVORY if z in (lo,hi) else ANDESITE
                scene[x,max(13,y-rise),z]=SHALE if d>0 else CARVED
                if z in (lo,hi):
                    scene[x,y,z]=CARVED if x%4==0 else ROOT_X
        for x in (-19,-11):
            lamp(scene,x,y,hi if y==27 else lo)
        for x in (-24,-15,-6):
            fill(scene,x,x,13,y-2,lo,hi,BRICK)
    # Main access is always at the landing level, never through a stair tread.
    gallery(scene,-26,-5,27,33,34)
    gallery(scene,-26,-5,20,42,43)
    fill(scene,-24,-6,20,23,41,41,AIR)
    fill(scene,-24,-6,19,19,41,41,ANDESITE)
    for x in (-5,-20):
        arch(scene,x,27,34,AMBER)
        arch(scene,x,20,42,AMBER)
    for z in range(35,42):
        h=26-(z-35)
        fill(scene,-26,-22,13,h-1,z,z,AGED)
        fill(scene,-22,-22,h,h+1,z,z,ROOT_WOOD)
        scene[-22,h+1,z]=IVORY
    stairs(scene,-25,35,27,1,7)
    # A pale branch dips under the high bridge and clings to the roof.
    for y in range(13,37):
        x=-11-round((y-13)*.32+1.7*math.sin((y-12)*.36))
        for dx in range(-2,3):
            for dz in range(-1,2):
                if abs(dx)+abs(dz)>1 and y>17: continue
                scene[x+dx,y,37+dz] = PALE_WOOD if dx==1 else ROOT_WOOD
        if y in (16,23,30):
            scene[x,y,38]=AMBER
    for x in (-17,-12):
        lamp(scene,x,13,39)
    fill(scene,-15,-15,13,14,37,38,ROOT_WOOD)
    # Recessed windows along the main stair reveal bridge and ravine.
    for z in (36,37,39,40):
        y=27-(z-35)
        fill(scene,-5,-5,y+1,y+4,z,z,AIR)
        scene[-5,y,z]=IVORY
    scene[-5,27,36]=CARVED


def drain(scene):
    # Pairs of flush, oxidized channels and inset grates. No free liquids or
    # damaging blocks. The scarlet growths stay outside the walking routes.
    fill(scene,6,25,13,24,31,43,AIR)
    fill(scene,6,25,12,12,31,43,SHALE)
    fill(scene,6,25,12,25,30,30,AGED)
    for z in range(31,44):
        for x in range(6,26):
            if z in (35,39):
                scene[x,12,z] = 'minecraft:oxidized_cut_copper' if x%4 else CARVED
            elif z in (36,37,38): scene[x,12,z]=ANDESITE
            elif noise(x,12,z)<.65: scene[x,12,z]=AGED
            if x in (10,15,20,25):
                a=abs(z-37)
                spring=13+(9,9,8,7,5,0,0)[a]
                fill(scene,x,x,spring,24,z,z,AGED)
                scene[x,spring,z]=CARVED if a==0 else BRICK
                if a==5: scene[x,15,z]=ROSE
    # The high walk looks into the drain, then crosses behind the arcades.
    gallery(scene,5,23,20,42,43)
    fill(scene,6,23,19,19,41,41,BRICK)
    for x in range(6,21):
        fill(scene,x,x,20,20,41,41,ROOT_X if x%4 else CARVED)
        if x%5==0: fill(scene,x,x,13,18,41,43,BRICK)
    fill(scene,20,24,20,23,41,43,AIR)
    fill(scene,20,24,19,19,42,43,BRICK)
    fill(scene,20,24,13,23,33,41,AIR)
    for z in range(35,42):
        h=13+z-35
        fill(scene,20,24,13,h-1,z,z,BRICK)
        fill(scene,20,20,h,h+1,z,z,AGED)
        scene[20,h+1,z]=IVORY
    stairs(scene,21,41,20,-1,7)
    gallery(scene,5,24,13,33,34)
    arch(scene,5,20,42,ROSE)
    arch(scene,5,13,34,ROSE)
    for x in (8,13,18):
        for z in (32,41):
            for dx in (-1,0,1):
                scene[x+dx,13,z] = CRIMSON if dx else ROSE
                scene[x+dx,14,z] = RED if dx else CRIMSON
            scene[x,15,z] = CRIMSON
            if z==41: scene[x,13,z-1]=ROSE
    # A dry grotto at the end of a short fork. The flower's petals turn
    # upward around a glowing core, visible down the centre of the culvert.
    fill(scene,26,33,13,22,28,42,AIR)
    fill(scene,26,33,12,12,28,42,MOSS)
    for x in range(26,34):
        for z in range(28,43):
            d=math.hypot(x-30,z-35)
            if d>3.4 and noise(x,12,z)<.57: scene[x,13,z]=FLOWERS
            if d<3.55:
                scene[x,12,z]=RED
                r=round(d)
                angle=math.atan2(x-30,z-35)
                tip=math.cos(5*angle+.6)
                if r<=1:
                    scene[x,13,z]=ROSE if r==1 else GILT
                    if r==0: scene[x,14,z]=ROSE
                elif tip>-.32 or r<3:
                    h=13+(r==3 and tip>0)+(tip>.64)
                    fill(scene,x,x,13,h,z,z,CRIMSON)
                    scene[x,h,z]=RED if tip<.3 else 'minecraft:red_mushroom_block'
                    if r==3 and tip>.58:
                        scene[x,h,z]='minecraft:orange_terracotta'
    for x,z in ((26,30),(33,32),(33,39),(27,42)):
        fill(scene,x,x,13,22,z,z,ROOT_WOOD)
        scene[x,16,z]=ROSE
    for z in (36,37,39,40):
        y=14+(z-35)
        fill(scene,5,5,y+1,y+4,z,z,AIR)
        scene[5,y,z]=AGED
    scene[5,20,40]=CARVED


def root_walk(scene):
    # Walk under the high bridge before taking the final, independent flight.
    # Keep the neighbouring lower arcade above the garden path intact.
    fill(scene,-21,-5,13,17,33,34,AIR)
    fill(scene,-21,-5,12,12,33,34,ANDESITE)
    for x in (-15,-6):
        arch(scene,x,13,34,AMBER)
    arch(scene,-5,13,34,AMBER)
    for x in (-21,-18,-12,-9):
        lamp(scene,x,13,32)
    fill(scene,-22,-18,13,13,42,42,ROOT_X)
    for z in range(35,42):
        h=12-(z-35)
        fill(scene,-21,-19,h,17,z,z,AIR)
        fill(scene,-22,-22,6,14,z,z,ROOT_WOOD)
        fill(scene,-18,-18,6,13,z,z,ROOT_WOOD)
        scene[-18,13,z]=IVORY
        if z in (36,40):
            scene[-22,h+2,z]=AMBER
    # Sealed lower passage passes under the garden. Its centre line turns
    # towards the actual prayer tile at (0,3,31), outside the combat disc.
    fill(scene,-22,4,5,11,39,44,BRICK)
    fill(scene,-21,2,6,10,40,43,AIR)
    for x in range(-21,3):
        for z in range(40,44):
            scene[x,5,z] = IVORY if z==42 else ANDESITE if z==43 else MOSS
        if x%4==0:
            fill(scene,x,x,6,10,40,40,ROOT_WOOD)
            fill(scene,x,x,10,10,40,43,ROOT_Z)
            scene[x,8,40]=AMBER
            fill(scene,x,x,6,10,44,44,ROOT_WOOD)
            scene[x,7,44]=CARVED
            scene[x,9,44]=PALE_WOOD
        elif x>=-17:
            scene[x,6,40]=FLOWERS
    # Re-open the foot of the stair through the tunnel roof.
    fill(scene,-21,-19,6,12,40,41,AIR)
    stairs(scene,-21,35,13,1,7)
    fill(scene,-18,-18,6,10,40,41,ROOT_WOOD)
    fill(scene,-4,4,4,11,32,39,BRICK)
    fill(scene,-2,2,6,10,35,42,AIR)
    fill(scene,-2,2,4,10,32,34,AIR)
    for z in range(36,42):
        for x in range(-2,3):
            scene[x,5,z] = IVORY if x==0 else ANDESITE
    for z in (33,36,39):
        for s in (-1,1):
            fill(scene,s*3,s*3,4,10,z,z,ROOT_WOOD)
            scene[s*3,7,z]=AMBER
            scene[s*3,8,z]=CARVED
            scene[s*2,10,z]=IVORY
        scene[0,10,z]=CARVED
    for x in (-2,2):
        fill(scene,x,x,4,5,34,35,BRICK)
        scene[x,6,35]=FLOWERS
    stairs(scene,-1,35,6,-1,2)


def wayfinding(scene):
    # Light paving bends towards each descending flight. Paired thresholds
    # distinguish optional rooms from the unbroken main route.
    for i in range(7):
        y=55-i*7
        z=34 if i%2==0 else 42
        for x in range(-4,5):
            scene[x,y-1,33 if i%2==0 else 43]=ANDESITE
            scene[x,y-1,z]=GILT if abs(x)==3 else IVORY
        if i==0: scene[3,y-1,35]=IVORY
        if i==6: scene[-3,y-1,z]=IVORY
    for y,x,z,mark in ((48,-5,42,GILT),(41,-5,34,GILT),(34,5,42,DARK),(27,5,34,DARK),
                       (27,-5,34,AGED),(20,-5,42,AGED),(20,5,42,RED),(13,5,34,RED)):
        for dz in (-1,0,1):
            scene[x,y-1,z+dz]=mark if dz else CARVED
    for x in range(-21,-4):
        scene[x,12,34]=IVORY if x!=-20 else GILT
    for z in range(36,43):
        scene[0,5,z]=IVORY if z!=42 else GILT
    # Mark the entrance to the final gallery with paired flower lamps.
    for x in (-2,2):
        lamp(scene,x,6,37)


def descent():
    scene=voxels.copy()
    main_stair(scene)
    chapel(scene)
    archive(scene)
    inner_wall(scene)
    drain(scene)
    root_walk(scene)
    wayfinding(scene)
    return scene


def worldgen_entrance(base_parts):
    """Compose only the natural variant. Reuse every unchanged manual piece."""
    scene=descent()
    parts=[]
    modified=[]
    for name,offset,size,entries in base_parts:
        changed=any(scene[tuple(offset[i]+p[i] for i in range(3))]!=b for p,b,_ in entries)
        if changed:
            name='worldgen_'+name
            entries=[(p,scene[tuple(offset[i]+p[i] for i in range(3))],n) for p,_,n in entries]
            modified.append((name,size,entries))
        parts.append((name,offset,size,entries))
    offset,size=UPPER_OFFSET,UPPER_SIZE
    # One sparse part preserves the surface footprint and avoids clearing
    # unrelated forest blocks above the side vaults.
    entries=[((x-offset[0],y-offset[1],z-offset[2]),scene[x,y,z],None)
             for x0,y0,z0,x1,y1,z1 in UPPER
             for y in range(y0,y1+1) for z in range(z0,z1+1) for x in range(x0,x1+1)]
    assert len(scene)==len(voxels)+len(entries), "Unexpected writes outside the authored bounds"
    parts.append(('worldgen_entry_top',offset,size,entries))
    modified.append(('worldgen_entry_top',size,entries))
    anchors={**ANCHORS,'surface_entry':(3,58,46)}
    markers=[(p,'minecraft:structure_block[mode=data]','anchor:'+n) for n,p in anchors.items()]
    markers += [(p,'minecraft:structure_block[mode=data]','part:'+n) for n,p,_,_ in parts]
    entries=[(tuple(p[i]-MIN[i] for i in range(3)),b,m) for p,b,m in markers]
    modified.append(('worldgen_root',(73,69,87),entries))
    hashes={}
    for folder,version in [('structures',3465),('structure',3955)]:
        target=RES/f'data/elder_bosses/{folder}/arena/malenia'
        for name,size,entries in modified:
            compressed=gzip.compress(b'\x0a\x00\x00'+payload(10,template(size,entries,version)),mtime=0)
            (target/f'{name}.nbt').write_bytes(compressed)
            hashes[f'{folder}/{name}']=hashlib.sha256(compressed).hexdigest()
    write_json(OUT/'worldgen_manifest.json',{'revision':7,'bounds':[MIN,(36,64,48)],'surface_entry':anchors['surface_entry'],
        'upper_volumes':UPPER,'authored_cells':len(scene),
        'landings':[55,48,41,34,27,20,13,6],'side_routes':{'chapel':[48,41],'archive':[34,27],
        'inner_wall':[27,20],'drain':[20,13]},
        'stair_width':3,'stair_rise':54,'approach_steps':2,'parts':[{'name':n,'offset':p,'size':s} for n,p,s,_ in parts],'sha256':hashes})


def export():
    architecture()
    # A flush prayer tile below the fog_gate anchor preserves walking clearance.
    voxels[0,3,31]='elder_bosses:haligtree_altar'
    parts=[]
    # Maximum part edge 32. Includes explicit air for a clean authored room.
    for x in range(MIN[0],MAX[0]+1,32):
        for y in range(MIN[1],MAX[1]+1,32):
            for z in range(MIN[2],MAX[2]+1,32):
                size=tuple(min(32,MAX[i]-v+1) for i,v in enumerate((x,y,z)))
                name=f'part_{len(parts):02d}'
                entries=[((dx,dy,dz),voxels[x+dx,y+dy,z+dz],None)
                         for dy in range(size[1]) for dz in range(size[2]) for dx in range(size[0])]
                parts.append((name,(x,y,z),size,entries))
    markers=[(p,'minecraft:structure_block[mode=data]','anchor:'+n) for n,p in ANCHORS.items()]
    markers += [(p,'minecraft:structure_block[mode=data]','part:'+n) for n,p,_,_ in parts]
    # The aggregate bounds of fixed parts are the placement/recovery volume.
    shift=lambda p:tuple(p[i]-MIN[i] for i in range(3))
    rootentries=[(shift(p),b,m) for p,b,m in markers]
    fullsize=tuple(MAX[i]-MIN[i]+1 for i in range(3))
    hashes={}
    for folder,version in [('structures',3465),('structure',3955)]:
        target=RES/f'data/elder_bosses/{folder}/arena/malenia'
        target.mkdir(parents=True,exist_ok=True)
        exports=[('root',fullsize,rootentries)]+[(n,s,e) for n,_,s,e in parts]
        for name,size,entries in exports:
            data=b'\x0a\x00\x00'+payload(10,template(size,entries,version))
            compressed=gzip.compress(data,mtime=0)
            (target/f'{name}.nbt').write_bytes(compressed)
            hashes[f'{folder}/{name}']=hashlib.sha256(compressed).hexdigest()
    worldgen_entrance(parts)
    models()
    write_json(OUT/'manifest.json',{'revision':6,'theme':'haligtree_roots','bounds':[MIN,MAX],
        'combat_radius':26,'clear_core_radius':18,'floor_y':FLOOR_Y,'max_bank_rise':0,'pool_depth':.5,'anchors':ANCHORS,
        'parts':[{'name':n,'offset':p,'size':s} for n,p,s,_ in parts],
        'block_counts':dict(Counter(voxels.values())),'sha256':hashes})
    # Geometry review input, not a second runtime source.
    preview=ROOT/'build/malenia-arena'
    preview.mkdir(parents=True,exist_ok=True)
    write_json(preview/'voxels.json',{'bounds':[MIN,MAX],'blocks':[[*p,b] for p,b in voxels.items() if b!=AIR]})
    print(f'Exported {len(parts)} parts per version; {len(voxels)} authored cells; {fullsize}.')


if __name__=='__main__':
    export()
