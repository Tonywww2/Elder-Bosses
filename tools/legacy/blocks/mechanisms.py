"""Hand-built, texel-aligned fittings. Each mechanism has one shared lit property."""

BRASS = 'hammered_brass'
BRONZE = 'forged_bronze'
WOOD = 'hoist_oak'
WAX = 'ordina_wax'
FIRE = 'resting_ember'
ICE = 'northlight'
STONE = 'belurat_sandstone'
WHITE = 'elphael_marble'
THORN = 'thorn_lattice'
FACES = ('west', 'down', 'north', 'east', 'up', 'south')


class Model:
    """All boxes use Minecraft's world-aligned 1:1 UV projection."""
    def __init__(self):
        self.boxes = []

    def box(self, texture, x, y, z, x2, y2, z2, *, lid=None, front=None):
        skins = dict.fromkeys(FACES, texture)
        if lid:
            skins['up'] = lid
        if front:
            skins['north'] = skins['south'] = front
        self.boxes.append(((x, y, z, x2, y2, z2), skins))

    def ring(self, texture, radius, y, y2, **kwargs):
        self.box(texture, 8-radius, y, 8-radius, 8+radius, y2, 8+radius, **kwargs)

    def bake(self, name, bounds):
        extents = [op(box[axis] for box, _ in self.boxes)
                   for op, axes in ((min, range(3)), (max, range(3, 6))) for axis in axes]
        if extents != bounds:
            raise ValueError(f'{name}: occupancy {extents} differs from {bounds}')
        elements, textures = [], {}
        for box, skins in self.boxes:
            if not all(box[i] < box[i+3] for i in range(3)):
                raise ValueError(f'{name}: degenerate box {box}')
            faces = {}
            for i, (face, tile) in enumerate(skins.items()):
                # Remove hidden faces where an adjacent solid covers a whole face.
                if any(other[(i+3) % 6] == box[i]
                       and all(other[j] <= box[j] and other[j+3] >= box[j+3]
                               for j in range(3) if j != i % 3)
                       for other, _ in self.boxes):
                    continue
                textures[tile] = 'elder_bosses:block/legacy/' + tile
                faces[face] = {'texture': '#' + tile}
                if box[i] == (0 if i < 3 else 16):
                    faces[face]['cullface'] = face
            if faces:
                elements.append({'from': box[:3], 'to': box[3:], 'faces': faces})
        textures['particle'] = next(iter(textures.values()))
        return {'parent': 'minecraft:block/block', 'textures': textures, 'elements': elements}


def gateway(m, lit, snow):
    stone = WHITE if snow else STONE
    glow = ICE if snow else FIRE
    m.box(stone, 1, 0, 2, 15, 2, 14)
    m.box(BRASS, 2, 2, 3, 14, 3, 13)
    m.box(stone, 5, 3, 5, 11, 5, 11)
    m.box(stone, 3, 5, 5, 13, 13, 11, front='snow_tablet' if snow else 'tower_tablet')
    if snow:
        # Candle shrine with stepped gable, inset wick, and two shorter side lights.
        m.box(stone, 2, 13, 4, 14, 14, 12)
        m.box(stone, 4, 14, 5, 12, 15, 11)
        m.box(BRASS, 6, 15, 6, 10, 16, 10)
        for x in (2, 12):
            m.box(BRONZE, x, 3, 4, x+2, 5, 12)
            m.box(WAX, x, 5, 3, x+2, 8, 5)
            m.box(WAX, x, 5, 11, x+2, 8, 13)
            for z in (3, 11):
                m.box(glow if lit else BRASS, x, 8, z, x+2, 10 if lit else 9, z+2)
    else:
        # Twin spires share the lower city's spiral rosette and a golden capstone.
        for x in (2, 11):
            m.box(BRONZE, x, 3, 3, x+3, 5, 13)
            for z in (4, 11):
                m.box(BRASS, x, 5, z, x+3, 13, z+1)
            m.box(stone, x, 13, 4, x+3, 15, 12)
            m.box(BRASS, x, 15, 5, x+3, 16, 11)
        m.box(BRASS, 5, 13, 5, 11, 14, 11)
    for z in (4, 11):
        m.box(glow if lit else BRASS, 7, 6, z, 9, 12 if lit else 10, z+1)


def winch(m, lit, cloth):
    m.box(WOOD, 0, 0, 2, 16, 2, 14)
    for x in (1, 12):
        m.box(BRONZE, x, 2, 3, x+3, 4, 13)
        m.box(WOOD, x, 4, 5, x+3, 11, 11)
        m.box(BRASS, x, 11, 5, x+3, 12, 11)
    m.box(BRASS, 0, 7, 7, 1, 10, 10)
    m.box(BRONZE, 15, 7, 7, 16, 10, 10)
    # The handle drops to the other side of the wheel as the axle turns.
    z = 11 if lit else 3
    m.box(BRASS, 15, 8, 10 if lit else 4, 16, 10, 12 if lit else 7)
    m.box(FIRE if lit else BRASS, 14, 9, z, 15, 11, z+2)
    roll = 'hoist_sash' if cloth else 'hoist_chain'
    m.box(roll, 4, 5, 4, 12, 11, 12)
    m.box(roll, 4, 6, 3, 12, 10, 4)
    m.box(roll, 4, 6, 12, 12, 10, 13)
    m.box(roll, 4, 11, 5, 12, 12, 11)
    for x in (1, 12):
        m.box(BRONZE, x, 12, 6, x+3, 14, 10)
    m.box(FIRE if lit else BRONZE, 5, 2, 4, 11, 3, 12)


