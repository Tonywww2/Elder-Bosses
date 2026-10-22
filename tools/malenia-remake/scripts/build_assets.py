"""Author an isolated, original cube model; never writes runtime resources.

Delivered coordinates are Blockbench editor coordinates: +Y up, -Z forward, +X right.
Gecko export reflects X and negates rotation X/Y, matching Blockbench's codec.
Run from anywhere with Python + Pillow; all random texture decisions are seeded.
"""
from pathlib import Path
import base64
import json
import math
import random
import sys
import uuid

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / 'build/python-tools'))
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[1]
ATLAS = 256
DENSITY = 2  # 32 pixels per Minecraft block, same on every primary surface.
BONES = []
CUBES = []
ANIMS = {}
NS = uuid.UUID('e4e3d587-a678-4302-9f1e-ef4a68a4fe10')


def uid(name):
    return str(uuid.uuid5(NS, name))


def bone(name, parent, pivot, rotation=None):
    BONES.append(dict(name=name, parent=parent, pivot=pivot, rotation=rotation or [0, 0, 0]))
    return name


def box(name, parent, at, size, material, rotation=None, pivot=None, motif=None):
    assert min(size) > 0
    CUBES.append(dict(name=name, bone=parent, at=at, size=size, material=material,
                      rotation=rotation or [0, 0, 0], pivot=pivot or [at[i]+size[i]/2 for i in range(3)],
                      motif=motif))


