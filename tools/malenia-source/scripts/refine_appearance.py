"""Original cuboid artwork on the existing c2120 rig and baked torso controls.

Visible geometry, UVs and four display-only chain controls are authored here.
Body joint bases, attachments, native TRS and source-derived skin weights remain
the binding pipeline's output.
Textures are painted by paint_appearance.js inside Blockbench, from these layouts.
"""
from __future__ import annotations
import copy
import json
import math
from pathlib import Path
from bind_model import align, json_euler, mul, norm, point, sub

WORK=Path(__file__).resolve().parents[1]
PRIMARY={'root','control','pelvis','body','chest','neck','head','upper_arm_l','forearm_l','hand_l','fingers_l',
         'prosthetic_arm_r','prosthetic_forearm_r','prosthetic_hand_r','prosthetic_fingers_r',
         'blade_mount','blade','blade_root','blade_tip','prosthetic_leg_l','prosthetic_shin_l','foot_l',
         'thigh_r','shin_r','prosthetic_foot_r','wing_root_l','wing_root_r','aeonia_core','thumb_l','thumb_l_tip','prosthetic_thumb_r'}
PRIMARY.update(f'finger_l_{suffix}{i}' for suffix in ('','tip_') for i in range(4))

def box(origin,size,material,name,rotation=None,pivot=None):
    c={'origin':list(origin),'size':list(size),'_material':material,'_label':name}
    if rotation:c.update(rotation=list(rotation),pivot=list(pivot or origin))
    return c

def centered(x,y,z,w,h,d,material,name,rotation=None,pivot=None):
    return box((x-w/2,y,z-d/2),(w,h,d),material,name,rotation,pivot)

def connected_lock(start,end,width,depth,material,name,offset):
    """Both ends use the same strand path, including after cube rotation."""
    length=norm(sub(end,start));overlap=.38
    cube=centered(start[0],start[1]-length-overlap,start[2],width,length+overlap*2,depth,
                  material,name,json_euler(align([0,-1,0],sub(end,start))),start)
    cube['_strand_offset']=max(0,offset-overlap)
    return cube

def tapered_plate(start,end,width,depth,material,name):
    """Overlapping facets close a thin metal blade down to a narrow point."""
    delta=sub(end,start);length=norm(delta)
    direction=1 if delta[1]>=0 else -1
    rotation=json_euler(align([0,direction,0],delta))
    result=[]
    for j,(a,b,taper) in enumerate(((0,.48,1),(.48,.75,.72),(.75,.91,.40),(.91,1,.12))):
        w=width*taper
        d=depth
        result.append(centered(start[0],start[1]+(a if direction>0 else -b)*length-.045,start[2],w,(b-a)*length+.09,d,
            material,f'{name}_{j}',rotation,start))
    return result

def helmet_wing(side):
    """Three joined bends give the temple wing volume even near edge-on views."""
    start=[side*3.10,54.8,-.15];delta=[side*2.15,7.8,3.45]
    yaw=math.radians(side*30)
    turn=[[math.cos(yaw),0,math.sin(yaw)],[0,1,0],[-math.sin(yaw),0,math.cos(yaw)]]
    orientation=mul(align([0,1,0],delta),turn);length=norm(delta)
    sections=[];anchor=start
    for a,b,angle in ((0,.38,0),(.38,.72,14),(.72,1,28)):
        bend=math.radians(-side*angle)
        turn=[[math.cos(bend),-math.sin(bend),0],[math.sin(bend),math.cos(bend),0],[0,0,1]]
        frame=mul(orientation,turn)
        sections.append((a,b,anchor,frame))
        step=point(frame,[0,length*(b-a),0]);anchor=[anchor[k]+step[k] for k in range(3)]
    def plate(offset,size,label,profile,anchor=start,frame=orientation):
        cube=box([anchor[k]+offset[k] for k in range(3)],size,'wing_gold',label,json_euler(frame),anchor)
        cube['_profile']=profile
        cube['_surface_matrix']=frame
        return cube
    cubes=[]
    for j,(a,b,anchor,frame) in enumerate(sections):
        overlap=.045;thickness=.56*(1-(a+b)*.30)
        cube=plate([-thickness/2,-overlap,-2.55],[thickness,length*(b-a)+overlap*2,5.1],
                   f'helmet_wing_{side}_{j}','wing',anchor,frame)
        cube['_wing_span']=[a-overlap/length,b+overlap/length]
        cubes.append(cube)
    # Alpha silhouettes alone disappear edge-on. A closed, tapered metal rim
    # follows the same leading curve and stays joined to the temple socket.
    curve=[(.43,0),(.25,.10),(.16,.26),(.17,.46),(.27,.66),(.42,.84),(.66,1)]
    for cut in (.38,.72):
        for j,((z0,y0),(z1,y1)) in enumerate(zip(curve,curve[1:])):
            if y0<cut<y1:
                curve.insert(j+1,(z0+(z1-z0)*(cut-y0)/(y1-y0),cut));break
    for j,((z0,y0),(z1,y1)) in enumerate(zip(curve,curve[1:])):
        lo,hi,origin,frame=next(s for s in sections if s[0]<=(y0+y1)/2<=s[1])
        a=[0,length*(y0-lo),-2.55+5.1*z0+.035]
        b=[0,length*(y1-lo),-2.55+5.1*z1+.035]
        segment=sub(b,a);offset=point(frame,a);anchor=[origin[k]+offset[k] for k in range(3)]
        taper=1-(y0+y1)*.32
        cubes.append(centered(anchor[0],anchor[1]-.06,anchor[2],.66*taper,norm(segment)+.12,.34*taper,
                              'wing_rim_gold',f'wing_rim_{side}_{j}',json_euler(mul(frame,align([0,1,0],segment))),anchor))
    # Short overlapping coverts thicken the root; the main wing supplies the long tips.
    for j,(y,z,h,d) in enumerate(((.35,-.68,2.7,2.15),(.95,-.62,2.2,1.85),(1.65,-.52,1.5,1.55))):
        cubes.append(plate([side*(.18+j*.045)-.10,y,z-d/2],[.20,h,d],
                           f'wing_covert_{side}_{j}','covert'))
    return cubes

