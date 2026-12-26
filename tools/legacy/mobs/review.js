'use strict';

// Offline orthographic contact sheets of exported resources, no client required.
// Run from the project root with node tools/legacy/mobs/review.js
const fs = require('node:fs');
const path = require('node:path');
const {inflateSync} = require('node:zlib');
const {facePoint} = require('../../shared/surface_style');
const {png} = require('./rig');
const {assets} = require('./build');
const out = path.resolve(__dirname,'../../../build/legacy/mobs');
const load = file => fs.readFileSync(path.join(assets,file));
const read = file => JSON.parse(load(file));
const pos = ([x,y,z]) => [-x,y,z];
const rot = ([x,y,z]) => [-x,-y,z];
const add = (a,b) => a.map((v,i)=>v+b[i]);
const sub = (a,b) => a.map((v,i)=>v-b[i]);
const rad = Math.PI/180;
const zero = [0,0,0];

// Unfiltered, one IDAT, RGB8 as emitted by rig.png.
function atlas(id,w) {
    const bytes=load('textures/entity/region/'+id+'.png');
    const data=inflateSync(bytes.subarray(41,41+bytes.readUInt32BE(33)));
    if(data.length!==(w*3+1)*w) throw Error('Atlas resolution mismatch '+id);
    return (x,y)=>data.readUIntBE(y*(w*3+1)+x*3+1,3);
}

function sample(track,tick,fallback=zero) {
    if (!track) return fallback;
    const keys = Object.entries(track).map(([t,v])=>[Number(t)*20,v]);
    const i=keys.findIndex(([time])=>time>=tick);
    if (i===0) return keys[0][1];
    if (i<0) return keys.at(-1)[1];
    const [t0,v0]=keys[i-1], [t1,v1]=keys[i];
    return v0.map((x,j)=>x+(v1[j]-x)*(tick-t0)/(t1-t0));
}

function pose(id,action,tick,azimuth,elevation) {
    const {description,bones}=read('geo/region/'+id+'.geo.json')['minecraft:geometry'][0];
    const clip=read('animations/region/'+id+'.animation.json').animations[action];
    const colour=atlas(id,description.texture_width);
    const sa=Math.sin(azimuth*rad), ca=Math.cos(azimuth*rad);
    const se=Math.sin(elevation*rad), ce=Math.cos(elevation*rad);
    let minX=Infinity,maxX=-Infinity,minY=Infinity,maxY=-Infinity;
    function project([x,y,z]) {
        const depth=-sa*x-ca*z;
        const h=-ca*x+sa*z, v=se*depth-ce*y;
        minX=Math.min(minX,h); maxX=Math.max(maxX,h);
        minY=Math.min(minY,v); maxY=Math.max(maxY,v);
        return [h,v,depth*ce+se*y];
    }
    const transforms = {}, faces=[];
    for (const bone of bones) {
        const pivot=pos(bone.pivot), track=clip.bones[bone.name] || {};
        const offset=add(pivot,pos(sample(track.position,tick)));
        const [a,b,c]=rot(add(bone.rotation||zero,sample(track.rotation,tick))).map(v=>v*rad);
        const scale=sample(track.scale,tick,[1,1,1]);
        const transform=transforms[bone.name]=point=>{
            let [x,y,z]=sub(point,pivot).map((x,i)=>x*scale[i]);
            [y,z]=[y*Math.cos(a)-z*Math.sin(a),y*Math.sin(a)+z*Math.cos(a)];
            [x,z]=[x*Math.cos(b)+z*Math.sin(b),z*Math.cos(b)-x*Math.sin(b)];
            [x,y]=[x*Math.cos(c)-y*Math.sin(c),y*Math.cos(c)+x*Math.sin(c)];
            const p=add([x,y,z],offset);
            return bone.parent ? transforms[bone.parent](p) : p;
        };
        for (const [index,cube] of (bone.cubes||[]).entries()) {
            const from=pos(cube.origin); from[0]-=cube.size[0];
            const shape={from,to:add(from,cube.size),origin:pos(cube.pivot||zero),rotation:rot(cube.rotation||zero)};
            for(const [side,{uv,uv_size}] of Object.entries(cube.uv)) {
                const vertex=(x,y)=>project(transform(facePoint(shape,side,x,y).point));
                const p=vertex(0,0), q=vertex(1,0), r=vertex(0,1); vertex(1,1);
                const [w,h]=uv_size.map(Math.abs), [u,v]=uv.map((x,i)=>Math.min(x,x+uv_size[i]));
                if (u<0 || v<0 || u+w>description.texture_width || v+h>description.texture_height) throw Error('Bad UV '+id);
                faces.push({p,q,r,w,h,u,v,bone:bone.name,part:bone.name+'#'+index});
            }
        }
    }
    return {faces,colour,minX,maxX,minY,maxY};
}

function rgb(red,green,blue) {
    const c = n=>Math.max(0,Math.min(255,Math.round(n)));
    return (c(red)<<16)|(c(green)<<8)|c(blue);
}

