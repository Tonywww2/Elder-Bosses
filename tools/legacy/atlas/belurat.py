"""The inhabited lower city of Belurat. Coordinates and heights follow stations.js."""
from belurat_fabric import (
    A, B, BLUE, D, E, F, FROST, G, H, L, M, P, R, S, SKY, T, W,
    arch, awning, bridge, frame, house, lamp, stairs, street, terrace, tree,
)
from belurat_river import basin, ramparts, temple_roofs, trusses, waterways


def entry(c):
    # Gate ward. The road changes level twice, between sheltered unloading yards.
    terrace(c, 277, 665, 362, 705, 8)
    terrace(c, 303, 697, 337, 719, 8)
    terrace(c, 277, 638, 362, 664, 16)
    terrace(c, 277, 621, 362, 637, 24)
    for z1, z2, y in ((719,665,8),(656,638,16),(629,615,24)):
        street(c, (320,z1), (320,z2), y, 5)
        for x in (317,323):
            c.box(x,y-1,z1,x,y-1,z2,'weathered_divine_stone')
    for y, z in ((8,664),(16,637)):
        stairs(c,320,y,z,0,-1,8,4)
        for x in (305,347):
            stairs(c,x,y,z,0,-1,8,2)
    for z in (698,684):
        arch(c,320,8,z,5,10,depth=3)
        for x in (313,327):
            c.box(x,11,z-1,x,17,z-1,G)
            c.set(x,11,z-1,F)
            c.box(x,11,z+3,x,17,z+3,G)
            c.set(x,11,z+3,F)
        for x in (315,325):
            lamp(c,x,8,z+4,2)
    # Flanking masonry ties the two visible arches to the gatehouse roofs.
    for x in (309,328):
        c.box(x,8,698,x+2,17,700,B)
        c.box(x,18,698,x+2,18,700,E)
        c.box(x,14,701,x+2,16,701,S)
        c.set(x+1,15,701,F)
    for x in (277,332):
        c.box(x,8,698,x+30,15,700,B)
        c.box(x,16,698,x+30,16,700,E)
        for i in range(0,31,3):
            c.box(x+i,17,700,x+i+1,17,700,S)
    # Two usable guardhouses interrupt the south wall. The upper terraces look
    # onto both the entrance and the alley that leads to the distant aqueduct.
    house(c,302,8,693,'watch',8,8,3,'s',0)
    house(c,338,8,693,'watch',8,8,3,'s',1)
    house(c,289,8,675,'stable',6,8,1,'e',4)
    house(c,351,8,675,'stable',6,8,1,'w',0)
    house(c,304,8,675,'scale',5,5,2,'e',2)
    house(c,289,16,648,'inn',8,8,3,'e',5)
    house(c,350,16,646,'store',6,8,1,'w',0)
    # The two roofed stands share a rough cobbled court and a low loading stair.
    awning(c,299,24,628,3,G,'hay_block')
    awning(c,336,24,625,3,SKY,'terracotta')
    for x in (297,311,329,345):
        lamp(c,x,24,620,3)
    for x in (285,353):
        tree(c,x,8,691,7)
    for x, z in ((314,645),(333,648),(299,655)):
        c.box(x-1,16,z-2,x+1,16,z+2,D)
        c.box(x-1,17,z-1,x+1,17,z+1,'hay_block')
        c.box(x,17,z+2,x,17,z+4,W)
    # A tax-room alcove keeps the second group out of the first beetle's lane.
    c.box(325,16,654,331,20,655,B)
    c.box(331,16,643,332,20,655,B)
    c.box(325,16,642,332,20,643,B)
    c.box(325,21,642,332,21,655,E)
    c.box(325,22,642,332,22,655,H)
    c.box(325,17,647,329,17,649,A)
    c.marker('t_home','legacy_return',324,8,704)
    c.marker('t_south','legacy_rest',316,8,704,target=(318,8,704),
             title=('贝瑞特南门','South Gate of Belurat'))
    c.waypoint('t01',320,8,704)
    c.safe((308,7,684,332,14,712))
    c.post('t_beetle_1','well_beetle','t_tiles',(320,8,674),(316,8,667,324,10,680),patrol=(320,8,669))
    for n, z in enumerate((650,646)):
        c.post('t_beetle_'+str(n+2),'well_beetle','t_toll',(327,16,z),(317,16,641,331,18,655),90)


