'use strict';

const {sides} = require('./people');

function chassis(m,bulk=false) {
    const {bone,box,clip}=m;
    const width = bulk?15:10, height = bulk?9:6, depth = bulk?18:11;
    bone('body','root',0,height,0);
    bone('head','body',0,height,-depth/2);
    box('body','hide',0,height,0,width,bulk?8:5,depth);
    box('body','rope',0,height-(bulk?4:2.5),-1,width-3,1,depth-2.35);
    box('head','soot',0,height,-depth/2-1,bulk?9:6,bulk?6:4,3,'eyes');
    for (const [s] of sides) {
        box('head',bulk?'bone':'bark',s*(bulk?3.8:2.6),height+1.5,-depth/2-1.5,
            bulk?2.9:1.6,bulk?4:2,bulk?4:3,'horn',[0,0,21*s]);
    }
    const walk=clip('walk',12,true), idle=clip('idle',40,true);
    idle.p('body',[11,0,.24,0],[26,0,-.06,0],[33,0,.2,0]);
    idle.r('head',[12,3,4,0],[26,-4,-5,0]);
    walk.p('body',[3,0,.4,0],[6,0,0,0],[9,0,.4,0]);
    walk.r('body',[3,0,2,2],[9,0,-2,-2]);
    for (const [s,side] of sides) for (let i=0;i<3;i++) {
        const x=s*width/2, y=height-1, z=(i-1)*(bulk?6:3.65);
        const leg='leg_'+side+i;
        bone(leg,'body',x,y,z);
        box(leg,'hide',x+s, y, z,bulk?4:3,bulk?3:1.8,bulk?3:1.75);
        box(leg,bulk?'gilt':m.id==='well_beetle'?'wine':'bark',x+s*(bulk?3.3:2),y+.1,z,
            bulk?3.35:2.25,bulk?3.3:2.15,bulk?3.15:2.1,'plates');
        box(leg,'soot',x+s*(bulk?3.8:2.65),y/2,z,bulk?2.7:1.7,y+.15,bulk?2.7:1.7,'',[0,0,20*s]);
        const phase = s*(i%2?1:-1);
        walk.r(leg,[0,20*phase,0,0],[3,0,0,phase===1?21*s:0],[6,-20*phase,0,0],[9,0,0,phase===-1?21*s:0]);
    }
    const stagger=clip('stagger',16);
    stagger.r('body',[3,16,0,12],[6,-8,0,-7],[11,3,0,3]);
    stagger.p('body',[4,0,1.4,0],[8,0,0,0]);
    const death=clip('death',20);
    death.r('body',[5,17,0,21],[12,0,0,139],[17,0,0,194],[20,0,0,180]);
    death.p('body',[9,0,bulk?5:3,0],[17,0,.1,0],[20,0,0,0]);
    return {idle,walk};
}