def helmet_facet(corners,label):
    """One planar triangle or quad, with shared edges and a small closing lip."""
    if len(corners)==3:
        low=corners[0];high=[(corners[1][k]+corners[2][k])/2 for k in range(3)]
        tangent=sub(corners[1],corners[2])
    else:
        low,high=([sum(p[k] for p in pair)/2 for k in range(3)]
                  for pair in (corners[:2],corners[2:]))
        tangent=sub(corners[2],corners[3])
    up=sub(high,low);length=norm(up);up=[v/length for v in up]
    dot=sum(a*b for a,b in zip(tangent,up))
    tangent=[a-dot*b for a,b in zip(tangent,up)];length=norm(tangent);tangent=[v/length for v in tangent]
    normal=[tangent[1]*up[2]-tangent[2]*up[1],tangent[2]*up[0]-tangent[0]*up[2],tangent[0]*up[1]-tangent[1]*up[0]]
    matrix=[[tangent[k],up[k],normal[k]] for k in range(3)]
    xy=[[sum(v*t for v,t in zip(sub(p,low),axis)) for axis in (tangent,up)] for p in corners]
    center=[sum(p[k] for p in xy)/len(xy) for k in range(2)]
    # Small in-plane overlaps close alpha-quantized seams without flat step bands.
    xy=[[p[k]+(.09 if p[k]>center[k] else -.09) for k in range(2)] for p in xy]
    lo=[min(p[k] for p in xy) for k in range(2)];hi=[max(p[k] for p in xy) for k in range(2)]
    size=[hi[k]-lo[k] for k in range(2)]
    cube=box([low[0]+lo[0],low[1]+lo[1],low[2]-.13],[*size,.26],
             'helmet_gold',label,json_euler(matrix),low)
    cube['_profile']='shell_patch'
    cube['_surface_matrix']=matrix
    cube['_outline']=[[(p[k]-lo[k])/size[k] for k in range(2)] for p in xy]
    return cube

def fitted_helmet():
    """Swept forehead, narrow crown plateau and continuous angular side folds."""
    cubes=[]
    brow=[0,55.7,-4.05];crown_y=59.95;crown_front=-1.35;crown_back=3.50;crown_half=.55
    # The Lady Maria reference uses long inclined planes and connected returns.
    # Keep that construction language, with Malenia's closed eye-covering visor.
    # Solve each shared corner on its forehead plane; all quads remain planar.
    rise=(58.3-brow[1])/(crown_y-brow[1])
    corner_z=brow[2]+(3.1-rise*crown_half)/2.7*1.35+rise*(crown_front-brow[2])
    sides={}
    for side in (-1,1):
        sides[side]={'front':[side*2.7,55.7,-2.7],'temple':[side*3.55,55.7,-1.1],
                     'back':[side*3.55,55.7,3.50],'eave':[side*3.1,58.3,corner_z],
                     'rear_eave':[side*3.1,58.3,3.50],
                     'crown_front':[side*crown_half,crown_y,crown_front],
                     'crown_back':[side*crown_half,crown_y,crown_back]}
        p=sides[side]
        cubes.append(helmet_facet([brow,p['front'],p['eave'],p['crown_front']],f'helm_forehead_{side}'))
        cubes.append(helmet_facet([p['eave'],p['temple'],p['front']],f'helm_temple_bevel_{side}'))
        cubes.append(helmet_facet([p['temple'],p['back'],p['rear_eave'],p['eave']],f'helm_side_{side}'))
        cubes.append(helmet_facet([p['eave'],p['rear_eave'],p['crown_back'],p['crown_front']],f'helm_roof_{side}'))
    left,right=sides[-1],sides[1]
    cubes.append(helmet_facet([brow,right['crown_front'],left['crown_front']],'helm_front_keel'))
    cubes.append(helmet_facet([left['crown_front'],right['crown_front'],right['crown_back'],left['crown_back']],'helm_crown_plate'))
    cubes.append(helmet_facet([right['back'],left['back'],left['rear_eave'],right['rear_eave']],'helm_back'))
    cubes.append(helmet_facet([left['rear_eave'],right['rear_eave'],right['crown_back'],left['crown_back']],'helm_back_bevel'))
    rim=[right['temple'],right['back'],left['back'],left['temple']]
    def lower_rim(p):return [p[0]*.94,53.9,.4+(p[2]-.4)*.94]
    for j,(a,b) in enumerate(zip(rim,rim[1:])):
        cubes.append(helmet_facet([lower_rim(a),lower_rim(b),b,a],f'helm_lower_rim_{j}'))
    visor=[left['temple'],left['front'],brow,right['front'],right['temple']]
    def visor_bottom(p,y):
        spread=1+.14*(55.7-y)/(55.7-52.35)
        return [p[0]*spread,y,.4+(p[2]-.4)*spread]
    bottom=[visor_bottom(p,y) for p,y in zip(visor,(54.9,53.75,52.35,53.75,54.9))]
    for j in range(4):
        cubes.append(helmet_facet([bottom[j],bottom[j+1],visor[j+1],visor[j]],f'faceted_visor_{j}'))
    for side in (-1,1):
        front=[side*2.7,55.5,-2.7];back=[side*3.55,55.5,-1.1];tip=[side*2.95,51.65,-2.75]
        inset=[-side*.38,.05,.26]
        cubes.append(helmet_facet([tip,front,back],f'helmet_cheek_{side}'))
        cubes.append(helmet_facet([tip,[tip[k]+inset[k] for k in range(3)],
                                  [back[k]+inset[k] for k in range(3)],back],f'helmet_cheek_return_{side}'))
        cubes.extend(helmet_wing(side))
    visor_start=[0,bottom[2][1],bottom[2][2]-.08];visor_delta=sub([0,brow[1],brow[2]-.08],visor_start)
    ridge=centered(*visor_start,.40,norm(visor_delta),.30,'helmet_gold','visor_ridge',
                   json_euler(align([0,1,0],visor_delta)),visor_start)
    ridge['_profile']='cheek';cubes.append(ridge)
    ridge['_surface_matrix']=align([0,1,0],visor_delta)
    # Scale the whole helmet about the brow so the enlarged visor stays near the face.
    scale=1.50;anchor=[0,54.8,-2.4]
    for cube in cubes:
        for field in ('origin','pivot'):
            if field in cube:cube[field]=[anchor[k]+(cube[field][k]-anchor[k])*scale for k in range(3)]
        cube['size']=[v*scale for v in cube['size']]
        if cube['_material']=='helmet_gold':
            cube['_helmet_frame']={'center':[anchor[k]+(v-anchor[k])*scale for k,v in enumerate([0,55.7,.4])],
                                   'unit':scale}
    return cubes

