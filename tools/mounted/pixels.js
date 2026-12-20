'use strict';

// The old bone and the silk are both shadowed towards the colour of the mud.
// Only exposed fractures, water beads and ghost lights reach the top swatches.
const palette = {
    mud:    [0x0d0f19, 0x121420, 0x171a27, 0x1d1f32, 0x22253c, 0x2a2e49, 0x343957, 0x464a6b, 0x525768],
    silt:   [0x101423, 0x191e2d, 0x212638, 0x272c46, 0x303652, 0x3b4361, 0x4a5273, 0x5d658e, 0x7984aa],
    bone:   [0x383443, 0x474758, 0x63616b, 0x807b80, 0x9e9894, 0xb3afa9, 0xcfcbbf, 0xe1ddd3, 0xf1eee2],
    ivory:  [0x4b4553, 0x5d5d6b, 0x797982, 0x96939b, 0xb3b1b1, 0xcac9c7, 0xdfded9, 0xf0efeb, 0xf8f7f2],
    slate:  [0x101220, 0x191b2c, 0x222538, 0x2c3042, 0x383a4c, 0x454959, 0x555d6b, 0x6a717f, 0x818993],
    jade:   [0x14202d, 0x1a303a, 0x24444c, 0x315c60, 0x41736e, 0x588b7e, 0x73a795, 0x95c2ab, 0xbedcc1],
    violet: [0x171426, 0x231c35, 0x302741, 0x40334f, 0x514063, 0x675179, 0x80688d, 0x998199, 0xb6a0b1],
    lamp:   [0x182536, 0x243c53, 0x355b78, 0x477a9c, 0x5e93be, 0x77add9, 0x94ccec, 0xbfdef5, 0xe2f8ff],
    amber:  [0x211f38, 0x303257, 0x444875, 0x595f91, 0x737dab, 0x8f99c8, 0xabb5df, 0xc9d1ed, 0xe1e6ff],
    off:    [0x090a12, 0x0c0e1a, 0x111423, 0x16192b, 0x1c2036, 0x232840, 0x2f354e, 0x3c455b, 0x50596e],
};

// Hand-drawn clusters, cropped per face. No noise at individual texels.
// '-' and 'o' are recesses, '+' catches light, '*' is a narrow wet crest.
const pools = [
    '....++.......--.',
    '...++.....----..',
    '.....--..-oo-...',
    '....-oo-.......+',
    '..+..--...++....',
    '.+*+.....+**+...',
    '...++...+.....--',
    '...........----.',
    '.....+++..-o-...',
    '---....++......-',
    '-oo--.......++..',
    '..--...--..+....',
    '......--....+...',
    '...++.....--....',
    '..+*+....--...++',
    '...+..........+.',
];

const current = [
    '...+++.......---',
    '..+........--...',
    '.+**+++..---....',
    '.....++.........',
    '---....++...+++.',
    '.---.....++**+..',
    '...-oo--.....+..',
    '.....----.....--',
    '..+++..........-',
    '++.......+**....',
    '....---....+++..',
    '...-oo--......++',
    '.....----.......',
    '..++......-.....',
    '.++...++.....--.',
    '.....+**++..--..',
];

const worn = [
    '...++......--...',
    '..++.....--...++',
    '.....--..-...++.',
    '...--o..........',
    '.+.-......+++...',
    '.+....++++....--',
    '.....+......---.',
    '..--..........-.',
    '---...++...+....',
    '....+++..-...+++',
    '..-....--o-...+.',
    '.--...---....+..',
    '....+.--........',
    '...++......+...-',
    '.+++..--..++..--',
    '.....--...+.....',
];

// Along the longest axis of a bone or strand, the ridges stay together for
// several pixels, occasionally breaking into split tips or a dark marrow pit.
const grain = [
    '..++...--....+++',
    '.++..---...+....',
    '...--o-...++..--',
    '....--...+.....-',
    '.++...+......+++',
    '..++.+++..--....',
    '...+....---..+..',
    '--...--o-...++.-',
];

const locks = [
    '--..---...--...-',
    '..++...+++...+..',
    '.+++..++...+..++',
    '...--...--....--',
    '---o--..-o--.---',
    '.--...++.....--.',
    '++..+++...++...+',
    '...--..+++...++.',
];

// The ferryman's mark is a reed split above a curved keel.
const marks = [
    ['+.+', '.@.', '.+.'],
    ['+..+', '.++.', '.@@.', '.++.'],
    ['..+..', '.+.+.', '+...+', '.+@+.', '..+..'],
    ['..++..', '.+..+.', '+....+', '+.@@.+', '.++++.', '..++..'],
    ['...+...', '..+.+..', '.+...+.', '...@...', '.+.+.+.', '..+++..', '...+...'],
    ['...++...', '..+..+..', '.+....+.', '...@@...', '.+.++.+.', '..++++..', '...++...', '...++...'],
    ['....+....', '...+.+...', '..+...+..', '....@....', '.+..+..+.', '.+..+..+.', '..+++++..', '....+....', '....+....'],
];
const skulls = [
    ['.++.', '#..#', 'o..o', '.oo.'],
    ['.+++.', '.#.#.', 'oo.oo', '.+#+.', '..o..'],
];
const levels = { '.': 0, '-': -1, o: -2, '+': 1, '*': 2 };

