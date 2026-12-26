'use strict';

const {person,sleeves,sides,porter,priest} = require('./people');

// Folded cloth always hangs from the back of the cuirass. A free strip on
// each side lets the wind pennons open independently on the horizontal cut.
function mantle(m,variant,cloth,idle,walk,attack,special) {
    const central = variant==='beam' || variant==='thunder';
    const emblem = {beam:'tower',thunder:'jag',frost:'aurora',wind:'spear'}[variant];
    if (central) {
        m.box('body',cloth,0,22,3.8,10.2,11,1.7,emblem);
        m.box('body','gilt',0,27,4.5,11,1.45,1.1,'cord');
    }
    for (const [s,side] of sides) {
        const wind=variant==='wind', ice=variant==='frost';
        const x=s*(central?2.4:4),y=central?17.5:26;
        const length=central?(variant==='thunder' ? (s>0?13:8):10):(wind?20:16);
        const strip='streamer_'+side;
        m.bone(strip,'body',x,y,4,[-8,0,(wind?18:5)*s]);
        m.box(strip,cloth,x,y-length/2,4,wind?3:4.8,length,1,central?'hem':emblem);
        m.box(strip,ice?'chalk':'gilt',x+s*.45,y-length,4,wind?1.6:3,2,1.1,'cord');
        idle.r(strip,[12,-3,0,3*s],[27,0,0,0],[42,-5,0,-s]);
        walk.r(strip,[0,-10+s*8,0,3*s],[10,-10-s*8,0,s]);
        attack.r(strip,[14,-7,0,-8],[22,-21,0,21],[28,-11,0,-6],[38,2,0,0]);
        if (wind) special.r(strip,[18,-39,0,s*17],[30,-54,0,s*24],[38,-49,0,-18],[46,-13,0,16]);
        if (ice) special.r(strip,[16,-12,0,s*8],[28,-28,0,s*4],[39,-4,0,0]);
        if (variant==='thunder') special.r(strip,[12,-16,0,s*12],[30,-26,0,s*9],[34,-3,0,s*3]);
    }
}

function helm(m,variant) {
    const {box}=m;
    const face={beam:'ash_mask',thunder:'ward',frost:'blizzard',wind:'hollow'}[variant];
    const metal={beam:'steel',thunder:'mail',frost:'bluegrey',wind:'teal'}[variant];
    box('head',metal,0,32.5,0,8,8,8,face);
    box('head','gilt',0,35.7,-.1,8.6,1.15,8.6,'cord');
    for(const [s] of sides) {
        box('head',metal,4*s,30.5,.3,1.2,4,6,'rivets',[0,0,10*s]);
        if (variant==='beam') {
            box('head','gilt',4.3*s,34.8,.1,2,3,3,'plates');
            box('head','bone',5.6*s,36,.1,2,4,2.2,'horn',[12,0,-34*s]);
            box('head','ash',6.3*s,38.6,.8,1.25,2.5,1.6,'horn',[21,0,16*s]);
        } else if (variant==='thunder') {
            box('head','gilt',3.1*s,37,.3,1.8,7,2.2,'horn',[9,0,-22*s]);
            box('head','gilt',3.9*s,41,.8,1.2,3.4,1.7,'horn',[9,0,23*s]);
        } else if (variant==='frost') {
            box('head','chalk',3*s,35,-1,2.2,5,7,'rivets',[0,0,-11*s]);
            box('head','frost',2.7*s,29.8,-4,1.5,4,1.2,'chisel',[12,0,-12*s]);
        } else {
            box('head','gilt',4.7*s,35,1,1.5,3,7,'rivets',[-32,0,-12*s]);
            box('head','wind',5.6*s,37.4,2.5,1.3,1.7,8,'chisel',[-34,-23*s,0]);
        }
    }
    if (variant==='beam') box('head','gilt',0,34,-4.25,1,4,1);
    if (variant==='thunder') box('head','ember',0,36,-4.5,2,2,1,'',[0,0,45]);
    if (variant==='frost') box('head','bone',0,36.6,0,4,3.1,9,'plates');
    if (variant==='wind') box('head','gilt',0,32,-4,2,4,2,'chisel',[19,0,0]);
}