function beetle(m) {
    const {bone,box,clip} = m;
    const well = m.id==='well_beetle';
    const {idle}=chassis(m);
    const fire=well?16:18, lock=well?10:12;
    const a=clip('attack',well?34:42);
    if (well) {
        box('body','wine',0,8.3,0,14,1.5,14,'hem');
        box('body','tile',0,9.4,0,12,1.25,12);
        box('body','tile',0,10.7,0,9,1.55,9,'shell');
        box('body','wine',0,11.75,0,9.35,.7,9.35,'sickle');
        box('body','gilt',0,9,-6.6,3,2,1.2,'cord');
        for(const [s] of sides) {
            box('body','tile',s*5.8,10.5,1,1.7,2,9.76,'hem',[0,0,-s*22]);
            box('body','bone',s*5.9,11.3,5.4,1.7,3.1,2,'horn',[25,0,-s*20]);
            box('head','gilt',s*2.6,4.6,-8.6,1,1.4,3,'chisel',[0,s*19,0]);
        }
    } else {
        for (const [s] of sides) {
            box('body','oak',0,9.5,s*3.5,13,4,6.8);
            box('body','ash',0,11.5,s*3.5,11,1.5,6.5,'ring');
            box('body','reed',s*5,12.35,s*4,2,.7,3.74);
            box('body','bark',s*5.3,11,0,1.9,2.6,12,'horn');
            box('body','fern',s*5,13,s*4,1.4,3,1.2,'',[21,0,-s*33]);
            box('head','bone',s*2.3,8,-8,1.5,1.5,5,'horn',[27,0,-s*12]);
        }
        box('body','gilt',0,11.25,0,13.5,1.3,1.2,'cord');
        box('body','oak',-3.5,13.4,3.2,1.7,4,1.5,'horn',[24,0,25]);
        box('body','reed',-4.5,15,4.5,3.1,1,3,'leaf',[27,0,12]);
    }
    for (const [s,side] of sides) {
        const claw='claw_'+side;
        bone(claw,'body',s*3.5,4,-5);
        if (well) {
            box(claw,'tile',s*3.5,2.4,-7.5,3.9,5.7,1.45,'hem',[42,0,0]);
            box(claw,'hide',s*3.5,3.65,-5.9,1.8,1.8,2);
            box(claw,'gilt',s*3.5,3,-7.9,.9,3.6,.7,'chisel',[42,0,0]);
        } else {
            box(claw,'oak',s*3.5,3.4,-7.2,3.5,3.5,5.2);
            box(claw,'steel',s*3.5,3.6,-9.3,3.7,3.5,1.4,'rivets');
            box(claw,'ash',s*3.4,2.96,-10.6,2.9,2.5,3,'chisel');
            box(claw,'linen',s*3,2.15,-12.75,2.4,1.3,2.5,'chisel');
        }
        idle.r(claw,[14,s*3,0,s*2],[21,-s*2,0,s*3]);
        a.r(claw,[4,well?34:-5,-8*s,5*s],[lock,well?64:-2,-19*s,11*s],
            [fire,well?17:22,6*s,0],[fire+5,-5,0,0]);
    }
    a.r('body',[4,well?12:-4,0,0],[lock,well?27:2,0,0],[fire-2,well?25:4,0,0],[fire,-6,0,0],[fire+5,-4,0,0]);
    a.p('body',[lock,0,well?2:-.3,.9],[fire,0,.55,-1],[fire+5,0,0,0]);
    a.r('head',[lock,well?-28:4,0,0],[fire,3,0,0]);
}

function leafStitcher(m) {
    const {bone,box,clip}=m;
    const {idle} = chassis(m);
    const a=clip('attack',44);
    box('body','rot',0,8.3,3.5,8,6,9);
    box('body','veil',0,9,8,5,5,2,'mould');
    for (let i=0;i<3;i++) box('body','wine',0,8.6,i*3+.25,8.3,6.1,.85);
    bone('flare','body',0,12,3.5);
    box('flare','ember',0,11.5,3.5,3,1.5,6,'tip');
    a.s('flare',[5,1,1,1],[12,1.5,1.4,1.2],[18,1.3,1.2,1.1],[25,1,1,1]);
    for (const [s,side] of sides) {
        const leaf='leaf_'+side, needle='needle_'+side;
        bone(leaf,'body',5*s,9,0);
        box(leaf,'reed',s*4,10,1.5,4,2,14,'',[0,0,-24*s]);
        box(leaf,'fern',s*2.5,12,1.5,4.9,1.7,13,'leaf',[0,0,-12*s]);
        box(leaf,'reed',s*2.9,11.8,8,4.5,1.4,4,'mould',[-11,0,-13*s]);
        box(leaf,'rot',s*3.7,13.1,5.2,2.3,1.6,2.5,'mould',[12,0,-25*s]);
        box(leaf,'linen',s*4.3,14,5.6,1.1,1.8,1.4,'horn',[28,0,-39*s]);
        box('head','rot',s*2.55,8.4,-8.3,1,4,1,'',[26,0,-s*24]);
        bone(needle,'head',2.7*s,6,-7);
        box(needle,'chalk',2.7*s,6,-12.5,1.35,1.35,12,'chisel');
        box(needle,'wine',2.7*s,6,-9,2,2,3,'plates');
        box(needle,'gilt',2.7*s,6,-11.2,1.7,1.7,1.5,'cord');
        box(needle,'linen',2.7*s,6,-19,1,1,2.25);
        idle.r(needle,[10,3,-s*4,0],[23,-4,s*2,0]);
        a.r(leaf,[5,0,0,-22*s],[12,0,0,-95*s],[18,0,0,-83*s],[24,0,0,-53*s]);
        a.r(needle,[12,6,-36*s,0],[16,6,-14*s,0],[18,1,8*s,0],[24,1,6*s,0]);
        a.p(needle,[12,0,0,1],[18,0,0,-3],[23,0,0,-2]);
    }
    a.r('body',[12,-8,0,0],[18,3,0,0],[24,-4,0,0]);
    a.p('body',[12,0,1,1],[18,0,0,-2],[25,0,0,0]);
}