def market(c):
    terrace(c, 273, 533, 365, 620, 24)
    street(c,(320,617),(320,544),24,5)
    street(c,(275,584),(360,584),24,4)
    street(c,(340,605),(362,605),24,3)
    street(c,(320,608),(340,608),24,3)
    street(c,(303,561),(340,561),24,3)
    # 12 occupied lots, including the layered bridge lodge to the west.
    house(c,292,24,548,'grain',7,7,2,'s',3)
    house(c,308,24,548,'grain',5,7,1,'s',2)
    house(c,334,24,548,'grain',6,7,2,'s',1)
    house(c,351,24,549,'home',7,8,3,'s',4)
    house(c,291,24,605,'bath',8,8,1,'n',0)
    house(c,307,24,611,'pottery',5,6,2,'n',1)
    house(c,332,24,596,'pottery',5,6,1,'w',3)
    house(c,352,24,596,'home',6,6,2,'w',2)
    house(c,350,24,570,'home',7,7,2,'s',5)
    house(c,333,24,573,'scale',6,6,2,'w',0)
    house(c,320,24,549,'watch',4,6,2,'s',1)
    house(c,290,24,571,'kitchen',7,8,2,'s',2)
    # Upper scales window. A second opening frames the gold ribs across the pool.
    c.box(339,30,575,339,32,578,A)
    c.box(339,29,575,342,29,578,L)
    for x in (333,337):
        c.box(x,28,576,x,31,576,'chain')
        c.set(x,28,576,'raw_gold_block')
    # The bridge is only one block thick above the five-wide, four-high shelter.
    for z in (575,588):
        c.box(306,24,z,309,27,z+3,B)
        c.box(306,27,z,309,27,z+3,E)
    c.box(306,28,575,309,28,591,T)
    c.box(306,24,581,309,27,587,A)
    for z in (579,580,588,589):
        c.box(306,24,z,309,27,z,B)
    for z in (581,587):
        c.box(306,27,z,309,27,z,B)
    c.box(306,24,582,309,27,586,A)
    # A kitchen stair and a covered gallery lead to the priest's back. Leave
    # both sides of the entrance open so a visitor can also come from the west.
    c.box(295,29,573,297,31,575,A)
    c.box(298,28,572,309,28,577,T)
    c.box(298,29,572,309,29,572,P)
    c.box(298,29,577,305,29,577,P)
    for x in (299,304,309):
        c.box(x,24,572,x,27,572,S)
        c.box(x,29,572,x,32,572,W)
        c.box(x,29,577,x,32,577,W)
    c.box(298,33,572,309,33,577,R)
    c.box(306,29,578,309,32,578,A)
    for z in (580,589):
        c.set(306,29,z,E)
        c.set(306,30,z,'lantern')
    stairs(c,307,24,596,0,-1,5,1,False)
    c.box(305,24,597,305,27,601,B)
    c.box(309,24,597,309,27,601,B)
    c.gate('t_bridge_door',['t_alley'],(306,24,597,308,26,597))
    c.marker('t_alley_lock','legacy_latch',308,29,590,flag='t_alley',
             title=('桥楼南门已开','The south door of the bridge house opens'))
    awning(c,312,24,588,1,SKY,'terracotta')
    c.box(312,24,590,313,25,591,D)
    awning(c,313,24,579,2,BLUE,'hay_block')
    awning(c,327,24,584,2,G,'orange_terracotta')
    awning(c,325,24,600,2,'red_wool','melon')
    awning(c,315,24,567,2,SKY,'pumpkin')
    tree(c,342,24,552)
    tree(c,313,24,599,6)
    for x,z in ((314,594),(326,593),(314,573),(327,564),(301,586),(340,603)):
        lamp(c,x,24,z)
    # Square well, submerged inspection shaft and grate. Lift and rest are set
    # apart from the combat area at the north and south ends of the market.
    frame(c,318,24,582,322,24,586,'terracotta')
    c.box(319,24,586,321,24,586,P)
    for x in (318,322):
        c.box(x,25,584,x,28,584,W)
        c.set(x,29,584,F)
    c.box(319,29,584,321,29,584,'stripped_spruce_log[axis=x]')
    c.box(320,26,584,320,28,584,'chain')
    c.gate('t_well_door',['t_sluice'],(319,24,583,321,24,585))
    c.marker('t_market','legacy_rest',316,24,606,target=(318,24,606),
             title=('井市南廊','Well Market Arcade'))
    c.marker('t_market_lift','legacy_lift',322,24,553,target=(235,67,453),yaw=90,requires=['t_chain'])
    c.gate('t_winch_grate',['t_chain'],(319,24,557,321,27,557))
    c.box(316,25,557,318,27,557,B)
    c.box(322,25,557,324,27,557,B)
    c.box(316,28,557,324,28,557,E)
    for x in (318,322):
        c.box(x,29,557,x,33,557,'chain')
    c.marker('t_tea_cache','legacy_cache',294,24,608,reward=[('bread',3),('baked_potato',4)])
    c.waypoint('t02',320,24,589)
    c.waypoint('t_bridge_rear',307,29,576)
    for n,(x,z,dz) in enumerate(((318,592,6),(322,597,-6))):
        c.post('t_vendor_'+str(n),'porter','t_agora',(x,24,z),(311,24,587,327,27,602),
               patrol=(x,24,z+dz))
    c.post('t_bridge_man','porter','t_arch',(313,24,584),(302,24,580,317,30,590),-90)
    c.post('t_priest','shuttle_priest','t_arch',(308,29,582),(305,24,577,321,32,591),-90)