function swatch(material, value) {
    return palette[material][Math.max(0, Math.min(8, value))];
}

// A narrow fracture with one short branch and a broken sunlit lip.
function fracture(along, across, length, width, seed) {
    if (width < 2 || length < 4) return 0;
    const x = seed & 1 ? along : length - 1 - along;
    const y = seed & 2 ? across : width - 1 - across;
    if (x >= length * .72) return 0;
    const start = Math.floor(width * (.19 + ((seed >>> 5) % 3) * .1));
    const fault = start + Math.floor((x+1)/2) - (x >= 4 ? 1 : 0) - (x >= 5 ? 1 : 0);
    if (y === fault) return -3;
    if (width >= 5 && x > 3 && x < 8 && y === start + 4 - x) return -2;
    if (width > 3 && y === fault+1 && (x === 1 || x === 2 || x === 5)) return 2;
    return 0;
}

module.exports = function paint(material, motif, face, w, h, seed) {
    const glass = material === 'lamp' || material === 'amber' || material === 'off';
    const pale = material === 'bone' || material === 'ivory';
    const wet = material === 'mud' || material === 'silt';
    const surface = motif === 'mane' ? locks : motif === 'bone' ? grain :
        motif === 'ripple' ? current : wet ? pools : worn;
    const longitudinal = surface === locks || surface === grain;
    const salt = Math.imul(seed ^ (seed >>> 13), 0x9e3779b1);
    const length = Math.max(w, h), width = Math.min(w, h);
    const size = Math.min(w, h, motif === 'skull' ? 5 : 9);
    const stamp = motif === 'rune' ? marks[size-3] : motif === 'skull' ? skulls[size-4] : undefined;
    const dx = Math.floor((w-size)/2), dy = Math.floor((h-size)/2);
    const light = face === 'up' ? 1 : face === 'down' ? -1 : 0;
    const lit = value => swatch(material, material === 'off' ? Math.floor(value/2) : value);

    function texel(x, y) {
        const u = w >= h ? x : y, v = w >= h ? y : x;
        const s = longitudinal ? u : x, t = longitudinal ? v : y;
        const row = surface[(t + (salt >>> 11)) % surface.length];
        const mark = row[((salt & 1 ? -s : s) + (salt >>> 24)) & 15];
        const relief = levels[mark];
        const glyph = stamp?.[y-dy]?.[x-dx];
        if (glass) {
            if (stamp) return lit(glyph === '@' ? 8 : glyph === '+' ? 6 : 2 + relief);
            // Concentrate the cold glow in a small core, even for a 1px eye.
            const tip = length >= 3 && (u === 0 || u === length-1);
            const center = Math.abs(2*u+1-length) <= 1 && Math.abs(2*v+1-width) <= 1;
            const edge = width >= 3 && (v === 0 || v === width-1);
            if (motif === 'eye') {
                if (length <= 2) return lit(face === 'south' ? 6 : 5);
                return lit(center ? 7 : edge ? 2 : tip ? 4 : 6);
            }
            return lit((center ? 6 : edge ? 3 : 5) + relief);
        }
        if (glyph && motif === 'skull') {
            if (glyph === '#') return palette.mud[1];
            if (glyph === 'o') return palette.slate[4];
            return swatch(material, (glyph === '+' ? 5 : 3 + Math.max(0, relief)) + light);
        }
        if (glyph === '@' || glyph === '+') {
            const inlay = pale || material === 'slate' ? 'jade' : 'ivory';
            return swatch(inlay, (glyph === '@' ? 6 : 4) + light);
        }

        let value = 4 + relief + light;
        // Shade the lower planes in patches. Independent cuboids can touch
        // without carrying a drawn outline across the silhouette.
        if (h >= 4 && y >= h*.72 && relief <= 0) value--;
        if (h >= 3 && y === 0 && relief > 0) value++;
        if (face === 'west' && relief <= 0) value--;
        if (longitudinal && width >= 3) {
            if (v === 0 && relief >= 0) value++;
            if (v === width-1 && relief <= 0) value--;
        }
        if (surface === grain && pale && length >= 5 && (u === 0 || u === length-1)) {
            value -= relief > 0 ? 0 : 1;
        }
        if (surface === locks && h > w && y >= h*.78) value--;
        if (wet && mark === '*') value = face === 'down' ? 5 : material === 'mud' ? 8 : 7;
        if (motif === 'crack') value += fracture(u, v, length, width, salt);
        return swatch(material, value);
    }

    const pixels = [];
    for (let y = 0; y < h; y++) {
        for (let x = 0; x < w; x++) pixels.push(texel(x, y));
    }
    return pixels;
};
