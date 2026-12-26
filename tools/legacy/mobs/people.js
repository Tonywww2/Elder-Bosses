'use strict';

const sides = [[1,'r'],[-1,'l']];

// Shared leg chain. Upper bodies can twist without turning the planted feet.
// Boot caps stop at Y=0. A shorter folded coat leaves the paces visible.
function person(m,hip,neck,coat,width=8,thigh=3,bulk=0) {
    const {bone,box,clip} = m;
    const knee = Math.round(hip/2);
    const span = width/4+.15;
    const stride = coat==='blue'?9:25;
    bone('body','root',0,hip,0);
    bone('head','body',0,neck,0);
    box('body',coat,0,(neck+hip)/2,0,width,neck-hip,5+bulk);
    box('body','hide',0,neck,0,5+bulk,2,4);
    box('body','hide',0,hip+.5,0,width+.4,2,5.5+bulk);
    box('body','rust',0,hip+.5,-3-bulk/2,3,2.16,.6);
    const walk = clip('walk',20,true);
    walk.p('root',[0,0,.4,0],[5,0,0,0],[10,0,.4,0],[15,0,0,0]);
    walk.r('body',[0,-5,-7,0],[5,-6,0,2],[10,-5,7,0],[15,-6,0,-2]);
    walk.r('head',[0,3,6,0],[10,3,-6,0]);
    for (const [s,side] of sides) {
        const x = span*s;
        const leg = 'leg_'+side, shin = 'shin_'+side;
        bone(leg,'root',x,hip,0);
        bone(shin,leg,x,knee,0);
        box(leg,bulk?'hide':'soot',x,(hip+knee)/2,0,thigh,hip-knee+1,thigh+.2);
        box(shin,'hide',x,knee/2+.75,0,thigh-.2,knee-.5,thigh);
        box(shin,'oak',x,2.7,0,thigh+.15,1.3,thigh+.45);
        box(shin,'hide',x,1,-.55,thigh+.5,2,thigh+1.7);
        walk.r(leg,[0,stride*s,0,0],[5,s===1?0:stride/2,0,0],[10,-stride*s,0,0],[15,s===1?stride/2:0,0,0]);
        const swing = s===1 ? 15 : 5;
        walk.r(shin,[swing-4,-6,0,0],[swing,-stride-6,0,0],[swing+4,-3,0,0]);
    }
    const idle = clip('idle',56,true);
    idle.p('body',[14,0,.45,0],[30,0,.1,0],[43,0,.38,0]);
    idle.r('body',[14,-2,1,0],[30,-1,0,0],[43,-2,-1,0]);
    idle.r('head',[11,2,3,0],[21,1,3,-1],[32,0,-4,0],[46,2,-2,0]);
    const stagger = clip('stagger',16);
    stagger.r('body',[3,21,-10,5],[7,16,-8,4],[12,-4,3,-1]);
    stagger.r('head',[4,12,-6,0],[10,-7,0,0]);
    const death = clip('death',20);
    death.r('body',[5,8,-9,3],[12,-28,3,-4],[20,-46,6,-12]);
    death.r('head',[8,-14,0,6],[20,-20,5,11]);
    death.p('root',[5,0,0,0],[14,0,-hip*.35,-1],[20,0,-hip*.52,-2]);
    for (const [,side] of sides) {
        death.r('leg_'+side,[13,52,0,0],[20,70,0,0]);
        death.r('shin_'+side,[13,-101,0,0],[20,-137,0,0]);
    }
    return {idle,walk};
}

function sleeves(m,shoulder,coat,width,offset,options={}) {
    for (const [s,side] of sides) {
        const arm='arm_'+side, elbow='elbow_'+side;
        const x=offset*s, y=shoulder-(options.length??5);
        const lift=options.lift?.[side]??0;
        m.bone(arm,'body',x,shoulder,0,[options.reach?.[side]??0,0,0]);
        m.bone(elbow,arm,x,y,0,[lift,0,0]);
        m.box(arm,coat,x,(shoulder+y)/2+.5,0,width,shoulder-y+2,width+.5,options.hem?'hem':'');
        m.box(elbow,options.cuff??'hide',x,y-1.65,0,width-.3,4,width-.05);
        m.box(elbow,options.glove??'ash',x,y-4.5,0,width-.5,3,width-.25);
    }
}

