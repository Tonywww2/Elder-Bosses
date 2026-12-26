"""T06 · The two Belurat causeways reunite under a defunct bell and a dead thorn tree."""
from random import Random
from math import sin, cos, tau

from enir_fabric import (A,B,C,D,F,G,I,L,LIGHT,M,P,R,S,T,V,W,band,drum,
                         hanging,lancet,lantern,pier,ring,rose,stem,viaduct)
from city import line


def limestone(c,rng):
    # Columns sharing a tilted bedding plane, with pockets of oxide and broken upper ledges.
    massifs=((741,581,86,75,98,0),(811,551,44,60,126,1),(819,619,29,40,110,2),
             (765,507,41,30,110,3),(704,514,23,32,75,5),(745,662,45,32,97,1),
             (685,629,36,27,74,7),(618,577,52,59,81,9),(628,464,39,36,82,7),
             (572,643,49,44,52,3),(534,706,29,27,65,7),(691,696,21,23,33,4))
    for x,z,w,d,height,phase in massifs:
        for off in range(-d,d,3):
            for run in range(-w,w,3):
                t=(run/w)**2+(off/d)**2
                t+=.12*sin(off*.13+phase)*cos(run*.16+phase)+.1*sin(run*.17)+rng.uniform(-.018,.018)
                if t>1:continue
                u,v=x+run,z+off
                h=height-2*int(t**2*height/3)-rng.randint(0,2)
                if (u<796 and 540<v<622):h=min(99,h)
                oxide=sin(.15*u+phase)+sin(.08*v+phase)
                surface='moss_block' if oxide>.2 else 'grass_block' if oxide>-.7 else 'rooted_dirt'
                c.box(u,-28,v,u+2,h-4,v+2,'tuff' if oxide>.65 else 'stone')
                c.box(u,h-3,v,u+2,h-1,v+2,'dripstone_block' if oxide<-.7 else 'granite')
                c.box(u,h,v,u+2,h,v+2,surface)
                c.box(u+1,h+1,v,u+2,h+1,v+1,surface)
                for j in range(-9,h-6,23):
                    c.box(u,j,v,u+2,j+1,v+2,'dripstone_block' if j<40 else 'terracotta')
                if surface in ('grass_block','moss_block') and rng.random()<.7:
                    c.set(u+1,h+2,v+1,rng.choice(('red_tulip','orange_tulip','poppy','fern','moss_carpet')))
    for x,y,z,r in ((818,121,556,7),(802,99,597,5),(746,95,646,8),(765,99,503,5),(701,58,519,4)):
        # Clumps of pale, unopened flower buds grow from the cliff away from the route.
        for x0,z0 in ring(x,z,r+2,4):
            c.box(x0-1,y-30,z0-1,x0+1,y+5,z0+1,'dark_oak_wood')
            for k in range(10):
                size=max(0,3-abs(k-3)//2)
                c.disc(x0,y+k+4,z0,size,'red_terracotta' if k<5 else 'pink_terracotta')
                if size:c.set(x0+size,y+k+4,z0,'white_terracotta')


def steps(c):
    viaduct(c,(510,44,660),(556,60,660),4,warm=True)
    viaduct(c,(568,60,648),(568,75,605),4,warm=True)
    viaduct(c,(490,90,444),(620,90,444),5,warm=True)
    viaduct(c,(620,90,444),(620,90,578),5,warm=True)
    viaduct(c,(641,90,580),(681,104,580),5,warm=True)
    for u,h,v,r in ((568,60,660,15),(568,75,591,17),(620,90,444,15),(620,90,580,21)):
        drum(c,u,h,v,r,h-39,8)
        c.disc(u,h-1,v,r-1,S)
        rose(c,u,h,v,r-3,'belurat_tiles',C)
        c.box(u-r+3,h,v-r+3,u+r-3,h+3,v+r-3,A)
        for x,z in ring(u,v,r-3,4,.5):lantern(c,x,h,z)
    c.box(584,75,587,601,94,595,A)
    viaduct(c,(584,75,591),(601,90,591),4,warm=True)
    # Turn back from the last crossing for a view of the stage through a screen of drying petals.
    for k in range(4):
        x=517+27*k
        lancet(c,x,90,444,4,12,'z',2,C,B)
        hanging(c,x-1,100,438,7,'z','blue_wool')
        hanging(c,x+2,100,450,7,'z','blue_wool')
    for v in (470,498,526,552):
        for s in (-1,1):
            pier(c,620+6*s,90,v,12 if (s+v)%5 else 8,1,B)
        c.box(614,102,v-1,626,103,v+1,B)
        c.box(613,104,v-2,627,104,v+2,C)
        c.box(620,99,v,620,101,v,'chain')
        c.set(620,98,v,'lantern[hanging=true]')
    for u,v,h in ((568,660,60),(568,591,75),(620,580,90)):
        for dx in (-5,-4,4,5):
            c.box(u+dx,h-1,v-3,u+dx,h-1,v+3,'moss_block')
            for j in range(-3,4,2):c.set(u+dx,h,v+j,'red_tulip')
    c.marker('t_causeway_votive','legacy_cache',567,60,667,reward=[('bread',4),('belurat_rosette',5)])
    c.waypoint('t_causeway',620,90,580)


def withered(c):
    wood='dark_oak_wood'
    bark='blackstone'
    # A thick contorted trunk breaks one side of an otherwise symmetric bell frame.
    for i in range(34):
        r=max(1,5-i//7)
        u=772+round(3*sin(i/7))
        v=575+round(2*sin(i/5))
        c.disc(u,104+i,v,r,wood)
        for x,z in ring(u,v,r,5,i*.025):c.set(x,104+i,z,bark)
    rng=Random(1218)
    for k in range(13):
        a=k*tau/13
        length=rng.randrange(13,29)
        dx,dz=round(cos(a)*length),round(sin(a)*length)
        start=122+k%5*3
        head=(772+dx,start+rng.randint(10,22),575+dz)
        mid=(774+dx//2,start+4,575+dz//2)
        stem(c,[(772,start,575),mid,head],1,wood)
        stem(c,[mid,(mid[0]-dz//4,start+12,mid[2]+dx//4),(mid[0]-dz//3,start+16,mid[2]+dx//3)],0,bark)
        for j in (-1,1):
            stem(c,[head,(head[0]+j*3,head[1]+4,head[2]+dz//3),
                    (head[0]+j*8,head[1]+6,head[2]+dz//2)],0,bark)
        if dx>0 or dz<-6:
            stem(c,[(772,110,575),(772+dx//3,107,575+dz//3),(772+dx,103,575+dz)],1,wood)
    # Three bundles are physical, removable thorn barriers. The frame and dead tree stay in view.
    for j in (-1,1):
        c.gate('t_spur_'+('l' if j<0 else 'r'),['t_burn'],
               (764+j*3,104,577,765+j*3,112,578))
    c.gate('t_bough',['t_burn'],(759,113,577,771,114,579))
    for x in (752,767):
        for z in (563,589):
            pier(c,x,104,z,24,1,B)
            c.box(x-2,128,z-2,x+2,129,z+2,C)
        c.box(x-1,128,563,x+1,130,589,'dark_oak_wood')
    c.box(752,127,575,768,128,577,'dark_oak_wood')
    c.box(758,121,575,760,126,577,'chain')
    for dy,r,b in ((120,2,C),(119,3,'cut_copper'),(118,3,'cut_copper'),(117,3,'cut_copper'),
                   (116,4,C),(115,4,'cut_copper')):
        c.disc(759,dy,576,r,b,inner=max(0,r-2))
    c.set(759,116,576,LIGHT)
    c.disc(761,103,580,4,'polished_blackstone_bricks')
    c.disc(761,103,580,3,'magma_block',inner=3)
    rose(c,761,104,580,3,'cut_copper',R)


def abbey(c,rng):
    for h in range(99,104):
        c.disc(742,h,577,61,W if h<103 else 'belurat_tiles',44)
    c.disc(742,103,577,60,C,43,inner=58)
    for u,v in ring(742,577,55,16,.25):
        # Northeast side swallowed by limestone.
        v=577+round((v-577)*.73)
        if abs(v-580)<8:continue
        if u>733 and v<563:continue
        height=rng.randrange(6,21)
        pier(c,u,104,v,height,1,B)
        c.box(u-1,104+height,v-1,u+1,104+height,v+1,'moss_block')
        c.set(u,105+height,v,'poppy')
    # The ridge is visibly eroded on the outer ledge. Keep a 5-wide dry walk around each bath.
    for u in range(698,793):
        for v in range(538,617):
            if rng.random()>.07 or c.get(u,103,v)!='belurat_tiles':continue
            c.set(u,103,v,rng.choice((B,W,'cracked_divine_flagstone','mud_bricks')))
    for v in (570,590):
        for x in range(705,735,8):
            c.box(x,103,v-2,x+5,103,v+2,'belurat_brick_slab[type=bottom,waterlogged=true]')
            c.box(x,103,v+3,x+4,103,v+4,'moss_block')
            for k in (0,1,3,4):c.set(x+k,104,v+3,'poppy')
    c.box(697,103,579,761,103,581,S)
    for x in range(705,738,4):c.set(x,103,580,R)
    # Broken narthex with an exposed window and two flanking aisles.
    for x,h in ((715,13),(734,18),(746,10)):
        lancet(c,x,104,580,4,h,'z',2,C,B)
        for j in (-1,1):
            lancet(c,x,104,580+j*11,2,h-4,'z',2,C,B)
            if h>=13:hanging(c,x-1,h+100,580+j*6,h//2,'z','red_wool')
    for z in (563,597):
        c.box(714,104,z,747,109,z+1,B)
        for x in range(719,747,7):lancet(c,x,105,z,2,7,'x',2,C,B)
        for x in (713,728,747):pier(c,x,104,z,12,1,P)
    for z in (573,587):
        c.box(724,104,z,730,106,z,B)
        c.box(724,107,z,730,107,z,C)
    # Altar at the foot. A side opening looks over the entire outgoing path.
    withered(c)
    c.marker('t06_fire','thorn_seal',762,104,580,flag='t_burn')
    for x in (759,765):lantern(c,x,104,583)
    for x in range(729,765):
        c.set(x,103,555,C)
    c.box(737,103,546,741,103,562,'belurat_tiles')
    lancet(c,739,104,551,4,12,'x',3,I,M)
    c.gate('t_ridge_door',['t_burn'],(735,104,553,743,110,553))
    c.marker('t06_crossing','belurat_gateway',739,104,549,target=(700,125,380),yaw=90,requires=['t_burn'])
    c.marker('t06_rest','legacy_rest',750,104,559,target=(749,104,556),yaw=90,
             title=('东岭花蕾遗址','Bud Ruins of the Eastern Ridge'))
    c.waypoint('t06',761,104,580)
    c.waypoint('t06_door',739,104,550)
    for n,z in enumerate((577,583)):
        c.post('t_ledge_'+str(n),'bog_moth','t_ledge',(710,104,z),(698,102,571,717,110,589),
               yaw=90,patrol=(705,104,z))
    box=(720,103,568,747,109,591)
    c.post('t_apse','shuttle_priest','t_apse',(741,104,581),box,yaw=90)
    c.post('t_apse_moth','bog_moth','t_apse',(728,104,575),box,yaw=90,patrol=(723,104,575))


def build(c):
    rng=Random(418)
    limestone(c,rng)
    abbey(c,rng)
    steps(c)
