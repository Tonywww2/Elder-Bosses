"""Elphael. The fortified ring, the flooded streets and the roots over the lower shrine.

Coordinates are atlas (u, feet Y, v). The column above 194, great lift and old
underground shrine belong to adjacent districts. Nothing here modifies their voxels.
"""
from math import ceil, cos, pi, sin, sqrt
from city import line

BRICK = 'elphael_bricks'
WHITE = 'elphael_marble'
GILT = 'elphael_inlay'
SLAB = 'elphael_marble_slab'
TILE = 'verdigris_tiles'
CAP = 'verdigris_tile_slab'
ASH = 'haligtree_ashwood'
ROOT = 'haligtree_root'
MUD = 'haligtree_silt'
WATER = 'haligtree_silt_slab[type=bottom,waterlogged=true]'
PETAL = 'haligtree_white_petals'
PANE = 'light_blue_stained_glass'
LIGHT = 'ochre_froglight'
OAK = 'dark_oak_planks'
COPPER = 'waxed_weathered_cut_copper'
BAND = 'waxed_exposed_cut_copper'
RUST = 'red_terracotta'
DIR = {(1, 0): 'east', (-1, 0): 'west', (0, 1): 'south', (0, -1): 'north'}


def sign(n):
    return (n > 0) - (n < 0)


def beam(c, a, b, width, material):
    for x, y, z in line(a, b):
        c.box(x-width, y-width, z-width, x+width, y+width, z+width, material)


def post(c, x, y, z, height=4):
    c.set(x, y, z, BRICK)
    c.box(x, y+1, z, x, y+height-2, z, WHITE)
    c.set(x, y+height-1, z, GILT)
    c.set(x, y+height, z, LIGHT)
    c.set(x, y+height+1, z, CAP)


def road(c, *nodes, half=3, skin=WHITE, rail=True, deep=False, foot=12):
    """One connected deck. Cross-sections on both sides of a turn share the corner.
    Arches taper towards the keystone. Height changes use stairs facing uphill.
    """
    paving = {}
    rim = {}
    for a, b in zip(nodes, nodes[1:]):
        axis = abs(a[0]-b[0]) >= abs(a[2]-b[2])
        dx, dz = (0, 1) if axis else (1, 0)
        sx, sz = sign(b[0]-a[0])*int(axis), sign(b[2]-a[2])*int(not axis)
        ascent = sign(b[1]-a[1])
        if ascent:
            facing = DIR[sx*ascent, sz*ascent]
            stair = f'elphael_marble_stairs[facing={facing}]' if skin != ROOT else f'birch_stairs[facing={facing}]'
        rows = list(line(a, b))
        for i, (x, y, z) in enumerate(rows):
            step = (ascent > 0 and i and rows[i-1][1] != y
                    or ascent < 0 and i+1 < len(rows) and rows[i+1][1] != y)
            for t in range(-half, half+1):
                material = skin
                if step:
                    material = stair
                elif abs(t) == half-1 and half > 2:
                    material = ASH if skin == ROOT else BRICK
                elif i % 12 == 6 and t == 0:
                    material = GILT
                paving[x+t*dx,z+t*dz] = y, material
            for side in (-1, 1):
                rim[x+side*(half+1)*dx, z+side*(half+1)*dz] = y, i
            if deep:
                d = min(i%16, 16-i%16)
                depth = (12, 10, 8, 6, 5, 5, 4, 4, 4)[d]
                c.box(x-half*dx, y-depth, z-half*dz, x+half*dx, y-3, z+half*dz, BRICK)
                for side in (-1, 1):
                    c.set(x+side*half*dx, y-depth, z+side*half*dz, WHITE)
                if i % 16 == 0 and y - foot > 12 and z > 224:
                    c.box(x-2, foot, z-2, x+2, y-6, z+2, BRICK)
                    c.box(x-3, y-11, z-3, x+3, y-9, z+3, WHITE)
                    for side in (-1, 1):
                        c.box(x+3*side*dx, foot, z+3*side*dz, x+3*side*dx, y-8, z+3*side*dz, WHITE)
            elif skin == ROOT:
                c.box(x-dx, y-4, z-dz, x+dx, y-2, z+dz, ASH)
    for (x, z), (y, material) in paving.items():
        c.set(x, y-2, z, ROOT if skin == ROOT else BRICK)
        c.set(x, y-1, z, material)
        c.box(x, y, z, x, y+3, z, 'air')
    for (x, z), (y, i) in rim.items():
        if (x, z) in paving:
            continue
        c.set(x, y-2, z, ASH if skin == ROOT else BRICK)
        c.set(x, y-1, z, skin if skin == ROOT else WHITE)
        if rail:
            if i % 16 == 8:
                post(c, x, y, z, 3)
            else:
                c.set(x, y, z, 'birch_slab' if skin == ROOT else 'elphael_brick_slab')


def pad(c, x, y, z, rx, rz, paving=WHITE):
    c.box(x-rx, y-4, z-rz, x+rx, y-2, z+rz, BRICK)
    c.deck(x,y,z,rx+1,rz+1,WHITE)
    c.deck(x,y,z,rx,rz,paving)
    c.box(x-rx,y,z-rz,x+rx,y+4,z+rz,'air')
    for dx in (-rx, rx):
        for dz in (-rz, rz):
            c.box(x+dx-1, y-9, z+dz-1, x+dx+1, y-3, z+dz+1, BRICK)
            c.set(x+dx, y-1, z+dz, GILT)


def ladder(c, x, z, lower, upper):
    c.box(x-1,lower,z-1,x+1,upper+1,z-1,BRICK)
    c.box(x,lower,z,x,upper,z,'ladder[facing=south]')
    c.box(x,upper+1,z,x,upper+3,z,'air')
    c.set(x-1,upper,z-1,LIGHT)
    c.set(x+1,lower+2,z-1,LIGHT)
    for y in (lower,upper):
        c.safe((x-4,y-2,z-3,x+4,y+3,z+4))


def arch(c, x, y, z, across_x, r=2, height=5, thick=1):
    """Carve a stepped pointed opening perpendicular to the route."""
    for i in range(-r-1, r+2):
        top = y+height - abs(i)
        u, v = (x+i,z) if across_x else (x,z+i)
        dx, dz = (0,thick) if across_x else (thick,0)
        if abs(i) <= r:
            c.box(u-dx,y,v-dz,u+dx,top,v+dz,'air')
            c.box(u-dx,top+1,v-dz,u+dx,top+1,v+dz,GILT if not i else WHITE)
        else:
            c.box(u-dx,y,v-dz,u+dx,top+2,v+dz,WHITE)
            c.box(u-dx,y+2,v-dz,u+dx,y+2,v+dz,GILT)


