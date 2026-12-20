'use strict';

// After the pose capture, run node tools/mounted/workbench.js. All coordinates
// are pixels, +Y up, +Z forward. Blockbench 5 uses native editor-space keys.
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const {size, parts, faces, pixels, png} = require('./build');
const clips = require('../../build/putrescent-review/knight-poses.json');

const ZERO = [0, 0, 0], ONE = [1, 1, 1];
const add = (a, b) => a.map((x, i) => x + b[i]);
const sub = (a, b) => a.map((x, i) => x - b[i]);
const mul = (a, k) => a.map(x => x * k);
const dot = (a, b) => a[0]*b[0] + a[1]*b[1] + a[2]*b[2];
const cross = (a, b) => [a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0]];
const clean = v => v.map(x => Math.round(x * 10000) / 10000);
const deg = 180 / Math.PI;
function id(name) {
    const hex = crypto.createHash('sha256').update('putrescent_knight/' + name).digest('hex');
    return [hex.slice(0,8), hex.slice(8,12), '4'+hex.slice(13,16), '8'+hex.slice(17,20), hex.slice(20,32)].join('-');
}

// JOML columns in model pixels.
function unpack(row) {
    const basis = [row.slice(1,4), row.slice(5,8), row.slice(9,12)];
    const origin = row.slice(13,16);
    return {basis, origin, tone: row[0]};
}
function relative(w, parent) {
    if (!parent) return w;
    const [x,y,z] = parent.basis;
    const inv = [cross(y,z), cross(z,x), cross(x,y)];
    const det = dot(inv[0],x);
    if (Math.abs(det) < 1e-10) throw Error('Non-invertible parent transform');
    const local = v => inv.map(axis => dot(axis,v)/det);
    return {basis: w.basis.map(local), origin: local(sub(w.origin,parent.origin))};
}

// Rz * Ry * Rx. Compare both equivalent Euler branches with the last frame.
// At a yaw pole, preserve the previous X and solve the remaining coupled angle.
function decompose(basis, previous) {
    const scale = basis.map(axis => Math.hypot(...axis));
    if (scale.some(x => x < 1e-8)) return {rotation: previous, scale};
    if (dot(cross(basis[0],basis[1]),basis[2]) < 0) scale[0] *= -1;
    const [a,b,c] = basis.map((v,i) => mul(v,1/scale[i]));
    const horizontal = Math.hypot(a[0],a[1]);
    const y = Math.atan2(-a[2], horizontal) * deg;
    const x = horizontal > 1e-5 ? Math.atan2(b[2], c[2]) * deg : previous[0];
    const z = horizontal > 1e-5 ? Math.atan2(a[1], a[0]) * deg
        : Math.atan2(-b[0], b[1]) * deg + Math.sign(y) * x;
    const near = v => v.map((n,i) => n + 360 * Math.round((previous[i]-n)/360));
    const distance = v => v.reduce((sum,n,i) => sum + (previous[i]-n)**2, 0);
    const first = near([x,y,z]), second = near([x+180,180-y,z+180]);
    return {rotation: distance(first) <= distance(second) ? first : second, scale};
}

const frames = Object.values(clips).flat();
const keys = [...new Set(frames.flatMap(frame => Object.keys(frame)))].filter(k => !k.startsWith('SPARK'));
const template = name => parts[name] ? name : name.slice(0,-1);
const segment = name => Number(name.slice(-1));
const tower = k => ['BRIDGE','DRUM','CONDUITS','RING','BAND'].includes(template(k));
function parentFor(name) {
    const i = segment(name);
    switch (template(name)) {
        case 'BODY': case 'STREAMER': return 'WAIST';
        case 'COLLAR': case 'CORE': case 'SPINE': case 'CLAVICLE': case 'JOINT':
        case 'FUSE0': case 'FUSE1': case 'FUSE2': case 'FUSE3': case 'BREAKER': return 'BODY';
        case 'NAPE': return 'SPINE';
        case 'HEAD': return 'NAPE';
        case 'VISOR': return 'HEAD';
        // Mesh links stretch to solve the grip. Keep sibling joints in unscaled space.
        case 'ARM': case 'FOREARM': case 'WISP': case 'CONTACTS': case 'CUFF': return 'JOINT'+i;
        case 'FIST': case 'CONTACT': return 'CUFF'+i;
        case 'SHELL': case 'GAUGES': case 'PLATES': case 'NECK': case 'TAIL':
        case 'THIGH': case 'SHIN': case 'FOOT': return 'FRAME';
        case 'BROW': case 'FACE': case 'EYES': case 'NOZZLE': return 'NECK';
        case 'TAIL_TIP': return 'TAIL';
        case 'TOE': return 'FOOT'+i;
        case 'CONDUITS': case 'RING': case 'BAND': return 'DRUM'+i;
        default: return tower(name) ? 'tide' : 'root';
    }
}