def fur_collar():
    cubes=[]
    for j in range(10):
        theta=j*math.tau/10
        x=.4+5.1*math.cos(theta);z=.35+3.45*math.sin(theta)
        y=47.05+.68*math.sin(theta)+(.12 if j%2 else 0)
        turn=[[math.sin(theta),0,math.cos(theta)],[0,1,0],[-math.cos(theta),0,math.sin(theta)]]
        cube=centered(x,y-.25,z,3.3,2.55,2.15,'fur','collar_tuft',json_euler(turn),[x,y,z])
        cube['_profile']='fur';cubes.append(cube)
    return cubes

def pieces(second):
    out={}
    def put(b,*c):out.setdefault(b,[]).extend(c)
    put('head',centered(0,51,0,6.5,7.4,5.65,'skin','face'),
        centered(0,50.25,-.15,5.4,1.6,4.9,'skin','jaw'),
        centered(0,53.0,-3.05,.72,1.6,.70,'skin','nose'))
    if second:
        # The sealed eyes and branching scars share the face's pixel grid.
        out['head'][0]['_material']='skin_rot'
        out['head'][1]=centered(0,50.5,-.23,5.15,1.25,4.9,'skin_rot','jaw')
        out['head'][2]=centered(0,53.35,-2.86,.75,1.15,.36,'skin','nose')
    else:
        # The skull hidden under the fitted shell no longer forces a square crown.
        out['head'][0]['size'][1]=3.4
        put('head',centered(0,54.25,0,2.8,3.7,2.60,'skin','covered_skull'))
        put('helm',*fitted_helmet())

    # Broad cap joins the locks. Each lock narrows and bends in three steps.
    if second:
        # A full-depth scalp covers the forehead as well as the back of the crown.
        put('hair_root',centered(0,56.7,.10,7.15,2.95,6.70,'hair_dark','hair_cap'),
            centered(0,59.25,.12,6.05,1.05,5.65,'hair','hair_crown'),
            centered(0,52.8,2.9,7.3,5.0,2.0,'hair_dark','hair_underlayer'))
        for side in (-1,1):
            put('hair_root',centered(side*3.12,54.4,-.6,1.45,4.1,4.55,'hair_dark','temple_fill'),
                centered(side*2.48,58.15,.05,1.55,1.70,5.65,'hair','crown_sweep',
                    rotation=(0,0,side*12),pivot=(side*2.48,59,.05)))
    else:
        put('hair_root',centered(0,55.4,2.45,6.25,2.3,4.0,'hair','hair_cap'),
            centered(0,53.1,2.8,6.65,4.0,1.75,'hair_dark','hair_underlayer'))
    count=9 if second else 7
    for j in range(count):
        x=(j-(count-1)/2)*(1.02 if second else 1.08);side=-1 if x<0 else 1
        lengths=(7.8,8.2,(4.2,7.4,5.5,8.8)[j%4]) if second else (7.2,7.4,(4.1,6.8,5.5)[j%3])
        y=(58.5 if second else 57.2)-abs(x)*.24;z=(3.4 if second else 3.15)+(.4 if j%2 else 0)
        start=[x,y,z];offset=0
        for k,length in enumerate(lengths):
            w=(1.90,1.68,1.12)[k]
            sweep=(.18,.58,1.05)[k]*abs(x)/3
            end=[start[0]+side*sweep,start[1]-length,start[2]+(.85,1.18,.85)[k]]
            put('hair_root',connected_lock(start,end,w,1.70 if k<2 else 1.10,
                'hair' if j%3 else 'hair_dark',f'back_lock_{j}_{k}',offset))
            offset+=norm(sub(end,start));start=end
    for side in (-1,1):
        for j in range(3 if second else 2):
            x=side*(2.65+j*.95);y=57.5-j*.7;z=-1.8+j*.5+(0 if second else .7)
            start=[x,y,z];offset=0
            for k,length in enumerate((5.6,5.0,3.2+j)):
                end=[start[0]+side*.28,start[1]-length,start[2]+.32]
                put('hair_root',connected_lock(start,end,1.4-k*.27,.85,
                    'hair',f'face_lock_{side}_{j}_{k}',offset))
                offset+=norm(sub(end,start));start=end
    if second:
        for j,(x,length,angle) in enumerate(((-2.65,5.6,8),(-1.55,3.7,14),
                                             (-.35,2.8,22),(1.05,3.6,-17),(2.38,5.3,-12))):
            put('hair_root',centered(x,59.1-length,-3.20,1.72,length,.88,'hair',f'fringe_{j}',
                rotation=(5,0,angle),pivot=(x,58.5,-2.9)))

    for name in ['phase_two_hair']+[f'hair_{i:02d}' for i in range(1,7)]+[f'hair_end_{i:02d}' for i in range(1,7)]:out[name]=[]
    # Right prosthesis: compact overlapping ferrules, clean plates and dark joints.
    put('prosthetic_arm_r',centered(-7.2,43.5,0,3.8,2.25,3.6,'engraved_gold','shoulder_cup'),
        centered(-7.75,38.35,0,2.8,5.75,3.05,'engraved_gold','upper_arm_plate'),
        centered(-7.75,41.0,-1.65,1.05,2.9,.32,'gold_edge','upper_arm_ridge'),
        centered(-8.3,36.85,0,2.55,1.85,2.65,'joint','elbow_bearing'))
    put('prosthetic_forearm_r',centered(-8.4,35.0,0,3.30,1.25,3.1,'gold_edge','elbow_ring'),
        centered(-8.4,30.6,0,2.7,4.75,2.7,'engraved_gold','forearm_plate'),
        centered(-8.4,30.05,0,2.95,.85,2.85,'gold_edge','wrist_ring'),
        centered(-8.4,31.6,-1.50,.72,2.75,.25,'gold_edge','forearm_ridge'))
    put('prosthetic_hand_r',centered(-8.4,27.9,0,2.50,2.3,1.75,'engraved_gold','prosthetic_palm'))
    put('blade_mount',centered(-8.4,28.45,-1.45,2.1,1.45,2.0,'joint','blade_socket'),
        centered(-8.4,28.7,-2.2,2.35,.72,1.7,'gold_edge','blade_lock'))
    for j in range(4):
        put('prosthetic_fingers_r',centered(-9.27+j*.56,27.6,-.50,.46,1.25,1.35,'gold',f'prosthetic_finger_{j}'))
    put('prosthetic_thumb_r',centered(-6.96,28.25,-.68,.6,1.8,1.0,'gold','prosthetic_thumb',rotation=(15,0,-18),pivot=(-7.15,29.7,0)))
    out['armor_shoulder_r']=[];out['armor_shoulder_l']=[]
    # Natural arm retains a sleeve and mail glove in phase one, rot in phase two.
    upper='skin_rot' if second else 'cloth';lower='skin_rot' if second else 'mail'
    put('upper_arm_l',centered(7.3,42.0,0,3.35,3.6,3.7,upper,'left_shoulder'),
        centered(7.95,37.0,0,2.8,5.5,3.1,upper,'left_upper_arm'))
    if not second:
        out['upper_arm_l'][0]=centered(7.3,41.8,0,3.35,3.8,3.7,'cloth','sleeve_core')
        for j in range(8):
            theta=j*math.pi/4
            x=7.3+1.66*math.cos(theta);z=1.66*math.sin(theta)
            rotation=json_euler(mul(align([0,1,0],[.12,1,0]),
                [[math.sin(theta),0,math.cos(theta)],[0,1,0],[-math.cos(theta),0,math.sin(theta)]]))
            fold=centered(x,41.5,z,1.48,4.6,.65,'pleated_cloth',f'shoulder_sleeve_fold_{j}',rotation,[x,44,z])
            fold['_profile']='sleeve';put('upper_arm_l',fold)
    put('forearm_l',centered(8.4,30.1,0,2.35,7.15,2.7,lower,'left_forearm'),
        centered(8.4,36.15,0,2.9,.75,3.0,'rot' if second else 'cloth_edge','left_cuff'))
    put('hand_l',centered(8.4,26.8,0,2.65,3.45,1.65,lower,'left_palm'))
    out['fingers_l']=[]
    for j in range(4):
        x=7.23+j*.78;length=(1.01,1.295,1.197, .905)[j]
        put(f'finger_l_{j}',centered(x,26.7-length,0,.62,length+.12,.66,lower,f'finger_{j}'))
        put(f'finger_l_tip_{j}',centered(x,26.7-length-1.0,-.06,.54,1.08,.58,lower,f'finger_tip_{j}'))
    put('thumb_l',centered(6.8,27.5,0,.73,1.6,.80,lower,'thumb',rotation=(0,0,-16),pivot=(6.96,28.8,0)))
    put('thumb_l_tip',centered(6.5,26.5,-.06,.62,1.1,.66,lower,'thumb_tip'))

    for side,upper_name,lower_name,foot_name in ((1,'prosthetic_leg_l','prosthetic_shin_l','foot_l'),(-1,'thigh_r','shin_r','prosthetic_foot_r')):
        x=side*3.36;upper_mat='gold' if side==1 else ('skin_rot' if second else 'skin')
        put(upper_name,centered(x,25.0,0,4.0,5.45,4.25,upper_mat,'upper_thigh'),
            centered(x,18.0,0,3.4,7.25,3.65,upper_mat,'lower_thigh'),
            centered(x,16.4,0,3.2,2.1,3.45,'joint' if side==1 else upper_mat,'knee'))
        put(lower_name,centered(x,11.6,0,3.35,5.3,3.7,'engraved_gold' if side==1 else ('skin_rot' if second else 'skin'),'calf'),
            centered(x,3.5,0,2.60,8.4,2.95,'engraved_gold' if side==1 else ('skin_rot' if second else 'skin'),'shin'))
        if side==1:put(lower_name,centered(x,15.7,-1.9,3.5,1.9,.7,'gold_edge','kneecap'))
        put(foot_name,centered(x,1.7,-.35,2.95,2.3,3.5,'gold','ankle'),
            centered(x,.2,-1.75,3.25,1.85,5.7,'engraved_gold','foot'),
            centered(x,.1,-4.2,3.3,1.30,1.15,'gold_edge','toe_cap'))
        if not second:
            # Dark underskirt stays behind/outside the legs, with an open front.
            for group,y,h,w,d in ((upper_name,16.5,13.9,5.6,5.0),(lower_name,4.0,13.0,6.3,5.3)):
                put(group,centered(x,y,d/2+.30,w,h,.35,'dark_cloth','underskirt_back'),
                    centered(x+side*w/2,y,.5,.34,h,d-.7,'dark_cloth','underskirt_side'))
            # Short gathered overskirt: overlapping leaves, raised at the front.
            for j,(y,h,width,offset) in enumerate(((28,2.6,6.3,-.2),(25.4,2.6,5.8,.2),
                                                  (22.8,2.6,4.8,.7),(20.2,2.6,3.6,1.25),(18.6,1.6,2.0,1.9))):
                px=x+side*offset;z=-3.10-j*.045
                put(upper_name,centered(px,y,z,width,h,.44,'pleated_cloth','overskirt_fold'),
                    centered(px-side*(width/2-.22),y,z-.30,.44,h,.20,'cloth_edge','overskirt_border'))

    for n in ('cape_01','cape_02','cape_03','skirt_front','skirt_back','skirt_l','skirt_r'):out[n]=[]
    if not second:
        put('cape_01',*fur_collar())
        for j,(x,y,z,w,h,d,angle) in enumerate(((-1.8,45.0,-4.25,5.8,1.95,.55,12),
                (2.65,45.35,-3.95,4.9,1.95,.58,-16),(5.65,43.25,-2.60,4.0,3.6,.50,24),
                (6.6,42.1,1.10,1.05,4.2,6.1,20),(4.4,46.0,1.40,5.5,.75,6.3,14))):
            cube=centered(x,y,z,w,h,d,'burgundy',f'shoulder_mantle_{j}',rotation=(0,0,angle),pivot=[x,y+h,z])
            if j<3:cube['_profile']='mantle'
            put('cape_01',cube)
        # Carry the mantle over the shoulder blades. The folded cape hangs from
        # this yoke, with a slight outward flare and an uneven trailing edge.
        put('cape_01',centered(1.6,41.3,3.75,12.3,6.1,1.65,'burgundy','mantle_back',
                               rotation=(12,0,0),pivot=(1.6,47,3.75)),
            centered(2.65,44.25,-4.57,2.35,2.35,.52,'engraved_gold','mantle_brooch',
                     rotation=(0,0,45),pivot=(2.65,45.425,-4.57)))
        for j,(bottom,yaw) in enumerate(((10,16),(6,-16),(4,16),(6.5,-16),(9,16))):
            x=-4.35+j*3.0
            # Compensate for the sideways component of the panel pitch.
            roll=math.degrees(math.atan(math.tan(math.radians(10))*math.sin(math.radians(yaw))))
            put('cape_02',centered(x,bottom,4.9,3.84,45.5-bottom,.62,'cape_hem',f'cape_panel_{j}',
                                    rotation=(10,yaw,roll-(j-2)*.65),pivot=(x,45.5,4.9)))
        put('skirt_front',centered(0,28.5,-3.30,9.6,2.0,.42,'cloth','waist_fold'),
            centered(0,27.9,-3.62,3.0,2.7,.24,'engraved_gold','chain_anchor'))
        put('skirt_back',centered(0,20.0,3.35,9.9,10.3,.34,'pleated_cloth','back_drape'))
    else:
        # Broad overlapping bracts grow from the back and hip joints, leaving
        # the moving wing anchors and leg articulation independent.
        for side in (-1,1):
            for j,(width,height,angle) in enumerate(((4.2,6.1,32),(3.3,5.1,66))):
                base=(side*2.6,44.8,3.1+j*.46)
                put('cape_01',centered(*base,width,height,.72,'bract',f'wing_bud_{side}_{j}',
                                        rotation=(-19,0,side*angle),pivot=base))
        for name,side in (('prosthetic_leg_l',1),('thigh_r',-1)):
            for j,(angle,length) in enumerate(((14,5.9),(-25,4.3))):
                base=(side*(3.65+j*.78),30.4,-2.25+j*.55)
                put(name,centered(base[0],base[1]-length,base[2],3.9-j*.42,length,.64,
                                  'bract',f'hip_bud_{j}',rotation=(-9,0,side*angle),pivot=base))
    return out