function draw(pose,scale,pixels,width,height,dx,dy) {
    const {faces,colour}=pose;
    const depth = new Float64Array(width*height).fill(-Infinity);
    const px = ([x,y,z]) => [x*scale+dx,y*scale+dy,z*scale];
    const owner = [], overlap = new Map();
    for(const {p,q,r,w,h,u,v,part} of faces) {
        const a=px(p);
        const [ux,uy,uz]=sub(px(q),a), [vx,vy,vz]=sub(px(r),a);
        const det=ux*vy-uy*vx;
        if (Math.abs(det)<.001) continue;
        const nx=(uy*vz-uz*vy)/det, ny=(uz*vx-ux*vz)/det;
        const light=.71+.63*Math.max(0,(-.62*nx-.84*ny+.58)/Math.hypot(nx,ny,1));
        const x0=Math.floor(a[0]+Math.min(ux,0)+Math.min(vx,0));
        const y0=Math.floor(a[1]+Math.min(uy,0)+Math.min(vy,0));
        const x1=Math.ceil(a[0]+Math.max(ux,0)+Math.max(vx,0));
        const y1=Math.ceil(a[1]+Math.max(uy,0)+Math.max(vy,0));
        for(let y=y0;y<y1;y++) for(let x=x0;x<x1;x++) {
            const s=x+.5-a[0],t=y+.5-a[1];
            const xx=(s*vy-t*vx)/det, yy=(t*ux-s*uy)/det;
            if (xx<0 || xx>=1 || yy<0 || yy>=1 || x<0 || y<0 || x>=width || y>=height) continue;
            const i=y*width+x, z=a[2]+xx*uz+yy*vz;
            if (Math.abs(z-depth[i])<1e-7 && owner[i]!==part)
                overlap.set(i,owner[i]+' / '+part);
            else if (z>depth[i]) overlap.delete(i);
            if (z < depth[i]) continue;
            owner[i]=part;
            depth[i]=z;
            const col=colour(u+Math.floor(xx*w),v+Math.floor(yy*h));
            pixels[i]=rgb((col>>>16)*light,((col>>>8)&255)*light,(col&255)*light);
        }
    }
    const ties = {};
    for (const pair of overlap.values()) ties[pair]=(ties[pair]||0)+1;
    return Object.keys(ties).filter(pair=>ties[pair]>8);
}

const shots = [
    ['well_beetle',16],['porter',18],['shuttle_priest',24],['beam_guard',22],['tile_crow',12],['bog_moth',10],
    ['storm_priest',28],['thunder_guard',27],['frost_guard',28],['wind_guard',30],['wood_beetle',16],['leaf_stitcher',14],
    ['wick_snipper',10],['chime_bloom',18],['pole_guard',16],['eave_archer',14],['bell_captain',28],['hollow_claw',32]
];
function compare(name,pixels,w,h,width,height) {
    const v1=path.join(out,'v1',name+'.png');
    if (!fs.existsSync(v1)) return;
    const bytes=fs.readFileSync(v1);
    if (bytes.readUInt32BE(16)!==width || bytes.readUInt32BE(20)!==height)
        throw Error('Incompatible baseline '+v1);
    const rgb8=inflateSync(bytes.subarray(41,41+bytes.readUInt32BE(33)));
    const result=new Uint32Array(width*height*2);
    for(let y=0;y<height;y++) for(let x=0;x<width;x++) {
        const column=Math.floor(x/w),row=Math.floor(y/h);
        const target=(2*row+Math.floor(column/3))*h*width+2*(column%3)*w+x%w+(y%h)*width;
        const border=x%w<2 || y%h<2;
        result[target]=border?0x101016:rgb8.readUIntBE(y*(width*3+1)+x*3+1,3);
        result[target+w]=border?0x101016:pixels[y*width+x];
    }
    fs.writeFileSync(path.join(out,'compare-'+name+'.png'),png(width,height*2,result));
}

function sheet(name,columns,views,scale) {
    const w=300,h=337,width=w*columns,height=h*Math.ceil(views.length/columns);
    const pixels = new Uint32Array(width*height).fill(0x292932);
    views.forEach((view,i)=>{
        const p=pose(...view);
        const k=Math.min(scale,(w-20)/(p.maxX-p.minX),(h-30)/(p.maxY-p.minY));
        const dx=(i%columns+.5)*w-(p.maxX+p.minX)*.5*k;
        const dy=(Math.floor(i/columns)+1)*h-15-p.maxY*k;
        const ties = draw(p,k,pixels,width,height,dx,dy);
        if (ties.length) console.warn(view[0],name,'coplanar faces',ties.join(', '));
    });
    fs.mkdirSync(out,{recursive:true});
    fs.writeFileSync(path.join(out,name+'.png'),png(width,height,pixels));
    if(columns===6) compare(name,pixels,w,h,width,height);
}
if (require.main===module) {
    const args=process.argv.slice(2);
    if(args.length) {
        const [id,action,...frames]=args;
        sheet(id+'-'+action,frames.length,frames.flatMap(t=>[33,86].map(yaw=>[id,action,+t,yaw,8]))
            .sort((a,b)=>a[3]-b[3]),10);
    } else {
        sheet('lineup',6,shots.map(([id])=>[id,'idle',0,28,12]),8);
        sheet('back',6,shots.map(([id])=>[id,'walk',6,211,15]),8);
        sheet('action',6,shots.map(([id,t])=>[id,/^(frost|wind|thunder)/.test(id)?'special':'attack',t,41,11]),8);
    }
}
module.exports = {pose};
