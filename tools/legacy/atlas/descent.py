"""H08. The bell-frame ladder, great lift and the defended landing over the wall."""
from math import cos, pi, sin

from city import line
from elphael import (ASH, ROOT, WHITE, BRICK, TILE, SLAB, CAP, GILT, LIGHT, OAK,
                     BAND, COPPER, PANE, PETAL, arch, beam, ladder, post, road)


def drum(c,x,y,z,r):
    """Bearing ring with four radial ties and a glazed centre over the counterweight."""
    c.disc(x,y-3,z,r,BRICK,inner=r-2)
    c.disc(x,y-2,z,r,WHITE,inner=r-3)
    c.disc(x,y-1,z,r,OAK)
    c.disc(x,y-1,z,r,BRICK,inner=r-1)
    c.disc(x,y-1,z,r-3,GILT,inner=r-4)
    c.disc(x,y-1,z,r-4,'tinted_glass')
    for dx,dz in ((1,0),(0,1)):
        c.box(x-r*dx,y-2,z-r*dz,x+r*dx,y-2,z+r*dz,COPPER)
        c.box(x-r*dx-dz,y-1,z-r*dz-dx,x+r*dx+dz,y-1,z+r*dz+dx,ASH)
    c.disc(x,y-1,z,2,GILT)
    c.set(x,y-1,z,LIGHT)


def landing_ladder(c):
    # The upper stage hands off one dry, nine-block opening. This side begins at u=779.
    road(c,(779,296,106),(800,296,106),half=4,skin=ROOT)
    for x in (786,792):
        c.box(x,294,100,x,301,100,ASH)
        c.box(x,294,112,x,301,112,ASH)
        c.box(x,301,100,x,301,112,ASH+'[axis=z]')
        c.set(x,300,106,'lantern[hanging=true]')
    for y in (296,285,274,264):
        drum(c,800,y,106,11)
        for side in (-1,1):
            c.box(798,y,106+side*10,802,y,106+side*10,SLAB)
            c.set(800,y,106+side*10,LIGHT)
    for i in range(8):
        angle=pi*(i+.5)/4
        x,z=800+round(10*cos(angle)),106+round(10*sin(angle))
        c.box(x-1,257,z-1,x+1,303,z+1,ASH)
        for y in (262,272,283,294,301):
            c.box(x-1,y,z-1,x+1,y+1,z+1,BAND if y==301 else BRICK)
            c.set(x,y,z,GILT)
    for y in (264,274,285):
        c.disc(800,y,106,11,'birch_slab',inner=10)
        c.disc(800,y+1,106,11,PANE,inner=10)
    for dy in range(11):
        c.disc(800,303+dy,106,13-dy, TILE if dy%3 else COPPER,inner=10-dy)
    post(c,800,314,106,4)
    # Ladders are offset so a slip ends on the very next platform.
    for x,z,low,high in ((800,104,285,296),(804,109,274,285),(797,110,264,274)):
        ladder(c,x,z,low,high)
        c.set(x,high-1,z+1,BAND)
        c.set(x,low-1,z+1,GILT)
        c.set(x-1,high,z+1,'lantern')
        c.set(x+1,high,z+1,'lantern')
        c.box(x-1,high,z,x-1,high+1,z,WHITE)
        c.box(x+1,high,z,x+1,high+1,z,WHITE)
    for side in (-1,1):
        c.box(805+2*side,263,112,805+2*side,301,112,'chain[axis=y]')
    for y in (264,296):
        c.deck(805,y,112,1,1,COPPER)
        c.set(805,y-1,112,GILT)
    c.marker('h08_basket_release','chain_winch',802,264,113,flag='h_basket',
             title=('钟架的吊篮已放下','The bell-frame basket is free'))
    c.marker('h08_basket_down','legacy_lift',806,296,112,target=(805,264,112),
             requires=['h_basket'],yaw=180)
    c.marker('h08_basket_up','legacy_lift',806,264,112,target=(805,296,112),
             requires=['h_basket'],yaw=90)
    c.waypoint('h08_ladder_top',800,296,106)
    c.waypoint('h08_first_landing',800,285,107)
    c.waypoint('h08_second_landing',800,274,107)
    c.waypoint('h08_ladder_foot',800,264,107)
    c.safe((778,261,93,812,301,119))