function hollowClaw(m) {
    const {bone,box,clip}=m;
    const {idle}=chassis(m,true);
    const a=clip('attack',72);
    for (const [s,side] of sides) {
        for (const [k] of sides) {
            box('body','ash',s*5.4,14,k*4.8,8.5,5.5,9,'mould');
            box('body','chalk',s*5.4,16.9,k*4.8,7,1,8,'fissure');
            box('body','wine',s*9.2,15,k*4.7,2,2.7,6,'mould',[8*k,0,s*29]);
        }
        const claw='pincer_'+side;
        bone(claw,'body',s*7,9,-6.5);
        box(claw,'wine',s*9.5,7,-11,5,5,11,'',[0,-20*s,0]);
        box(claw,'ash',s*12,6,-17,7,8,9,'fissure');
        box(claw,'bone',s*13.8,10.6,-17,3.5,3.5,7,'mould',[0,0,-s*21]);
        box(claw,'rot',s*13.2,11.1,-15.5,2,1.8,3,'mould');
        box(claw,'wine',s*11.65,6,-20,6.6,7.2,3.5,'mould');
        box(claw,'chalk',s*13.5,4,-23,4,5,6,'chisel',[0,13*s,0]);
        box(claw,'chalk',s*12,9,-22,4,3,6,'chisel',[-16,12*s,0]);
        idle.r(claw,[11,s*4,s*2,0],[29,-s*4,0,0]);
        a.r(claw,[8,42,-12*s,8*s],[16,51,-16*s,15*s],[18,-3,-15*s,0],[25,5,-32*s,0],
            [30,10,6*s,0],[32,8,23*s,5*s],[36,8,28*s,3*s],[45,4,18*s,0]);
    }
    box('body','rot',0,15,0,2.5,5,14);
    bone('root_splinter','body',0,15,0);
    box('root_splinter','linen',0,19,0,3,8,4,'',[21,0,0]);
    box('root_splinter','chalk',-2,21.5,.8,2,5,2,'',[6,0,39]);
    box('root_splinter','chalk',.4,22,3,2,5,2,'',[48,0,-8]);
    box('root_splinter','bone',1.6,21.1,.5,1.5,5,1.5,'horn',[0,0,-53]);
    box('root_splinter','chalk',3.6,22.8,.25,1.5,4.6,1.5,'horn',[30,0,-18]);
    for(const [x,y,z,r] of [[-5,18,5,5],[-3,19,3,3],[6,18,-4,3],[-9,16,-6,5],[9,16,1,4]]) {
        box('body','wine',x,y,z,r,1.6,r,'mould');
        box('body','rot',x,y+.8,z,r-1,.6,r-1);
    }
    idle.r('root_splinter',[13,-3,2,0],[26,3,-2,0]);
    a.r('body',[8,6,0,0],[17,9,0,0],[18,-2,0,0],[25,3,-24,0],[32,-7,4,0],[39,-3,32,0],[52,2,2,0]);
    a.p('body',[10,0,-1,1],[18,0,0,0],[25,0,1.5,0],[32,0,1,-3],[43,0,0,0]);
    a.r('root_splinter',[18,12,0,0],[32,-17,0,-15],[39,6,0,11]);
}

module.exports = {well_beetle:beetle,wood_beetle:beetle,leaf_stitcher:leafStitcher,hollow_claw:hollowClaw};
