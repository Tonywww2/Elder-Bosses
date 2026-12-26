"""T15–16 · Trial rotunda, bypass, lift and landing. T17 is an actual StructureStart."""
from math import sin,cos,tau
from enir_fabric import (A,B,C,D,F,G,I,L,LIGHT,M,P,R,S,T,V,W,band,belvedere,cupola,
                         drum,hanging,lancet,lantern,needle,pier,ring,rose,stem,terrace,urn,viaduct)


def rotunda(c):
    x,z=542,290
    drum(c,x,286,z,32,-12,24)
    for y in range(286,309):
        c.disc(x,y,z,31,M if y%8 else I,inner=29)
    for u,v in ring(x,z,30,24,.5):
        pier(c,u,286,v,23,1)
    for i,(u,v) in enumerate(ring(x,z,21,16,.5)):
        pier(c,u,286,v,19,1)
        if i%2:
            hanging(c,u+2,301,v,9,'z','white_wool')
        else:
            hanging(c,u-2,301,v,9,'z','light_gray_wool')
    for k in range(4):
        c.disc(x,305+k,z,23+2*k,I if k%2 else M,inner=18)
    cupola(c,x,309,z,31,15,'belurat_roof',11)
    for u,v in ring(x,z,32,12,.5):
        pier(c,u,297,v,12,1)
        needle(c,u,309,v,4,12)
    for u in (511,572):
        c.box(u-2,286,285,u+3,297,295,A)
        lancet(c,u,286,290,4,12,'z',3)
    c.disc(x,285,z,16,I)
    c.disc(x,285,z,15,'sandstone')
    c.disc(x,285,z,13,'sand')
    for i,(u,v) in enumerate(ring(x,z,14,10)):
        c.set(u,285,v,'chiseled_sandstone')
    for v in (282,298):
        c.box(523,286,v-2,524,289,v+2,V)
        c.box(523,290,v-2,524,290,v+2,I)
        c.box(561,286,v-2,562,289,v+2,V)
        c.box(561,290,v-2,562,290,v+2,I)
    c.box(552,286,286,554,286,294,L)
    c.box(552,286,287,554,286,293,S)
    # A pair of independently latched arcades. No lock on the centreline.
    for j,offset in enumerate((-1,1)):
        v=290+23*offset
        suffix=('n','s')[j]
        c.box(542,286,290+17*offset,543,294,290+29*offset,M)
        lancet(c,542,286,v,3,9,'z',2)
        c.gate('t_aisle_'+suffix,['t_aisle_'+suffix],(542,286,v-3,542,292,v+3))
        c.marker('t_pin_'+suffix,'legacy_latch',539,286,v+offset,flag='t_aisle_'+suffix)
        c.waypoint('t_aisle_'+suffix,546,286,v+2*offset)
        for xx in (533,550):
            lantern(c,xx,286,v,2)
    bounds=(529,284,277,555,292,303)
    c.post('t_sand_lord','beam_captain','t_sand',(542,286,290),bounds,yaw=90,once=True)
    c.post('t_sand_bearer','porter','t_sand',(536,286,298),bounds,yaw=90,patrol=(542,286,298),once=True)
    c.post('t_sand_priest','shuttle_priest','t_sand',(553,287,290),bounds,yaw=90,once=True)
    c.marker('t_sand_cache','legacy_cache',567,286,284,requires=['t_sand_clear'],
             reward=[('golden_apple',2),('enir_inlay',20),('emerald',4)])
    c.waypoint('t15',542,286,290)


def cradle(c):
    # The approach turns north around the lift courtyard. The upper door opens onto the first step.
    viaduct(c,(574,286,290),(600,286,290),5,26)
    drum(c,616,286,290,17,-18,12)
    viaduct(c,(616,286,273),(616,286,263),5,22)
    drum(c,616,286,249,15,-18,12)
    for x,z in ((625,299),(608,300),(627,282),(607,282)):
        pier(c,x,286,z,14)
        needle(c,x,300,z,3,11)
    for u,v in ring(616,249,12,12,.5):
        if abs(u-616)<5:continue
        pier(c,u,286,v,51)
        for k in range(296,335,12):band(c,u,k,v,2,1,I)
    for h in range(289,337):
        if h%11:continue
        c.disc(616,h,249,14,I,inner=10)
        c.disc(616,h+1,249,14,M,inner=10)
    for u,v in ring(616,249,6,8,.5):
        c.box(u,286,v,u,336,v,'chain')
        for h in range(290,337,12):c.set(u,h,v,LIGHT)
    rose(c,616,286,249,8,'cut_copper',C)
    c.marker('t15_rise','legacy_lift',616,286,248,target=(616,338,248),yaw=180)
    c.waypoint('t15_bell',616,286,250)
    # Leave every voxel in the v14 template envelope to the original arena placer.
    for h in range(334,338):
        c.disc(616,h,249,15,I if h==335 else W)
    c.box(601,336,233,631,337,252,M)
    c.box(609,337,233,623,337,252,T)
    c.box(614,337,233,618,337,252,I)
    for u in (601,630):
        c.box(u,338,233,u+1,346,258,V)
        for v in (235,244,255):
            pier(c,u,338,v,14,1)
            needle(c,u,352,v,3,10)
    for x in (606,626):
        for z in (239,255):lantern(c,x,338,z,4)
    lancet(c,616,338,240,7,17,'x',2)
    rose(c,616,338,249,7)
    c.marker('t16_lower','legacy_lift',616,338,252,target=(616,286,251),yaw=0)
    c.marker('t16_rest','legacy_rest',609,338,244,target=(616,338,244),
             title=('神之门南阶','Divine Gate Front Staircase'))
    c.marker('t16_home','legacy_return',624,338,244)
    c.marker('t16_offering','legacy_cache',607,338,236,reward=[('rune_fragment',1)])
    c.waypoint('t16',616,338,233)
    c.safe((600,333,232,633,365,270))
    c.safe((530,316,26,702,419,232))


def foundation(c):
    # Hollow base under the whole arena so it sits on an architectural mass rather than the void.
    drum(c,616,316,136,87,-24,32)
    for i,(u,v) in enumerate(ring(616,136,90,24,.5)):
        if v>214:continue
        # Alternating depth gives the summit a stepped profile. Inner ribs carry the top slab.
        h=295-13*(i%3)
        r=7+2*(i%2)
        drum(c,u,h,v,r,64,6)
        stem(c,[(u,h-2,v),(u+(616-u)//10,308,v+(136-v)//10)],2,M)
        needle(c,u,h,v,r//2,12)
        for k in (73,161,235):
            stem(c,[(u,k,v),(u+(616-u)//4,k-28,v+(136-v)//4)],2,D)
            stem(c,[(u,k+4,v),(u+(616-u)//4,k-24,v+(136-v)//4)],0,W)
    c.box(601,309,218,631,315,232,D)
    for x in (604,628):
        c.box(x-2,65,222,x+2,314,230,W)
        for h in range(90,310,22):band(c,x,h,226,4,2,I)
    c.box(599,313,220,633,315,232,V)


def build(c):
    foundation(c)
    rotunda(c)
    cradle(c)