def west(c):
    # The axis of the first alley passes directly under the bridge arch. The
    # two parallel stepped lanes meet again at each of the three hanging courts.
    for lo, hi, y in ((268,272,24),(243,267,29),(212,242,37),(121,211,44)):
        if lo == 268:
            c.box(lo,y-2,538,hi,y-1,620,B)
        else:
            terrace(c,lo,527,hi,620,y)
        for z in (584,614):
            street(c,(lo,z),(hi,z),y,3)
    for x,y,n in ((272,24,5),(242,29,8),(218,37,7)):
        for z in (584,614):
            stairs(c,x,y,z,-1,0,n,3)
    street(c,(158,614),(158,527),44,3)
    street(c,(171,614),(171,527),44,3)
    street(c,(203,558),(125,558),44,3)
    street(c,(202,584),(202,558),44,3)
    street(c,(158,584),(158,558),44,3)
    # Eight houses, three kitchens, two incense shops, chapel, scriptorium,
    # and the bridge family's receiving room. The courts have distinct sightlines.
    lots = (
        (255,29,570,'home',7,7,2,'s',0), (254,29,598,'home',6,7,2,'n',2),
        (255,29,545,'kitchen',8,8,1,'s',1), (227,37,570,'home',7,7,3,'s',3),
        (227,37,599,'incense',6,8,2,'n',4), (226,37,545,'home',6,7,2,'s',0),
        (194,44,570,'kitchen',6,6,1,'s',1), (194,44,599,'home',7,7,2,'n',2),
        (193,44,543,'home',6,8,2,'s',1), (178,44,571,'home',6,6,3,'s',5),
        (178,44,599,'incense',5,6,2,'n',0), (177,44,541,'kitchen',6,8,1,'s',2),
        (151,44,558,'incense',8,6,2,'e',2), (139,44,581,'watch',7,8,2,'e',1),
        (136,44,549,'library',6,9,2,'s',3), (153,44,600,'home',7,7,1,'n',0),
    )
    for lot in lots:
        house(c,*lot)
    # Altar in the sheltered room beyond the last court, opposite the patrol.
    c.box(146,44,555,147,44,561,E)
    for z in (555,558,561):
        c.set(147,45,z,'candle[candles=3,lit=true]')
        c.set(146,45,z,F)
    c.marker('t_altar','legacy_rest',152,44,556,target=(154,44,558),yaw=-90,
             title=('西街小祭坛','Wayside Altar'))
    c.waypoint('t03',158,44,558)
    c.marker('t_scribe','legacy_cache',134,44,552,reward=[('book',3),('belurat_cornice',6)])
    c.post('t_lane_guard','beam_guard','t_lanes',(171,44,560),(167,44,549,181,48,563),
           yaw=180,patrol=(171,44,552))
    for x,z,y in ((204,544,44),(137,601,44),(203,607,44),(219,556,37),
                  (238,568,37),(247,537,29),(248,557,29),(256,611,29)):
        tree(c,x,y,z)
    for x,y,z in ((196,44,582),(180,44,587),(164,44,561),(163,44,533),
                  (223,37,581),(251,29,587),(264,29,575),(249,29,596)):
        lamp(c,x,y,z,3)
    for x,y,z in ((207,44,579),(238,37,578),(263,29,579)):
        arch(c,x,y,z+5,3,6,'z',2)
    # One enclosed wash court, two rows of drying cloth and a narrow north stair.
    for x in (154,164):
        c.box(x,44,541,x,48,541,W)
    c.box(155,48,541,163,48,541,'stripped_spruce_log[axis=x]')
    for i, color in enumerate((BLUE,SKY,FROST)):
        c.box(155+i*3,46-i%2,541,156+i*3,47,541,color)
    c.box(146,43,528,169,43,532,T)
    for x in (129,209):
        c.box(x,44,531,x,45,613,B)
        c.box(x,46,531,x,46,613,E)
        if x == 209:
            for z in (558,584,614):
                c.box(x,44,z-4,x,48,z+4,A)
    stairs(c,158,44,526,0,-1,10,3)
    stairs(c,191,44,526,0,-1,10,2)


def wheel(c, x, y, z):
    # A vertical waterwheel straddling a lined race. A pair of rims holds
    # the wooden buckets outside the channel wall.
    for u in (x-2,x+2):
        for i in range(-5,6):
            for j in range(-5,6):
                d = i*i+j*j
                if 19<=d<=29 or (d<19 and (abs(i)==abs(j) or not i*j)):
                    c.set(u,y+i,z+j,D if d>=19 else L)
    for j,k in ((5,0),(4,3),(0,5),(-4,3),(-5,0),(-4,-3),(0,-5),(4,-3)):
        c.box(x-2,y+j,z+k,x+2,y+j,z+k,L)
    c.box(x-4,y,z,x+4,y,z,'stripped_spruce_log[axis=x]')
    c.set(x-4,y,z,F)
    c.set(x+4,y,z,F)