function porter(m) {
    const {bone,box,clip} = m;
    const {idle,walk} = person(m,12,22,'dye');
    box('head','ash',0,26,0,8,8,7,'ferryMask');
    box('head','wine',0,26,2.9,8.25,6,1.4);
    box('head','tile',0,30,0,2,.3,7.2);
    box('head','rope',0,28.8,.3,8.5,1.25,7.1,'cord');
    box('head','wine',0,28.7,4.5,3,2,2,'cord');
    box('head','veil',-.5,26,4.4,1.6,6,1,'hem',[-15,0,-11]);
    box('head','bone',4.1,29.7,.6,1.65,4,2,'horn',[21,0,-38]);
    box('head','bone',5,31.65,1.55,1,2.5,1,'horn',[26,0,17]);
    box('head','bone',-4,29.4,.6,1.65,3.5,2,'horn',[12,0,37]);
    box('head','hide',0,30.5,1,5,1.7,5.24,'cord');
    box('head','rope',0,31.65,1,4,1.4,3,'cord');
    box('head','wine',0,32.3,1.2,2,1.35,3,'cord');
    box('body','wine',0,20,.1,9,4,5.8,'hem');
    box('body','dye',0,19,-3.02,9,7,.45,'porter');
    box('body','dye',0,12,-3.08,8.2,2,.65);
    bone('apron','body',0,12,-3.3);
    box('apron','dye',.5,8,-3.32,7,8,.65,'apron',[-6,0,0],[0,12,-3.3]);
    box('apron','soot',-1,10,-3.87,1,4,.5);
    box('body','dye',0,11,3,7,7,.8,'drops');
    box('body','hide',-3.5,12.5,2,3,3,3,'rivets');
    box('body','rope',0,13.15,0,9,1,6.5,'cord');
    box('body','bark',-2.4,18.5,4,4,9,3.3,'cord');
    box('body','dye',-2.4,22.5,4,5,6,4,'hem');
    box('body','rope',-2.4,22.4,4,5.2,1.5,4.25,'cord');
    box('body','tile',-2.4,25.6,4,3,.9,3,'hem');
    bone('tie','body',-4.1,22,4.5,[-14,0,-19]);
    box('tie','wine',-4.1,17.1,4.5,2,10,1.1,'hem');
    idle.r('tie',[18,-4,0,-3],[38,1,0,2]);
    walk.r('tie',[0,-14,0,-6],[10,-5,0,7]);
    sleeves(m,22,'ash',3.6,6,{lift:{r:128},reach:{r:34}});
    for (const [s,side] of sides) {
        box('arm_'+side,'pale',s*6,21.5,0,4,3,4.65,'cord');
        box('elbow_'+side,'rope',s*6,15,0,3.7,2,4,'cord');
        box('shin_'+side,'rope',s*2.15,4,0,3.2,1.5,3.5,'cord');
    }
    bone('grip','elbow_r',6,12.5,0,[-162,0,0]);
    bone('yoke','grip',6,12.5,0);
    // Derive the horizontal bar's centre from the folded forearm. Its pivot
    // is the fist, so both the winding tap and the sweep keep the same grip.
    box('yoke','oak',5,12.5,0,27,1.25,1.5);
    box('yoke','rope',-6,12.5,0,3,1.5,1.75,'cord');
    box('yoke','rope',15,12.5,0,2,1.5,1.8,'cord');
    bone('jar','yoke',15,12.5,0);
    for (const [s] of sides) {
        box('jar','rope',15+s,8.65,0,.55,8.3,.6,'',[0,0,14*s]);
    }
    box('jar','tile',15,4.5,0,4,1.25,4);
    box('jar','wine',15,5.15,0,2.5,.2,2.5);
    box('jar','tile',15,1.55,0,6,5,6,'pot');
    box('jar','wine',15,-1,0,5.25,.6,5.25);
    for(const [s] of sides) box('jar','wine',15+3*s,3,0,1,2.25,2.25,'',[0,0,s*19]);
    box('jar','rust',15,3.6,0,6.25,.75,6.25,'cord');
    idle.r('jar',[12,4,0,2],[31,-3,0,-2],[46,2,0,0]);
    walk.r('arm_l',[0,24,0,0],[10,-24,0,0]);
    walk.r('jar',[0,9,0,-3],[6,-4,0,0],[10,-11,0,3],[16,4,0,0]);
    walk.r('apron',[0,14,0,0],[5,-3,0,0],[10,14,0,0],[15,-3,0,0]);
    const a=clip('attack',38);
    a.r('tie',[5,-9,0,15],[12,-14,0,-12],[18,-28,0,-25],[24,-17,0,11]);
    a.r('body',[5,-15,-12,-11],[12,4,-34,4],[15,-7,0,2],[18,-13,73,0],[22,-8,109,5],[30,-2,34,0]);
    a.r('head',[5,-8,8,0],[12,-7,26,0],[18,0,-48,0],[22,0,-58,0]);
    a.r('arm_r',[5,-30,0,0],[12,4,0,0],[18,-5,0,0],[22,2,0,0]);
    a.r('grip',[5,30,0,0],[12,-4,0,0],[18,5,0,0],[22,-2,0,0]);
    a.r('yoke',[5,0,-6,-12],[12,0,-2,8],[18,0,2,-9],[23,0,0,4]);
    a.r('jar',[5,15,0,23],[8,-4,0,14],[12,4,0,-20],[15,-12,0,-12],[18,8,0,40],[21,19,0,21],[28,-12,0,2],[33,6,0,0]);
    a.r('arm_l',[6,32,0,-8],[12,62,0,-14],[18,-23,0,-36],[25,-12,0,-19]);
    a.r('apron',[12,6,0,6],[18,16,0,-17],[26,1,0,9]);
}