def tower_roots(c):
    # Splayed toes clasp the foundations. Above them two twisted pairs follow
    # the window piers. Leave south-facing bays unobstructed at the bottom.
    for i in range(6):
        angle = pi*i/3 + .18
        for y in range(-76,286):
            radial = 19 + max(0,(112-y)/9)
            t = angle + .006*y + .24*sin(.025*y+i)
            x,z=842+round(radial*cos(t)),166+round(radial*sin(t))
            r = 1 + max(0,(280-y)//55)
            c.disc(x,y,z,r,ROOT if i%2 else ASH)
            if y%24<13:
                c.set(x+round(r*cos(t)),y,z+round(r*sin(t)),'stripped_birch_log')
        if i in (2,3,4):
            x = 783 + i*4
            beam(c,(x,260,106),(x+6,226,118),2,ROOT)
            beam(c,(x+6,226,118),(832,171+7*i,156),2,ASH)
    for i in range(4):
        x,z=842+(-1 if i%2 else 1)*16,166+(-1 if i//2 else 1)*16
        beam(c,(x,122,z),(x+(x-842),75,z+(z-166)),3,BRICK)
        beam(c,(x,115,z),(x+(x-842),71,z+(z-166)),2,WHITE)
        c.box(x-1,110,z-1,x+1,277,z+1,WHITE)
        for y in range(114,276,15):
            c.box(x-2,y,z-2,x+2,y+2,z+2,TILE)
            c.set(x+2,y+1,z,GILT)
        post(c,x,278,z,6)


def great_shaft(c):
    x,z=842,166
    # Masonry is rendered on both sides of the hollow drum. Even at the low
    # simulation distance the whole silhouette belongs to a small set of chunks.
    for y in range(-40,278):
        r = min(23,17+max(0,125-y)//18)
        c.disc(x,y,z,r,WHITE if y%12 in (0,1) else BRICK,inner=r-2)
        if y in (130,134,157,197,237,261,266,274):
            c.disc(x,y,z,r+2, COPPER if y%2 else WHITE,inner=r-3)
    for i in range(12):
        a=i*pi/6
        u,v = x+round(17*cos(a)),z+round(17*sin(a))
        c.box(u-1,107,v-1,u+1,278,v+1,WHITE)
        for y in range(112,278,20):
            c.box(u-1,y,v-1,u+1,y+2,v+1,GILT)
    # The pulley ridge is aligned with the lift's four corner chains.
    for y in range(278,299):
        c.disc(x,y,z,max(2,20-(y-278)),TILE if y%3 else COPPER,inner=max(0,16-(y-278)))
    post(c,x,299,z,7)
    c.box(826,275,164,858,277,168,ASH+'[axis=x]')
    c.box(840,275,150,844,277,182,ASH+'[axis=z]')
    for side in (-1,1):
        u=x+side*7
        for i in range(40):
            a=2*pi*i/40
            c.box(u-1,271+round(5*sin(a)),z+round(5*cos(a)),
                  u+1,271+round(5*sin(a)),z+round(5*cos(a)),BAND)
        c.box(u-1,271,z-4,u+1,271,z+4,COPPER)
        c.box(u,266,z,u,276,z,COPPER)
        for v in (z-5,z+5):
            c.box(u,130,v,u,271,v,'chain[axis=y]')
        c.box(u-1,193,z-6,u+1,204,z-4,BRICK)
        c.box(u-1,192,z-6,u+1,193,z-4,GILT)
    for y in (136,264):
        drum(c,x,y,z,15)
        c.deck(x,y,z,4,4,COPPER)
        c.deck(x,y,z,3,3,WHITE)
        c.set(x,y-1,z,GILT)
        for u,v in ((837,166),(847,166),(842,161),(842,171)):
            c.set(u,y-1,v,LIGHT)
        for u in (839,845):
            post(c,u,y,161,3)
    # Three lookout galleries at 24, 64 and 104 blocks below the upper stop.
    # The outer service ladder is continuous and accessible from either end.
    for y in (240,200,160):
        c.disc(x,y-2,z,15,BRICK,inner=8)
        c.disc(x,y-1,z,15,WHITE,inner=7)
        c.disc(x,y-1,z,8,SLAB,inner=7)
        for u in (831,853):
            c.set(u,y,z,LIGHT)
        # Each successive aperture frames a different layer of the city.
        if y == 240:
            c.box(819,y,161,829,y+8,171,'air')
            c.box(826,y,161,826,y+8,171,PANE)
            c.box(825,y-1,161,830,y-1,171,GILT)
            c.waypoint('h08_canopy_window',830,y,166)
        else:
            c.box(836,y,179,848,y+8,192,'air')
            c.box(836,y,182,848,y+8,182,PANE)
            c.box(836,y-1,178,848,y-1,183,GILT)
            c.waypoint('h08_wall_window' if y == 200 else 'h08_bridge_window',842,y,178)
    for u,v,lo,hi in ((834,172,240,264),(850,172,200,240),
                      (834,172,160,200),(850,172,136,160)):
        ladder(c,u,v,lo,hi)
        for y in range(lo+4,hi-2,8):
            c.set(u,y,v-1,LIGHT)
    # Clear a shallow basket recess. Raising and lowering use the same journey in reverse.
    arch(c,x,264,150,True,3,7,4)
    arch(c,x,136,182,True,3,7,5)
    c.marker('h08_great_down','legacy_lift',844,264,168,target=(842,136,166),yaw=0,
             title=('降至外城底桥','Descend to the outer bridge'))
    c.marker('h08_great_up','legacy_lift',844,136,168,target=(842,264,166),yaw=180,
             title=('升至钟架','Ascend to the bell-frame'))
    c.safe((820,128,143,865,270,192))
    c.waypoint('h08_lift_top',842,264,166)
    c.waypoint('h08_lift_bottom',842,136,166)


def departure(c):
    road(c,(800,264,106),(829,264,106),(842,264,119),(842,264,153),half=3,skin=ROOT)
    for z in (125,138):
        for u in (837,847):
            c.box(u,256,z,u,271,z,WHITE)
            c.set(u,267,z,GILT)
        c.box(837,270,z,847,271,z,ASH+'[axis=x]')
        c.set(842,269,z,'lantern[hanging=true]')
        beam(c,(837,259,z),(828,239,151),1,ROOT)
    # Golden approach stripe, two piers to circle, then the southern hand-off
    # at v=222. The guard cannot strike into the lift hall or over the threshold.
    road(c,(842,136,178),(842,136,221),half=4)
    for z in range(179,222):
        c.set(842,135,z,GILT if z%4 == 1 else WHITE)
        for x in (839,845):
            c.set(x,135,z,GILT if z%8==0 else BRICK)
    for z in (192,204,217):
        for u in (836,848):
            c.box(u-1,107,z-1,u+1,143,z+1,BRICK)
            c.box(u-2,131,z-2,u+2,133,z+2,WHITE)
            c.box(u-1,140,z-1,u+1,141,z+1,GILT)
            post(c,u,144,z,4)
            beam(c,(u,109,z),(u,78,177),2,ROOT)
    for x,z in ((839,207),(845,214)):
        c.box(x,136,z,x+1,139,z+1,WHITE)
        c.box(x,140,z,x+1,140,z+1,GILT)
        c.set(x,141,z,LIGHT)
        c.set(x+1,136,z+2,PETAL)
    c.post('h08_bridge_guard','pole_guard','h08_bottom',(839,136,211),
           (837,134,201,847,140,221),180,(845,136,211))
    c.waypoint('h08',842,136,201)
    c.waypoint('h08_bridge_exit',842,136,221)


def build(c):
    tower_roots(c)
    landing_ladder(c)
    great_shaft(c)
    departure(c)
