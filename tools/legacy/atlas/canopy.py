"""H02–07, visits A/B and the upper end of the great lift. Feet use absolute atlas Y."""
from math import sin, cos, pi

from canopy_fabric import (AIR, BARK, PALE, DECK, TRIM, STONE, PETAL, SLAB, ROOF, COPPER,
                           LEAF, LEAF2, BLOOM, WHITE, SIDES, bridge, fungus, island,
                           lamp, limb, natural, railing, ring, trunk)
from canopy_town import (arch, first_landing, house, lift, pavilion, plaza, roof)


def knuckle(c,x,y,z,r=2):
    """A split spur with cut growth rings, usable as real cover."""
    c.disc(x,y,z,r+1,BARK)
    c.disc(x,y+1,z,r,BARK)
    c.disc(x,y+2,z,r,PALE)
    c.disc(x,y+3,z,r-1,BARK)
    c.set(x,y+4,z,'moss_block')
    c.set(x,y+5,z,WHITE)
    c.box(x-1,y+2,z+r,x+1,y+2,z+r,LEAF2)


def climb(c,x,z,low,high):
    """Ladder faces south. The top step is immediately north of its last rung."""
    c.box(x-1,low,z-1,x+1,high-1,z-1,BARK)
    c.box(x,low,z,x,high+2,z,AIR)
    c.box(x,low,z,x,high-1,z,'ladder[facing=south]')
    c.box(x,high,z-1,x,high+2,z-1,AIR)
    c.set(x,high-1,z-1,PETAL)
    c.safe((x-3,low-2,z-3,x+3,low+3,z+3))
    c.safe((x-3,high-2,z-3,x+3,high+3,z+3))


def canopy(c):
    # Travel over the grain itself. The cut terraces are confined to the spawn,
    # two patrol platforms, and the foot of the rear ladder.
    natural(c,(86,456,184,7),(111,456,184,9),(133,446,177,6),
            (141,444,176,6),(158,444,176,8),(169,438,165,5),
            (194,426,150,7),(211,426,150,7),(222,417,158,5),
            (234,409,166,7),(245,409,166,8),(261,399,150,5),
            (267,399,146,7),(287,399,146,9),(296,392,137,6),
            (310,378,123,6),(316,376,114,6),(336,356,94,5),(341,356,92,5))
    c.disc(96,455,184,10,PALE,9)
    c.disc(96,455,184,8,TRIM,7,7)
    c.disc(96,455,184,2,PETAL)
    for s in SIDES:
        c.set(103,456,184+4*s,LEAF)
        c.set(103,457,184+4*s,WHITE)
        lamp(c,100,456,184+6*s)
        limb(c,(88,452,184+4*s,3),(90,461,184+5*s,2),(91,464,184+s,1))
    c.box(92,456,181,100,460,187,AIR)
    c.marker('h02_return','legacy_return',93,456,184,title=('回到来处','Return home'))
    c.marker('h02_rest','legacy_rest',96,456,181,target=(96,456,184),yaw=-90,
             title=('圣树树冠','Haligtree Canopy'))
    c.waypoint('h02',96,456,184)
    # Catch shelves below the first turn. From below the bright rungs are
    # visible against the solid dark bark which supports every ladder block.
    for x,y,z,r in ((111,452,171,7),(120,447,167,7),(132,441,164,9),
                    (150,438,167,7),(163,431,170,7)):
        fungus(c,x,y,z,r)
    c.box(130,440,167,134,440,175,PALE+'[axis=z]')
    c.box(130,441,165,134,444,175,AIR)
    climb(c,132,173,441,446)
    c.waypoint('h02_shelf',132,441,174)
    knuckle(c,146,444,173,1)
    c.post('h02_chime','chime_bloom','h02_fork',(154,444,176),
           (141,442,170,158,449,182),yaw=90)
    c.waypoint('h02_fork',151,444,176)
    # Two thick tree knots mark the first deliberately flat beetle run.
    knuckle(c,196,426,146)
    knuckle(c,208,426,154)
    c.post('h03_first','wood_beetle','h03_trunk',(198,426,150),
           (194,425,144,211,430,156),yaw=90,patrol=(204,426,150))
    c.waypoint('h03',239,409,166)
    lamp(c,237,409,163)
    knuckle(c,272,399,142,1)
    c.disc(280,399,143,2,PALE)
    c.disc(280,400,143,2,'moss_block')
    bounds=(266,397,139,283,406,151)
    c.post('h03_borer','wood_beetle','h03_crossing',(274,399,147),bounds,yaw=73)
    c.post('h03_chime','chime_bloom','h03_crossing',(280,401,143),bounds,yaw=67)
    c.waypoint('h03_fork',277,399,146)
    # Broad, secondary fungi break the long view of the descent into town.
    for x,y,z,r in ((297,386,121,7),(311,372,134,8),(326,363,125,9),(332,356,76,8)):
        fungus(c,x,y,z,r)


