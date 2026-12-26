"""Inhabited workshop platforms, lower aqueduct and return shaft, H04–05."""
from canopy_fabric import (AIR, BARK, BLOOM, COPPER, DECK, LEAF, OAK, PALE, PETAL, ROOF,
                           SIDES, SLAB, STONE, TRIM, WHITE, beam, bridge, island, lamp,
                           railing, ring)

LIGHT = 'shroomlight'
GLASS = 'yellow_stained_glass'


def arch(c,x,y,z,r,h,axis='x',trim=STONE):
    """A two-tone pointed arch. Axis is the width of the opening."""
    dx,dz = int(axis=='x'),int(axis=='z')
    for i in range(-r-1,r+2):
        a,b = x+dx*i,z+dz*i
        if abs(i)==r+1:
            c.box(a,y,b,a,y+h,b,TRIM)
            c.set(a,y,b,trim)
            c.set(a,y+h-r,b,PETAL)
        else:
            rise=h-max(0,abs(i)-1)
            c.box(a,y+rise,b,a,y+h,b,TRIM)
            c.set(a,y+rise,b,trim if i else PETAL)


def roof(c,x,y,z,r):
    """Concentric tiled skirts with three breaks in pitch and a copper pin."""
    for i in range(r):
        half = r-i
        base = y+i+max(0,i-r//2)
        ring(c,x,base,z,half,half,COPPER if i in (0,r//2) else ROOF)
        if i>=r//2:
            ring(c,x,base+1,z,half,half,ROOF)
        for s in SIDES:
            for t in SIDES:
                c.set(x+s*half,base,z+t*half,COPPER)
    top=base+2
    c.box(x,y-2,z,x,top,z,PALE)
    c.set(x,top,z,'gold_block')
    c.set(x,top+1,z,'lightning_rod')


def pavilion(c,x,y,z,r):
    for sign in SIDES:
        arch(c,x,y,z+sign*r,r-1,r+3)
        arch(c,x+sign*r,y,z,r-1,r+3,'z')
        for k in SIDES:
            a,b=x+r*k,z+sign*r
            c.box(a-1,y,b-1,a+1,y,b+1,STONE)
            c.box(a,y+1,b,a,y+r+2,b,STONE)
            c.set(a,y+r+1,b,PETAL)
            c.box(a-1,y+r+3,b-1,a+1,y+r+3,b+1,STONE)
            c.box(a,y+r-1,b+sign,a,y+r+2,b+sign,'red_wool')
            c.set(a,y+r-2,b+sign,'yellow_wool')
            c.set(a-k,y+r+1,b-sign,'lantern[hanging=true]')
    c.box(x-r,y+r+4,z-r,x+r,y+r+4,z+r,OAK)
    for sign in SIDES:
        for k in SIDES:
            c.set(x+sign*(r-1),y+r+2,z+k*(r-1),PALE)
    roof(c,x,y+r+5,z,r+2)


def tier(c,x,y,z,sign,half=1):
    """Six steps along X. y is the lower landing and sign points uphill."""
    direction='east' if sign>0 else 'west'
    for i in range(6):
        a=x+i*sign
        c.box(a,y+i-1,z-half,a,y+i-1,z+half,OAK)
        c.box(a,y+i,z-half,a,y+i,z+half,f'spruce_stairs[facing={direction}]')
        c.box(a,y+i+1,z-half,a,y+i+3,z+half,AIR)


def house(c,tag,x,y,z,front,trade,w=6,d=6,loft=False):
    """Space on the lane is always south (+1) or north (-1) of the house.
    Keep the central aisle clear and use the deepest bay for the trade."""
    h=11 if loft else 6
    f=z+front*d
    back=z-front*(d-2)
    c.box(x-w,y,z-d,x+w,y+h,z+d,TRIM)
    c.box(x-w+2,y,z-d+2,x+w-2,y+h-1,z+d-2,AIR)
    c.deck(x,y,z,w,d,DECK)
    for s in SIDES:
        for k in SIDES:
            a,b=x+s*w,z+k*d
            c.box(a,y,b,a,y+h,b,PALE)
            c.set(a,y+1,b,STONE)
            c.set(a,y+h-1,b,PETAL)
        for i in range(0,h-1,6):
            for j in (-2,2):
                c.box(x+s*w,y+i+1,z+j-1,x+s*(w-1),y+i+3,z+j+1,AIR)
                c.box(x+s*(w-1),y+i+1,z+j-1,x+s*(w-1),y+i+3,z+j+1,GLASS)
            c.box(x-1,y+i+1,z-front*d,x+1,y+i+3,z-front*(d-1),AIR)
            c.box(x-1,y+i+1,z-front*(d-1),x+1,y+i+3,z-front*(d-1),GLASS)
        c.box(x+s*(w-2),y,f,x+s*(w-2),y+h-1,f,STONE)
        c.box(x+s*(w-2),y+2,f+front,x+s*(w-2),y+3,f+front,PALE)
        c.set(x+s*(w-2),y+1,f+front,'lantern[hanging=true]')
    ring(c,x,y+h-1,z,w,d,PALE)
    if loft:
        c.box(x-w+1,y+5,z-d+1,x+w-1,y+5,z+d-1,DECK)
        ring(c,x,y+5,z,w,d,STONE)
        # Real ladder and clear landing on the upper floor.
        c.box(x-w+2,y,back,x-w+2,y+5,back,'ladder[facing=east]')
        c.box(x-w+2,y+6,back,x-w+3,y+8,back,AIR)
        c.box(x+2,y+6,back,x+w-2,y+7,back,'bookshelf' if trade=='archive' else 'hay_block')
        c.box(x-2,y+6,back+front,x-1,y+6,back+front,DECK)
        c.set(x-1,y+7,back+front,'lantern')
        c.waypoint('h_'+tag+'_gallery',x,y+6,z)
    for i in ([0,6] if loft else [0]):
        c.box(x-2,y+i,f,x+2,y+i+4,f-front,AIR)
        arch(c,x,y+i,f,2,4)
        for s in SIDES:
            c.set(x+s*3,y+i+1,f,STONE)
    c.set(x,y+h,z,LIGHT)
    c.set(x,y+h-1,z,'chain')
    c.set(x,y+h-2,z,'lantern[hanging=true]')
    # Stepped gables, recessed window and flared eaves on each face.
    for i in range(w+1):
        r=w-i
        for s in SIDES:
            c.box(x-r,y+h+i,z+s*d,x+r,y+h+i,z+s*d,STONE)
            c.box(x-r,y+h+i,z+s*(d+1),x+r,y+h+i,z+s*(d+1),TRIM)
    for s in SIDES:
        for i in range(w+1):
            a=x+s*(w+1-i)
            b=y+h+i
            c.box(a,b,z-d-1,a,b,z+d+1,ROOF)
            face='west' if s==1 else 'east'
            c.box(a,b+1,z-d,a,b+1,z+d,f'verdigris_tile_stairs[facing={face}]')
            for k in SIDES:
                c.set(a,b,z+k*(d+1),COPPER if i%3==0 else STONE)
                c.set(a,b+1,z+k*(d+1),ROOF)
        c.box(x-1,y+h+1,z+s*(d+1),x+1,y+h+3,z+s*(d+1),AIR)
        c.box(x-1,y+h+1,z+s*d,x+1,y+h+3,z+s*d,GLASS)
        c.set(x,y+h+1,z+s*(d-1),LIGHT)
        c.set(x,y+h+4,z+s*(d+1),PETAL)
        c.set(x,y+h+w+2,z+s*(d+1),COPPER)
        c.set(x,y+h+w+3,z+s*(d+1),'lightning_rod')
    c.box(x,y+h+w+1,z-d-1,x,y+h+w+1,z+d+1,ROOF)
    c.box(x,y+h+w+2,z-d,x,y+h+w+2,z+d,'verdigris_tile_slab')

    # The floor textiles, storage and tools depend on the inhabitants.
    rail=z+front
    if trade in ('hall','archive'):
        c.box(x-2,y,z-front*2,x+2,y,z-front*2,'spruce_slab[type=top]')
        for i in (-2,0,2):
            c.set(x+i,y,z-front*3,'spruce_slab')
            c.set(x+i,y,z-front,'spruce_slab')
        c.set(x-2,y+1,z-front*2,'brown_candle')
        c.set(x+1,y+1,z-front*2,'white_candle')
        if trade=='archive':
            for s in SIDES:
                c.box(x+s*(w-2),y,z-2,x+s*(w-2),y+3,z+2,'bookshelf')
            c.set(x+3,y,rail,'cartography_table')
        else:
            c.box(x+w-3,y,back,x+w-2,y+2,back,TRIM)
            c.set(x+w-3,y+1,back,LIGHT)
            c.set(x+w-2,y,back+front,'cauldron')
            c.set(x-w+2,y,rail,'hay_block')
            if x<400:
                c.set(x,y+1,z-front*2,'cake[bites=3]')
    elif trade in ('bunk','refuge'):
        for s in SIDES:
            a=x+s*(w-3)
            c.box(a,y,z-2,a,y,z+1,'spruce_slab[type=top]')
            c.box(a,y+1,z-1,a,y+1,z+1,'green_carpet' if trade=='bunk' else 'brown_carpet')
            c.set(a,y+1,z-2,'white_carpet')
            c.set(a,y,rail+front,'brown_wool')
            c.set(a,y+1,rail+front,'spruce_pressure_plate')
        c.box(x,y,back,x+1,y,back,'bookshelf')
    elif trade in ('resin','nursery'):
        for s in SIDES:
            a=x+s*(w-2)
            c.box(a,y,z-2,a,y,z+2,'moss_block' if trade=='nursery' else 'stripped_oak_log')
            for j in (-2,0,2):
                c.set(a,y+1,z+j,'azalea' if trade=='nursery' else 'honeycomb_block')
        c.set(x+1,y,back,'water_cauldron[level=3]')
        c.set(x+3,y,back,'crafting_table')
        c.set(x+3,y+1,back,'lantern')
        if trade=='nursery':
            c.box(x-1,y,back,x-1,y+2,back,PALE)
            c.disc(x-1,y+3,back,2,BLOOM)
    else:
        c.box(x+w-2,y,z-2,x+w-2,y,z+2,'crafting_table')
        c.box(x-w+2,y,z-1,x-w+3,y+1,z+1,PALE+'[axis=z]')
        c.set(x-w+2,y+2,z,'lantern')
        c.box(x-2,y+3,back,x+2,y+3,back,PALE+'[axis=x]')
        for i in (-2,0,2):
            c.set(x+i,y+2,back,'chain')
            c.set(x+i,y+1,back,COPPER if trade=='bell' else 'iron_block')
        c.set(x+2,y,rail,'stonecutter')
    c.waypoint('h_'+tag,x,y,z+front*2)


def upper_walk(c,x1,x2,y,z):
    """A sheltered second street, with one stair at either end."""
    c.box(x1,y+5,z-1,x2,y+5,z+1,DECK)
    for x in range(x1,x2+1):
        railing(c,x,y+6,z+1,'x')
        if (x-x1)%7==0:
            c.box(x,y,z+1,x,y+5,z+1,PALE)
            c.set(x,y+6,z+1,STONE)
            c.set(x,y+7,z+1,'lantern')
    tier(c,x1-6,y,z,1)
    tier(c,x2+6,y,z,-1)


def boulevard(c,x1,x2,y,z):
    c.box(x1,y-1,z-3,x2,y-1,z+3,PALE+'[axis=x]')
    for s in SIDES:
        c.box(x1,y-1,z+s*4,x2,y-1,z+s*4,TRIM)
        for i in range(x1+4,x2-2,12):
            lamp(c,i,y,z+s*4)


def first_landing(c):
    island(c,367,356,92,29,28)
    island(c,431,348,92,26,27)
    bridge(c,(393,356,92),(409,348,92),4)
    boulevard(c,339,393,356,92)
    boulevard(c,409,455,348,92)
    # West of the join are three amber shops and two sleeping houses.
    for i,x in enumerate((347,366,385)):
        house(c,'resin_'+str(i),x,356,76,1,'resin',6+i%2,6,i==1)
    for i,x in enumerate((369,387)):
        house(c,'bunk_'+str(i),x,356,108,-1,'bunk',7,6,i==1)
    # The second landing retains three bridgewrights and the two meal halls.
    for i,x in enumerate((414,431,448)):
        house(c,'wright_'+str(i),x,348,76,1,'bridge',6,6,True)
    for i,x in enumerate((420,441)):
        house(c,'hall_'+str(i),x,348,107,-1,'hall',8-i,7,i==0)
    upper_walk(c,416,446,348,84)
    c.box(421,354,84,421,355,84,'hay_block')
    for x in (354,376,391):
        c.box(x-1,356,98,x+1,356,99,PALE+'[axis=x]')
        c.set(x,356,98,'water_cauldron[level=3]')
        c.box(x-1,357,99,x+1,357,99,LEAF)
    c.marker('h04_rest','legacy_rest',349,356,89,target=(349,356,92),yaw=-90,
             title=('圣树镇','Haligtree Town'))
    c.waypoint('h04',349,356,92)
    c.post('h04_street','pole_guard','h04_market',(374,356,92),(367,354,84,391,361,100),
           yaw=90,patrol=(381,356,92))
    c.post('h04_store','wick_snipper','h04_market',(384,356,97),(367,354,84,391,361,100),yaw=0)
    c.post('h04_watch','pole_guard','h04_loft',(431,354,82),(414,353,70,450,358,86),yaw=0)
    c.waypoint('h04_lookout',431,354,84)
    c.marker('h04_rations','legacy_cache',442,348,111,reward=[('bread',3),('honey_bottle',1)])


def lift(c):
    """H04 upper call, H06 lower activation. Glazed grilles show the drop."""
    x,z=349,111
    c.box(x-6,304,z-6,x+6,360,z+6,AIR)
    c.deck(x,309,z,9,9,TRIM)
    c.deck(x,356,z,6,6,DECK)
    for s in SIDES:
        for k in SIDES:
            a,b=x+5*s,z+5*k
            c.box(a-1,301,b-1,a+1,363,b+1,PALE)
            c.box(a-s,309,b-k,a-s,355,b-k,'chain')
        for h in (308,316,324,332,340,348,355,362):
            ring(c,x,h,z,5,5,STONE)
            c.set(x+5*s,h,z,PETAL)
            c.set(x,h,z+5*s,PETAL)
    for y in (309,356):
        c.deck(x,y,z,4,4,DECK)
        c.deck(x,y,z,2,2,'tinted_glass')
        for k in SIDES:
            c.box(x-1,y-1,z+k*4,x+1,y-1,z+k*4,PETAL)
            c.box(x+k*4,y-1,z-3,x+k*4,y-1,z+3,STONE)
            c.set(x+k*4,y,z,'lantern')
        c.waypoint('h_shaft_'+str(y),x,y,z)
    # The north entry into the top landing and south entry below stay open.
    c.box(346,355,103,352,355,106,PALE+'[axis=z]')
    pavilion(c,349,356,111,5)
    c.marker('h04_call','legacy_lift',346,356,111,target=(349,309,112),yaw=0,
             requires=('h06_lift',),title=('降至四桥亭','Descend to Four Bridges'))
    c.marker('h06_call','legacy_lift',352,309,111,target=(349,356,110),flag='h06_lift',
             title=('升至圣树镇','Ascend to Haligtree Town'))


def plaza(c):
    island(c,506,332,94,34,30)
    bridge(c,(454,348,92),(475,332,92),4)
    boulevard(c,475,538,332,92)
    # Two refuges, two nurseries, a bell shop, an archive and the departure pavilion.
    for i,(x,trade) in enumerate(((480,'refuge'),(500,'refuge'),(521,'archive'))):
        house(c,'court_north_'+str(i),x,332,76,1,trade,6+i%2,6,True)
    for i,x in enumerate((485,503)):
        house(c,'nursery_'+str(i),x,332,109,-1,'nursery',6,6)
    house(c,'bell_shop',531,332,109,-1,'bell',6,6)
    upper_walk(c,485,523,332,84)
    c.box(515,331,94,521,331,121,PALE+'[axis=z]')
    for z in (99,112):
        lamp(c,514,332,z)
        lamp(c,522,332,z)
    pavilion(c,518,332,119,4)
    c.waypoint('h05_gate',518,332,119)
    # Shallow drainage walk under the two nurseries, reachable from either end.
    c.box(483,324,96,511,329,102,TRIM)
    c.box(483,326,97,511,330,101,AIR)
    c.box(483,325,97,511,325,101,STONE)
    c.box(486,325,101,508,325,101,'waxed_oxidized_copper')
    for x in range(486,510,6):
        c.set(x,329,97,LIGHT)
        c.set(x,326,101,'water_cauldron[level=3]')
        c.set(x,327,101,'chain')
    for x,sign in ((482,-1),(512,1)):
        c.box(x,326,97,x+sign*5,335,101,AIR)
        tier(c,x,326,99,sign,2)
    c.waypoint('h05_drain',497,326,99)
    # Roof winch. Two short stairs next to the upper doors reach its brass axle.
    c.box(501,338,81,505,339,83,PALE+'[axis=x]')
    c.box(503,340,81,503,341,83,COPPER)
    c.set(503,338,84,'spruce_stairs[facing=north]')
    c.marker('h05_spool','legacy_latch',503,340,84,flag='h05_spool',
             title=('拆开牵线绞盘','Release the tether winch'))
    c.waypoint('h05_winch',502,338,84)
    c.marker('h05_rest','legacy_rest',487,332,89,target=(487,332,91),yaw=-90,
             title=('圣树镇广场','Haligtree Plaza'))
    c.waypoint('h05',487,332,91)
    bounds=(494,331,77,528,345,111)
    c.post('h05_tether','tether_guard','h05_yard',(508,332,92),bounds,yaw=90,tether=(503,340,84))
    c.post('h05_archer','eave_archer','h05_yard',(520,338,84),bounds,yaw=55)
    c.marker('h05_records','legacy_cache',522,338,73,reward=[('paper',4),('book',2),('gold_nugget',5)])
