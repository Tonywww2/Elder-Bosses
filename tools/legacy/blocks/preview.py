"""Optional contact sheets. Read the exported pixels and project model elements at native UV scale."""
from math import ceil
from PIL import Image, ImageDraw

from build_regions import ASSETS, HERE, read

DEST = HERE.parents[2] / 'build/legacy'
DEST.mkdir(exist_ok=True, parents=True)
BG = '#282832'
TEXTURES = ASSETS / 'textures/block/legacy'


def masonry():
    names = list(read(HERE / 'masonry.json')['tiles'])
    sheet = Image.new('RGB', (5 * 212, ceil(len(names) / 5) * 218), BG)
    draw = ImageDraw.Draw(sheet)
    for i, name in enumerate(names):
        x, y = i % 5 * 212 + 10, i // 5 * 218 + 4
        tile = Image.open(TEXTURES / f'{name}.png')
        for dx in range(3):
            for dz in range(3):
                sheet.paste(tile.resize((64, 64), Image.Resampling.NEAREST), (x + dx * 64, y + dz * 64))
        draw.text((x, y+194), name)
        sheet.paste(tile, (x+176, y+194))
    sheet.save(DEST / 'masonry.png')


def project(name, scale):
    model = read(ASSETS / 'models/block' / f'{name}.json')
    pix = {key: Image.open(TEXTURES / (value.split('/')[-1]+'.png')).convert('RGB')
           for key, value in model['textures'].items()}
    out = Image.new('RGB', (scale * 24, scale * 26), BG)
    pen = ImageDraw.Draw(out)
    # Depth sort per texel, using the game's default projections for these three faces.
    tiles = []
    for section in model['elements']:
        x0, y0, z0 = section['from']
        x1, y1, z1 = section['to']
        for x in range(x0, x1):
            for z in range(z0, z1):
                if 'up' in section['faces']:
                    tiles.append((x+z+y1, 'up', section['faces']['up']['texture'][1:], x, y1, z))
        for y in range(y0, y1):
            for x in range(x0, x1):
                if 'south' in section['faces']:
                    tiles.append((x+y+z1, 'south', section['faces']['south']['texture'][1:], x, y, z1))
            for z in range(z0, z1):
                if 'east' in section['faces']:
                    tiles.append((x1+y+z, 'east', section['faces']['east']['texture'][1:], x1, y, z))

    def p(x, y, z):
        return round((12 + (x-z)*0.72)*scale), round((13-y*0.86 + (x+z)*0.35)*scale+scale)
    for _, face, tile, x, y, z in sorted(tiles):
        if face == 'up':
            u, v, shade = x, z, 1
            points = [p(x,y,z), p(x+1,y,z), p(x+1,y,z+1), p(x,y,z+1)]
        elif face == 'south':
            u, v, shade = x, 15-y, .87
            points = [p(x,y,z), p(x+1,y,z), p(x+1,y+1,z), p(x,y+1,z)]
        else:
            u, v, shade = 15-z, 15-y, .70
            points = [p(x,y,z), p(x,y,z+1), p(x,y+1,z+1), p(x,y+1,z)]
        pen.polygon(points, fill=tuple(round(n*shade) for n in pix[tile].getpixel((u, v))))
    return out


def mechanisms():
    names = [b['id'] for b in read(HERE / 'blocks.json') if b['type'] == 'mechanism']
    sheet = Image.new('RGB', (416 * 3, ceil(len(names)/3)*244), BG)
    draw = ImageDraw.Draw(sheet)
    for i, name in enumerate(names):
        x, y = i%3 * 416, i//3 * 244
        for offset, suffix in ((0,''), (204,'_lit')):
            sheet.paste(project(name+suffix, 8), (x+offset, y))
            sheet.paste(project(name+suffix, 1), (x+offset, y+207))
            draw.text((x+offset+30, y+216), name+suffix)
    sheet.save(DEST / 'mechanisms.png')


if __name__ == '__main__':
    masonry()
    mechanisms()