def refine_model(phase,document,old,source,records):
    second=phase.endswith('phase_two');geo=document['minecraft:geometry'][0]
    bones={b['name']:b for b in geo['bones']};old_bones={b['name']:b for b in old['bones']}
    binding={b['mesh']:b for b in records}
    for name,cubes in pieces(second).items():
        parent=name
        while parent not in PRIMARY:parent=old_bones[parent]['parent']
        anchor=old_bones[parent]['pivot'];entry=binding[name];target=source[entry['source_index']]['geometry_pivot'];scale=entry['scale']
        if name.startswith('blade'):anchor=old_bones['prosthetic_hand_r']['pivot']
        def fit(p):return [round(target[k]+scale*(p[k]-anchor[k])-(2.15 if parent=='head' and k==1 else 0),8) for k in range(3)]
        fitted=[]
        for c in cubes:
            c=copy.deepcopy(c);c['origin']=fit(c['origin']);c['size']=[round(v*scale,8) for v in c['size']]
            if 'pivot' in c:c['pivot']=fit(c['pivot'])
            if '_strand_offset' in c:c['_strand_offset']*=scale
            if '_helmet_frame' in c:
                c['_helmet_frame']['center']=fit(c['_helmet_frame']['center'])
                c['_helmet_frame']['unit']*=scale
            fitted.append(c)
        bones[name]['cubes']=fitted
    # Use the existing continuously skinned body. Large rigid chest/waist plates
    # are empty controls now; removing their cubes does not change the animation.
    for b in geo['bones']:
        name=b['name']
        if '__armor_torso_' in name or '__armor_waist_' in name or '__phase_two_' in name:
            b.pop('cubes',None)
        for c in b.get('cubes',[]):
            if '_material' not in c:
                c['_material']='blade' if name=='blade' else ('skin_rot' if second else 'cloth')
                c['_label']=name
            if '__neck_' in name:
                c['_material']='skin'
                for axis in (0,2):
                    center=c['origin'][axis]+c['size'][axis]/2
                    c['size'][axis]*=.74;c['origin'][axis]=center-c['size'][axis]/2
            if not second and '__pelvis_' in name:c['_material']='pleated_cloth'
            if second and ('__chest_' in name or '__pelvis_' in name):c['_material']='rot_skin'
    # The waist closure follows the pelvis, overlapping the articulated skirt.
    hip=source[8]['geometry_pivot']
    if not second:
        bones['armor_waist']['cubes']=[centered(0,hip[1]+.12,hip[2],7.65,1.02,5.83,'leather','waist_belt'),
              centered(0,hip[1]-.10,hip[2]-3.08,1.85,1.52,.42,'engraved_gold','belt_clasp')]
        joined_skirt_waist(bones,hip)
    for b in geo['bones']:
        if b['name']=='aeonia_core' or b['name'].startswith('petal_'):b.pop('cubes',None)
    native_hands(bones,source,second)
    inner_skirt_chains(geo,bones,second)
    recessed_torso_seams(geo)
    minecraft_planes(geo, phase)
    atlas=pack_uv(geo)
    geo['description']['texture_width']=geo['description']['texture_height']=512
    path=WORK/'appearance'/f'{phase}.atlas.json';path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(atlas,indent=2),encoding='utf-8')


