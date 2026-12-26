'use strict';

const {person,sleeves,sides} = require('./people');

// A forked twig, a trefoil on the left breast and faded ivory hems link
// the different trades without giving light sentries a captain's armour.
function branchCrown(m, y, captain) {
    const w=captain?8.5:7.2;
    m.box('head','gilt',0,y,-.15,w,1.1,w+.5,'cord');
    m.box('head','gilt',0,y+.3,-w/2-.45,1,3,.8);
    for(const [s] of sides) {
        m.box('head',captain?'gilt':'bone',s*(w/2-.2),y+1,-.65,1.3,4,1.5,'horn',[22,0,-s*27]);
        m.box('head','gilt',s*1.2,y+1,-w/2-.5,1,2.7,1,'',[0,0,-s*43]);
        if(captain) m.box('head','gilt',s*4.7,y+2.9,1.2,1.2,3,1.4,'horn',[54,0,-s*12]);
    }
}

function poleGuard(m) {
    const {box,bone,clip} = m;
    const {walk,idle} = person(m,12,23,'reed',7,2.65);
    box('head','hide',0,27,0,6.5,7.5,7);
    box('head','ash',0,27,-3.92,7,8,1,'guardMask');
    box('head','soot',0,30.6,.3,6.8,1,7.3);
    branchCrown(m,30,false);
    box('body','pale',0,21.7,.35,8,2,5.8,'hem');
    box('body','oath',-2,19,-3.43,4,5,.5,'trefoil');
    box('body','linen',0,18,-2.96,2.5,12,1,'',[0,0,31]);
    box('body','linen',0,18,2.96,2.5,12,1,'',[0,0,31]);
    box('body','rope',0,12.5,0,7.8,1.6,6.1);
    box('body','reed',0,8.6,0,8,6.5,6);
    box('body','linen',2.8,9,-3.23,1.7,6,.72,'',[0,0,-7]);
    sleeves(m,22.5,'reed',3.25,5.3,{lift:{r:134},reach:{r:36},glove:'hide'});
    box('arm_l','gilt',-5.7,22.7,0,4.1,2.5,5,'rivets',[0,0,-14]);
    box('arm_l','oath',-6.35,20.6,0,3,3,4.8,'hem',[0,0,-17]);
    for(const [s,side] of sides) {
        box('elbow_'+side,'rope',5.3*s,16,0,3.4,2.3,3.5,'cord');
        box('shin_'+side,'pale',1.9*s,4.5,0,2.95,2.75,2.94,'plates');
    }
    bone('himation','body',-1,22,3,[-6,0,-7]);
    box('himation','oath',-1,15.8,3.2,7,12,1,'bough');
    box('himation','linen',-3.5,9,3.3,2.2,6,1,'hem');
    idle.r('himation',[17,-4,0,1],[30,1,0,-2],[44,-3,0,0]);
    walk.r('himation',[0,-13,0,6],[10,-6,0,-3]);
    // The ruler lies across the right shoulder, measuring marks face out.
    bone('ruler','elbow_r',5.3,13,0,[-183,0,0]);
    box('ruler','linen',5.3,13,1,2.5,2.5,36,'measure');
    box('ruler','brass',5.3,13,-17,2.6,2.6,1.25);
    box('ruler','ash',5.3,13,-18,2,2,1.8);
    box('ruler','gilt',5.3,13,18.5,2.7,2.7,1.4,'cord');
    box('ruler','hide',5.3,13,0,2.6,2.6,5,'cord');
    box('ruler','gilt',5.3,13,-14,2.6,2.6,.8);
    bone('plumb','body',-3,12.6,-3.4);
    box('plumb','rust',-3,10.6,-3.4,.9,4,.9,'chain');
    box('plumb','brass',-3,8,-3.4,2.4,2,2.4,'',[0,45,0]);
    box('plumb','rust',-3,6.6,-3.4,1.6,1.5,1.6,'',[0,45,0]);
    box('plumb','rust',-3,5.7,-3.4,.75,.75,.75);
    idle.r('plumb',[10,2,0,2],[34,-1,0,-2]);
    walk.r('plumb',[0,11,0,-4],[10,-16,0,6]);
    walk.r('arm_l',[0,27,0,0],[10,-27,0,0]);
    const a=clip('attack',36);
    a.r('himation',[9,-7,0,3],[16,-23,0,8],[22,-14,0,2],[29,3,0,-2]);
    a.r('body',[5,-12,-7,0],[9,-6,-24,0],[14,-17,19,1],[16,-24,28,0],[20,-20,26,0],[29,3,-6,0]);
    a.r('arm_r',[5,-20,0,3],[9,-50,0,4],[16,67,0,-8],[20,59,0,-7],[29,-26,0,2]);
    a.r('elbow_r',[5,-44,0,0],[9,-54,0,0],[16,-118,0,0],[20,-104,0,0],[29,-23,0,0]);
    a.r('ruler',[5,25,6,0],[9,93,26,0],[16,87,-19,0],[20,80,-15,0],[29,44,0,0]);
    a.r('arm_l',[9,23,0,-16],[16,-47,0,-27],[25,-15,0,-16]);
    a.r('plumb',[9,14,0,4],[16,-14,0,16],[21,26,0,14],[30,-9,0,0]);
    const warn=clip('special',36);
    warn.r('body',[9,-6,12,0],[18,8,-15,0],[24,-11,-12,0],[29,-5,2,0]);
    warn.r('arm_l',[10,39,0,14],[18,107,0,-8],[24,49,0,-12],[28,59,0,-6]);
    warn.r('plumb',[10,18,0,-10],[18,68,0,8],[24,7,0,14],[30,-21,0,0]);
    warn.p('plumb',[8,0,0,0],[12,-2.3,1,-3.4],[18,-2.7,12,-6],[24,-2.7,2,-7],[28,-2,4,-5],[31,0,1,0]);
}

