"""T10–12 and the old-gallery descent B. One physical shaft has two separate entrances."""
from math import sin,cos,tau,pi,sqrt
from enir_fabric import (A,B,C,D,F,G,I,L,LIGHT,M,P,R,S,T,V,W,band,belvedere,cupola,
                         drum,hanging,lancet,lantern,needle,pier,ring,rose,stem,terrace,urn,viaduct)


def stairway(c):
    viaduct(c,(309,151,333),(280,156,333),6)
    viaduct(c,(280,156,333),(250,156,333),6)
    for x in (269,259):
        lancet(c,x,156,333,5,14,'z')
        for z in (327,339):hanging(c,x-1,167,z,6,'z')
    # Ascend west. Eight treads and a four-block landing per lightning cast.
    for n in range(3):
        x,y=250-n*12,156+n*8
        viaduct(c,(x,y,333),(x-8,y+8,333),6,20,pillars=False)
        viaduct(c,(x-8,y+8,333),(x-12,y+8,333),6,20,pillars=False)
        band(c,x-10,-18,333,3,y+21,D)
        for k in range(y,-16,-30):band(c,x-10,k,333,4,2,W)
        for z in (() if n==1 else (326,340)):
            pier(c,x-10,y+8,z,16,1)
            needle(c,x-10,y+24,z,3,12)
        # Offset screens have a clean line of sight around one end, never through the stone.
        dz=(0,1,-1)[n]
        c.box(x-10,y+8,331+dz,x-10,y+10,335+dz,V)
        c.box(x-11,y+8,331+dz,x-11,y+10,331+dz,M)
        c.box(x-10,y+11,331+dz,x-10,y+11,335+dz,I)
        c.set(x-10,y+12,333+dz,'lantern')
    c.post('t10_low','storm_priest','t_low_bolt',(241,164,335),(238,154,326,274,170,340),yaw=-90)
    c.waypoint('t10_mid',229,172,336)
    # Two routes branch off just above the second screen.
    c.box(227,172,327,230,174,327,A)
    c.box(227,172,339,230,174,339,A)
    viaduct(c,(228,172,327),(228,172,309),2,20)
    drum(c,228,172,302,8,60,6)
    for u,v in ring(228,302,6,8,.5):pier(c,u,172,v,9,0)
    cupola(c,228,181,302,8,7)
    c.marker('t10_votive','legacy_cache',228,172,300,reward=[('golden_carrot',4),('enir_inlay',6)])
    c.waypoint('t10_supply',228,172,302)
    viaduct(c,(214,180,333),(174,180,333),6)
    drum(c,153,180,333,22)
    rose(c,153,180,333,15)
    for u,v in ring(153,333,17,10,.5):
        if u>165 or v<321:continue
        pier(c,u,180,v,18)
        needle(c,u,198,v,3,14)
    viaduct(c,(153,180,311),(153,204,265),6)
    viaduct(c,(153,204,265),(153,204,254),6)
    for z,h in ((306,183),(290,191),(274,199)):
        for x in (146,160):
            pier(c,x,h-1,z,12)
            lantern(c,x,h+11,z)
        c.box(146,h+11,z-1,160,h+12,z+1,I)
        c.set(153,h+10,z,'lantern[hanging=true]')
    c.post('t10_high','storm_priest','t_high_bolt',(157,204,260),(146,187,253,162,209,301),yaw=0)
    c.waypoint('t10',214,180,333)