def quaternion_matrix(q):
    x,y,z,w=q
    return [[1-2*(y*y+z*z),2*(x*y-z*w),2*(x*z+y*w)],
            [2*(x*y+z*w),1-2*(x*x+z*z),2*(y*z-x*w)],
            [2*(x*z-y*w),2*(y*z+x*w),1-2*(x*x+y*y)]]


def native_hands(bones,source,second):
    """Actual joint-to-joint geometry; source finger rotations close the grip."""
    for name in ('prosthetic_arm_r','prosthetic_forearm_r','prosthetic_hand_r','prosthetic_fingers_r',
                 'prosthetic_thumb_r','blade_mount','hand_l','fingers_l','thumb_l','thumb_l_tip'):
        bones[name].pop('cubes',None)
    for name in PRIMARY:
        if name.startswith('finger_l_'):bones[name].pop('cubes',None)

    def local(index,origin,size,material,label,rotation=None):
        pivot=source[index]['geometry_pivot']
        cube=box([pivot[a]+origin[a] for a in range(3)],size,material,label,
                 json_euler(rotation or quaternion_matrix(source[index]['bind_world_quaternion_xyzw'])),pivot)
        bones[source[index]['target_name']].setdefault('cubes',[]).append(cube)
        return cube

    def shell_panel(index,start,end,width,thickness,material,label,tangent):
        bind=quaternion_matrix(source[index]['bind_world_quaternion_xyzw'])
        delta=sub(end,start);length=norm(delta);axis=[v/length for v in delta]
        normal=[axis[1]*tangent[2]-axis[2]*tangent[1],axis[2]*tangent[0]-axis[0]*tangent[2],axis[0]*tangent[1]-axis[1]*tangent[0]]
        orientation=[[axis[k],tangent[k],normal[k]] for k in range(3)]
        offset=point(bind,start);anchor=[source[index]['geometry_pivot'][k]+offset[k] for k in range(3)]
        cube=box([anchor[0]-.06,anchor[1]-width/2,anchor[2]-thickness/2],
                 [length+.12,width,thickness],material,label,json_euler(mul(bind,orientation)),anchor)
        bones[source[index]['target_name']].setdefault('cubes',[]).append(cube)

    def segment(index,end,width,depth,material,label,overlap=.15):
        length=norm(sub(source[end]['geometry_pivot'],source[index]['geometry_pivot']))
        local(index,[-overlap,-width/2,-depth/2],[length+overlap*2,width,depth],material,label)
        return length

    segment(103,105,1.65,1.65,'joint','shoulder_axle',.30)
    upper=segment(105,106,2.55,2.65,'engraved_gold','upper_arm_plate',.30)
    # c2120 mesh 27: rounded metal cap, overlapping front shield and an inset boss.
    for j,(a,b,r0,r1) in enumerate(((-.65,.70,1.30,1.90),(.70,2.45,1.90,1.42))):
        for k in range(8):
            angle=k*math.pi/4;c=math.cos(angle);s=math.sin(angle)
            shell_panel(105,[a,r0*c,r0*s],[b,r1*c,r1*s],1.48,.30,'gold',
                        f'pauldron_cap_{j}_{k}',[0,s,-c])
    shield=local(105,[-.72,-1.95,-2.06],[4.10,3.90,.34],'engraved_gold','pauldron_shield')
    shield['_profile']='pauldron'
    boss=local(105,[.40,-.68,-2.29],[1.36,1.36,.26],'gold_edge','pauldron_medallion')
    boss['_profile']='medallion'
    local(105,[1,-1.40,-.42],[upper-1.4,.30,.84],'gold_edge','upper_arm_ridge')
    segment(106,107,1.85,1.95,'joint','elbow_axle',.30)
    local(106,[-.50,-1.28,-1.32],[1.18,2.56,2.64],'gold_edge','elbow_collar')
    forearm=segment(107,114,2.50,2.60,'engraved_gold','forearm_plate',.20)
    local(107,[-.30,-1.38,-1.43],[.78,2.76,2.86],'gold_edge','forearm_cuff')
    local(107,[forearm-.65,-1.33,-1.37],[1.05,2.66,2.74],'joint','wrist_axle')
    local(107,[1.1,-1.42,-.40],[forearm-2.0,.30,.80],'gold_edge','forearm_ridge')

    for hand,thumb,first,material in ((114,115,118,'gold'),(76,77,80,'skin_rot' if second else 'mail')):
        local(hand,[-.35,-1.27,-.63],[2.80,2.54,1.26],material,'native_palm')
        local(hand,[-.42,-1.12,-.70],[.78,2.24,1.40],'gold_edge' if hand==114 else material,'wrist_seal')
        if hand==114:
            local(hand,[.35,-1.19,-.76],[1.75,2.38,.23],'engraved_gold','palm_backplate')
        for index in (thumb,first,first+3,first+6,first+9):
            for part in range(2):
                segment(index+part,index+part+1,(.64 if index==thumb else .59)-part*.075,(.66 if index==thumb else .60)-part*.075,
                        material,f'native_finger_{index}_{part}',.14)
            length=norm(sub(source[index+2]['geometry_pivot'],source[index+1]['geometry_pivot']))*.75
            local(index+2,[-.12,-.23,-.23],[length+.12,.46,.46],material,f'native_finger_{index}_tip')

    # Keep the blade and contact anchors fixed; add a hilt back to its real origin.
    pivot=source[108]['geometry_pivot'];root=bones['blade_root']['pivot']
    delta=sub(root,pivot);length=norm(delta);rotation=align([1,0,0],delta)
    # Extend behind the hand, retaining the blade-side endpoint and grip axis.
    extension=1.60
    local(108,[-1.05-extension,-.34,-.34],[length+1.20+extension,.68,.68],'leather','sword_grip',rotation)
    local(108,[-1.14-extension,-.43,-.43],[.40,.86,.86],'gold_edge','grip_pommel',rotation)
    local(108,[length-.22,-.65,-.64],[.46,1.30,1.28],'engraved_gold','blade_collar',rotation)


