const ENT=[
 {id:'ion',nome:'Íon',em:'Vontade',art:'da',cor:'#7dff9e',base:'#2fbf63',dark:'#0a3a1a',pele:'scale',forma:'O peixe da Vontade: corpo de peixe de luz, cabeça grande de boca carnuda e véus longos de barbatana que se arrastam como chamas.',anims:['nadando com os véus ondulando','mordida com a boca aberta','rajada de vontade']},
 {id:'parallax',nome:'Parallax',em:'Medo',art:'do',cor:'#ffe45a',base:'#d6a820',dark:'#4a3205',pele:'ornate',forma:'O lagarto-inseto do Medo: corpo comprido e encouraçado com desenhos, quatro asas de libélula, sorriso largo cheio de dentes, garras e a cauda que termina em espiral.',anims:['asas vibrando e cauda enrolada','bote com as garras','névoa de medo']},
 {id:'acougueiro',nome:'Açougueiro',em:'Raiva',art:'do',cor:'#ff4a36',base:'#b81e14',dark:'#3a0604',pele:'muscle',forma:'O touro-demônio da Raiva: corpo enorme e corcunda, chifres longos subindo da testa, presas para baixo e pernas da frente grossas.',anims:['respiração pesada','investida com os chifres','rugido de raiva']},
 {id:'ofidiano',nome:'Ofidiano',em:'Avareza',art:'da',cor:'#ffb04a',base:'#e07818',dark:'#4a1c02',pele:'snake',forma:'A serpente da Avareza: corpo longo enrolado em laços, escamas da barriga em faixas, sobrancelhas pesadas, presas, língua bifurcada e um círculo marcado na testa.',anims:['laços do corpo deslizando','bote com as presas','constrição']},
 {id:'adara',nome:'Adara',em:'Esperança',art:'da',cor:'#8fdcff',base:'#2f8fe0',dark:'#0b2a5a',pele:'feather',forma:'A fênix da Esperança: asas imensas erguidas, pescoço fino, crista de fogo, peito de escamas com o núcleo aceso, pernas agachadas com garras e cauda de chamas.',anims:['asas batendo devagar','mergulho com as garras','bênção de esperança']},
 {id:'proselito',nome:'Prosélito',em:'Compaixão',art:'da',cor:'#b4c2ff',base:'#5a6ed0',dark:'#1a2160',pele:'glossy',forma:'O polvo da Compaixão: corpo comprido e lustroso, cabeça redonda com bico curvo, olho de lado, desenhos de anéis na pele e tentáculos longos com ventosas.',anims:['tentáculos flutuando','agarrar com os tentáculos','abraço da compaixão']},
 {id:'predador',nome:'Predador',em:'Amor',art:'do',cor:'#ff8af0',base:'#c85ac0',dark:'#3a0a36',pele:'bone',forma:'O dragão-esqueleto do Amor: crânio comprido de alienígena cheio de dentes, costelas à mostra com o coração aceso, espinhos nas costas, membros finos com garras longas e cauda comprida.',anims:['à espreita, cauda balançando','bote com a boca e as garras','grito do amor']},
];

