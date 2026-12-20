'use strict';

// Four blocks at 16 px/block. Run with node tools/mounted/mire.js.
const fs = require('node:fs');
const path = require('node:path');
const { png } = require('./build');

const size = 64;
const palette = [
    0x201f34, 0x232238, 0x29293f, 0x30304a, 0x383952, 0x423f5b,
    0x474e6d, 0x535f80, 0x6c668f, 0x697697,
];
const tile = new Uint32Array(size*size);
const tau = Math.PI*2 / size;
const wrap = n => n - size*Math.round(n/size);

// Bend the strata around the nearest periodic copy of each pool. The twist
// falls off to zero before the opposite edge of its neighbourhood.
const pools = [
    // x, y, horizontal and vertical radii, twist
    [13, 12, 16, 14, -3.1],
    [37, 21, 14, 12, 2.4],
    [58, 7, 12, 17, 2.2],
    [52, 40, 21, 16, -3.6],
    [25, 51, 16, 15, 2.9],
    [ 2, 36, 12, 12, 1.9],
    [37, 60, 11, 10, -1.8],
];

function tone(x, y) {
    const { sin, cos } = Math;
    for (const [cx, cy, rx, ry, bend] of pools) {
        const u = wrap(x-cx)/rx, v = wrap(y-cy)/ry;
        const falloff = 1 - u*u - v*v;
        if (falloff <= 0) continue;
        const a = bend * falloff*falloff;
        x += rx * (u*cos(a) - v*sin(a) - u);
        y += ry * (u*sin(a) + v*cos(a) - v);
    }
    const u = x*tau + .18*sin(2*y*tau + .7) + .05*cos((4*x+3*y)*tau);
    const v = y*tau + .20*cos((2*x-y)*tau) + .06*sin((3*x+4*y)*tau);
    const bed = .52*sin(2*u+v) - .31*cos(3*v-u) + .29*cos(4*u+2*v-1);
    const current = .81*cos(u+6*v+1.1*sin(2*u+v)) + .53*sin(5*u-3*v+.2);
    const curl = .45*sin(3*u+11*v+.5) - .28*cos(8*u-9*v);
    return Math.min(5, Math.max(0, Math.round(2.55 + bed + current + curl)));
}

for (let y=0; y<size; y++) {
    for (let x=0; x<size; x++) tile[y*size+x] = palette[tone(x,y)];
}

// Broken reflections follow the ridges, leaving long stretches of dark mud.
// Each character represents a single texel. Edge strokes continue on the
// opposite side to give a continuous tile.
function stroke(x, y, ...rows) {
    rows.forEach((row, j) => {
        for (let i=0; i<row.length; i++) {
            if (row[i] !== '.') tile[((y+j)%size)*size + ((x+i)%size)] = palette[Number(row[i])];
        }
    });
}

stroke(61, 2, '...465.', '.56874.', '54..3..');
stroke(8, 5, '34554..', '..3454.');
stroke(16, 5, '.54', '.76', '..54');
stroke(17, 10, '..45', '..75', '.685', '46');
stroke(3, 15, '4..', '64.', '.64', '.5');
stroke(7, 18, '43..', '.554', '..34');
stroke(27, 1, '..46', '.596', '.675', '.5');
stroke(40, 4, '...4..', '.45674', '...345');
stroke(30, 11, '...5664', '.4785..', '45.....');
stroke(54, 11, '...46.', '...65.', '..565.', '45....');
stroke(57, 16, '.34.', '3442');
stroke(38, 16, '4665', '.33.');
stroke(24, 21, '.565..', '..475.', '...694', '....65');
stroke(40, 23, '...6', '..46', '.575', '65..');
stroke(53, 22, '....56', '.5786.', '.54...');
stroke(62, 29, '54.', '.65');
stroke(20, 28, '455', '66.');
stroke(32, 29, '..45676', '565....');
stroke(12, 35, '....45', '..465.', '.5874.', '.65...');
stroke(21, 38, '.565.', '486..', '54...');
stroke(49, 32, '.434', '5665');
stroke(35, 36, '....6', '...57', '..594', '..65.');
stroke(0, 37, '65', '75', '.4');
stroke(48, 38, '345566', '....46');
stroke(45, 43, '.45..', '.67..', '..85.', '..465');
stroke(59, 43, '..44', '.574', '464.');
stroke(30, 46, '.54', '43.');
stroke(6, 53, '.54...', '..5795', '.....6');
stroke(18, 48, '.54', '46.', '4..');
stroke(21, 56, '..4574', '4765..');
stroke(41, 49, '54.', '.65', '.56');
stroke(47, 55, '65....', '.56975', '....34');
stroke(35, 55, '.5', '.7', '56');
stroke(59, 59, '..445', '.56..');
stroke(11, 61, '...56.', '....85', '.566..');
stroke(0, 60, '554.', '..64');
stroke(36, 61, '...465', '.556..');

// Soft-edged hollows between currents hold the darker settled sediment.
stroke(8, 9, '...34', '.211.', '.10..', '.23..');
stroke(20, 1, '.332..', '...110', '....01');
stroke(41, 8, '...4', '.211', '21..');
stroke(55, 4, '.10', '.11', '23.');
stroke(15, 19, '.21...', '.0112.', '..1034');
stroke(32, 22, '...42', '..221', '.011.', '.20..');
stroke(51, 17, '......4', '2211112', '.10002.');
stroke(9, 25, '.01..', '..132', '...34');
stroke(10, 32, '....21', '..1201', '.301..');
stroke(29, 34, '01...', '.1021', '...32');
stroke(49, 34, '212.', '..10', '...1');
stroke(57, 38, '.11', '.01', '..0');
stroke(2, 46, '.32..', '.2011', '...11');
stroke(12, 43, '....4', '.2101', '..211');
stroke(24, 46, '..01', '.11.', '.21.');
stroke(40, 51, '.011..', '..1021');
stroke(55, 54, '...233', '..211.', '.001..');
stroke(18, 60, '111.', '.201', '..11');
stroke(43, 60, '.210.', '...11', '...32');

const output = path.resolve(__dirname, '../../src/main/resources/assets/elder_bosses/textures/entity/mounted_mire.png');
fs.writeFileSync(output, png(size, size, tile));