def shed(c):
    # Ochre shelves spiral off the south side of H03 and into the bark.
    for x,y,z,r in ((235,407,185,8),(229,404,202,9),(219,400,218,9),
                    (212,397,232,9),(210,394,247,11),(208,392,264,14)):
        fungus(c,x,y,z,r)
    natural(c,(239,409,166,4),(237,408,180,4),(234,406,194,5),
            (219,400,220,4),(207,392,254,5),(208,392,270,6))
    # Tips on the way down remain continuous even where the cap narrows.
    for x,y,z in ((237,408,180),(234,406,194),(219,400,220),(207,392,254)):
        c.disc(x,y-1,z,3,'brown_mushroom_block')
        c.set(x+2,y,z,WHITE)
    c.box(192,392,257,222,403,283,AIR)
    island(c,207,392,270,15,13)
    house(c,'shed',198,392,273,-1,'bridge',5,6)
    c.box(197,392,261,214,395,264,AIR)
    c.box(197,391,261,214,391,264,DECK)
    c.box(213,392,267,215,393,272,PALE+'[axis=z]')
    c.box(214,394,268,214,394,271,BARK+'[axis=z]')
    lamp(c,204,392,279)
    c.waypoint('h_a',208,392,270)
    c.post('ha_borer','wood_beetle','ha_wood',(210,392,273),
           (204,391,264,218,396,277),yaw=180)
    c.marker('ha_resin','legacy_cache',199,392,275,
             reward=[('shroomlight',6),('honeycomb_block',4),('haligtree_ashwood',10)],
             title=('木料棚的树脂灯','Resin lights of the wood shed'))
    # The rear climb emerges beyond the flower's firing arc. Stand on the
    # north lip and turn around to see the same two defenders from H03.
    natural(c,(220,392,270,5),(235,392,270,5),(267,389,248,6),
            (285,387,218,5),(289,387,184,6),(288,387,154,5))
    c.box(285,385,150,291,386,159,BARK)
    c.box(285,387,150,291,398,160,AIR)
    climb(c,288,152,387,398)
    c.waypoint('ha_under',288,387,153)
    c.waypoint('ha_rear',288,398,151)
    c.safe((284,396,149,292,402,155))


def bells(c,x,y,z,span):
    """Cast copper ornaments have a free clapper below the lip. No bell entities."""
    c.box(x-span,y+8,z,x+span,y+8,z,PALE+'[axis=x]')
    for side in (-1,0,1):
        a=x+side*(span-1)
        low=y+(4 if side else 3)
        c.box(a,low+2,z,a,y+7,z,'chain')
        c.box(a-1,low,z-1,a+1,low+1,z+1,COPPER)
        c.set(a,low-1,z,'gold_block')
        c.set(a,low+1,z-1,PETAL)
        c.set(a,low+1,z+1,PETAL)


def four_bridges(c):
    # Enter from the northwest, return west via the trefoil lift, search
    # the eastern bells or follow the red banners northeast to the stage.
    bridge(c,(518,332,124),(551,309,178),4,4)
    island(c,558,309,192,19,16)
    c.disc(558,308,192,15,STONE)
    c.disc(558,308,192,13,TRIM,inner=12)
    c.disc(558,308,192,9,DECK)
    c.disc(558,308,192,4,PETAL,inner=3)
    pavilion(c,558,309,192,7)
    c.waypoint('h06',558,309,192)
    c.post('h06_flower','chime_bloom','h06_porch',(562,309,194),
           (549,308,183,567,314,201),yaw=130)
    for s in SIDES:
        lamp(c,544,309,192+s*5)
        c.set(543,308,192+s*2,PETAL)
        lamp(c,572,309,195+s*5)
    c.box(541,308,192,549,308,192,PETAL)
    for sign in SIDES:
        c.box(542,309,192+sign*4,542,315,192+sign*4,STONE)
    c.box(542,315,188,542,315,196,STONE)
    c.set(542,315,192,PETAL)
    c.set(542,314,192,'lantern[hanging=true]')
    bridge(c,(540,309,192),(472,309,192),4,3)
    c.disc(469,308,192,7,STONE)
    c.disc(469,307,192,6,BARK)
    c.disc(469,306,192,4,TRIM)
    lamp(c,469,309,197)
    bridge(c,(466,309,192),(359,309,192),4,6)
    island(c,349,309,192,10,10)
    c.disc(349,308,192,5,PETAL)
    bridge(c,(349,309,182),(349,309,120),4,3)
    c.waypoint('h06_west',349,309,192)
    # The two hanging bells at the entrance point to the package at B.
    c.box(574,309,192,574,317,192,PALE)
    c.box(574,309,198,574,317,198,PALE)
    c.box(574,317,192,574,317,198,PALE+'[axis=z]')
    for z in (194,196):
        c.box(574,315,z,574,316,z,'chain')
        c.set(574,314,z,COPPER)
    bridge(c,(576,309,195),(660,306,201),4,6)
    island(c,674,306,201,14,13)
    pavilion(c,674,306,201,7)
    bells(c,674,306,201,5)
    for s in SIDES:
        lamp(c,665,306,201+s*5)
        c.box(662,306,201+s*9,685,306,201+s*9,LEAF)
    c.marker('hb_parcel','legacy_cache',677,306,201,
             reward=[('bell',1),('waxed_cut_copper',5),('chain',6)],
             title=('风铃下的旧包裹','Parcel under the chimes'))
    c.post('hb_keeper','wick_snipper','hb_keeper',(671,306,202),
           (665,305,195,682,311,207),yaw=90)
    c.waypoint('h_b',674,306,201)
    bridge(c,(572,309,183),(683,296,104),5,6)
    for z in (178,188):
        c.box(570,309,z,570,318,z,PALE)
        c.box(571,312,z,571,317,z,'red_wool')
        c.set(571,311,z,'yellow_wool')


