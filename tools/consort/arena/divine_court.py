"""Final-size stonework for the open court, applied after the horizontal resample."""
from math import atan2, cos, hypot, pi, sin

STONE = 'weathered_divine_stone'
TILE = 'divine_flagstone'
CRACK = 'cracked_divine_flagstone'
BRICK = 'divine_masonry'
DARK = 'divine_foundation'
FLUTE = 'divine_pillar[axis=y]'
CAP = 'divine_stone_slab[type=bottom,waterlogged=false]'
FACE = 'root_relief_stone[facing=south]'
AIR = 'air'


def grain(x, z):
    bits = (x * 374761393 + z * 668265263 + 1274126177) & 0xffffffff
    bits = ((bits ^ (bits >> 13)) * 1274126177) & 0xffffffff
    return (bits ^ (bits >> 16)) / 4294967296


def eroded_ash(x, z):
    # Break up the doubled cells in the old ash patches along the prevailing wind.
    if x*x+z*z > 68**2: return False
    streak = sin(.82*z+.33*x+.9*cos(.34*x)) + .65*sin(.63*x-.21*z)
    return abs(x)<9 or hypot(x,z)<19 or streak+grain(x,z)<.04


def paving(x, z):
    """Worn processional way. All inlays replace full floor blocks, never the air above."""
    a = abs(x)
    r = hypot(x, z)
    t = atan2(x, z)
    wear = sin(.17*x + .09*z) + .75*cos(.23*z - .11*x) + .55*sin(.39*x + .31*z)
    chip = grain(x, z)
    tile = CRACK if wear + chip*.9 < -.02 else TILE
    # A pair of narrow inset courses follows the ash-buried paving to the stairs.
    if a <= 9 and abs(z) >= 17:
        if a in (6, 9) and wear + chip > -.7:
            return BRICK if a == 9 else DARK
        if 6 < a < 9:
            return tile if (z+2) % 9 else BRICK
        if a < 6 and wear + chip > -.22:
            return BRICK if (z+1) % 8 == 0 and a > 1 else tile
    # Eight tapered leaves surround a quiet limestone centre. Incomplete outer
    # arcs read as the remains of a mosaic, well inside the gameplay boundary.
    if r <= 21:
        sector = (t + pi/8) % (pi/4) - pi/8
        d = abs(r*sin(sector))
        end = 18 if cos(4*t) > 0 else 14
        edge = min((r-3)*.37, (end-r)*.54)
        if r < 3: return STONE
        if 3 <= r < 4.1: return BRICK
        if 18.5 <= r < 19.7 and wear + chip > -.5: return BRICK
        if 16.5 <= r < 18.5 and d > 2 and wear + chip > -.3: return tile
        if edge > -.6 and d <= edge + .7:
            if d >= edge - .45: return DARK if chip > .15 else BRICK
            return TILE if d < .6 else STONE
        return CRACK if wear < -.8 else STONE
    if 39 <= r <= 46 and wear + .9*chip > -.45 and abs(sin(6*t+.15)) > .12:
        if 40 <= r < 41 or 44 <= r < 45: return BRICK
        if 41 <= r < 44: return tile if abs(sin(24*t)) > .2 else BRICK
    # Broken radial joints and wind-scoured fields of pale ash between courses.
    if 22 < r < 53 and abs(sin(8*t))*r < 4 and wear > .15: return CRACK
    if wear < -1.15 and chip > .18: return STONE
    if wear > 1.3 and chip > .07: return tile
    return None


def gate(edits):
    # Unequal crests, a narrow split open to the sky, and steep eroded flanks.
    # Keep the protected gate volume and the landing in front of it intact.
    crests = {
        -1: [0, 0, 29, 31, 32, 32, 34, 35, 33, 34, 36, 35, 36, 38, 39, 38, 40, 39, 37, 33, 28],
         1: [0, 0, 30, 32, 33, 34, 33, 32, 35, 36, 35, 36, 38, 39, 37, 38, 39, 40, 38, 32, 27]}
    for side in (-1, 1):
        for y in range(5, 41):
            # A cut through the whole mass, so the sky is visible even at eye level.
            throat = 4.8 - 2.6 * min(1, (y-5)/25) + .6*sin(y*.31 + side)
            for a in range(1, 21):
                x = side*a
                # Scalloped stone fins grow out of the foot and curve towards the tips.
                u = a - 2.3*sin(y*.115 + side*.42) - 1.7*(y-20)/20
                ribs = cos(u*1.37 + .45*sin(y*.5)) + .48*sin(.71*u + y*.24)
                front = -77.4 + 1.5*ribs - .16*max(0, y-28) + 1.2*max(0, 1-(y-5)/10)
                back = -89.6 + .7*cos(.81*a + side) + .11*max(0,y-29)
                for z in range(-90, -74):
                    # Above the general air-clearing volume only the old
                    # crown's footprint is authored. Leave the rest untouched.
                    if y >= 30 and side > 0 and a not in range(3,19): continue
                    height = crests[side][a] - int(.17*(z+84)**2 + .8*sin(.85*z + a))
                    inside = (a >= throat + .06*(z+84)**2 and a <= 20.7 - .065*(z+84)**2
                              and back <= z <= front and y <= height)
                    if not inside:
                        edits[x,y,z] = AIR
                        continue
                    if z+1 > front or z-1 < back:
                        if ribs > .37: material = FACE if z+1 > front else 'root_relief_stone[facing=north]'
                        elif ribs < -.68: material = DARK if sin(y*.24+a) < .4 else BRICK
                        else: material = STONE if sin(.47*y+.7*a) > -.55 else CRACK
                    elif a < throat+1.8 and (z+int(y*.4))%5<3:
                        material = 'root_relief_stone[facing=' + ('east' if side < 0 else 'west') + ']'
                    else:
                        material = STONE if y < height-1 or grain(a,z) > .33 else CRACK
                    edits[x,y,z] = material
    # Splayed buttresses bridge the exposed steps to the rugged ribs.
    for side in (-1,1):
        for foot, end, depth, height in ((30,18,-86,19),(26,15,-81,25),(21,11,-78,16)):
            for y in range(2, height+1):
                v = max(0, y-4)/(height-4)
                reach = round(foot + (end-foot)*v**.78)
                for a in range(max(7, reach-4), reach+1):
                    for z in range(depth-2, depth+3):
                        if abs(z-depth)==2 and a in (reach,reach-4): continue
                        if a*a + (z+5)**2 <= 72**2: continue
                        mat = FACE if z == depth+2 else FLUTE if a == reach else STONE
                        if y <= 6: mat = BRICK if y != 6 else TILE
                        edits[side*a,y,z] = mat