function eaveArcher(m) {
    const {box,bone,clip} = m;
    const {walk,idle} = person(m,11,21,'teal',7,3);
    box('head','blue',0,24.5,0,7,7,7,'blind');
    box('body','veil',0,20.08,0,8,3,6,'hem');
    box('body','linen',0,16,-2.8,5,6,.7,'trefoil');
    box('body','gilt',0,18.9,-3.35,1.7,1.7,1,'',[0,0,45]);
    bone('veil','head',0,25,3);
    box('veil','blue',0,22,4,8,7,1.6,'hem');
    box('veil','veil',-3,19,5,2.5,7,1.2,'hem',[-14,0,-12]);
    idle.r('veil',[12,-4,0,2],[28,1,0,0],[42,-6,0,-3]);
    box('body','blue',0,10,0,8,4,6,'hem');
    bone('eave','head',0,27,0);
    box('eave','teal',0,27,0,15,1.5,10,'hem');
    box('eave','teal',0,28,0,11,1.5,9);
    box('eave','teal',0,29.2,0,7,1.5,8);
    box('eave','rust',0,30,0,2,1.2,9);
    box('eave','gilt',0,28.6,-4.7,4,3,.8,'rivets');
    box('eave','oath',0,30.5,.75,1.85,3,7,'hem',[-26,0,0]);
    for (const [s,side] of sides) {
        bone('sight_'+side,'eave',6.5*s,27,-4);
        box('sight_'+side,'brass',6.5*s,29,-4,2,4,1.15,'',[0,0,-17*s],[6.5*s,27,-4]);
        box('sight_'+side,'gilt',7*s,27.3,-4.6,2.7,1.5,1.2,'cord');
        box('veil','pale',s*4.15,24,1.45,1.1,6,3.3,'hem');
        box('body','oak',s*2.15,19,3.6,1,11,1);
        box('body','chalk',s*2.15,24,3.6,1.4,4,1.5);
    }
    box('body','hide',0,16,3.7,6,8,2,'hem');
    sleeves(m,20,'teal',3.4,5,{lift:{r:90,l:90},hem:true,glove:'hide'});
    bone('bow','body',0,15,-4.5);
    box('bow','oak',0,16,-5,2,2,13);
    box('bow','gilt',0,16,-10,3,2.5,2.8,'rivets');
    box('bow','bark',0,14,-3,1.8,4,3,'',[24,0,0]);
    box('bow','steel',0,15,-4,10,1,1.5);
    box('bow','brass',0,17,-5,1.25,1,4);
    for (const [s,side] of sides) {
        bone('limb_'+side,'bow',s,16,-10);
        box('limb_'+side,'ash',4.5*s,16,-9,8,1.4,1.5,'',[0,-16*s,0]);
        box('limb_'+side,'gilt',s*8,16,-8,1.9,2.1,2.8,'rivets',[0,-16*s,0]);
        box('arm_'+side,'pale',s*5,19.9,0,4,3.1,4.5,'rivets',[0,0,13*s]);
        box('limb_'+side,'rope',4*s,16.48,-5.95,9,.43,.45,'',[0,25*s,0]);
        walk.r('arm_'+side,[0,4*s,0,0],[10,-4*s,0,0]);
    }
    bone('quarrel','bow',0,17,-9);
    box('quarrel','blade',0,17.2,-10,1,1,9,'chisel');
    box('quarrel','iron',0,17.2,-14,1.5,1.5,2);
    function aim(a,lock,fire,bed) {
        a.r('body',[lock,-7,0,0],[fire-2,-8,0,0],[fire+1,7,0,0],[fire+12,-4,0,0]);
        a.r('head',[6,16,0,0],[lock,5,0,0],[fire+2,9,0,0],[fire+16,-22,10,0]);
        a.r('veil',[6,-8,0,1],[lock,3,0,0],[fire+2,-17,0,-3],[fire+16,-6,0,0]);
        a.r('eave',[6,18,0,0],[lock,-6,0,0],[fire+1,6,0,0],[fire+11,-4,0,0]);
        for (const [s,side] of sides) {
            a.r('sight_'+side,[6,0,0,-25*s],[lock,0,0,100*s],[fire,0,0,100*s],[fire+8,0,0,26*s]);
            a.r('arm_'+side,[lock,bed?50:38,0,0],[fire,bed?50:38,0,0],[fire+3,28,0,0],[fire+20,s>0?6:15,0,0]);
            a.r('elbow_'+side,[lock,bed?-53:0,0,0],[fire,bed?-53:0,0,0],[fire+16,0,16*s,-20*s]);
        }
        if (bed) {
            a.s('bow',[0,.001,.001,.001],[fire+60,.001,.001,.001]);
        } else {
            a.p('bow',[lock,0,4,-2.4],[fire,0,4,-2.4],[fire+3,0,3,-1],[fire+18,0,.6,0]);
            a.r('bow',[lock,7,0,0],[fire,8,0,0],[fire+4,14,0,2],[fire+16,0,0,-12]);
            for (const [s,side] of sides) a.r('limb_'+side,[lock,0,-9*s,0],[fire-1,0,-10*s,0],[fire+1,0,13*s,0],[fire+5,0,0,0]);
            a.s('quarrel',[fire-1,1,1,1],[fire,.001,.001,.001],[fire+21,.001,.001,.001],[fire+23,1,1,1]);
        }
    }
    aim(clip('attack',64),14,26,false);
    aim(clip('special',96),20,36,true);
}

