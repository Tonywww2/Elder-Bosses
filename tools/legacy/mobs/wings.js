'use strict';

const {sides} = require('./people');

function winged(m) {
    const {box,bone,clip}=m;
    const crow=m.id==='tile_crow';
    const [body,wing,tip] = crow?['crow','crow','blue']:['teal','teal','reed'];
    const y=crow?8:7;
    bone('body','root',0,y,0);
    bone('head','body',0,y+2,-4);
    box('body',body,0,y,0,7,6,10);
    box('head',body,0,y+3.4,-5,6,5,5,'eyes');
    if (crow) {
        box('head','chalk',0,9,-9,4,2.4,4);
        box('head','ash',0,8.3,-10,3,1.7,2.5);
        box('head','mail',0,13.7,-4.5,6.5,1.4,5,'rivets');
        box('head','gilt',0,12.5,-7.34,1,3,1,'cord');
        box('body','gilt',0,8.4,-4.6,7.4,1.6,2.75,'cord');
        box('body','crow',0,9,7,5,2,8,'feather',[13,0,0]);
        box('body','bluegrey',0,8.6,8.5,2.2,1.2,10,'quill',[9,0,0]);
    } else {
        bone('lantern','body',0,6,-3);
        box('lantern','ember',0,4.3,-3,5,4,7,'tip');
        box('lantern','rust',0,2.5,-3,5.3,1,7.3);
        box('lantern','gilt',0,5.9,-3,5.5,1,7.5,'cord');
        box('body','reed',0,7,5.4,5,4,4,'mould');
        box('body','teal',0,7.5,7.5,3,3,3,'verdigris');
    }
    const idle=clip('idle',36,true), walk=clip('walk',12,true);
    const lock=crow?12:10, fire=crow?22:16;
    const a=clip('attack',crow?46:32);
    idle.r('head',[9,4,-21,0],[14,4,-21,0],[21,-6,12,4],[28,1,12,0]);
    idle.p('body',[10,0,crow?.3:1.4,0],[21,0,0,0],[29,0,.6,0]);
    walk.p('body',[3,0,1,0],[6,0,2,0],[9,0,1,0]);
    walk.r('body',[0,-13,0,0],[6,-19,0,0]);
    a.p('body',[lock,0,crow?7:2,1],[fire-4,0,crow?5:1,0],[fire,0,0,-1.5],[fire+7,0,0,0]);
    a.r('body',[lock,crow?12:8,0,0],[fire-2,crow?-24:-11,0,0],[fire,-15,0,0],[fire+5,3,0,0]);
    if (!crow) {
        idle.s('lantern',[11,1.1,1.1,1.1],[24,1,1,1]);
        a.s('lantern',[6,1.35,1.2,1.4],[lock,1.45,1.25,1.45],[fire,1.35,1.25,1.35],[fire+6,1,1,1]);
    }
    for (const [s,side] of sides) {
        const fold=crow?-61:33;
        const name='wing_'+side;
        bone(name,'body',s*3,y+2,-2,[0,0,s*fold]);
        box(name,wing,s*6.8,y+2,1,8,1.5,9,crow?'quill':'wing');
        box(name,tip,s*7,y+2,-3.5,8.6,1.8,1.4);
        if (crow) {
            box('head','crow',s*2.4,14.2,-3,1.5,1.6,5,'horn',[-37,-18*s,0]);
            box(name,'mail',s*5.5,y+2.5,-2,6,2.2,5,'rivets');
            box(name,'gilt',s*6.5,y+3.6,-3,6,.7,1.3,'cord');
            for(let j=0;j<4;j++) {
                box(name,j===1?'blue':'crow',s*(5+j*2.1),y+2+.07*j,7-j*1.2,2.05,1.3,9-j,'quill',[0,-9*s,0]);
                box(name,j===1?'mail':'bluegrey',s*(5+j*2.1),y+2.75,7-j*1.2,1.6,.6,5-j*.5,'',[0,-9*s,0]);
            }
            const leg='leg_'+side;
            bone(leg,'body',2*s,5,1);
            box(leg,'hide',2*s,3,1,1.6,5,1.42);
            box(leg,'rust',2*s,.75,-.5,2.7,1.5,4.6);
            box(leg,'gilt',2*s,.71,-3,1.25,1.3,2.25,'chisel');
            walk.r(leg,[0,s*21,0,0],[6,-s*21,0,0]);
            a.r(leg,[lock,-37,0,0],[fire,21,0,0],[fire+4,0,0,0]);
        } else {
            box(name,'teal',s*6.6,y+1.7,6.6,6,1.2,4,'verdigris');
            box(name,'gilt',s*11,y+2,-.5,1.35,1.7,7,'cord');
            box(name,'oath',s*12,y+2,-3,3,1.4,5,'wing',[0,-23*s,0]);
            box(name,'reed',s*8,y+1.75,8,3,1,5,'mould',[0,11*s,0]);
            box('lantern','rust',s*2.4,4,-6.5,.65,3,.75,'cord');
            box('head','rust',s*2.3,y+5,-6,.8,4,.8,'',[-35,0,-s*28]);
            box('head','ember',s*3.1,y+6.5,-7,1.05,1.05,1.05,'tip');
        }
        idle.r(name,[8,0,0,(crow?5:29)*s],[12,0,0,(crow?1:-40)*s],[21,0,0,17*s],[27,0,0,(crow?0:-29)*s]);
        walk.r(name,[0,0,0,(-29-fold)*s],[3,0,0,(12-fold)*s],[6,0,0,(45-fold)*s],[9,0,0,(17-fold)*s]);
        a.r(name,[4,0,0,(24-fold)*s],[lock,0,0,(49-fold)*s],[fire-4,0,0,(13-fold)*s],
            [fire,0,0,(-23-fold)*s],[fire+6,0,0,(12-fold)*s]);
    }
    const stagger=clip('stagger',16);
    stagger.r('body',[3,21,18,13],[7,4,-16,-9],[11,4,-6,0]);
    const death=clip('death',20);
    death.p('body',[8,0,-2,0],[20,0,-3,0]);
    death.r('body',[10,-13,13,42],[20,-4,17,81]);
}