def joined_skirt_waist(bones,hip):
    """A closed, tapered hip yoke covers the shirt-to-skirt articulation.

    The former front-only fold and shallow belt were partly inside the torso;
    side panels ended beyond their reach. Three overlapping tiers join around
    the hips, with their exterior faces offset to avoid coplanar flicker.
    """
    front=bones['skirt_front']['cubes']
    front.clear()
    for i,(bottom,height,width,depth) in enumerate(((-.48,.75,8.10,5.90),
                                                   (-1.30,.93,9.00,6.20))):
        front.append(centered(0,hip[1]+bottom,hip[2],width,height,depth,
                              'pleated_cloth',f'waist_yoke_{i}'))
    # The moving skirt starts under the broad lower tier, not beside the belt.
    cap=hip[1]-.45
    for name in ('prosthetic_leg_l','thigh_r'):
        for cube in bones[name]['cubes']:
            if cube['_label'] in ('overskirt_fold','overskirt_border','underskirt_back','underskirt_side'):
                if cube['origin'][1]+cube['size'][1]>cap:
                    cube['size'][1]=cap-cube['origin'][1]


def inner_skirt_chains(geo,bones,second):
    """Eight chains share two hinge rows per leg, with overlapping joints.

    Their upper sections remain beneath the skirt. Each row rotates only about
    X, so every chain endpoint lies on its hinge axis and stays connected.
    Phase two carries the same empty controls for the shared animation library.
    """
    width,depth=.60,.40
    definitions=[]
    for side,index,name,leg in ((1,34,'prosthetic_leg_l','l'),(-1,62,'thigh_r','r')):
        parent=bones[name]
        # The two phases use the same authored leg binding; reuse phase one's
        # fitted cloth envelope for these empty phase-two controls.
        if second:
            first=json.loads((WORK/'geo/malenia.geo.json').read_text(encoding='utf-8'))['minecraft:geometry'][0]
            controls=[copy.deepcopy(b) for b in first['bones'] if b['name'].startswith(f'ornament_chain_{leg}_')]
            for b in controls:b.pop('cubes',None)
            geo['bones'].extend(controls)
            continue
        folds=[c for c in parent['cubes'] if c['_label']=='overskirt_fold']
        waist=max(folds,key=lambda c:c['origin'][1]+c['size'][1])
        top=waist['origin'][1]+waist['size'][1]-.15
        lo=waist['origin'][0]+width/2+.12
        hi=waist['origin'][0]+waist['size'][0]-width/2-.12
        if side>0:lo=max(lo,.36)
        else:hi=min(hi,-.36)
        # Negative Z faces forward. Put the whole chain behind every skirt leaf.
        z=max(c['origin'][2]+c['size'][2] for c in folds)+.06+depth/2
        rows=[top,top-(top-4.9)*.42,top-(top-4.9)*.74]
        carriers=[parent]
        for part,y in enumerate(rows[1:],1):
            carrier={'name':f'ornament_chain_{leg}_{part}','parent':carriers[-1]['name'],
                     'pivot':[(lo+hi)/2,y,z]}
            geo['bones'].append(carrier);carriers.append(carrier)
        definitions.append({'leg':leg,'parent':name,'controls':[c['name'] for c in carriers[1:]],
                            'pivots':[c['pivot'] for c in carriers[1:]]})
        for j in range(4):
            offset=(j-1.5)*4/3
            x=lo+(hi-lo)*j/3 if side>0 else hi-(hi-lo)*j/3
            bottom=6.5+(.9,0,.5,1.7)[j]
            slope=math.tan(math.radians(side*offset*.8125))
            for part,(a,b) in enumerate(zip(rows,rows[1:]+[bottom])):
                start=[x+slope*(top-a),a,z];end=[x+slope*(top-b),b,z]
                cube=connected_lock(start,end,width,depth,'chain',f'chain_{index}_{j}_{part}',top-a)
                carriers[part].setdefault('cubes',[]).append(cube)
    if not second:
        path=WORK/'rig/ornament_controls.json'
        path.write_text(json.dumps({'schema':1,'max_bend_degrees':12,'chains':definitions},indent=2)+'\n',encoding='utf-8')


