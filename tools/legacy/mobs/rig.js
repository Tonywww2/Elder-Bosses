'use strict';

// Author in Blockbench coordinates: +Y up, -Z forward, +X on the actor's right.
// Bone pivots and box centres are absolute, animation offsets are parent-local.
const {createHash} = require('node:crypto');
const {deflateSync, crc32} = require('node:zlib');
const paint = require('./paint');
const zero = [0,0,0];
const clean = v => v.map(n => Math.round(n*10000)/10000);
const position = ([x,y,z]) => [-x,y,z];
const rotation = ([x,y,z]) => [-x,-y,z];
const convert = {position, rotation, scale: v => v};

function png(width,height,rgb) {
    const int = n => { const b = Buffer.alloc(4); b.writeUInt32BE(n); return b; };
    function chunk(tag, data) {
        const bytes = Buffer.concat([Buffer.from(tag), data]);
        return Buffer.concat([int(data.length), bytes, int(crc32(bytes))]);
    }
    const stride = width*3+1;
    const pixels = Buffer.alloc(height*stride);
    for (let y=0; y<height; y++) for (let x=0; x<width; x++)
        pixels.writeUIntBE(rgb[y*width+x] & 0xffffff, y*stride+x*3+1, 3);
    return Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),
        chunk('IHDR',Buffer.concat([int(width),int(height),Buffer.from([8,2,0,0,0])])),
        chunk('IDAT',deflateSync(pixels,{level:9})),chunk('IEND',Buffer.alloc(0))]);
}

// Same-size mirrored limbs can share a swatch. No rotation during packing.
// Each island has one extra texel of its own edge colour on all four sides.
function atlas(elements) {
    const islands = new Map();
    for (const e of elements) {
        const [w,h,d] = e.to.map((v,i) => Math.max(1,Math.round(v-e.from[i])));
        for (const [face,[width,height]] of Object.entries({
            north:[w,h],south:[w,h],east:[d,h],west:[d,h],up:[w,d],down:[w,d]
        })) {
            const key = [e.material,e.motif,face,width,height].join('/');
            if (!islands.has(key)) islands.set(key, {
                material:e.material, motif:e.motif, face, width, height, uv:[]
            });
            e.faces[face] = {uv:islands.get(key).uv,texture:0};
        }
    }
    const tiles = [...islands.values()].sort((a,b) => b.height-a.height || b.width-a.width);
    function pack(size) {
        let x=1, y=1, row=0;
        for (const {width,height,uv} of tiles) {
            if (x+width>=size) { x=1; y+=row; row=0; }
            if (x+width>=size || y+height>=size) return false;
            uv.splice(0,4,x,y,x+width,y+height);
            x+=width+2;
            row=Math.max(row,height+2);
        }
        return true;
    }
    const size = [64,128,256].find(pack);
    if (!size) throw Error('Atlas overflow');
    const rgb = new Uint32Array(size*size).fill(0x201c23);
    for (const tile of tiles) {
        const {width:w,height:h,uv:[u,v]} = tile;
        const pixels = paint(tile);
        for (let y=-1; y<=h; y++) for (let x=-1; x<=w; x++)
            rgb[(v+y)*size+u+x] = pixels[Math.max(0, Math.min(h-1,y))*w + Math.max(0,Math.min(w-1,x))];
    }
    return {size,rgb,image:png(size,size,rgb)};
}

function exportCube(e) {
    const result = {origin:[-e.to[0],e.from[1],e.from[2]],
        size:clean(e.to.map((x,i) => x-e.from[i])), uv:{}};
    if (e.rotation.some(Boolean)) {
        result.pivot = position(e.origin);
        result.rotation = rotation(e.rotation);
    }
    for (const [name,{uv:[u,v,x,y]}] of Object.entries(e.faces)) {
        result.uv[name] = name==='up' || name==='down'
            ? {uv:[x,y],uv_size:[u-x,v-y]} : {uv:[u,v],uv_size:[x-u,y-v]};
    }
    return result;
}