function bellCaptain(m) {
    const {box,bone,clip} = m;
    const {idle,walk}=person(m,14,26,'teal',10,4,2);
    box('head','steel',0,30,0,8,8,8);
    box('head','iron',0,30,-4.12,7,8.16,1,'captain');
    branchCrown(m,33,true);
    box('head','gilt',0,30,-4.65,.88,5,.7,'cord');
    box('body','oath',0,12,0,11,6,8,'hem');
    box('body','veil',0,24,0,11,3,8,'hem');
    box('body','oath',0,19,-3.65,7,7,1,'bough');
    box('body','veil',0,10,-4.3,4,9,.9,'spear');
    sleeves(m,25,'teal',5,7.5,{lift:{r:70,l:70},length:6,cuff:'teal',glove:'hide',hem:true});
    bone('bell','body',0,26,4);
    // Broken half-bell. The open side and bite in the skirt are real gaps.
    box('bell','rust',0,29,10.5,15,13,3,'verdigris');
    box('bell','teal',-1,29,12,7,10,1.25,'bough');
    box('bell','brass',0,35,8,17,2,9);
    box('bell','rust',-2.4,22.5,11,13,2.5,4,'verdigris');
    box('bell','brass',0,38,8,5,1.5,2);
    for (const [s,side] of sides) {
        box('body','hide',4*s,25,0,1.7,5,9);
        box('body','hide',4*s,21,-4,1.8,8,1.5);
        box('arm_'+side,'gilt',s*8.1,26,0,6.1,3,7,'rivets',[0,0,s*12]);
        box('arm_'+side,'oath',s*9.2,24,0,4,4.7,6.6,'rivets',[0,0,s*21]);
        box('arm_'+side,'pale',s*10,26,2,1.8,3,9,'horn',[-27,0,0]);
        box('elbow_'+side,'gilt',s*7.5,17,0,5.2,2,5.35,'cord');
        box('leg_'+side,'teal',2.7*s,10,0,5,6,5,'hem');
        box('shin_'+side,'teal',2.7*s,6,0,5.15,4,5.25,'hem');
        box('bell','brass',s*2,37,8,1.25,2,1.86);
        box('bell','rust',s*7.35,30,7.7,2.5,10,6,'verdigris');
        box('bell','rust',s*7.8,24.6,7.2,2.1,1.7,5,'verdigris');
        box('bell','brass',s*8.25,23.1,6.5,2.5,2,5.5,'verdigris');
        const x = 7.5*s, hinge = 'chain_'+side, links='links_'+side, weight='weight_'+side;
        bone(hinge,'elbow_'+side,x,14.5,0,[-70,0,0]);
        bone(weight,hinge,x,4.5,0);
        for (let section=0;section<4;section++) {
            // Reserve links nest inside the first section in the bind pose.
            const group=links+section;
            const thickness=.76-.1*section;
            bone(group,hinge,x,14.5,0);
            for (let i=0;i<3;i++) {
                const y = 14.5-(i+.5)*10/3;
                for (const [k] of sides) {
                    const z=i%2?k*.87:0;
                    box(group,'iron',x+(i%2?0:k*.87),y,z,thickness,3.29-.01*section,thickness);
                    box(group,'steel',x,y+k*1.58,0,i%2?thickness-.01:2.24-.01*section,thickness,i%2?2.24-.01*section:thickness-.01);
                }
            }
        }
        box(weight,'steel',x,1.85,0,5.5,5.5,5.5);
        box(weight,'rust',x,1.85,0,5.8,1.7,5.8,'verdigris');
        box(weight,'gilt',x,1.85,-3,2,2,1,'',[0,0,45]);
        idle.r(hinge,[15,3,0,s*4],[31,-4,0,s*2],[45,3,0,0]);
        walk.r(hinge,[0,14*s,0,4*s],[10,-14*s,0,2*s]);
    }
    const a=clip('attack',62);
    a.r('body',[6,-9,0,0],[16,13,0,0],[24,6,0,0],[28,-27,0,0],[34,-24,0,0],[51,-4,0,0]);
    a.r('head',[5,7,0,0],[16,-14,0,0],[28,16,0,0],[40,0,6,0]);
    a.r('bell',[6,8,0,3],[8,-7,0,-4],[11,4,0,2],[16,0,0,0],[28,13,0,0],[33,-8,0,0],[42,2,0,0]);
    for (const [s,side] of sides) {
        a.r('arm_'+side,[6,-66,0,16*s],[16,91,0,12*s],[24,121,0,8*s],[28,97,0,-4*s],[34,76,0,-4*s],[48,29,0,12*s]);
        a.r('elbow_'+side,[6,-40,0,0],[16,-48,0,0],[24,-39,0,0],[28,-49,0,0],[37,-23,0,0]);
        a.r('chain_'+side,[6,-49,0,-17*s],[16,65,0,0],[24,53,0,0],[28,44,0,0],[34,46,0,0],[48,11,0,-5*s],[55,-14,0,0]);
        const reel = [[10,1],[16,1.3],[24,1.8],[25,2],[27,3],[28,4],[34,3.9],[39,3],[44,2],[52,1]];
        for (let i=1;i<=3;i++) {
            const group='links_'+side+i;
            const amount=k=>Math.max(0,Math.min(1,k-i));
            a.s(group,[1,.001,.001,.001],...reel.map(([t,k])=>amount(k)
                ? [t,1,amount(k),1] : [t,.001,.001,.001]),[61,.001,.001,.001]);
            a.p(group,[1,0,0,0],[2,0,-10*i,0],[60,0,-10*i,0],[61,0,0,0]);
            if (i%2) a.r(group,[2,0,90,0],[60,0,90,0]);
        }
        a.p('weight_'+side,...reel.map(([t,k])=>[t,0,10*(1-k),0]));
    }
}