// Neutral pose, with the blade and the six tide segments parked beside the rig.
const stage = {root: ZERO, tide: [-45,0,0]};
function bind(name) {
    const i = segment(name), side = i === 0 ? -1 : 1;
    switch (template(name)) {
        case 'WAIST': return [0,36,0];
        case 'BODY': case 'CORE': case 'COLLAR':
        case 'FUSE0': case 'FUSE1': case 'FUSE2': case 'FUSE3': case 'BREAKER': return [0,42,0];
        case 'SPINE': return [0,53,0];
        case 'NAPE': return [0,60,6];
        case 'HEAD': case 'VISOR': return [0,57,14.5];
        case 'STREAMER': return [6*side,35,-2];
        case 'CLAVICLE': return [9*side,55,0];
        case 'JOINT': case 'ARM': case 'CONTACTS': return [12*side,52,0];
        case 'FOREARM': case 'WISP': return [12*side,36,0];
        case 'CUFF': case 'FIST': case 'CONTACT': return [12*side,20,0];
        case 'FRAME': case 'SHELL': case 'PLATES': case 'GAUGES': return [0,24,0];
        case 'NECK': case 'BROW': case 'FACE': case 'EYES': case 'NOZZLE': return [0,29,15];
        case 'THIGH': case 'SHIN': case 'FOOT': case 'TOE':
            return [side*4.75,{THIGH:24,SHIN:12,FOOT:0,TOE:0}[template(name)],11];
        case 'TAIL': return [0,29,-17];
        case 'TAIL_TIP': return [0,19,-17];
        case 'CLEAVER': return [52,34,0];
        case 'DRUM': case 'CONDUITS': return [-45,12*i,0];
        case 'BAND': case 'RING': return [-45,i===6 ? -2 : 12*i+10,0];
        case 'BRIDGE': return [-45,84,0];
        default: return ZERO;
    }
}

const elements = [], groups = [], nodes = new Map();
function group(name, parent, origin, rotation = ZERO) {
    if (nodes.has(name)) throw Error('Duplicate bone: '+name);
    const uuid = id('bone/'+name);
    const tree = {uuid, isOpen: name==='root', children: []};
    groups.push({name,uuid,origin,rotation,export:true,visibility:true,isOpen:tree.isOpen});
    nodes.set(name,{name,parent,uuid,origin,rotation,tree});
}
group('root',null,ZERO);
group('tide','root',stage.tide);

function cube(name, bone, origin, local, row, tone, inset) {
    const [x,y,z,w,h,d] = row;
    const center = add(origin,sub([x,y,z],local));
    const half = [w/2,h/2,d/2];
    const uv = row.slice(6+2*tone,8+2*tone);
    if (uv.length !== 2) throw Error('Missing texture for '+name);
    const mapped = {};
    for (const [side,rect] of Object.entries(faces(w,h,d))) {
        mapped[side] = {uv:rect.map((n,i) => n+uv[i%2]),texture:0};
    }
    const uuid = id('cube/'+name);
    elements.push({name,uuid,type:'cube',box_uv:false,from: clean(sub(center,half)),to:clean(add(center,half)),
        origin,rotation:ZERO,autouv:0,export:true,faces:mapped,...(inset ? {inflate:-inset} : {})});
    nodes.get(bone).tree.children.push(uuid);
}

const variants = new Map();
for (const name of keys) {
    const source = parts[template(name)];
    if (!source) throw Error('Unknown part: '+name);
    let parent = parentFor(name);
    // A floor ring can also play alone during shutdown, without its usual tide segment.
    if (!stage[parent] && frames.some(frame => frame[name] && !frame[parent])) {
        parent = tower(name) ? 'tide' : 'root';
    }
    const origin = bind(name);
    group(name,parent,origin);
    const tones = [...new Set(frames.filter(f => f[name]).map(f => f[name][0]))];
    const dynamic = tones.length > 1 && source.some(row => row.length === 12);
    if (dynamic) {
        variants.set(name,tones.map(t => name+'_'+['ice','amber','off'][t]));
        for (const key of variants.get(name)) group(key,name,origin);
    }
    source.forEach((row, i) => {
        const colors = row.length === 12 ? tones : [0];
        colors.forEach((tone, rank) => {
            const bone = dynamic && row.length === 12 ? variants.get(name)[rank] : name;
            // Edit mode shows all lamp layers. Nest the inactive inserts just below the face.
            const inset = (name === 'BREAKER' ? 0.06 : 0) + rank * 0.015;
            cube(bone+'_'+i,bone,origin,ZERO,row,tone,inset);
        });
    });
}
for (const node of nodes.values()) {
    if (node.parent) nodes.get(node.parent).tree.children.push(node.tree);
}

const defaults = {position:ZERO, rotation:ZERO, scale:ONE};
const epsilon = {position:0.035, rotation:0.2, scale:0.002};
const error = (a,b) => Math.max(...a.map((n,i) => Math.abs(n-b[i])));
const collapsed = v => v.every(n => Math.abs(n) < 1e-6);

