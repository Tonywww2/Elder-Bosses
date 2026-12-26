"""T13–14. Windward bridge and workshop D, then the narrow antechamber."""
from enir_fabric import (A,B,C,D,F,G,I,L,LIGHT,M,P,R,S,T,V,W,band,belvedere,cupola,
                         drum,hanging,lancet,lantern,needle,pier,ring,rose,stem,terrace,urn,viaduct)


def pass_bridge(c):
    viaduct(c,(192,246,202),(243,246,202),5,25)
    terrace(c,254,246,202,11,11)
    viaduct(c,(265,246,202),(290,246,202),5,25)
    viaduct(c,(290,246,202),(314,258,202),5,25)
    # Small hoops close to the window gradually open up into the exposed plaza.
    for i,x in enumerate((207,224,242,268,285)):
        lancet(c,x,246,202,4,12+i,'z',2)
        for z in (197,207):hanging(c,x-1,252+i,z,5,'z','light_gray_wool')
    c.box(252,245,208,256,245,209,'iron_bars[east=true,west=true,north=true,south=true]')
    c.box(252,234,209,256,245,219,A)
    c.box(252,234,208,256,244,208,M)
    c.box(252,234,209,256,245,209,'ladder[facing=south]')
    c.box(251,246,209,251,249,213,I)
    c.box(257,246,209,257,249,213,I)
    c.box(252,233,209,256,233,221,T)
    viaduct(c,(254,234,219),(254,234,237),4)
    # A slim, sunken window reveals a passage between the posts.
    c.box(250,234,215,250,236,231,'iron_bars[north=true,south=true]')
    c.box(258,234,215,258,236,231,'iron_bars[north=true,south=true]')
    c.waypoint('t_d_top',254,246,207)
    c.waypoint('t_d_stair',254,234,213)


def storeroom(c):
    terrace(c,254,234,255,18,18)
    for z in (238,272):
        c.box(237,234,z,271,244,z,B)
        for x in (241,254,267):
            lancet(c,x,234,z,3,8,'x',2)
    for x in (237,270):
        c.box(x,234,238,x,244,272,S)
        for z in (242,255,268):lancet(c,x,234,z,3,8,'z',2)
    # Crates and carved kite ribs with two-colour cloth hung on a continuous rack.
    for x in (244,249,259,264):
        for z in (244,259):
            c.box(x,234,z,x+1,236,z+7,'spruce_planks')
            for j in (0,7):c.box(x,234,z+j,x+1,240,z+j,'stripped_spruce_log')
            for k in range(1,7):
                c.set(x,237,z+k,'white_wool' if (x+k)%3 else 'light_blue_wool')
                if k%2:c.set(x+1,237,z+k,'spruce_fence')
            c.box(x,240,z,x+1,240,z+7,'stripped_spruce_log[axis=z]')
    for z in range(241,272,6):
        c.box(235,244,z,273,244,z,'stripped_spruce_log[axis=x]')
        c.box(254,241,z,254,243,z,'chain')
        c.set(254,240,z,'lantern[hanging=true]')
    for q in range(8):
        c.box(235+2*q,245+q,236,273-2*q,245+q,274,'belurat_roof')
        if q>0:c.box(237+2*q,245+q,238,271-2*q,245+q,272,A)
    c.box(250,253,237,258,253,273,I)
    c.post('t_d_worker','porter','t_workshop',(246,234,253),(239,233,241,269,242,270),yaw=180,
           patrol=(246,234,257))
    c.marker('t_d_kite','legacy_cache',243,234,269,reward=[('white_wool',8),('feather',6),('enir_inlay',8)])
    c.waypoint('t_d',254,234,255)
    viaduct(c,(272,234,255),(356,234,255),4,28)
    for x in (284,309,334):
        for z in (251,259):
            pier(c,x,234,z,10,0)
        c.box(x,243,251,x,243,259,I)
        hanging(c,x-1,242,251,6,'z','white_wool')
    drum(c,365,234,255,10,0,8)
    viaduct(c,(365,234,245),(365,234,219),4)
    # Release a real ladder from the workshop end to come up behind the sentry.
    c.box(362,232,208,368,233,220,T)
    c.box(362,234,207,368,257,207,P)
    c.box(363,234,208,367,259,211,A)
    c.box(364,234,208,366,257,208,'ladder[facing=south]')
    c.gate('t_d_hatch',['t_d_hatch'],(363,234,209,367,238,209))
    c.marker('t_d_latch','legacy_latch',362,234,213,flag='t_d_hatch')
    c.waypoint('t_d_rear',365,234,212)