function snipper(m) {
    const {bone,box,clip} = m;
    const {idle,walk} = person(m,10,20,'soot',6,2);
    bone('hood','head',0,20,-1,[-13,0,0]);
    box('hood','soot',0,23.5,-.65,7,7,7,'snipper');
    box('hood','mail',0,26.23,.5,7.5,2,7,'cord');
    box('hood','soot',0,25.1,3.2,5,4,4,'',[-24,0,0]);
    box('hood','soot',0,27.45,1.3,5.2,1.5,5,'',[4,0,0]);
    box('hood','soot',0,28.3,2.5,2.6,1.55,4,'',[-19,0,0]);
    box('hood','gilt',0,26.8,-4.06,1.6,1.6,.65,'',[0,0,45]);
    // Split copper leaves fasten the cowl opposite the wax lamp.
    box('hood','gilt',-3.95,25.2,-.75,1.4,2.5,1.7,'rivets',[0,0,-18]);
    box('hood','rust',-4.45,26.8,-.45,1.2,4,1.3,'',[13,0,19]);
    box('hood','gilt',-5.2,27.3,-.6,1.2,2.8,1,'',[16,0,45]);
    box('hood','veil',0,21.15,-4.1,6.7,2.3,.9,'cord');
    box('body','veil',0,19,0,7.3,2.5,5.8,'hem');
    box('body','ink',0,11,0,7,6,6);
    sleeves(m,18.5,'soot',3,4.5,{lift:{r:61,l:61},glove:'hide'});
    bone('mantle','body',0,19,2.2);
    box('mantle','soot',0,14,3.5,10,11,2,'hem',[9,0,0]);
    box('mantle','veil',0,13.5,4.6,5,10,1,'braid',[-5,0,0]);
    box('mantle','soot',-5.65,14.3,1.7,4,11.5,3,'hem',[-12,0,-22]);
    box('mantle','veil',-7.1,11,2.5,2,9,1,'hem',[-20,0,-18]);
    box('mantle','mail',-5.25,18,1.2,4,3,5,'plates',[0,0,-24]);
    box('mantle','gilt',-6.8,17,-.65,1.5,1.5,1.5,'',[0,0,45]);
    for (const [s] of sides) {
        box('mantle','soot',5.3*s,13.5,2.5,3,11,2,'',[8,0,15*s]);
        box('mantle','soot',3.4*s,9,4.5,2,6,1.2,'hem',[9,0,12*s]);
        box('arm_'+(s===1?'r':'l'),'mail',4.8*s,18,0,4,3.1,4.6,'rivets',[0,0,16*s]);
        box('hood','steel',3.5*s,23,.5,1,6,4,'plates',[0,0,9*s]);
    }
    box('body','hide',5.9,19,2.6,4,2,2);
    box('body','oak',7.5,20,2.6,3,4,3);
    box('body','gilt',7.5,21.8,2.6,3.5,1,3.5,'cord');
    box('body','chalk',7.5,23,2.6,2.3,3,2.3);
    box('body','ink',7.5,25,2.6,.75,2,.75);
    bone('flame','body',7.5,25.5,2.6);
    box('flame','ember',7.5,26.4,2.6,1.5,2,1.5,'tip');
    box('flame','ember',7.5,27.7,2.6,.65,1,.65);
    idle.s('flame',[8,.8,1.15,.8],[12,1,.8,1],[23,1,1.15,1],[41,.9,.88,.9]);
    walk.r('flame',[0,21,0,0],[10,30,0,0]);
    walk.r('mantle',[0,-21,0,-4],[10,-15,0,4]);
    bone('shears','body',0,14,-5.1);
    box('shears','brass',0,14,-5.1,2.7,2.7,2.5,'',[0,0,45]);
    box('shears','rust',0,14,-6.45,1.4,1.4,.6);
    const a=clip('attack',38);
    a.r('body',[10,5,-8,0],[14,-3,0,0],[16,-24,0,0],[21,-21,0,0],[28,-7,3,0]);
    a.r('shears',[10,-33,0,0],[16,-58,0,0],[22,-48,0,0],[29,-27,0,0]);
    a.r('mantle',[10,4,0,0],[16,-24,0,0],[23,-14,0,0],[31,5,0,0]);
    for (const [s,side] of sides) {
        const blade='blade_'+side;
        bone(blade,'shears',0,14,-5.1,[0,0,41*s]);
        box(blade,'oak',0,11,-5.1+.49*s,1.45,8,.9);
        box(blade,'gilt',0,8.45,-5.1+.49*s,2.4,1.1,1.1,'cord');
        box(blade,'blade',0,18.5,-5.1+.49*s,2.25,9,.9,'chisel');
        box(blade,'steel',-.7*s,17,-5.1+.6*s,1.1,4,1.1,'rivets');
        box(blade,'chalk',.42*s,24,-5.1+.49*s,1.4,2.5,.8,'chisel');
        a.r(blade,[7,0,0,24*s],[12,0,0,28*s],[16,0,0,-39*s],[22,0,0,-37*s],[29,0,0,-14*s]);
        a.r('arm_'+side,[10,17,0,8*s],[16,-2,0,-22*s],[23,-6,0,-18*s]);
    }
}

module.exports = {pole_guard:poleGuard,eave_archer:eaveArcher,bell_captain:bellCaptain,wick_snipper:snipper};