function rig(id) {
    function uuid(label) {
        const hex = createHash('sha256').update('region/'+id+'/'+label).digest('hex');
        return [hex.slice(0,8),hex.slice(8,12),'4'+hex.slice(13,16),'8'+hex.slice(17,20),hex.slice(20,32)].join('-');
    }
    const nodes = new Map(), elements = [], animations = {}, clips = [];
    function bone(name,parent,x,y,z,angles=zero) {
        if (nodes.has(name) || (parent && !nodes.has(parent))) throw Error('Bad hierarchy: '+name);
        const key = uuid('bone/'+name);
        const tree = {uuid:key,isOpen:!parent,children:[]};
        if (parent) nodes.get(parent).tree.children.push(tree);
        nodes.set(name,{name,uuid:key,parent,tree,origin:clean([x,y,z]),rotation:angles,cubes:[]});
    }
    bone('root',null,0,0,0);
    function box(part,material,x,y,z,w,h,d,motif='',angles=zero,pivot=[x,y,z]) {
        const node = nodes.get(part);
        if (!node || ![w,h,d].every(v=>v>0)) throw Error('Bad cube: '+part);
        const name = [part,material,motif,node.cubes.length].filter(v=>v!=='').join('_');
        const cube = {name,type:'cube',uuid:uuid('box/'+name),box_uv:false,autouv:0,export:true,
            from:clean([x-w/2,y-h/2,z-d/2]),to:clean([x+w/2,y+h/2,z+d/2]),
            origin:clean(pivot),rotation:angles,material,motif,faces:{}};
        node.tree.children.push(cube.uuid);
        node.cubes.push(cube);
        elements.push(cube);
    }
    function clip(name,length,loop=false) {
        if (animations[name]) throw Error('Duplicate clip '+name);
        const runtime = animations[name] = {animation_length:length/20,loop,bones:{}};
        const editor = {name,uuid:uuid(name),length:length/20,loop:loop?'loop':'once',snapping:20,animators:{}};
        clips.push(editor);
        function track(channel,bone,...frames) {
            const node = nodes.get(bone);
            if (!node) throw Error('Unknown bone '+bone);
            const target = runtime.bones[bone] ??= {};
            if (target[channel]) throw Error('Duplicate track '+bone+'/'+channel);
            const keys = target[channel] = {};
            const animator = editor.animators[node.uuid] ??= {name:bone,type:'bone',keyframes:[]};
            const neutral = channel==='scale' ? [1,1,1] : zero;
            if (frames[0][0]>0) frames.unshift([0,...neutral]);
            if (frames.at(-1)[0]<length) frames.push([length,...(loop?frames[0].slice(1):neutral)]);
            let previous = -1;
            for (const [tick,...vector] of frames) {
                if (tick<=previous || tick>length || vector.length!==3 || !vector.every(Number.isFinite))
                    throw Error('Invalid key '+id+'/'+name+'/'+bone+'/'+tick);
                previous=tick;
                // Keep even whole-second keys fractional so JSON preserves chronological order.
                keys[(tick/20).toFixed(2)] = convert[channel](clean(vector));
                const [x,y,z] = clean(vector).map(String);
                animator.keyframes.push({channel,time:tick/20,interpolation:'linear',data_points:[{x,y,z}],
                    uuid:uuid([name,bone,channel,tick].join('/'))});
            }
        }
        return {r:track.bind(null,'rotation'),p:track.bind(null,'position'),s:track.bind(null,'scale')};
    }
    function finish() {
        const {size,image,rgb} = atlas(elements);
        const description = {identifier:'geometry.elder_bosses.'+id, texture_width:size,texture_height:size,
            visible_bounds_width:6,visible_bounds_height:5,visible_bounds_offset:[0,1,0]};
        const bones = [], groups = [];
        for (const {name,parent,origin,rotation:angles,cubes,uuid} of nodes.values()) {
            const b = {name,pivot:position(origin)};
            if (parent) b.parent = parent;
            if (angles.some(Boolean)) b.rotation = rotation(angles);
            if (cubes.length) b.cubes = cubes.map(exportCube);
            bones.push(b);
            groups.push({name,uuid,origin,rotation:angles,export:true,visibility:true,isOpen:!parent});
        }
        const texture = {name:id+'.png',id:'0',uuid:uuid('texture'),width:size,height:size,
            uv_width:size,uv_height:size,internal:true,saved:false,render_mode:'default',
            source:'data:image/png;base64,'+image.toString('base64')};
        const project = {meta:{format_version:'5.0',model_format:'geckolib_model',box_uv:false},name:id,
            model_identifier:'elder_bosses.'+id,resolution:{width:size,height:size},groups,
            elements:elements.map(({material,motif,...e})=>e),outliner:[nodes.get('root').tree],
            textures:[texture],animations:clips};
        return {image,rgb,project,geo:{format_version:'1.12.0','minecraft:geometry':[{description,bones}]},
            library:{format_version:'1.8.0',animations}};
    }
    return {id,bone,box,clip,finish};
}
module.exports = {rig,png};
