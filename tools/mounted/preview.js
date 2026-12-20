'use strict';

// Run after the pose export with node tools/mounted/preview.js. All transforms
// and UVs come from the game rig, including the neck, elbows and two grip sockets.
const fs = require('node:fs');
const path = require('node:path');
const { size, pixels, parts, faces, png } = require('./build');
const poses = require('../../build/putrescent-review/knight-poses.json');
const compare = process.argv.includes('--scale');
const shots = compare ? [
    ['IDLE', 0, -19, 3, 1], ['PLAYER', 0, 15, 3, 1], ['IDLE', 0, -19, 3, 2],
] : [
    // Move, tick, camera azimuth from +Z, elevation in degrees.
    ['IDLE', 0, -19, 6],
    ['SPIT', 23, -32, 9],
    ['GLIDE', 27, 30, 8],
];
const height = 620, margin = 38, ground = height - 66;
const samples = 2; // Supersample silhouette edges only. Keep nearest-neighbour UVs.
const rad = Math.PI / 180;
const clamp = x => Math.max(0, Math.min(1, x));
const channel = n => Math.max(0, Math.min(255, Math.round(n)));
const rgb = (r, g, b) => (channel(r) << 16) | (channel(g) << 8) | channel(b);

if (compare) {
    // Original player-shaped measuring figure, 32 model pixels mapped to 1.8 blocks.
    parts.FIGURE = [
        [0,28,0,8,8,8,0xb7a080], [0,28,3.8,8,3,1,0x312b37],
        [0,31,0,8.4,2,8.4,0xe2c597], [0,28,4.3,1,4,.6,0xdbb178],
        [0,18,0,8,12,4,0x834042], [0,22,0,8.3,3,4.4,0xd38248],
        [0,14,0,8.2,2,4.3,0x443337], [0,14,2.3,2,2,.5,0xeac282],
    ];
    for (const s of [-1,1]) parts.FIGURE.push(
        [s*6,18,0,4,11.75,4,0x644141], [s*6,22,0,4.25,4,4.25,0xbaa080],
        [s*6,16,0,4.1,1,4.1,0xc59053], [s*6,13.6,0,4.1,3,4.1,0x463237],
        [s*2,6,0,3.95,12,4,0x493f4d], [s*2,2.5,.3,4,5,4.6,0x382e35],
        [s*2,5,0,4.1,1,4.2,0x936745], [s*2,27.6,4.34,1,.8,.1,0xffdb8a]
    );
    poses.PLAYER = [{FIGURE: [2, .9,0,0,0, 0,.9,0,0, 0,0,.9,0, 0,0,0,1]}];
}

// Corner bits give the positive X, Y and Z ends of a cuboid. Each face is
// specified by its top-left, top-right and bottom-left corners in UV order.
const corners = {
    south: [6, 7, 4], north: [3, 2, 1], east: [7, 3, 5],
    west: [2, 6, 0], up: [2, 3, 6], down: [4, 5, 0],
};