def geometry():
    bone('root', None, [0, 0, 0])
    bone('pelvis', 'root', [0, 27, 0])
    box('hip_linen', 'pelvis', [-4, 25, -2.4], [8, 5, 4.8], 'linen')
    box('waist_belt', 'pelvis', [-4.3, 29, -2.7], [8.6, 1.3, 5.4], 'bronze')
    box('belt_buckle', 'pelvis', [-.8, 28.8, -3], [1.6, 1.8, .7], 'gold', motif='seal')
    bone('torso', 'pelvis', [0, 30, 0])
    box('fitted_bodice', 'torso', [-3.75, 30, -2.4], [7.5, 6.5, 4.8], 'brocade')
    bone('chest', 'torso', [0, 36, 0])
    box('chest_robe', 'chest', [-4.5, 35, -2.5], [9, 6, 5], 'brocade')
    box('mail_inset', 'chest', [-1.1, 34.8, -2.7], [2.2, 5.6, .45], 'mail')
    for side in [-1, 1]:
        box('bodice_fold_'+str(side), 'chest', [side*2.15-.65, 35, -2.75], [1.3, 5.2, .65], 'bronze', [0, 0, side*12])
    box('neck', 'chest', [-1.6, 40.5, -1.3], [3.2, 2.5, 2.8], 'skin')
    # Asymmetric draped scarf, with a fur rim that reads as broad blocks.
    box('scarf_front', 'chest', [-5.2, 39.2, -3.25], [10.4, 1.8, 1.3], 'cape', [0, 0, 5])
    for i in range(7):
        box('fur_collar_'+str(i), 'chest', [-5.4+i*1.55, 40.1+(.4 if i in (0,6) else 0), -2.9],
            [1.8, 1.4+(i%2)*.25, 1.4], 'fur', [0, 0, (i-3)*3])
    for side in [-1, 1]:
        box('fur_collar_side_'+str(side), 'chest', [side*4.8-.8, 40.2, -1.5], [1.6, 1.4, 5.1], 'fur')
    box('cape_clasp', 'chest', [3.5, 38.7, -3.6], [1.6, 1.8, .8], 'gold', motif='seal')

    bone('head', 'chest', [0, 42, 0])
    box('face', 'head', [-3, 42.2, -3], [6, 7, 5.8], 'skin', motif='face')
    box('chin', 'head', [-2.35, 41.7, -3.05], [4.7, 1.6, 4.8], 'skin')
    box('helmet_crown', 'head', [-3.7, 47.8, -3.35], [7.4, 2.3, 6.9], 'gold', motif='helmet')
    box('helmet_top', 'head', [-2.9, 50.1, -2.9], [5.8, .65, 5.8], 'gold')
    box('blindfold_visor', 'head', [-3.6, 46.1, -3.7], [7.2, 2.1, .9], 'gold', motif='helmet')
    box('visor_point', 'head', [-.65, 43.85, -3.85], [1.3, 3.1, 1], 'gold', [10, 0, 0], [0, 47, -3.35])
    for side, label in [(-1,'r'),(1,'l')]:
        box('visor_cheek_'+label, 'head', [side*2.55-.65, 44.4, -3.6], [1.3, 2.7, .9], 'gold', [0, 0, -side*24], [side*2.6,47,-3.2])
        box('helmet_temple_'+label, 'head', [side*3.35-.5, 44.5, -1.9], [1, 4.1, 4.5], 'gold', motif='filigree')
        # A stepped fan with an unbroken silhouette, not feather-shaped meshes.
        wing_pivot=[side*3.1,47.7,.1]
        for i in range(4):
            box('helm_wing_'+label+'_'+str(i), 'head', [side*3.65-.72, 47.5, -.3+i*.32],
                [1.45, 7.6-i*.75, 1.1], 'gold', [-12-i*3, 0, -side*(28+i*14)], wing_pivot, 'feather')
        box('helm_wing_socket_'+label, 'head', [side*3.7-.65, 46.7, -.3], [1.3, 2.7, 3.1], 'bronze', motif='seal')

    bone('hair_crown', 'head', [0, 47, 2.8])
    box('hair_back_mass', 'hair_crown', [-3.5, 41.5, 2.2], [7, 7.5, 2.4], 'hair')
    for i,(x,y,length,z,w) in enumerate([(-3.6,45,11,2,2.2),(-1.8,45,12,3.2,2.2),(.2,45,11.5,3.6,2.2),(2.1,45,12.5,3,2.1),(3.3,44,9,1.8,1.8)]):
        n=bone('hair_lock_'+str(i), 'hair_crown', [x+w/2,y,z+.7])
        box('hair_lock_upper_'+str(i),n,[x,y-length*.57,z],[w,length*.57,1.8],'hair',[6,0,(i-2)*-3],[x+w/2,y,z+.7])
        tip=bone('hair_tip_'+str(i),n,[x+w/2,y-length*.53,z+1])
        box('hair_lock_tip_'+str(i),tip,[x+.2,y-length,z+.5],[w-.4,length*.5,1.6],'hair',[-8,0,(i-2)*-4])
    for side in [-1,1]:
        box('hair_face_lock_'+str(side),'head',[side*3.0-.65,40.8,-.8],[1.3,6,1.9],'hair',[0,0,side*5])

    for x,label in [(-6,'r'),(6,'l')]:
        is_gold=label=='r'
        bone('upper_arm_'+label,'chest',[x,39.5,0])
        box('upper_arm_'+label,'upper_arm_'+label,[x-1.55,31,-1.55],[3.1,8.5,3.1], 'gold' if is_gold else 'mail',motif='filigree' if is_gold else None)
        if is_gold:
            box('pauldron_core','upper_arm_r',[x-2.3,37,-2.35],[4.6,4,4.7],'gold',motif='pauldron')
            box('pauldron_rim','upper_arm_r',[x-2.6,36.7,-2.6],[5.2,.8,5.2],'bronze')
            box('pauldron_cap','upper_arm_r',[x-1.9,40.5,-1.9],[3.8,.8,3.8],'gold')
        else:
            box('left_sleeve','upper_arm_l',[x-1.8,36,-1.8],[3.6,3.7,3.6],'brocade')
        box('elbow_joint_'+label,'upper_arm_'+label,[x-1.45,29.8,-1.4],[2.9,2.7,2.8],'joint' if is_gold else 'mail')
        bone('forearm_'+label,'upper_arm_'+label,[x,30.5,0])
        box('forearm_shell_'+label,'forearm_'+label,[x-1.35,24,-1.35],[2.7,6.5,2.7],'gold' if is_gold else 'mail',motif='filigree' if is_gold else None)
        box('cuff_'+label,'forearm_'+label,[x-1.55,28.8,-1.55],[3.1,1.2,3.1],'bronze' if is_gold else 'linen')
        bone('hand_'+label,'forearm_'+label,[x,24,0])
        mat='gold' if is_gold else 'skin'
        box('block_palm_'+label,'hand_'+label,[x-1.3,21.6,-1.15],[2.6,2.6,2.3],mat,motif='hand')
        bone('fingers_'+label,'hand_'+label,[x,21.8,-.5])
        box('four_fingers_'+label,'fingers_'+label,[x-1.3,20.2,-1.45],[2.6,1.7,1.8],mat)
        bone('thumb_'+label,'hand_'+label,[x+(1 if is_gold else -1),23.2,-.7])
        box('thumb_'+label,'thumb_'+label,[x+(.8 if is_gold else -1.65),21.5,-1.85],[.85,1.8,1.3],mat,[0,0,18 if is_gold else -18])

    bone('blade','hand_r',[-6,22.6,-1],[60,0,-8])
    box('blade_grip','blade',[-6.55,20,-1.65],[1.1,5.3,1.1],'bronze')
    box('pommel','blade',[-6.7,25.1,-1.8],[1.4,.8,1.4],'gold')
    box('hand_guard','blade',[-7.9,19.4,-2],[3.8,.8,1.8],'gold')
    # Faceted shallow curvature; edge highlights live in the atlas, not extra sliver cubes.
    blade_parts=[(2.05,11,-1),(1.95,10.7,-2.5),(1.6,8.8,-4),(1.05,5.4,-7),(.6,2.9,-12)]
    center=-5.875;top=19.55
    for i,(w,h,angle) in enumerate(blade_parts):
        box('blade_segment_'+str(i),'blade',[center-w/2,top-h,-1.47],[w,h,.65],'blade',
            [0,0,angle],[center,top,-1.145],motif='blade')
        center+=math.sin(math.radians(angle))*(h-.16)
        top-=math.cos(math.radians(angle))*(h-.16)

    for x,label in [(-2.3,'r'),(2.3,'l')]:
        bone('thigh_'+label,'pelvis',[x,27,0])
        box('thigh_'+label,'thigh_'+label,[x-1.7,15,-1.75],[3.4,12,3.5],'linen')
        bone('shin_'+label,'thigh_'+label,[x,15,0])
        box('knee_'+label,'shin_'+label,[x-1.9,13.5,-2.05],[3.8,3,4.1],'gold',motif='seal')
        box('greave_'+label,'shin_'+label,[x-1.5,3.1,-1.55],[3,10.6,3.1],'gold',motif='greave')
        box('ankle_'+label,'shin_'+label,[x-1.35,1.5,-1.4],[2.7,2.4,2.8],'joint')
        bone('foot_'+label,'shin_'+label,[x,2,0])
        box('foot_'+label,'foot_'+label,[x-1.65,.3,-3.6],[3.3,2.5,5.1],'gold',motif='foot')
        box('toes_'+label,'foot_'+label,[x-1.7,.2,-4.1],[3.4,1.5,1.7],'bronze')

    # Open-front robe with separate upper/lower bones and thick hems.
    for x,label in [(-2.45,'r'),(2.45,'l')]:
        n=bone('skirt_'+label,'pelvis',[x,28.5,0])
        box('robe_front_'+label,n,[x-2.1,18.8,-3],[4.2,9.8,1.1],'brocade',[-5,0,(-5 if label=='r' else 5)],[x,28,-2.4], 'robe')
        box('robe_side_'+label,n,[x+(-2.2 if label=='r' else 1.1),18.8,-2.4],[1.1,9.8,5.7],'brocade',[0,0,(-5 if label=='r' else 5)],[x,28,0])
        tip=bone('skirt_tip_'+label,n,[x,19.4,-.2])
        box('robe_front_tip_'+label,tip,[x-2.35,9.8+(1 if label=='r' else 0),-3.8],[4.7,10.6-(1 if label=='r' else 0),1.1],'brocade',[-5,0,0],[x,19,-3.3],'robe')
        box('robe_side_tip_'+label,tip,[x+(-2.6 if label=='r' else 1.4),9.8,-3.1],[1.2,9.7,6.8],'brocade')
    bone('tabard','pelvis',[0,28,-2.6])
    box('mail_tabard','tabard',[-1.6,17.8,-3.15],[3.2,10.2,.65],'mail',motif='tabard')
    bone('tabard_tip','tabard',[0,18,-3.05])
    box('mail_tabard_tip','tabard_tip',[-1.85,8.8,-3.45],[3.7,9.4,.65],'mail',motif='tabard')
    bone('skirt_back','pelvis',[0,28.5,2.5])
    box('robe_back','skirt_back',[-4.4,17.5,2.5],[8.8,11,1.2],'brocade')
    bone('skirt_back_tip','skirt_back',[0,18,3.1])
    box('robe_back_hem','skirt_back_tip',[-5,9,3.1],[10,9.5,1.2],'brocade')

    bone('cape_yoke','chest',[0,40.3,3])
    box('cape_yoke','cape_yoke',[-6.1,35.5,3.2],[12.2,5.1,1.5],'cape')
    for i,(x,w,bottom) in enumerate([(-6.2,4.3,8),(-2.05,4.1,5),(2.0,4.8,3.8)]):
        label=['r','c','l'][i]
        n=bone('cape_'+label,'cape_yoke',[x+w/2,36,4],[-2,0,(i-1)*4])
        box('cape_upper_'+label,n,[x,25,3.85],[w,11.1,1.2],'cape',[-7,0,(i-1)*3],[x+w/2,36,4],'cape_crest' if i==1 else 'cape_border')
        m=bone('cape_mid_'+label,n,[x+w/2,25.6,5.1],[-2,0,(i-1)*3])
        box('cape_mid_'+label,m,[x-.3,15,5.1],[w+.6,10.8,1.15],'cape',[-8,0,(i-1)*2],[x+w/2,25.6,5.1],'cape_crest' if i==1 else 'cape_border')
        t=bone('cape_tip_'+label,m,[x+w/2,15.5,6.5],[-2,0,(i-1)*2])
        box('cape_tip_'+label,t,[x-.65,bottom,6.5],[w+1.3,15.7-bottom,1.1],'cape',[-8,0,(i-1)*3],[x+w/2,15.5,6.5],'cape_border')
        # Only three sizeable torn lobes per panel, with visible thickness.
        for j in range(3):
            box('cape_tatter_'+label+'_'+str(j),t,[x-.65+j*(w+1.3)/3,bottom-1.2-(j%2)*.7,6.6],[(w+1.3)/3-.12,1.5+(j%2)*.7,1],'cape')


