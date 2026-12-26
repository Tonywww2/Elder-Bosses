"""Belurat's arcades, stone terraces, street furniture and inhabited lots."""
from city import line

B = 'belurat_bricks'
S = 'belurat_sandstone'
T = 'belurat_tiles'
R = 'belurat_roof'
E = 'belurat_cornice'
F = 'belurat_rosette'
P = 'belurat_brick_slab'
H = 'belurat_roof_slab'
W = 'stripped_spruce_log'
D = 'dark_oak_planks'
L = 'spruce_planks'
G = 'yellow_terracotta'
BLUE = 'blue_wool'
SKY = 'light_blue_terracotta'
FROST = 'white_wool'
M = 'divine_foundation'
A = 'air'
DIR = {(1, 0): 'east', (-1, 0): 'west', (0, 1): 'south', (0, -1): 'north'}


def frame(c, x1, y1, z1, x2, y2, z2, skin):
    c.box(x1, y1, z1, x2, y2, z1, skin)
    c.box(x1, y1, z2, x2, y2, z2, skin)
    c.box(x1, y1, z1, x1, y2, z2, skin)
    c.box(x2, y1, z1, x2, y2, z2, skin)


def terrace(c, x1, z1, x2, z2, y, paving=S, floor=-8):
    """Two-block vault deck above a stepped, pier-supported retaining wall."""
    c.box(x1, y-2, z1, x2, y-1, z2, B)
    c.box(x1, y-1, z1, x2, y-1, z2, paving)
    frame(c, x1, y-3, z1, x2, y-3, z2, E)
    for k in range(0, y-3-floor, 8):
        d = min(k//8, 5, (x2-x1)//4, (z2-z1)//4)
        lo, hi = max(floor, y-11-k), y-4-k
        frame(c, x1+d, lo, z1+d, x2-d, hi, z2-d, M if k >= 24 else B)
        frame(c, x1+d, lo, z1+d, x2-d, lo, z2-d, 'weathered_divine_stone')
    for x in range(x1+3, x2-1, 11):
        for z in (z1+1, z2-1):
            c.box(x-1, floor, z-1, x+1, y-4, z+1, M)
            c.box(x-1, y-6, z-1, x+1, y-4, z+1, S)
    for z in range(z1+4, z2-2, 11):
        for x in (x1+1, x2-1):
            c.box(x-1, floor, z-1, x+1, y-4, z+1, M)
            c.box(x-1, y-6, z-1, x+1, y-4, z+1, S)
    # Close the underside where the city overhangs the void.
    c.box(x1+d, floor, z1+d, x2-d, floor, z2-d, M)


def street(c, start, end, y, half=3, material=T, rails=False):
    x, z = start
    u, v = end
    assert x == u or z == v
    dx, dz = int(x == u), int(z == v)
    c.box(x-dx*half, y-1, z-dz*half, u-dx*half, y-1, v-dz*half, B)
    c.box(x+dx*half, y-1, z+dz*half, u+dx*half, y-1, v+dz*half, B)
    c.box(min(x,u)-dx*(half-1), y-1, min(z,v)-dz*(half-1),
          max(x,u)+dx*(half-1), y-1, max(z,v)+dz*(half-1), material)
    if rails:
        for k in (-half, half):
            c.box(x+dx*k, y, z+dz*k, u+dx*k, y, v+dz*k, P)
    for i, (ix, _, iz) in enumerate(line((x,y,z),(u,y,v))):
        if i % 12 == 4:
            c.set(ix, y-1, iz, F)
            if rails:
                c.set(ix+dx*half, y, iz+dz*half, B)
                c.set(ix-dx*half, y, iz-dz*half, B)
        if rails and i % 24 == 4:
            c.set(ix+dx*half, y+1, iz+dz*half, 'lantern')
            c.set(ix-dx*half, y+1, iz-dz*half, 'lantern')


def stairs(c, x, y, z, dx, dz, steps, half=3, rail=True):
    """First riser at (x,y,z), ascending towards (dx,dz)."""
    for k in range(steps):
        u, v, h = x+k*dx, z+k*dz, y+k
        c.box(u-dz*half, h-2, v-dx*half, u+dz*half, h-1, v+dx*half, B)
        c.box(u-dz*half, h+1, v-dx*half, u+dz*half, h+4, v+dx*half, A)
        c.box(u-dz*half, h, v-dx*half, u+dz*half, h, v+dx*half,
              f'belurat_brick_stairs[facing={DIR[dx,dz]}]')
        if rail:
            for s in (-half-1, half+1):
                tx, tz = u+dz*s, v+dx*s
                c.box(tx, h-1, tz, tx, h, tz, S)
                c.set(tx, h+1, tz, P if k % 8 else F)
                if k % 8 == 0:
                    c.set(tx, h+2, tz, 'lantern')


def bridge(c, start, end, y, half=4, floor=-7, span=14):
    """A vaulted run, supported only at the ends and each spring point."""
    x, z = start
    u, v = end
    dx, dz = int(x == u), int(z == v)
    path = list(line((x,y,z),(u,y,v)))
    stops = list(range(0, len(path)-1, span))
    if stops and len(path)-1-stops[-1] < span//2:
        stops.pop()
    stops.append(len(path)-1)
    for i, (px, _, pz) in enumerate(path):
        d = min(abs(i-j) for j in stops)
        h = (5, 4, 2, 1)[min(d,3)]
        c.box(px-dx*half, y-2-h, pz-dz*half, px+dx*half, y-2, pz+dz*half, B)
        c.box(px-dx*half, y-2, pz-dz*half, px+dx*half, y-2, pz+dz*half, E)
        if not d:
            c.box(px-2, floor, pz-2, px+2, y-6, pz+2, M)
            c.box(px-3, y-9, pz-3, px+3, y-7, pz+3, B)
            for offset in (-3, 3):
                c.set(px+dx*offset, y-8, pz+dz*offset, F)
    street(c, start, end, y, half, rails=True)


def arch(c, x, y, z, radius=4, height=7, axis='x', depth=2, stone=B):
    """A true stepped opening. Axis is the width of the arch."""
    def band(i, lo, hi, b):
        if axis == 'x':
            c.box(x+i, lo, z, x+i, hi, z+depth-1, b)
        else:
            c.box(x, lo, z+i, x+depth-1, hi, z+i, b)
    for i in range(-radius-2, radius+3):
        d = radius-abs(i)
        opening = height-max(0, 2-d)
        if d < 0:
            band(i, y, y+height, stone)
            band(i, y+1, y+1, S)
            band(i, y+height-3, y+height-3, E)
        else:
            band(i, y, y+opening-1, A)
            band(i, y+opening, y+height, stone)
            band(i, y+opening, y+opening, F if not i else S)
        band(i, y+height+1, y+height+1, E)
        if i % 3 == 0:
            band(i, y+height+2, y+height+2, P)


def lamp(c, x, y, z, tall=2):
    c.box(x, y, z, x, y+tall-1, z, B)
    c.set(x, y+tall-1, z, E)
    c.set(x, y+tall, z, 'lantern')


def awning(c, x, y, z, r=2, tint=BLUE, wares='hay_block'):
    for i in (-r, r):
        for j in (-1, 1):
            c.box(x+i, y, z+j, x+i, y+2, z+j, W)
    for i in range(-r, r+1):
        color = tint if i % 3 else FROST
        c.box(x+i, y+3, z-2, x+i, y+3, z+2, color)
        if i % 2:
            c.set(x+i, y+2, z+2, color)
    c.box(x-r+1, y, z+1, x+r-1, y, z+1, L)
    c.set(x-r+1, y+1, z+1, wares)
    c.set(x, y+2, z, 'lantern[hanging=true]')


def tree(c, x, y, z, height=5):
    leaves = 'azalea_leaves[persistent=true]'
    c.disc(x, y, z, 2, S)
    c.disc(x, y, z, 1, 'rooted_dirt')
    for h, size in ((-1,2),(0,3),(1,2),(2,1)):
        c.disc(x, y+height+h, z, size, leaves)
    c.box(x, y+1, z, x, y+height, z, 'oak_log')
    c.box(x-2, y+height, z, x-1, y+height, z, 'oak_log[axis=x]')
    c.set(x+2, y+height, z, 'flowering_azalea_leaves[persistent=true]')


def house(c, x, y, z, role, r=6, d=6, floors=2, door='s', style=0):
    """Inhabitable lots. The door faces the street. A stair and independent rear exit
    keep the upper floor and inner lane traversable. r,d are exterior half-extents.
    """
    assert r >= 4 and d >= 5
    def pos(i, j):
        dx, dz = {'s':(i,j), 'n':(-i,-j), 'w':(-j,i), 'e':(j,-i)}[door]
        return x+dx, z+dz

    def box(i, h, j, i2, h2, j2, block):
        u, v = pos(i, j)
        u2, v2 = pos(i2, j2)
        c.box(u, y+h, v, u2, y+h2, v2, block)

    def put(i, h, j, b):
        box(i, h, j, i, h, j, b)

    height = 5*floors
    box(-r,-1,-d,r,-1,d,T)
    for n in range(floors):
        h = 5*n
        skin = (B, S, 'terracotta', S, 'smooth_sandstone', B)[(style+n) % 6]
        box(-r,h,-d,r,h+4,d,skin)
        box(1-r,h,1-d,r-1,h+3,d-1,A)
        box(1-r,h+4,1-d,r-1,h+4,d-1,L)
        for i in (-r, r):
            for j in (-d, d):
                box(i,h,j,i,h+3,j,W if style % 2 else S)
            for j in (-d+3, d-3):
                box(i,h+1,j-1,i,h+2,j+1,A)
                if style % 2:
                    box(i,h+1,j,i,h+2,j,W)
            box(i,h+4,-d,i,h+4,d,E)
        for j in (-d, d):
            for i in (-r+2, r-2):
                box(i,h+1,j,i,h+2,j,A)
                put(i,h+3,j,W)
            if n:
                box(-1,h+1,j,1,h+2,j,A)
                box(-2,h,j+(1 if j>0 else -1),2,h,j+(1 if j>0 else -1),P)
                put(0,h+3,j,F)
            else:
                box(-1,h,j,1,h+2,j,A)
                put(0,h+3,j,F)
            box(-r,h+4,j,r,h+4,j,E if not n else D)
        put(0,h+3,0,'lantern[hanging=true]')
        # The landing is two blocks beyond the last tread.
        if n < floors-1:
            dx, dz = pos(0,-1)
            step = 'spruce_stairs[facing=' + DIR[dx-x,dz-z] + ']'
            box(1-r,h+4,-2,2-r,h+4,1,A)
            for k in range(5):
                box(1-r,h+k,2-k,2-r,h+k,2-k,step)
            box(1-r,h,-3,2-r,h+1,-3,D)
        if n:
            box(r-2,h,-d+2,r-1,h,d-3,L)
            put(r-1,h+1,0,'lantern')
            box(-1,h,-d+1,1,h,-d+2,'light_gray_wool')
        else:
            fixtures = {
                'grain': ('hay_block','composter'), 'kitchen': ('bricks','bricks'),
                'pottery': ('terracotta','orange_terracotta'), 'bath': ('smooth_sandstone','water_cauldron[level=3]'),
                'library': ('bookshelf','bookshelf'), 'watch': ('spruce_planks','target'),
                'dye': ('blue_wool','water_cauldron[level=3]'), 'wash': ('white_wool','cauldron'),
                'incense': ('cut_sandstone','candle[candles=3,lit=true]'),
                'stable': ('hay_block','hay_block'), 'mask': ('yellow_terracotta','carved_pumpkin'),
                'drum': ('dark_oak_log','brown_wool'), 'pump': ('cut_copper','chain'),
                'store': ('spruce_planks','dark_oak_wood'), 'inn': ('spruce_planks','cake'),
                'scale': ('spruce_planks','light_weighted_pressure_plate'),
                'home': ('spruce_planks','lantern'),
            }
            base, stock = fixtures[role]
            box(r-2,0,2-d,r-1,0,d-2,base)
            for j in range(2-d, d-1, 3):
                put(r-1,1,j,stock)
            if role in ('kitchen', 'pottery'):
                box(r,0,-d+1,r,height+3,-d+1,'bricks')
            if role == 'scale':
                for i in (-1,1):
                    box(i,2,0,i,3,0,'chain')
                    put(i,1,0,'raw_gold_block')
            if role in ('wash','dye'):
                box(-1,2,2,1,2,2,SKY)
            if role == 'bath':
                box(-1,-1,-2,1,-1,1,'prismarine_bricks')
                # A solid basin keeps water local even over hollow arcades.
                box(0,0,-1,0,0,0,'water_cauldron[level=3]')
    # Alternating parapets, shallow tile roofs and projecting store fronts.
    if style % 3 == 0:
        box(-r-1,height,-d-1,r+1,height,d+1,P)
        box(1-r,height,1-d,r-1,height,d-1,A)
        for i in (-r,r):
            for j in (-d,d):
                put(i,height,j,F)
    else:
        for k in range(3):
            pad = 1-k*2
            box(-r-pad,height+k,-d-pad,r+pad,height+k,d+pad,R)
        box(-r+2,height+3,0,r-2,height+3,0,R)
    if style % 2 or role in ('pottery','grain','dye','mask'):
        for i in range(2-r, r-1):
            mat = FROST if i%3 == 0 else (BLUE if role in ('dye','wash') else (SKY,G,'brown_wool')[style%3])
            box(i,3,d+1,i,3,d+2,mat)
        for i in (2-r,r-2):
            box(i,0,d+2,i,2,d+2,W)
        put(0,2,d+1,'lantern[hanging=true]')
    else:
        for i in (-2,2):
            box(i,0,d+1,i,3,d+1,S)
            put(i,3,d+1,E)
        box(-1,3,d+1,1,3,d+1,P)
