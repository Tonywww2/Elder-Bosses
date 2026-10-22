/* Executed in Blockbench via its MCP eval, with layout supplied by the producer.
 * Pixel clusters follow each material; this paints the editable model's atlas.
 * No photographic textures or source-game pixels are embedded.
 */
function paintMaleniaAtlas(layout) {
    const canvas=document.createElement('canvas');canvas.width=layout.width;canvas.height=layout.height;
    const atlasCtx=canvas.getContext('2d');atlasCtx.imageSmoothingEnabled=false;
    const palettes={
        gold:['#41362d','#716044','#a48a53','#c7ad73','#e5d399'],
        engraved_gold:['#41362d','#716044','#a48a53','#c7ad73','#e5d399'],
        helmet_gold:['#41362d','#716044','#a48a53','#c7ad73','#e5d399'],
        feather_gold:['#44382e','#766045','#a28a5c','#c6b184','#e0cfa5'],
        wing_gold:['#41362d','#716044','#a48a53','#c7ad73','#e5d399'],
        wing_rim_gold:['#41362d','#716044','#a48a53','#c7ad73','#e5d399'],
        gold_edge:['#50422e','#887044','#b89b61','#d2b77c','#ead8a4'],
        joint:['#242729','#373936','#514e40','#786c4b','#b7a36b'],
        blade:['#393d3c','#62675f','#95988a','#c7caba','#ececdc'],
        cloth:['#34322d','#514d41','#776e59','#9b8f73','#bdaf8b'],
        pleated_cloth:['#34312b','#514a3c','#776c53','#a09370','#c5b58b'],
        dark_cloth:['#171a1e','#282b30','#3c4046','#555a61','#767a7e'],
        chain:['#292f36','#515b65','#8b969e','#c4c9c5','#e9e7d9'],
        cloth_edge:['#4b4433','#716248','#9c875b','#cab37d','#e7d29e'],
        mail:['#2a2e30','#43494a','#67716f','#8e9890','#c0c4b2'],
        leather:['#251f1d','#3b2c26','#5b4030','#806044','#a78861'],
        burgundy:['#301b21','#56272e','#853a40','#ac5857','#cf8677'],
        cape_hem:['#301b21','#56272e','#853a40','#ac5857','#cf8677'],
        fur:['#494638','#78715b','#aaa18a','#d4ccb3','#ede7d1'],
        hair:['#3c2022','#6c2b28','#a24834','#c76b47','#e09c69'],
        hair_dark:['#301c20','#4e2226','#7e342c','#ae5138','#ce7c50'],
        skin:['#7b6e66','#a29281','#c2b19b','#ddcdb6','#eee1cc'],
        skin_rot:['#625051','#8b7166','#b5a28b','#d3c2a8','#e6d8bb'],
        rot_skin:['#4e353c','#806059','#ac8f7c','#cebaa0','#e2d1b4'],
        rot:['#38292f','#69433e','#996850','#bb9c70','#d9cba4']
    };
    function rgb(hex){return [1,3,5].map(i=>parseInt(hex.slice(i,i+2),16));}
    function hash(x,y){let v=Math.imul(x+73,374761393)^Math.imul(y+41,668265263);v=Math.imul(v^(v>>>13),1274126177);return ((v^(v>>>16))>>>0)/4294967295;}
    const clamp=(v,a,b)=>Math.max(a,Math.min(b,v));
    const fract=v=>v-Math.floor(v);
    function noise(point,scale,seed){
        const q=point.map((v,i)=>v/scale[i]),base=q.map(Math.floor);
        const blend=q.map((v,i)=>{const t=v-base[i];return t*t*(3-2*t);});
        let total=0;
        for(let corner=0;corner<8;corner++){
            const offset=[corner&1,(corner>>1)&1,(corner>>2)&1];
            const sample=hash(base[0]+offset[0]+seed,(base[1]+offset[1])*31+(base[2]+offset[2])*197);
            total+=sample*offset.reduce((v,s,i)=>v*(s?blend[i]:1-blend[i]),1);
        }
        return total;
    }
    function facePoint(f,u,v){
        const [x,y,z]=f.origin,[w,h,d]=f.size;
        const p={north:[x+u*w,y+(1-v)*h,z],south:[x+(1-u)*w,y+(1-v)*h,z+d],
            east:[x+w,y+(1-v)*h,z+u*d],west:[x,y+(1-v)*h,z+(1-u)*d],
            up:[x+u*w,y+h,z+(1-v)*d],down:[x+u*w,y,z+v*d]}[f.face];
        if(!f.surface)return p;
        const pivot=f.surface.pivot,delta=p.map((n,i)=>n-pivot[i]);
        return f.surface.matrix.map((row,i)=>pivot[i]+row.reduce((s,n,j)=>s+n*delta[j],0));
    }
    function profilePoint(f,u,v){
        // Native east/west UV runs opposite local Z. Keep alpha cutouts on
        // both broad faces aligned with their physical rim and with each other.
        if(f.face==='east'||f.face==='west')u=1-u;
        const p=facePoint({...f,origin:[0,0,0],size:[1,1,1],surface:null},u,v);
        if(f.wing_span)p[1]=f.wing_span[0]+p[1]*(f.wing_span[1]-f.wing_span[0]);
        return p;
    }
    // Engraving is sampled on the assembled helmet, so curved panels do not
    // restart the ornament at every UV island. Each scroll is a shallow recess.
    const scroll=[];
    function stroke(points){
        for(let i=1;i<points.length;i++)scroll.push([points[i-1],points[i]]);
    }
    function bezier(a,b,c,d){
        const points=[];
        for(let i=0;i<=12;i++){
            const t=i/12,s=1-t;
            points.push([0,1].map(k=>s*s*s*a[k]+3*s*s*t*b[k]+3*s*t*t*c[k]+t*t*t*d[k]));
        }
        stroke(points);
    }
    bezier([0,.30],[.52,1.15],[-.32,2.70],[.12,3.75]);
    bezier([.10,1.02],[-1.02,1.04],[-1.04,2.18],[-.37,2.06]);
    bezier([-.37,2.06],[.08,1.92],[-.26,1.52],[-.52,1.75]);
    bezier([.02,2.12],[1.01,2.05],[1.02,3.28],[.43,3.18]);
    bezier([.43,3.18],[.02,3.02],[.29,2.63],[.54,2.83]);
    function engravedDistance(x,y){
        let result=100;
        for(const [a,b] of scroll){
            const dx=b[0]-a[0],dy=b[1]-a[1],px=x-a[0],py=y-a[1];
            const t=clamp((px*dx+py*dy)/(dx*dx+dy*dy),0,1);
            result=Math.min(result,Math.hypot(px-dx*t,py-dy*t));
        }
        return result;
    }
    const wingOutline=[[.43,0],[.25,.10],[.16,.26],[.17,.46],[.27,.66],[.42,.84],
        [.66,1],[.68,.89],[.70,.76],[.96,.70],[.78,.66],[.99,.58],[.80,.53],[.98,.45],
        [.77,.41],[.93,.30],[.69,.29],[.79,.18],[.56,.20],[.59,.07]];
    const pauldronOutline=[[0,.25],[.15,.08],[.48,0],[.75,.15],[1,.5],[.75,.85],[.48,1],[.15,.92],[0,.75]];
    function insidePolygon(x,y,outline){
        let inside=false;
        for(let i=0,j=outline.length-1;i<outline.length;j=i++){
            const a=outline[i],b=outline[j];
            if((a[1]>y)!==(b[1]>y)&&x<(b[0]-a[0])*(y-a[1])/(b[1]-a[1])+a[0])inside=!inside;
        }
        return inside;
    }
    function profileInside(f,p){
        const [x,y,z]=p;
        if(f.profile==='shell_patch')return insidePolygon(x,y,f.outline);
        if(f.profile==='wing')return insidePolygon(z,y,wingOutline);
        if(f.profile==='pauldron')return insidePolygon(x,y,pauldronOutline);
        if(f.profile==='medallion')return (x-.5)**2+(y-.5)**2<.25;
        if(f.profile==='fur')return y>.035+.065*(.5+.5*Math.sin(x*21+z*13));
        if(f.profile==='sleeve')return Math.abs(x-.5)<.5-.44*(y-.48)**2;
        if(f.profile==='mantle')return y>.16*((x-.35)*1.5)**2;
        if(f.profile==='dome')return Math.abs(x-.5)<.50-y*.14;
        if(f.profile==='cheek')return Math.abs(x-.5)<Math.min(.49,.055+y*.57);
        if(f.profile==='visor')return Math.abs(x-.5)<Math.min(.5,y*.70+.012,(1-y)*.30+.33);
        if(f.profile==='feather'||f.profile==='covert'){
            const mid=.42+.16*y*y;
            const width=Math.min(.46, .17+y*1.30, (1-y)*.88+.008);
            return Math.abs(z-mid)<width;
        }
        return true;
    }
    // Seven discrete tones; broad material clusters and no blurred or dithered outlines.
    const ramps=Object.fromEntries(Object.entries(palettes).map(([name,colors])=>{
        const anchors=colors.map(rgb);
        return [name,Array.from({length:7},(_,i)=>{
            const a=Math.min(3,Math.floor(i/1.5)),t=(i-a*1.5)/1.5;
            return anchors[a].map((v,c)=>v*(1-t)+anchors[a+1][c]*t);
        })];
    }));
    for(const island of layout.faces){
        const helmet=island.material!=='chain' && (island.profile || ['helmet_gold','wing_gold','wing_rim_gold'].includes(island.material));
        // Match the body's 2 px/unit color grid. The existing denser alpha mask
        // still describes pointed metal/feather edges without opening seams.
        const [sx,sy,sz]=island.size;
        const [faceWidth,faceHeight]={north:[sx,sy],south:[sx,sy],east:[sz,sy],west:[sz,sy],up:[sx,sz],down:[sx,sz]}[island.face];
        const f=helmet?{...island,w:Math.max(2,Math.ceil(faceWidth*2)),h:Math.max(2,Math.ceil(faceHeight*2))}:island;
        const swatch=helmet?document.createElement('canvas'):null;
        if(swatch){swatch.width=f.w;swatch.height=f.h;}
        const ctx=swatch?swatch.getContext('2d'):atlasCtx;
        const paintX=helmet?0:f.x,paintY=helmet?0:f.y;
        const w=f.w,h=f.h,tones=new Float32Array(w*h),ramp=ramps[f.material];
        for(let y=0;y<h;y++)for(let x=0;x<w;x++){
            const u=(x+.5)/w,v=(y+.5)/h,material=f.material;
            let index=2;
            if(material.includes('gold')||material==='blade'){
                index=u<.15?1:u<.70?2:3;
                if(x===w-1||y===0)index=3;
                if(x===0||y===h-1)index=1;
                if(material==='gold'||material==='engraved_gold'||material==='gold_edge'){
                    const p=profilePoint(f,u,v),axis=f.size.indexOf(Math.max(...f.size));
                    const across=axis===0?p[1]:p[0],along=p[axis],span=f.size[axis];
                    // Long plates read as metal with a broad dark field, one
                    // raised strip and narrow edge reflections, not white outlines.
                    index=across<.14?1.05:across<.58?1.95:across<.80?2.65:1.65;
                    if(across>.70&&across<.80)index=3.35;
                    if(along>.92)index=3.25;
                    else if(along>.83&&along<.91)index=1.00;
                    if(material==='gold_edge')index=1.65+1.65*Math.sin(Math.PI*across);
                    if(material==='engraved_gold'&&Math.max(w,h)>=7&&span>1.8){
                        const ornamentX=(across-.48)*2.25,ornamentY=along*4;
                        const line=engravedDistance(ornamentX,ornamentY);
                        const recess=engravedDistance(ornamentX-.13,ornamentY+.15);
                        if(recess<.23)index=.75;
                        if(line<.16)index=3.40;
                        else if(line<.24)index=2.80;
                    }
                }
                if(material==='feather_gold'){
                    const p=profilePoint(f,u,v),spine=.42+.16*p[1]*p[1];
                    index=2.05+.52*(p[2]-spine);
                    if(Math.abs(p[2]-spine)<.06)index=2.9;
                    if((y+Math.floor(Math.abs(p[2]-spine)*w*.7))%7===0)index-=.65;
                }
                if(material==='wing_gold'){
                    const p=profilePoint(f,u,v),along=p[1],across=p[2];
                    const edge=.20+.45*along*along;
                    const trailing=Math.max(0,across-edge);
                    const feather=(along+trailing*.42)*5;
                    index=1.60+across*.55+along*.40;
                    if(across<edge+.08)index=3.35;
                    if(trailing>.06&&feather%1<.20)index=1.05;
                    else if(trailing>.06&&feather%1<.42)index=3.10;
                    if(f.profile==='covert')index+=.2;
                }
                if(material==='wing_rim_gold')index=2.50+.60*Math.sin(u*Math.PI);
                if(f.profile==='pauldron'){
                    const p=profilePoint(f,u,v),curve=Math.abs(p[1]-.5);
                    index=1.65+curve*1.4;
                    const ornamentX=(p[0]-.48)*2.4,ornamentY=p[1]*4;
                    if(engravedDistance(ornamentX-.12,ornamentY+.14)<.24)index=.8;
                    if(engravedDistance(ornamentX,ornamentY)<.16)index=3.3;
                    const edge=Math.min(...pauldronOutline.map((a,i)=>{
                        const b=pauldronOutline[(i+1)%pauldronOutline.length];
                        const dx=b[0]-a[0],dy=b[1]-a[1],t=clamp(((p[0]-a[0])*dx+(p[1]-a[1])*dy)/(dx*dx+dy*dy),0,1);
                        return Math.hypot(p[0]-a[0]-t*dx,p[1]-a[1]-t*dy);
                    }));
                    if(edge<.035)index=3.5;
                    else if(edge<.08)index=.95;
                }
                if(f.profile==='medallion'){
                    const p=profilePoint(f,u,v),r=Math.hypot(p[0]-.5,p[1]-.5);
                    index=r>.40?3.6:r>.31?.85:r>.18?2.25:3.15;
                }
                if(f.profile==='visor'){
                    const p=profilePoint(f,u,v),edge=Math.min(.5,p[1]*.70+.012,(1-p[1])*.30+.33)-Math.abs(p[0]-.5);
                    index=2.15+Math.abs(p[0]-.5)*.7;
                    if(edge<.075)index=3.25;
                    if(Math.abs(p[0]-.5)<.035)index=3.15;
                    if(y%7===2&&Math.abs(p[0]-.5)>.12)index-=.65;
                }
                if(f.profile==='dome'||f.profile==='helmet_band')index=2.05+.35*u+(v<.12?.15:0);
                if(material==='helmet_gold'){
                    const world=facePoint(f,u,v),frame=f.helmet_frame;
                    const p=world.map((n,i)=>(n-frame.center[i])/frame.unit);
                    const arc=Math.abs(Math.atan2(p[0],-p[2]))*3.55,height=p[1];
                    let normal=f.surface?f.surface.matrix.map(row=>-row[2]):[0,1,0];
                    if(normal.reduce((sum,n,i)=>sum+n*p[i],0)<0)normal=normal.map(n=>-n);
                    index=1.6+.75*Math.max(0,normal[1])+.35*Math.abs(normal[2]);
                    if(height>-.42&&height<-.10)index=1;
                    if(height>=-.10&&height<.24)index=3.15;
                    if(arc<.20&&height>-.55&&height<3.9)index=3.35;
                    else if(arc<.38&&height>-.55&&height<3.9)index=1.2;
                    const motif=Math.abs(arc-2.35)+Math.abs(height-1.85)*.85;
                    if(height>.55&&height<3.1&&arc>.8&&arc<4.2){
                        if(motif>.93&&motif<1.20)index=1.05;
                        else if(motif>.66&&motif<.93)index=2.85;
                    }
                    if(f.label==='helm_crown_plate')index=Math.abs(p[0])<.15?2:3;
                    if(f.label.startsWith('faceted_visor_')||f.label.startsWith('helmet_cheek_')){
                        if(height<-.42)index=arc<1.0?2.5:1.65;
                        if(height<-.42&&Math.abs(arc-1.6+height*.18)<.14)index=2.85;
                    }
                }
                if(material==='blade'){
                    const p=profilePoint(f,u,v);
                    index=p[1]<.16?3.9:p[1]<.31?3.05:p[1]<.70?1.65:1.05;
                    if(f.face==='down')index=3.9;
                    if(f.face==='up')index=1.45;
                }
            }else if(material==='hair'||material==='hair_dark'){
                const p=profilePoint(f,u,v),along=(f.strand_offset||0)+(1-p[1])*f.size[1];
                const across=f.face==='east'||f.face==='west'?p[2]:p[0];
                const strand=fract(across*1.05+.065*Math.sin(along*.32));
                index=strand<.15?1.0:strand<.39?1.75:strand<.88?2.45:3.0;
                index-=.42*Math.exp(-along/3.2);
                if(strand>.82&&along>3&&Math.sin(along*.65)>.55)index=3.2;
            }else if(material==='cloth'||material==='pleated_cloth'||material==='dark_cloth'){
                const p=facePoint(f,u,v),local=profilePoint(f,u,v);
                const torso=f.label.includes('__chest_')||f.label.includes('__abdomen_');
                // Shared rest-space coordinates carry folds across the small
                // torso/waist skin pieces instead of restarting on every island.
                const phase=torso?Math.abs(p[0])*.30+p[1]*.19:p[0]*.38+p[2]*.15+.045*Math.sin(p[1]*.4);
                const fold=fract(phase);
                index=fold<.16?1.35:fold<.37?1.75:fold<.74?2.15:2.60;
                if(material==='dark_cloth')index-=.35;
                if(f.label.startsWith('shoulder_sleeve_fold'))index=local[0]<.24?1.5:local[0]<.80?2.25:2.75;
                if(f.label==='overskirt_fold'){
                    if(local[1]<.13)index=2.55;
                    else if(local[1]<.25)index=1.65;
                }
            }else if(material==='burgundy'||material==='cape_hem'){
                const p=facePoint(f,u,v),local=profilePoint(f,u,v);
                const fold=fract(p[0]*.24+.035*Math.sin(p[1]*.28));
                index=fold<.17?.95:fold<.40?1.55:fold<.81?2.3:2.95;
                if(material==='burgundy'){
                    const border=Math.min(local[1],1-local[1]);
                    if(border<.07)index=2.7;
                    else if(border<.13)index=1.4;
                }else{
                    const hem=local[1]*f.size[1];
                    if(hem<.35)index=.75;
                    else if(hem<.9)index=2.95;
                    else if(hem<1.3)index=1.1;
                }
            }else if(material==='chain'){
                const link=(y+(f.strand_offset||0))%10;
                index=x<2?.8:x>=w-2?2.65:link<3?2.9:1.65;
                if(link<2&&x===w-2)index=3.8;
            }else if(material==='mail'){
                const a=(x+Math.floor(y/3)*2)%4,b=y%3;
                index=b===0?.75:a===0?2.9:a===2?1.05:1.8;
            }else if(material==='fur'){
                const p=facePoint(f,u,v),local=profilePoint(f,u,v);
                const tuft=fract((p[0]+p[2])*.95+.18*Math.sin(p[1]*2.1));
                index=tuft<.18?1.5:tuft<.43?2.35:3.1;
                if(local[1]<.25)index-=.50;
            }else if(material==='skin'||material==='skin_rot'||material==='rot_skin'||material==='rot'){
                const point=facePoint(f,u,v);
                const continuous=f.label.startsWith('mesh_skin_');
                index=continuous?2.35:(u<.20?2.0:2.35);
                if(material!=='skin'){
                    const mottling=noise(point,[1.4,2.2,1.4],503),broad=noise(point,[2.5,3.8,2.5],917);
                    if(material==='rot')index=.85+mottling*2.15;
                    else {
                        const patch=clamp((broad-(material==='rot_skin'?.36:.44))*4.5,0,1);
                        index-=patch*(.70+mottling*.80);
                        if(patch>.32&&mottling>.60)index+=.42;
                        if(patch>.28&&Math.sin(point[0]*1.7+Math.sin(point[1]*.8)+point[2]*1.2)>.96)index-=.45;
                    }
                }
                if(f.label==='face'&&f.face==='north'){
                    if(v>.32&&v<.42&&(u<.36||u>.64))index=1;
                    if(v>.76&&v<.84&&u>.36&&u<.65)index=1;
                    if(v>.62&&v<.74&&(u<.20||u>.80))index=1;
                }
            }else if(material==='leather'){
                const p=facePoint(f,u,v),wrap=fract(p[0]*1.25+p[1]*.75);
                index=wrap<.20?.85:wrap<.42?1.4:2.1;
                if(y===0)index=2.8;
            }else if(material==='cloth_edge'){
                index=x===0?1.15:x===w-1?3.1:2.35;
            }else if(material==='joint'){
                index=u<.18?.75:u<.70?1.6:2.6;
            }else index=x===0||y===h-1?1:2;
            tones[y*w+x]=index;
        }
        const material=f.material,hair=material==='hair'||material==='hair_dark';
        const metal=material.includes('gold'),skin=material.includes('skin')||material==='rot';
        const shade={north:1,south:.91,east:.94,west:1.01,up:1.05,down:.80}[f.face];
        for(let y=0;y<h;y++)for(let x=0;x<w;x++){
            if(!helmet&&f.profile&&!profileInside(f,profilePoint(f,(x+.5)/w,(y+.5)/h)))continue;
            const link=(y+(f.strand_offset||0))%10;
            if(material==='chain'&&link>=3&&link<=6&&x>=2&&x<w-2)continue;
            const base=tones[y*w+x],point=facePoint(f,(x+.5)/w,(y+.5)/h);
            const patch=noise(point,hair?[1.1,4.8,1.1]:skin?[1.5,2.8,1.5]:[2.0,3.5,2.0],19783);
            const variation=patch>.68?.28:patch<.30?-.28:0;
            const step=clamp(Math.round((base+variation)*1.5),0,6);
            const c=ramp[step].map(n=>clamp(Math.round(n*shade),0,255));
            ctx.fillStyle=`rgb(${c.join(',')})`;ctx.fillRect(paintX+x,paintY+y,1,1);
        }
        if(swatch){
            atlasCtx.drawImage(swatch,0,0,w,h,island.x,island.y,island.w,island.h);
            if(island.profile)for(let y=0;y<island.h;y++)for(let x=0;x<island.w;x++){
                if(!profileInside(island,profilePoint(island,(x+.5)/island.w,(y+.5)/island.h)))
                    atlasCtx.clearRect(island.x+x,island.y+y,1,1);
            }
        }
        // One-pixel bleed at each island boundary prevents seams at distance.
        const {x:ax,y:ay,w:aw,h:ah}=island;
        atlasCtx.drawImage(canvas,ax,ay,1,ah,ax-1,ay,1,ah);
        atlasCtx.drawImage(canvas,ax+aw-1,ay,1,ah,ax+aw,ay,1,ah);
        atlasCtx.drawImage(canvas,ax-1,ay,aw+2,1,ax-1,ay-1,aw+2,1);
        atlasCtx.drawImage(canvas,ax-1,ay+ah-1,aw+2,1,ax-1,ay+ah,aw+2,1);
    }
    return canvas.toDataURL('image/png');
}