PALETTES = {
    'gold':['4b4030','6b5b3f','8d794e','ab9567','c7b385','e1cfaa'],
    'bronze':['302b24','4f4531','72603e','948051','b29c68','d3c18a'],
    'blade':['514c3d','7b745a','a49b77','c9bf92','e0d7ae','f3eccd'],
    'cape':['301b22','4c242b','702e34','903d3d','aa5247','c56b55'],
    'hair':['422022','65302b','8f3e30','b75437','d57247','e89660'],
    'brocade':['36302a','4c4434','655b42','827553','a4946b','c2b08b'],
    'linen':['4d443b','6a6051','887c66','a79c80','c7b798','e0d2b4'],
    'mail':['323532','4c4d44','69695a','898574','aaa08a','cbc0a6'],
    'fur':['534c41','716957','938975','b5aa91','d0c5ac','e5d8ba'],
    'skin':['514039','756056','988273','b8a08c','cfb7a0','e0cbb1'],
    'joint':['292927','3b3b33','51503f','716448','95805b','b9a579'],
}
PALETTES = {k:[tuple(bytes.fromhex(c))+(255,) for c in v] for k,v in PALETTES.items()}


def tile(cube, face, w, h):
    """Paint directional value clusters, restrained chips, and part-specific motifs."""
    mat=cube['material']; p=PALETTES[mat]
    rng=random.Random(cube['name']+face)
    im=Image.new('RGBA',(w,h)); px=im.load()
    # Broad fold/specular bands, with coherent 2x3-pixel clusters.
    for y in range(h):
        for x in range(w):
            if mat in ('cape','brocade','linen'):
                fold=math.sin(x*.62+len(cube['name'])*.4)*.65
                k=2+round(fold+(.35 if y<h*.28 else -.25 if y>h*.85 else 0))
            elif mat=='hair':
                k=2+round(math.sin(x*1.15+len(cube['name']))*.95)
                k+=1 if (y+3*x)%19<3 and k>2 else 0
            elif mat=='mail':
                k=1 if (x+y//2*2)%4==0 or y%4==0 else 3 if y%4==1 and x%2 else 2
            else:
                k=2+round(.8*math.cos((x/max(w-1,1)-.32)*math.pi*1.6))
                k+=1 if y==0 else -1 if y>=h-1 else 0
            cluster=random.Random(f'{cube["name"]}:{face}:{x//3}:{y//3}').random()
            if cluster<.025: k-=1
            if cluster>.988: k+=1
            px[x,y]=p[max(0,min(5,k))]
    d=ImageDraw.Draw(im)
    if min(w,h)>4 and mat in ('gold','bronze','blade'):
        d.line([(0,0),(w-1,0),(w-1,h-1)],fill=p[4])
        d.line([(0,1),(0,h-1),(w-2,h-1)],fill=p[1])
        for _ in range(max(1,w*h//160)):
            x=rng.randrange(1,w-1);y=rng.randrange(1,h-1)
            d.line([(x,y),(min(w-2,x+1),y)],fill=p[4])
    motif=cube.get('motif')
    if face in ('north','south') and min(w,h)>5:
        if motif in ('filigree','greave','pauldron','helmet','robe'):
            color=p[4] if mat!='brocade' else p[3]
            d.line([(2,1),(2,h-2),(w-3,h-2)],fill=color)
            d.line([(w-3,1),(w-3,h-2)],fill=p[1])
            cx=w//2
            for cy in range(4,h-2,8):
                d.line([(cx,cy-2),(max(1,cx-2),cy),(cx,cy+2),(min(w-2,cx+2),cy),(cx,cy-2)],fill=color)
            if motif=='pauldron':
                d.rectangle([3,3,w-4,h-3],outline=p[1])
        elif motif=='face' and face=='north':
            # The visor covers the eyes; mouth and jaw remain quiet and readable.
            d.line([(w//2-2,h-3),(w//2+1,h-3)],fill=p[1])
            d.point((w//2,h-6),fill=p[4])
        elif motif in ('cape_border','cape_crest'):
            for x in [1,w-2]:
                d.line([(x,0),(x,h-1)],fill=PALETTES['bronze'][2])
            if motif=='cape_crest' and face=='south':
                gold=PALETTES['gold'][3];dark=PALETTES['bronze'][1];cx=w//2
                d.line([(cx,h-2),(cx,h//4)],fill=gold,width=1)
                for y in range(3,h-2,5):
                    spread=min(cx-1,3)
                    d.line([(cx,y+3),(cx-spread,y),(cx-spread,y-2)],fill=gold)
                    d.line([(cx,y+3),(cx+spread,y),(cx+spread,y-2)],fill=gold)
                d.line([(cx+1,h-1),(cx+1,h//3)],fill=dark)
        elif motif=='tabard':
            d.line([(1,0),(1,h-1)],fill=PALETTES['linen'][4])
            d.line([(w-2,0),(w-2,h-1)],fill=PALETTES['linen'][1])
        elif motif=='blade':
            d.line([(w-1,0),(w-1,h-1)],fill=p[5])
            if w>2:d.line([(w-2,0),(w-2,h-1)],fill=p[4])
            d.line([(0,0),(0,h-1)],fill=p[1])
        elif motif=='seal':
            cx=w//2;cy=h//2
            d.line([(cx,1),(w-2,cy),(cx,h-2),(1,cy),(cx,1)],fill=p[4])
            d.point((cx,cy),fill=p[1])
    return im


def texture():
    rects=[]
    for c in CUBES:
        x,y,z=c['size'];c['faces']={}
        for face,(w,h) in dict(north=(x,y),south=(x,y),east=(z,y),west=(z,y),up=(x,z),down=(x,z)).items():
            rects.append((max(1,round(w*DENSITY)),max(1,round(h*DENSITY)),c,face))
    rects.sort(key=lambda r:(-r[1],-r[0]))
    atlas=Image.new('RGBA',(ATLAS,ATLAS),(0,0,0,0))
    x=y=1;row=0
    for w,h,c,face in rects:
        if x+w+1>=ATLAS:x=1;y+=row+2;row=0
        if y+h+1>=ATLAS:raise RuntimeError('Atlas overflow')
        t=tile(c,face,w,h)
        atlas.paste(t,(x,y));c['faces'][face]=[x,y,x+w,y+h]
        # Extruded one-pixel padding prevents seams without blurring the artwork.
        atlas.paste(t.crop((0,0,w,1)),(x,y-1));atlas.paste(t.crop((0,h-1,w,h)),(x,y+h))
        atlas.paste(t.crop((0,0,1,h)),(x-1,y));atlas.paste(t.crop((w-1,0,w,h)),(x+w,y))
        x+=w+2;row=max(row,h)
    (OUT/'textures').mkdir(parents=True,exist_ok=True)
    atlas.save(OUT/'textures/malenia_blade.png')
    return y+row


def anim(name, length, loop=True):
    ANIMS[name]={'length':length,'loop':loop,'bones':{}}
    return ANIMS[name]['bones']


def track(a,b,keys,channel='rotation'):
    a.setdefault(b,{})[channel]={str(t):[round(x,5) for x in v] for t,v in keys}


def oscillate(a,b,length,base,amp,phase=0,channel='rotation',steps=16):
    track(a,b,[(round(length*i/steps,4),[round(base[k]+amp[k]*math.sin(math.tau*i/steps+phase),3) for k in range(3)]) for i in range(steps+1)],channel)


def secondary(a,length,strength=1):
    for i,label in enumerate(['r','c','l']):
        for j,prefix in enumerate(['cape_','cape_mid_','cape_tip_']):
            oscillate(a,prefix+label,length,[-(2.5+j)*strength,0,0],[(2+j*1.4)*strength,1.2*strength,1.0*strength],-i*.3-j*.7)
    for i in range(5):
        oscillate(a,'hair_lock_'+str(i),length,[-1.5*strength,0,0],[1.2*strength,.5*strength,.8*strength],-i*.35)
        oscillate(a,'hair_tip_'+str(i),length,[-1.5*strength,0,0],[2.5*strength,0,1.4*strength],-i*.35-.6)


def animations():
    a=anim('idle',3.2)
    oscillate(a,'pelvis',3.2,[0,0,0],[0,.16,0],channel='position')
    oscillate(a,'chest',3.2,[0,-3,1],[.8,0,.35])
    oscillate(a,'head',3.2,[3,3,-1],[.65,.6,0],.3)
    oscillate(a,'upper_arm_r',3.2,[2,0,-9],[.5,0,.4],.4)
    track(a,'forearm_r',[(0,[9,0,0]),(3.2,[9,0,0])])
    oscillate(a,'upper_arm_l',3.2,[-2,0,5],[1,0,.7],.5)
    secondary(a,3.2,.7)
    for name,length,amount in [('walk',1.65,21),('run',.9,38)]:
        a=anim(name,length)
        oscillate(a,'pelvis',length,[0,0,0],[0,.45 if name=='walk' else 1,0],math.pi/2,'position')
        oscillate(a,'pelvis',length,[0,0,0],[0,3,1.8])
        oscillate(a,'torso',length,[3 if name=='walk' else 10,0,0],[.7,2,0],math.pi)
        oscillate(a,'chest',length,[0,0,0],[0,3,1.3],math.pi)
        oscillate(a,'head',length,[-2,0,0],[0,-2,0])
        for i,label in enumerate(['r','l']):
            phase=i*math.pi
            oscillate(a,'thigh_'+label,length,[0,0,0],[amount,0,0],phase)
            track(a,'shin_'+label,[(round(length*j/24,4),[-max(0,math.sin(math.tau*j/24+phase-1))*amount*1.4,0,0]) for j in range(25)])
            oscillate(a,'foot_'+label,length,[2,0,0],[8,0,0],phase+.6)
            oscillate(a,'skirt_'+label,length,[1,0,0],[amount*.44,0,2],phase)
            oscillate(a,'skirt_tip_'+label,length,[-2,0,0],[amount*.27,0,1],phase-.5)
        oscillate(a,'upper_arm_l',length,[0,0,6],[-amount*.6,0,0],math.pi)
        oscillate(a,'forearm_l',length,[12,0,0],[7,0,0],math.pi-.4)
        oscillate(a,'upper_arm_r',length,[-6,0,-12],[-amount*.13,0,1])
        track(a,'forearm_r',[(0,[18,0,0]),(length,[18,0,0])])
        oscillate(a,'tabard',length,[0,0,0],[amount*.2,0,0])
        oscillate(a,'tabard_tip',length,[0,0,0],[amount*.25,0,0],-.5)
        oscillate(a,'skirt_back',length,[-4,0,0],[amount*.14,0,0])
        oscillate(a,'skirt_back_tip',length,[-3,0,0],[amount*.23,0,0],-.6)
        secondary(a,length,1.2 if name=='walk' else 2.6)
    # A restrained preparation then a very short accelerating cut; root ends at origin.
    a=anim('slash',1.7,False)
    times=[0,.28,.55,.67,.73,.80,.96,1.18,1.7]
    poses={
        'pelvis':[[0,0,0],[0,-8,0],[0,-18,-3],[0,-12,-3],[0,12,2],[0,28,4],[0,24,2],[0,9,1],[0,0,0]],
        'torso':[[0,0,0],[-3,-6,-2],[-6,-12,-4],[-4,-4,-3],[6,12,5],[11,19,8],[7,13,5],[2,5,2],[0,0,0]],
        'head':[[3,3,-1],[3,10,0],[2,24,3],[2,18,2],[0,-10,-2],[2,-24,-3],[3,-18,-2],[3,-5,0],[3,3,-1]],
        'upper_arm_r':[[2,0,-9],[35,-18,-20],[83,-32,-36],[87,-20,-36],[58,16,-22],[45,38,22],[38,32,32],[18,10,8],[2,0,-9]],
        'forearm_r':[[9,0,0],[20,0,0],[35,-10,0],[32,-8,0],[14,0,0],[10,5,0],[16,8,0],[15,0,0],[9,0,0]],
        'hand_r':[[0,0,0],[0,0,-5],[-10,0,-6],[-8,0,-8],[4,0,3],[-35,0,4],[-35,0,3],[-12,0,2],[0,0,0]],
        'upper_arm_l':[[-2,0,5],[8,0,15],[15,0,23],[18,0,25],[5,0,30],[-22,0,22],[-18,0,15],[-6,0,8],[-2,0,5]],
        'thigh_r':[[0,0,0],[-6,0,-2],[-12,0,-3],[-8,0,-2],[14,0,-3],[24,0,-4],[19,0,-4],[8,0,-2],[0,0,0]],
        'thigh_l':[[0,0,0],[5,0,2],[11,0,4],[10,0,4],[-5,0,4],[-14,0,5],[-12,0,4],[-6,0,2],[0,0,0]],
        'shin_r':[[0,0,0],[-3,0,0],[-6,0,0],[-8,0,0],[-12,0,0],[-16,0,0],[-11,0,0],[-5,0,0],[0,0,0]],
        'shin_l':[[0,0,0],[-8,0,0],[-16,0,0],[-14,0,0],[-8,0,0],[-8,0,0],[-6,0,0],[-3,0,0],[0,0,0]],
    }
    for b,values in poses.items():track(a,b,list(zip(times,values)))
    track(a,'pelvis',list(zip(times,[[0,0,0],[0,-.3,.2],[.3,-.7,1],[.2,-.8,.6],[-.2,-1,-1.5],[-.5,-1,-3],[-.4,-.5,-2.5],[0,0,-1],[0,0,0]])),'position')
    for i,label in enumerate(['r','c','l']):
        for j,p in enumerate(['cape_','cape_mid_','cape_tip_']):
            track(a,p+label,[(0,[0,0,0]),(.55,[2,-3,-3]),(.73,[2,0,0]),(.87+j*.055,[-9-j*6,-10-j*3,8+j*2]),(1.25,[-5,-5,2]),(1.7,[0,0,0])])
    for i in range(5):
        for p,m in [('hair_lock_',1),('hair_tip_',1.5)]:
            track(a,p+str(i),[(0,[0,0,0]),(.58,[0,-3,0]),(.8,[0,2,0]),(.96,[-6*m,10*m,-6*m]),(1.28,[3,-4,2]),(1.7,[0,0,0])])
    for label in ['r','l']:
        track(a,'skirt_'+label,[(0,[0,0,0]),(.6,[3,0,0]),(.8,[12,0,(-4 if label=='r' else 4)]),(1.15,[5,0,0]),(1.7,[0,0,0])])
        track(a,'skirt_tip_'+label,[(0,[0,0,0]),(.7,[0,0,0]),(.94,[9,0,0]),(1.2,[-3,0,0]),(1.7,[0,0,0])])
    a=anim('hurt',.9,False)
    for b,v in {'torso':[-12,8,-6],'head':[-9,-6,3],'upper_arm_r':[-14,0,-15],'forearm_r':[18,0,0],'hand_r':[25,0,0],'upper_arm_l':[-22,0,17],'thigh_r':[8,0,-2],'thigh_l':[-6,0,2],'shin_l':[-12,0,0]}.items():
        track(a,b,[(0,[0,0,0]),(.09,v),(.22,[x*.9 for x in v]),(.5,[x*.25 for x in v]),(.9,[0,0,0])])
    track(a,'pelvis',[(0,[0,0,0]),(.09,[0,-.9,1.1]),(.22,[0,-.7,1.4]),(.55,[0,-.2,.4]),(.9,[0,0,0])],'position')
    for label in ['r','c','l']:
        for j,p in enumerate(['cape_','cape_mid_','cape_tip_']):
            track(a,p+label,[(0,[0,0,0]),(.15+j*.045,[5+j*3,0,0]),(.4,[-3,0,0]),(.9,[0,0,0])])


def flip_pos(v):return [-v[0],v[1],v[2]]
def flip_rot(v):return [-v[0],-v[1],v[2]]


def ground_locomotion():
    """Bake sole contact into the two basic locomotion loops; no runtime IK."""
    byname={b['name']:b for b in BONES}
    def sample(keys,t):
        rows=sorted((float(k),v) for k,v in keys.items())
        if t<=rows[0][0]:return rows[0][1]
        for (p,a),(q,b) in zip(rows,rows[1:]):
            if t<=q:
                f=(t-p)/(q-p)
                return [x+(y-x)*f for x,y in zip(a,b)]
        return rows[-1][1]
    def rotate(v,degrees):
        x,y,z=v;rx,ry,rz=map(math.radians,degrees)
        y,z=y*math.cos(rx)-z*math.sin(rx),y*math.sin(rx)+z*math.cos(rx)
        x,z=x*math.cos(ry)+z*math.sin(ry),-x*math.sin(ry)+z*math.cos(ry)
        x,y=x*math.cos(rz)-y*math.sin(rz),x*math.sin(rz)+y*math.cos(rz)
        return [x,y,z]
    for name in ('walk','run'):
        a=ANIMS[name];tracks=a['bones'];values=[]
        # Ignore prior draft bob while solving, preserving all authored rotations.
        tracks['pelvis']['position']={'0':[0,0,0],str(a['length']):[0,0,0]}
        for i in range(49):
            t=round(a['length']*i/48,4);minimum=100
            for c in CUBES:
                if c['name'] not in ('foot_r','foot_l','toes_r','toes_l'):continue
                for dx in (0,c['size'][0]):
                    for dy in (0,c['size'][1]):
                        for dz in (0,c['size'][2]):
                            world=[c['at'][0]+dx,c['at'][1]+dy,c['at'][2]+dz]
                            b=byname[c['bone']];v=[world[k]-b['pivot'][k] for k in range(3)]
                            while b:
                                ch=tracks.get(b['name'],{})
                                rot=sample(ch['rotation'],t) if 'rotation' in ch else [0,0,0]
                                pos=sample(ch['position'],t) if 'position' in ch else [0,0,0]
                                v=rotate(v,[b['rotation'][k]+rot[k] for k in range(3)])
                                parent=byname.get(b['parent'])
                                v=[v[k]+b['pivot'][k]-(parent['pivot'][k] if parent else 0)+pos[k] for k in range(3)]
                                b=parent
                            minimum=min(minimum,v[1])
            flight=1.1*math.sin(math.tau*i/48)**2 if name=='run' else 0
            values.append((t,[0,round(.2-minimum+flight,4),0]))
        track(tracks,'pelvis',values,'position')


def orient_editor():
    """Reflect the drafting layout once: right prosthesis must be anatomical right.

    North (-Z) is the face. Its right side is +X in the editor and -X in Gecko.
    Reflection also changes rotations Y/Z and all positional animation keys.
    """
    for b in BONES:
        b['pivot'][0] *= -1
        b['rotation'] = [b['rotation'][0], -b['rotation'][1], -b['rotation'][2]]
    for c in CUBES:
        c['at'][0] = -c['at'][0]-c['size'][0]
        c['pivot'] = [-c['pivot'][0], c['pivot'][1], c['pivot'][2]]
        c['rotation'] = [c['rotation'][0], -c['rotation'][1], -c['rotation'][2]]
    for a in ANIMS.values():
        for channels in a['bones'].values():
            for ch,values in channels.items():
                for t,v in values.items():
                    values[t] = [v[0],-v[1],-v[2]] if ch=='rotation' else [-v[0],v[1],v[2]]


def export():
    (OUT/'geo').mkdir(exist_ok=True);(OUT/'animations').mkdir(exist_ok=True)
    png=OUT/'textures/malenia_blade.png'
    src='data:image/png;base64,'+base64.b64encode(png.read_bytes()).decode()
    groups=[];elements=[];geobones=[]
    for b in BONES:
        group=dict(name=b['name'],uuid=uid(b['name']),origin=b['pivot'],rotation=b['rotation'],export=True,isOpen=False,visibility=True)
        groups.append(group)
        gb=dict(name=b['name'],pivot=flip_pos(b['pivot']))
        if b['parent']:gb['parent']=b['parent']
        if any(b['rotation']):gb['rotation']=flip_rot(b['rotation'])
        geobones.append(gb)
    byname={b['name']:b for b in geobones}
    for c in CUBES:
        end=[round(c['at'][i]+c['size'][i],5) for i in range(3)]
        elements.append(dict(name=c['name'],uuid=uid('cube/'+c['name']),type='cube',box_uv=False,
                             **{'from':c['at'],'to':end},origin=c['pivot'],rotation=c['rotation'],
                             autouv=0,export=True,faces={f:dict(uv=uv,texture=0) for f,uv in c['faces'].items()}))
        uv={}
        # Bedrock codec preserves side-face UV labels/rectangles; only top/bottom
        # reverse both extents. Matches this project's Blockbench-exported assets.
        for f,r in c['faces'].items():
            if f in ('up','down'):uv[f]={'uv':[r[2],r[3]],'uv_size':[r[0]-r[2],r[1]-r[3]]}
            else:uv[f]={'uv':[r[0],r[1]],'uv_size':[r[2]-r[0],r[3]-r[1]]}
        gc=dict(origin=[-end[0],c['at'][1],c['at'][2]],size=c['size'],uv=uv)
        if any(c['rotation']):gc.update(pivot=flip_pos(c['pivot']),rotation=flip_rot(c['rotation']))
        byname[c['bone']].setdefault('cubes',[]).append(gc)
    def tree(b):
        return dict(uuid=uid(b['name']),isOpen=False,children=[uid('cube/'+c['name']) for c in CUBES if c['bone']==b['name']]+[tree(ch) for ch in BONES if ch['parent']==b['name']])
    bb_anims=[];geo_anims={}
    for name,a in ANIMS.items():
        ba=dict(uuid=uid('animation/'+name),name='animation.malenia_blade.'+name,loop='loop' if a['loop'] else 'once',
                length=a['length'],snapping=60,override=False,animators={})
        ga=dict(loop=a['loop'],animation_length=a['length'],bones={})
        for b,channels in a['bones'].items():
            keys=[];gc={}
            for ch,values in channels.items():
                gc[ch]={}
                for t,v in values.items():
                    keys.append(dict(uuid=uid(f'{name}/{b}/{ch}/{t}'),channel=ch,time=float(t),interpolation='linear',
                                     data_points=[dict(zip(['x','y','z'],map(str,v)))]))
                    gc[ch][t]=flip_rot(v) if ch=='rotation' else flip_pos(v)
            ba['animators'][uid(b)]=dict(name=b,type='bone',keyframes=keys);ga['bones'][b]=gc
        bb_anims.append(ba);geo_anims['animation.malenia_blade.'+name]=ga
    bb=dict(meta=dict(format_version='5.0',model_format='geckolib_model',box_uv=False),name='Malenia — Blade of Miquella / New Study',
            model_identifier='malenia_blade_study',resolution=dict(width=ATLAS,height=ATLAS),visible_box=[10,7,2.5],
            elements=elements,groups=groups,outliner=[tree(BONES[0])],textures=[dict(name=png.name,uuid=uid('atlas'),id='0',source=src,
            width=ATLAS,height=ATLAS,uv_width=ATLAS,uv_height=ATLAS,internal=True,saved=False,render_mode='default')],animations=bb_anims)
    geo={'format_version':'1.12.0','minecraft:geometry':[dict(description=dict(identifier='geometry.malenia_blade_study',texture_width=ATLAS,
              texture_height=ATLAS,visible_bounds_width=10,visible_bounds_height=7,visible_bounds_offset=[0,2.5,0]),bones=geobones)]}
    def write(path,data):path.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
    write(OUT/'malenia_blade.bbmodel',bb)
    write(OUT/'geo/malenia_blade.geo.json',geo)
    write(OUT/'animations/malenia_blade.animation.json',{'format_version':'1.8.0','animations':geo_anims})
    # Preview consumes editor-space source, with the same keyframes as the editable file.
    (OUT/'preview').mkdir(exist_ok=True)
    data=dict(bones=BONES,cubes=CUBES,animations=ANIMS,texture=src,atlas=ATLAS)
    (OUT/'preview/model.js').write_text('window.MALENIA_STUDY='+json.dumps(data,separators=(',',':'))+';\n',encoding='utf-8')
    print(json.dumps(dict(cubes=len(CUBES),bones=len(BONES),animations=list(ANIMS),atlas=[ATLAS,ATLAS]),ensure_ascii=False))


if __name__=='__main__':
    geometry();used=texture();animations();ground_locomotion();orient_editor();export()
    print(f'Atlas used height: {used}/{ATLAS}; output: {OUT}')
