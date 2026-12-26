"""Wood grain, branching limbs, catenary bridges and the tree-town workshop kit."""
from math import cos, sin, pi, sqrt
from city import line

BARK = 'haligtree_root'
PALE = 'haligtree_ashwood'
OAK = 'dark_oak_planks'
DECK = 'spruce_planks'
TRIM = 'elphael_bricks'
STONE = 'elphael_marble'
PETAL = 'elphael_inlay'
SLAB = 'elphael_marble_slab'
ROOF = 'verdigris_tiles'
COPPER = 'waxed_cut_copper'
LEAF = 'oak_leaves[persistent=true]'
LEAF2 = 'azalea_leaves[persistent=true]'
BLOOM = 'flowering_azalea_leaves[persistent=true]'
WHITE = 'haligtree_white_petals'
AIR = 'air'
SIDES = (-1, 1)


def beam(c, a, b, material='stripped_spruce_log'):
    dx, dy, dz = (abs(h-k) for h, k in zip(a, b))
    axis = 'x' if dx > max(dy, dz) else 'z' if dz > dy else 'y'
    for x, y, z in line(a, b):
        c.set(x, y, z, f'{material}[axis={axis}]')


def ring(c, x, y, z, w, d, block):
    for sign in SIDES:
        c.box(x-w, y, z+sign*d, x+w, y, z+sign*d, block)
        c.box(x+sign*w, y, z-d, x+sign*w, y, z+d, block)


def limb(c, *points, wood=BARK):
    """Solid tapered bough. Cross-sections follow the principal axis of each span."""
    for (x, y, z, r), (u, h, v, end) in zip(points, points[1:]):
        delta = [abs(u-x), abs(h-y), abs(v-z)]
        n = max(delta)
        axis = delta.index(n)
        material = f'{wood}[axis={"xyz"[axis]}]'
        for i, (a, b, d) in enumerate(line((x,y,z), (u,h,v))):
            radius = round(r + (end-r)*i/n)
            if axis == 1:
                c.disc(a,b,d,radius,material)
            else:
                for k in range(-radius, radius+1):
                    w = int(sqrt(radius*radius-k*k))
                    if axis == 0:
                        c.box(a,b+k,d-w,a,b+k,d+w,material)
                    else:
                        c.box(a-w,b+k,d,a+w,b+k,d,material)


