const get=id=>document.getElementById(id);
let region='tower', current='01', mode='plan', extras=true;
function pressed(button,condition){button.setAttribute('aria-pressed',String(condition))}
function display(follow=true){
 const a=atlas[region], stops=extras?a.stops:a.stops.slice(0,a.count);
 const i=stops.findIndex(s=>s[0]===current);
 const [id,u,v,y,title,observation,decision,reward,safe]=stops[i];
 document.body.dataset.region=region;
 for(let type of ['mode','region']){
  for(let b of document.querySelectorAll('[data-'+type+']'))pressed(b,b.dataset[type]===(type==='mode'?mode:region));
 }
 pressed(get('extras'),extras);
 get('which').textContent=a.name+'　/　'+(i>=a.count?'支线':safe?'休息点':'主线');
 get('index').textContent=a.prefix+id;
 get('title').textContent=title;
 const inset=region==='tree'&&id==='01';
 get('coord').textContent='X '+(u-480-(inset?2048:0))+'　 Y '+y+'　 Z '+(v-384);
 get('copy').innerHTML='<h3>先看见什么</h3><p>'+observation+'</p><h3>走法与选择</h3><p>'+decision+'</p><h3>回报与后续</h3><p>'+reward+'</p>';
 get('story').textContent=a.story;
 get('guards').textContent=a.guards[i];
 get('enemy').href=region+'-encounters.md';
 if(get('art').dataset.loaded!==region){
  get('art').dataset.loaded=region;
  const art=region==='tower'?
   [['city','南门眺望 · 市井、舞台与沼上密殿'],['tower','行人视角 · 从暗巷寻找白塔'],['tower-mobs','井甲虫、挑担卒、铜梭祭手、执梁卫']]:
   [['tree','枝头远眺 · 圣树镇与四桥亭'],['rampart','环城露台 · 街底、正桥与高路'],['tree-mobs','剪烛人、风铃花、撑杆卫、负钟卫长']];
  get('art').innerHTML=art.map(([file,title])=>'<button><img loading="lazy" src="'+file+'.png" alt="'+title+'"><span>'+title+'</span></button>').join('');
 }
 get('stats').innerHTML=a.stats.map(str=>'<span>'+str+'</span>').join('');
 get('jump').replaceChildren(...stops.map(([id,,,,title])=>new Option(id+'　'+title,id,false,id===current)));
 get('note').textContent=mode==='plan'?'北朝上 · 每格网 64 方块 · 虚实线交叉不代表连通'+(region==='tree'?' · 雪镇为插图':''):'按首访顺序展开 · Y 为脚底标高 · 水平间距不表示长度';
 get('map').innerHTML=plate(region,mode,extras,current);
 if(follow){
  const box=get('sheet'),pt=box.querySelector('[data-id="'+current+'"]');
  let b=box.getBoundingClientRect(),p=pt.getBoundingClientRect();
  if(p.left<b.left+12||p.right>b.right-12)box.scrollLeft+=(p.left+p.right-b.left-b.right)/2;
  if(p.top<b.top+12||p.bottom>b.bottom-12)box.scrollTop+=(p.top+p.bottom-b.top-b.bottom)/2;
 }
}
function select(id=current){
 current=id;
 if(isNaN(+id))extras=true;
 const hash='#'+region+'-'+current+(mode==='profile'?'-profile':'');
 if(location.hash!==hash)location.hash=hash;
 else display();
}
function read(){
 const [,site,id,view]=location.hash.match(/^#(tree|tower)-([A-F]|\d\d)(-profile)?$/)||[];
 region=site||'tower';
 current=atlas[region].stops.some(s=>s[0]===id)?id:'01';
 if(isNaN(+current))extras=true;
 mode=view?'profile':'plan';
 display();
}
function step(n){
 const options=get('jump').options;
 select(options[(get('jump').selectedIndex+n+options.length)%options.length].value);
}
for(let button of document.querySelectorAll('button[data-region]'))button.onclick=()=>{
 if(region!==button.dataset.region){region=button.dataset.region;select('01')}
};
for(let button of document.querySelectorAll('button[data-mode]'))button.onclick=()=>{mode=button.dataset.mode;select()};
get('extras').onclick=()=>{extras=!extras;select(!extras&&isNaN(+current)?'01':current)};
get('zoom').onclick=()=>{
 const big=get('sheet').classList.toggle('big');
 pressed(get('zoom'),big);get('zoom').textContent=big?'缩小':'放大';display();
};
get('prev').onclick=()=>step(-1);
get('next').onclick=()=>step(1);
get('jump').onchange=e=>select(e.target.value);
get('map').onclick=e=>{
 let stop=e.target.closest('[data-id]');
 if(stop)select(stop.dataset.id);
};
document.addEventListener('keydown',e=>{
 if(get('viewer').open||e.altKey||e.ctrlKey||e.metaKey||e.target.tagName==='SELECT')return;
 if(e.key==='ArrowRight'||e.key==='ArrowLeft'){e.preventDefault();step(e.key==='ArrowRight'?1:-1)}
 if((e.key==='Enter'||e.key===' ')&&e.target.dataset.id){e.preventDefault();select(e.target.dataset.id)}
});
get('art').onclick=e=>{
 const img=e.target.closest('button')?.querySelector('img');
 if(!img)return;
 const viewer=get('viewer');
 viewer.querySelector('img').src=img.src;
 viewer.querySelector('img').alt=img.alt;
 viewer.querySelector('p').textContent='概念图　/　'+img.alt;
 viewer.showModal();
};
get('close').onclick=()=>get('viewer').close();
window.addEventListener('hashchange',read);
read();