function implement(m,variant,enamel) {
    const {box,bone}=m;
    const x=-7.5;
    bone('socket','elbow_l',x,15.5,0,[-85,0,0]);
    bone('beam','socket',x,15.5,0,[0,0,26]);
    box('beam','bark',x,15,0,2,37,2);
    for (const y of [-2,0,25,28]) box('beam','gilt',x,y,0,2.25,1.25,2.25,'cord');
    box('beam','hide',x,15,0,2.2,7,2.2,'cord');
    if (variant==='beam') {
        box('beam','ash',x,32,0,14,5,4,'rivets');
        for (const s of [-1,1]) box('beam','gilt',x+6*s,32,0,2.32,5.6,4.3,'plates');
        box('beam','gilt',x,35,0,2,3,2);
    } else if (variant==='thunder') {
        box('beam','gilt',x,31.5,0,12,4,3.5,'plates');
        for (const s of [-1,1]) {
            box('beam','mail',x+s*5.5,33.1,0,3,7,4,'rivets');
            box('beam','gilt',x+s*5.1,37.5,0,1.5,4,2,'horn',[0,0,24*s]);
        }
    } else if (variant==='frost') {
        box('beam','bluegrey',x,31,0,13,4.5,5,'plates');
        box('beam','bone',x,33.5,0,16,2,4.2,'rivets');
        for (const k of [-2,-1,0,1,2]) box('beam','frost',x+3*k,35.5,0,2.15,k%2?3:5,3,'chisel');
    } else {
        box('beam','teal',x,30,0,16,2,3,'rivets');
        box('beam','gilt',x,35.4,0,16,1.4,2.8,'cord');
        for (const s of [-1,1]) {
            box('beam','gilt',x+s*7.5,33,0,1.5,6,3.3,'chisel');
            box('beam','wind',x+s*8.8,33.8,0,1.6,6,2,'chisel',[0,0,-27*s]);
        }
    }
    box('beam',enamel,x,32,0,3.5,5.6,5.25,'glint');
}