def crown(c, x,y,z,r):
    """Flattened leaf umbrellas on forked branch tips, with trailing tendrils."""
    for j, (dx, dz, dy, size) in enumerate(((0,0,1,r), (-r,2,0,r*3//4),
                                             (r//2,r*3//4,-2,r*2//3), (r,-r//3,0,r*3//4))):
        cx, cz = x+dx, z+dz
        limb(c, (x,y-5,z,2), (cx,y+dy,cz,1))
        for k, shrink in ((-2,5), (-1,2), (0,0), (1,1), (2,3), (3,6)):
            if size <= shrink:
                continue
            c.disc(cx+k//2, y+dy+k, cz, size-shrink, LEAF if k<1 else LEAF2, size-shrink)
        for i in range(7):
            angle = (i*2+j)*pi/7
            a = cx+round(cos(angle)*(size-1))
            b = cz+round(sin(angle)*(size-1))
            c.disc(a,y+dy,b,2,BLOOM if (j+i)%5==0 else LEAF)
            c.box(a,y+dy-1,b,a,y+dy-2-(i+j)%5,b,LEAF)


def trunk(c):
    # Ribs start above the joint with the lower city. Keep the ring rampart
    # visible between the first two major forks, particularly from H06.
    axis = [(521,195,447,51),(512,253,404,47),(482,314,315,43),
            (450,363,233,37),(437,420,185,28),(401,475,153,14)]
    for (x,y,z,r), (u,h,v,r2) in zip(axis, axis[1:]):
        for k in range(y,h):
            t = (k-y)/(h-y)
            cx,cz = round(x+(u-x)*t),round(z+(v-z)*t)
            radius = round(r+(r2-r)*t)
            c.disc(cx,k,cz,radius,BARK)
            for i in range(13):
                a = 2*pi*i/13 + .19*sin(k/67) + k*.002
                rib = min(k-195, max(2,round(.135*radius+1.5*sin(k/23+i))))
                if rib:
                    c.disc(cx+round(radius*cos(a)),k,cz+round(radius*sin(a)),
                           rib,'spruce_wood' if i%4==1 else BARK)
    # Support the outermost high branch from below. Secondary limbs reach
    # each separate island without carrying a solid wall across the vista.
    forks = [
        [(473,307,324,29),(359,345,282,24),(239,368,215,20),(179,404,169,17),(100,443,184,10)],
        [(206,383,192,15),(205,395,251,11),(193,447,258,7),(180,468,248,4)],
        [(251,369,222,14),(272,387,150,14),(247,446,120,9),(209,470,105,4)],
        [(270,379,183,12),(266,413,183,10),(296,448,213,7),(331,471,204,4)],
        [(464,324,287,24),(413,326,174,23),(361,332,98,19),(340,332,43,11),(300,404,35,4)],
        [(442,353,225,17),(419,382,142,13),(415,424,85,9),(472,471,48,5)],
        [(477,304,332,21),(514,282,236,15),(559,296,194,11),(590,296,216,8),(607,329,226,7),(627,357,247,3)],
        [(508,284,247,15),(529,299,154,12),(505,315,82,13),(511,316,47,10),(527,381,43,7),(497,401,22,3)],
        [(471,282,365,22),(632,280,297,17),(674,293,204,10),(700,293,214,8),(715,350,214,5)],
        [(627,280,296,14),(732,275,245,12),(716,279,105,14),(716,278,53,10),(725,350,56,9),(703,379,24,3)],
        [(487,317,310,15),(602,378,351,12),(666,424,321,8),(701,453,294,3)],
        [(443,401,201,14),(455,433,126,11),(497,455,164,6),(529,469,166,3)],
        [(410,452,160,13),(373,478,140,9),(340,491,150,3)],
        [(175,404,169,12),(143,437,130,8),(122,473,125,6),(95,490,148,3)],
        [(101,443,184,6),(78,463,208,4),(53,482,193,2)]
    ]
    for i, path in enumerate(forks):
        limb(c,*path)
        if i:
            x,y,z,_ = path[-1]
            crown(c,x,y,z,15+i%6)
    crown(c,399,475,154,27)
    # Twig clusters over the route, with deliberate openings between them.
    for x,y,z,dx,dz in ((135,438,143,29,-20),(194,447,256,-27,-32),(246,441,122,42,-14),
                        (303,451,213,-27,31),(325,360,40,21,-21),(413,410,101,-26,-24),
                        (455,348,260,51,-32),(525,369,47,28,17),(722,328,55,26,-23),
                        (602,321,223,-22,31),(712,340,214,25,-17),(673,428,316,-38,4)):
        limb(c,(x,y,z,4),(x+dx//2,y+12,z+dz//2,3),(x+dx,y+16,z+dz,2))
        crown(c,x+dx,y+17,z+dz,11+(x%4))


def fungus(c, x,y,z,r):
    """y is the top of an ochre shelf, including its broad outer step."""
    for drop, cut in ((1,0),(2,0),(3,1),(4,3),(5,4),(6,5),(7,6)):
        if r>cut:
            c.disc(x,y-drop,z,r-cut,'brown_mushroom_block' if drop<=2 else 'mushroom_stem',
                   max(1,r-1-cut))
    c.disc(x,y-1,z,r,'orange_terracotta',r-1,max(1,r-2))
    c.disc(x,y-1,z,r-3,'terracotta',r-4)
    c.set(x-r+2,y,z,WHITE)
    c.set(x-r+3,y,z+1,WHITE)


def natural(c,*points):
    """Walkable top of a full limb. Radius varies, heartwood follows the
    grain, and knots and pale chips break up the descent at the bark edge."""
    top = {}
    for (x,y,z,r),(u,h,v,end) in zip(points,points[1:]):
        axis_x = abs(u-x)>=abs(v-z)
        length = max(abs(u-x),abs(v-z))
        assert abs(h-y)<=length
        for i,(a,b,d) in enumerate(line((x,y,z),(u,h,v))):
            radius = round(r+(end-r)*i/length + .55*sin((a+d)*.31))
            for j in range(-radius,radius+1):
                px,pz = (a,d+j) if axis_x else (a+j,d)
                key = px,pz
                if key not in top or abs(j)<abs(top[key][1]):
                    top[key] = b,j,radius,axis_x
    for (x,z),(y,k,r,axis_x) in top.items():
        axis = 'x' if axis_x else 'z'
        bark = f'{BARK}[axis={axis}]'
        depth = max(2,round(1.5*sqrt(r*r-k*k)))
        c.box(x,y-depth,z,x,y-1,z,bark)
        c.box(x,y,z,x,y+4,z,AIR)
        offset = x if axis_x else z
        n = k+round(1.5*sin(offset/11))
        if abs(k)<r-1:
            if n%5 in (1,2) or abs(k)<=1 and offset%19<15:
                c.set(x,y-1,z,f'{PALE}[axis={axis}]')
            if abs(k)>3 and (offset+11*k)%30 in (0,1):
                c.set(x,y-1,z,'moss_block')
                c.set(x,y,z,WHITE)
        elif abs(k)==r and abs(k)>=4:
            if (offset+3*k)%8<3:
                c.set(x,y,z,LEAF)
            elif offset%17==4:
                c.set(x,y,z,PALE)
                c.set(x,y+1,z,'lantern')
    # On one-block drops a stair replaces the high lip, facing uphill.
    for (x,z),(y,k,r,axis_x) in top.items():
        if abs(k)>2:
            continue
        for dx,dz,face in ((1,0,'west'),(-1,0,'east')) if axis_x else ((0,1,'north'),(0,-1,'south')):
            if top.get((x+dx,z+dz),(y,))[0]==y-1:
                c.set(x,y-1,z,f'spruce_stairs[facing={face}]')
                break


def island(c,x,y,z,rx,rz):
    """Timber platforms cantilever over tapering stone ribs."""
    c.box(x-rx,y-3,z-rz,x+rx,y-2,z+rz,BARK)
    c.deck(x,y,z,rx,rz,DECK)
    for step in range(10):
        ring(c,x,y-3-step,z,rx-step,rz-step,PALE if step==1 else BARK)
    for sign in SIDES:
        for i in range(-rx+2,rx,9):
            for step in range(8):
                c.box(x+i-1,y-3-step,z+sign*(rz-step),x+i+1,y-2-step,z+sign*(rz-step-1),TRIM)
            c.set(x+i,y-2,z+sign*rz,PETAL)
        for i in range(-rz+3,rz,7):
            c.box(x+sign*rx,y-4,z+i,x+sign*rx,y-1,z+i+2,LEAF)
            c.box(x+sign*rx,y-7-i%4,z+i,x+sign*rx,y-1,z+i,LEAF)
        for i in range(-rx+1,rx-1,5):
            c.box(x+i,y-3,z+sign*rz,x+i+2,y-1,z+sign*rz,LEAF)
            if i%3:
                c.set(x+i+1,y,z+sign*rz,WHITE)


def railing(c,x,y,z,axis):
    links = 'east=true,west=true' if axis=='x' else 'north=true,south=true'
    c.set(x,y,z,'spruce_fence['+links+']')


def lamp(c,x,y,z):
    c.set(x,y,z,TRIM)
    c.set(x,y+1,z,PALE)
    c.set(x,y+2,z,'lantern')


def bridge(c, start, end, half=3, sag=0):
    """Two hanging cable runs. Axis-aligned cross sections stay at least
    five blocks wide even on the oblique span to the stage."""
    pts = list(line(start,end))
    n = len(pts)-1
    xspan = abs(start[0]-end[0])>=abs(start[2]-end[2])
    assert abs(start[1]-end[1])+4*sag<=n
    axis = 'x' if xspan else 'z'
    sign = 1 if end[0 if xspan else 2]>start[0 if xspan else 2] else -1
    direction = {('x',1):'east',('x',-1):'west',('z',1):'south',('z',-1):'north'}
    points = [(x,round(start[1]+(end[1]-start[1])*i/n-4*sag*i*(n-i)/(n*n)),z)
              for i,(x,_,z) in enumerate(pts)]
    for i,(x,y,z) in enumerate(points):
        for j in range(-half,half+1):
            px,pz = (x,z+j) if xspan else (x+j,z)
            edge = abs(j)==half
            c.box(px,y-2,pz,px,y-1,pz,f'{BARK}[axis={axis}]')
            c.box(px,y,pz,px,y+3,pz,AIR)
            material = OAK if edge else DECK if i%7 else f'{PALE}[axis={"z" if xspan else "x"}]'
            if not edge:
                if i<n and points[i+1][1]<y:
                    material=f'spruce_stairs[facing={direction[axis,-sign]}]'
                elif i and points[i-1][1]<y:
                    material=f'spruce_stairs[facing={direction[axis,sign]}]'
            c.set(px,y-1,pz,material)
            if edge:
                railing(c,px,y,pz,axis)
                if i%10==1:
                    lamp(c,px,y,pz)
                    c.box(px,y-5,pz,px,y-2,pz,PALE)
                elif i%10 in (0,2):
                    c.set(px,y-3,pz,BARK)
                if 12<n and i%30 in (0,1,29):
                    c.set(px,y-3,pz,COPPER)
    # The high ropes sag between pairs of masts. Occasional thin hangers
    # keep the rail transparent to the player looking towards the lower town.
    if n<30:
        return
    for side in SIDES:
        for left in range(3,n-12,29):
            right=min(left+29,n-3)
            for i in range(left,right+1):
                x,y,z=points[i]
                px,pz=(x,z+side*half) if xspan else (x+side*half,z)
                rise=2+round(5*((2*i-left-right)/(right-left))**2)
                if i in (left,right):
                    c.box(px,y-2,pz,px,y+rise,pz,PALE)
                    c.set(px,y+rise+1,pz,COPPER)
                else:
                    if (i-left)%5==0 and rise>2:
                        c.box(px,y+1,pz,px,y+rise-1,pz,'chain')
                    if c.get(px,y+rise,pz)==AIR:
                        c.set(px,y+rise,pz,f'chain[axis={axis}]')