function project([move, tick, azimuth, elevation, ratio]) {
    const ca = Math.cos(azimuth * rad), sa = Math.sin(azimuth * rad);
    const ce = Math.cos(elevation * rad), se = Math.sin(elevation * rad);
    const cubes = [];
    let left = Infinity, right = -Infinity, top = Infinity, bottom = -Infinity, floor = Infinity;
    for (const [name, [tone, ...m]] of Object.entries(poses[move][tick])) {
        const boxes = parts[name] ?? parts[name.slice(0, -1)];
        if (!boxes) throw new Error('Unknown part ' + name);
        for (const [x, y, z, w, h, d, ...uv] of boxes) {
            const vertices = [];
            for (let i = 0; i < 8; i++) {
                const a = x + (i & 1 ? w : -w) / 2;
                const b = y + (i & 2 ? h : -h) / 2;
                const c = z + (i & 4 ? d : -d) / 2;
                const X = m[0]*a + m[4]*b + m[8]*c + m[12];
                const Y = m[1]*a + m[5]*b + m[9]*c + m[13];
                const Z = m[2]*a + m[6]*b + m[10]*c + m[14];
                const forward = sa*X + ca*Z;
                const u = ca*X - sa*Z, v = se*forward - ce*Y;
                vertices.push({ x: u, y: v, z: ce*forward + se*Y, altitude: Y });
                left = Math.min(left, u);
                right = Math.max(right, u);
                top = Math.min(top, v);
                bottom = Math.max(bottom, v);
                floor = Math.min(floor, Y);
            }
            const index = uv.length === 2 ? 0 : 2*tone;
            cubes.push({ vertices, faces: faces(w,h,d), u: uv[index], v: uv[index+1], solid: uv.length === 1 ? uv[0] : null,
                emission: uv.length > 2 && tone !== 2 ? tone : -1 });
        }
    }
    const scale = compare ? ratio * 3.5 : (ground - margin) / (bottom - top);
    if (compare) {
        bottom = 0;
        console.log(move, 'height in blocks', (Math.max(...cubes.flatMap(c => c.vertices.map(v => v.altitude)))*scale/3.5/16).toFixed(2));
    }
    return { cubes, scale, left, bottom, floor, ce, width: Math.ceil((right - left)*scale + 2*margin) };
}

const panels = shots.map(project);
const width = panels.reduce((sum, p) => sum + p.width, 0);
const stride = width*samples, rows = height*samples;
const depth = new Float32Array(stride*rows).fill(-Infinity);
const surface = new Uint32Array(depth.length);
const shade = new Float32Array(width*height);
const cyan = new Float32Array(width*height);
const amber = new Float32Array(width*height);

// Orthographic projection maps a face to a parallelogram. Invert its two
// screen axes once per face for continuous texture and depth over the quad.
function raster(cube, name, [p, q, r]) {
    const a = cube.vertices[p], b = cube.vertices[q], c = cube.vertices[r];
    const ux = b.x-a.x, uy = b.y-a.y, uz = b.z-a.z;
    const vx = c.x-a.x, vy = c.y-a.y, vz = c.z-a.z;
    const det = ux*vy - uy*vx;
    if (det <= 1e-6) return;
    const nx = uy*vz - uz*vy, ny = uz*vx - ux*vz;
    const mag = Math.hypot(nx, ny, det);
    const key = Math.max(0, (-.56*nx - .74*ny + .43*det) / mag);
    const rim = Math.max(0, (.88*nx - .45*ny - .2*det) / mag);
    const emitted = cube.emission >= 0;
    const red = emitted ? 1 : .74 + .55*key + .30*rim;
    const green = emitted ? 1 : .76 + .52*key + .39*rim;
    const blue = emitted ? 1 : .9 + .42*key + .52*rim;
    const [u0,v0,u1,v1] = cube.faces[name];
    const minX = Math.floor(a.x + Math.min(0,ux) + Math.min(0,vx));
    const minY = Math.floor(a.y + Math.min(0,uy) + Math.min(0,vy));
    const maxX = Math.ceil(a.x + Math.max(0,ux) + Math.max(0,vx));
    const maxY = Math.ceil(a.y + Math.max(0,uy) + Math.max(0,vy));
    for (let y = minY; y < maxY; y++) for (let x = minX; x < maxX; x++) {
        const dx = x + .5 - a.x, dy = y + .5 - a.y;
        const u = (dx*vy - dy*vx) / det, v = (dy*ux - dx*uy) / det;
        if (u < 0 || u >= 1 || v < 0 || v >= 1) continue;
        const i = y*stride + x, z = a.z + u*uz + v*vz;
        if (z < depth[i]) continue;
        depth[i] = z;
        const tx = cube.u + (u0 < u1 ? u0 : u0-1) + Math.sign(u1-u0)*Math.floor(u*Math.abs(u1-u0));
        const ty = cube.v + (v0 < v1 ? v0 : v0-1) + Math.sign(v1-v0)*Math.floor(v*Math.abs(v1-v0));
        const col = cube.solid ?? pixels[ty*size + tx];
        const lit = rgb((col >>> 16)*red + rim*9, ((col >>> 8) & 255)*green + rim*10, (col & 255)*blue + rim*18);
        surface[i] = lit | ((cube.emission + 1) << 24);
    }
}