def dyeworks(c):
    terrace(c,129,414,272,526,54)
    # Lower workshops and the sluicing race draining into the wall below.
    street(c,(158,517),(158,466),54,4)
    street(c,(158,502),(252,502),54,3)
    street(c,(191,516),(191,484),54,3)
    street(c,(180,473),(241,473),54,3)
    for lot in (
        (142,54,503,'wash',7,8,1,'e',0), (143,54,480,'dye',8,8,2,'e',2),
        (142,54,455,'dye',8,8,2,'e',1), (165,54,448,'wash',7,7,1,'s',5),
        (177,54,515,'store',6,7,2,'n',0), (212,54,513,'store',8,7,1,'n',2),
        (237,54,513,'kitchen',7,7,1,'n',1), (233,54,487,'kitchen',7,7,2,'w',5),
        (209,54,484,'dye',7,7,2,'e',0), (181,54,456,'pump',7,8,2,'s',2),
    ):
        house(c,*lot)
    # Narrow water remains fully encased even where the viaduct crosses above.
    c.box(186,51,430,192,53,501,B)
    c.box(187,53,431,191,53,500,'water')
    for z in (439,472,496):
        c.box(185,53,z-2,193,53,z+2,L)
    for x in (185,193):
        c.box(x,54,465,x,60,467,B)
        c.set(x,61,466,E)
    wheel(c,189,59,466)
    stairs(c,162,54,479,1,0,13,3)
    # Rooftop between the two cloth poles. The western stair leads here.
    c.box(175,65,470,194,66,488,R)
    c.box(176,66,471,193,66,487,T)
    for x in (177,191):
        for z in (472,486):
            c.box(x,54,z,x,64,z,B)
            c.set(x,64,z,E)
            c.box(x,67,z,x,71,z,W)
    for z in (472,486):
        c.box(177,71,z,191,71,z,'stripped_spruce_log[axis=x]')
        for i in range(3):
            c.box(179+i*4,69-i%2,z,181+i*4,70,z,(SKY,BLUE,FROST)[i])
    for n, (x,z) in enumerate(((181,472),(187,486))):
        c.post('t_dye_crow_'+str(n),'tile_crow','t_dye_roof',(x,72,z),
               (176,67,471,193,74,487),yaw=n*180)
    # The roof bridge turns north between stone caps. Its lower bypass runs
    # underneath and climbs to the opposite door of the winch room.
    bridge(c,(195,479),(216,479),67,3,54,10)
    bridge(c,(216,475),(216,462),67,3,54,14)
    c.box(213,65,475,219,66,480,T)
    c.box(213,67,475,219,68,480,A)
    c.post('t_dye_watch','beam_guard','t_dye_bridge',(200,67,479),
           (197,67,477,212,71,481),yaw=-90,patrol=(207,67,479))
    terrace(c,200,429,266,461,67,floor=54)
    street(c,(202,453),(263,453),67,3)
    street(c,(240,444),(240,460),67,3)
    stairs(c,246,54,474,0,-1,13,2)
    street(c,(246,499),(246,475),54,2)
    # A 13×17 winch room with four through entrances and two opposed reels.
    house(c,216,67,453,'pump',6,8,1,'s',0)
    c.box(210,67,451,222,70,455,A)
    for x in (210,222):
        c.box(x,71,450,x,71,456,E)
        c.box(x,67,450,x,70,450,S)
        c.box(x,67,456,x,70,456,S)
    for x,mat in ((213,BLUE),(219,'cut_copper')):
        c.box(x-1,66,449,x+1,66,450,mat)
        c.box(x,68,448,x,70,448,'chain')
    c.marker('t_blue_reel','sluice_winch',213,67,450,flag='t_sluice',
             title=('蓝布轴升起了井闸','The market well is open'))
    c.marker('t_brass_reel','chain_winch',219,67,450,flag='t_chain',
             title=('铜链已放下回市集的梯子','The market lift is ready'))
    c.marker('t_dye_lift','legacy_lift',234,67,451,target=(320,24,559),yaw=0,requires=['t_chain'])
    c.waypoint('t04',216,67,453)
    c.waypoint('t_dye_lower',246,54,480)
    c.waypoint('t_dye_roof',185,67,479)
    for x in (226,241,258):
        lamp(c,x,67,448,3)
    # Drying court visible from the market. One end of each sheet hangs lower.
    for x in (214,229,244,259):
        for z in (432,441):
            c.box(x,67,z,x,73,z,W)
        c.box(x,73,433,x,73,440,'stripped_spruce_log[axis=z]')
        for i,b in enumerate((SKY,BLUE,FROST)):
            c.box(x,68+i,433+i*3,x,72,434+i*3,b)
    c.marker('t_dry_food','legacy_cache',144,54,477,reward=[('bread',5),('blue_dye',8)])