function beamGuard(m) {
    const {bone,box,clip} = m;
    const variant = m.id.split('_')[0];
    const enamel={beam:'brass',thunder:'ember',frost:'frost',wind:'wind'}[variant];
    const cloth={beam:'veil',thunder:'rust',frost:'bluegrey',wind:'oath'}[variant];
    const plate={beam:'bone',thunder:'mail',frost:'pale',wind:'teal'}[variant];
    const {walk,idle}=person(m,14,28,plate,10,4,1);
    helm(m,variant);
    box('body',cloth,0,26.65,0,11,3,7.25,'hem');
    box('body',plate,0,20,-3.2,8,7,1.2,'trefoil');
    box('body','gilt',0,15,-3.5,5,2,.75,'cord');
    box('body',cloth,0,9.5,-4.15,5,9,.75,'spear');
    sleeves(m,26,plate,5,7.5,{lift:{l:85},length:6,cuff:'hide',glove:'bone'});
    for (const [s,side] of sides) {
        const arm='arm_'+side;
        box(arm,plate,s*7.5,25.4,0,5.6,6,6.18,'rivets');
        box(arm,variant==='frost'?'chalk':'gilt',s*8,27.8,0,6,2.5,6.8,'cord');
        if (variant==='beam') box(arm,'steel',s*10,24.5,0,2,5,6.4,'plates',[0,0,s*17]);
        if (variant==='thunder') box(arm,'gilt',s*10,28.8,0,4,5,5,'rivets',[0,0,-s*37]);
        if (variant==='frost') for (const k of [-1,0,1])
            box(arm,'chalk',s*(9.5+.5*k),25,-2.25*k,2.9,6+k,2.5,'horn',[0,0,s*21]);
        if (variant==='wind') for(const k of [0,1])
            box(arm,k?'oath':'gilt',s*(10.5-k),27+k,2-k,2,2,9,'chisel',[-32,-s*27,0]);
        box('elbow_'+side,plate,s*7.5,18.3,0,4.95,2.8,5.1,'rivets');
        box('leg_'+side,plate,s*2.7,11,0,4.85,5,6,'plates');
        box('shin_'+side,plate,s*2.7,6.55,0,4.8,4,5,'rivets');
        box('body','hide',s*5.9,27,0,2,3,7.3);
        bone('seal_'+side,'body',s*5.9,26.5,-3.8);
        const seal = 'seal_'+side, x=s*5.9;
        box(seal,'rust',x,25,-3.8,3,3,1);
        if (variant==='wind') {
            for (const [k] of sides) {
                box(seal,enamel,x+2*k,21.5,-4.5,1.4,5,1.5);
                box(seal,'brass',x,21.5+2*k,-4.5,3,1.4,1.45);
            }
        } else if (variant==='thunder') {
            box(seal,enamel,x+s,23,-4.5,3.5,3.7,1.4);
            box(seal,'brass',x,21,-4.5,5,1.5,1.6);
            box(seal,enamel,x-s,19,-4.5,2.5,3.3,1.4);
        } else {
            box(seal,enamel,x,21.5,-4.5,5,5,1.5,'scale');
            if (variant==='frost') for(let i=-1;i<=1;i++)
                box(seal,enamel,x+2*i,19,-4.5,1.2,i===0?4:2,1.3);
        }
    }
    implement(m,variant,enamel);
    walk.r('arm_r',[0,-25,0,0],[10,25,0,0]);
    walk.r('beam',[0,-6,1,3],[10,4,-1,-3]);
    const a=clip('attack',48);
    a.r('body',[7,2,19,0],[14,1,29,0],[19,-7,11,0],[22,-28,-24,0],[28,-19,-20,0],[39,-3,-8,0]);
    a.r('head',[14,1,-19,0],[22,20,16,0],[29,8,9,0]);
    a.r('arm_l',[8,-34,0,-8],[14,-51,0,-7],[22,104,0,6],[27,89,0,6],[37,26,0,0]);
    a.r('elbow_l',[14,22,0,0],[22,-78,0,0],[27,-64,0,0],[36,-23,0,0]);
    a.r('beam',[8,-38,-12,-6],[14,-60,-39,-14],[22,-86,16,-23],[29,-79,12,-23],[39,-56,0,-12]);
    a.r('arm_r',[14,39,0,17],[22,-38,0,18],[34,-16,0,6]);

    const special=clip('special',{beam:20,thunder:62,frost:58,wind:62}[variant]);
    mantle(m,variant,cloth,idle,walk,a,special);
    switch (variant) {
        case 'beam':
            special.r('arm_l',[8,42,0,0],[11,-4,0,0],[14,2,0,0]);
            special.r('beam',[8,-42,0,-19],[11,4,0,-25],[14,-2,0,-23]);
            special.r('body',[8,3,0,0],[11,-8,0,0]);
            break;
        case 'thunder':
            special.r('arm_l',[12,71,0,-6],[27,89,0,-4],[32,29,0,0],[39,36,0,0]);
            special.r('beam',[12,-77,0,-19],[27,-95,0,-20],[32,-44,0,-15],[39,-35,0,-10]);
            special.r('body',[12,7,0,0],[27,9,0,0],[32,-18,0,0],[39,-6,0,0]);
            special.r('arm_r',[12,23,0,31],[32,65,0,7],[41,21,0,0]);
            break;
        case 'frost':
            special.r('arm_l',[16,77,0,18],[24,90,0,13],[28,85,0,13],[36,72,0,14]);
            special.r('arm_r',[16,80,0,-44],[24,89,0,-47],[28,84,0,-43],[36,72,0,-39]);
            special.r('elbow_l',[16,-63,0,0],[28,-63,0,0],[36,-55,0,0]);
            special.r('beam',[16,-17,0,-36],[24,-28,0,-32],[28,-100,0,-26],[36,-98,0,-26]);
            special.r('body',[16,12,0,0],[24,8,0,0],[28,-39,0,0],[36,-33,0,0]);
            break;
        case 'wind':
            for(const [,side] of sides) special.r('seal_'+side,[14,92,0,0],[30,92,0,0],[44,11,0,0]);
            special.r('body',[18,3,56,0],[26,-6,16,0],[30,-8,-42,0],[36,-5,-93,0],[50,4,-8,0]);
            special.r('arm_l',[18,23,0,-55],[28,76,0,-49],[34,68,0,-17],[43,16,0,-16]);
            special.r('elbow_l',[18,-31,0,0],[30,-62,0,0],[40,-45,0,0]);
            special.r('beam',[18,-56,0,24],[30,-100,28,-9],[40,-72,4,-6]);
            special.r('arm_r',[18,15,0,36],[34,-16,0,57],[40,12,0,14]);
    }
}

module.exports = {porter,shuttle_priest:priest,storm_priest:priest,beam_guard:beamGuard,
    thunder_guard:beamGuard,frost_guard:beamGuard,wind_guard:beamGuard};
