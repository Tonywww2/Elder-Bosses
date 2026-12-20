'use strict';

// Local +Z faces forward. The withers, chest and front legs still hold the
// shape of a horse. Behind them the belly runs down into a single current.
module.exports = function mount(box) {
    box('FRAME', 'mud', 0, 3, -0.5, 10, 10, 23, 'ripple');
    box('FRAME', 'mud', 0, -1, 4.25, 8, 4, 14, 'mane');
    box('SHELL', 'mud', 0, 2.75, 10.5, 13, 11, 11, 'ripple');
    box('SHELL', 'silt', 0, 7.5, 9.75, 11, 6, 9, 'mane');
    box('SHELL', 'mud', 0, 3.75, -11.5, 12, 9, 11, 'ripple');
    box('SHELL', 'silt', 0, 7.25, -11.25, 8, 5, 12, 'mane');
    box('SHELL', 'mud', 0, 3.25, -16, 7, 7, 6, 'mane');

    // A level patch at Y=13.5 where the rider emerges from the same mud.
    box('FRAME', 'mud', 0, 8.125, -0.5, 9, 5, 17, 'ripple');
    box('SHELL', 'silt', 0, 9.75, -1, 13, 4, 11, 'ripple');
    box('SHELL', 'mud', 0, 12.5, -1, 10, 2, 9, 'mane');
    box('PLATES', 'silt', 0, 2.5, 15.25, 9, 8, 4, 'ripple');
    box('PLATES', 'mud', 0, 0.375, 16, 6, 6, 4, 'mane');

    // Separate the trailing folds with pockets of air. Offsetting the tips
    // vertically breaks the silhouette even when the horse is standing still.
    box('FRAME', 'mud', 0, -3.25, -6.75, 11, 11, 16, 'mane');
    box('FRAME', 'mud', -0.75, -9.25, -9.5, 10, 9, 13, 'ripple');
    box('FRAME', 'mud', 1.75, -6.5, -15, 6, 13, 5, 'mane');
    box('FRAME', 'silt', -2.5, -9.5, -4, 4, 12, 5, 'mane');
    for (const side of [-1, 1]) {
        box('PLATES', 'silt', side * 5, 4.25, 14.5, 4, 5, 5, 'ripple');
        box('PLATES', 'mud', side * 6, 6.25, 11.25, 3, 3, 8, 'mane');
        box('PLATES', 'silt', side * 6.625, 4.25, 8.25, 2, 3, 6, 'ripple');
        box('PLATES', 'mud', side * 5.25, 2.375, 4, 2, 3, 7, 'ripple');
        box('SHELL', 'mud', side * 5.375, 6.25, -2, 2, 5, 12, 'mane');
        box('SHELL', 'silt', side * 6.125, 3.375, -8.25, 2, 7, 10, 'ripple');
        box('FRAME', 'mud', side * 6, -2.375 + side, -6.125, 2, 11, 4, 'mane');
        box('FRAME', 'silt', side * 5.625, -1.875, -12.5, 2, 12, 6, 'mane');
        box('FRAME', 'mud', side * 4.375, -4.625 + side, -15, 3, 13, 6, 'mane');
        box('FRAME', 'silt', side * 6.25, -6.625 - side, -9.75, 2, 13, 3, 'mane');
        box('GAUGES', 'mud', side * 6.625, -11.125 - side, -10, 1, 9, 2, 'mane');
    }

    // From the neck pivot the crest sweeps back over the withers. Fine locks
    // end at different heights, wet and clumped together at the roots.
    box('NECK', 'mud', 0, 2, 1.25, 8, 8, 8, 'ripple');
    box('NECK', 'silt', 0, 6.5, 3.5, 6, 8, 7, 'ripple');
    box('NECK', 'mud', 0, 9.875, 5.625, 4, 7, 6, 'mane');
    box('NECK', 'mud', 0, 4.625, 5.75, 5, 5, 3, 'mane');
    box('NECK', 'mud', 0, 8.25, 0.125, 4, 9, 5, 'mane');
    box('NECK', 'silt', 0, 13.5, 2.625, 3, 5, 7, 'mane');
    box('NECK', 'slate', 0, 15.75, 2.75, 1, 2, 6, 'mane');
    for (const side of [-1, 1]) {
        box('NECK', 'mud', side * 3.375, 7.375, 4.75, 2, 7, 4, 'ripple');
        box('NECK', 'silt', side * 3.75, 4.625, 3.625, 2, 5, 3, 'mane');
        box('NECK', 'mud', side * 2.125, 12.625, 2.25, 3, 5, 8, 'mane');
        box('NECK', 'silt', side * 3.625, 10.25 + side, 0.375, 2, 6, 7, 'mane');
        box('NECK', 'mud', side * 4.625, 7.75 + side, -1.5, 2, 7, 5, 'mane');
        box('NECK', 'silt', side * 5.875, 4.625 + side, -3.75, 2, 7, 2, 'mane');
        box('NECK', 'mud', side * 6.625, 0.875 + side, -4.125, 1, 4, 1, 'mane');
    }

    // The poll is (0, 11, 8) in neck space. Small forward ears, recessed dark
    // eyes and a long unadorned nasal bridge keep the profile readable.
    box('BROW', 'silt', 0, 11.5, 8.5, 7, 7, 7, 'ripple');
    box('BROW', 'mud', 0, 14.25, 7.5, 5, 3, 6, 'mane');
    box('BROW', 'slate', 0, 12.875, 11.375, 3, 4, 3, 'ripple');
    for (const side of [-1, 1]) {
        box('BROW', 'mud', side * 2.375, 16.375, 8.25, 2, 3, 2, 'mane');
        box('BROW', 'silt', side * 3, 18, 9.125, 1, 2, 2, 'mane');
        box('BROW', 'silt', side * 3.375, 12.75, 10.5, 2, 2, 4, 'mane');
        box('EYES', 'mud', side * 3.25, 11.25, 11.125, 1, 1, 2);
        box('FACE', 'mud', side * 2.625, 9, 9.875, 3, 4, 4, 'ripple');
        box('FACE', 'silt', side * 2.5, 7.625, 12.375, 1, 4, 3, 'mane');
    }
    box('FACE', 'mud', 0, 8.25, 12.125, 5, 6, 4, 'mane');
    box('FACE', 'silt', 0, 10.125, 13.75, 4, 4, 3, 'ripple');
    box('FACE', 'slate', 0, 8.75, 15.125, 2, 4, 1, 'mane');

    // The two open nostrils have inset back walls. A drop hangs below the
    // loose lower jaw, leaving the spit origin at (0, 4, 16) clear.
    box('FACE', 'mud', 0, 5.625, 13.625, 4, 3, 3, 'ripple');
    box('FACE', 'mud', 0, 6.875, 15.625, 5, 1, 3, 'ripple');
    box('FACE', 'mud', 0, 5.625, 15.75, 1, 2, 2);
    for (const side of [-1, 1]) {
        box('FACE', 'mud', side * 2.125, 5.5, 15.625, 1, 2, 2);
    }
    box('FACE', 'mud', 0, 4.75, 14.875, 5, 1, 3);
    box('FACE', 'mud', 0, 5.375, 11.375, 3, 4, 3, 'mane');
    box('FACE', 'silt', -0.375, 3.625, 12.75, 3, 2, 2, 'mane');
    box('FACE', 'mud', -0.625, 2.125, 12.5, 1, 2, 1);
    box('NOZZLE', 'lamp', 0, 4, 16, 3, 1, 1, 'eye');

    // Twelve pixels between joints. A narrow pastern meets a dark projecting
    // hoof. FOOT and TOE use a separate origin on the ground.
    box('THIGH', 'mud', 0, -1.625, 0, 5, 8, 6, 'ripple');
    box('THIGH', 'silt', 0, -4.375, 1.25, 4, 6, 5, 'mane');
    box('THIGH', 'mud', 0, -8.75, 0.375, 3, 7, 3, 'mane');
    box('THIGH', 'silt', 0, -8.375, 1.625, 2, 6, 1, 'mane');
    box('SHIN', 'mud', 0, 0, -0.25, 4, 3, 4, 'ripple');
    box('SHIN', 'mud', 0, -6.375, -0.375, 2, 11, 3, 'mane');
    box('SHIN', 'silt', 0, -5.75, 1.125, 1, 9, 1, 'mane');
    box('FOOT', 'mud', 0, 3, 0, 3, 3, 3, 'ripple');
    box('TOE', 'mud', 0, 1, 0.875, 4, 2, 5, 'ripple');

    // The last few strands cling to the falling mass. The second length
    // pivots ten pixels below the first, just above the surface of the pool.
    box('TAIL', 'mud', 0, -4.375, -0.5, 5, 12, 4, 'mane');
    box('TAIL', 'silt', -1.5, -3, -2.5, 3, 10, 2, 'mane');
    box('TAIL', 'mud', 1.625, -5.25, -2.875, 2, 11, 2, 'mane');
    box('TAIL', 'silt', 2.375, -8.5, -3.625, 1, 8, 1, 'mane');
    box('TAIL_TIP', 'mud', 0, -4, -0.75, 4, 10, 3, 'mane');
    box('TAIL_TIP', 'silt', -1.125, -4.625, -2.75, 2, 11, 2, 'mane');
    box('TAIL_TIP', 'mud', -1.75, -10, -3.125, 1, 5, 1, 'mane');
    box('TAIL_TIP', 'mud', 1.125, -6.75, -1.5, 2, 8, 3, 'mane');
};
