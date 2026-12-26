"""T07 to T09 · Windbreak, observatory and split fountain garden."""
from math import sin,cos,tau
from random import Random
from enir_fabric import (A,B,C,D,F,G,I,L,LIGHT,M,P,R,S,T,V,W,band,belvedere,cupola,
                         drum,hanging,lancet,lantern,needle,pier,ring,rose,stem,terrace,urn,viaduct)


def entrance(c):
    terrace(c,685,125,380,32,19)
    for x in (658,674,694,710):
        for z in (365,395):
            pier(c,x,125,z,15)
            needle(c,x,140,z,3,12)
    c.box(655,125,368,710,126,370,I)
    c.box(655,125,390,710,125,392,L)
    for x in range(661,707,7):
        lancet(c,x,125,362,2,12,depth=3)
        if (x//7)%2:hanging(c,x,134,365,6,'x','yellow_wool')
    for x in (695,711):
        lancet(c,x,125,380,4,14,'z',2)
    c.box(689,125,375,690,131,382,M)
    c.box(688,132,374,691,132,383,I)
    c.box(679,125,385,683,127,386,V)
    c.box(666,125,373,672,127,374,V)
    c.box(668,128,373,670,128,374,I)
    c.box(691,139,368,712,139,392,M)
    c.box(691,140,368,712,140,392,I)
    cupola(c,701,141,380,10,8,'belurat_roof',3)
    rose(c,700,125,380,7)
    c.marker('t07_home','belurat_gateway',707,125,380,target=(739,104,556),yaw=0,requires=['t_burn'])
    c.marker('t07_rest','legacy_rest',700,125,384,target=(700,125,380),yaw=90,
             title=('外墙灰阶','Ashen Rampart'))
    c.waypoint('t07',700,125,380)
    c.post('t_wall_crow','tile_crow','t_rampart',(681,125,378),(653,124,371,689,135,389),yaw=-90)
    c.post('t_wall_patrol','beam_guard','t_rampart',(670,125,383),(653,124,371,689,130,389),
           yaw=-90,patrol=(676,125,383))
    # Rhythmic buttresses, two sheltered landings, and an eroded lip with a parallel path.
    viaduct(c,(653,125,380),(606,125,380),7,23)
    terrace(c,598,125,375,12,16)
    c.box(593,125,376,603,127,376,V)
    c.box(597,125,369,606,126,369,I)
    for x in (617,632,647):
        for z in (373,387):
            pier(c,x,125,z,12,0)
        lancet(c,x,125,380,5,14,'z',2)
    for x,z in ((652,357),(603,402),(659,400),(716,355),(718,409)):
        belvedere(c,x,121+(x%19),z,9,14,'belurat_roof')
    viaduct(c,(586,125,374),(559,134,374),6)
    viaduct(c,(559,134,374),(536,134,374),6)
    for x in (549,560):
        for z in (368,380):
            lantern(c,x,134,z,4)
    # Lower service path returns to the main flight where the golden tile resumes.
    c.box(607,120,389,652,120,394,D)
    c.box(607,121,389,652,121,394,T)
    for x in range(609,652,7):
        c.box(x,117,386,x+2,119,394,W)
        c.set(x,122,394,L)
    for s in range(3):
        c.box(606+s,124-s,388,606+s,124-s,392,'enir_marble_stairs[facing=west]')
        c.box(653-s,124-s,388,653-s,124-s,392,'enir_marble_stairs[facing=east]')
    c.marker('t07_shelf','legacy_cache',630,122,392,reward=[('enir_marble',16),('golden_carrot',3)])


def first_rise(c):
    x,y,z=507,134,374
    drum(c,x,y,z,30)
    for i,(u,v) in enumerate(ring(x,z,26,20,.5)):
        pier(c,u,y,v,31,1)
        if i%2==0:
            for k in range(4):
                band(c,u,y+31+k,v,3-k//2,1,I if k%2 else M)
            needle(c,u,y+35,v,3,16)
        if u<x-8 and v<z-12:hanging(c,u,y+23,v+2,14)
    # A deep lower gallery opens onto a ring of soaring lancets.
    for i,(u,v) in enumerate(ring(x,z,19,12,.5)):
        pier(c,u,y,v,26,1)
    for h,r,b in ((25,21,M),(26,23,I),(27,25,M),(28,27,L),(31,28,I),(32,28,M)):
        c.disc(x,y+h,z,r,b,inner=16)
    cupola(c,x,167,z,27,23,'belurat_roof',6)
    for u,v in ring(x,z,8,8,.5):
        pier(c,u,189,v,9,0)
    c.disc(x,198,z,10,I)
    cupola(c,x,199,z,10,11)
    c.disc(x,133,z,15,I,inner=12)
    rose(c,x,y,z,11,T,I)
    # Fixed glass floor at the top of a visible shaft. The landing remains clear.
    for k in range(89,133):
        c.disc(x,k,z,7,D if k%9 else I,inner=6)
        c.disc(x,k,z,5,A)
        if k%9==1:
            for u,v in ring(x,z,5,4):c.set(u,k,v,LIGHT)
    c.disc(x,133,z,5,'yellow_stained_glass')
    for u,v in ring(x,z,7,8,.5):
        lantern(c,u,134,v,2)
        c.box(u,153,v,u,161,v,'chain')
        c.set(u,152,v,'lantern[hanging=true]')
    for q in (-1,1):
        lancet(c,x+q*28,134,z,6,21,'z',2)
        for z0 in (394,354):
            c.box(x-9,134,z0,x+9,135,z0,I)
            for u in (x-8,x,x+8):
                urn(c,u,136,z0,'white_terracotta')
    c.marker('t08_rest','legacy_rest',514,134,374,target=(507,134,374),yaw=90,
             title=('第一塔','First Rise'))
    c.marker('t08_backstage','legacy_lift',507,134,381,target=(420,90,398),yaw=0,requires=['t_burn'])
    c.safe((473,130,343,541,148,405))
    c.waypoint('t08',507,134,374)
    # The last leg curves north beside the tower. Keep the backstage court intact below it.
    viaduct(c,(477,134,374),(447,141,374),5,26)
    drum(c,432,141,374,16)
    viaduct(c,(432,141,358),(432,151,338),5)
    drum(c,432,151,324,15)
    c.box(429,150,332,434,150,340,M)
    viaduct(c,(422,151,332),(390,151,332),5)
    for u,v in ((436,379),(426,370),(435,317),(425,324)):
        pier(c,u,141 if v>350 else 151,v,14)
        needle(c,u,155 if v>350 else 165,v,3,11)
    c.waypoint('t08_bridge',432,151,332)


def golden_tree(c,x,y,z):
    rng=Random(753)
    trunk='stripped_birch_wood'
    for k in range(20):
        c.disc(x+round(2*sin(k/8)),y+k,z+k//9,3-k//8,trunk)
    for j in range(9):
        a=j*tau/9
        dx,dz=round(14*cos(a)),round(14*sin(a))
        b=(x+dx//2,y+14+j%6,z+dz//2)
        tip=(x+dx,y+16+rng.randrange(8),z+dz)
        stem(c,[(x+1,y+7+j%5,z),b],1,trunk)
        stem(c,[b,tip],0,trunk)
        stem(c,[b,(b[0]-dz//3,b[1]+4,b[2]+dx//3)],0,trunk)
        for cx,cy,cz in (tip,(b[0]-dz//3,b[1]+4,b[2]+dx//3)):
            for k in range(5):
                r=6-abs(2-k)*2
                for i in range(-r,r+1):
                    for t in range(-r,r+1):
                        if t*t+i*i>r*r+rng.randint(-6,6):continue
                        mat='yellow_terracotta' if k==0 else 'yellow_stained_glass' if k==4 else 'yellow_wool'
                        if rng.random()<.09:mat='shroomlight' if k<3 else 'honeycomb_block'
                        c.set(cx+t,cy+k,cz+i,mat)
        stem(c,[(x,y+3,z),(x+dx//3,y+1,z+dz//3),(x+dx//2,y-1,z+dz//2)],0,trunk)


def fountain(c):
    drum(c,350,151,332,42,-15,20)
    rose(c,350,151,332,37,T,I)
    # Sunken chapel on the north side, approached by a pair of stairs around the fountain.
    c.box(330,141,300,370,151,318,A)
    c.box(330,140,300,370,140,318,M)
    for x in (330,370):c.box(x,141,300,x,150,318,W)
    c.box(330,141,300,370,150,300,V)
    c.box(330,141,318,370,150,318,V)
    for j in range(10):
        for side in (-1,1):
            x=350+side*(19-j)
            c.box(x,150-j,306,x,154,312,A)
            c.box(x,150-j,306,x,150-j,312,'enir_marble_stairs[facing='+('east' if side>0 else 'west')+']')
    for u in (341,350,359):lancet(c,u,141,303,3,9)
    for x in range(341,360):
        for v in (313,314):c.set(x,140,v,'enir_marble_slab[type=bottom,waterlogged=true]')
    c.marker('t09_crypt','legacy_cache',350,141,302,reward=[('enir_fluted_pillar',12),('golden_apple',1)])
    c.waypoint('t09_crypt',350,141,309)
    for i,x in enumerate((344,356)):
        c.post('t09_moth_'+str(i),'bog_moth','t_grotto',(x,141,308),(333,140,301,367,147,317),
               patrol=(x,141,313))
    c.disc(350,150,334,13,M)
    c.disc(350,150,334,11,'enir_marble_slab[type=bottom,waterlogged=true]')
    c.disc(350,150,334,6,I)
    c.disc(350,151,334,5,'rooted_dirt')
    golden_tree(c,350,152,334)
    # Cascades stay inside individual catch basins, leaving every route dry.
    for u,v in ring(350,334,10,8,.5):
        band(c,u,150,v,1,2,I)
        band(c,u,152,v,0,2,P)
        band(c,u,154,v,1,1,M)
        c.set(u,154,v,'enir_marble_slab[type=bottom,waterlogged=true]')
        c.set(u,153,v,LIGHT)
    # A sloping upper aqueduct and a shaded arcade occupy the outside of the garden.
    for i,(u,v) in enumerate(ring(350,332,37,20,.5)):
        if abs(v-332)<5 or v<322 and abs(u-350)<24:continue
        pier(c,u,151,v,12 if i%4 else 17)
        if i%4==0:needle(c,u,168,v,3,9)
        for k in range(5):
            c.set(u+2,151+k,v,'azalea_leaves[persistent=true]')
    for x in range(327,375,9):
        lancet(c,x,151,354,3,11)
        c.set(x,160,354,'lantern[hanging=true]')
    for u,v in ((380,322),(387,336),(328,345),(361,348),(335,320)):
        for x in range(u-2,u+2):
            c.box(x,151,v,x,151,v+1,L)
            c.set(x,150,v+2,'moss_block')
            c.set(x,151,v+2,'azure_bluet')
    c.post('t09_porter','porter','t_fountain',(376,151,330),(363,150,315,390,156,350),
           patrol=(373,151,339),yaw=-90)
    c.post('t09_shuttle','shuttle_priest','t_fountain',(368,151,345),(362,150,320,383,156,350),yaw=180)
    c.post('t09_thunder','thunder_guard','t_thunder',(322,151,328),(309,150,319,335,157,345),
           patrol=(322,151,336),yaw=-90)
    c.waypoint('t09',350,151,348)
    c.waypoint('t09_exit',310,151,333)


def build(c):
    entrance(c)
    first_rise(c)
    fountain(c)
