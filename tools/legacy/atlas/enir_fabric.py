"""Architectural vocabulary of the high city. Measurements are in walkable blocks."""
from math import cos, sin, tau, sqrt, pi
from city import line

M = 'enir_marble'
I = 'enir_inlay'
P = 'enir_fluted_pillar'
L = 'enir_marble_slab'
F = 'divine_foundation'
D = 'divine_masonry'
W = 'weathered_divine_stone'
T = 'divine_flagstone'
V = 'root_relief_stone'
S = 'belurat_sandstone'
R = 'belurat_rosette'
B = 'belurat_bricks'
A = 'air'
C = 'belurat_cornice'
G = 'yellow_terracotta'
LIGHT = 'ochre_froglight'
DARK = 'polished_blackstone_bricks'
STEPS = {(1,0):'east',(-1,0):'west',(0,1):'south',(0,-1):'north'}


def ring(x,z,r,n,turn=0):
    for k in range(n):
        angle=tau*(k+turn)/n
        yield x+round(r*cos(angle)),z+round(r*sin(angle))


def band(c,x,y,z,r,h,b):
    c.box(x-r,y,z-r,x+r,y+h-1,z+r,b)


def stem(c, points, r=0, wood=P):
    for a,b in zip(points,points[1:]):
        for x,y,z in line(a,b):
            band(c,x,y-r,z,r,1+2*r,wood)


def pier(c,x,y,z,h,r=1,body=P):
    """Stepped plinth, fluted shaft, three capital courses."""
    band(c,x,y,z,r,h,body)
    for k,d,n,b in ((0,1,1,I),(1,1,1,M),(2,0,1,I),(h-4,0,1,I),(h-2,1,1,I),(h-1,1,1,M)):
        band(c,x,y+k,z,r+d,n,b)
    if r:
        for a,b in STEPS:
            c.box(x+a*r,y+2,z+b*r,x+a*r,y+h-4,z+b*r,V)
            c.set(x+a*(r+1),y+h-2,z+b*(r+1),R)


def needle(c,x,y,z,r,h,patina=G):
    """Tapered metallic finial. Keep the lower half steep to break the drum silhouette."""
    for k in range(h):
        d=max(0,round(r*(1-k/h)**1.55))
        c.disc(x,y+k,z,d,I if k%9==0 else patina,inner=max(0,d-2))
        if d>0:
            for dx,dz in STEPS:
                c.set(x+dx*d,y+k,z+dz*d,C)
    c.set(x,y+h,z,LIGHT)
    c.box(x,y+h+1,z,x,y+h+2,z,I)
    c.set(x,y+h+3,z,'lightning_rod')


