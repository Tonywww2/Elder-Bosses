/* Local-only preview of the exact editor-space cubes and keyframes. */
(() => {
'use strict';
const data=window.MALENIA_STUDY, T=THREE, canvas=document.querySelector('#viewport'), stage=document.querySelector('#stage');
const renderer=new T.WebGLRenderer({canvas,antialias:true,alpha:true,preserveDrawingBuffer:true});
renderer.setPixelRatio(Math.min(devicePixelRatio,2));renderer.outputColorSpace=T.SRGBColorSpace;
renderer.shadowMap.enabled=true;renderer.shadowMap.type=T.PCFSoftShadowMap;
const scene=new T.Scene(),camera=new T.OrthographicCamera(-40,40,40,-40,.1,600);
scene.add(new T.HemisphereLight(0xf2eadb,0x727b7c,2));
function light(color,power,pos){const l=new T.DirectionalLight(color,power);l.position.set(...pos);scene.add(l);return l;}
const key=light(0xffedcf,2.1,[-35,70,-55]);key.castShadow=true;key.shadow.mapSize.set(2048,2048);
Object.assign(key.shadow.camera,{left:-70,right:70,top:80,bottom:-50,near:.1,far:200});key.shadow.bias=-.00015;
light(0x91b9c7,.8,[35,32,-5]);light(0xf1aa73,1.5,[-6,48,40]);
const ground=new T.Mesh(new T.CylinderGeometry(34,35,1.2,64),new T.MeshStandardMaterial({color:0x353c3d,roughness:1}));
ground.position.y=-.7;ground.receiveShadow=true;scene.add(ground);
const rim=new T.Mesh(new T.TorusGeometry(33.7,.09,4,96),new T.MeshBasicMaterial({color:0x786d52}));rim.rotation.x=Math.PI/2;rim.position.y=-.04;scene.add(rim);
const model=new T.Group();scene.add(model);
const texture=new T.TextureLoader().load(data.texture,()=>{document.querySelector('#status').textContent='模型与 5 个动作已加载';render();});
texture.magFilter=T.NearestFilter;texture.minFilter=T.NearestFilter;texture.generateMipmaps=false;texture.colorSpace=T.SRGBColorSpace;
const painted=new T.MeshLambertMaterial({map:texture}),grey=new T.MeshLambertMaterial({color:0xadaba0});
const boneMap={},meshes=[];
const radians=v=>v.map(x=>x*Math.PI/180);
for(const b of data.bones){const g=new T.Group();g.name=b.name;const parent=data.bones.find(x=>x.name===b.parent);g.position.fromArray(b.pivot.map((x,i)=>x-(parent?.pivot[i]??0)));g.rotation.set(...radians(b.rotation),'ZYX');(b.parent?boneMap[b.parent]:model).add(g);boneMap[b.name]=g;}
for(const c of data.cubes){
  const b=data.bones.find(x=>x.name===c.bone),g=new T.Group();g.position.fromArray(c.pivot.map((x,i)=>x-b.pivot[i]));g.rotation.set(...radians(c.rotation),'ZYX');boneMap[c.bone].add(g);
  const geo=new T.BoxGeometry(...c.size),uv=geo.attributes.uv;
  ['east','west','up','down','south','north'].forEach((face,index)=>{
    const [x1,y1,x2,y2]=c.faces[face],u1=x1/data.atlas,u2=x2/data.atlas,v1=1-y1/data.atlas,v2=1-y2/data.atlas;
    const coords=[[u1,v1],[u2,v1],[u1,v2],[u2,v2]];
    coords.forEach((pair,i)=>uv.setXY(index*4+i,...pair));
  });
  const m=new T.Mesh(geo,painted);m.name=c.name;m.position.fromArray(c.at.map((x,i)=>x+c.size[i]/2-c.pivot[i]));m.castShadow=true;m.receiveShadow=true;g.add(m);meshes.push(m);
}
document.querySelector('#cube-count').textContent=data.cubes.length;document.querySelector('#bone-count').textContent=data.bones.length;
let current='idle',time=0,playing=true,speed=1,spin=false,gray=false,theta=.47,phi=1.38,distance=110,target=new T.Vector3(0,26,0),last=performance.now();
const timeline=document.querySelector('#timeline'),play=document.querySelector('#play');
function sample(keys,t){const entries=Object.entries(keys).map(([x,v])=>[+x,v]);if(t<=entries[0][0])return entries[0][1];for(let i=1;i<entries.length;i++){if(t<=entries[i][0]){const [p,a]=entries[i-1],[q,b]=entries[i],f=(t-p)/(q-p);return a.map((v,k)=>v+(b[k]-v)*f);}}return entries.at(-1)[1];}
function pose(name,t){
  const anim=data.animations[name];
  for(const b of data.bones){const g=boneMap[b.name],parent=data.bones.find(x=>x.name===b.parent),channels=anim?.bones[b.name],rotation=channels?.rotation?sample(channels.rotation,t):[0,0,0],position=channels?.position?sample(channels.position,t):[0,0,0];g.rotation.set(...radians(b.rotation.map((v,i)=>v+rotation[i])),'ZYX');g.position.fromArray(b.pivot.map((v,i)=>v-(parent?.pivot[i]??0)+position[i]));}
}
function setView(view){distance=110;target.set(0,26,0);phi=1.42;
  if(view==='hero'){theta=.47;phi=1.38;}if(view==='front')theta=0;if(view==='side')theta=Math.PI/2;if(view==='back')theta=Math.PI;
  if(view==='detail'){theta=.4;distance=50;target.set(1,40.5,0);phi=1.38;}
  document.querySelectorAll('[data-view]').forEach(x=>x.classList.toggle('active',x.dataset.view===view));
}
function render(){const w=stage.clientWidth,h=stage.clientHeight;if(canvas.width!==Math.floor(w*renderer.getPixelRatio())||canvas.height!==Math.floor(h*renderer.getPixelRatio()))renderer.setSize(w,h,false);camera.top=distance*.3;camera.bottom=-distance*.3;camera.left=-distance*.3*w/h;camera.right=distance*.3*w/h;camera.updateProjectionMatrix();camera.position.set(target.x+distance*Math.sin(theta)*Math.sin(phi),target.y+distance*Math.cos(phi),target.z-distance*Math.cos(theta)*Math.sin(phi));camera.lookAt(target);renderer.render(scene,camera);}
function tick(now){const dt=Math.min((now-last)/1000,.08);last=now;if(playing&&data.animations[current]){time+=dt*speed;const a=data.animations[current];if(time>a.length+(a.loop?0:.55))time=0;}if(spin)theta+=dt*.23;const length=data.animations[current]?.length??0,shown=Math.min(time,length);pose(current,shown);timeline.value=shown;document.querySelector('#time-label').textContent=shown.toFixed(2)+' / '+length.toFixed(2)+' s';render();requestAnimationFrame(tick);}
document.querySelector('#animation').onchange=e=>{current=e.target.value;time=0;timeline.max=data.animations[current]?.length??0;document.querySelector('#pose-name').textContent=e.target.selectedOptions[0].textContent;};
play.onclick=()=>{playing=!playing;play.textContent=playing?'暂停':'播放';};
document.querySelector('#speed').onchange=e=>speed=+e.target.value;
timeline.oninput=e=>{time=+e.target.value;playing=false;play.textContent='播放';};
document.querySelectorAll('[data-view]').forEach(b=>b.onclick=()=>setView(b.dataset.view));
document.querySelector('#turntable').onclick=e=>{spin=!spin;e.target.classList.toggle('active',spin);};
document.querySelector('#material').onclick=e=>{gray=!gray;meshes.forEach(m=>m.material=gray?grey:painted);e.target.textContent=gray?'切换贴图':'切换灰模';};
let drag=null;canvas.onpointerdown=e=>{drag={x:e.clientX,y:e.clientY,pan:e.button===2};canvas.setPointerCapture(e.pointerId);};canvas.onpointermove=e=>{if(!drag)return;let dx=e.clientX-drag.x,dy=e.clientY-drag.y;if(drag.pan){target.x-=dx*.045;target.y+=dy*.045;}else{theta-=dx*.008;phi=Math.max(.25,Math.min(Math.PI-.25,phi+dy*.006));}drag.x=e.clientX;drag.y=e.clientY;};canvas.onpointerup=()=>drag=null;canvas.oncontextmenu=e=>e.preventDefault();canvas.onwheel=e=>{e.preventDefault();distance=Math.max(28,Math.min(180,distance+e.deltaY*.06));};
async function saveSheet(motion){
  const status=document.querySelector('#status');status.textContent='正在生成预览图…';
  const sheet=document.createElement('canvas');sheet.width=1600;sheet.height=1000;const ctx=sheet.getContext('2d');ctx.fillStyle='#1c2326';ctx.fillRect(0,0,1600,1000);
  ctx.fillStyle='#c6ae79';ctx.font='16px Segoe UI';ctx.fillText('MALENIA  /  BLADE OF MIQUELLA',52,50);ctx.fillStyle='#e9e4d9';ctx.font='30px Microsoft YaHei';ctx.fillText(motion?'基础动作 · 单斩节奏':'米凯拉的利刃 · 马莲妮娅',52,94);
  const views=motion?[['PREPARE',.55],['ACCELERATE',.73],['FOLLOW THROUGH',.96]]:[['FRONT',0],['THREE QUARTER',.52],['BACK',Math.PI]];
  const r=new T.WebGLRenderer({antialias:true,alpha:true,preserveDrawingBuffer:true});r.setSize(520,790);r.outputColorSpace=T.SRGBColorSpace;r.shadowMap.enabled=true;r.shadowMap.type=T.PCFSoftShadowMap;
  const height=motion?87:68,cam=new T.OrthographicCamera(-height*520/790/2,height*520/790/2,height/2,-height/2,.1,600);const oldMaterials=meshes.map(m=>m.material);meshes.forEach(m=>m.material=painted);
  views.forEach(([label,value],i)=>{
    pose(motion?'slash':'idle',motion?value:0);const angle=motion ? .48 : value,dist=108;
    cam.position.set(Math.sin(angle)*dist,42,-Math.cos(angle)*dist);cam.lookAt(0,26,0);
    if(motion){
      scene.updateMatrixWorld(true);cam.updateMatrixWorld(true);
      const bounds=new T.Box3(),v=new T.Vector3();
      for(const m of meshes){const p=m.geometry.attributes.position;for(let j=0;j<p.count;j++){v.fromBufferAttribute(p,j).applyMatrix4(m.matrixWorld).applyMatrix4(cam.matrixWorldInverse);bounds.expandByPoint(v);}}
      const center=bounds.getCenter(new T.Vector3()),size=bounds.getSize(new T.Vector3()),half=Math.max(size.y,size.x*790/520)*.57;
      cam.left=-half*520/790;cam.right=half*520/790;cam.top=half;cam.bottom=-half;cam.updateProjectionMatrix();
      cam.position.add(new T.Vector3(1,0,0).applyQuaternion(cam.quaternion).multiplyScalar(center.x));
      cam.position.add(new T.Vector3(0,1,0).applyQuaternion(cam.quaternion).multiplyScalar(center.y));
    }
    r.render(scene,cam);ctx.drawImage(r.domElement,20+i*520,118);ctx.fillStyle='#b7b9ad';ctx.font='13px Segoe UI';ctx.fillText(label+(motion?'  /  '+value.toFixed(2)+' s':''),55+i*520,929);
  });
  ctx.fillStyle='#74817f';ctx.font='12px Segoe UI';ctx.fillText('ORIGINAL CUBE MODEL   ·   256 × 256 PIXEL ATLAS   ·   '+data.cubes.length+' CUBES   ·   5 BASIC ANIMATIONS   ·   NOT INTEGRATED',52,974);
  meshes.forEach((m,i)=>m.material=oldMaterials[i]);r.dispose();pose(current,time);
  const url=sheet.toDataURL('image/png'),name=motion?'motion-sheet.png':'model-sheet.png';
  try{if(location.protocol==='http:'){const result=await fetch('/capture/'+name,{method:'POST',headers:{'Content-Type':'image/png'},body:await(await fetch(url)).blob()});if(!result.ok)throw new Error('save');status.textContent='已保存：'+name;}else{const a=document.createElement('a');a.download=name;a.href=url;a.click();status.textContent='已导出：'+name;}}
  catch{const a=document.createElement('a');a.download=name;a.href=url;a.click();status.textContent='已导出：'+name;}
}
document.querySelector('#save').onclick=()=>saveSheet(false);document.querySelector('#save-motion').onclick=()=>saveSheet(true);
requestAnimationFrame(tick);
})();
