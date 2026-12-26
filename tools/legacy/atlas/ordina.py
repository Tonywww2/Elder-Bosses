"""Ordina. A snowbound street and its upper walk, on the detached western inset."""
from math import sin, cos, hypot

# Use absolute atlas coordinates, anchored to the inset's centre line.
X = 145 - 2048
STONE = 'elphael_bricks'
ICE = 'elphael_marble'
EDGING = 'elphael_inlay'
SLATE = 'deepslate_tiles'
BASE = 'polished_basalt'
TILE = 'verdigris_tiles'
TREE = 'spruce_log'
OAK = 'stripped_dark_oak_log'
PLANKS = 'spruce_planks'
SLAB = 'elphael_marble_slab'
SNOW = 'snow_block'
POWDER = 'snow[layers=2]'
A = 'air'


def pine(c,x,y,z,height):
    """Conifers with staggered ledges of snow and exposed lower branches."""
    for k in range(height-2,2,-3):
        r = min(4, 1+(height-k)//3)
        c.disc(x,y+k,z,r,'spruce_leaves[persistent=true]')
        c.disc(x,y+k+1,z,r-1,'spruce_leaves[persistent=true]')
        for dx in range(-r,r+1):
            for dz in range(-r,r+1):
                if r-1 < hypot(dx,dz) <= r and (dx+2*dz+k)%5:
                    c.set(x+dx,y+k+1,z+dz,'snow')
    c.box(x,y,z,x,y+height-2,z,TREE)
    c.set(x,y+height-1,z,'spruce_leaves[persistent=true]')
    c.set(x,y+height,z,POWDER)


def island(c):
    # A curved shelf of snow, with a higher church quarter north of the stair.
    # Paint the top and the steep cut at the edge, leaving the interior hollow.
    levels = {}
    for x in range(X-102,X+103):
        for z in range(500,742):
            u,v = x-X,z-617
            dist = ((abs(u)/86)**3.1+(abs(v)/116)**3.1)**(1/3.1)
            dist += .025*sin(u*.22+v*.09)+.021*sin(v*.31)
            if dist>1.05:
                continue
            height = 47+int(z<=585)*8
            if dist>.79:
                height += round(8*sin(v*.06+u*.16)**2+3*cos(u*.29-v*.09))
            if dist>.9:
                height -= round(42*((dist-.9)/.15)**1.6)
            levels[x,z] = height
    for (x,z),h in levels.items():
        foot = min(levels.get((x+i,z+j),0) for i,j in ((0,-1),(0,1),(-1,0),(1,0)))
        if foot<h-2:
            c.box(x,foot,z,x,h-3,z,'deepslate' if h<24 else 'andesite')
            if foot<19<h:
                c.box(x,16,z,x,19,z,'tuff')
        c.box(x,h-2,z,x,h,z,SNOW)
        if (abs(x-X)>56 or z<531 or z>692) and (x+z)%5:
            c.set(x,h+1,z,'snow[layers='+str(1+(x*3+z)%4)+']')
    for i in range(58):
        angle=i*2.39996
        x,z = X+round((61+i%14)*cos(angle)), 617+round((86+i%16)*sin(angle))
        if (x,z) in levels and (abs(x-X)>57 or z<527 or z>692):
            pine(c,x,levels[x,z]+1,z,7+i%8)
    # A frozen runnel winds past the far side of the chapel and two fir copses.
    for z in range(593,677):
        x = X+60+round(5*sin(z*.14))
        c.box(x-2,47,z,x+2,47,z,'packed_ice')
        if z%4==0:
            c.set(x,47,z,'blue_ice')
    c.disc(X+40,47,670,12,'packed_ice',rz=8)
    c.disc(X+38,47,669,8,'blue_ice',rz=4)
    for i,(dx,z) in enumerate(((-37,664),(-48,674),(29,677),(36,668),(-47,545),
                                (54,553),(35,546),(29,590),(-54,635),(54,621),(-46,632))):
        pine(c,X+dx,56 if z<=585 else 48,z,7+i%7)


def curb(c, x, y, z, x2, z2):
    """Low, full-width masonry edging with periodic lantern piers."""
    c.box(x,y,z,x2,y,z2,SLAB)
    for n in range(0,max(x2-x,z2-z)+1,7):
        a,b=x+n*int(x<x2),z+n*int(z<z2)
        c.set(a,y,b,STONE)
        c.set(a,y+1,b,'lantern' if n%14==0 else POWDER)


def lamp(c,x,y,z):
    c.set(x,y,z,STONE)
    c.box(x,y+1,z,x,y+3,z,OAK)
    c.box(x-1,y+3,z,x+1,y+3,z,'stripped_dark_oak_log[axis=x]')
    c.set(x-1,y+2,z,'lantern[hanging=true]')
    c.set(x+1,y+2,z,'lantern[hanging=true]')
    c.set(x,y+4,z,SNOW)


def streets(c):
    # The central promenade remains clear of roof ladders and post footprints.
    for z in range(587,690):
        radius = 5 if z<668 else 7
        c.box(X-radius,47,z,X+radius,47,z,STONE)
        c.box(X-2,47,z,X+2,47,z,ICE)
        if z%9==0:
            c.set(X,47,z,EDGING)
    for z in (593,615,641,669):
        c.box(X-54,47,z-2,X+54,47,z+2,STONE)
        c.box(X-52,47,z,X+52,47,z,ICE)
    for dx in (-36,-10,11,33):
        c.box(X+dx-1,47,587,X+dx+1,47,663,STONE)
    c.box(X-11,47,616,X+15,47,638,ICE)
    for r in (5,10):
        c.disc(X,47,627,r,STONE,inner=r-1)
    for dx in (-45,0,45):
        r = 6 if dx==0 else 2
        for k in range(8):
            x,z=X+dx,585-k
            c.box(x-r,48+k,z,x+r,60,z,A)
            c.box(x-r,46+k,z,x+r,47+k,z,STONE)
            c.box(x-r,48+k,z,x+r,48+k,z,'elphael_marble_stairs[facing=north]')
            for side in (-1,1):
                u=x+(r+1)*side
                c.box(u,48,z,u,49+k,z,ICE)
                c.box(u,50+k,z,u,58,z,A)
                if k in (1,6):
                    c.set(u,50+k,z,'lantern')
    c.box(X-15,55,566,X+15,55,577,ICE)
    c.box(X-51,55,572,X+51,55,575,STONE)
    c.box(X-2,55,558,X+2,55,577,ICE)
    for x in (-8,8):
        for z in (595,610,639,662,674):
            lamp(c,X+x,48,z)
    for x in (-32,-17,17,31):
        lamp(c,X+x,56,574)
    for x in (-56,56):
        curb(c,X+x,48,590,X+x,672)
    for z in (545,684):
        for a,b in ((-50,-7),(7,50)):
            curb(c,X+a,56 if z<570 else 48,z,X+b,z)
    # Four covered candle niches at the arrival gate. Each shutter retracts
    # independently, revealing a lit window to a visitor returning from town.
    for dx in (-9,-6,6,9):
        x=X+dx
        c.box(x-1,48,669,x+1,57,671,ICE)
        c.box(x-1,53,668,x+1,53,672,STONE)
        c.box(x-1,57,668,x+1,57,672,STONE)
        c.box(x,54,670,x,55,670,'shroomlight')
        c.set(x,56,671,EDGING)
    for i,dx in enumerate((-9,-6,6,9),1):
        for side,z in (('south',671),('north',669)):
            c.gate(f'h_niche_{side}_{i}',[f'h_light_{i}'],(X+dx,54,z,X+dx,55,z))
    c.box(X-11,58,668,X+11,58,672,TILE)
    c.box(X-10,59,669,X+10,59,671,SNOW)
    for i in range(5):
        for side in (-1,1):
            x = X+i*side
            c.box(x,57-max(0,i-1),669,x,57,671,ICE)
    c.set(X,57,671,EDGING)
    # A low square basin off the ground patrol. The lantern rack points at
    # the first ladder without placing anything in the player's eye line.
    c.disc(X,48,620,3,STONE,inner=2)
    c.disc(X,47,620,2,'packed_ice')
    for x in (X-3,X+3):
        c.box(x,49,620,x,51,620,OAK)
    c.box(X-3,52,620,X+3,52,620,TILE)
    c.set(X,51,620,'lantern[hanging=true]')


def gable(c,x,base,z,r,d,colour=SLATE):
    """Steep snow-covered paired roof planes, with proud copper eaves."""
    for k in range(r+1):
        y = base+k
        w = r-k
        c.box(x-w,y,z-d,x+w,y,z-d,ICE)
        c.box(x-w,y,z+d,x+w,y,z+d,ICE)
        for side in (-1,1):
            edge = x+side*(w+1)
            c.box(edge,y,z-d-1,edge,y,z+d+1,colour)
            c.box(edge,y+1,z-d,edge,y+1,z+d,POWDER)
            for v in (z-d-1,z+d+1):
                c.set(edge,y,v,TILE)
            if k%3==1 and w>=2:
                c.set(x+side,y,z+d,'yellow_stained_glass')
                c.set(x+side,y,z+d-1,'shroomlight')
    c.box(x,base+r+1,z-d-1,x,base+r+1,z+d+1,colour)
    c.box(x,base+r+2,z-d-1,x,base+r+2,z+d+1,SNOW)


def chimney(c,x,y,z,h=7):
    c.box(x,y,z,x+1,y+h,z+1,'deepslate_bricks')
    c.box(x,y+h-2,z,x+1,y+h-2,z+1,'stone_bricks')
    c.box(x,y+h,z,x+1,y+h,z+1,SLATE)
    c.set(x,y+h+1,z,POWDER)
    c.set(x+1,y+h+1,z+1,POWDER)


def lodging(c, dx, y, z, r, d, floors, role, variant, terrace=False):
    """Ground level, communicating upper rooms and an optional rooftop landing."""
    x = X+dx
    c.box(x-r,y-1,z-d,x+r,y-1,z+d,STONE)
    for level in range(floors):
        h = y+6*level
        skin = (ICE,'calcite',STONE)[(variant+level)%3]
        c.box(x-r,h,z-d,x+r,h+5,z+d,skin)
        c.box(x-r+1,h,z-d+1,x+r-1,h+4,z+d-1,A)
        c.box(x-r+1,h+5,z-d+1,x+r-1,h+5,z+d-1,PLANKS)
        for side in (-1,1):
            u,v=x+side*r,z+side*d
            c.box(u,h+5,z-d,u,h+5,z+d,STONE)
            c.box(x-r,h+5,v,x+r,h+5,v,STONE)
            for s in (-1,1):
                c.box(u,h,z+s*d,u,h+5,z+s*d,OAK if variant%2 else BASE)
                a,b=x+s*(r-2),z+s*(d-3)
                c.box(a,h+1,v,a,h+3,v,'yellow_stained_glass')
                c.box(u,h+1,b-1,u,h+3,b+1,'light_blue_stained_glass')
                c.set(u,h+2,b,TREE)
                c.set(a,h+4,v,TREE)
                c.set(a,h+2,v-side,'shroomlight')
            if level==0:
                c.box(x-1,h,v,x+1,h+2,v,A)
                c.set(x,h+3,v,EDGING)
                for j in (-2,2):
                    c.box(x+j,h,v+side,x+j,h+3,v+side,STONE)
                c.box(x-2,h+4,v+side,x+2,h+4,v+side,TILE)
                c.set(x,h+3,v+side,'lantern[hanging=true]')
            else:
                c.box(x-1,h+1,v,x+1,h+3,v,A)
                c.box(x-2,h,v+side,x+2,h,v+side,SLAB)
                c.set(x,h+4,v,EDGING)
        c.set(x,h+4,z,'lantern[hanging=true]')
        if level+1<floors:
            c.box(x-r+1,h+5,z-3,x-r+2,h+5,z+1,A)
            for k in range(6):
                c.box(x-r+1,h+k,z+2-k,x-r+2,h+k,z+2-k,'spruce_stairs[facing=north]')
        if level==0:
            mat,display = {
                'bakery': ('bricks','cake'), 'candles': (PLANKS,'candle[candles=3,lit=true]'),
                'wool': (PLANKS,'light_blue_wool'), 'books': ('bookshelf','bookshelf'),
                'smith': ('stone_bricks','stonecutter'), 'grain': (PLANKS,'hay_block'),
                'home': (PLANKS,'lantern'), 'bell': ('dark_oak_wood','raw_gold_block'),
            }[role]
            c.box(x+r-2,h,z-d+2,x+r-1,h,z+d-2,mat)
            for j in (-2,1,3):
                c.set(x+r-2,h+1,z+j,display)
            if role in ('home','wool'):
                c.box(x-1,h,z-3,x+1,h,z-2,'cyan_wool')
            if role=='candles':
                c.box(x-1,h,z+2,x+1,h,z+2,PLANKS)
                c.set(x,h+1,z+2,'white_candle[candles=4,lit=true]')
        else:
            c.box(x+r-2,h,z-3,x+r-1,h,z+3,'gray_wool')
            c.set(x+r-2,h+1,z-3,'white_wool')
    roof=y+floors*6
    if terrace:
        c.box(x-r-1,roof-1,z-d-1,x+r+1,roof-1,z+d+1,ICE)
        for v in (z-d-1,z+d+1):
            curb(c,x-r,roof,v,x+r,v)
        for u in (x-r-1,x+r+1):
            curb(c,u,roof,z-d,u,z+d)
    else:
        gable(c,x,roof,z,r,d,SLATE if variant%2 else TILE)
        chimney(c,x-r+2,roof,z-3,r+1)
    return x,roof,z

def ladder(c,x,y,z,top,side):
    b = 'ladder[facing=east]' if side>0 else 'ladder[facing=west]'
    c.box(x-side,y,z-1,x-side,top-1,z+1,OAK)
    c.box(x,y,z-1,x,top-1,z+1,b)
    c.box(x-side,top,z-1,x-side,top+2,z+1,A)
    for v in (z-2,z+2):
        c.box(x-side,y,v,x-side,top,v,STONE)
        c.set(x-side,top+1,v,'lantern')


def spire(c,x,y,z,r):
    for k in range(r):
        w = r-k
        c.box(x-w,y+2*k,z-w,x+w,y+2*k+1,z+w,TILE if k%3==0 else SLATE)
        for s in (-1,1):
            c.box(x+s*w,y+2*k+2,z-w+1,x+s*w,y+2*k+2,z+w-1,'snow')
            c.box(x-w+1,y+2*k+2,z+s*w,x+w-1,y+2*k+2,z+s*w,'snow')
    c.box(x,y+2*r,z,x,y+2*r+1,z,'cut_copper')
    c.set(x,y+2*r+2,z,'lightning_rod')


def chapel(c):
    # A long nave with the beacon at its north end and an open west transept.
    c.box(X-12,55,538,X+12,55,567,STONE)
    c.box(X-11,56,539,X+11,69,566,ICE)
    c.box(X-10,56,540,X+10,68,565,A)
    c.box(X-3,56,565,X+3,63,567,A)
    c.box(X-2,64,566,X+2,65,566,A)
    c.set(X,66,566,EDGING)
    for s in (-1,1):
        x=X+11*s
        for z in (543,550,557,564):
            c.box(x,58,z-1,x,65,z+1,'light_blue_stained_glass')
            c.box(x,60,z,x,61,z,'shroomlight')
            c.box(x+2*s,56,z-2,x+2*s,66,z-2,STONE)
            c.box(x+s,66,z-2,x+2*s,67,z-2,TILE)
            c.box(X+7*s,56,z,X+7*s,67,z,'enir_fluted_pillar')
            c.set(X+7*s,68,z,EDGING)
            c.box(X+5*s,65,z,X+5*s,68,z,'chain')
            c.set(X+5*s,64,z,'lantern[hanging=true]')
        c.box(x,56,553,x,60,555,A)
        u=X+9*s
        c.box(u-2,56,564,u+2,74,568,STONE)
        c.box(u-1,59,568,u+1,68,568,'yellow_stained_glass')
        c.box(u,59,567,u,68,567,'shroomlight')
        c.box(u,57,568,u,58,568,EDGING)
        c.box(u-3,72,563,u+3,72,569,ICE)
        spire(c,u,75,566,4)
        for z in (549,553,557):
            c.box(X+3*s,56,z,X+5*s,56,z,PLANKS)
            c.box(X+3*s,57,z+1,X+5*s,57,z+1,'spruce_slab')
        for dx in (3,6):
            a=X+dx*s
            c.box(a,63,567,a,69,567,ICE)
            c.set(a,64,567,'lantern')
    # Four windows over the north landing mirror the candle positions in
    # ascending order. The grilles open independently of the final gate.
    for i,dx in enumerate((-5,-2,2,5),1):
        x=X+dx
        c.box(x-1,67,567,x+1,70,567,STONE)
        c.box(x,68,566,x,69,566,'shroomlight')
        c.gate('h_lancet_'+str(i),['h_light_'+str(i)],(x,68,567,x,69,567))
    gable(c,X,70,553,11,13)
    c.box(X-2,55,544,X+2,55,563,ICE)
    c.deck(X,56,545,3,2,EDGING)
    c.marker('h_passage','ordina_gateway',X,56,545,requires=['h_lamps'],target=(96,456,184),yaw=-90)
    c.waypoint('h_north_stairs',X,56,575)
    c.waypoint('h_ordina_portal',X,56,547)


def roofs(c):
    # Oil shop and its first flat rooftop. The apron reaches the west bell walk.
    lodging(c,-22,48,630,7,8,2,'candles',1,True)
    ladder(c,X-13,48,629,60,1)
    ladder(c,X-31,48,632,60,-1)
    chimney(c,X-27,60,634,5)
    chimney(c,X-18,60,625,7)
    for x in (X-27,X-18):
        c.box(x,60,633,x,64,633,OAK)
    c.box(X-27,64,633,X-18,64,633,'stripped_dark_oak_log[axis=x]')
    c.box(X-25,63,633,X-24,63,633,'light_gray_wool')
    c.box(X-21,62,633,X-20,63,633,'light_blue_wool')
    # A low eastern face and a long, folded west staircase define the belfry.
    lodging(c,-27,48,596,9,9,2,'bell',3,True)
    ladder(c,X-38,48,596,60,-1)
    for x in (X-33,X-21):
        for z in (590,602):
            c.box(x-1,60,z-1,x+1,68,z+1,STONE)
            c.set(x,66,z+1,EDGING)
            c.set(x,67,z-1,EDGING)
    c.box(X-33,68,590,X-21,68,602,ICE)
    c.box(X-27,65,596,X-27,67,596,'chain')
    c.box(X-28,64,595,X-26,65,597,'cut_copper')
    c.box(X-29,63,594,X-25,63,598,'raw_gold_block')
    c.set(X-27,62,596,'deepslate')
    for x in (X-32,X-22):
        for z in (591,597):
            c.box(x,69,z,x,73,z,'enir_fluted_pillar')
    ladder(c,X-20,60,596,69,1)
    c.box(X-33,73,589,X-21,73,598,STONE)
    spire(c,X-27,74,594,6)
    curb(c,X-33,69,602,X-21,602)
    # Eastern tower and high window, with a ground route behind the north wall.
    lodging(c,22,48,604,8,9,3,'books',4,True)
    ladder(c,X+32,48,608,66,1)
    ladder(c,X+12,48,603,66,-1)
    chimney(c,X+17,66,608,6)
    chimney(c,X+25,66,601,7)
    c.box(X+26,66,607,X+29,70,607,STONE)
    c.box(X+27,67,607,X+28,69,607,A)
    c.box(X+26,70,606,X+29,70,608,TILE)
    # Lower bridge to the bell room. The centre section is just wide enough
    # for two people to pass. Masonry ends hide each approach from the archer.
    c.box(X-28,59,605,X-24,59,622,PLANKS)
    c.box(X-28,60,605,X-24,62,622,A)
    curb(c,X-28,60,606,X-28,621)
    curb(c,X-24,60,606,X-24,621)
    for z in (608,617):
        for x in (X-28,X-24):
            c.box(x,48,z,x,58,z,OAK)
            c.set(x,57,z,EDGING)
    # The chimney line blocks a full diagonal shot across the two lit roofs.
    for x in (-6,-2,3,7):
        chimney(c,X+x,48,611,20+(x%3))
    for x in (-6,3):
        c.box(X+x,63,611,X+x+5,64,612,STONE)
        c.box(X+x,65,611,X+x+5,65,612,SNOW)
    # High timber walk and six risers eastwards, cutting across the roofline.
    c.box(X-17,60,596,X-16,62,600,A)
    for k in range(6):
        c.box(X-16+k,58+k,597,X-16+k,59+k,599,PLANKS)
        c.box(X-16+k,60+k,597,X-16+k,60+k,599,'spruce_stairs[facing=east]')
        for z in (596,600):
            c.box(X-16+k,59+k,z,X-16+k,61+k,z,STONE)
    c.box(X-10,65,596,X+14,65,600,PLANKS)
    c.box(X-10,66,596,X+14,68,600,A)
    curb(c,X-10,66,596,X+13,596)
    curb(c,X-10,66,600,X+13,600)
    for x in (-8,7):
        for z in (596,600):
            c.box(X+x,48,z,X+x,64,z,STONE)
            c.box(X+x-1,63,z,X+x+1,64,z,STONE)
            c.set(X+x,62,z,EDGING)


def candles(c):
    points = ((-10,48,629),(-22,60,628),(-27,69,600),(23,66,603))
    for i,(dx,y,z) in enumerate(points,1):
        x=X+dx
        c.deck(x,y,z,1,1,EDGING)
        c.marker(f'h_light_{i}','ordina_candle',x,y,z,flag=f'h_light_{i}',
                 title=(f'仪典镇第{i}烛已点亮',f'Ordina candle {i} is lit'))
        c.waypoint('h_candle_'+str(i),x+1,y,z)
    c.post('h_shears','wick_snipper','h_ordina_ground',(X-7,48,634),
           (X-15,48,618,X+3,52,638),yaw=180,patrol=(X-7,48,626))
    c.post('h_roof_archer','eave_archer','h_ordina_roof',(X-20,60,635),
           (X-29,60,625,X-14,64,638),yaw=-90)
    bounds = (X+12,48,590,X+36,70,619)
    c.post('h_court_wick','wick_snipper','h_ordina_court',(X+25,48,617),bounds,yaw=90)
    c.post('h_window_archer','eave_archer','h_ordina_court',(X+27,66,606),bounds,yaw=0)
    c.marker('h_ordina_return','legacy_return',X+4,48,680)
    c.marker('h_ordina_rest','legacy_rest',X-4,48,680,target=(X,48,680),
             title=('仪典镇奥缇那','Ordina, Liturgical Town'))
    c.marker('h_wick_supply','legacy_cache',X-42,48,654,reward=[('candle',6),('bread',3)])
    c.safe((X-9,47,668,X+9,54,688))
    c.waypoint('h01',X,48,628)
    c.waypoint('h_belfry_walk',X-26,60,613)
    c.waypoint('h_chimney_walk',X,66,598)


def dormer(c,x,y,z,side):
    """A projecting cross-gable cut into one plane of the main roof."""
    for k in range(4):
        a,b=x+3*side,x+8*side
        c.box(a,y+k,z-3+k,b,y+k,z+3-k,ICE)
        for s in (-1,1):
            v=z+s*(4-k)
            c.box(a,y+k,v,b+side,y+k,v,TILE)
            c.box(a,y+k+1,v,b,y+k+1,v,'snow')
    c.box(a,y+4,z,b+side,y+4,z,TILE)
    c.box(a,y+5,z,b+side,y+5,z,POWDER)
    c.box(b-side,y,z-1,b-side,y+1,z+1,'shroomlight')
    c.box(b,y,z-1,b,y+1,z+1,'yellow_stained_glass')
    c.box(b,y,z,b,y+2,z,OAK)
    c.box(b,y-1,z-3,b,y-1,z+3,STONE)


def details(c):
    # Dormers break up the ridge silhouettes and light the outer paths.
    for dx,y,z,side in ((-44,56,652,1),(-21,62,657,-1),(21,56,656,1),
                        (44,62,639,1),(44,56,603,1),(-46,62,614,1),
                        (-41,76,557,1),(41,76,558,1)):
        dormer(c,X+dx,y,z,side)
    for dx in (-41,41):
        z = 555 if dx<0 else 556
        s = -1 if dx<0 else 1
        # A pair of projecting stair towers guards the northern approach.
        u,v = X+dx+s*8,z+8
        c.box(u-2,56,v-2,u+2,80,v+2,STONE)
        for h in (59,66,73):
            c.box(u-1,h,v+2,u+1,h+3,v+2,'yellow_stained_glass')
            c.box(u,h,v+1,u,h+3,v+1,'shroomlight')
            c.box(u-3,h+4,v-3,u+3,h+4,v+3,ICE)
        spire(c,u,81,v,4)
    # Rose window and pointed archivolt above the four separate lights.
    for k in range(6):
        for side in (-1,1):
            x=X+side*(6-k)
            c.box(x,70+k,567,x,72+k,567,TILE)
            c.set(x,71+k,568,ICE)
    for dx in range(-3,4):
        for dy in range(-3,4):
            if dx*dx+dy*dy<=10:
                c.set(X+dx,74+dy,565,'shroomlight')
                c.set(X+dx,74+dy,566,EDGING if not dx*dy else 'yellow_stained_glass')
    # Ground market around the break in the roof archers' sightlines.
    for x in (X-6,X+3):
        c.box(x,48,610,x+5,48,613,STONE)
        c.box(x+2,49,611,x+3,50,612,'bricks')
        c.box(x+2,49,613,x+3,49,613,'shroomlight')
        c.box(x,52,610,x+5,52,613,TILE)
        c.box(x,53,610,x+5,53,613,'snow')
        c.box(x+1,49,610,x+1,51,611,OAK)
        c.box(x+4,49,610,x+4,51,611,OAK)
    # An alley of tree-shaped waymarks leads from each exterior stair to
    # the next crossing. The two lines do not reach the combat positions.
    for dx,z in ((-33,649),(32,647),(-49,626),(47,623),(-22,610),(15,619),
                 (16,638),(-24,591),(-41,570),(43,572)):
        x=X+dx
        y=48 if z>585 else 56
        c.set(x,y,z,STONE)
        c.set(x,y+1,z,EDGING)
        c.set(x,y+2,z,'soul_lantern')
    for dx,z,h in ((-50,661,9),(-39,673,11),(53,652,8),(29,628,12),(46,620,10),
                   (18,675,12),(34,642,7),(-15,613,8),(-47,588,10),(-37,592,7),
                   (26,562,11),(-26,551,12),(-33,536,14),(22,540,10)):
        pine(c,X+dx,48 if z>585 else 56,z,h)
    # Wind-packed drifts lean against walls. Keep the centre of each
    # doorway and every climbable cell free.
    for dx,z in ((-47,664),(-27,645),(18,666),(35,623),(51,597),(51,642),
                 (35,611),(-49,603),(-39,631),(-11,666),(24,641),(13,648)):
        x=X+dx
        for i in range(-3,4):
            for j in range(-2,3):
                n = 6-abs(i)-2*abs(j)
                if n>0 and c.get(x+i,48,z+j)==A and c.get(x+i,47,z+j)==SNOW:
                    c.set(x+i,48,z+j,f'snow[layers={n}]')


def build(c):
    island(c)
    streets(c)
    # Six dwellings with pitched roofs, and the two high houses beside the gate.
    for args in (
        (-44,48,652,7,9,1,'bakery',3),(-21,48,656,7,8,2,'home',1),
        (21,48,655,8,8,1,'grain',2),(44,48,636,7,8,2,'smith',4),
        (44,48,601,7,8,1,'wool',5),(-46,48,614,6,8,2,'home',0),
        (-41,56,555,8,10,3,'books',3),(41,56,556,9,11,3,'candles',5),
    ):
        lodging(c,*args)
    chapel(c)
    roofs(c)
    details(c)
    candles(c)