def wind(c):
    drum(c,340,253,202,29)
    for h in range(253,258):
        c.disc(340,h,202,25,I if h%3 else W)
    rose(c,340,258,202,24)
    for x in (321,343,359):
        for s in (-1,1):
            z=202+(5 if x==343 else 10)*s
            pier(c,x,258,z,23 if x==343 else 16,1)
            h=281 if x==343 else 274
            needle(c,x,h,z,3,15)
            # A wind-blown, forked pennant streams west, independent of the main line.
            for i in range(1,12):
                u=x-1-i
                y=h-1-(i//5)
                c.box(u,y-3,z,u,y,z,'white_wool')
                c.set(u,y-1,z,C if i<10 else A)
    for u,v in ring(340,202,23,20,.5):
        if abs(v-202)<9:continue
        lantern(c,u,258,v,2)
    for z in (176,228):
        dz=1 if z<202 else -1
        c.box(338,253,z+dz,342,257,z+dz,'ladder[facing='+('north' if dz==1 else 'south')+']')
    c.post('t13_pennant','wind_guard','t_gate',(336,258,199),(314,257,184,362,264,220),
           patrol=(336,258,205),yaw=90)
    c.waypoint('t13',340,258,202)
    viaduct(c,(364,258,202),(387,264,202),5,28)
    c.box(363,257,204,367,257,207,I)
    c.box(363,258,204,367,262,207,A)
    drum(c,402,264,202,15)
    viaduct(c,(402,264,217),(402,280,251),5)
    drum(c,402,280,266,15)
    viaduct(c,(417,280,266),(421,280,266),5,pillars=False)
    for u,v,y in ((402,202,264),(402,266,280)):
        for a,b in ring(u,v,11,8,.5):
            if abs(b-v)<5 or abs(a-u)<5:continue
            pier(c,a,y,b,12)
            needle(c,a,y+12,b,3,9)


def chamber(c):
    terrace(c,447,280,266,26,15)
    for s in (-1,1):
        z=266+s*12
        c.box(422,280,z,471,287,z+1,M)
        for x in range(426,468,7):
            lancet(c,x,280,z,2,8)
            c.box(x-2,280,z,x+2,284,z,'tinted_glass')
        for x in (426,436,447,458,467):
            pier(c,x,280,266+s*8,8,0)
            urn(c,x,280,266+s*6,'white_terracotta',1)
    for x in (422,470):
        c.box(x,280,254,x+1,287,278,V)
        lancet(c,x,280,266,3,9,'z')
    c.box(420,287,252,473,288,280,D)
    c.box(420,289,252,473,289,280,I)
    c.box(424,287,266,468,289,266,'white_stained_glass')
    for x in range(425,469,5):
        c.box(x,286,255,x,286,277,P+'[axis=z]')
        c.set(x,285,266,'lantern[hanging=true]')
    for x in (428,461):
        for v in (259,273):
            c.box(x,280,v,x+4,280,v,'enir_marble_slab[type=bottom,waterlogged=true]')
    rose(c,447,280,266,6)
    c.marker('t14_rest','legacy_rest',447,280,263,target=(447,280,266),yaw=-90,
             title=('净身厅前室','Cleansing Chamber Anteroom'))
    c.waypoint('t14',447,280,266)
    c.safe((419,275,250,475,293,281))
    # A right-angled vestibule reveals the sand only after the rest point.
    viaduct(c,(473,280,266),(484,280,266),4,24)
    viaduct(c,(484,280,266),(484,286,290),4,24)
    viaduct(c,(484,286,290),(511,286,290),5,25)
    for x,y,z in ((484,280,266),(484,286,290)):
        c.deck(x,y,z,5,5,M)
        c.box(x-4,y,z-4,x+4,y+3,z+4,A)
    c.box(478,280,259,490,290,260,V)
    c.box(490,280,260,491,290,276,V)
    lancet(c,497,286,290,4,11,'z',3)


def build(c):
    pass_bridge(c)
    wind(c)
    storeroom(c)
    chamber(c)