def mechanism(name, lit, shape):
    m = Model()
    b, ring = m.box, m.ring
    if name in ('belurat_gateway', 'ordina_gateway'):
        gateway(m, lit, name == 'ordina_gateway')
    elif name == 'legacy_return':
        ring(BRONZE, 7, 0, 2)
        ring(BRASS, 6, 2, 3)
        ring(ICE, 4, 3, 7)
        ring(BRONZE, 6, 7, 8)
        ring(BRASS, 7, 8, 10, lid='legacy_compass_lit' if lit else 'legacy_compass')
        for x, z in ((1, 7), (7, 1), (13, 7), (7, 13)):
            b(ICE if lit else BRONZE, x, 10, z, x+2, 11, z+2)
    elif name == 'legacy_rest':
        ring(STONE, 6, 0, 2)
        ring(BRASS, 5, 2, 3)
        ring(BRONZE, 3, 3, 5)
        ring(BRASS, 5, 5, 6)
        ring(BRONZE, 6, 6, 7)
        ring(BRASS, 5, 7, 8, lid=FIRE if lit else BRONZE)
        ring(FIRE if lit else BRASS, 3 if lit else 2, 8, 10)
        b(FIRE, 6 if lit else 7, 10, 7, 9, 12, 9)
        b(FIRE, 6 if lit else 8, 12, 7, 8 if lit else 9, 14, 8)
        if lit:
            b(FIRE, 10, 10, 6, 11, 13, 8)
            b(FIRE, 5, 10, 9, 7, 11, 11)
    elif name in ('sluice_winch', 'chain_winch'):
        winch(m, lit, name == 'sluice_winch')
    elif name == 'legacy_lift':
        ring(BRONZE, 6, 0, 2)
        for x in (2, 12):
            b(ICE if lit else BRONZE, x, 2, 6, x+2, 12, 10)
        b(WOOD, 2, 12, 5, 14, 14, 11)
        ring(ICE if lit else BRASS, 2, 14, 15)
        ring(BRONZE, 1, 10, 12)
        ring('bell_skirt', 2, 9, 10)
        ring('bell_skirt', 3, 6, 9)
        ring(BRASS, 4, 5, 6)
        ring(ICE if lit else BRONZE, 1, 3, 5)
    elif name == 'ordina_candle':
        ring(WHITE, 5, 0, 2)
        ring(BRASS, 4, 2, 3)
        ring(BRONZE, 2, 3, 5)
        ring(BRASS, 4, 5, 6)
        ring(WAX, 3, 6, 7)
        ring(WAX, 2, 7, 13)
        b(WAX, 9, 9, 5, 10, 13, 6)
        b(WAX, 7, 11, 10, 8, 13, 11)
        if lit:
            b(FIRE, 6, 13, 7, 9, 15, 9)
            b(FIRE, 8, 15, 7, 9, 16, 9)
        else:
            b(BRONZE, 7, 13, 7, 8, 16, 8)
    elif name == 'thorn_seal':
        ring(THORN, 7, 0, 2)
        ring(BRASS, 5, 2, 3)
        ring(THORN, 4, 3, 5)
        ring(FIRE if lit else BRONZE, 3, 5, 12)
        ring(FIRE if lit else THORN, 2, 12, 15)
        ring(FIRE if lit else THORN, 1, 15, 16)
        for x, z in ((2, 6), (10, 3), (5, 11)):
            h = 6 if lit else 12
            b(THORN, x, 5, z, x+3, h, z+2)
            b(FIRE if lit else THORN, x+1, h, z, x+2, h+2, z+1)
    elif name == 'legacy_cache':
        b(BRONZE, 1, 0, 3, 15, 2, 13)
        b(WOOD, 2, 2, 4, 14, 8, 12, front='casket_trim')
        b(BRASS, 1, 8, 3, 15, 9, 13)
        b(WOOD, 2, 9, 4, 14, 11, 12, lid='casket_trim')
        for x in (3, 12):
            for z in (3, 12):
                b(BRASS, x, 2, z, x+1, 8, z+1)
        for z in (3, 12):
            b(ICE if lit else BRASS, 7, 5, z, 9, 8, z+1)
    elif name == 'legacy_latch':
        b(BRONZE, 1, 0, 2, 15, 3, 14)
        b(BRASS, 2, 3, 3, 14, 4, 13)
        ring(BRONZE, 3, 4, 7)
        for step in range(3):
            x = 7 + (step if lit else -step)
            b(BRASS, x, 7+step*2, 7, x+2, 9+step*2, 9)
        x = 8 if lit else 4
        b(ICE if lit else WOOD, x, 13, 5, x+4, 14, 11)
    else:
        raise ValueError(name)
    return m.bake(name, shape)