def drum(c,x,y,z,r,base=-18,bays=12):
    """Hollow, splayed masonry footing, solid only at the deck and the foot."""
    for h in range(base,y-3):
        k=y-h
        width=r-min(r//3,k//6)+min(r//4,max(0,(base+22-h)//5))
        block=F if k>65 else D if k>24 else W
        if (k-4)%23 in (0,1):
            width+=1
            block=I if k<65 else W
        c.disc(x,h,z,width,block,inner=max(0,width-2) if h!=base else 0)
    for u,v in ring(x,z,round(.82*r),bays):
        band(c,u,base,v,1,y-3-base,D)
        band(c,u,y-10,v,2,6,P)
        band(c,u,y-6,v,2,2,I)
        if base+12<y-30:
            for k in range(y-28,base+8,-23):
                band(c,u,k,v,2,2,W)
    for dy,d,b in ((-4,-1,D),(-3,1,I),(-2,1,W),(-1,0,M)):
        c.disc(x,y+dy,z,r+d,b)
    c.disc(x,y-1,z,r,I,inner=r-2)


def rose(c,x,y,z,r,back=M,edge=I):
    """Eight-point inlay rosette on a walking surface."""
    for u in range(-r,r+1):
        for v in range(-r,r+1):
            a,b=sorted((abs(u),abs(v)))
            if u*u+v*v>r*r:continue
            t=(a+b) if b==0 or a*3<=b else max(b,round(.725*(a+b)))
            ink=abs(a+b-r)<=0 or b==round(.7*r) or (t==r//2 and a*2<b+1)
            c.set(x+u,y-1,z+v,edge if ink else back)
    c.set(x,y-1,z,R)


def lancet(c,x,y,z,r,h,axis='x',depth=2,trim=I,wall=M,open=True):
    """Pointed arch. Width follows axis, positive depth is perpendicular."""
    def put(i,lo,hi,b):
        if lo>hi:return
        if axis=='x':c.box(x+i,lo,z,x+i,hi,z+depth-1,b)
        else:c.box(x,lo,z+i,x+depth-1,hi,z+i,b)
    for i in range(-r-2,r+3):
        k=abs(i)
        if k>r:
            put(i,y,y+h,wall if k==r+2 else P)
            for dy in (0,2,h-r-2,h-r,h):put(i,y+dy,y+dy,trim)
        else:
            top=y+h-round(k*.52+k*k/(2*r))
            if open:put(i,y,top-1,A)
            put(i,top,y+h,wall)
            put(i,top,top+1,R if k==0 else trim)
        put(i,y+h+1,y+h+1,trim)
        if not k%3:put(i,y+h+2,y+h+2,L)


def lantern(c,x,y,z,height=3):
    c.box(x,y,z,x,y+height-1,z,P)
    c.set(x,y,z,I)
    c.set(x,y+height-1,z,R)
    c.set(x,y+height,z,LIGHT)
    c.set(x,y+height+1,z,L)


def terrace(c,x,y,z,w,d,base=-12,skin=W,paving=M):
    """Rectangular superstructure with blind arcades between the buttresses."""
    c.box(x-w,y-4,z-d,x+w,y-1,z+d,skin)
    c.deck(x,y,z,w,d,I)
    c.deck(x,y,z,w-2,d-2,paving)
    c.box(x-w+1,base,z-d+1,x+w-1,base+1,z+d-1,F)
    for dx,dz in STEPS:
        width=w if dz else d
        side=d if dz else w
        for t in range(-width+1,width):
            u,v=x+dx*(side-1)+dz*t,z+dz*(side-1)+dx*t
            distance=abs((t+width-1)%12-6)
            c.box(u,base,v,u,y-4,v,F)
            c.box(u,max(base,y-27),v,u,y-4,v,D)
            if distance>=5:
                for depth,b in ((1,skin),(2,V)):
                    a=u+dx*depth
                    b0=v+dz*depth
                    c.box(a,base,b0,a,y-4,b0,b)
            else:
                rise=round(sqrt(25-distance*distance))
                c.box(u+dx,y-11+rise,v+dz,u+dx,y-4,v+dz,skin)
                c.set(u+dx,y-12+rise,v+dz,I)
            for k in range(y-3,base,-26):
                c.set(u+dx,k,v+dz,I if k>y-60 else W)
    for u in (x-w,x+w):
        for v in (z-d,z+d):
            band(c,u,base,v,1,y-base-3,skin)
            band(c,u,y-6,v,2,3,I)


def viaduct(c,a,b,r=5,span=28,base=-18,rails=True,warm=False,pillars=True):
    """Ascending or level colonnade. Rises are real stair blocks; never require autojump."""
    x,y,z=a
    u,h,v=b
    if y>h:return viaduct(c,b,a,r,span,base,rails,warm,pillars)
    n=abs(u-x)+abs(v-z)
    assert (x==u or z==v) and n>0 and h-y<=n,(a,b)
    dx,dz=(u-x)//n,(v-z)//n
    facing=STEPS[dx,dz]
    steps='belurat_brick_stairs' if warm else 'enir_marble_stairs'
    flat,edge,slab,pier_block=(S,C,'belurat_brick_slab',B) if warm else (M,I,L,W)
    stride=n/max(1,round(n/span))
    springs=[round(i*stride) for i in range(1+round(n/stride))]
    prev=y
    for k,(ix,iy,iz) in enumerate(line(a,b)):
        def course(t1,h1,t2,h2,block):
            c.box(ix+t1*dz,iy+h1,iz+t1*dx,ix+t2*dz,iy+h2,iz+t2*dx,block)
        next_stop=min(springs,key=lambda j:abs(j-k))
        ratio=min(1,abs(k-next_stop)*2/stride)
        depth=round(stride*.64*(1-sqrt(1-(1-ratio)**2)))
        course(1-r,-4-depth,r-1,-2,pier_block)
        course(-r,-3,r,-3,edge)
        course(-r,-2,r,-1,flat)
        for s in (-1,1):
            course(s*(r-1),-4-depth,s*(r-1),-4-depth,edge)
            if rails:
                course(s*r,0,s*r,0,slab if k%7 else edge)
                if k%14==7:course(s*r,1,s*r,1,'lantern')
            course(s*(r-1),-1,s*(r-1),-1,edge)
        if iy!=prev:course(1-r,-1,r-1,-1,f'{steps}[facing={facing}]')
        elif k%9==4:course(0,-1,0,-1,R)
        if pillars and k in springs and base<iy-9:
            for s in (-1,1):
                px=ix+dz*s*(r-2)
                pz=iz+dx*s*(r-2)
                foot=min(2,r-2)
                band(c,px,base,pz,foot,iy-base-5,F if warm else D)
                for t in range(iy-12,base+4,-21):
                    band(c,px,t,pz,foot+1,2,pier_block)
                    band(c,px,t+2,pz,foot+1,1,edge if t>iy-60 else W)
                band(c,px,iy-8,pz,foot+1,4,pier_block)
        prev=iy


def cupola(c,x,y,z,r,height,metal=G,oculus=0):
    """An eight-rib lantern with a skylight or a fully closed dome."""
    for k in range(height+1):
        radius=round(r*sqrt(1-(k/height)**2.2))
        if radius<oculus:break
        after=round(r*sqrt(1-((k+1)/height)**2.2)) if k<height else 0
        c.disc(x,y+k,z,radius,I if not k else metal,inner=max(oculus,min(radius-1,after-1)))
        for u,v in ring(x,z,radius,8):
            c.set(u,y+k,v,C)
    if oculus:c.disc(x,y+k-1,z,oculus+2,I,inner=oculus)
    else:needle(c,x,y+height,z,2,7)


def belvedere(c,x,y,z,r,height,patina=G,base=-18):
    drum(c,x,y,z,r,base,8)
    for u,v in ring(x,z,r-2,8,.5):
        pier(c,u,y,v,height,0 if r<9 else 1)
    for k,b in enumerate((M,I,L)):
        c.disc(x,y+height+k,z,r+(k==1),b,inner=max(1,r-5))
    cupola(c,x,y+height+3,z,r,height-2,patina)


def hanging(c,x,y,z,h,axis='x',cloth='white_wool'):
    """Votive strips, forked tail and a single gold thread."""
    for t in range(-1,2):
        u,v=x+(t if axis=='x' else 0),z+(t if axis!='x' else 0)
        c.box(u,y-h+abs(1-abs(t)),v,u,y,v,cloth if t else G)
        c.set(u,y-2,v,R)
    c.set(x,y-3,z,I)


def vine(c,x,y,z,n=7):
    for j in range(n):
        c.set(x,y-j,z,'weeping_vines_plant' if j+1<n else 'weeping_vines[age=25]')


def urn(c,x,y,z,b='terracotta',tall=2):
    c.box(x,y,z,x,y+tall-1,z,b)
    c.set(x,y+tall,z,'candle[candles=3,lit=true]')
