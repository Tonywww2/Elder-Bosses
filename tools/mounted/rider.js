'use strict';

// Mounted torso, double row of ribs, vertebral arch and pendulous head.
// +Y up, +Z forward. The two shoulders, elbows, wrists and neck have separate pivots.
module.exports = function rider(box) {
    box('WAIST','mud',0,0,0, 11,12,10,'mane');
    box('WAIST','silt',3.5,4.5,3, 8,9,8,'ripple');
    box('WAIST','mud',4.25,5.125,6, 7,7,6,'mane');
    box('CLAVICLE','bone',0,-8,0, 3,16,2,'bone');
    box('BODY','mud', 0,-2,-1, 13,10,12,'ripple');
    box('BODY','silt', 0,2,-1.3, 14,9,11,'ripple');
    box('BODY','mud', 0,8,-1, 11,7,9,'ripple');
    box('BODY','bone', 0,4,-7, 3,15,2,'bone');
    box('BODY','bone', 0,3,5.6, 2,14,2,'bone');
    box('BODY','slate', 0,-7,0, 8,5,9,'crack');
    for (let j=0;j<6;j++) {
        const y=10-j*2.4;
        const w=[6,8,9,10,9,7][j];
        box('COLLAR','bone',0,y,-7.65,4,1,2,'bone');
        for (const s of [-1,1]) {
            // The front of each rib inclines down toward the sternum.
            const z=[4,5,6,6,5,4][j], offset=s>0?.28:0;
            box('COLLAR','bone',s*(w-.5),y+offset,-1, 2,2,2*z,'bone');
            box('COLLAR',j===0?'ivory':'bone',s*(w*.5+1.25),y-.48+offset,z-.65, w-1,1,2,'bone');
            box('COLLAR','bone',s*2,y-1+offset,5.25, 3,1,2,'crack');
            box('BODY','bone',s*(w*.5+1),y+.21+offset,-z-1.4, w-2,1,2,'bone');
        }
    }
    for (const s of [-1,1]) {
        box('BODY','silt', 6.125*s,-4,-2.2, 4,8,8,'ripple');
        box('BODY','mud', 7.25*s,-9.1,-2, 2,7,4,'mane');
        box('BODY','slate', 6.75*s,-5,3.3, 3,6,3,'crack');
        box('COLLAR','bone', s*6,10.85,-.5, 8,2,4,'bone');
        box('COLLAR','ivory', s*7.5,11.65,1.25, 6,1,2,'bone');
        box('COLLAR','slate',s*6.25,8.5,-5.3,4,5,3,'crack');
    }
    box('CORE','lamp', 0,-4.125,5.05, 1,2,1,'eye');
    // The rear portion of the neck inclines forward in stepped pairs.
    box('SPINE','slate',0,1.75,0, 3,5,3,'crack');
    for(let i=0;i<5;i++) {
        box('SPINE',i===4?'bone':'slate',0,2+i*1.31,i*1.45, 3,2,3,'bone');
        box('SPINE','bone',0,2.9+i*1.31,i*1.45-.65, 4,1,2,'bone');
    }
    for(let i=0;i<5;i++) {
        box('NAPE','slate',0,-i*.52,i*1.6, 3,3,3,'bone');
        box('NAPE','bone',0,1.25-i*.52,i*1.6, 3,1,1,'bone');
    }
    // Stepped blue-black sphere, no mask, helmet or jaw.
    box('HEAD','mud',0,0,0, 6,6,6,'ripple');
    box('HEAD','silt',0,.3,.1, 4,7,4,'ripple');
    box('HEAD','mud',0,-.25,.125, 7,4,4,'ripple');
    box('HEAD','mud',0,-.125,-.075, 4,4,7,'ripple');
    box('HEAD','silt',0,.125,2.85, 5,4,1,'ripple');
    for (const s of [-1,1]) {
        box('VISOR','lamp',s*1.65,.5,3.425, 1,1,1,'eye');
    }

    // Broken legs disappear into the mantle. Thin strips separate as it lifts.
    box('STREAMER','slate',0,-3,0, 3,7,4,'bone');
    box('STREAMER','mud',0,-7.75,-.65, 3,7,3,'mane');
    box('STREAMER','silt',.55,-11.5,-1.125, 1,6,2,'mane');
    box('STREAMER','mud',-.75,-10.25,.175, 1,4,1,'ripple');
    box('JOINT','slate',0,0,0, 5,4,5,'crack');
    box('JOINT','bone',0,.45,.21, 4,4,5,'bone');
    box('CONTACTS','lamp',0,.35,2.5, 1,1,1,'eye');
    box('ARM','bone',0,-7.75,0, 2,16,2,'bone');
    box('ARM','slate',-.875,-7.625,-.25, 1,12,2,'bone');
    box('ARM','bone',0,-14.75,.375, 3,3,3,'crack');
    box('FOREARM','slate',-.95,-8,0, 1,16,2,'crack');
    box('FOREARM','bone',.55,-8,.35, 1,16,2,'bone');
    box('FOREARM','bone',0,-1.75,-.1, 3,3,3,'bone');
    box('WISP','lamp',0,0,0, 3,1,3,'eye');
    box('CUFF','bone',0,.7,0, 3,3,3,'bone');
    box('FIST','slate',0,-1.3,-.1, 4,3,3,'crack');
    for (let i=0;i<3;i++) {
        box('FIST','bone',-1.5+1.5*i,-3.5,.2, 1,4-i%2,1,'bone');
        box('FIST','bone',-1.5+1.5*i,-5+i%2,1.1, 1,1,2,'bone');
    }
    box('FIST','bone',2.1,-2.25,1, 1,3,2,'bone');
    box('CONTACT','lamp',0,-1,1.5,1,1,1,'eye');
};