// Linear reduction in tick space. Never interpolate across visibility changes
// (the dismounted horse and the tide may teleport while hidden).
function reduce(channel, values, toggle) {
    const tolerance = epsilon[channel];
    if (values.every(v => error(v,defaults[channel]) < tolerance)) return [];
    if (toggle) return values.flatMap((v,i) => i && !error(v,values[i-1]) ? [] : [[i,'step']]);
    if (values.every(v => error(v,values[0]) < tolerance)) return [[0,'linear']];
    const out = [];
    function span(a,b) {
        if (a >= b) return;
        let worst = tolerance, split;
        for (let i=a+1;i<b;i++) {
            const u = (i-a)/(b-a);
            const predicted = values[a].map((n,j) => n + (values[b][j]-n)*u);
            const e = error(values[i], predicted);
            if (e > worst) { worst=e; split=i; }
        }
        if (split) {
            span(a,split);
            span(split,b);
        } else {
            out.push([a,'linear']);
        }
    }
    let start = 0;
    if (channel === 'scale') {
        for (let i=1;i<values.length;i++) {
            if (collapsed(values[i-1]) === collapsed(values[i])) continue;
            span(start,i-1);
            out.push([i-1,'step']);
            start = i;
        }
    }
    span(start,values.length-1);
    out.push([values.length-1,'linear']);
    return out;
}

function filled(values, fallback) {
    let last = values.find(v => v != null) ?? fallback;
    return values.map(v => last = v ?? last);
}

function animate(move,clip) {
    const animators = {};
    function track(name,channel,values,toggle=false) {
        const selected = reduce(channel,values,toggle);
        if (!selected.length) return;
        const bone = nodes.get(name);
        const animator = animators[bone.uuid] ??= {name,type:'bone',quaternion_interpolation:false,keyframes:[]};
        for (const [i,interpolation] of selected) {
            const [x,y,z] = clean(values[i]).map(String);
            animator.keyframes.push({channel,time:i/20,interpolation,data_points:[{x,y,z}],
                uuid:id(['key',move,name,channel,i].join('/'))});
        }
    }
    const world = clip.map(f => Object.fromEntries(Object.entries(f)
        .filter(([name]) => nodes.has(name)).map(([name,m]) => [name,unpack(m)])));
    const visible = {};
    for (const [carrier,isMember] of [['tide',tower]]) {
        visible[carrier] = world.map(f => Object.keys(f).some(isMember));
        track(carrier,'scale',visible[carrier].map(v => v ? ONE : ZERO),true);
        if (visible[carrier].some(Boolean)) track(carrier,'position',[mul(stage[carrier],-1)]);
    }
    for (const name of keys) {
        const bone = nodes.get(name), parent = bone.parent;
        const offset = sub(bone.origin,nodes.get(parent).origin);
        let previous = bone.rotation;
        const samples = world.map((frame,i) => {
            if (visible[parent] && !visible[parent][i]) return null;
            const base = frame[parent];
            if (!stage[parent] && !base) return null;
            if (base && Math.abs(dot(cross(base.basis[0],base.basis[1]),base.basis[2])) < 1e-10) return null;
            if (!frame[name]) return {scale:ZERO};
            const local = relative(frame[name],base);
            const {rotation, scale} = decompose(local.basis,previous);
            previous = rotation;
            return {position:sub(local.origin,offset), rotation:sub(rotation,bone.rotation),
                scale,tone:frame[name].tone};
        });
        if (!samples.some(Boolean)) continue;
        for (const [channel, fallback] of Object.entries(defaults)) {
            track(name,channel,filled(samples.map(sample => sample?.[channel]),fallback));
        }
        if (!variants.has(name) || !samples.some(sample => sample?.tone != null)) continue;
        const tones = filled(samples.map(sample => sample?.tone),0);
        for (const lamp of variants.get(name)) {
            const index = ['ice','amber','off'].indexOf(lamp.split('_').pop());
            track(lamp,'scale',tones.map(t => t===index ? ONE : ZERO),true);
        }
    }
    const loop = ['IDLE','APPROACH','DORMANT'].includes(move);
    return {name:'animation.putrescent_knight.'+move.toLowerCase(), uuid:id('animation/'+move),
        length:(clip.length-1)/20,loop:loop ? 'loop' : 'once',snapping:20,override:false,animators};
}

function project() {
    const texture = {name:'mounted_trial.png',id:'0',uuid:id('texture'),width:size,height:size,
        uv_width:size,uv_height:size,internal:true,saved:false,render_mode:'default',
        source:'data:image/png;base64,'+png(size,size,pixels).toString('base64')};
    return {meta:{format_version:'5.0',model_format:'free',box_uv:false},
        name:'Putrescent Knight',model_identifier:'putrescent_knight',resolution:{width:size,height:size},
        elements,groups,outliner:[nodes.get('root').tree],textures:[texture],
        animations:Object.entries(clips).map(([move,clip]) => animate(move,clip))};
}

module.exports = project;
if (require.main === module) {
    const data = project();
    fs.writeFileSync(path.join(__dirname,'putrescent_knight.bbmodel'),JSON.stringify(data)+'\n');
    const tracks = data.animations.flatMap(a => Object.values(a.animators));
    console.log({cubes:elements.length,bones:groups.length,clips:data.animations.length,
        keyframes:tracks.reduce((n,t) => n+t.keyframes.length,0)});
}