def stage(c):
    # Dry 23-block circle. The two terrace rows are solid cover. A clear
    # outer walk runs behind them and returns to both sides of the bell frame.
    x,y,z=710,296,104
    for i in range(13):
        c.disc(x,y-2-i,z,27-i,TRIM if i%4==0 else BARK)
    c.disc(x,y-1,z,28,STONE)
    c.disc(x,y-1,z,26,TRIM,inner=24)
    c.disc(x,y-1,z,22,DECK,inner=17)
    c.disc(x,y-1,z,16,TRIM,inner=13)
    c.disc(x,y-1,z,11,PETAL,inner=10)
    c.disc(x,y-1,z,5,TRIM)
    c.disc(x,y-1,z,4,PETAL,inner=3)
    c.set(x,y-1,z,PETAL)
    for i in range(16):
        dx,dz=round(25*cos(i*pi/8)),round(25*sin(i*pi/8))
        if abs(dz)<7:
            continue
        a,b=x+dx,z+dz
        c.box(a-1,y-5,b-1,a+1,y+8,b+1,STONE)
        c.box(a-2,y+8,b-2,a+2,y+9,b+2,TRIM)
        c.set(a,y+10,b,COPPER)
        c.set(a,y+11,b,'lantern')
        c.set(a,y+3,b+(2 if dz<0 else -2),PETAL)
        limb(c,(x+dx,y-3,z+dz,2),(x+dx//2,y-13,z+dz//2,3),wood=PALE)
    for side in SIDES:
        for i in range(-14,15):
            d=15-max(0,abs(i)-6)
            c.box(x+i,y,z+side*d,x+i,y+1,z+side*(d+1),STONE)
            c.set(x+i,y,z+side*(d-1),TRIM)
            if i%5==0:
                c.set(x+i,y+1,z+side*d,PETAL)
            c.set(x+i,y-1,z+side*(d+4),PALE+'[axis=x]')
        c.box(702,y,104+side*5,704,y+(2 if side==-1 else 4),104+side*6,TRIM)
        c.set(703,y+1,104+side*5,PETAL)
        lamp(c,696,y,104+side*16)
        lamp(c,724,y,104+side*16)
    c.waypoint('h07',x,y,z)
    c.waypoint('h07_gallery',710,y,123)
    bounds=(699,295,93,721,302,115)
    c.post('h07_bell','bell_captain','h_stage',(710,296,104),bounds,yaw=90,once=True)
    c.post('h07_pole','pole_guard','h_stage',(706,296,102),bounds,yaw=90,once=True)
    c.post('h07_eave','eave_archer','h_stage',(716,296,106),bounds,yaw=93,once=True)

    # Backstage store, guarded reward and unguarded rest leading straight
    # through a nine-wide joint to the ladder on the far side of u=778.
    island(c,745,296,106,14,15)
    c.box(730,295,101,778,295,111,PALE+'[axis=x]')
    c.box(752,293,101,778,294,111,BARK+'[axis=x]')
    for side in SIDES:
        z=106+side*5
        for i in range(755,779):
            railing(c,i,296,z,'x')
        for i in (759,770):
            lamp(c,i,296,z)
    for z in (97,115):
        for x in (738,749):
            c.box(x-1,294,z-1,x+1,310,z+1,PALE)
            c.box(x-2,308,z-2,x+2,309,z+2,STONE)
            c.set(x,310,z,PETAL)
        c.box(738,310,z,749,310,z,PALE+'[axis=x]')
        bells(c,744,302,z,5)
        c.box(737,311,z-2,750,311,z+2,ROOF)
        c.box(737,312,z-1,750,312,z+1,COPPER)
    arch(c,755,296,106,5,10,'z')
    c.marker('h07_cache','legacy_cache',739,296,112,requires=('h_stage_clear',),
             reward=[('elphael_inlay',12),('gold_ingot',2),('verdigris_tiles',24)],
             title=('钟架下的酬礼','Bell frame offerings'))
    c.marker('h07_rest','legacy_rest',747,296,103,target=(747,296,106),yaw=-90,
             title=('圣树大舞台','Haligtree Grand Stage'))
    c.waypoint('h07_rest',747,296,106)
    c.waypoint('h07_joint',778,296,106)


def build(c):
    trunk(c)
    canopy(c)
    shed(c)
    first_landing(c)
    lift(c)
    plaza(c)
    four_bridges(c)
    stage(c)