def hall(c,x,y,z,rx,rz,h,*,doors='ns',style=0,paving=OAK):
    """Pier-and-window shell. The four roof profiles share a two-block eave."""
    pad(c,x,y,z,rx+1,rz+1,paving)
    c.box(x-rx,y,z-rz,x+rx,y+h,z+rz,BRICK)
    c.box(x-rx+1,y,z-rz+1,x+rx-1,y+h-1,z+rz-1,'air')
    for side in (-1,1):
        u,v=x+side*rx,z+side*rz
        for i in range(2,rx,4):
            for s in (-1,1):
                xx = x+i*s
                c.box(xx-1,y+2,v,xx+1,y+h-3,v,PANE)
                c.set(xx,y+h-2,v,'yellow_stained_glass')
                c.box(xx-1,y+1,v+side,xx+1,y+1,v+side,SLAB)
        for i in range(3,rz,5):
            for s in (-1,1):
                zz = z+i*s
                c.box(u,y+2,zz-1,u,y+h-3,zz+1,PANE)
                c.set(u,y+h-2,zz,'yellow_stained_glass')
                c.box(u+side,y+1,zz-1,u+side,y+1,zz+1,SLAB)
        for xx in (x-rx,x+rx):
            c.box(xx-1,y,v-1,xx+1,y+h,v+1,WHITE)
            c.box(xx-1,y+h-2,v-1,xx+1,y+h-2,v+1,GILT)
            c.set(xx-side,y+h-1,v-side,LIGHT)
    for side in doors:
        xx = x + rx*((side=='e')-(side=='w'))
        zz = z + rz*((side=='s')-(side=='n'))
        arch(c,xx,y,zz,side in 'sn', min(2, min(rx,rz)-2), min(5,h-2))
    c.deck(x,y+h+1,z,rx+1,rz+1,WHITE)
    for dy in range(1,rx+3):
        a=rx+2-dy
        b=max(1,rz+1-(dy-1 if style%3==0 else (dy-1)//2 if style%3==1 else 0))
        c.deck(x,y+h+dy+1,z,a,b,TILE if a else BAND)
        if a>1 and b>1:
            c.box(x-a+1,y+h+dy,z-b+1,x+a-1,y+h+dy,z+b-1,'air')
        for zz in (z-b,z+b):
            for xx in (x-a,x+a):
                c.set(xx,y+h+dy,zz,COPPER)
    c.set(x,y+h+rx+3,z,GILT)
    c.set(x,y+h+rx+4,z,'lightning_rod')
    c.box(x,y+h-2,z,x,y+h-1,z,'chain[axis=y]')
    c.set(x,y+h-3,z,'lantern[hanging=true]')


def furnishing(c, x,y,z,kind):
    """Leave both central aisles unobstructed, including the route behind the counter."""
    if kind in ('barracks','infirmary'):
        for s in (-1,1):
            for d in (-3,2):
                c.box(x+3*s,y,z+d,x+3*s,y,z+d+1,'white_wool' if kind=='infirmary' else 'cyan_wool')
                c.set(x+3*s,y+1,z+d,'white_carpet')
                c.set(x+2*s,y,z+d,'spruce_slab')
        c.set(x+3,y+1,z+2,'light_gray_carpet')
    elif kind in ('apothecary','greenhouse'):
        for s in (-1,1):
            c.box(x+3*s,y,z-3,x+3*s,y,z+3,'moss_block')
            for i, plant in enumerate(('allium','red_tulip','azure_bluet','white_tulip')):
                c.set(x+3*s,y+1,z-3+2*i,plant)
            c.set(x+2*s,y,z+2,'water_cauldron[level=3]')
    elif kind in ('bindery','scribes','archive'):
        for s in (-1,1):
            c.box(x+3*s,y,z-3,x+3*s,y+3,z-2,'bookshelf')
            c.box(x+2*s,y,z+2,x+3*s,y,z+2,'birch_planks')
            c.set(x+2*s,y+1,z+2,'birch_pressure_plate')
            c.set(x+3*s,y+1,z+2,'lantern')
            c.set(x+2*s,y,z+3,'spruce_stairs[facing=north]')
    elif kind in ('pump','cistern'):
        for s in (-1,1):
            c.box(x+3*s,y,z+2,x+3*s,y+5,z+2,COPPER)
            c.box(x+3*s,y+3,z-2,x+3*s,y+3,z+2,BAND)
            c.set(x+3*s,y,z-2,'water_cauldron[level=3]')
            c.set(x+3*s,y+2,z-2,'chain')
    elif kind in ('armory','store'):
        c.box(x-3,y,z+2,x-2,y+2,z+3,'stripped_spruce_log[axis=x]')
        c.box(x+2,y,z-3,x+3,y+1,z-2,'hay_block')
        c.set(x-3,y,z-2,'fletching_table')
        c.set(x-2,y,z-2,'anvil[facing=east]')
        c.set(x+3,y,z+2,'smithing_table')
    else:
        for s in (-1,1):
            c.box(x+3*s,y,z-3,x+3*s,y,z-1,OAK)
            c.set(x+3*s,y+1,z-2,'light_weighted_pressure_plate')
            c.set(x+3*s,y+1,z-3,'lantern')
            c.set(x+2*s,y,z-2,'spruce_stairs[facing='+('west' if s>0 else 'east')+']')
            c.box(x+2*s,y,z+3,x+3*s,y,z+3,'birch_planks')
            c.set(x+3*s,y+1,z+3,'white_carpet')


def lot(c,x,y,z,kind,variant,doors='ns'):
    rx,rz = ((5,6),(6,5),(5,7),(7,6))[variant%4]
    h = 7 + variant%3
    hall(c,x,y,z,rx,rz,h,doors=doors,style=variant)
    furnishing(c,x,y,z,kind)
    if kind in ('lookout','cistern','archive'):
        c.box(x-rx+1,y+h-1,z+2,x+rx-1,y+h-1,z+rz-1,ASH+'[axis=x]')
        c.box(x-rx+1,y+h,z+2,x+rx-1,y+h+2,z+rz-1,'air')
        c.box(x+2,y+2,z+2,x+2,y+h,z+2,ASH)
        c.box(x+2,y,z+3,x+2,y+h,z+3,'ladder[facing=south]')
        c.set(x+2,y+1,z+2,ASH)
        c.set(x+2,y,z+2,ASH)
        c.box(x+2,y+h+1,z+3,x+2,y+h+2,z+3,'air')
        c.set(x+1,y+h,z+3,LIGHT)
    if kind == 'armory':
        c.box(x-3,y+4,z+2,x-3,y+4,z+4,'chain[axis=z]')


def cache(c, id, x,y,z, *gifts):
    c.marker('h_'+id,'legacy_cache',x,y,z,reward=gifts)
    c.set(x,y-1,z,GILT)


def rootstock(c):
    """A fluted trunk with living ridges and radiating roots. Upper district continues at 195."""
    for y in range(-118,195):
        radius = 51 + max(0,132-y)//15
        c.disc(521,y,447,radius,ROOT,inner=radius-6 if y not in (-118,194) else 0)
        for i in range(19):
            angle = 2*pi*i/19+(194-y)*.0028
            size = 2 + (i*3)%5 + max(0,120-y)//55
            x = 521 + round((radius-2)*cos(angle))
            z = 447 + round((radius-2)*sin(angle))
            c.disc(x,y,z,size,ROOT if i%3 else ASH)
            if i%4 == 1 and y%27 <= 15:
                c.set(x+round(size*cos(angle)),y,z+round(size*sin(angle)), 'stripped_birch_log')
    for k in range(12):
        t = 2*pi*k/12
        points = [(521+round(r*cos(t+a)),y,447+round(r*sin(t+a)))
                  for r,y,a in ((40,78,0),(80,30,.09),(84,-28,.13),(170,-88,.17))]
        for i,(a,b) in enumerate(zip(points,points[1:])):
            beam(c,a,b,8-i*2,ROOT)
    for end in ((349,87,389),(418,61,519),(588,46,637),(291,71,586),(783,81,346),(479,84,307)):
        beam(c,(521,66 if end[0] == 291 else 88,447),end,3,ROOT)
        x,y,z=end
        beam(c,(x,y,z),(x+6,y-28,z+6),2,ASH)

def flying_buttress(c, x,y,z):
    """A balcony under each crest, a raking rib and an outer foundation pier."""
    dx,dz = x-521,z-447
    if abs(dx) > abs(dz):
        dx,dz = sign(dx),0
    else:
        dx,dz = 0,sign(dz)
    u,v = x+dx*20,z+dz*20
    c.box(u-3,-18,v-3,u+3,y-28,v+3,BRICK)
    for i in range(-12, y-30, 14):
        c.box(u-4,i,v-4,u+4,i+1,v+4,WHITE)
        c.box(u-4,i+2,v-4,u+4,i+2,v+4,TILE)
    c.box(u-4,y-32,v-4,u+4,y-29,v+4,WHITE)
    for s in (-1,1):
        beam(c,(x+dz*2*s,y-4,z+dx*2*s),(u+dz*2*s,y-28,v+dx*2*s),1,WHITE)
    beam(c,(x,y-8,z),(u,y-31,v),1,BRICK)
    c.box(x-2,y-12,z-2,x+2,y-3,z+2,BRICK)
    c.deck(x,y,z,4,4,WHITE)
    c.deck(x,y,z,2,2,GILT)
    xx,zz=x+3*dx,z+3*dz
    c.box(xx-1,y,zz-1,xx+1,y+6,zz+1,BRICK)
    for i in range(4):
        c.deck(xx,y+8+i,zz,2-i//2,2-i//2,WHITE if not i else TILE)
    post(c,xx,y+11,zz,4)
    for s in (-1,1):
        c.box(xx+dz*s,y+2,zz+dx*s,xx+dz*s,y+5,zz+dx*s,GILT)


def ring(c):
    # North is the live firing line. To the south the return arcade floats above
    # the pool and the roof of the chapel, with no accidental descent onto either.
    south = [(348,104,380),(313,104,380),(289,112,412),(266,112,471),
             (306,112,552),(372,116,616),(456,120,650),(579,124,664),
             (699,128,640),(790,132,580),(834,136,496),(834,136,408)]
    north = [(842,136,222),(842,136,288),(784,136,346),(770,136,346),
             (700,136,346),(648,122,294),(588,122,294)]
    gate = [(548,122,294),(505,122,294),(473,104,326),(405,104,326),(351,104,380)]
    for nodes in (south,north,gate):
        inner = [(round(521+(x-521)*.92),y-6,round(447+(z-447)*.92)) for x,y,z in nodes]
        road(c,*inner,half=1,deep=True,foot=96)
        road(c,*nodes,half=4,deep=True,foot=95)
    ribs = [(849,136,266),(805,136,338),(724,136,341),(648,122,288),
            (571,122,287),(510,122,288),(425,104,320),(356,104,365),
            (283,112,410),(259,112,471),(300,112,555),(368,116,622),
            (456,120,657),(579,124,671),(704,128,646),(797,132,583),
            (841,136,496),(841,136,426)]
    for p in ribs:
        flying_buttress(c,*p)
    # Four occupied southern lookouts are landmarks when looking up from the waterworks.
    for x,y,z,kind,v in ((266,112,471,'lookout',2),(306,112,552,'infirmary',0),
                         (456,120,650,'lookout',3),(699,128,640,'infirmary',1)):
        lot(c,x,y,z,kind,v,'nswe')
    for a,b in ((south[0],south[1]),(south[1],south[2])):
        road(c,a,b,half=3)
    c.box(311,104,373,315,111,387,BRICK)
    c.box(310,111,372,316,112,388,WHITE)
    c.box(312,104,379,314,109,381,'air')
    for side in (-1,1):
        c.box(310,104,380+side*4,316,109,380+side*4,WHITE)
        post(c,313,113,380+side*5,4)
    arch(c,313,104,380,False,1,4,3)
    c.gate('h_west_service',['h_service'],(313,104,379,313,109,381))
    c.marker('h_service_switch','chain_winch',318,104,378,flag='h_service',
             title=('南环廊的两道检修闸已打开','Both service gates on the south ring opened'))
    c.waypoint('h_service_walk',320,104,380)
    c.waypoint('h_south_ring',579,124,664)
    cache(c,'infirmary',697,128,638,('honey_bottle',2),('golden_carrot',2))


def prayer(c):
    # A high clerestory and two side aisles. A trefoil runs over the west exit.
    road(c,(770,136,346),(795,136,346),(834,136,385),(834,136,408),half=3,deep=True,foot=100)
    hall(c,770,136,346,12,10,13,doors='ew',style=1,paving=WHITE)
    for z in (340,352):
        for x in (761,766,774,779):
            c.box(x,136,z,x,146,z,WHITE)
            c.set(x,144,z,GILT)
            c.set(x,137,z,GILT)
            c.box(x-1,146,z-1,x+1,148,z+1,WHITE)
        for x in range(765,778,3):
            c.box(x,136,z-1,x,136,z+1,'spruce_stairs[facing=east]')
    c.box(759,136,345,781,136,347,'cyan_carpet')
    for z in (342,350):
        c.box(759,136,z,759,137,z,WHITE)
        c.set(759,138,z,LIGHT)
        c.box(758,140,z,758,145,z,'yellow_stained_glass')
    for x,z in ((758,346),(758,344),(758,348)):
        c.set(x,145 if z==346 else 144,z,GILT)
    c.marker('h09_rest','legacy_rest',770,136,343,target=(770,136,346),yaw=90,
             title=('祈祷室','Prayer Room'))
    c.waypoint('h09',770,136,346)
    c.safe((757,132,335,783,147,357))
    # Four barracks open onto the same bent street. Door frames give the patrol cover.
    for i,(x,z) in enumerate(((743,334),(724,334),(739,358),(711,358))):
        pad(c,x,136,z,9,8)
        road(c,(x,136,z),(x,136,346),half=2,rail=False)
        lot(c,x,136,z,'barracks',i)
    cache(c,'barracks',725,136,336,('bread',3),('arrow',5))
    limits=(707,134,340,756,140,352)
    c.post('h09_chime','alarm_guard','h09_street',(748,136,344),limits,90)
    c.post('h09_watch','pole_guard','h09_street',(738,136,348),limits,-90,(728,136,348))
    # Twin outer stores, a belvedere and the second observation deck exactly 33 blocks from the bow.
    for x,y,z,kind,i in ((688,133,334,'store',0),(626,122,294,'store',1),(585,122,294,'lookout',2)):
        lot(c,x,y,z,kind,i,'nswe')
    road(c,(700,136,346),(648,122,294),(597,122,294),half=4)
    c.waypoint('h09_overlook',585,122,294)


def sword_tower(c):
    # The glassed-in shaft and the solid wheel room floor stay closed from above.
    x,z=834,408
    for y in range(-30,160):
        r = 13 if y<132 else 15
        c.disc(x,y,z,r,WHITE if y%12 in (0,1) else BRICK,inner=r-2)
    for i in range(10):
        angle=i*pi/5
        xx,zz=x+round(13*cos(angle)),z+round(13*sin(angle))
        c.box(xx-1,-26,zz-1,xx+1,160,zz+1,WHITE)
        for y in range(-20,157,15):
            c.box(xx-1,y,zz-1,xx+1,y+1,zz+1,GILT)
    for y in range(134,136):
        c.disc(x,y,z,16,WHITE)
    c.disc(x,135,z,8,'tinted_glass')
    c.disc(x,135,z,3,GILT)
    for dx in (-6,6):
        for dz in (-6,6):
            c.box(x+dx,-27,z+dz,x+dx,157,z+dz,'chain[axis=y]')
            c.set(x+dx,135,z+dz,GILT)
    c.disc(x,-27,z,13,BRICK)
    c.disc(x,-26,z,6,WHITE)
    for i in range(0,27):
        c.disc(x,160+i,z,max(1,16-i*3//5),TILE if i%4 else COPPER)
    post(c,x,187,z,5)
    for yy in (2,37,72,107,139):
        c.box(818,yy,405,824,yy+7,411,'air')
        c.box(820,yy,405,820,yy+7,411,PANE)
    arch(c,x,136,394,True,3,7,3)
    arch(c,x,136,422,True,3,7,3)
    # Wheel straddles the path but stays visible under the glass from the sanctuary.
    c.box(825,135,402,843,135,403,BRICK)
    c.marker('h_sword_lift','legacy_lift',836,136,408,target=(700,-24,480),
             requires=['h_root_lift'],title=('回到巨花侧室','Return to the bloom chamber'))
    c.gate('h_tower_service',['h_service'],(831,136,422,837,143,422))
    c.safe((817,130,390,851,146,427))
    c.waypoint('h_sword_tower',834,136,408)


def battery(c):
    # A nine-wide, straight shot. Back of the winch is also reachable from the high brace.
    road(c,(578,122,294),(539,122,294),half=4,deep=True,foot=97)
    hall(c,545,122,294,6,8,9,doors='nwe',style=2,paving=WHITE)
    for d,s in ((5,-1),(10,1),(15,-1),(20,1)):
        xx,zz=552+d,294+s*3
        c.box(xx-1,122,zz-1,xx,124,zz+1,BRICK)
        c.box(xx-1,124,zz-1,xx,124,zz+1,WHITE)
        c.set(xx,123,zz,GILT)
        c.set(xx,125,zz,SLAB)
    c.set(576,122,296,'lightning_rod[facing=up]')
    for z in (292,296):
        c.box(550,122,z,554,122,z,OAK)
        c.set(552,123,z,'stripped_dark_oak_log[axis=x]')
        c.box(553,122,z,553,122,294,'chain[axis=z]')
        c.set(550,123,z,COPPER)
    c.box(550,122,293,551,122,295,BAND)
    c.box(546,122,297,549,122,297,'stripped_dark_oak_log[axis=x]')
    c.marker('h_ballista_crank','legacy_latch',548,123,297,flag='h_ballista',
             title=('床弩的卡榫已经拆下','The ballista catch has been removed'))
    bounds=(541,120,286,577,127,300)
    c.post('h10_bow','ballista_archer','h10_bridge',(552,122,294),bounds,-90)
    c.post('h10_bell','bell_captain','h10_bridge',(555,122,296),bounds,-90)
    c.waypoint('h10',570,122,294)
    c.waypoint('h10_crank',548,122,296)
    # A second gatehouse and an upper supply store on the inner wall.
    lot(c,510,122,294,'store',0,'ew')
    hall(c,421,104,326,8,8,11,doors='ew',style=2,paving=WHITE)


def high_brace(c):
    # A narrow rising rib from the overlook, a forward spur into the crank room
    # and the closed side of the same defensive wall to the inner gatehouse.
    road(c,(597,122,294),(597,122,285),(569,145,249),(542,145,223),(454,145,223),half=2)
    road(c,(545,145,226),(545,145,253),(545,122,280),(545,122,288),half=1)
    for x in range(463,546,18):
        beam(c,(x,141,223),(x,108,254),1,WHITE)
        beam(c,(x,108,254),(x+3,106,295),2,BRICK)
        c.box(x-1,105,254,x+1,109,256,GILT)
        c.box(x-1,145,219,x+1,151,220,WHITE)
        c.set(x,150,221,LIGHT)
    for x,y,z in ((591,125,277),(579,136,262),(565,145,245)):
        beam(c,(x,y-6,z),(x,100,293),2,BRICK)
    road(c,(454,145,223),(454,145,266),(454,104,316),(454,104,326),half=2)
    lot(c,454,145,223,'armory',3,'es')
    cache(c,'quiver',451,145,225,('arrow',8),('verdigris_tiles',6))
    c.waypoint('h_high_brace',454,145,223)
    c.waypoint('h_high_spur',545,122,283)

def old_quarter(c):
    # The staircase starts in the shadow of the east store. From the bridge only
    # the second storey of the old town is visible.
    road(c,(610,122,294),(610,122,307),(610,104,327),(610,104,333),
         (610,83,357),(596,83,371),half=2)
    for a,b in (((610,118,305),(595,85,327)),((610,102,330),(595,77,357))):
        beam(c,a,b,2,BRICK)
    road(c,(607,83,371),(500,83,371),(479,83,392),(457,83,392),half=3,deep=True,foot=33)
    # Five homes, two apothecaries, scriptorium, pump, bindery, annex and main library.
    # Small covered courts deliberately connect the second doors into a bypass.
    parcels = ((591,358,'pump'),(574,358,'house'),(554,358,'house'),(533,358,'apothecary'),
               (510,358,'scribes'),(591,384,'house'),(569,384,'apothecary'),(547,384,'house'),
               (525,384,'house'),(499,394,'bindery'),(479,369,'archive'))
    road(c,(598,83,348),(501,83,348),(480,83,358),(480,83,391),half=1,skin=ROOT)
    for n,(x,z,kind) in enumerate(parcels):
        road(c,(x,83,z),(x,83,371 if x>505 or z<380 else 392),
             half=2,rail=False,skin=BRICK)
        if z<371:
            road(c,(x,83,z),(x,83,348 if z==358 else 358),half=1,rail=False)
        lot(c,x,83,z,kind,n,'ns' if x>505 else 'nswe')
        if n%2:
            c.box(x-2,86,z-5,x+2,86,z-5,'red_wool')
        for i in (-3,3):
            c.box(x+i,61,z-2,x+i+1,78,z+2,BRICK)
    # Partial collapse and sight-breaks at the two street corners.
    for x,z in ((577,370),(550,373),(531,370),(514,372)):
        c.box(x-1,83,z-1,x+1,85,z+1,BRICK)
        c.box(x-1,86,z-1,x,86,z,SLAB)
        c.set(x+1,85,z,RUST)
    street=(512,81,365,590,88,377)
    c.post('hd_east','wick_snipper','h_lower_street',(584,83,372),street,90,(578,83,372))
    c.post('hd_west','wick_snipper','h_lower_street',(544,83,371),street,-90,(538,83,371))
    cache(c,'dispensary',568,83,386,('honey_bottle',2),('golden_carrot',3))
    archive(c)


def archive(c):
    # 19 × 27 library, 12 high inside. The reading galleries flank a double-height well.
    hall(c,457,83,396,9,13,13,doors='nse',style=2,paving=OAK)
    road(c,(477,83,392),(472,83,396),(466,83,396),half=2)
    for x in (450,453,461,464):
        for z in (386,399):
            c.box(x,83,z,x,87,z+5,'bookshelf')
            c.box(x,88,z,x,88,z+5,'dark_oak_slab')
    for x in (451,463):
        c.box(x-2,89,384,x+2,89,408,ASH+'[axis=z]')
        c.box(x-2,90,384,x+2,90,385,'bookshelf')
        c.box(x-2,90,407,x+2,90,408,'bookshelf')
    c.box(449,89,405,465,89,407,ASH+'[axis=x]')
    c.box(449,89,388,465,89,389,ASH+'[axis=x]')
    for z in (390,401):
        c.box(456,83,z,458,83,z,OAK)
        c.set(457,84,z,'birch_pressure_plate')
        c.set(456,84,z,'lantern')
    for x in (450,464):
        ladder(c,x,406,83,90)
    # The roof trap and its western exit are opened from inside the lower street.
    road(c,(457,104,396),(436,104,375),(436,104,326),half=2)
    pad(c,457,104,396,6,6)
    c.box(454,91,392,460,103,399,BRICK)
    c.box(455,91,393,459,103,398,'air')
    c.box(454,90,397,460,90,404,ASH+'[axis=x]')
    arch(c,457,91,399,True,1,3)
    c.box(457,90,393,457,90,398,OAK)
    c.box(455,91,396,459,94,398,'air')
    c.box(455,103,393,459,103,398,WHITE)
    ladder(c,457,396,91,104)
    c.gate('h_book_door',['h_books'],(456,91,399,458,95,399))
    c.marker('h_book_latch','legacy_latch',454,91,401,flag='h_books',
             title=('书楼检修门已打开','The archive service door opened'))
    cache(c,'archive',451,90,389,('bookshelf',5),('elphael_inlay',4))
    archive_limits=(449,81,384,465,87,404)
    c.post('hd_guard','pole_guard','h_books',(455,83,395),archive_limits,-90)
    c.post('hd_trimmer','wick_snipper','h_books',(459,83,391),archive_limits,0,(459,83,399))
    c.waypoint('h_old_street',557,83,371)
    c.waypoint('h_books',457,83,396)
    c.waypoint('h_books_balcony',454,90,406)
    c.waypoint('h_books_door',456,91,401)
    c.waypoint('h_books_upper',458,104,396)


def inner_wall(c):
    # Last safe room before the waterworks. A jammed wheel and broken southern
    # door frame the root which becomes the new path.
    road(c,(348,104,380),(348,104,413),(382,83,456),(412,83,486),
         (412,83,508),half=3,skin=ROOT)
    hall(c,348,104,380,15,14,14,doors='nswe',style=2,paving=WHITE)
    # The approach from the diagonal lands on the window side of the keep.
    road(c,(387,104,344),(372,104,359),(372,104,380),(362,104,380),half=3)
    c.box(354,104,381,362,107,383,BRICK)
    arch(c,358,104,382,True,1,3)
    for x,z in ((355,375),(360,387),(351,390),(358,390)):
        c.box(x,104,z,x+1,106,z+1,'stripped_spruce_log[axis=z]')
    for n in range(24):
        angle=pi*n/12
        c.set(341+round(5*cos(angle)),110+round(5*sin(angle)),393,BAND if n%2 else COPPER)
    c.box(336,110,393,346,110,393,BAND)
    c.box(341,105,393,341,115,393,BAND)
    beam(c,(335,125,391),(341,111,392),2,ROOT)
    beam(c,(341,111,392),(344,103,400),2,ROOT)
    beam(c,(344,103,400),(351,97,421),1,ASH)
    for x,z in ((343,377),(343,385),(338,378),(338,386)):
        c.set(x,104,z,SLAB)
        c.set(x,105,z,'lantern')
    c.marker('h11_rest','legacy_rest',347,104,378,target=(348,104,380),yaw=0,
             title=('艾布雷菲尔内墙','Elphael Inner Wall'))
    c.waypoint('h11',348,104,380)
    bounds=(353,103,367,362,108,392)
    c.post('h11_watch','pole_guard','h11_store',(356,104,377),bounds,0)
    c.post('h11_patrol','pole_guard','h11_store',(354,104,385),bounds,-90,(360,104,385))
    cache(c,'quartermaster',361,104,369,('bread',3),('arrow',4))
    # A torn outer cornice catches the light where the masonry turns into wood.
    for x,y,z in ((346,104,406),(359,97,426),(380,84,455),(395,83,475)):
        c.box(x-4,y-9,z,x-4,y+3,z,WHITE)
        c.set(x-4,y+4,z,GILT)
        c.set(x-4,y+5,z,LIGHT)


def reservoir(c,x,y,z,r,rz):
    """A lined basin. Only the bottom slabs carry water; the raised rim is sealed."""
    for depth in range(1,9):
        c.disc(x,y-1-depth,z,r+2-depth//3,BRICK if depth>1 else MUD,rz+2-depth//3)
    c.disc(x,y-1,z,r+3,WHITE,rz+3)
    c.disc(x,y-1,z,r+1,MUD,rz+1)
    c.disc(x,y-1,z,r,WATER,rz)
    for index in range(16):
        angle = index*pi/8
        u,v=x+round((r+2)*cos(angle)),z+round((rz+2)*sin(angle))
        if abs(u-x)<5 or abs(v-z)<5:
            continue
        c.box(u,y-18,v,u,y-2,v,COPPER)
        c.set(u,y-1,v,BAND)
        if index%3==0:
            post(c,u,y,v,3)
        else:
            for a in range(1+index%4):
                c.set(u,y+a,v,ROOT)
            c.set(u,y+1+index%4,v,'shroomlight')


def first_pool(c):
    reservoir(c,412,83,522,15,21)
    c.deck(412,83,505,5,5,ROOT)
    c.deck(412,83,539,6,5,BRICK)
    # Folded three-wide stone causeway and two short wading lanes separated by a dry spine.
    for x,z,rx,rz in ((412,509,4,3),(406,512,4,1),(402,517,1,5),(402,522,2,2),
                      (405,522,3,1),(408,526,1,5),(408,532,2,2),(411,535,4,2),
                      (415,520,5,2)):
        c.deck(x,83,z,rx,rz,WHITE if z!=522 else ROOT)
    c.box(414,82,508,419,82,513,MUD)
    c.box(414,82,527,419,82,535,MUD)
    # Both wet strips sit entirely inside the basin. Dry land never ticks rot.
    c.rot((397,82,501,427,83,543))
    for x,z in ((409,507),(403,522),(414,520),(408,532),(409,537)):
        c.set(x,83,z,PETAL)
    for x,z in ((399,516),(421,516),(418,528)):
        c.box(x,83,z,x+1,85,z+1,RUST)
        c.set(x,86,z,ROOT)
    c.post('h12_shore','leaf_stitcher','h12_shore',(412,83,502),(407,81,493,417,86,509),180)
    bounds=(405,81,510,423,87,530)
    c.post('h12_stitch','leaf_stitcher','h12_wade',(416,83,515),bounds,180)
    c.post('h12_bloom','chime_bloom','h12_wade',(419,83,521),bounds,115)
    c.waypoint('h12',402,83,522)
    c.waypoint('h12_exit',412,83,539)
    for x,z in ((392,507),(433,531)):
        road(c,(x,83,z),(x,83,522),(402 if x<410 else 419,83,522),half=1,skin=BRICK)
        lot(c,x,83,z,'cistern',2)
        for side in (-3,3):
            c.box(x+side,52,z,x+side,86,z,COPPER)
    cache(c,'sluice',433,83,534,('honey_bottle',2),('haligtree_root_fragment',2))


def island(c):
    road(c,(412,83,539),(412,83,554),(380,83,554),(345,91,586),(312,91,586),half=2,skin=ROOT)
    reservoir(c,287,91,586,26,22)
    road(c,(315,91,586),(303,91,586),(299,91,582),(295,91,582),half=1,skin=ROOT,rail=False)
    c.disc(287,90,586,9,BRICK)
    c.disc(287,90,586,8,MUD)
    for x,z in ((282,583),(290,588)):
        c.box(x,91,z,x+1,94,z+1,WHITE)
        c.box(x,95,z,x+1,95,z+1,SLAB)
    for i in range(17):
        x,z=287+round(8*cos(i*2*pi/17)),586+round(8*sin(i*2*pi/17))
        if x>292 and z<586:
            continue
        c.box(x,91,z,x,91+i%3,z,'mangrove_roots')
        c.set(x,92+i%3,z,'red_mushroom_block')
        c.set(x,90,z,GILT)
    c.rot((261,90,564,313,91,608))
    c.post('he_claw','hollow_claw','h_second_pool',(287,91,586),(280,90,579,294,95,593),-90)
    cache(c,'husk',282,91,589,('elphael_inlay',6),('haligtree_root_fragment',3))
    c.waypoint('h_island',287,91,586)

def drainage(c):
    # A copper trunk feeds the two drain houses. It crosses below the player,
    # vanishes into the wall and emerges over the southern outfall.
    road(c,(412,83,554),(454,83,554),(493,83,577),(493,83,585),(493,66,602),(531,66,636),
         (610,66,636),half=3,skin=BRICK)
    for x,z in ((451,554),(493,576)):
        lot(c,x,83,z,'pump',0,'nswe')
    for a,b in (((433,78,531),(460,78,554)),((460,78,554),(493,78,577)),
                ((493,78,577),(500,60,598)),((500,60,598),(537,60,636)),
                ((537,60,636),(537,72,645)),((537,72,645),(630,72,645))):
        beam(c,a,b,1,COPPER)
    # Vent slots along the channel look onto the upper service arcade.
    for x in range(531,633):
        c.box(x,62,629,x,64,643,BRICK)
        c.box(x,65,629,x,65,643,WHITE)
        c.box(x,65,638,x,65,640,WATER)
        for z in (629,643):
            c.box(x,66,z,x,68,z,BRICK)
            c.set(x,69,z,SLAB)
        if (x-531)%9==0:
            for z in (629,643):
                c.box(x,69,z,x,73,z,WHITE)
                c.set(x,71,z,GILT)
                c.set(x,70,z+sign(636-z),LIGHT)
            c.box(x,73,629,x,74,643,BRICK)
        else:
            c.box(x,74,629,x,74,633,TILE)
            c.box(x,74,639,x,74,643,TILE)
        if x%5==0:
            c.set(x,65,635,BAND)
    # Dry crossing bars over the drain prevent water spreading out of its tray.
    for x in (531,552,577,598,608,632):
        c.box(x,65,638,x,65,640,COPPER)
    lot(c,568,66,636,'shelter',3,'ew')
    c.marker('h13_rest','legacy_rest',567,66,633,target=(568,66,636),yaw=-90,
             title=('排水通道','Drainage Channel'))
    c.safe((560,64,629,576,72,643))
    c.waypoint('h13',568,66,636)
    c.post('h13_stitch','leaf_stitcher','h_outfall',(593,66,634),(582,64,631,610,70,641),-90,(598,66,634))
    cache(c,'outfall',623,66,632,('glow_berries',5),('verdigris_tiles',8))


def crossing(c):
    # Flooded roots meet the wall at right angles. A ledge three blocks below
    # each exposed rib catches a slip without opening a drop to the old shrine.
    road(c,(630,66,636),(650,66,636),(684,52,608),(684,52,552),half=2,skin=ROOT,rail=False)
    road(c,(684,52,552),(710,52,552),(726,52,568),half=2,rail=False)
    road(c,(726,52,568),(750,52,568),(750,52,540),half=2,skin=ROOT,rail=False)
    for a,b in (((684,49,606),(684,49,556)),((688,49,552),(710,49,552)),
                ((728,49,568),(746,49,568)),((750,49,565),(750,49,542))):
        along_x=a[0]!=b[0]
        for side in (-5,5):
            dx,dz=(0,side) if along_x else (side,0)
            for x,y,z in line(a,b):
                c.deck(x+dx,y,z,2*int(not along_x),2*int(along_x),ASH)
            x,y,z=a
            xx,zz=x+dx,z+dz
            c.box(xx,49,zz,xx,50,zz,WHITE)
            c.set(xx,51,zz,SLAB)
            # Small rising steps at the far end of the catch deck.
            u,v=b[0]+dx,b[2]+dz
            for n in range(3):
                c.set(u-sign(dx)*n,49+n,v-sign(dz)*n,ASH)
    beam(c,(667,38,547),(690,44,552),3,BRICK)
    beam(c,(690,44,552),(720,45,563),2,WHITE)
    for x,z in ((684,598),(684,572),(710,552),(746,568)):
        beam(c,(x-2,35,z+2),(x,49,z),1,ROOT)
    pad(c,684,52,552,5,5)
    c.box(681,52,553,682,54,554,WHITE)
    c.set(682,55,554,LIGHT)
    c.post('h14_bloom','chime_bloom','h_crossing',(686,52,550),(680,51,547,689,55,556),38)
    c.waypoint('h14',684,52,552)
    # A glass-roofed greenhouse is visible before the broken nave roof.
    lot(c,720,52,568,'greenhouse',0,'ew')
    c.box(716,59,565,724,59,571,'green_stained_glass')
    cache(c,'propagation',722,52,566,('white_tulip',4),('bone_meal',8))


def chapel(c):
    hall(c,750,46,520,16,20,15,doors='nwe',style=2,paving=WHITE)
    # Nave and side aisles, high windows, pews, paired veils and a white apse.
    for z in (505,512,519,526,533):
        for x in (741,759):
            c.box(x-1,46,z-1,x+1,60,z+1,WHITE)
            c.box(x-1,47,z-1,x+1,47,z+1,GILT)
            c.box(x-1,57,z-1,x+1,57,z+1,GILT)
            c.box(x-2,59,z-2,x+2,60,z+2,BRICK)
        c.box(742,59,z,758,59,z,ASH+'[axis=x]')
        for x in (744,756):
            c.box(x,55,z,x,58,z,'chain[axis=y]')
            c.set(x,54,z,'lantern[hanging=true]')
        for x in (734,766):
            c.box(x,49,z-1,x,56,z+1,'yellow_stained_glass')
            c.box(x,51,z,x,54,z,'red_stained_glass')
    for z in (514,518,522,526,530):
        for side in (-1,1):
            c.box(750+side*3,46,z,750+side*6,46,z,'dark_oak_stairs[facing=south]')
            c.set(750+side*5,46,z+1,'white_carpet')
    c.box(749,46,503,751,46,535,'red_carpet')
    for x in (746,747,753,754):
        c.box(x,53,506,x,59,506,'white_wool')
        c.set(x,52+(x%2),506,GILT)
    c.deck(750,47,507,4,1,GILT)
    c.box(748,47,507,752,47,507,WHITE)
    c.set(750,48,507,LIGHT)
    c.box(742,51,509,744,51,538,ASH+'[axis=z]')
    c.box(756,51,509,758,51,538,ASH+'[axis=z]')
    c.box(749,51,509,751,51,543,ASH+'[axis=z]')
    for z in (509,523,537):
        c.box(738,51,z-1,762,51,z+1,ASH+'[axis=x]')
        c.box(738,52,z-1,762,55,z+1,'air')
        c.set(750,51,z,GILT)
    # Breach high in the southern wall. A ladder beside the opening leads
    # straight to the side aisle; the intact truss reaches the far transept.
    arch(c,750,52,540,True,2,5,2)
    c.box(747,51,538,753,51,544,ROOT)
    ladder(c,745,537,46,52)
    ladder(c,756,509,46,52)
    cache(c,'clerestory',757,52,523,('elphael_marble',10),('elphael_inlay',3))
    c.post('h15_high','leaf_stitcher','h_truss',(744,52,523),(741,51,519,757,56,526),-90)
    limits=(739,45,509,761,49,532)
    c.post('h15_pew','leaf_stitcher','h_nave',(749,46,519),limits,0,(749,46,525))
    c.post('h15_flowers','leaf_stitcher','h_nave',(756,46,516),limits,90)
    c.waypoint('h15_beam',750,52,537)
    c.waypoint('h15',750,46,524)
    # A short stair around the apse connects the lower aisle with the old root gate.
    road(c,(750,46,500),(750,46,499),(750,28,481),(750,28,479),
         (667,28,479),(667,28,476),half=2,skin=ROOT)
    c.box(665,28,476,669,31,476,'air')
    c.box(665,27,476,669,27,476,WHITE)

    c.safe((660,25,473,753,33,482))
    c.waypoint('h_root_gate',667,28,476)


def old_root(c, a, control, b, radius):
    """Tapered roots grow out of the bole and wrap under the stone pier footings."""
    length = max(abs(p-q) for p,q in zip(a,b))
    for i in range(0,length+1,2):
        t = i/length
        x,y,z = (round(u*(1-t)**2 + 2*v*t*(1-t) + w*t*t)
                 for u,v,w in zip(a,control,b))
        sway = sin(pi*t)*sin(5*pi*t + b[0]%7)
        x += round(sway*6)
        z += round(sway*4)
        y += round(sin(pi*t)*cos(3*pi*t)*5)
        r = max(2,round(radius*(1-.65*t)))
        # A chamfered section keeps the outer profile angular without flat box ends.
        k = r*2//3
        c.box(x-r,y-k,z-k,x+r,y+k,z+k,ROOT)
        c.box(x-k,y-r,z-k,x+k,y+r,z+k,ASH)
        c.box(x-k,y-k,z-r,x+k,y+k,z+r,ROOT)
        if (i//4)%9 != 2:
            c.set(x-k,y+r,z, 'stripped_birch_log')
        if i%22==4:
            c.box(x,y-r-7,z,x,y-r,z,ASH)
            c.set(x,y-r-8,z,'shroomlight')


def vaults(c):
    # Load-bearing terraces are recessed from the road above. Apertures between
    # the tall piers frame the pool, rather than sealing the service ring solid.
    outline = [(842,136,228),(842,136,288),(784,136,346),(700,136,346),
               (648,122,294),(548,122,294),(505,122,294),(473,104,326),
               (405,104,326),(351,104,380),(313,104,380),(289,112,412),
               (266,112,471),(306,112,552),(372,116,616),(456,120,650),
               (579,124,664),(699,128,640),(790,132,580),(834,136,496),
               (834,136,408)]
    for n,(a,b) in enumerate(zip(outline,outline[1:])):
        span = list(line(a,b))
        step = max(12,round(len(span)/ceil(len(span)/30)))
        sx,sz = ((0,1) if abs(a[0]-b[0])>=abs(a[2]-b[2]) else (1,0))
        for i,(x,y,z) in enumerate(span):
            high = min(y-7,97)
            gap = min(i%step,step-i%step)
            # The undercroft is interrupted by a high, open watercourse.
            if 505<=x<=622 and z>605:
                low = 83
            elif 389<=x<=489 and z<385:
                low = 90
            else:
                low = 46 if gap<3 else 87-min(18,(step//2-gap)**2//5)
            c.box(x-3*sx,low,z-3*sz,x+3*sx,high,z+3*sz,BRICK)
            c.box(x-4*sx,high-2,z-4*sz,x+4*sx,high-1,z+4*sz,WHITE)
            if low>46:
                c.box(x-3*sx,low,z-3*sz,x+3*sx,low+1,z+3*sz,WHITE)
            if gap == 0:
                c.box(x-4,low,z-4,x+4,high,z+4,BRICK)
                if low == 46:
                    c.box(x-5,44,z-5,x+5,48,z+5,WHITE)
                    c.box(x-4,-11,z-4,x+4,43,z+4,ROOT)
                    for side in (-1,1):
                        c.box(x+5*sx*side,49,z+5*sz*side,x+5*sx*side,91,z+5*sz*side,WHITE)
                        c.set(x+5*sx*side,73,z+5*sz*side,GILT)
            if gap == step//2:
                for side in (-1,1):
                    c.set(x+3*sx*side,low+1,z+3*sz*side,LIGHT)
    # Buttresses in the lower levels follow roots. Main, optional and return
    # routes never depend on a jump from one of these ornamental branches.
    for x,y,z in ((282,-17,417),(278,-13,475),(307,7,556),(370,-18,618),
                  (474,14,651),(561,40,659),(701,10,638),(789,11,580),
                  (835,-16,493),(824,20,369),(708,12,344),(620,19,295),
                  (532,25,293),(425,17,329),(337,9,379)):
        dx,dz=x-521,z-447
        # Keep the buried eastern temple free even where the footings reach it.
        high = 90 if x>705 else 25
        bend = .33 if (x+z)%3 else -.28
        u,v = 521+dx//2+round(dz*bend),447+dz//2-round(dx*bend)
        if x>705:
            u=max(u,681)
        old_root(c,(521,high+3,447),(u,high+21,v),(x,y,z),10)
    for x,y,z in ((412,76,522),(287,82,586),(493,54,603),(630,54,631),
                  (684,43,549),(750,38,520),(740,119,342),(545,110,292)):
        old_root(c,(521,24,447),((x+521)//2,24,(z+447)//2),(x,y,z),7)
    for x,y,z in ((765,126,346),(549,112,294),(453,72,400),(344,93,379),
                  (747,37,527),(289,82,586),(415,74,526),(685,42,553)):
        # Descending fan of stone courses, chained to a timber skirt.
        for k in range(6):
            c.disc(x,y+k,z,6+k,BRICK if k%3 else WHITE)
        for side in (-1,1):
            c.box(x+side*5,y-18,z,x+side*5,y,z,ASH)
            c.set(x+side*5,y-19,z,LIGHT)


def bloom(c,x,y,z,scale,phase):
    """A hanging pollard, with smaller flowering sprays following the branch direction."""
    c.disc(x,y-1,z,3,MUD)
    c.disc(x,y-1,z,2,'moss_block')
    c.box(x,y,z,x,y+scale,z,ASH)
    for j in range(5):
        a=2*pi*j/5+phase
        xx,zz=x+round((scale-2)*cos(a)),z+round((scale-2)*sin(a))
        yy=y+scale+j%3
        beam(c,(x,y+scale-3,z),(xx,yy,zz),0,ROOT)
        c.disc(xx,yy,zz,2,'azalea_leaves[persistent=true]')
        c.disc(xx,yy+1,zz,3,'flowering_azalea_leaves[persistent=true]',2)
        c.disc(xx,yy+2,zz,2,'birch_leaves[persistent=true]')
        c.set(xx,yy-1,zz,LIGHT if j%2 else 'shroomlight')
        for i in range(1,j+2):
            c.set(xx+1,yy-i,zz+1,'flowering_azalea_leaves[persistent=true]')
    for xx,zz in ((x-1,z),(x,z+1),(x+1,z),(x,z-1)):
        c.set(xx,y,zz,PETAL)


def cloth(c,x,y,z,color,along_x=False):
    """Carved lintel and hanging forked pennants, inset from both walkable edges."""
    dx,dz=(1,0) if along_x else (0,1)
    c.box(x-5*dx,y+6,z-5*dz,x+5*dx,y+6,z+5*dz,ASH+'[axis='+('x' if dx else 'z')+']')
    for s in (-1,1):
        xx,zz=x+s*5*dx,z+s*5*dz
        c.box(xx,y-2,zz,xx,y+5,zz,WHITE)
        c.set(xx,y+3,zz,GILT)
        c.set(xx,y+7,zz,CAP)
        for i in (3,4):
            xx,zz=x+s*i*dx,z+s*i*dz
            c.box(xx,y+6-i,zz,xx,y+5,zz,color)
            c.set(xx,y+7-i,zz,'yellow_wool')
    c.set(x,y+6,z,GILT)
    c.set(x,y+5,z,'lantern[hanging=true]')


def landmarks(c):
    # The three approaches share a gold crest. Blue trims lead uphill, rust red
    # leads to the book stacks. Pale streamers return to the great trunk.
    cloth(c,598,122,282,'light_blue_wool',True)
    cloth(c,610,122,302,'red_wool',True)
    cloth(c,577,122,294,'white_wool')
    cloth(c,449,104,326,'white_wool')
    cloth(c,590,83,371,'red_wool')
    cloth(c,620,66,636,'cyan_wool')
    for x,y,z in ((814,136,316),(764,136,361),(721,136,360),(633,122,281),
                  (335,104,366),(375,116,627),(787,132,590),(557,66,650),
                  (406,83,495),(342,91,597),(735,46,540),(775,46,503)):
        # The garden grows on a corbel hung from the face of the wall.
        c.disc(x,y-2,z,5,BRICK)
        c.disc(x,y-3,z,4,BRICK)
        c.disc(x,y-4,z,3,WHITE)
        c.disc(x,y-5,z,2,BRICK)
        c.disc(x,y-1,z,5,WHITE)
        bloom(c,x,y,z,6+(x+z)%3,(x+2*z)%6)
    for x,y,z in ((770,136,346),(348,104,380),(545,122,294),(568,66,636)):
        for i in range(3):
            tx=x+round(3*cos(2*pi*i/3))
            tz=z+round(3*sin(2*pi*i/3))
            c.disc(tx,y-1,tz,2,GILT,inner=1)
            c.set(tx,y-1,tz,WHITE)
        c.set(x,y-1,z,LIGHT)
    # Festoons and a string of wet manuscripts across the little alley.
    for x in (570,554,528,511):
        for z in range(364,379):
            y=88+abs(z-371)//3
            c.set(x,y,z,'chain[axis=z]')
            if z%3==1:
                c.set(x,y-1,z,'white_wool' if z%2 else 'red_wool')
        c.set(x,87,371,'lantern[hanging=true]')


def build(c):
    rootstock(c)
    vaults(c)
    ring(c)
    prayer(c)
    sword_tower(c)
    high_brace(c)
    battery(c)
    old_quarter(c)
    inner_wall(c)
    first_pool(c)
    island(c)
    drainage(c)
    crossing(c)
    chapel(c)
    landmarks(c)