function spot(buffer, cx, cy, rx, ry, strength) {
    for (let y = Math.max(0, Math.floor(cy-ry)); y < Math.min(height, cy+ry); y++) {
        for (let x = Math.max(0, Math.floor(cx-rx)); x < Math.min(width, cx+rx); x++) {
            const d = ((x-cx)/rx)**2 + ((y-cy)/ry)**2;
            if (d < 1) buffer[y*width+x] += strength * (1-d)**3;
        }
    }
}

let origin = 0;
for (const panel of panels) {
    const { scale, bottom, floor, ce } = panel;
    spot(shade, origin+panel.width/2, ground-19, panel.width*.51, 70, .66);
    for (const cube of panel.cubes) {
        let cx = 0, cy = 0, clearance = Infinity;
        for (const v of cube.vertices) {
            v.x = samples*(origin + margin + (v.x-panel.left)*scale);
            v.y = samples*(ground + (v.y-bottom)*scale);
            v.z *= samples*scale;
            cx += v.x / samples / 8;
            cy += (v.y / samples + ce*(v.altitude-floor)*scale) / 8;
            clearance = Math.min(clearance, v.altitude-floor);
        }
        if (clearance < 4) spot(shade, cx, cy, 7*scale, 2.6*scale, .77/(1+clearance));
        for (const [name, indices] of Object.entries(corners)) raster(cube, name, indices);
    }
    origin += panel.width;
}

// Scatter light from visible lamp pixels only, never through the rider.
for (let y = 0; y < height; y += 3) for (let x = 0; x < width; x += 3) {
    const col = surface[(y*stride+x)*samples];
    if ((col >>> 24) && ((col >>> 8) & 255) > 136) {
        spot((col >>> 24) === 1 ? cyan : amber, x, y, 34, 34, .014);
    }
}

const image = new Uint32Array(width*height);
const offsets = [1, -1, stride, -stride, stride+1, stride-1, 1-stride, -1-stride].map(n => n*5*samples);
for (let y = 0; y < height; y++) for (let x = 0; x < width; x++) {
    const id = y*width+x, u = x/width, v = y/height;
    const halo = clamp(1 - .58*(u-.48)**2 - 2.02*(v-.53)**2);
    const mist = halo*halo + .045*Math.cos(u*22 + v*2.1);
    const floor = 1 - Math.exp(-12*Math.max(0, v-.68));
    const guide = compare && y <= ground && (ground - y) % 56 === 0 && x % 8 < 5 ? .10 : 0;
    const base = (mist*(1 - .73*floor) + .2*floor + guide) / (1 + shade[id]*3.5);
    let r = 0, g = 0, b = 0;
    for (let j = 0; j < samples; j++) for (let k = 0; k < samples; k++) {
        const i = (y*samples+j)*stride + x*samples+k;
        if (depth[i] === -Infinity) {
            r += 16 + 90*base;
            g += 18 + 88*base;
            b += 31 + 114*base;
            continue;
        }
        const col = surface[i];
        let exposure = 1;
        if (!(col >>> 24)) {
            for (const offset of offsets) {
                const gap = (depth[i+offset] - depth[i]) / samples;
                if (gap > 6 && gap < 95) exposure -= .042;
            }
        }
        r += (col >>> 16 & 255)*exposure;
        g += (col >>> 8 & 255)*exposure;
        b += (col & 255)*exposure;
    }
    const n = samples*samples;
    image[id] = rgb(r/n + 45*amber[id], g/n + 30*cyan[id] + 17*amber[id], b/n + 32*cyan[id]);
}
fs.writeFileSync(path.resolve(__dirname, '../../docs/art/', compare ? 'putrescent-scale.png' : 'putrescent-knight.png'), png(width, height, image));