function bloom(m) {
    const {bone,box,clip}=m;
    bone('body','root',0,9,0);
    box('root','reed',0,1,0,6,2,5.75);
    box('root','fern',0,5,1.3,2,10,2,'',[18,0,0]);
    box('body','fern',0,11,4,2.13,6,2,'',[38,0,0]);
    box('body','reed',0,17.5,5.8,2.25,9,2);
    box('body','fern',0,21.5,4.2,2,2,5);
    bone('head','body',0,21,1);
    box('head','linen',0,22,-1,8,6,8,'seed');
    box('head','chalk',0,25,-1,5,2,5);
    box('head','reed',0,19,-1,7,2,6);
    box('head','gilt',0,18,-1,5,1,5,'cord');
    box('head','chalk',0,22,-5,4,4,1,'',[0,0,45]);
    box('head','brass',0,22,-5.7,2,2,.75,'',[0,0,45]);
    for (const [s] of sides) {
        box('root','fern',s*4.5,3,0,8,1.5,6,'leaf',[0,0,23*s]);
        box('root','reed',s*3,2.5,4,4,1.5,6,'leaf',[-21,0,-11*s]);
        box('root','reed',s*1.8,2.2,-3.3,3.5,1.2,6,'leaf',[22,0,-14*s]);
        box('root','gilt',s*1.25,2,-.75,1.2,6,1.2,'cord',[19,0,s*27]);
        box('body','fern',s*2.2,15.5,5,5,1.5,3.5,'leaf',[0,0,39*s]);
        bone('petal_'+(s===1?'r':'l'),'head',3*s,20,-1);
        const petal='petal_'+(s===1?'r':'l');
        box(petal,'pale',s*4,22,-1,2,5,6,'hem',[0,0,-s*16]);
        box(petal,'chalk',s*4.3,24.5,-.7,1.7,4,3,'',[14,0,s*21]);
    }
    const idle=clip('idle',52,true), walk=clip('walk',40,true), a=clip('attack',74);
    for(const [s,side] of sides) {
        idle.r('petal_'+side,[14,0,0,-s*6],[31,0,0,s*3]);
        a.r('petal_'+side,[10,0,0,-s*27],[18,0,0,-s*55],[30,0,0,-s*63],[41,0,0,-s*14]);
    }
    idle.r('body',[14,3,0,-4],[28,0,0,1],[39,-2,0,4]);
    walk.r('body',[10,0,0,-4],[30,-3,0,4]);
    for (let i=-1;i<=1;i++) {
        const name=['bell_l','bell_c','bell_r'][i+1];
        const z=i===0?-4:-1, x=i*5, y=i===0?18:20;
        bone(name,'head',x,y,z);
        box('head','rust',i*3,19,z,i===0?1:5,1,1);
        box(name,'rust',x,y-2,z,.88,5,.87);
        box(name,'rust',x,y-5,z,4,3,4,'verdigris');
        box(name,'gilt',x,y-3.65,z,3.15,1.25,3.15,'rivets');
        box(name,'brass',x,y-6.4,z,4.2,1,4.2);
        box(name,'brass',x,y-7.6,z,1.4,1.7,1.4);
        idle.r(name,[10+i*3,5,0,-9],[26+i*3,-7,0,9],[40+i*3,3,0,-6]);
        a.r(name,[5+4*i,0,0,0],[10+4*i,91,0,31*i],[18,123,0,39*i],
            [29,127,0,44*i],[31,150,0,43*i],[47+3*i,12,0,8*i],[55+3*i,-16,0,-6*i]);
    }
    a.r('body',[18,8,0,0],[28,11,0,0],[30,-14,0,0],[38,-6,0,0],[48,4,0,0]);
    a.r('head',[18,-8,0,0],[30,16,0,0],[36,0,0,0]);
    const stagger=clip('stagger',16);
    stagger.r('body',[3,17,0,7],[8,-5,0,-4]);
    const death=clip('death',20);
    death.r('body',[7,-14,0,18],[20,-49,0,78]);
    death.p('body',[20,0,-6,0]);
}
module.exports = {tile_crow:winged,bog_moth:winged,chime_bloom:bloom};