def old_tower(c):
    # The west stair departs from behind the central lightning screen. Golden strips face uphill.
    viaduct(c,(228,172,339),(228,154,359),2,24)
    drum(c,228,154,366,8,73,6)
    viaduct(c,(220,154,366),(182,130,366),3,26)
    drum(c,174,130,366,8,53,6)
    viaduct(c,(166,130,366),(121,103,366),2,20)
    drum(c,113,103,366,9,51,6)
    viaduct(c,(104,103,366),(85,86,366),2,20)
    viaduct(c,(85,86,366),(85,86,412),4,23)
    c.box(82,85,364,87,85,370,T)
    c.box(83,86,364,87,88,369,A)
    # The short broken ledge has an unbroken lower alternative, visible through the gaps.
    for x in (118,174,228):
        h={118:103,174:130,228:154}[x]
        for z in (361,371):
            u=x if x!=118 else 113
            pier(c,u,h,z,10,0)
            if z==361:
                c.box(u-3,h+10,z,u+3,h+10,z+10,I)
                c.box(u-4,h+11,z-1,u+4,h+11,z+11,'belurat_roof_slab')
                hanging(c,u,h+9,z,5,'x','blue_wool')
    for j,x in enumerate(range(173,219,3)):
        h=130+round((x-173)*.54)
        c.box(x,h-4,359,x+1,h-1,361,B)
        c.box(x,h-1,359,x+1,h-1,361,C)
        c.box(x,h-5,360,x+1,h-4,364,D)
    c.box(169,129,359,176,129,364,B)
    c.box(215,153,359,225,153,364,B)
    c.marker('t_b_vantage','legacy_cache',195,141,360,reward=[('belurat_cornice',12),('emerald',2)])
    c.box(194,140,359,197,140,361,C)
    c.box(194,140,362,196,140,364,C)
    c.box(194,141,362,196,144,364,A)
    for v in (375,388,404):
        lancet(c,85,86,v,4,10,'x',3,C,B)
        hanging(c,80,95,v+3,5,'x','blue_wool')
    drum(c,85,86,428,18,-14,10)
    rose(c,85,86,428,12,S,C)
    for u,v in ring(85,428,14,12,.5):
        pier(c,u,86,v,13,1,B)
    cupola(c,85,99,428,15,11,'belurat_roof',5)
    for x in (73,97):
        for z in (423,434):urn(c,x,86,z)
    for x in (80,90):lantern(c,x,86,435,2)
    c.marker('t_b_lift','legacy_lift',91,86,432,target=(145,204,218),yaw=180,flag='t_b_lift')
    c.marker('t_b_sanctum','legacy_lift',80,86,432,target=(435,36,578),flag='t_hidden')
    c.post('t_b_jar','well_beetle','t_old_tower',(93,86,422),(75,85,417,97,90,436),yaw=85)
    c.waypoint('t_b',85,86,428)


def shaft(c):
    x,z=153,215
    drum(c,x,204,z,40,-20,24)
    rose(c,x,204,z,31)
    # The outside is a pair of braided ribbons; the inside is open to the sky through a lantern.
    for y in range(204,306):
        q=y-204
        if 35<=q<=43 or 77<=q<=83:
            c.disc(x,y,z,40 if q%4 else 42,I if q%4 else M,inner=36)
        for i in range(8):
            t=tau*i/8+.011*q
            a=round(37*cos(t))
            b=round(37*sin(t))
            band(c,x+a,y,z+b,2,1,W if i%2 else M)
            c.set(x+round(40*cos(t)),y,z+round(40*sin(t)),I)
    # A band of carved columns frames the different elevations of the two openings.
    for i,(u,v) in enumerate(ring(x,z,33,24,.5)):
        pier(c,u,204,v,35)
        pier(c,u,246,v,36)
        pier(c,u,288,v,18)
        if i%2:
            needle(c,u,306,v,5,18+3*(i%3))
            hanging(c,u,280,v+2,17,'x','white_wool')
    for k in range(4):
        c.disc(x,305+k,z,36+k%2,M if k%2 else I,inner=19)
    cupola(c,x,309,z,36,29,'belurat_roof',9)
    for u,v in ring(x,z,10,8,.5):
        pier(c,u,337,v,16,0)
    c.disc(x,353,z,13,I)
    needle(c,x,354,z,12,39)
    # One fluted gold spindle runs all the way up. The gallery leaves a radial void around it.
    for h in range(204,330):
        r=5 if h%13 else 6
        c.disc(x,h,z,r,P if h%13 else I,inner=3)
        for k in range(4):
            t=k*pi/2+h*.055
            u,v=round(5*cos(t)),round(5*sin(t))
            band(c,x+u,h,z+v,1,1,C)
            if h%8==0:c.set(x+u,h,z+v,LIGHT)
    # Real spiral on the west side. The gap between the two tiers is crossed outside on the roofs.
    for i in range(145):
        t=pi/2+pi*i/144
        u=x+round(22*cos(t))
        v=z+round(22*sin(t))
        y=204+i//18
        band(c,u,y-3,v,3,2,W)
        band(c,u,y-1,v,3,1,M)
        if i%2==0:
            for radius in (18,26):
                c.set(x+round(radius*cos(t)),y,z+round(radius*sin(t)),I if i%12==0 else L)
    for h in range(243,246):
        c.disc(x,h,z,40,I if h==243 else M,inner=15)
    c.disc(x,246,z,16,L,inner=15)
    c.disc(x,245,z,23,I,inner=22)
    for u,v in ring(x,z,16,16):
        lantern(c,u,246,v,2)
    # Lower south door, narrow north roof access and the east high window.
    c.box(147,204,243,159,216,257,A)
    lancet(c,x,204,252,5,16,depth=3)
    c.box(148,210,173,158,224,191,A)
    c.box(148,209,173,158,211,191,M)
    c.box(188,246,195,198,260,213,A)
    lancet(c,189,246,202,5,15,'z',3)
    c.box(174,246,171,182,256,192,A)
    c.box(174,245,179,182,245,192,M)
    c.box(149,212,188,157,218,191,A)
    lancet(c,x,212,177,4,14,depth=2)
    for u in (147,159):hanging(c,u,224,176,9,'x','yellow_wool')
    c.marker('t11_rest','legacy_rest',143,204,215,target=(145,204,218),yaw=0,
             title=('螺旋塔','Spiral Rise'))
    c.marker('t11_tower','legacy_lift',146,204,211,target=(85,86,428),requires=['t_b_lift'])
    c.safe((128,201,199,182,208,239))
    c.waypoint('t11',153,204,229)
    c.waypoint('t11_roof',153,212,174)
    c.waypoint('t11_upper',176,246,208)


