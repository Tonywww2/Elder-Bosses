'use strict';

// From the repository root: node tools/mounted/build.js
const fs = require('node:fs');
const path = require('node:path');
const zlib = require('node:zlib');
const paint = require('./pixels');
const entries = [], islands = new Map();

function box(part, material, x, y, z, w, h, d, motif = 'plain') {
    if (![w,h,d].every(n => Number.isInteger(n) && n > 0)) throw new Error(part);
    const colors = material === 'lamp' ? ['lamp', 'amber', 'off'] : [material];
    const patches = colors.map(color => {
        const key = [color, motif, w, h, d].join('/');
        if (!islands.has(key)) islands.set(key, {
            w, h, d, motif, color, width: 2 * (w + d) + 2, height: h + d + 2
        });
        return islands.get(key);
    });
    entries.push({part, geometry: [x,y,z,w,h,d], patches});
}

require('./rider')(box);
require('./mount')(box);
require('./cleaver')(box);
// Stagger is visible as four small glints around the shoulder line.
function strip(part,offset,width) {
    for (const s of [-1,1]) {
        box(part,'lamp',offset*s,7.25,6.4*s,width,1,1,'eye');
        box(part,'lamp',9.5*s,7.25,-offset,1,1,width,'eye');
    }
}
for (let i=0; i<4; i++) strip('FUSE'+i,3*i-4.5,2);
strip('BREAKER',0,11);
box('POOL','mud',0,.5,-9, 25,1,25,'ripple');
box('POOL','mud',1,2,-8, 20,3,21,'ripple');
box('POOL','silt',0,4,-8.5, 16,4,17,'ripple');
box('POOL','mud',0,9,-9, 12,12,14,'mane');
box('POOL','mud',-4,7,-15, 6,11,7,'mane');
box('POOL','silt',4,6,-11, 4,8,8,'mane');
for (let i=0;i<5;i++)
    box('POOL',i%2?'mud':'silt',i*4-7,.375,-21+Math.abs(i-2)*2, 5,1,7+(i%3)*2,'ripple');

// Threadlike roots joining the six irregular, rotating surges of mud.
box('BRIDGE','mud',0,-6,0, 7,12,7,'mane');
box('DRUM','mud',0,6,0, 14,12,14,'ripple');
for (const s of [-1,1]) {
    box('DRUM','silt',7*s,6,1, 4,13,8,'mane');
    box('DRUM','mud',1,6,8*s, 10,13,3,'ripple');
    box('CONDUITS','lamp',8.75*s,6,0, 1,5,1,'eye');
    box('CONDUITS','lamp',0,7,9.25*s, 1,3,1,'eye');
    for(const [part,mat] of [['RING','silt'],['BAND','mud']]){
        box(part,mat,0,0,7*s, 15,3,3,'ripple');
        box(part,mat,7*s,-1,1, 3,5,12,'mane');
        box(part,'mud',6*s,-3,6*s, 3,7,4,'mane');
        box(part,'silt',-3*s,-3,8*s, 2,5,2,'ripple');
    }
}
box('SPARK','lamp',0,0,0, 1,3,1,'eye');

// UVs in visual top-left to bottom-right order. The game renders Mojang
// cube UVs directly on a +Y up / +Z forward skeleton, without a root flip.
function faces(w,h,d) {
    const v = h+d;
    return {
        west: [d,v,0,d], north: [d+w,v,d,d], east: [2*d+w,v,d+w,d],
        south: [2*d+2*w,v,2*d+w,d], up: [d+w,d,d+2*w,0], down: [d,0,d+w,d]
    };
}

const sorted = [...islands.values()].sort((a,b) => b.height-a.height || b.width-a.width);
function pack(size) {
    let x = 0, y = 0, row = 0;
    for (const tile of sorted) {
        if (x+tile.width > size) {
            y += row;
            x = row = 0;
        }
        if (tile.width > size || y+tile.height > size) return false;
        tile.u = x+1;
        tile.v = y+1;
        row = Math.max(row, tile.height);
        x += tile.width;
    }
    return true;
}
const size = [128,256,512].find(pack);
if (!size) throw new Error('Foundry atlas overflow');
const pixels = new Uint32Array(size*size).fill(0x231e24);
for (const {w,h,d,motif,color,u,v} of sorted) {
    for (const [name,[x0,y0,x1,y1]] of Object.entries(faces(w,h,d))) {
        const width = Math.abs(x1-x0), height = Math.abs(y1-y0);
        const seed = (w*737 + h*379 + d*41 + name.charCodeAt(0)*11) >>> 0;
        const image = paint(color, motif, name, width, height, seed);
        if (image.length !== width*height) throw new Error('Invalid ' + name + ' tile');
        for (let y=0; y<height; y++) for (let x=0; x<width; x++) {
            const col = u + (x0<x1 ? x0+x : x0-1-x);
            const row = v + (y0<y1 ? y0+y : y0-1-y);
            pixels[row*size+col] = image[y*width+x];
        }
    }
}
const parts = {};
for (const {part,geometry,patches} of entries) {
    (parts[part] ??= []).push([...geometry,...patches.flatMap(p=>[p.u,p.v])]);
}

function png(width,height,rgb) {
    function int(n) {
        const b = Buffer.alloc(4);
        b.writeUInt32BE(n);
        return b;
    }
    function chunk(tag,data) {
        const bytes = Buffer.concat([Buffer.from(tag),data]);
        return Buffer.concat([int(data.length),bytes,int(zlib.crc32(bytes))]);
    }
    const stride = width*3+1;
    const data = Buffer.alloc(height*stride);
    for (let y=0; y<height; y++) for (let x=0; x<width; x++) {
        data.writeUIntBE(rgb[y*width+x] & 0xffffff, y*stride+x*3+1,3);
    }
    return Buffer.concat([
        Buffer.from('89504e470d0a1a0a','hex'),
        chunk('IHDR',Buffer.concat([int(width),int(height),Buffer.from([8,2,0,0,0])])),
        chunk('IDAT',zlib.deflateSync(data,{level:9})),chunk('IEND',Buffer.alloc(0))
    ]);
}

module.exports = {size, pixels, parts, faces, png};
if (require.main === module) {
    const assets = path.resolve(__dirname,'../../src/main/resources/assets/elder_bosses');
    const geo = path.join(assets,'boss/mounted_trial');
    fs.mkdirSync(geo,{recursive:true});
    fs.mkdirSync(path.join(assets,'textures/entity'),{recursive:true});
    fs.writeFileSync(path.join(assets,'textures/entity/mounted_trial.png'), png(size,size,pixels));
    fs.writeFileSync(path.join(geo,'parts.json'), JSON.stringify({size,parts})+'\n');
    console.log({size, islands: sorted.length, parts: Object.keys(parts).length, cubes: entries.length});
}