def theatre(c):
    # Three-span freight viaduct. The stairs are fenced and interrupted by
    # level landings where the carts can turn aside.
    street(c,(254,444),(266,444),67,4)
    street(c,(254,453),(254,444),67,3)
    bridge(c,(267,444),(277,444),67,5)
    for x,y,n,next_x in ((278,67,8,292),(292,75,8,306),(306,83,7,372)):
        stairs(c,x,y,444,1,0,n,4)
        bridge(c,(x+n,444),(next_x-1,444),y+n,5,span=15)
    for x in (322,352):
        arch(c,x,90,444,4,8,'z',3)
        c.box(x,93,438,x+2,97,438,G)
        c.box(x,93,450,x+2,97,450,G)
    # Backstage and service lots outside the open theatre. The freight apron
    # to the east and the north lift are both reachable without entering combat.
    terrace(c,372,408,468,483,90)
    for x,z,role,door,style in (
        (384,420,'store','s',2),(402,419,'drum','s',1),(440,419,'drum','s',3),
        (457,423,'mask','s',5),(384,468,'mask','n',0),(403,472,'inn','n',1),
        (440,472,'home','n',0),
    ):
        house(c,x,90,z,role,7,7,2,door,style)
    street(c,(372,444),(468,444),90,4)
    street(c,(391,433),(450,433),90,3)
    street(c,(390,457),(452,457),90,3)
    for x in (395,445):
        street(c,(x,432),(x,457),90,3)
    # Drumheads and stepped seating form four sectors separated by open
    # entrances. The unbroken perimeter walk is the route around the captain.
    for r in range(11,16):
        for i in range(-r,r+1):
            for j in range(-r,r+1):
                if i*i+j*j>r*r or i*i+j*j<=(r-1)*(r-1) or min(abs(i),abs(j))<4:
                    continue
                c.box(420+i,90,444+j,420+i,90+(r-11)//2,444+j,S)
                c.set(420+i,91+(r-11)//2,444+j,P if r%2 else E)
    c.disc(420,89,444,10,T)
    for r in (4,9):
        c.disc(420,89,444,r+1,B,inner=r)
    for i in range(-8,9):
        c.set(420+i,89,444,F if i%4==0 else S)
        c.set(420,89,444+i,F if i%4==0 else S)
    for x in (413,427):
        for z in (438,450):
            c.box(x-1,90,z-1,x+1,90,z+1,D)
            c.box(x-1,91,z-1,x+1,92,z+1,'red_terracotta')
            c.box(x-1,93,z-1,x+1,93,z+1,'smooth_sandstone')
    bounds = (411,90,435,429,94,453)
    c.post('t_stage_captain','beam_captain','t_stage',(420,90,444),bounds,yaw=90,once=True)
    c.post('t_stage_porter','porter','t_stage',(416,90,450),bounds,
           yaw=-90,patrol=(424,90,450),once=True)
    c.marker('t_stage_spoils','legacy_cache',420,90,460,requires=['t_stage_clear'],
             reward=[('belurat_rosette',12),('belurat_roof',24),('gold_ingot',2)])
    # The hanging mask is stepped out from the masonry, with two lantern eyes.
    arch(c,420,90,427,4,9,depth=3)
    for side in (-1,1):
        for i in range(5):
            x = 420+side*(i+1)
            c.box(x,100+i//2,430,x,104+i//2,431,G)
            c.box(x,101+i//2,432,x,102+i//2,432,D)
        c.set(420+side*3,102,432,'shroomlight')
        c.box(420+side*6,104,429,420+side*6,108,430,S)
        c.box(420+side*7,107,429,420+side*7,109,430,P)
    c.box(420,99,430,420,105,432,F)
    c.box(419,99,431,421,100,433,B)
    c.box(419,98,431,421,98,431,P)
    # Sealed opening has a clear view of the east ridge and the spent vine.
    terrace(c,409,390,431,407,90)
    street(c,(420,392),(420,427),90,3)
    arch(c,420,90,409,3,8,depth=3)
    c.gate('t_thorns',['t_burn'],(417,90,410,423,97,410))
    for i in range(10):
        c.box(419+i,100+i//3,410,421+i,101+i//3,411,'dark_oak_wood')
    c.marker('t_first_tower_lift','legacy_lift',418,90,398,target=(507,134,374),
             requires=['t_burn'])
    c.waypoint('t05',420,90,444)
    c.waypoint('t_backstage',420,90,398)
    bridge(c,(469,444),(490,444),90,4)
    arch(c,467,90,444,3,7,'z',2)
    c.gate('t_freight',['t_scene_bridge'],(468,90,441,468,96,447))
    for x,n in ((461,'inside'),(474,'outside')):
        c.marker('t_rig_'+n,'legacy_latch',x,90,446,flag='t_scene_bridge',
                 title=('运景桥已通行','The scenery bridge is open'))
    c.waypoint('t_scenery',490,90,444)
    for x,z in ((385,437),(450,437),(380,454),(451,453),(420,467)):
        lamp(c,x,90,z,3)
    for x,z in ((387,451),(457,471),(455,459),(416,474)):
        tree(c,x,90,z,6)


def marsh(c):
    # An enclosed reservoir under the hanging sanctuary. Its wet surface is
    # level with the dry causeways. Only the two muddy channels inflict rot.
    c.box(374,-3,534,495,-1,691,'mud')
    frame(c,374,-4,534,495,2,691,M)
    frame(c,375,-1,535,494,0,690,'mossy_stone_bricks')
    c.box(376,0,536,493,0,689,'water')
    for n,(x,z,r) in enumerate(((389,545,10),(457,562,15),(400,574,8),(478,611,10),
                                (462,668,16),(388,679,8),(378,638,12),(476,677,11))):
        for h in range(3+n%3):
            c.disc(x,h,z,r-h*2,'tuff' if h else M)
        for dx, dz in ((-1,0),(2,2),(1,-1)):
            c.set(x+dx,3+n%3,z+dz,'moss_block')
    for x,z in ((391,554),(465,575),(474,634),(460,639),(394,667),(451,650),(450,685)):
        c.box(x-1,0,z-1,x+1,3+(x+z)%8,z+1,'mossy_stone_bricks')
        c.box(x-2,0,z-2,x+2,1,z+2,M)
        c.set(x,4+(x+z)%8,z,'moss_block')
    # The well descends directly into an inspection chamber with a dry tunnel
    # to the settling pool. The shaft has a fixed backing for its west ladder.
    c.box(314,-1,578,326,7,621,B)
    c.box(316,1,580,324,5,620,A)
    c.box(317,6,581,323,6,587,E)
    frame(c,318,6,582,322,23,586,B)
    c.box(318,1,584,318,5,584,B)
    c.box(319,1,583,321,23,585,A)
    c.box(319,1,584,319,23,584,'ladder[facing=east]')
    c.box(320,0,615,393,6,621,B)
    c.box(319,1,616,393,5,620,A)
    for z in (582,596,610):
        for x in (317,323):
            c.set(x,5,z,'lantern[hanging=true]')
    for x in range(328,393,10):
        for z in (616,620):
            c.box(x,1,z,x,4,z,S)
            c.set(x,4,z,E)
        c.set(x,5,618,'lantern[hanging=true]')
    c.box(387,0,614,395,0,650,'packed_mud')
    c.box(388,0,619,392,0,649,T)
    c.box(393,0,646,395,0,650,T)
    c.box(393,1,616,393,5,620,A)
    c.safe((315,0,580,325,6,590))
    # Three 3×3 stepping stones, with a submerged-looking solid rib between
    # them. The adjacent flooded channels form the moths' ambush lane.
    c.box(393,0,648,407,0,648,'mossy_stone_bricks')
    for x in (397,401,405):
        c.deck(x,1,648,1,1,'weathered_divine_stone')
        c.set(x,0,648,T)
    c.box(399,0,641,405,0,642,'mud')
    c.box(398,0,654,404,0,655,'mud')
    c.rot((395,-1,639,406,1,646))
    c.rot((395,-1,650,406,1,656))
    for n,(x,z) in enumerate(((399,642),(398,654))):
        c.post('t_moth_'+str(n),'bog_moth','t_pool',(x,1,z),(390,0,638,406,5,658),
               patrol=(x+6,1,z))
    c.deck(411,1,648,4,4,S)
    c.box(415,0,646,430,0,650,T)
    c.box(426,0,640,432,0,648,T)
    c.post('t_shore_guard','beam_guard','t_shore',(412,1,647),(407,1,644,415,5,652),yaw=90)
    c.marker('t_dye_stash','legacy_cache',419,1,649,
             reward=[('blue_wool',12),('light_blue_terracotta',16),('belurat_tiles',12)])
    c.deck(429,1,633,9,9,B)
    house(c,429,1,633,'pump',7,7,2,'s',0)
    c.marker('t_pump_lock','chain_winch',427,1,635,flag='t_pump',
             title=('泵房吊篮已解锁','The pump-house basket is free'))
    c.marker('t_pump_lift','legacy_lift',431,1,635,target=(344,24,611),requires=['t_pump'])
    c.marker('t_pump_down','legacy_lift',346,24,611,target=(429,1,636),requires=['t_pump'])
    c.waypoint('t_pool',410,1,648)
    c.waypoint('t_pump',429,1,636)
    # Four broken shells on plinths mark the submerged quarter. Their masonry
    # tears open at stream level. A stone causeway reaches the inspection loft.
    for n,(x,z) in enumerate(((389,596),(454,543),(469,593),(464,654))):
        c.deck(x,1,z,7,7,'mud_bricks')
        house(c,x,1,z,'home',5,6,1,'s',n)
        c.box(x-6,1,z-6,x-2,3,z-2,A)
        c.box(x-7,4,z-7,x-1,10,z-1,A)
        c.box(x-4,1,z-5,x-2,1,z-2,'mossy_stone_bricks')
        c.box(x-3,2,z-5,x-2,2,z-3,'moss_block')
    c.box(388,0,602,391,0,614,'mossy_stone_bricks')
    c.deck(404,1,613,6,7,B)
    house(c,404,1,613,'pump',5,6,2,'w',3)
    c.box(394,0,613,399,0,616,L)
    # Ribs of the stranded lighter, split mast, lamps along the water line.
    c.box(411,0,630,419,0,632,L)
    c.box(412,1,629,417,1,629,D)
    c.box(412,1,633,417,1,633,D)
    c.box(413,1,631,413,6,631,W)
    c.box(414,4,631,416,6,631,SKY)
    for x,z in ((388,626),(394,641),(409,651),(422,646),(427,642)):
        lamp(c,x,1,z)


def sanctum(c):
    # No stair or ladder from the marsh. Three pairs of free-standing piers
    # lift the window above the eastern sightline of the well.
    for x in (423,447):
        for z in (554,582,612):
            c.box(x-3,0,z-3,x+3,4,z+3,M)
            c.box(x-2,5,z-2,x+2,29,z+2,B)
            for y in (6,18,28):
                c.box(x-3,y,z-3,x+3,y,z+3,E)
            c.box(x-4,30,z-4,x+4,32,z+4,S)
            c.set(x-3,19,z,F)
    # Choir, colonnade, west balcony and a short exposed bridge.
    for z1,z2 in ((552,591),(605,622)):
        c.box(419,33,z1,451,35,z2,B)
        frame(c,419,34,z1,451,34,z2,E)
        c.box(420,35,z1+1,450,35,z2-1,T)
        frame(c,419,36,z1,451,47,z2,S)
        frame(c,419,47,z1,451,47,z2,E)
        c.box(418,48,z1-1,452,48,z2+1,R)
        c.box(420,49,z1+1,450,49,z2-1,H)
        for x in (422,448):
            for z in range(z1+3,z2,7):
                c.box(x,36,z,x,46,z,'enir_fluted_pillar')
                c.set(x,46,z,F)
                c.set(x,47,z,'shroomlight')
        for z in range(z1+4,z2-1,6):
            c.box(451,38,z-1,451,43,z+1,'yellow_stained_glass')
        for x in (426,444):
            for z in range(z1+3,z2-2,9):
                c.box(x,45,z,x,47,z,'chain')
                c.set(x,44,z,'lantern[hanging=true]')
    # Tall west opening with three gold ribs. Air gaps allow a clear view of
    # the opposite side. The exterior has a stone sill at waist height.
    c.box(419,37,571,419,45,588,A)
    for z in (572,578,586):
        c.box(418,36,z,418,45,z,'raw_gold_block')
        c.box(417,36,z,417,45,z,'cut_copper')
        for y in (37,41,45):
            c.set(417,y,z,'shroomlight')
    c.box(416,35,570,419,35,589,F)
    c.box(416,46,570,419,46,589,E)
    for x in (429,441):
        for z in (572,578,584):
            c.box(x-1,36,z-1,x+1,36,z+1,B)
            c.box(x,37,z,x,46,z,'enir_fluted_pillar')
            c.set(x,47,z,E)
    c.box(421,36,569,435,40,569,B)
    c.box(421,41,569,435,41,569,E)
    c.box(439,36,591,445,43,591,A)
    c.box(439,36,605,445,43,605,A)
    c.box(438,34,592,446,35,604,B)
    street(c,(442,592),(442,604),36,4,rails=True)
    c.box(422,36,609,431,39,609,S)
    c.box(439,36,611,440,41,618,B)
    c.box(441,35,612,449,35,619,'enir_marble')
    c.marker('t_sanctum_lift','legacy_lift',435,36,565,target=(85,86,428),requires=['t_hidden'])
    c.marker('t_gilt','legacy_cache',425,36,614,
             reward=[('belurat_rosette',16),('lantern',8),('enir_inlay',6)])
    c.waypoint('t_sanctum',435,36,578)
    c.waypoint('t_treasury',426,36,614)
    c.post('t_chantry_man','porter','t_choir',(436,36,577),(423,36,571,447,41,589),yaw=180)
    c.post('t_chantry_priest','shuttle_priest','t_choir',(425,36,580),(423,36,571,447,41,589),yaw=-90)
    c.post('t_sanctum_keeper','beam_guard','t_shrine',(433,36,611),(428,36,606,438,40,620),
           patrol=(433,36,617))


def flower_road(c):
    # Join the market promenade and the side of the unloading yard, then cross
    # the reservoir to the eastern ridge. The basket passes above the dry docks.
    bridge(c,(365,605),(365,660),24,4)
    bridge(c,(365,660),(374,660),24,4)
    c.box(359,23,601,369,23,609,T)
    c.box(359,24,602,369,25,608,A)
    c.box(361,23,656,369,23,664,T)
    c.box(361,24,656,369,25,664,A)
    stairs(c,354,16,655,1,0,8,2)
    c.box(362,23,652,366,23,658,T)
    c.box(362,24,652,366,26,658,A)
    stairs(c,375,24,660,1,0,10,3)
    bridge(c,(385,660),(391,660),34,4)
    stairs(c,392,34,660,1,0,10,3)
    bridge(c,(402,660),(510,660),44,4,span=18)
    for x in (410,449,486):
        arch(c,x,44,660,3,6,'z',2)
        for z in (656,664):
            c.box(x,47,z,x,49,z,'flowering_azalea_leaves[persistent=true]')
    for x in range(405,508,12):
        c.set(x,44,663,'haligtree_white_petals')
    c.waypoint('t_flowers',510,44,660)


def build(c):
    basin(c)
    entry(c)
    market(c)
    dyeworks(c)
    west(c)
    theatre(c)
    marsh(c)
    sanctum(c)
    flower_road(c)
    ramparts(c)
    trusses(c)
    waterways(c)
    temple_roofs(c)

    crowded_street(c)


def shutters(c,x,y,z,facing,wood='spruce'):
    c.set(x,y,z,f'{wood}_trapdoor[facing={facing},half=bottom,open=true,powered=false,waterlogged=false]')


def well_fittings(c):
    # A windlass suspended between the two well jambs. Leave a full column at
    # the west ladder. The bucket hangs over the centre, clear of the grate.
    for x in (318,322):
        c.set(x,24,584,E)
        c.set(x,25,584,'stripped_dark_oak_log')
        c.set(x,28,584,D)
        c.set(x,29,584,F)
        for z in (582,586):
            c.set(x,24,z,'bricks')
        c.set(x,25,582,'cut_copper')
    for x in (317,323):
        c.set(x,29,584,D)
        c.set(x,28,584,'chain')
        c.set(x,27,584,'lantern[hanging=true]')
    c.set(320,29,584,'dark_oak_log[axis=x]')
    c.set(320,26,584,'water_cauldron[level=2]')
    c.box(317,30,583,323,30,585,R)
    c.box(318,31,584,322,31,584,H)
    for x in (317,323):
        c.set(x,31,584,'cut_copper')
    for z in (582,586):
        c.box(317,30,z,323,30,z,H)
    for x in (318,322):
        shutters(c,x,25,585,'south','dark_oak')
    # The spillway curves around the stalls. Set the basin directly into the
    # floor, with two plank crossings aligned to the side of the market.
    wet = {(x,z) for x in (315,316) for z in range(587,599)}
    wet.update((x,z) for x in (317,318) for z in (587,588))
    wet.update((x,z) for x in range(310,315) for z in (597,598))
    for x,z in sorted(wet):
        c.set(x,22,z,'mossy_stone_bricks')
        c.set(x,23,z,'water')
        for u,v in ((x-1,z),(x+1,z),(x,z-1),(x,z+1)):
            if (u,v) not in wet:
                c.set(u,23,v,'weathered_divine_stone' if (u+v)%3 else B)
    for z in (590,591,596):
        c.box(314,23,z,317,23,z,'stripped_spruce_log[axis=x]')
    c.set(316,24,588,'lily_pad')
    c.set(315,24,594,'lily_pad')
    for x,z in ((317,587),(311,599),(317,595),(323,583)):
        c.set(x,23,z,'moss_block')
        c.set(x,24,z,'flowering_azalea' if x%3==2 else 'azalea')
    # An inset path around the ring and a change of material at the approaches.
    for x in range(310,332):
        for z in range(562,606):
            if c.get(x,23,z) not in (T,S):
                continue
            d = (x-320)**2+(z-584)**2
            if 19<=d<=26 or (x in (318,322) and z>590):
                c.set(x,23,z,'weathered_divine_stone')
            elif (z in (581,587) and x<316) or (x,z) in ((319,589),(321,589),(318,593),(322,593)):
                c.set(x,23,z,'cut_sandstone')
            elif 27<=d<=38 and (x+z)%2==0:
                c.set(x,23,z,E)
            elif ((x-305)*13+z*17)%31 in (1,2,5):
                c.set(x,23,z,'smooth_sandstone' if d%3 else B)
    for x,z in ((318,590),(322,590),(320,579),(320,589),(313,584)):
        c.set(x,23,z,F)


def stalls(c):
    # A potter's stall, cloth seller, grain and fruit booths. The counters use
    # actual goods and working basins instead of full-height crate walls.
    c.box(312,24,590,313,25,591,A)
    c.set(312,24,590,'loom')
    c.set(312,24,591,'composter[level=6]')
    c.set(313,24,590,'bricks')
    c.set(313,25,590,'orange_terracotta')
    c.set(313,24,591,'water_cauldron[level=3]')
    c.set(313,25,589,'lantern')
    c.set(312,25,589,'red_glazed_terracotta[facing=south]')
    c.set(311,24,590,'hay_block[axis=x]')
    c.set(311,25,590,'white_candle[candles=3,lit=true]')
    c.box(311,27,586,311,27,590,'cyan_wool')
    c.box(313,27,586,313,27,590,'light_blue_wool')
    for x,z in ((313,579),(327,584),(315,567),(325,600)):
        # A raised centre, scalloped hem and exposed timber rail.
        c.box(x-2,28,z,x+2,28,z,'stripped_spruce_log[axis=x]')
        c.box(x-1,24,z+2,x+1,24,z+2,L)
        c.set(x-2,25,z+2,'lantern[hanging=true]')
        c.set(x-2,26,z+2,'stripped_dark_oak_log')
        c.set(x,25,z+2,'cake[bites=2]' if x<320 else 'pumpkin')
        c.set(x+1,25,z+2,'melon' if z<580 else 'hay_block')
        c.set(x-1,25,z+2,'composter[level=5]')
        for j in (-2,2):
            c.set(x+j,24,z+1,D)
        for i in (-1,0,1):
            shutters(c,x+i,24,z+3,'south')
    c.set(313,25,580,'honeycomb_block')
    c.set(314,25,580,'hay_block[axis=x]')
    c.set(311,24,580,'stripped_dark_oak_log')
    c.set(311,25,580,'lantern')
    c.set(314,24,578,'blue_wool')
    c.set(312,24,577,'light_blue_wool')
    # Outer alleys carry stockpiles, a handcart with a pair of drag poles,
    # and a slatted divider beside the dye-seller's shaded workbench.
    for x,z in ((301,565),(303,574),(331,589),(323,563),(337,561),(288,591)):
        c.set(x,24,z,'hay_block')
        c.set(x+1,24,z,'hay_block[axis=x]')
        c.set(x,25,z,'hay_block[axis=z]')
        c.set(x-1,24,z,'composter[level=4]')
        c.set(x+1,25,z,'pumpkin')
    c.box(320,24,572,322,24,575,L)
    c.box(320,25,572,321,25,573,'melon')
    c.set(322,25,572,'pumpkin')
    for x in (320,322):
        c.box(x,24,576,x,24,577,'stripped_dark_oak_log[axis=z]')
        shutters(c,x-1 if x==320 else x+1,24,574,'west' if x==320 else 'east','dark_oak')
    # Small pavement runners follow the face of the ceramics stalls.
    for z in (586,592):
        for x in (310,311,312,313):
            if c.get(x,24,z)==A:
                c.set(x,24,z,'brown_carpet' if x%3 else 'orange_carpet')


def bridge_gallery(c):
    # Carved piers frame a 5 × 4 clear passage. The podium is one block thick.
    for x in (306,309):
        for z in (580,588):
            c.box(x,24,z,x,26,z,S)
            c.set(x,27,z,E)
            c.set(x,28,z,F)
        for z in (581,587):
            c.set(x,27,z,S)
        for z in range(581,588):
            c.set(x,28,z,E if z in (583,585) else B)
    for z in (577,578,579,580,587,588,589,590):
        c.set(309,28,z,E if z%2 else B)
        c.set(309,29,z,P)
    for z in (579,589):
        c.set(309,29,z,F)
        c.set(309,30,z,'lantern')
    for z in (578,590):
        c.box(310,26,z,310,28,z,'light_blue_wool')
        c.set(310,25,z,FROST)
        c.set(310,29,z,W)
    # A shallow, double-hipped slate cornice with hooked copper end pieces.
    c.box(298,33,571,310,33,578,R)
    c.box(299,34,572,309,34,577,R)
    c.box(300,35,573,308,35,576,R)
    c.box(300,36,574,308,36,575,H)
    for x in (298,310):
        for z in (571,578):
            c.set(x,34,z,'cut_copper')
            c.set(x,35,z,H)
    for x in (299,304,309):
        for z in (572,577):
            c.set(x,29,z,S)
            c.set(x,32,z,E)
            c.set(x,33,z,F)
            c.set(x,32,z+1,'stripped_dark_oak_log')
    c.box(298,32,578,309,32,578,'stripped_dark_oak_log[axis=x]')
    for x in (301,306):
        c.set(x,31,578,'chain')
        c.set(x,30,578,'lantern[hanging=true]')
    # Blue and white cloth hangs from both ends. The priest's sight line is
    # open on the east parapet, between the two lamps.
    for x in (299,303):
        c.box(x,30,578,x+1,31,578,BLUE)
        c.set(x,29,578,FROST)
    for x,z in ((299,571),(305,571),(298,579)):
        c.set(x,24,z,'moss_block')
        c.set(x,25,z,'flowering_azalea')
    for x in (298,304):
        c.box(x,24,577,x,27,577,S)
        c.set(x,27,577,E)
    c.box(299,27,576,303,27,577,'stripped_dark_oak_log[axis=x]')
    c.set(301,26,577,'lantern[hanging=true]')


def crowded_street(c):
    well_fittings(c)
    stalls(c)
    bridge_gallery(c)