def rooftops(c):
    viaduct(c,(153,212,174),(153,218,137),4,32)
    terrace(c,153,218,117,20,20)
    terrace(c,218,228,95,27,28)
    viaduct(c,(173,218,117),(191,228,117),5)
    terrace(c,284,228,95,30,19)
    viaduct(c,(245,228,95),(254,228,95),5,pillars=False)
    # The two gables leave flat eaves and climbable pitched sides beside a paved ridge.
    for x,y,z,r,d in ((153,218,117,20,19),(218,228,95,26,16),(284,228,95,29,18)):
        for side in (-1,1):
            for t in range(d-6):
                row=z+side*(d-1-t)
                h=y-1+min(t,(d-7)//2)-max(0,t-(d-7)//2)
                c.box(x-r+1,y-1,row,x+r-1,h,row,'belurat_roof')
                if t<(d-7)//2:
                    c.box(x-r+1,h,row,x+r-1,h,row,'belurat_roof_stairs[facing='+('north' if side>0 else 'south')+']')
            for u in (x-r+4,x,x+r-4):
                v=z+side*(d-5)
                band(c,u,y-1,v,1,11,M)
                band(c,u,y+9,v,2,1,I)
                band(c,u,y+10,v,1,2,'belurat_roof')
                c.set(u,y+12,v,LIGHT)
        for j in (-4,4):
            c.box(x-r+1,y-1,z+j,x+r-1,y-1,z+j,I)
    c.box(149,218,121,157,229,137,A)
    c.box(149,217,121,157,217,137,T)
    c.box(211,228,98,222,240,120,A)
    c.box(211,227,98,222,227,120,T)
    c.box(197,228,116,211,231,118,A)
    for x,z in ((201,101),(211,89),(231,101),(259,90),(271,99),(293,91),(306,97)):
        pier(c,x,228,z,9,0,B)
        band(c,x,237,z,1,1,C)
    for x in (206,231,273):
        c.box(x,228,96,x+3,230,97,V)
        c.box(x,231,96,x+3,231,97,I)
    c.post('t12_dusk','tile_crow','t_roof',(207,228,91),(193,227,88,237,238,108),yaw=0)
    c.post('t12_dawn','tile_crow','t_roof',(218,228,99),(193,227,88,237,238,108),yaw=90)
    c.post('t12_shuttle','shuttle_priest','t_roof',(238,228,94),(211,227,90,244,233,105),yaw=90)
    c.post('t12_frost','frost_guard','t_ridge',(283,228,93),(259,227,86,305,233,102),
           yaw=90,patrol=(291,228,93))
    # A perpendicular return bridge. The high window looks directly down onto the gold spindle.
    c.box(294,228,98,302,244,114,A)
    c.box(294,227,98,302,227,114,M)
    viaduct(c,(298,228,114),(298,237,137),4)
    drum(c,298,237,151,14,0,8)
    viaduct(c,(284,237,151),(194,246,151),4,32)
    drum(c,178,246,151,16,0,8)
    viaduct(c,(178,246,167),(178,246,181),4,pillars=False)
    for x,z,h in ((298,151,237),(178,151,246)):
        for u,v in ring(x,z,10,8,.5):
            if abs(u-x)<5 or abs(v-z)<4:continue
            pier(c,u,h,v,9)
            needle(c,u,h+9,v,3,9)
    c.waypoint('t12',289,228,95)
    c.waypoint('t12_return',178,246,179)


def build(c):
    stairway(c)
    old_tower(c)
    shaft(c)
    rooftops(c)
