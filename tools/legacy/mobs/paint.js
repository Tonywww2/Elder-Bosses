'use strict';

// Discrete swatches from the bottom of a recess to the brightest exposed edge.
// The warm pots, blue aprons and red clay tiles belong to the market. Brass,
// green cloth and pale cut wood recur on the tree's tools and sentries.
const palettes = {
    ink:   '0d0a10 130f14 1a151a 201a1e 292225 332932 42303a',
    soot:  '15131b 211d25 2e2831 3b343c 4b4247 665859 847069',
    hide:  '23181e 342327 442f2c 573d32 70503e 8d6648 b28a62',
    oak:   '331e1b 4f2c22 714228 915735 ae7548 ca915d ecc17c',
    rope:  '4e332b 795643 9b7754 bb976e d4b78b ecd5a2 ffe6bf',
    ash:   '514039 816451 a88e73 ceaf8a e1c59f efdbb6 fff0cf',
    linen: '695041 9d7e62 c6aa88 e6caa5 f2dbb8 f8ebcf fff9e6',
    chalk: '65564c 947d68 bba98f dac9ad f2e3c6 fff4dc fffef7',
    tile:  '4c2527 783231 99402e bb5936 d37543 e69352 f3b573',
    wine:  '33151f 542124 742d26 943f2c b15439 cd6843 e88b52',
    dye:   '1f1b32 322e4b 434260 535879 687198 8792b3 a0b1d5',
    blue:  '12141f 1b252e 22373d 2b4950 376169 50828a 80a7a3',
    crow:  '0c101d 181b2d 23293f 333853 434d69 5e718a 8ba9b8',
    teal:  '162023 203438 2e4c4a 3b615b 517d71 70a089 a6c29b',
    reed:  '1f2119 30361f 454e29 576437 728141 889851 aebe73',
    fern:  '2d331e 43511d 586c21 748e26 95ac34 b2cd4d d3e478',
    rust:  '3d271f 6c3c25 92512a b57637 d79a4b eaba68 fdd490',
    brass: '57351e 815028 ac6a2d d3913f edac48 f6cb70 ffe398',
    steel: '2a232a 41373d 5e5152 786f6c 958983 b5a7a0 e5d3bd',
    iron:  '302932 4f4750 655e66 80777c 9b9294 b7b0ae e3d6c6',
    blade: '44383c 6d5d57 8c7a71 b8aa9e d6c6b8 ecdcc8 fff2df',
    ember: '873423 c55325 eb7322 ff9827 ffb933 ffda59 fff0af',
    frost: '233246 435773 6089a7 87bcd7 ade5e9 d9ffff efffff',
    wind:  '16363b 23605c 429e8f 70c9a2 a1e9b1 dbffce f6ffe2',
    rot:   '511424 881625 b32328 d3332c f15838 ff8144 ffb15e',
    gilt:  '3b2623 634125 916232 b18a48 cfa967 e9cd88 ffe6a9',
    mail:  '191921 252630 3b3a42 52505a 756e6b 968d80 c8bba3',
    bone:  '46322e 705042 94816a b39d85 d8c1a4 efddb8 fff3d9',
    bark:  '301c1a 4b2f23 65462e 815d3a 977a4c b29c69 d2bc8a',
    pale:  '483635 6e5145 a07b5f c09e7d d5bd99 e8d7b3 fbedcb',
    veil:  '201723 3d1c28 532332 732937 964233 b55338 d96c40',
    oath:  '17312e 25473f 386151 467669 669582 8bb6a2 c4d8b2',
    bluegrey: '242939 33435b 495774 657691 7f9cae a3c6cd d7ebe0'
};
for (const key in palettes) palettes[key] = palettes[key].split(' ').map(s=>parseInt(s,16));
function colour(key,tone) {
    if (!palettes[key]) throw Error('Unknown pigment '+key);
    return palettes[key][Math.max(0,Math.min(6,tone))];
}

// Crops of hand-pixelled material. Marks stay attached to each face.
// Cloth folds run down the body, grain runs along the longest axis.
const chip = [
    '...++.....---...', '..++.....--...++', '......-......++.',
    '.--..--...++....', '----.....++++...', '..--..+.....--..',
    '.....++..--..--.', '.++.....---....+', '++++......--..++',
    '..++..--........', '.....---..++....', '..+........++++.',
];
const grain = [
    '...++++....----.', '..++.....-----..', '.....----.......',
    '----..--..++++..', '..---.....++....', '......---....++.',
    '++..........+++.', '....+++...--....',
];
const folds = [
    '.++..--..+....-.', '++...--..++...-.', '.+...-...++..--.',
    '....--....+...-.', '....-..+......--', '.+..-..++.....--',
    '.++.-...+..-...-', '..+---....--....', '..+..-....--..+.',
    '.....--..+....++', '....--...++....+', '.+...-..++....-.',
];
const verdigris = [
    '....ggg.....', '.g..gG.....g', 'gg..g....ggg', '.gG...g.ggG.',
    '.ggg..gg....', '...g.gG...g.', '..g........g', 'ggg...gg..gg',
];