// ---------- formas (SDF) ----------
const V=(x,y,z)=>[x,y,z];
const rc=(a,b,ra,rb,k=6,fl)=>({t:'rc',a,b,ra,rb,k,fl});
const el=(c,r,k=6)=>({t:'el',c,r,k});
const sub=p=>({...p,sub:1});
const mir=list=>list.flatMap(p=>[p,mx(p)]);
function mx(p){const f=v=>[-v[0],v[1],v[2]];const q={...p};if(q.a)q.a=f(q.a);if(q.b)q.b=f(q.b);if(q.c)q.c=f(q.c);return q}
function chainRC(pts,r0,r1,k=5,fl){const o=[];for(let i=0;i<pts.length-1;i++){const t0=i/(pts.length-1),t1=(i+1)/(pts.length-1);o.push(rc(pts[i],pts[i+1],r0+(r1-r0)*t0,r0+(r1-r0)*t1,k,fl))}return o}
const G=(x,y,z,r)=>[x,y,z,r];
const SH={
 ion(){const p=[el(V(0,60,-6),V(15,24,42),10),el(V(0,62,-40),V(15,22,22),12),el(V(0,72,-44),V(11,10,16),8),el(V(0,54,-58),V(11,10,12),8),
   rc(V(-8,52,-65),V(8,52,-65),3.8,3.8,4),sub(el(V(0,53,-69),V(8,2.4,8),3))];
  p.push(...chainRC([V(0,58,30),V(0,60,58),V(0,62,80)],13,5,6));
  p.push(...chainRC([V(0,62,80),V(0,76,108),V(0,92,134),V(0,100,164)],13,5,3,[0,4.5]));
  p.push(...chainRC([V(0,62,80),V(0,62,112),V(0,58,146),V(0,62,182)],14,5,3,[0,4.5]));
  p.push(...chainRC([V(0,60,80),V(0,46,106),V(0,34,134),V(0,28,164)],13,5,3,[0,4.5]));
  p.push(...chainRC([V(0,78,-24),V(0,100,-12),V(0,116,8),V(0,124,32)],12,4,4,[0,4]));
  p.push(...chainRC([V(0,80,0),V(0,102,18),V(0,114,44),V(0,116,70)],12,4,4,[0,4]));
  p.push(...mir(chainRC([V(13,52,-26),V(26,44,-10),V(34,36,14),V(38,30,44)],10,4,3,[1,4])));
  p.push(...chainRC([V(0,38,6),V(0,24,30),V(0,16,60),V(0,14,90)],11,4,3,[0,4]));
  p.push(...mir(chainRC([V(8,40,-14),V(14,26,4),V(18,16,32)],8,3.5,3,[0,3.5])));
  const g=[G(12,66,-53,3.4),G(-12,66,-53,3.4),G(0,52,-67,2.6)];for(let i=0;i<9;i++)g.push(G(15,62,-30+i*10,1.6),G(-15,62,-30+i*10,1.6));for(const q of[[0,98,162],[0,62,178],[0,30,160],[0,124,30],[0,114,66],[0,14,86]])g.push(G(...q,3));
  return {p,g,anim:{tailZ:24,tailAmp:16,tailK:.035,flow:5}}},
 parallax(){const p=[el(V(0,50,0),V(19,15,34),8),el(V(0,50,-30),V(18,16,18),8),el(V(0,54,24),V(16,14,18),8),rc(V(0,50,-44),V(0,46,-58),12,10,8),
   el(V(0,44,-70),V(15,11,17),7),el(V(0,40,-85),V(11,7,10),6),el(V(0,33,-76),V(12,5,14),5),sub(el(V(0,38,-86),V(12,2.2,12),3))];
  p.push(...mir([rc(V(8,53,-60),V(11,50,-84),3.6,2.2,3),rc(V(9,54,-62),V(16,62,-48),3,0.8,2)]));
  for(let i=0;i<11;i++){const x=-11+i*2.2,z=-90+Math.abs(x)*0.6;p.push(rc(V(x,40,z),V(x,36.2,z-1),1.4,0.4,1),rc(V(x,35.4,z+1.2),V(x,38.8,z),1.3,0.4,1))}
  for(const s of[1,-1]){
   p.push(rc(V(s*14,48,-30),V(s*28,34,-38),8,6,5),rc(V(s*28,34,-38),V(s*27,8,-46),6,4,4),rc(V(s*27,8,-46),V(s*27,3,-54),4,2.6,3));
   for(const dx of[-5,0,5])p.push(rc(V(s*27,3,-54),V(s*27+dx,1.5,-64),1.9,0.4,1.5));
   p.push(rc(V(s*14,48,24),V(s*32,42,4),9,6,5),rc(V(s*32,42,4),V(s*30,12,24),6,4,4),rc(V(s*30,12,24),V(s*30,3,12),4,2.6,3));
   for(const dx of[-5,0,5])p.push(rc(V(s*30,3,12),V(s*30+dx,1.5,2),1.9,0.4,1.5));
   p.push(rc(V(s*10,62,-14),V(s*30,108,2),10,16,3,[0,7]),rc(V(s*10,60,4),V(s*34,98,40),9,15,3,[0,7]));
  }
  for(let i=0;i<8;i++)p.push(rc(V(0,64,-36+i*9),V(0,70,-32+i*9),4,1,2,[0,2]));
  p.push(...chainRC([V(0,54,36),V(0,52,62),V(0,50,88),V(0,56,112),V(0,70,126)],12,4,6));
  const sp=[];for(let i=0;i<=11;i++){const a=-1.6+i*0.55,r=16-i*1.05;sp.push(V(0,86+Math.sin(a)*r,126+Math.cos(a)*r))}
  p.push(...chainRC(sp,4,1.4,3));
  const g=[G(7,50,-83,2.4),G(-7,50,-83,2.4),G(11,49,-77,1.8),G(-11,49,-77,1.8),G(...sp[11],2.4)];for(let i=0;i<9;i++){const x=-10+i*2.5;g.push(G(x,38,-91+Math.abs(x)*0.6,1.6))}
  for(const s of[1,-1])g.push(G(s*30,124,2,3),G(s*34,114,40,3));
  return {p,g,anim:{tailZ:40,tailAmp:4,tailK:.03,wingX:12,wingY:58,wingAmp:8,wingSpd:9}}},
 acougueiro(){const p=[el(V(0,66,4),V(32,34,40),12),el(V(0,60,-26),V(34,30,26),12),el(V(0,54,36),V(26,26,24),10),
   rc(V(0,98,-16),V(0,92,26),8,6,6),...mir([rc(V(14,92,-22),V(16,86,24),7,5,6)]),
   el(V(0,46,-56),V(18,18,18),10),el(V(0,56,-60),V(17,8,13),6),el(V(0,38,-72),V(13,12,10),7),el(V(0,30,-64),V(14,7,12),6),sub(el(V(0,34,-78),V(10,2.4,8),3))];
  p.push(...mir(chainRC([V(12,58,-62),V(24,70,-68),V(30,92,-66),V(28,116,-54),V(22,130,-40)],6.5,1,4)));
  p.push(...mir(chainRC([V(9,33,-74),V(11,22,-80),V(9,10,-76)],2.8,0.6,2)));
  for(const s of[1,-1]){p.push(rc(V(s*22,52,-36),V(s*26,24,-44),14,10,7),rc(V(s*26,24,-44),V(s*26,4,-46),10,9,5),el(V(s*26,4,-48),V(10,4,11),3));
   p.push(rc(V(s*18,50,38),V(s*20,22,42),12,8,6),rc(V(s*20,22,42),V(s*20,4,40),8,7,4),el(V(s*20,4,38),V(8,4,9),3))}
  p.push(...chainRC([V(0,60,58),V(0,50,74),V(0,38,84)],5,2,4));
  const g=[G(9,49,-71,2.6),G(-9,49,-71,2.6),G(0,33,-80,3.4),G(22,130,-40,2),G(-22,130,-40,2)];
  return {p,g,anim:{tailZ:56,tailAmp:4,tailK:.08,flow:1.2}}},
 ofidiano(){const path=[V(-110,5,50),V(-80,7,40),V(-50,9,30),V(-20,12,30),V(10,15,40),V(40,18,30),V(55,22,5),V(45,26,-20),V(20,30,-30),V(-10,34,-20),V(-30,38,5),V(-25,42,30),V(0,46,38),V(25,48,25),V(30,52,0),V(15,56,-22),V(0,60,-40),V(0,64,-52)];
  const R=t=>t<.4?1.8+7.4*(t/.4):9.2-.6*(t-.4)/.6,n=path.length-1,p=[];const P2=path.map((q,j)=>j<n-2?V(q[0]*1.5,q[1]*1.15,q[2]*1.5):q);
  for(let i=0;i<n;i++)p.push(rc(P2[i],P2[i+1],R(i/n),R((i+1)/n),9));
  p.push(el(V(0,67,-64),V(13,10,16),7),el(V(0,64,-80),V(9.5,7,9),5),...mir([rc(V(7,74,-58),V(8,72,-78),3.4,2.6,3)]),el(V(0,56,-72),V(10,4.5,13),4),sub(el(V(0,60.5,-81),V(8.5,2.6,10),2.5)));
  p.push(...mir([rc(V(5,62,-84),V(5,53,-86),1.9,0.4,1)]),rc(V(0,58,-80),V(0,56,-98),1.6,1.3,1),rc(V(0,56,-98),V(-4,54,-108),1.3,0.6,1),rc(V(0,56,-98),V(4,54,-108),1.3,0.6,1));
  const g=[G(8,70,-74,2.6),G(-8,70,-74,2.6)];for(let i=0;i<12;i++){const a=i/12*6.283;g.push(G(Math.cos(a)*6.5,77,-62+Math.sin(a)*6.5,1.3))}g.push(G(0,77,-62,1.6));
  return {p,g,anim:{neck:1,neckY:56,flow:2,pitch:.85}}},
 adara(){const p=[el(V(0,82,0),V(15,22,13),8),el(V(0,92,-3),V(15,14,12),8),el(V(0,66,2),V(11,13,10),7)];
  p.push(...chainRC([V(0,104,-2),V(0,118,-5),V(0,128,-7)],7,4.5,5));
  p.push(el(V(0,132,-9),V(5.5,5.5,7.5),4),rc(V(0,132,-15),V(0,128,-23),2.8,0.8,2),rc(V(0,128,-23),V(0,124,-21),1,0.5,1));
  for(let i=-2;i<=2;i++)p.push(rc(V(i*1.5,136,-8),V(i*5,150-Math.abs(i)*3,-2+Math.abs(i)*2),2.6,0.8,2,[2,1.6]));
  for(const s of[1,-1]){p.push(...chainRC([V(s*12,98,0),V(s*38,112,4),V(s*66,136,8),V(s*86,160,10)],6,2.4,4));
   for(let k=0;k<15;k++){const t=k/14,ax=12+74*t,ay=100+58*t,len=34+t*50;p.push(rc(V(s*ax,ay,6),V(s*(ax+6+t*18),ay-len,8),7,3,2.5,[2,3]))}
   for(let k=0;k<6;k++){const t=k/5,ax=20+60*t,ay=104+50*t;p.push(rc(V(s*ax,ay,2),V(s*(ax+4),ay-18-t*8,1),5,2.6,2.5,[2,2.2]))}
   p.push(rc(V(s*7,64,2),V(s*13,48,-10),7,5,5),rc(V(s*13,48,-10),V(s*9,30,2),4.5,3,3),rc(V(s*9,30,2),V(s*9,24,-6),3,2.6,2));
   for(const dx of[-4,0,4])p.push(rc(V(s*9,24,-6),V(s*9+dx,18,-14),1.9,0.5,1.4));p.push(rc(V(s*9,24,-6),V(s*9,20,4),1.7,0.5,1.4))}
  for(let i=-3;i<=3;i++)p.push(rc(V(0,56,6),V(i*9,14-Math.abs(i)*3,14+Math.abs(i)*4),5,1.6,3,[2,2]));
  const g=[G(0,92,-15,5.5),G(3,134,-15,1.8),G(-3,134,-15,1.8)];for(let i=-2;i<=2;i++)g.push(G(i*5,150-Math.abs(i)*3,-2+Math.abs(i)*2,2.4));
  for(const s of[1,-1])for(let k=6;k<15;k+=2){const t=k/14,ax=12+74*t,ay=100+58*t,len=34+t*50;g.push(G(s*(ax+6+t*18),ay-len,8,3))}
  for(let i=-3;i<=3;i++)g.push(G(i*9,14-Math.abs(i)*3,14+Math.abs(i)*4,3));
  return {p,g,anim:{wingX:14,wingY:96,wingAmp:14,wingSpd:3,flow:3}}},
 proselito(){const p=[el(V(0,72,-38),V(22,24,26),12),el(V(0,70,-4),V(19,19,34),12),el(V(0,68,30),V(13,13,16),8),el(V(0,82,-44),V(16,12,16),8)];
  p.push(rc(V(0,56,-58),V(0,46,-66),4.6,1.8,3),rc(V(0,46,-66),V(0,42,-58),1.8,0.8,2));
  const g=[G(19,76,-48,4.5),G(-19,76,-48,4.5)];
  for(let i=0;i<8;i++){const a=i/8*6.283+.2,c=Math.cos(a),s=Math.sin(a),pts=[];
   for(let k=0;k<7;k++){const Rr=12+k*12;pts.push(V(c*Rr,56-k*3+Math.sin(k*.9+i*1.3)*14,-6+s*Rr*0.6+k*16))}
   p.push(...chainRC(pts,8,1.8,4));for(let k=1;k<7;k++){const r=8-6.2*k/6;g.push(G(pts[k][0],pts[k][1]-r*.85,pts[k][2],1.6))}}
  p.push(...mir(chainRC([V(8,54,-40),V(16,40,-64),V(20,34,-92),V(16,40,-114)],3.6,2.8,3)));
  return {p,g,anim:{tentY:62,tentAmp:10}}},
 predador(){const p=[el(V(0,74,-68),V(11,11,24),8),rc(V(0,80,-58),V(0,94,-30),10,5,8),el(V(0,64,-80),V(8.5,5.5,17),5),sub(el(V(0,68.5,-90),V(8,2.6,14),2.5))];
  for(let i=0;i<8;i++){const z=-98+i*3.6;for(const x of[-5.2,5.2])p.push(rc(V(x,71,z),V(x,66.6,z-0.5),1.3,0.4,1),rc(V(x,65.4,z+0.6),V(x,69.4,z),1.2,0.4,1))}
  p.push(...chainRC([V(0,76,-46),V(0,80,-28),V(0,84,0),V(0,82,28),V(0,76,50)],6,5,4));
  for(let j=0;j<8;j++){const z=-22+j*6.5,w=18-Math.abs(j-3)*1.2;for(const s of[1,-1])p.push(...chainRC([V(0,82,z),V(s*w,74,z+1),V(s*(w-2),56,z+4),V(s*4,46,z+6)],2.8,1.9,1.5))}
  p.push(...chainRC([V(0,46,-18),V(0,45,4),V(0,48,22)],3.2,2.6,2),el(V(0,64,0),V(7,9,7),3),rc(V(0,82,0),V(0,70,0),2.2,2.2,2));
  for(let i=0;i<10;i++){const z=-30+i*8;p.push(rc(V(0,86,z),V(0,98-i*0.6,z+6),3,0.6,1.5,[0,2]))}
  p.push(el(V(0,74,42),V(13,8,10),5));
  p.push(...chainRC([V(0,76,50),V(0,80,80),V(0,90,108),V(0,104,134),V(0,114,160),V(0,112,186)],6,1.8,4));
  for(let i=0;i<9;i++){const t=i/9,z=58+i*14,y=78+t*34;p.push(rc(V(0,y+4,z),V(0,y+9,z+5),2.2,0.5,1.2,[0,2]))}
  const g=[G(0,68,-88,5),G(0,64,0,11)];
  for(const s of[1,-1]){
   p.push(rc(V(s*10,76,-22),V(s*24,58,-34),5,3.6,3),rc(V(s*24,58,-34),V(s*22,42,-64),3.6,2.6,2.5),el(V(s*22,40,-68),V(4,3,5),2));
   for(const dx of[-6,-2,2,6]){p.push(rc(V(s*22,40,-70),V(s*22+dx,32,-88),1.9,0.5,1.5));g.push(G(s*22+dx,32,-88,1.8))}
   p.push(rc(V(s*12,72,40),V(s*26,52,24),7,4.5,4),rc(V(s*26,52,24),V(s*24,28,48),4.5,3,3),rc(V(s*24,28,48),V(s*24,12,38),3,2.4,2));
   for(const dx of[-5,0,5]){p.push(rc(V(s*24,12,38),V(s*24+dx,6,26),1.9,0.5,1.4));g.push(G(s*24+dx,6,26,1.6))}}
  for(let i=0;i<10;i++){const z=-30+i*8;g.push(G(0,98-i*0.6,z+6,1.8))}
  return {p,g,anim:{tailZ:50,tailAmp:10,tailK:.04}}},
};
function smin(a,b,k){const h=Math.max(k-Math.abs(a-b),0)/k;return Math.min(a,b)-h*h*k*.25}
function sdf(p,x,y,z){
 if(p.t=='el'){const [cx,cy,cz]=p.c,[rx,ry,rz]=p.r;const qx=(x-cx)/rx,qy=(y-cy)/ry,qz=(z-cz)/rz;const k0=Math.hypot(qx,qy,qz),k1=Math.hypot(qx/rx,qy/ry,qz/rz);return k1==0?-Math.min(rx,ry,rz):k0*(k0-1)/k1}
 const [ax,ay,az]=p.a,[bx,by,bz]=p.b;const bax=bx-ax,bay=by-ay,baz=bz-az,pax=x-ax,pay=y-ay,paz=z-az;const l2=bax*bax+bay*bay+baz*baz;let h=(pax*bax+pay*bay+paz*baz)/l2;h=Math.max(0,Math.min(1,h));
 let qx=pax-bax*h,qy=pay-bay*h,qz=paz-baz*h;if(p.fl){const f=p.fl[1];if(p.fl[0]==0)qx*=f;else if(p.fl[0]==1)qy*=f;else qz*=f}
 return Math.hypot(qx,qy,qz)-(p.ra+(p.rb-p.ra)*h)}
function field(P,x,y,z){let d=1e9;for(const p of P){const v=sdf(p,x,y,z);if(p.sub)d=-smin(-d,v,p.k);else d=d>1e8?v:smin(d,v,p.k)}return d}
function bounds(p){const m=p.t=='rc'?Math.max(p.ra,p.rb):0;
 if(p.t=='el')return [[p.c[0]-p.r[0],p.c[1]-p.r[1],p.c[2]-p.r[2]],[p.c[0]+p.r[0],p.c[1]+p.r[1],p.c[2]+p.r[2]]];
 return [[0,1,2].map(i=>Math.min(p.a[i],p.b[i])-m),[0,1,2].map(i=>Math.max(p.a[i],p.b[i])+m)]}

module.exports={ENT,SH,field,bounds};