function priest(m) {
    const {box,bone,clip} = m;
    const storm = m.id==='storm_priest';
    const light = storm?'brass':'ember';
    const veil=storm?'veil':'blue',border=storm?'rust':'teal';
    const {idle,walk}=person(m,11,22,'blue');
    box('head',veil,0,26.5,0,8,9,8,'hood');
    box('head',veil,0,26.5,.3,8.5,8,7.7,'hem');
    box('head',border,0,30.6,1,7,2,6.5,'cord');
    box('head','gilt',0,30.6,-4.3,2,2,.9,'',[0,0,45]);
    if (!storm) {
        // The market priest wears a miniature loom with a cut-through centre.
        box('head','gilt',0,32,1,6,1,2,'cord');
        box('head','rust',0,33.4,1,.8,2,.8);
        box('head','ember',0,33.95,1,1.5,1.5,1.5,'tip',[0,0,45]);
        for(const [s] of sides) {
            box('head','gilt',s*2.6,33.5,1,1.2,4,1.3,'horn',[0,0,-s*13]);
            box('head','gilt',s*1.5,35.5,1,3.6,1.2,1.45+s*.04,'cord',[0,0,-s*28]);
            box('head','gilt',s*4.4,29.2,1,2,2,4,'rivets',[17,0,-s*33]);
            box('head','blue',s*4.7,27.4,3.3,1.5,5,3,'hem',[-21,0,s*18]);
        }
    }
    box('body',veil,0,15,0,8.8,12,6);
    box('body',veil,0,6.2,0,10,9,7,'hem');
    box('body',border,0,6.5,-3.56,5,9,.4,storm?'jag':'ladder');
    box('body','ink',0,20,-3.1,5,5,.5);
    bone('chasuble','body',0,22,3.5,[-6,0,0]);
    box('chasuble',border,0,14.5,3.5,11,15,1.4,storm?'jag':'tower');
    box('chasuble',veil,0,6.5,3.5,7,5,1,'hem');
    box('body',border,0,21.5,.5,11.2,2.5,7.3,'hem');
    box('body','gilt',0,21,-3.6,3,1.2,1.2,'cord');
    idle.r('chasuble',[16,-3,0,2],[34,2,0,-1]);
    walk.r('chasuble',[0,-11,0,4],[10,-15,0,-4]);
    sleeves(m,20,veil,4,6.3,{lift:{r:90,l:90},cuff:veil});
    for (const [s,side] of sides) {
        box('arm_'+side,border,s*6.3,20,0,4.8,3,5.1,'hem',[0,0,s*19]);
        if (!storm) box('arm_'+side,'gilt',s*7.5,21,0,2.4,2,5.3,'cord',[0,0,s*19]);
        box('elbow_'+side,'gilt',s*6.3,11.8,0,3.9,1,4.1);
        box('elbow_'+side,border,s*6.3,13.3,0,4.1,1.8,4.3,'cord');
        box('body','gilt',s*2.7,16,-3.5,1,10,.7,'cord',[0,0,s*5]);
        box('body',border,s*4,9,-3.55,1.82,10,.7,'hem');
        if (storm) {
            box('head','gilt',s*4.6,30,.3,1.8,7,2,'horn',[0,0,-32*s]);
            box('head','brass',s*5.75,33.7,.3,1,3,1.5,'horn',[0,0,s*26]);
        } else {
            box('head','gilt',s*4.6,27.5,0,1.2,2.7,3,'rivets');
            box('head','rope',s*4.6,25,-.25,.8,3,.8,'cord');
            box('head','rust',s*4.6,23.7,-.25,1.45,1.7,1.4,'hem');
        }
    }
    bone('shuttle','body',0,15,-6);
    box('shuttle',light,0,15,-6,2.5,5,2.5,'tip',[0,45,0]);
    box('shuttle','rust',0,15,-6,1.5,7,1.5);
    for (const [s] of sides) box('shuttle',light,0,15+s*4,-6,1.6,1.6,1.6);
    idle.r('shuttle',[14,0,45,4],[28,0,91,0],[42,0,135,-4],[56,0,180,0]);
    idle.p('shuttle',[14,0,1,0],[28,0,.25,0],[42,0,-.55,0]);
    walk.p('shuttle',[5,0,1,0],[15,0,-.5,0]);
    function cast(a,fire,bolt) {
        const lock = bolt?12:16;
        a.r('chasuble',[lock,-19,0,4],[fire-2,-25,0,-2],[fire,5,0,0],[fire+8,-8,0,0]);
        a.r('body',[lock,8,0,0],[fire-3,11,0,0],[fire,-14,0,0],[fire+7,-9,0,0]);
        a.r('head',[lock,-10,0,0],[fire,8,0,0],[fire+10,6,0,0]);
        for (const [s,side] of sides) {
            a.r('arm_'+side,[lock,bolt?87:48,0,11*s],[fire-3,bolt?103:55,0,8*s],[fire,50,0,6*s],[fire+10,16,0,5*s]);
            a.r('elbow_'+side,[lock,-30,-9*s,0],[fire,-51,0,0],[fire+12,-21,0,0]);
        }
        a.p('shuttle',[lock,0,bolt?18:7,-3],[fire-2,0,bolt?20:7,-3],[fire,0,bolt?23:7,bolt?-3:-11],[fire+1,0,0,0]);
        a.r('shuttle',[lock,bolt?0:-70,180,0],[fire-2,bolt?0:-90,360,0],[fire+1,0,360,0],[bolt?62:58,0,360,0]);
        a.s('shuttle',[lock,1.28,1.28,1.28],[fire-1,1.4,1.4,1.4],[fire,.001,.001,.001],[fire+17,.001,.001,.001]);
    }
    cast(clip('attack',storm?62:58),storm?32:26,storm);
}

module.exports = {person,sleeves,sides,porter,priest};
