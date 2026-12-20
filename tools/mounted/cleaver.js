'use strict';

// XY silhouette, opening towards +X. The two hand sockets stay at (0, ±18, 0).
module.exports = function cleaver(box) {
    function piece(material, x, y, w, h, depth, motif = 'plain') {
        box('CLEAVER', material, x, y, 0, w, h, depth, motif);
    }

    // Cross sections from the back of the crescent to each horn. Distances
    // run outwards from X=0. The narrower lip catches light on both faces.
    // [end Y, inner X, start of lip, outer X]
    const arc = [
        [ 5, 20, 24, 25],
        [ 9, 19, 23, 24],
        [12, 17, 22, 23],
        [14, 16, 21, 22],
        [16, 14, 19, 21],
        [17, 13, 18, 19],
        [18, 12, 17, 18],
        [20, 10, 15, 17],
        [21,  9, 13, 15],
        [22,  8, 11, 13],
        [23,  7,  9, 11],
        [24,  5,  5,  9],
        [25,  4,  4,  6]
    ];
    for (let i = 0; i < arc.length; i++) {
        const [end, inner, lip, edge] = arc[i];
        const start = i ? arc[i-1][0] : -end;
        for (const side of i ? [-1, 1] : [1]) {
            const y = side * (start + end) / 2;
            if (lip > inner) piece('mud', -(inner+lip)/2, y, lip-inner, end-start, 2, 'ripple');
            piece('slate', -(lip+edge)/2, y, edge-lip, end-start, 1);
        }
    }

    // Three double-sided faces. The crowns step back from the cheekbones,
    // and the narrow jaws follow the curve towards the middle of the bow.
    function skull(x, y) {
        piece('ivory', x, y, 5, 5, 4, 'skull');
        piece('bone', x - 0.5, y + 3, 3, 1, 3, 'bone');
        piece('bone', x + 0.5, y - 3, 3, 1, 3, 'crack');
    }
    skull(-15.5, 0);
    piece('silt', -18.5, 0, 3, 4, 3, 'crack');

    for (const side of [-1, 1]) {
        skull(-14.5, side * 7);
        piece('silt', -17.5, side * 6, 3, 2, 3, 'crack');
        piece('bone', -17.5, side * 8.5, 3, 1, 2, 'bone');

        // A staggered chain of vertebrae with open slots between the ribs.
        for (let i = 0; i < 4; i++) {
            const x = -12 + 2*i;
            const y = 11.5 + 2*i;
            const width = i === 3 ? 2 : 4;
            piece('bone', x - 2 + width/2, side * y, width, 2, 3, 'bone');
            const span = i ? 4 : 3;
            piece(i % 2 ? 'silt' : 'bone', x - 2 - span/2, side * (i === 3 ? y : y-0.5),
                  span, 1, 2, 'crack');
            if (i % 2 === 0) piece('ivory', x + 2.5, side * (y-0.5), 1, 1, 2, 'bone');
        }
        piece('silt', -8, side * 19.5, 2, 2, 1, 'crack');

        // The pale worn ends extend just beyond the hand wraps.
        piece('bone', 0, side * 18, 8, 2, 2, 'bone');
        piece('bone', -5, side * 18, 2, 4, 4, 'crack');
        piece('silt', 2.5, side * 18, 1, 3, 3, 'ripple');
        piece('bone', 4.5, side * 18, 1, 3, 3, 'bone');
        piece('ivory', 5.5, side * 18, 1, 2, 2, 'bone');
    }
};