def recessed_torso_seams(geo):
    """Adjacent skin strips meet at their exterior; inset lips cover bent seams."""
    import re
    parts={}
    for b in geo['bones']:
        m=re.search(r'__(pelvis|body|chest|neck)_(\d+)_(\d+)',b['name'])
        if m and b.get('cubes'):
            parts.setdefault((m[1],m[2]),[]).append((int(m[3]),b))
    for group in parts.values():
        if len(group)<2:continue
        for _,b in sorted(group):
            cube=b['cubes'][0]
            if cube.get('rotation'):continue
            origin=cube['origin'][:];size=cube['size'][:]
            cube['origin'][1]+=.12;cube['size'][1]-=.24
            # The old .24 overlap remains only beneath the visible surface.
            lip=copy.deepcopy(cube);lip['origin']=[origin[0]+.07,origin[1],origin[2]+.07]
            lip['size']=[size[0]-.14,.36,size[2]-.14];lip['_label']+='__seam_lip'
            if min(lip['size'])>.02:b['cubes'].append(lip)

def pack_uv(geo):
    faces=('north','east','south','west','up','down');items=[]
    for b in geo['bones']:
        for i,c in enumerate(b.get('cubes',[])):
            material=c.pop('_material');label=c.pop('_label');offset=c.pop('_strand_offset',None);profile=c.pop('_profile',None);outline=c.pop('_outline',None);surface=c.pop('_surface_matrix',None)
            wing_span=c.pop('_wing_span',None);helmet_frame=c.pop('_helmet_frame',None);w,h,d=c['size'];c['uv']={}
            if material=='bract':profile='bract'
            density=6 if material=='chain' or profile else 3 if any(v in label for v in ('visor','feather','clasp')) else 2
            for face,(width,height) in zip(faces,((w,h),(d,h),(w,h),(d,h),(w,d),(w,d))):
                if width<.01 or height<.01:continue
                pw=max(6 if material=='chain' else 2,math.ceil(width*density));ph=max(2,math.ceil(height*density))
                item={'cube':c,'bone':b['name'],'index':i,'face':face,'w':pw,'h':ph,'material':material,'label':label,
                      'origin':c['origin'],'size':c['size']}
                if offset is not None:item['strand_offset']=round(offset*density)
                if profile:item['profile']=profile
                if outline:item['outline']=outline
                if surface:item['surface']={'matrix':surface,'pivot':c['pivot']}
                if wing_span:item['wing_span']=wing_span
                if helmet_frame:item['helmet_frame']=helmet_frame
                items.append(item)
    x=y=row=1;layout=[]
    for item in sorted(items,key=lambda i:(-i['h'],-i['w'])):
        w,h=item['w'],item['h']
        if x+w+1>512:x=1;y+=row+2;row=0
        if y+h+1>512:raise ValueError('Appearance atlas exceeds 512 pixels')
        item['cube']['uv'][item['face']]={'uv':[x,y],'uv_size':[w,h]}
        layout.append({k:v for k,v in item.items() if k!='cube'}|{'x':x,'y':y})
        x+=w+2;row=max(row,h)
    return {'schema':1,'width':512,'height':512,'used_height':y+row+1,'pixel_density':2,'faces':layout}


