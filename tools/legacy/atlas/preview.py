"""Optional isometric massing view. Read City sections directly, without exporting a map."""
from pathlib import Path

import numpy as np
from PIL import Image

from city import ROOT

PALETTE = {
    'belurat_sandstone':'C6AC8E', 'belurat_bricks':'B29B81', 'belurat_tiles':'DABEA0',
    'belurat_cornice':'C5884A', 'belurat_rosette':'EDB647', 'belurat_roof':'48566C',
    'belurat_roof_slab':'4C5A6D', 'belurat_brick_slab':'C4AB9C', 'belurat_roof_stairs':'48566C',
    'spruce_planks':'92624A', 'dark_oak_planks':'683B29', 'stripped_spruce_log':'755544',
    'blue_wool':'485AB4', 'light_blue_terracotta':'7A93AA', 'yellow_terracotta':'D89529',
    'divine_foundation':'5A646A', 'lantern':'FFF792', 'shroomlight':'FFEB69', 'water':'2A736F',
    'moss_block':'6D8946', 'azalea_leaves':'638140', 'flowering_azalea_leaves':'90A544',
    'grass_block':'709046', 'tuff':'476460', 'mud':'454843', 'mossy_stone_bricks':'879468',
    'stone':'746F73', 'terracotta':'B06851', 'white_wool':'F5F4F9', 'smooth_sandstone':'D9BB96',
    'cut_copper':'C27953', 'dripstone_block':'725846', 'granite':'876655', 'andesite':'73706E',
    'weathered_divine_stone':'A8A699', 'enir_inlay':'DDC18A', 'enir_marble':'E4D7BF',
    'elphael_inlay':'D4BD89', 'elphael_marble':'CFD1D5', 'elphael_bricks':'A3AB97',
    'verdigris_tiles':'519180', 'haligtree_ashwood':'907863', 'haligtree_root':'74625C',
    'thorn_lattice':'352A34', 'crying_obsidian':'4D4271', 'gold_block':'F3C655',
    'raw_gold_block':'DDAE4C', 'copper_block':'C27A4C', 'haligtree_silt':'675D50',
    'haligtree_shallow_water':'68ABAF', 'oak_log':'665443', 'divine_flagstone':'C6C2B8',
    'divine_masonry':'838F87', 'divine_pillar':'BCBEB9', 'divine_stone_stairs':'C1BEB2',
    'snow':'F2F5FC', 'snow_block':'DBE4F5', 'calcite':'E2E1DF', 'packed_ice':'749ABF',
    'blue_ice':'567EAF', 'light_blue_stained_glass':'7C9FB4', 'yellow_stained_glass':'FAB859',
    'spruce_leaves':'37564F', 'spruce_log':'513C31', 'deepslate':'414154',
    'deepslate_bricks':'3A4155', 'deepslate_tiles':'383E4E', 'polished_basalt':'626170',
    'stone_bricks':'858388', 'stripped_dark_oak_log':'493C3C', 'light_gray_wool':'B8B9B4',
    'cut_sandstone':'DECA93', 'raw_copper_block':'916553', 'cyan_stained_glass':'448A98',
}


def colour(state):
    name = state.split('[')[0].split(':')[-1]
    for suffix in ('_stairs','_slab','_wall'):
        if name.endswith(suffix) and name not in PALETTE:
            name = name[:-len(suffix)]
    fallback = '788F50' if name.endswith('leaves') else '816344' if name.endswith(
        ('log','wood','planks')) else 'D5D5D1' if 'snow' in name else 'A88667'
    return tuple(bytes.fromhex(PALETTE.get(name, fallback)))


def visible(c, bounds):
    """Gather only positive faces, respecting neighbouring sections and crop planes."""
    x1,y1,z1,x2,y2,z2 = bounds
    for (cx,cy,cz),s in c.sections.items():
        x0,y0,z0 = 16*cx,16*cy,16*cz
        if x0>x2 or y0>y2 or z0>z2 or x0+15<x1 or y0+15<y1 or z0+15<z1:
            continue
        t = np.zeros((17,17,17), np.uint16)
        t[:16,:16,:16] = s
        for axis,k in enumerate(((cx,cy+1,cz),(cx,cy,cz+1),(cx+1,cy,cz))):
            if k in c.sections:
                np.moveaxis(t,axis,0)[16,:16,:16] = np.moveaxis(c.sections[k],axis,0)[0]
        t[max(0,y2-y0+1):] = 0
        t[:,max(0,z2-z0+1):] = 0
        t[:,:,max(0,x2-x0+1):] = 0
        mask = (t[:16,:16,:16]!=0) & ((t[1:,:16,:16]==0)|(t[:16,1:,:16]==0)|(t[:16,:16,1:]==0))
        y,z,x = np.nonzero(mask)
        good = (x+x0>=x1)&(y+y0>=y1)&(z+z0>=z1)
        if np.any(good):
            yield np.column_stack((x+x0,y+y0,z+z0,s[y,z,x]))[good].astype(np.int32)


def draw(c, path=None, scale=2, bounds=None):
    """Draw a southeast view of c. Bounds are inclusive (u1,y1,v1,u2,y2,v2)."""
    if scale % 2:
        # Odd steps move the edge by half a pixel. Supersample to avoid
        # pinholes on alternate rows of horizontal roof and street surfaces.
        scale *= 2
        reduce = True
    else:
        reduce = False
    if bounds is None:
        corners = np.asarray(list(c.sections))*16
        bounds = (*corners.min(0), *(corners.max(0)+15))
    x,y,z,ids = np.concatenate(list(visible(c,bounds))).T
    u = (x-z)*scale
    v = (x+z-2*y)*scale//2
    u -= u.min()
    v -= v.min()
    w,h = int(u.max()+2*scale), int(v.max()+2*scale)
    # Collapse points sharing the same screen centre before drawing the
    # diamond stamp. An oblique step on one axis always increases depth.
    centres = (v*w+u).astype(np.int32)
    order = np.argsort(x+y+z)
    winner = np.full(h*w,-1,np.int32)
    winner[centres[order]] = order
    origins = np.flatnonzero(winner>=0)
    order = winner[origins]
    palette = np.array([colour(b) for b in c.blocks],np.float32)
    pixels = np.zeros(h*w,np.uint32)
    # Pack depth and palette shade in one integer for a vectorized z-buffer.
    depth = (x[order]+y[order]+z[order]).astype(np.int32)
    code = ((depth-depth.min()+1)*65536 + ids[order]*3).astype(np.uint32)
    for j in range(2*scale):
        for i in range(2*scale):
            dx = abs(i+0.5-scale)
            if 2*j+1 < dx or 2*j+1 > 4*scale-dx:
                continue
            shade = 0 if 2*j+1<=2*scale-dx else 1 if i<scale else 2
            idx = origins+j*w+i
            pixels[idx] = np.maximum(pixels[idx],code+shade)
    colors = (palette[:,None,:]*np.array([1,.83,.55])[None,:,None]).astype(np.uint8).reshape(-1,3)
    colors[0] = (32,36,45)
    out = Path(path or ROOT/'build/legacy'/f'{c.name}.png')
    out.parent.mkdir(parents=True,exist_ok=True)
    image = Image.fromarray(colors[(pixels % 65536).reshape(h,w)])
    if reduce:
        image = image.reduce(2)
    image.save(out)
    return out