def ruins(edits):
    def put(x,y,z,mat):
        # Only the outer terraces carry new built silhouettes.
        assert x*x + (z+5)**2 > 72**2 and x*x + z*z > 68**2, (x,y,z)
        edits[x,y,z] = mat

    def pier(x,z,base,top,broken=False):
        # Stepped octagonal foot, recessed faces, projecting abacus or sheared shaft.
        for dx in range(-3,4):
            for dz in range(-3,4):
                q = max(abs(dx),abs(dz))
                if abs(dx)+abs(dz) > 4: continue
                for y in range(-8,base+2):
                    put(x+dx,y,z+dz,DARK if y<base else BRICK if y==base else TILE)
                if q==3:
                    put(x+dx,base+2,z+dz,CAP)
                    continue
                if abs(dx)+abs(dz)>3: continue
                limit = top if not broken else top + (dx-dz)//2 + int(grain(x+dx,z+dz)*2)
                for y in range(base+2,limit+1):
                    mat = FLUTE if q==2 else BRICK
                    if y==base+2 or (y==top-1 and not broken): mat = STONE
                    elif q==2 and dz==2 and dx==0: mat = FACE
                    elif q==2 and (dx==0 or dz==0): mat = DARK
                    if broken and y==limit: mat = CRACK if grain(x+dx,z+dz)>.4 else CAP
                    put(x+dx,y,z+dz,mat)
                if not broken:
                    put(x+dx,top+1,z+dz,TILE)
        if not broken:
            for dx in range(-3,4):
                for dz in range(-3,4):
                    if abs(dx)+abs(dz)<=5:
                        put(x+dx,top+2,z+dz,BRICK)
                        put(x+dx,top+3,z+dz,CAP)

    for side in (-1,1):
        # The western arch has collapsed. Its springers break at different
        # heights, with a fallen section of the lintel lying on the terrace.
        spring = 11 if side<0 else 13
        pier(side*37,-82,1,spring)
        pier(side*49,-82,1,8 if side<0 else spring,side<0)
        pier(side*61,-82,-2,6 if side<0 else 9,True)
        for x in range(37,55):
            d = min(abs(x-i) for i in (37,49,61))
            if x <= 52:
                for z in range(-84,-79):
                    for y in range(-5,2): put(side*x,y,z,BRICK if y==0 else STONE)
            if side<0 and x>=43:
                if 43<=x<=51:
                    for z in range(-79,-76):
                        if (z==-77 and x>48) or (z==-79 and x<45): continue
                        for y in range(1,3+(x<46)):
                            put(-x,y,z,CRACK if y==1 else BRICK if y==2 else CAP)
                continue
            if x > 54: continue
            rise = (0,0,0,1,3,4,4)[d]
            for z in range(-83,-80):
                cornice = spring+8
                if side<0: cornice -= max(0,x-40)
                if x>51: cornice -= x-51
                for y in range(spring+2+rise,cornice+1):
                    mat = BRICK if y==spring+7 else TILE if y==spring+8 else STONE
                    if y==spring+2+rise: mat = FACE if z==-81 else DARK
                    put(side*x,y,z,mat)
                if cornice>=spring+2+rise and (x+side)%9 not in (0,1):
                    put(side*x,cornice+1,z,CAP)
        # Short fragments vary the outline without enclosing the open court.
        for x,z,base,west,east in [(75,-19,-2,9,5),(76,-5,-2,3,9),(73,20,-3,7,2),
                                   (62,43,-4,1,6),(17,73,-2,11,13),(17,83,-5,4,1)]:
            pier(side*x,z,base,west if side<0 else east,z!=73)


def court():
    edits = {}
    for x in range(-68,69):
        for z in range(-62,69):
            if x*x+z*z>68**2: continue
            mat = paving(x,z)
            # The altar has a small, flush diamond surround, visible from the stair.
            dist = abs(x-12)+abs(z-65)
            if dist<=3: mat = DARK if dist==2 else TILE if dist<2 else BRICK
            if 5<=x<=9 and z==65: mat = TILE
            if 5<=x<=9 and z in (64,66): mat = BRICK
            if mat: edits[x,0,z] = mat
    # Clear the duplicated stone plinth and the last block of parapet that
    # obscure the altar from the south. Leave the stair rail and pier intact.
    for x in range(10,13):
        for z in range(61,64):
            edits[x,1,z] = AIR
    edits[12,1,66] = AIR
    gate(edits)
    ruins(edits)
    return edits