def minecraft_planes(geo, phase):
    """Approved 2026-10-17 cuboid silhouettes; original joint transforms stay intact."""
    for bone in geo['bones']:
        if bone['name'] == 'helm' and bone.get('cubes'):
            # The broad wing already supplies the complete silhouette. Retain
            # its root cover and real metal rim, remove two stacked surface scales.
            bone['cubes'] = [c for c in bone['cubes'] if not (c['_label'].startswith('wing_covert_') and not c['_label'].endswith('_0'))]
        if bone['name'] == 'upper_arm_l' and phase == 'malenia':
            # Four wider diagonal sleeve planes around the unchanged core.
            kept = []
            for c in bone['cubes']:
                if c['_label'].startswith('shoulder_sleeve_fold_'):
                    if int(c['_label'].split('_')[-1]) % 2 == 0: continue
                    width = c['size'][0] * 1.58
                    c['origin'][0] -= (width - c['size'][0]) / 2
                    c['size'][0] = width
                    c.pop('_profile', None)
                kept.append(c)
            bone['cubes'] = kept
        if bone['name'] == 'src_105_R_UpperArm':
            plate = next(c for c in bone['cubes'] if c['_label'] == 'upper_arm_plate')
            # Recover the existing bind frame from the original plate, so the
            # new shoulder follows precisely the same source joint and animation.
            from scipy.spatial.transform import Rotation
            bind = Rotation.from_euler('xyz', plate['rotation'], degrees=True).as_matrix().tolist()
            pivot = plate['pivot']
            kept = [c for c in bone['cubes'] if not c['_label'].startswith('pauldron_cap_')]
            for k in range(6):
                angle = (k + .5) * math.pi / 3
                cs, sn = math.cos(angle), math.sin(angle)
                start, end = [-.65, 1.45*cs, 1.45*sn], [2.45, 1.87*cs, 1.87*sn]
                tangent = [0, sn, -cs]
                delta = sub(end,start); length = norm(delta); axis = [v/length for v in delta]
                normal = [axis[1]*tangent[2]-axis[2]*tangent[1],axis[2]*tangent[0]-axis[0]*tangent[2],axis[0]*tangent[1]-axis[1]*tangent[0]]
                frame = mul(bind, [[axis[j],tangent[j],normal[j]] for j in range(3)])
                offset = point(bind,start); anchor = [pivot[j]+offset[j] for j in range(3)]
                kept.append(box([anchor[0]-.08,anchor[1]-1.14,anchor[2]-.19],
                                [length+.16,2.28,.38], 'gold', f'pauldron_main_facet_{k}', json_euler(frame), anchor))
            # Closed shoulder end prevents seeing into the shell from above.
            kept.append(box([pivot[0]-.76,pivot[1]-1.45,pivot[2]-1.45], [.32,2.9,2.9],
                            'gold','pauldron_top',plate['rotation'],pivot))
            for c in kept:
                if c['_label']=='pauldron_medallion':
                    c.pop('_profile',None)  # square inset, painted angular insignia
            bone['cubes'] = kept
