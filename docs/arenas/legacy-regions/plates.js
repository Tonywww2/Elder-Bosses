// 手绘分区轮廓和动线。所有标记从 stations.js 取位，装饰肌理不代表单栋房屋或可行走表面。
function plate(region,mode,extras,current){
 const city=region==='tower', area=atlas[region], profile=mode==='profile';
 const bg=city?'#191816':'#101a1c', ink=city?'#b69868':'#9ebdae';
 const fill=city?'#433829':'#283d39', light=city?'#62513b':'#425c54';
 const colors={main:city?'#f4cf87':'#bee5c8',branch:city?'#92cbe8':'#f2b08e',back:city?'#8dd9bb':'#8bc9ea',warp:'#e6add8'};
 const dash={main:'',branch:'9 6',back:'14 5 2 5',warp:'2 9'};
 let out='<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 960 768" role="group" aria-label="'+area.name+(profile?'展开剖面':'俯视图')+'">';
 function path(d,stroke,w=1,f='none',o=1,extra=''){
  out+='<path d="'+d+'" stroke="'+stroke+'" stroke-width="'+w+'" fill="'+f+'" opacity="'+o+'" '+extra+'/>';
 }
 function rect(x,z,w,h,f=fill,stroke=ink,o=1){
  out+='<rect x="'+x+'" y="'+z+'" width="'+w+'" height="'+h+'" fill="'+f+'" stroke="'+stroke+'" opacity="'+o+'"/>';
 }
 function circle(x,z,r,f,stroke=ink,w=1,o=1){
  out+='<circle cx="'+x+'" cy="'+z+'" r="'+r+'" fill="'+f+'" stroke="'+stroke+'" stroke-width="'+w+'" opacity="'+o+'"/>';
 }
 function label(x,z,str,size=16,color=ink,align='middle',o=1){
  out+='<text x="'+x+'" y="'+z+'" text-anchor="'+align+'" font-size="'+size+'" fill="'+color+'" opacity="'+o+'" style="paint-order:stroke;stroke:'+bg+';stroke-width:5;stroke-linejoin:round">'+str+'</text>';
 }
 function group(x,z,a=0){out+='<g transform="translate('+x+' '+z+') rotate('+a+')">'}
 function end(){out+='</g>'}
 // 两道包边表示城墙或树枝，内部间隔线区分人工横断面。
 function band(d,w,stone=true){
  path(d,ink,w+2,'none',.68);path(d,fill,w);
  path(d,light,w-6,'none',.7,stone?'stroke-dasharray="2 6"':'stroke-linecap="round"');
  if(!stone)path(d,ink,1,'none',.57);
 }
 function tower(x,z,r,n=12){
  circle(x,z,r,fill);circle(x,z,r*.83,'none',ink,1,.7);
  circle(x,z,r*.65,bg);
  for(let i=0;i<n;i++){
   group(x,z,i*360/n);
   rect(-2,-r-2,4,7,light,ink,.7);end();
  }
 }
 function block(x,z,w,h,a){
  group(x,z,a);rect(0,0,w,h,fill,ink,.65);
  rect(2,2,w-4,h-4,light,'none',.64);
  path('M1 1L'+w/2+' '+h*.28+'V'+h*.72+'L1 '+(h-1)+'M'+(w-1)+' 1L'+w/2+' '+h*.28+'M'+w/2+' '+h*.72+'L'+(w-1)+' '+(h-1),ink,.8,'none',.61);
  end();
 }
 function street(x,z,n,m,a=0,s=20){
  group(x,z,a);
  for(let j=0;j<m;j++)for(let i=0;i<n;i++)block(i*s,j*(s+6),s-3,s-1+(i+j)%4,0);
  end();
 }
 function forest(x,z,k){
  for(let i=0;i<k;i++){
   let a=i*2.4,r=8*Math.sqrt(i);
   let u=x+Math.sin(a)*r,v=z+Math.cos(a)*r;
   circle(u,v,9+i%8,fill,ink,.7,.47);
  }
 }
 function pool(x,z,w,h,tint){
  group(x,z);out+='<g transform="scale('+w+' '+h+')">';
  for(let i=0;i<3;i++)circle(0,0,1-i*.14,tint,ink,.012,.54);end();end();
 }
 function contour(x,z,w,h,a,n){
  group(x,z,a);
  for(let j=1;j<=n;j++){
   let d='';
   for(let i=0;i<100;i++){
    let t=i*Math.PI/50,r=1+.08*Math.sin(5*t)+.03*Math.sin(11*t+j*.1)+.023*Math.cos(21*t);
    d+=(i?'L':'M')+((w+j*7)*Math.cos(t)*r).toFixed(1)+' '+((h+j*6)*Math.sin(t)*r).toFixed(1);
   }
   path(d+'Z',ink,1,j===1?fill:'none',.19);
  }
  end();
 }
 rect(0,0,960,768,bg,'none');
 out+='<defs><pattern id="grid" width="64" height="64" patternUnits="userSpaceOnUse"><path d="M64 0H0V64" fill="none" stroke="'+ink+'" opacity=".18"/></pattern></defs>';
 rect(0,0,960,768,'url(#grid)','none');
 const points={};
 function py(y){return 662-1.14*(y+30)}
 area.stops.forEach(([id,x,z,y],i)=>{
  const alt=city?{A:175,B:471,C:556,D:763}:{A:89,B:168,C:700,D:481,E:828,F:900};
  points[id]=profile?[alt[id]??(52+i*53.5),py(y)]:[x,z];
 });
 function route(d,type='main'){
  if(type!=='main'&&type!=='warp'&&!extras)return;
  path(d,bg,8,'none',.93,'stroke-linejoin="round" stroke-linecap="round"');
  path(d,colors[type],type==='main'?4.6:3.5,'none',1,'stroke-linejoin="round" stroke-linecap="round" stroke-dasharray="'+dash[type]+'"');
 }
 function line(a,b,m='',type='main'){
  route('M'+points[a]+' '+m+' L'+points[b],type);
 }
 function compass(){
  group(897,64);path('M0 -24L-8 9 0 2 8 9Z',ink,1,ink);path('M0 -19V20',bg);
  label(0,35,'北',14);end();
  path('M822 722v7h96v-7M870 724v5',ink,2);
  label(870,714,'96 格',14);
 }
 function district(x,z,name){
  label(x,z,name,18,ink,'middle',.93);
 }
 function belurat(){
  contour(313,482,241,187,-18,8);contour(735,545,121,92,18,8);
  contour(304,244,204,160,-16,6);contour(601,170,126,134,0,8);
  path('M40 385L108 308 379 276 561 380 606 480 565 686 339 744 80 670Z',ink,2,fill,.4);
  // 下城水渠、染坊、台基与井下蓄水盆。
  band('M319 735V686H186L89 592V471L180 407H448L500 480V656L379 688H339V735',20);
  street(129,472,4,3,-9,20);street(120,586,3,2,8,21);street(217,590,3,3,0,21);
  street(250,470,3,2,11);street(236,529,2,2,-4,18);street(326,487,3,2,0,18);
  street(349,593,2,2,5,18);street(155,418,4,1,-4,24);
  street(390,504,4,2,0,18);street(284,396,3,2,0,23);
  path('M78 430L147 450V517L205 566H303V625L395 662', '#527373',11);
  path('M78 430L147 450V517L205 566H303V625L395 662', '#88aca9',2);
  band('M179 545H254M192 444H323M320 492V620M320 660V728',16);
  tower(320,704,25,8);tower(320,584,31);block(125,528,65,48,0);
  pool(434,625,77,66,'#545b33');rect(406,554,66,43);tower(420,444,58,16);
  band('M478 444H571L636 526H709L748 568',20);
  band('M388 683L579 660 656 619H737',12);
  tower(760,581,56);forest(760,577,28);block(783,488,38,61,9);
  path('M696 630Q766 664 826 608',ink,2);
  district(155,660,'贝 瑞 特');district(768,681,'东 岭');
  // 塔间广场与同一座螺旋塔内外的接点。
  band('M758 366H671L610 402 527 375H387L349 332H247L141 232',35);
  tower(699,380,42);tower(507,374,46);rect(306,288,88,83);tower(350,332,31);
  forest(348,322,14);band('M222 334H153V229',27);
  band('M128 255V298L87 342V424L252 477 315 487',11);
  tower(86,427,27);tower(153,215,77,20);
  band('M160 172L178 112 228 83 316 84 299 133 209 168',18);
  street(186,97,5,2,-9,21);street(254,139,4,1,-6,17);
  tower(288,94,33);band('M195 187H270L340 202 416 266H549L616 286V228',24);
  block(236,235,36,47,0);tower(341,202,39);
  block(412,240,69,57,0);tower(542,290,43);tower(616,282,27);
  district(394,67,'艾 尼 尔 · 伊 利 姆');
  // v14 轮廓与战斗圆。
  rect(530,26,172,206,fill,ink,.65);circle(616,131,72,bg,ink,1.6);
  circle(616,136,68,'none',ink,1,.72);band('M616 227V183',25);
  for(const x of [576,628]){block(x,48,30,35,0);rect(x+5,37,20,24,light)}
  district(809,146,'双 峰');path('M699 141H777',ink);
  compass();
  line('01','02','V647');line('02','03','H265L205 558');line('03','04','V505H192V470');
  line('04','05','L283 439H363');line('05','06','H571L636 526H709');line('06','07','','warp');
  line('07','08','H655L609 402');line('08','09','H415L380 332');line('09','10','H276');
  line('10','11','H153V292');line('11','12','L128 184 178 112 228 83');
  line('12','13','L298 133 184 186 270 187');line('13','14','L415 266');
  line('14','15','H497L520 290');line('15','16','H616');line('16','17');
  line('02','06','L260 620 260 673 300 682 390 685 579 660 656 619 736 619','branch');
  line('02','A','V617H368','branch');line('04','02','L294 469 320 492','back');
  line('03','02','H234L268 534H295','back');line('05','08','V398H483','back');
  line('10','B','L157 304 87 342','branch');line('B','C','L152 489 225 501 315 505 368 548','branch');
  line('B','11','L57 393V306L107 257','back');
  line('D','13','H306','back');route('M228 187L207 208 254 255','branch');
  label(320,744,'南门',16);label(320,623,'井市',15);label(110,595,'小祭坛',15);
  label(213,417,'染坊',16);label(421,485,'舞台',16);label(761,546,'封印树',16);
  label(700,349,'外墙',15);label(507,342,'第一塔',16);label(350,301,'金树庭',15);
  label(218,371,'长阶',16);label(151,260,'螺旋塔',16);label(289,58,'屋脊',15);
  label(342,174,'风门',15);label(447,235,'净身厅',15);label(539,260,'沙厅',15);
  label(664,256,'门前',15);label(616,109,'神之门',16);
  if(extras){label(75,465,'旧楼',14);label(439,552,'高窗',14);label(453,666,'毒沼',14);label(262,289,'储藏室',14)}
 }
 function haligtree(){
  contour(515,436,260,213,-8,8);contour(410,145,283,100,-4,6);
  contour(142,623,96,90,15,4);
  // 仪典镇位于隔雾的前庭，以传送连接高枝。
  rect(51,529,179,189,fill,ink,.5);street(61,555,3,5,0,19);street(166,553,3,5,0,16);
  band('M145 704V541',17);band('M66 630H223',12);
  for(const [x,z] of [[86,574],[185,551],[104,634],[205,684]]){
   circle(x,z,7,'#d2b68a');circle(x,z,12,'none');
  }
  district(144,748,'仪 典 镇  ·  插 图');
  // 下城内外双壁、斜撑与栈桥。
  let ring='M794 453A261 214 0 1 0 272 453A261 214 0 1 0 794 453Z';
  band(ring,27);
  for(let i=0;i<18;i++){
   let a=i*Math.PI/9;
   group(533+232*Math.cos(a),453+182*Math.sin(a),i*20);
   rect(-46,-7,71,14);rect(-44,-3,68,6,light);
   block(-32,-27,25,17,0);block(-19,12,32,14,0);end();
  }
  path('M718 447A186 147 0 1 0 346 447A186 147 0 1 0 718 447Z',ink,5,fill,.64);
  street(367,344,4,2,-19,20);street(531,270,4,1,0,20);street(653,278,4,2,22,17);
  street(356,535,2,3,-25,18);street(442,565,3,2,11,17);street(734,404,2,4,0,17);
  // 树干和抓住环城的根束。
  for(let i=0;i<9;i++){
   let a=i*Math.PI*2/9;
   let x=524+175*Math.cos(a),z=448+130*Math.sin(a);
   band('M524 440Q'+(514+84*Math.cos(a+.6))+' '+(441+72*Math.sin(a+.6))+' '+x+' '+z,10+i%4*4,false);
  }
  for(let i=0;i<5;i++)circle(521-i*2,447-i*2,68-i*12,fill,ink,2,.64);
  district(516,468,'主 干');
  band('M847 207L827 303 770 346 664 306 570 294 461 313 348 380',22);
  block(748,317,49,64,0);tower(834,408,34);tower(349,380,34);tower(457,396,24);
  pool(403,518,65,44,'#783f42');pool(287,586,52,43,'#783f42');circle(287,586,24,fill);
  band('M412 522L480 601 568 636',15);
  band('M557 637L623 591 683 552 750 524',17,false);
  block(718,493,61,60,0);block(559,606,33,57,0);
  rect(628,386,72,86,fill,ink,.86);circle(664,424,31,bg);
  district(747,684,'艾 布 雷 菲 尔');
  // 冠层及架在支枝上的镇。
  forest(118,116,51);forest(271,90,40);forest(144,226,36);
  band('M47 133Q140 245 240 167T378 87',35,false);
  band('M151 197Q156 281 209 270L287 122',16,false);
  band('M266 131L389 82 499 91 551 175',29,false);
  band('M343 99L413 143 558 192 710 104 786 106 842 201',12);
  band('M480 92L519 132 559 192 674 201',10);
  street(330,52,8,2,0,23);street(348,119,4,1,9,18);street(455,106,4,1,11,20);
  tower(558,192,28);tower(674,201,23);tower(710,104,55);tower(842,201,41);
  district(425,34,'圣 树 镇');compass();
  line('01','02','L145 535 77 492 77 276','warp');
  line('02','03','Q147 226 182 193');line('03','04','L291 116');
  line('04','05','L419 80');line('05','06','L518 130');line('06','07');
  line('07','08','H786');line('08','09','L827 303');line('09','10','L664 306');
  line('10','11','L461 313');line('11','12','L370 448 431 484');line('12','13','L480 601');
  line('13','14','L623 591');line('14','15');line('15','16','L706 497 667 473');line('16','17');
  line('A','03','L268 207','branch');line('A','02','L153 250','branch');
  line('06','04','L413 143','back');line('06','B','','branch');
  line('10','C','L528 239','branch');line('C','11','L376 272 332 326','branch');
  line('10','D','L512 344','branch');line('D','11','H402','back');
  line('11','F','C150 682 786 863 834 453','back');
  line('12','E','L356 581','branch');line('16','F','L739 464 825 448','back');line('F','09','V352','back');
  label(146,666,'四灯',16);label(103,151,'树冠',16);label(240,204,'主枝',16);
  label(344,61,'镇口',15);label(487,62,'广场',15);label(557,232,'四桥亭',16);label(710,72,'大舞台',16);
  label(843,249,'塔底',16);label(764,313,'祈祷室',15);label(565,329,'城墙',16);
  label(306,357,'内墙',16);label(409,561,'腐败池',16);label(568,683,'排水通道',16);
  label(691,588,'斜撑',16);label(798,527,'礼拜堂',15);label(616,473,'底层',15);label(664,390,'根池',15);
  if(extras){label(208,307,'菌棚',14);label(677,170,'侧亭',14);label(454,203,'高路',14);label(520,724,'南环高廊',14);
   label(457,371,'下街',14);label(285,628,'孤岛',14);label(871,442,'剑塔',14)}
 }
 if(profile)drawProfile();else if(city)belurat();else haligtree();

 function drawProfile(){
  for(let y=0;y<=480;y+=80){
   path('M44 '+py(y)+'H934',ink,1,'none',.39,'stroke-dasharray="2 4"');
   label(34,py(y)+5,''+y,14,ink,'end');
  }
  label(25,50,'Y',17);
  const p=id=>points[String(id).padStart(2,'0')];
  function column(i,w,h,b=694){
   let [x,z]=p(i);
   rect(x-w/2,z-h,w,b-z+h,fill,ink,.86);
   for(let k=z-h+17;k<b-20;k+=31)for(let dx=-w/2+10;dx<w/2-4;dx+=14)
    path('M'+(x+dx-3)+' '+k+'v-8q3 -7 6 0v8Z',light,1.5,bg,.75);
   rect(x-w/2-4,z-h,w+8,6,light);
  }
  function arc(a,b,drop,kind){
   let [x,y]=points[a],[u,v]=points[b];
   route('M'+x+' '+y+'V'+drop+'H'+u+'V'+v,kind);
  }
  if(city){
   for(const i of [1,2,3,4,5,6,7,8,9,10,12,13,14,15,16,17])column(i,38+(i%3)*6,i===8?87:i===15?62:18);
   column(11,66,110);
   for(let k=0;k<5;k++)band('M552 '+(py(204)-k*20)+'l70 -24',7);
   for(let x of [885,919]){rect(x,py(420),20,84,light);rect(x+5,py(420)-10,10,14,ink)}
   label(837,170,'神门双峰',19);label(586,225,'同塔高窗',17);label(399,348,'解封后汇合',16);
   arc('04','02',687,'back');arc('02','06',717,'branch');arc('05','08',573,'back');arc('03','02',536,'back');
   arc('10','B',490,'branch');arc('B','C',612,'branch');arc('B','11',553,'back');
   arc('D','13',431,'back');arc('02','A',648,'branch');line('12','D','L666 347 710 347','branch');
  }else{
   column(1,52,29);
   for(let i=0;i<4;i++)band('M292 622 Q'+(202+i*47)+' 393 '+(89+i*68)+' '+(110+i*52),23-i*3,false);
   for(let i=0;i<4;i++)forest(126+i*52,141+i*24,20);
   column(4,45,35,283);column(5,48,28,295);column(7,68,19,485);column(8,43,169,575);
   for(let i=9;i<=11;i++)column(i,46,53);
   column(13,51,20);column(15,65,42);
   path('M641 528Q660 557 718 526L739 561 840 570 846 623Q876 578 927 612V694H637Z',ink,1,fill,.8);
   band('M703 519Q728 555 781 564',11,false);band('M795 585Q879 565 926 612',18,false);
   label(183,72,'枝  ·  镇',17);label(417,173,'梯塔',17);label(726,341,'环城  ·  根池',17);
   path('M104 94H373M373 195H478M480 361H905',ink,1);
   for(let [x,z] of [[233,115],[430,217],[695,383]])label(x,z,'净降 160 格',15);
   arc('06','04',361,'back');line('02','A','','branch');line('A','03','','branch');arc('06','B',327,'branch');
   arc('10','C',439,'branch');line('C','11','','branch');line('10','D','','branch');arc('D','11',590,'back');
   arc('12','E',599,'branch');line('16','F','V705H939V473','back');
   arc('F','09',404,'back');arc('11','F',423,'back');
  }
  for(let i=1;i<area.count;i++){
   let [x,y]=p(i),[u,v]=p(i+1);
   let warp=city?i===6:i===1;
   let lift=city?i===15:(i===7||i===15);
   let d='M'+x+' '+y;
   if(lift)d+='H'+(u-13)+'V'+v;
   else if(city&&i===12)d+='L'+(x+26)+' '+py(246);
   d+='L'+u+' '+v;
   route(d,warp?'warp':'main');
  }
  let ids=city?[1,3,5,7,9,11,13,15,17]:[1,2,4,7,9,12,14,16];
  let names=city?['南门','小祭坛','舞台','外墙','金树庭','螺旋塔','风门台','沙厅','神之门']:['四灯','树冠','镇口','大舞台','祈祷室','腐败池','斜撑','底层'];
  ids.forEach((i,j)=>{
   let [x,z]=p(i);label(x,i===1&&!city?z+36:z-29,names[j],15,'#e4ddc9');
  });
  if(!city)label(910,py(-24)+32,'Y −24',14);
  label(485,751,'行进顺序   →     横向等距展开  /  纵向为设计标高',16);
 }
 // 当前点位最后绘制，避免被近邻盖住。
 const stops=area.stops.filter(([id])=>extras||!isNaN(+id));
 for(const [id,,,,name,,,,safe] of [...stops.filter(s=>s[0]!==current),...stops.filter(s=>s[0]===current)]){
  let [x,z]=points[id], selected=id===current, fillDot=isNaN(+id)?colors.branch:colors.main;
  out+='<g data-id="'+id+'" transform="translate('+x+' '+z+')" tabindex="0" role="button" aria-label="'+id+' '+name+'" aria-pressed="'+selected+'"><title>'+id+' · '+name+'</title>';
  if(safe)path('M0 -21L21 0 0 21 -21 0Z',fillDot,1.7,bg);
  if(selected)circle(0,0,24,'none','#fff6da',2.2);
  out+='<circle r="15" class="dot" fill="'+(selected?fillDot:bg)+'" stroke="'+fillDot+'" stroke-width="2.5"/>';
  out+='<text y="5" text-anchor="middle" font-family="Consolas,monospace" font-size="15" font-weight="bold" fill="'+(selected?bg:'#fff6da')+'">'+id+'</text>';end();
 }
 return out+'</svg>';
}