// Centred, unscaled pixel stamps. Dots keep the substrate visible.
// Digits are palette indices of the current box.
const stamps = {
    ferryMask: ['5..rr..5','...rr...','...4....','.XX..XX.','.XX..XX.','.22..22.','rr....rr','rR....Rr'],
    porter:    ['RRRRRRRRR','.RRRRRRR.','a.RRRRR.a','.a.RRR.a.','..a.R.a..','...aaa...','....A....'],
    hood:      ['AAAAAAAA','AXXXXXXa','AXXXXXXa','AXLXXLXa','AXXXXXXa','AXXXXXXa','AXXXXXXa','aXXXXXXa'],
    snipper:   ['2221112','1XXXXX1','1XXXXX1','1XLXLX1','1XXXXX1','1XXXXX1','1221121'],
    guardMask: ['4.54...','..4..4.','.X..X..','.X..X..','.X..X..','.1..1..','g.2g.g.','GGg2.Gg'],
    captain:   ['5....54','4.333.4','.X2.2X.','.X2.2X.','.X2.2X.','412.214','..3..2.','rR...Rr'],
    slit:      ['.54.....','.....4..','...322..','XXXXXXX1','22333333','..2..4..','.R.....R','...22...'],
    apron:     ['22..4.2','....4..','..222..','..444..','...4.2.','2..4...','aa.4.aa','aaaaaaa'],
    scale:     ['..A..','.A2A.','A2A2A','.A2A.','..A..'],
    glint:     ['2.A.2','..A..','AALAA','..A..','2.A.2'],
    ladder:    ['a...a','a.a.a','aa.aa','a...a','aaaaa','a...a','aa.aa','a.a.a','a...a'],
    fern:      ['..5..','.454.','4.5.4','.454.','..5..','..4..'],
    lightning: ['...L.','..LL.','.LL..','LLLLL','..LL.','.LL..','.L...'],
    seed:      ['4.55.4','......','..44..','g...g.','gg.ggG','GGggGG'],
    shell:     ['..2222..','.224422.','22433422','24322342','24322342','22433422','.224422.','..2222..'],
    ring:      ['..222..','.244422','24.2242','242.242','2422242','224442.','.2222..'],
    fissure:   ['...12..','...X...','..XX1.1','.1X.XX.','XX..1X.','1...X..','...X1..'],
    eyes:      ['.L..L.'],
    blind:     ['XXXXXXX','.LXXXL.'],
    feather:   ['..2..','.424.','4.2.4','.424.','..2..','.424.','..2..'],
    leaf:      ['..4..','2.4.2','.242.','..4..','2.4.2','.242.','..4..','..4..'],
    wing:      ['...22..','..2..2.','.2.aa.2','2.aLLA2','.2.aa.2','..2..2.','...22..'],
    tower:     ['..Gg..Gg.','..gGGGg..','.G.....g.','G..Ggg..g','g.G..G..g','g..ggg..G','.g....gG.','..Gggg...','....G....'],
    bough:     ['...H...','g..H..g','.g.H.g.','..gHg..','g..G..g','.ggGgg.','...g...','..GGg..','.g...g.'],
    braid:     ['g...g','.G.G.','..H..','.G.G.','g...g','.g.g.','..G..','.H.G.','g...g'],
    spear:     ['..H..','.gGg.','g.G.g','..G..','g.G.g','.GGG.','..G..','.g.g.','g...g'],
    quill:     ['....4..','..44...','.42.g.4','...g.4.','.4g24..','.g24...','g24....'],
    jag:       ['....H.','...Gg.','..Gg..','.Gg...','GGGGGG','...Gg.','..Gg..','.Gg...','.g....'],
    drops:     ['G...G','.gGg.','..G..','G...G','g.G.g','.ggg.','..g..','gg.gg','G...G'],
    aurora:    ['..545..','...4...','5..4..5','.44.44.','..454..','.4.4.4.','4..4..4','...5...'],
    trefoil:   ['..G..','.GgG.','G.g.G','.gGg.','..g..'],
    lamps:     ['ggggggg','..G.G..','..g.g..','..G.G..','..g.g..','ggg.ggg'],
    ward:      ['.g.g.g.','.GgGgG.','..ggg..','X.1.1.X','XXXXXXX','g11g11g','g..g..g','2..g..2'],
    ash_mask:  ['...G...','.ggGgg.','XXXGXXX','.XXGXX.','2..g..2','.g.g.g.','..ggg..','...g...'],
    hollow:    ['.22g22.','2XXGXX2','XXg.gXX','1Xg.gX1','..g.g..','.2g.g2.','.g...g.'],
    blizzard:  ['.4.5.4.','.44444.','..3X3..','XXXXXXX','XX1g1XX','.1.g.1.','g..g..g','...g...'],
    sickle:    ['AA..A...','.A.A....','..A...AA','..A..A..','.AA.A...','A..A....'],
};
const accents = {
    X:['ink',0],L:['ember',5],A:['brass',4],a:['brass',3],
    R:['wine',3],r:['tile',3],g:['gilt',3],G:['gilt',4],H:['gilt',6]
};
module.exports = function paint({material,motif,face,width:w,height:h}) {
    const metal = ['rust','brass','steel','iron','blade','teal','frost','wind','mail','gilt'].includes(material);
    const timber = ['oak','rope','ash','bark','bone'].includes(material);
    const cloth = ['soot','blue','wine','dye','reed','crow','oath','veil','bluegrey'].includes(material);
    const pattern = timber ? grain : cloth ? folds : chip;
    const offset = w*13+h*7+face.charCodeAt(0);
    const top = face==='up', bottom = face==='down', front = face==='north';
    const horizontal = top||bottom;
    const crown = ['shell','ring','fissure','leaf','wing','sickle','quill'].includes(motif);
    const double = ['bough','tower','braid','jag','spear','aurora','drops','trefoil','lamps'].includes(motif);
    const stamp = top && crown || front && !crown || face==='south' && double ? stamps[motif] : null;
    const dx = stamp && Math.floor((w-stamp[0].length)/2);
    const dy = stamp && Math.floor((h-stamp.length)/2);
    function texel(x,y) {
        const along = Math.max(w,h), across = Math.min(w,h);
        const [u,v] = w>h ? [x,y] : [y,x];
        const [s,t] = timber ? [u,v] : [x,y];
        const mark = pattern[(t+offset)%pattern.length][(s+offset*3)%16];
        const d = mark==='+' ? 1 : mark==='-' ? -1 : 0;
        const light = top ? 1 : bottom ? -1 : face==='west' && d<=0 ? -1 : 0;
        let tone = 3+light+d;
        if (h>=4 && y>=h-1 && d<=0 && !horizontal) tone--;
        if (metal && !bottom && y===0 && d>=0) tone++;
        if (timber && across>=3 && v===0 && d>=0) tone++;
        const glyph = stamp?.[y-dy]?.[x-dx];
        if (glyph && glyph!=='.') {
            if (['guardMask','seed'].includes(motif) && (glyph==='g'||glyph==='G'))
                return colour('reed',glyph==='g'?3:1);
            if (accents[glyph]) return colour(...accents[glyph]);
            return colour(material,Number(glyph));
        }
        switch (motif) {
            case 'rivets':
                if (!horizontal && y===h-1) return colour('gilt',2+d);
                if (!horizontal && h>2 && y===1 && x%4===1) return colour('gilt',5);
                break;
            case 'cord':
                tone = 3+light+[1,0,-1,0][(u+v)%4];
                break;
            case 'horn':
                tone = 2+light+(u>along*.48 ? 1:0)+(v===0?1:0)+(u%4===0 ? -1:0);
                break;
            case 'mould':
                if (y>=h-1 || y===h-2 && (x%5<2 || d>0)) return colour('rot',d+2);
                if (y===h-3 && x%5===0) return colour('wine',1);
                break;
            case 'plates':
                if (!horizontal && y%3===2) tone=1;
                else if (x%4===1 && !horizontal) tone+=1;
                break;
            case 'measure':
                if (v===0 && u%3===0 || v===1 && u%6===0) return colour('oak',2);
                break;
            case 'hem':
                if (!horizontal && y===h-1) return colour('brass',3+d);
                break;
            case 'pot':
                if (!horizontal && (y===2 && x%4<2 || y===3 && x%4>=2)) return colour('brass',3+d);
                break;
            case 'verdigris': {
                const fleck = verdigris[(y+offset)%8][(x+offset)%12];
                if (fleck!=='.') return colour('teal',fleck==='G'?2:4);
                break;
            }
            case 'chisel':
                if (across>=2) tone = v===0 ? 6 : v===1 ? 4+d : 2+d;
                break;
            case 'chain':
                tone = u%3===1 ? 1 : (v===(u%2) ? 5 : 3);
                break;
            case 'tip':
                tone = u===0 || u===along-1 ? 2 : v===0 ? 5 : 4;
                break;
        }
        return colour(material,tone);
    }
    return Array.from({length:w*h},(_,i)=>texel(i%w,Math.floor(i/w)));
};
