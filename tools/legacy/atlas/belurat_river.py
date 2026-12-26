"""The cut cliff, water supply and ramparts around the lower quarters."""
from math import sin, cos

from belurat_fabric import (
    A, B, BLUE, D, E, F, FROST, G, H, L, M, P, R, S, SKY, T, W,
    arch, bridge, frame, lamp, stairs, street, terrace, tree,
)


def rock(c, x, y, z, r, seed):
    """A broken tilted escarpment with ledges cut across the falling slope.
    Only paint the exposed strata and a two-block shell behind the rock face.
    """
    heights = {}
    extent = r*2
    tilt = .4*sin(seed*1.7)
    for dx in range(-extent,extent+1):
        for dz in range(-extent,extent+1):
            u,v = x+dx,z+dz
            if u>508:
                continue
            a = dx + tilt*dz + 1.5*sin(.35*dz + seed)
            b = dz + .23*dx + 2*cos(.29*dx-seed)
            q = ((a/(r*(1.2+.25*cos(seed))))**2 + (b/(r*(1.2+.3*sin(seed))))**2)**.5
            q += .065*sin(u*.53+v*.2) + .1*cos(v*.31+seed)
            # The steep side shears off in one fall. The long side breaks up
            # into outcrops where the bedding planes meet the slope.
            q += .18 if .8*a-.3*b > r*.42 else 0
            if q>1.16:
                continue
            cut = max(0, q-.27)
            drop = int(cut**1.65 * (y+11)) + abs(round(.38*dx-.22*dz))
            h = min(y-1,y-1-drop - (drop%8)//4*2)
            if h>-14:
                heights[dx,dz] = h
    strata = ('tuff','andesite','stone','dripstone_block','tuff','tuff','stone')
    for (dx,dz),h in heights.items():
        u,v = x+dx,z+dz
        low = min(heights.get((dx+a,dz+b),-14) for a,b in ((1,0),(-1,0),(0,1),(0,-1)))
        low = min(low,h-2)
        for j in range(low,h+1,6):
            idx = (j+int(.26*dx+.15*dz))//5 + seed
            c.box(u,j,v,u,min(h,j+5),v,strata[idx%len(strata)])
        if h-low <= 4 and sin(.34*u+v*.2)+cos(.41*v+seed)>.15:
            c.set(u,h,v,'moss_block')
            if (u*7+v*13)%37==0:
                c.set(u,h+1,v,'flowering_azalea' if seed%4==1 else 'azalea')
    if seed%3:
        tree(c,x,heights.get((0,0),y-1)+1,z,4+seed%7)
        if seed%2:
            dx,dz = (r//3,-r//2)
            tree(c,x+dx,heights[dx,dz]+1,z+dz,4+seed%4)

def basin(c):
    # A continuous winding river, high banks at the edge of the submerged
    # quarter and a rock toe beneath the city. Leave the spaces between piers.
    shores = []
    for z in range(394,732):
        south = max(0,z-627)
        west = 105 + int(7*sin(z/12) + 3*cos(z/6) + 1.75*south + max(0,446-z)*.7
                         - 50*max(0,1-abs(z-675)/38))
        east = 496 + int(5*cos(z/19) + sin(z/3) - max(0,z-696)*3)
        shores.append((west,east,z))
    for i,(lo,hi,z) in enumerate(shores):
        c.box(lo,-15,z,hi,-14,z,'tuff')
        if 0 < i < len(shores)-1:
            start = max(lo,shores[i-1][0],shores[i+1][0])+2
            end = min(hi,shores[i-1][1],shores[i+1][1])-2
            c.box(start,-14,z,end,-14,z,'water')
        if i % 13 == 0:
            c.box(lo+1,-15,z,lo+2,-12,z,'mossy_cobblestone')
    # Vegetation follows the two river corridors and the abandoned east bank.
    groups = [
        (122,406,38),(137,404,50),(161,409,42),(188,410,51),(222,411,41),
        (254,406,37),(273,416,49),(282,425,41),(278,464,45),(281,486,32),
        (275,513,41),(267,529,26),(287,528,20),(322,529,21),(355,525,26),
        (122,438,24),(119,458,49),(115,476,37),(123,501,42),(119,520,37),
        (116,540,38),(114,555,42),(116,578,27),(114,603,38),(122,620,31),
        (147,627,37),(165,622,33),(185,626,39),(202,627,30),(219,624,21),
        (244,625,23),(260,629,20),(266,658,13),(272,677,5),(274,693,8),
        (292,702,3),(306,711,7),(335,715,3),(351,708,5),(363,695,12),
        (363,672,6),(375,628,3),(367,604,8),(368,579,10),(367,553,16),
        (362,423,51),(357,445,42),(362,463,59),(375,487,63),(390,490,47),
        (413,485,58),(439,490,53),(465,484,41),(477,462,59),(478,438,44),
        (473,415,52),(453,405,32),(432,401,42),(406,403,28),(380,413,31),
        (474,514,11),(430,518,10),(392,513,18),(336,504,5),(305,489,13),
        (319,427,6),(453,694,5),(421,696,5),(377,701,4),
    ]
    for i,(x,z,h) in enumerate(groups):
        rock(c,x,h,z,9+(i*7)%8,i+3)
    # Split the high southern cliff with lower spurs and old retaining walls.
    for i in range(12):
        rock(c,137+i*10,11+i%4*3,633+i%3*5,8+i%4,i+19)
    for i in range(9):
        rock(c,377+i*12,13+i%3*7,502+i%2*7,10,i+8)


def octagon(c,x,y,z,r,material,ring=False):
    cut = (r+1)//3
    for dz in range(-r,r+1):
        w = r-max(0,abs(dz)+cut-r)
        if ring and abs(dz) != r:
            c.set(x-w,y,z+dz,material)
            c.set(x+w,y,z+dz,material)
            if w<r:
                c.set(x-w+1,y,z+dz,material)
                c.set(x+w-1,y,z+dz,material)
        else:
            c.box(x-w,y,z+dz,x+w,y,z+dz,material)


def turret(c,x,y,z,r,h,style=0,bottom=-9):
    """An octagonal watch room above an open passage. Opposed doors allow
    entry from either side of the wall. Its cantilever lip carries a tiled cap.
    """
    for j in range(bottom,y-1):
        octagon(c,x,j,z,r+(1 if j in (y-8,y-9) else 0),E if j==y-8 else M,True)
    octagon(c,x,y-1,z,r,T)
    c.box(x-r,y,z-r,x+r,y+h,z+r,A)
    for j in range(h):
        octagon(c,x,y+j,z,r,E if j in (4,h-3) else B,True)
    for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
        u,v=x+dx*r,z+dz*r
        c.box(u-dz,y,v-dx,u+dz,y+2,v+dx,A)
        c.set(u,y+3,v,F)
        for i in (7,h-5):
            c.box(u-dz,y+i-1,v-dx,u+dz,y+i+1,v+dx,'yellow_stained_glass')
            c.set(u-dx,y+i,v-dz,'shroomlight')
        for s in (-2,2):
            c.box(u+dz*s,y,v+dx*s,u+dz*s,y+h-1,v+dx*s,S)
            c.set(u+dz*s,y+4,v+dx*s,E)
        c.box(u,y+h-3,v,u,y+h-1,v,G)
    octagon(c,x,y+5,z,r-1,L)
    c.set(x,y+4,z,'lantern[hanging=true]')
    for j in range(6,h-5,5):
        octagon(c,x,y+j+4,z,r-1,L)
    # Ladder opens into the lookout and onto the parapet for all roof types.
    for j in range(h):
        c.set(x-r+1,y+j,z-1,W)
        c.set(x-r+2,y+j,z-1,'ladder[facing=east]')
    top=y+h
    octagon(c,x,top,z,r+1,E)
    octagon(c,x,top+1,z,r+1,P,True)
    if style == 0:
        for i in range(-r+1,r,3):
            for dz in (-r,r):
                c.set(x+i,top+1,z+dz,B)
                c.set(x+dz,top+1,z+i,B)
        c.set(x-r+2,top,z-1,'ladder[facing=east]')
        c.set(x-r+1,top,z-1,W)
        lamp(c,x,top+1,z)
    else:
        for dx in (-r+2,r-2):
            for dz in (-r+2,r-2):
                c.box(x+dx,top+1,z+dz,x+dx,top+4,z+dz,S)
                c.set(x+dx,top+3,z+dz,E)
        c.set(x-r+2,top,z-1,'ladder[facing=east]')
        c.set(x-r+1,top,z-1,W)
        c.box(x,top+2,z,x,top+4,z,'chain')
        c.set(x,top+1,z,'lantern[hanging=true]')
        for j in range(r+1):
            octagon(c,x,top+5+j,z,r+1-j,R if style==1 else S)
        c.box(x,top+6+r,z,x,top+8+r,z,'cut_copper')
        c.set(x,top+9+r,z,'lightning_rod')


def wall(c,x,y,z,x2,z2,height=3):
    assert x==x2 or z==z2
    c.box(x,y,z,x2,y+height-1,z2,B)
    c.box(x,y+height,z,x2,y+height,z2,E)
    dx,dz=int(x!=x2),int(z!=z2)
    for i in range(0,max(x2-x,z2-z)+1,4):
        u,v=x+i*dx,z+i*dz
        c.box(u,y+height+1,v,u+dx,y+height+1,v+dz,S)
        c.set(u,y+height+2,v,P)
        if i % 12 == 0:
            c.set(u,y+height-1,v,F)


def ramparts(c):
    # The high side of the old aqueduct and the outer face of the theatre.
    # Stone bands and piers break up the deep level changes of each district.
    for x1,x2,z,y in ((121,211,620,44),(212,242,620,37),(243,267,620,29),
                      (129,151,526,54),(165,186,526,54),(197,272,526,54),
                      (372,468,483,90)):
        wall(c,x1,y,z,x2,z,2)
        for j in range(9,y-6,12):
            c.box(x1,j,z+1,x2,j+1,z+1,B)
            c.box(x1,j+2,z+1,x2,j+2,z+1,E)
            for x in range(x1+4,x2-3,11):
                c.box(x-1,j-6,z+1,x+1,j+1,z+2,S)
                c.box(x-2,j-2,z+1,x+2,j+1,z+2,B)
                c.box(x-3,j,z+1,x+3,j+1,z+2,B)
                c.set(x,j,z+2,F)
        for x in range(x1+4,x2-3,11):
            c.box(x-1,y-6,z+1,x+1,y+2,z+2,B)
            c.set(x,y-2,z+2,F)
    for x,z1,z2,y in ((121,527,620,44),(129,415,526,54),(272,414,438,54),
                      (272,452,521,54),(365,533,566,24),(365,593,601,24),
                      (372,408,436,90),(372,452,483,90),(468,408,437,90),(468,451,483,90)):
        wall(c,x,y,z1,x,z2,2)
        for j in range(10,y-4,14):
            c.box(x,j,z1,x,j,z2,E)
            for v in range(z1+6,z2-5,12):
                c.box(x,j-2,v-2,x,j-1,v+2,S)
                c.set(x,j-1,v,F)
    wall(c,129,54,414,272,414,4)
    wall(c,373,90,408,414,408,4)
    wall(c,426,90,408,468,408,4)
    wall(c,277,24,533,365,533,2)
    wall(c,277,8,665,277,705,4)
    wall(c,277,16,638,277,664,3)
    wall(c,277,24,622,277,637,2)
    wall(c,280,8,705,309,705,3)
    wall(c,331,8,705,362,705,3)
    wall(c,362,8,665,362,704,4)
    wall(c,309,8,716,331,716,2)
    # The closed north way cannot be bypassed along either of the galleries.
    c.box(410,90,409,415,97,411,B)
    c.box(425,90,409,430,97,411,B)
    c.box(408,90,409,409,97,411,B)
    c.box(431,90,409,432,97,411,B)
    c.box(408,98,409,415,98,411,E)
    c.box(425,98,409,432,98,411,E)
    for x in (409,431):
        wall(c,x,90,391,x,408,3)
    wall(c,409,90,390,431,390,3)
    # A stair-lit silhouette at every bend. Each has an enterable gallery.
    for lot in (
        (282,8,700,6,15,1),(358,8,700,6,15,1),
        (282,24,628,5,12,0),(358,24,628,5,12,2),
        (278,24,548,5,15,0),(359,24,538,5,13,1),
        (128,44,613,6,15,0),(205,44,613,6,14,1),
        (128,44,532,7,20,1),(137,54,422,6,17,0),(265,54,421,6,18,1),
        (262,54,515,7,18,2),(150,54,435,5,12,0),
        (376,90,478,6,15,0),(460,90,479,6,14,1),
        (381,90,405,5,12,0),(458,90,405,5,12,0),
    ):
        turret(c,*lot)



def trusses(c):
    # Horizontal tying arches under the high viaduct. Stone belting joins the
    # freestanding pier clusters across the ravine at two different levels.
    for level in (22,49):
        c.box(271,level,442,372,level+2,446,B)
        c.box(271,level+3,442,372,level+3,446,E)
        for x in (271,286,300,313,328,343,358,371):
            c.box(x-2,-14,442,x+2,level,446,M)
            c.box(x-3,level-3,441,x+3,level+3,447,B)
            c.box(x-3,level-2,441,x+3,level-2,447,E)
            for j in range(4):
                c.box(x-2-j,level-7+2*j,442,x+2+j,level-6+2*j,446,B)
                c.box(x-2-j,level+6-2*j,442,x+2+j,level+7-2*j,446,B)
            for z in (441,447):
                c.set(x,level+1,z,F)
                c.set(x,level-1,z,'shroomlight')
            c.box(x-2,level+4,442,x+2,60 if level==49 else level+5,446,B)
            if level==49:
                roof = 65 if x<285 else 72 if x<300 else 80 if x<310 else 86
                c.box(x-2,60,442,x+2,roof,446,M)
                c.box(x-3,roof-2,441,x+3,roof,447,E)
    for x in (313,343,371):
        for dx in (-1,1):
            for k in range(8):
                c.box(x+dx*k,54+k,443,x+dx*k,55+k,445,S)
    # Pale marble ribs and paired corbels support the flower road. Leave the
    # flooded warehouse roofs and the dry path to the pump-house untouched.
    for x in (402,420,438,456,474,492,501):
        c.box(x-2,18,658,x+2,40,662,B)
        for h in (19,33):
            c.box(x-3,h,657,x+3,h+1,663,E)
        for i in range(7):
            c.box(x-2-i,34+i,658,x+2+i,35+i,662,S)
        for z in (657,663):
            c.set(x,33,z,F)
    c.box(402,27,658,510,29,662,B)
    c.box(402,30,658,510,30,662,E)
    # Fallen aqueduct across the western arm of the river, two lines of broken
    # piles and the far bank's exposed section of the old water shaft.
    for x in (155,171,187,203,219,235,251,267):
        h = {187:-11,203:-4,219:1,235:4}.get(x, 10)
        c.box(x-3,-15,673,x+3,h-4,679,'mossy_stone_bricks')
        c.box(x-2,h-3,674,x+2,h,678,B)
        c.box(x-3,h,673,x+3,h,679,E)
        for i in range(1,5):
            c.box(x-2-i,h-5+i,674,x+2+i,h-4+i,678,'mossy_stone_bricks')
        if x in (155,251):
            c.box(x-2,h+1,673,x+18,h+2,679,B)
            c.box(x,h+3,674,x+16,h+3,674,P)
            c.box(x,h+3,678,x+16,h+3,678,P)
        else:
            c.box(x-1,h+1,674,x+3,h+1,675,'moss_block')
    for x,z in ((180,656),(199,659),(239,686),(263,692)):
        rock(c,x,-5,z,8,5)
    # A ruined towpath below the dye-house. It vanishes beneath the waterline.
    for i in range(6):
        x,z,h = 311+i*11,468+i*4,8-i*3
        c.box(x-2,-15,z-2,x+2,h,z+2,'mossy_stone_bricks')
        c.box(x-3,h,z-3,x+3,h,z+3,M)
        c.box(x-1,h+1,z-2,x+1,h+3,z+2,S)
        c.set(x,h+4,z,F)


def waterways(c):
    """Lined mill race, dye-house spillway, terraced flumes and draw basins.
    Keep each water source boxed in on the four sides and below. A carved
    grating takes the place of flowing water at the edge of a vertical drop.
    """
    def flume(x1,z1,x2,z2,y):
        c.box(x1-1,y-1,z1-1,x2+1,y,z2+1,'mossy_stone_bricks')
        c.box(x1,y,z1,x2,y,z2,'water')
    flume(164,429,243,431,53)
    flume(189,499,191,506,53)
    flume(190,504,204,506,53)
    flume(203,506,205,525,53)
    # Weirs in the retaining wall. Filled glass protects the adjacent shop
    # walkways, leaving the blue-green drop visible through the stone mouth.
    for x in (202,240,256):
        bottom = 44 if x==202 else 37 if x==240 else 29
        c.box(x-2,bottom,525,x+2,53,527,M)
        c.box(x-1,bottom,527,x+1,52,527,'cyan_stained_glass')
        c.box(x-2,52,528,x+2,53,528,E)
        c.box(x-1,bottom,526,x+1,51,526,'water')
        c.box(x-1,bottom-1,526,x+1,bottom-1,526,B)
        c.box(x-1,52,526,x+1,52,526,'sea_lantern')
    flume(205,530,206,579,43)
    flume(205,579,210,580,43)
    flume(220,579,241,580,36)
    flume(247,579,266,580,28)
    flume(276,579,277,595,23)
    flume(277,594,304,595,23)
    for x,z,y in ((205,558,44),(205,544,44),(205,570,44),(277,584,24)):
        c.box(x-1,y-1,z-2,x+2,y-1,z+2,L)
    # An arched landing at the street fountain, turned toward the bridge.
    c.box(280,24,593,281,27,596,S)
    c.box(288,24,593,289,27,596,S)
    c.box(280,28,593,289,28,596,E)
    c.box(280,29,593,289,29,596,H)
    c.box(284,25,594,284,27,594,'chain')
    c.set(284,24,594,'lantern[hanging=true]')
    for x in (284,309,342):
        c.box(x,23,589,x+1,23,590,B)
    # Gatehouse catchment and dark outlets passing below the lower street.
    flume(333,630,349,632,23)
    flume(338,647,339,655,15)
    flume(337,666,338,683,7)
    for x,z,y in ((335,630,24),(339,651,16),(337,674,8)):
        c.box(x-2,y-1,z,x+2,y-1,z+1,L)
    # Four sluice drains in the theatre's moat. The grille stays transparent
    # from the high road, with long teal drops between its stone buttresses.
    for x in (386,406,434,453):
        c.box(x-2,32,484,x+2,86,486,M)
        c.box(x-1,33,486,x+1,84,486,'cyan_stained_glass')
        c.box(x-1,33,485,x+1,84,485,'water')
        for h in (33,46,64,85):
            c.box(x-2,h,487,x+2,h+1,487,E)
            c.set(x,h+1,487,F)


def temple_roofs(c):
    # Gabled sanctuary roofs with gold ridge, hooked corners and detached
    # lantern turrets. Keep the bridge open to the rain and the western view.
    for z1,z2 in ((552,591),(605,622)):
        for i in range(7):
            c.box(417+i*2,49+i,z1-2+i,453-i*2,49+i,z2+2-i,R)
            for x in (417+i*2,453-i*2):
                c.box(x,49+i,z1-2+i,x,49+i,z2+2-i,'verdigris_tiles')
            for z in (z1-2+i,z2+2-i):
                c.box(417+i*2,49+i,z,453-i*2,49+i,z,E)
        c.box(434,56,z1+4,436,56,z2-4,'cut_copper')
        for x in (419,451):
            for z in (z1,z2):
                c.box(x-1,36,z-1,x+1,47,z+1,'enir_fluted_pillar')
                c.box(x-1,47,z-1,x+1,48,z+1,E)
                c.box(x-1,49,z-1,x+1,53,z+1,S)
                c.box(x-2,52,z-2,x+2,53,z+2,R)
                c.box(x,54,z,x,56,z,'cut_copper')
                c.set(x,57,z,'lightning_rod')
        for z in range(z1+5,z2-3,6):
            c.box(452,36,z,452,47,z,'enir_fluted_pillar')
            c.set(452,46,z,F)
            c.box(453,42,z,453,45,z,'chain')
            c.set(453,41,z,'lantern[hanging=true]')
            c.set(453,46,z,S)
        for x in range(424,449,6):
            c.box(x,36,z2+1,x,47,z2+1,'enir_fluted_pillar')
            c.set(x,46,z2+1,F)
            c.box(x-1,38,z2,x+1,43,z2,'yellow_stained_glass')
    # Keep the two ends of the suspended gallery clear after the pilasters.
    c.box(439,36,591,445,43,592,A)
    c.box(439,36,604,445,43,605,A)
    for x in (423,447):
        for z in (554,582,612):
            for k in range(5):
                c.box(x-k-2,26+k,z-k-2,x+k+2,26+k,z+k+2,S)
            for u in (x-3,x+3):
                c.box(u,5,z,u,25,z,'enir_fluted_pillar')
            for v in (z-3,z+3):
                c.box(x,5,v,x,25,v,'enir_fluted_pillar')

