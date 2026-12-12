/* Executed in Blockbench via its MCP eval, with layout supplied by the producer.
 * Pixel clusters follow each material; this paints the editable model's atlas.
 * No photographic textures or source-game pixels are embedded.
 */
function paintMaleniaAtlas(layout) {
    const canvas=document.createElement('canvas');canvas.width=layout.width;canvas.height=layout.height;
    const atlasCtx=canvas.getContext('2d');atlasCtx.imageSmoothingEnabled=false;
    const palettes={
        gold:['#3d252c','#794837','#b78243','#ddb563','#ffeaa3'],
        engraved_gold:['#36222b','#734432','#b08041','#e2b865','#ffeda8'],
        helmet_gold:['#38232b','#764a34','#b88948','#e0b865','#fff0b3'],
        feather_gold:['#44382e','#766045','#a28a5c','#c6b184','#e0cfa5'],
        wing_gold:['#39242b','#784b33','#b58344','#e2ba6d','#fff0b5'],
        wing_rim_gold:['#45272c','#814f36','#be8d48','#ebc775','#fff1b3'],
        gold_edge:['#492c30','#885437','#c09047','#e7bf6f','#fff1b3'],
        joint:['#241d28','#3e3035','#5f4536','#946437','#c89550'],
        blade:['#393d3c','#62675f','#95988a','#c7caba','#ececdc'],
        cloth:['#372b2a','#594638','#847055','#b39770','#d6bd8f'],
        pleated_cloth:['#30282a','#584536','#81694d','#ab895d','#cfb37c'],
        dark_cloth:['#171a1e','#282b30','#3c4046','#555a61','#767a7e'],
        chain:['#23272c','#42484f','#707982','#9aa09d','#d9d8ce'],
        cloth_edge:['#402832','#745039','#a77c4b','#d5a967','#edcf90'],
        mail:['#28232d','#45414a','#696869','#9a917e','#d9c69a'],
        leather:['#251f1d','#3b2c26','#5b4030','#806044','#a78861'],
        burgundy:['#281521','#551b2c','#862535','#b54040','#d56b4d'],
        cape_hem:['#281522','#541b2d','#842335','#af3b3e','#d4684b'],
        bract:['#391f30','#742739','#b44840','#e87e50','#f5cd84'],
        fur:['#443039','#79554a','#ad8966','#dec59b','#fff0c8'],
        hair:['#361a29','#70222c','#a8382e','#d46236','#f7a25e'],
        hair_dark:['#2e1827','#581c29','#8d2b2b','#bc4830','#e97b44'],
        skin:['#6e4f51','#9b7265','#c1977b','#dfbd9a','#f5dfba'],
        skin_rot:['#5f3b43','#90615a','#ba917d','#d6b79b','#efdab6'],
        rot_skin:['#482331','#8c423e','#b5745b','#d5a982','#ebca9b'],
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
    // Shallow scrolls on the side faces of the prosthesis.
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
        if(f.profile==='bract'){
            const t=f.label.startsWith('hip')?1-y:y;
            return Math.abs(x-.5)<Math.min(.51,.27+t*.84,.045+(1-t)*.75);
        }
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
    // Warm planes on the cheekbones, cooler shadows beneath the fringe.
    const face=[
        'vvaaavvvvv','vaabbaavvv','varbbcbaar','arrraabrrs',
        'rsrhabrrrs','sddsaasdds','arrahbarrs','vrhbcbbhra',
        'vabbahbbav','vaabmmbaav','vvaabbaavv'
    ];
    const complexion={v:'#93665d',a:'#b68670',b:'#d7ae8d',c:'#efd1a4',h:'#ca8462',
        r:'#a65040',s:'#7b3435',d:'#46232c',m:'#a35a50'};
    // Each row follows a native five or six pixel wide limb. The lit
    // ridges, joint folds and irregular patches end on different rows.
    const limbTones={
        left_shoulder:['223332','234443','345543','345544','233443','223332'],
        left_upper_arm:['33332','34442','34543','34553','34443','23443','23332','32332','22212'],
        left_forearm:['22232','23343','34443','34554','34543','34443','33443',
                       '23343','23444','33454','34443','23343','22332','12222'],
        upper_thigh:['122222','233322','233443','344543','345544','334543','234443','223332'],
        lower_thigh:['33332','34443','34543','34554','33454','33443','23433','23332','23442','34443','23332'],
        knee:['22332','33443','23332','12222'],
        calf:['122232','233332','234443','345443','345543','344543','334443','233443','223332','223322'],
        shin:['22332','33443','34453','34553','34543','34443','23443','23343',
              '23443','34443','33433','23432','22332','22232','12112']
    };
    const lesions={
        left_shoulder:['.rra..','rssr..','rs.h..','hr....','.rr...','..r...'],
        left_upper_arm:['..rr.','.rs..','.sh..','r....','.....','...ra','..rr.','..h..','.....'],
        left_forearm:['.rssa','.rsr.','..rr.','...h.','.....','.r...','hr...','r....'],
        upper_thigh:['rrssh.','.rrsr.','..rh..','..r...'],
        lower_thigh:['.rsr.','..sh.','..rr.','...h.'],
        calf:['..rh..','..hr..'],
        shin:['.....','.....','.....','.....','...h.','..a..']
    };
    const partedHair=['223443322','234554432','344343453','345323543',
                      '353213443','243223343','234432432','223332332'];
    // Broken raised edges and paired feather barbs. The arm lies along X
    // in the bind pose. Wrap the highlights onto its exposed upper plane.
    const plateTones={
        pauldron_shield:['334554332','455665432','532234542','421543153',
                         '314432142','323212432','242113321','123432211'],
        upper_arm_plate:['4334455543243','5256654433154','4143322344143',
                         '3134321323122','2141222322132','3223332221321'],
        forearm_plate:['4323344554433334324','5255544566544453215','4143423443323432214',
                       '3122342133321213213','2233333222223332122'],
        upper_thigh:['1122211','2334432','2345543','2346553','2234543',
                     '2323432','3343432','1244321','2111122','3445543'],
        lower_thigh:['123332','223443','234554','234654','234543','223443','232343',
                     '232233','123342','124432','212212','345543','112211'],
        calf:['11221','33443','24554','23453','23443','22232','34443','12112'],
        shin:['3443','1221','2453','2464','2354','3243','3423','2332','2342','2342',
              '2232','3443','1121']
    };
    function platePixel(f,p){
        const rows=plateTones[f.label];
        if(!rows || (f.face!=='north' && f.face!=='south'))return;
        const col=Math.floor(p[0]*rows[0].length);
        const row=Math.floor((1-p[1])*rows.length);
        const tone=Number(rows[row][col]);
        return (f.face==='south'?Math.min(5,tone):tone)/1.5;
    }
    function limbPixel(f,x,y,w,h){
        const rows=limbTones[f.label];
        if(!rows || f.face==='up' || f.face==='down')return;
        const side=f.face==='east'||f.face==='west';
        const col=Math.floor((x+.5)*rows[0].length/w);
        const row=Math.floor((y+.5)*rows.length/h);
        const sx=f.face==='south'||f.face==='east'?rows[0].length-1-col:col;
        const tone=Number(rows[row][sx]);
        // Rotate the scar around the limb instead of stamping it on every face.
        const mark=lesions[f.label]?.[row]?.[sx+(side?2:0)];
        return {tone,mark};
    }
    // Half of the paired wing embroidery, one six-texel repeat per pleat.
    const plume=[
        '.........t....', '...g.....ot...', '....gt....gt..', '....oggt..ogt.',
        '.....bgtgt.ogt', '...t...btgt.ot', '....gt...ogt.g', '.....tgt..btgt',
        '......bgt..bgt', '.....t..tg..ot', '......tg.og..g', '.......tgt.t.t',
        '........btg.ot', '..........ot.g', '...........tgt', '............bg',
        '.............g', '............tg', '...........t.o', '............t.',
    ];
    const silk=['#652735','#85382d','#ad5931','#cf8645','#eab665','#ffe093'];
    // Adjacent six-pixel panels overlap by one pixel. Use the same cloth
    // coordinate on both sides of a seam, including the gold embroidery.
    function capeFold(along,y){
        const dx=along-12.5;
        const drift=Math.sin(y*.16+dx*.2)*.6+Math.sin(y*.31-dx*.3)*.32;
        const roll=fract((along+drift+dx*Math.max(0,17-y)*.014)/5.2);
        let light=roll<.17?1.05:roll<.37?1.65:roll<.75?2.1:roll<.91?2.55:1.8;
        if(y<15-Math.abs(dx)*.72)light-=.65;
        if(Math.sin(y*.32-Math.abs(dx)*.42)>.42)light+=.42;
        if(y>35 && roll>.41 && roll<.79)light+=.30;
        return light;
    }
    function accent(f,x,y,w,h) {
        if(f.label==='face' && f.material==='skin_rot' && f.face==='north'){
            const row=face[Math.floor((y+.5)*face.length/h)];
            return complexion[row[Math.floor((x+.5)*row.length/w)]];
        }
        if(f.label==='jaw'&&f.material==='skin_rot'&&f.face==='north'){
            return complexion[(y===0?'vaabbaav':'vvaaaavv')[x]];
        }
        if(f.label==='mantle_brooch'||f.label==='belt_clasp'){
            const dx=Math.abs(2*x+1-w),dy=Math.abs(2*y+1-h);
            if(f.face==='north'){
                if(Math.max(dx,dy)<2)return y<h/2?'#e56542':'#922331';
                return dx+dy<=4?(y<h/2?'#fff0af':'#e5ad58'):'#793b2f';
            }
        }
        if(f.material==='cape_hem' && (f.face==='south'||f.face==='north')){
            const hem=h-y-1;
            const center=Math.abs(2*x+1-w);
            const pleat=Number(f.label.slice(-1));
            const along=pleat*5+(f.face==='south'?w-1-x:x);
            const light=capeFold(along,y);
            const gleam=light<1.38?-1:light>2.48?1:0;
            if(f.face==='south' && plume[y-17]){
                const thread=plume[y-17][Math.min(along,25-along)+1];
                if(thread!=='.')return silk['botg'.indexOf(thread)+1+gleam];
            }
            if(along===0 || along===25)return silk[3+gleam];
            if(hem===1 || hem===5+Math.floor(center/2))return silk[3+gleam];
            if(hem===2 || hem===4+Math.floor(center/2))return '#491526';
            if(center<2 && (hem===9 || hem===10))return silk[hem===10?5:3];
        }
        if(f.face==='north' && f.material==='cloth' && f.label.includes('__chest_')){
            const [px,py]=facePoint(f,(x+.5)/w,(y+.5)/h);
            const line=py-28.2-Math.abs(px)*.72;
            if(line>0&&line<=.45)return '#5b3b32';
            if(line>.45&&line<=.92)return '#c5a069';
        }
        if(f.label==='overskirt_fold' && f.face==='north' && h>=4){
            if(y===0)return '#5c4534';
            if(y===h-1)return '#b59162';
        }
    }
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
        const scars=[];
        for(let y=0;y<h;y++)for(let x=0;x<w;x++){
            const u=(x+.5)/w,v=(y+.5)/h,material=f.material;
            let index=2;
            if(material.includes('gold')||material==='blade'){
                index=u<.15?1:u<.70?2:3;
                if(x===w-1||y===0)index=3;
                if(x===0||y===h-1)index=1;
                if(material==='gold'||material==='engraved_gold'||material==='gold_edge'){
                    const p=profilePoint(f,u,v),axis=f.size.indexOf(Math.max(...f.size));
                    const normal={north:2,south:2,east:0,west:0,up:1,down:1}[f.face];
                    const along=p[axis],span=f.size[axis];
                    const across=normal===axis?u:p[3-axis-normal];
                    const glint=Math.sin(along*8+across*2);
                    index=across<.16?.95:across<.53?1.95:across<.79?2.75:1.65;
                    if(glint>.58)index+=.55;
                    if(glint<-.72)index-=.45;
                    if(along>.91)index=across>.4?3.25:2.45;
                    else if(along>.81)index=.90;
                    if(material==='gold_edge')index=1.35+1.55*Math.sin(Math.PI*across)+.5*glint;
                    const plate=platePixel(f,p);
                    if(plate!==undefined)index=plate;
                    else if(material==='engraved_gold'&&Math.max(w,h)>=7&&span>1.8&&normal!==axis){
                        const ornamentX=(across-.48)*2.25,ornamentY=along*4;
                        const line=engravedDistance(ornamentX,ornamentY);
                        const recess=engravedDistance(ornamentX-.13,ornamentY+.15);
                        if(line<.16)index+=.78;
                        else if(recess<.23)index-=.66;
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
                    index=1.20+across*.65+along*.95;
                    if(across<edge+.08)index=along>.51?3.7:3.05;
                    if(trailing>.06&&feather%1<.20)index=.88;
                    else if(trailing>.06&&feather%1<.42)index=2.65+along*.90;
                    if(f.profile==='covert')index+=.2;
                }
                if(material==='wing_rim_gold')index=2.45+.75*Math.sin(u*Math.PI)+.3*(1-v);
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
                    index=1.35+1.05*Math.max(0,normal[1])+.38*Math.abs(normal[2]);
                    // The rear crest continues around the faceted shell. Use
                    // arc length so each bevel keeps its width at the seams.
                    const back=Math.PI*3.55-arc;
                    const rib=back+Math.abs(height-1.1)*.82;
                    if(back<4.7 && height>.32){
                        if(rib<1.6)index=2.72;
                        else if(rib<2.1)index=1.2;
                        else if(rib<2.65)index=3.18;
                        else if(rib<3.25)index=1.55;
                        if(back<.35)index=height<2.95?3.6:2.65;
                    }
                    if(height>-.60&&height<-.12)index=.55;
                    if(height>=-.12&&height<.35)index=arc<3.6||back<1.5?3.7:2.95;
                    if(height<-.6 && f.label.startsWith('helm_lower_rim_')){
                        const stripe=back+height*.35;
                        index=stripe<.35?2.45:stripe<1.1?1.85:stripe<1.7?2.85:stripe<2.45?1.45:1.95;
                        if(height<-1.40)index-=.68;
                    }
                    if(height>2.6 && arc<2.6 && Math.abs(arc+height*.54-2.65)<.41)index+=.66;
                    if(arc<.26&&height>-.55&&height<3.9)index=3.65;
                    else if(arc<.52&&height>-.55&&height<3.9)index=.85;
                    const motif=Math.abs(arc-2.35)+Math.abs(height-1.85)*.85;
                    if(height>.55&&height<3.1&&arc>.8&&arc<4.2){
                        if(motif>.93&&motif<1.20)index=1.05;
                        else if(motif>.66&&motif<.93)index=2.85;
                    }
                    if(f.label==='helm_crown_plate')index=Math.abs(p[0])<.15?2:3;
                    if(f.label.startsWith('faceted_visor_')||f.label.startsWith('helmet_cheek_')){
                        if(height<-.60)index=arc<.7?2.65:arc<1.4?1.9:1.2;
                        if(height<-1.1&&height>-2.15&&arc<.68)index+=.67;
                        if(height<-.60&&Math.abs(arc-1.65-height*.34)<.22)index=3.25;
                    }
                }
                if(material==='blade'){
                    const p=profilePoint(f,u,v);
                    index=p[1]<.16?3.9:p[1]<.31?3.05:p[1]<.70?1.65:1.05;
                    if(f.face==='down')index=3.9;
                    if(f.face==='up')index=1.45;
                }
            }else if(material==='bract'){
                const [x,y]=profilePoint(f,u,v);
                const tip=f.label.startsWith('hip')?1-y:y;
                const vein=Math.abs(x-.5);
                index=tip>.74?3.3:vein<.14?2.45:vein>.31?1.25:1.85;
                if(tip<.28)index-=.85;
            }else if(material==='hair'||material==='hair_dark'){
                const p=profilePoint(f,u,v),along=(f.strand_offset||0)/2+(1-p[1])*f.size[1];
                const across=f.face==='east'||f.face==='west'?p[2]:p[0];
                // Offset each highlight by lock, maintaining one rhythm
                // across all the animated segments of the same lock.
                const lane=Number(f.label.match(/^(?:back_lock_|face_lock_-?1_|fringe_)(\d+)/)?.[1]||0);
                const wave=Math.sin(along*.47+lane*1.65);
                const strand=across+.14*wave;
                const flash=Math.sin(along*.69-lane*.83-.65+across);
                index=strand<.22?1.12:strand<.44?1.83:strand<.79?2.52:1.92;
                if(flash>.38 && strand>.34)index+=flash>.86?.93:.54;
                if(flash<-.60)index-=.4;
                if(along<1.7 && f.label.startsWith('back_lock_'))index-=.55;
                if(along>11+wave)index-=.42;
                if(f.label==='hair_underlayer')index-=.5;
                if(f.label==='hair_crown'){
                    const row=partedHair[Math.floor(v*partedHair.length)];
                    index=Number(row[Math.floor(u*row.length)])/1.5;
                }
            }else if(material==='cloth'||material==='pleated_cloth'||material==='dark_cloth'){
                const p=facePoint(f,u,v),local=profilePoint(f,u,v);
                const torso=f.label.includes('__chest_')||f.label.includes('__abdomen_');
                // Shared rest-space coordinates carry folds across the small
                // torso/waist skin pieces instead of restarting on every island.
                const phase=torso?Math.abs(p[0])*.30+p[1]*.19:p[0]*.38+p[2]*.15+.045*Math.sin(p[1]*.4);
                const fold=fract(phase);
                index=fold<.16?1.35:fold<.37?1.75:fold<.74?2.15:2.60;
                if(material==='dark_cloth'){
                    const nap=noise(p,[1.1,2.8,1.1],763);
                    index+=nap<.32?-.75:nap>.63?.15:-.32;
                }
                if(f.label.startsWith('shoulder_sleeve_fold'))index=local[0]<.24?1.5:local[0]<.80?2.25:2.75;
                if(f.label==='overskirt_fold'){
                    if(local[1]<.13)index=2.55;
                    else if(local[1]<.25)index=1.65;
                }
            }else if(material==='burgundy'||material==='cape_hem'){
                const p=facePoint(f,u,v),local=profilePoint(f,u,v);
                if(material==='burgundy'){
                    const fold=fract(p[0]*.32+p[1]*.14+.06*Math.sin(p[0]*.67));
                    index=fold<.19?1.1:fold<.45?1.72:fold<.84?2.38:2.92;
                    const border=Math.min(local[1],1-local[1]);
                    if(border<.07)index=2.7;
                    else if(border<.13)index=1.4;
                }else{
                    const across=Number(f.label.slice(-1))*5+Math.floor(local[0]*6);
                    index=capeFold(across,Math.floor((1-local[1])*h));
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
                const tuft=fract((p[0]+p[2])*.65+.21*Math.sin(p[1]*1.6));
                index=tuft<.20?1.85:tuft<.55?2.7:3.25;
                if(local[1]<.28)index-=.80;
                if(local[1]>.73)index+=.40;
            }else if(material==='skin'||material==='skin_rot'||material==='rot_skin'||material==='rot'){
                const point=facePoint(f,u,v);
                const limb=limbPixel(f,x,y,w,h);
                // Shared model coordinates keep the colours continuous across
                // the narrow torso strips, even when the waist bends.
                const warmth=noise(point,[1.05,1.65,1.05],503);
                index=limb?limb.tone/1.5:2.48;
                index+=warmth>.65?.36:warmth<.34?-.38:0;
                if(material==='skin_rot' && limb?.mark && limb.mark!=='.'){
                    scars[y*w+x]=rgb(complexion[limb.mark]);
                }
                if(!limb && (f.label==='face'||f.label.includes('__neck_'))){
                    index-=Math.abs(point[0])>1.45?.52:.16;
                }
                if(material!=='skin' && !limb){
                    const mottling=noise(point,[1.4,2.2,1.4],503),broad=noise(point,[2.5,3.8,2.5],917);
                    if(material==='rot'){
                        index=.85+mottling*2.15;
                        if(f.label==='left_cuff' && h===2)index+=x===2?.7:x===0||x===w-2?-.5:0;
                    }
                    else {
                        const patch=clamp((broad-(material==='rot_skin'?.36:.44))*4.5,0,1);
                        index-=patch*(.70+mottling*.80);
                        if(patch>.32&&mottling>.60)index+=.42;
                        if(patch>.28&&Math.sin(point[0]*1.7+Math.sin(point[1]*.8)+point[2]*1.2)>.96)index-=.45;
                    }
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
        const skin=material.includes('skin')||material==='rot';
        const shade={north:1,south:.91,east:.94,west:1.01,up:1.05,down:.80}[f.face];
        for(let y=0;y<h;y++)for(let x=0;x<w;x++){
            if(!helmet&&f.profile&&!profileInside(f,profilePoint(f,(x+.5)/w,(y+.5)/h)))continue;
            const link=(y+(f.strand_offset||0))%10;
            if(material==='chain'&&link>=3&&link<=6&&x>=2&&x<w-2)continue;
            const base=tones[y*w+x],point=facePoint(f,(x+.5)/w,(y+.5)/h);
            const patch=noise(point,hair?[1.1,4.8,1.1]:skin?[1.5,2.8,1.5]:[2.0,3.5,2.0],19783);
            const variation=patch>.68?.28:patch<.30?-.28:0;
            const step=clamp(Math.round((base+variation)*1.5),0,6);
            const pigment=scars[y*w+x]||ramp[step];
            const c=pigment.map(n=>clamp(Math.round(n*shade),0,255));
            ctx.fillStyle=accent(f,x,y,w,h) || `rgb(${c.join(',')})`;
            ctx.fillRect(paintX+x,paintY+y,1,1);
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
