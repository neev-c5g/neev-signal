// Static GitHub examples. All geometry and labels are illustrative and offline.
const fs = require('node:fs');
const path = require('node:path');
const sharp = require('sharp');
const {txt:t,box:b,circle:c,path:p,tr,concepts,examples,render}=require('./lights');
const out=path.join(__dirname,'../../docs/examples');
const white='#f4f8ff', mint='#67ebc9', bg='#09131f', panel='#122337', sub='#b8cbde', button='#233c55';
const ink='#12253a', teal='#00695b', muted='#465c70', pale='#e4f4f0', paper='#f2f5f8';
const mid=(x,y,s,f,col,w=700)=>t(x,y,s,f,col,w,'middle',-.45);
const end=(x,y,s,f,col,w=700)=>t(x,y,s,f,col,w,'end',-.45);
const line=(d,col,w)=>p(d,'none',col,w);
const group=(a,s)=>'<g '+a+'>'+s+'</g>';
const repeated=(n,f)=>Array.from({length:n},(_,i)=>f(i)).join('');
function signal(x,y,kind,example,id,scale=1) {
  const a=render(kind,example,id);
  return tr(x-a.w*scale/2,y,scale,a.svg);
}
async function save(name,w,h,content,scale=1) {
  const s='<svg xmlns="http://www.w3.org/2000/svg" width="'+w*scale+'" height="'+h*scale+'" viewBox="0 0 '+w+' '+h+'">'+content+'</svg>';
  if(/undefined|NaN/.test(s))throw Error('Invalid geometry');
  await sharp(Buffer.from(s)).png().toFile(path.join(out,name+'.png'));
}
function map(day,show=true) {
 const r=day?['#eaece9','#dadeda','#c6cdc9','#fdfefd','#c6caca','#ffffff','#a6acae','#f8f5e8','#9a9d98','#55616a','#464f5b','#c2e2c5','#a6d0a5','#dbeedb']:
             ['#111b25','#202d3c','#111b25','#33414e','#172333','#465363','#162436','#525e6c','#22303f','#acbac7','#e0e9f0','#17352f','#245144','#264039'];
 const [back,block,rim,lane,edge,street,border,artery,outline,dim,strong,park,tree,turf]=r;
 const road=(d,w)=>line(d,border,w+5)+line(d,artery,w);
 let m=b(0,0,1920,720,0,back);
 // Individual blocks on both sides of a boulevard, with narrow local streets.
 let seed=4593;
 const rand=()=>((seed=seed*16807%2147483647)/2147483647);
 const blocks=(x,y,w,h)=>{
    let shapes='';
    let at=x+5;
    while(at<x+w-35){
       const width=Math.min(x+w-at-6,35+rand()*78);
       const height=h-12-rand()*17;
       const top=y+4+rand()*9;
       shapes+=b(at,top+4,width,height,3,rim)+b(at,top,width,height,3,block);
       if(width>75)shapes+=b(at+9,top+6,width*.4,height*.36,2,rim);
       at+=width+rand()*10+6;
    }
    return shapes;
 };
 for (const [a,z] of [[-80,875],[1045,2040]]){
   let layer='';
   for (let y=-80;y<840;y+=135){
     for(let x=a;x<z;x+=291)layer+=blocks(x+9,y+9,Math.min(270,z-x-8),115);
     layer+=line('M'+a+' '+y+'H'+z,lane,12);
   }
   for(let x=a;x<z;x+=291)layer+=line('M'+x+' -130V810',lane,16);
   m+=group('transform="rotate(-6 960 322)"',layer);
 }
 m+=p('M-10 40L418 -20L491 293L201 326L106 468L-10 448Z',park);
 m+=line('M-30 189L214 158L270 203L391 188L386 87L256 109L214 158L276 327',turf,14);
 m+=p('M1162 -20L1612 -20L1651 212L1216 277Z',park);
 for(const [x,y] of [[344,104],[1198,18],[1395,49],[1513,66],[336,248],[31,290]]){
   for(let i=0;i<26;i++)m+=c(x+rand()*89,y+rand()*63,5+rand()*10,i%3===0?turf:tree);
 }
 m+=group('transform="rotate(-6 1390 125)"',
       b(1261,66,229,118,45,turf)+b(1276,78,199,94,39,park)+b(1290,89,171,72,32,tree)+b(1317,98,117,54,1,park));
 m+=p('M459 42L670 16L701 241L488 262Z',turf);
 for (let i=0;i<4;i++)m+=group('transform="rotate(-6 579 155)"',b(487,48+i*48,159-i%2*36,26,2,block,edge,2));
 m+=line('M-32 567L422 509L712 601L942 572M1595 -10L1638 339L1679 712',edge,33);
 m+=line('M-32 567L422 509L712 601L942 572M1595 -10L1638 339L1679 712',street,29);
 const d='M-40 437L461 375L960 319L1960 207';
 m+=road(d,63);
 m+=line(d,day?'#d7c999':'#69717b',2);
 m+=road('M960 -50V741',113);
 m+=p('M871 297L1044 278L1047 339L870 359Z',artery);
 m+=line('M960 -20V258M960 388V740',day?'#d3c18c':'#7e806b',3);
 const cross=day?'#dedfdc':'#85919d';
 for(let i=0;i<12;i++)m+=b(913+8*i,379,4.5,20,0,cross)+b(913+8*i,239,4.5,20,0,cross);
 for(let i=0;i<9;i++)m+=b(875,304+7*i,18,3.7,0,cross)+b(1028,282+7*i,18,3.7,0,cross);
 const route='M960 757V323Q960 319 952 320L474 373L-40 437';
 m+=line(route,day?'#fff':'#1d304c',28)+line(route,'#0071db',23)+line(route,'#36bbff',12);
 for(let i=0;i<4;i++)m+=line('M'+(808-i*111)+' '+(327+i*12)+'l-6 7.2 7.4 5.6','#e8ffff',4);
 m+=line('M960 415V324L898 330',white,10)+p('M879 332L908 311L912 347Z',white);
 function poi(x,y,s,kind=''){
    let ic='';
    if(kind==='P')ic=b(-17,-15,34,34,8,'#457fc6',white,1.2)+mid(0,11,'P',24,white);
    if(kind==='+')ic=c(0,0,19,'#338565',white,1)+line('M0 -10V10M-10 0H10',white,6);
    if(kind==='U')ic=p('M-21 -6L0 -17L21 -6L0 4Z M-12 1V11Q0 19 12 11V1L0 8Z',day?'#4a6280':'#a3c5ed');
    if(kind==='T')ic=c(0,0,17,'#348466')+p('M0 -12L-9 5H-2V10H2V5H9Z',white);
    return tr(x,y,1,ic+mid(0,kind?47:0,s,kind?25:23,kind?strong:dim,600));
 }
 m+=poi(537,118,'학교','U')+poi(316,206,'공원','T')+poi(1400,118,'운동장')
    +poi(741,189,'주차장')+poi(1198,177,'','P')+poi(1772,119,'도서관')
    +poi(1713,373,'약국','+')+poi(1262,361,'','P')+poi(1488,499,'우체국')
    +poi(1163,566,'주차장','P')+poi(744,498,'약국','+')+poi(422,482,'편의점')+poi(238,348,'','P');
 m+=b(1065,279,183,49,13,day?'#fff':'#13212f',edge,2)+mid(1156,312,'교차로',26,strong);
 // Vehicle position.
 m+=c(960,513,54,day?'#d6f3ff':'#113f66','#2baaff',3)+c(960,513,44,'#1868c0')+
    p('M960 474L989 542L960 529L931 542Z','#ffffff','#062f78',2)+p('M960 474V529L989 542Z','#b8e7ff');
 m+=b(800,0,320,66,18,'#0d1825')+mid(960,45,'10:24  AM',34,white);
 const ctrl='#28343f';
 for(let i=0;i<6;i++)m+=b(10,7+104*i,96,96,23,ctrl,'#45505b',1.2);
 m+=c(53,50,16,'none',white,4)+line('M65 63L80 78',white,5);
 m+=mid(42,139,'N',19,white)+p('M58 139L47 166H69Z','#ff4953')+p('M58 193L47 166H69Z',white);
 m+=mid(58,250,'Nav',22,white)+p('M40 272H49L60 263V297L49 288H40Z',white)+line('M68 273Q74 280 68 287M74 266Q87 280 74 294',white,3);
 m+=line('M39 367H77M58 348V386M39 575H77',white,5)+mid(58,462,'Auto',22,white,500)+mid(58,493,'50 m',23,white,500);
 m+=c(171,57,47,day?'#ffffff':'#142332')+mid(171,78,'0',60,strong);
 m+=b(0,635,1920,85,0,'#25343e')+line('M82 666L69 678L82 690M218 673L231 662L244 673V691H218Z M371 668H399M371 678H399M371 688H399',white,3);
 m+=b(524,640,876,75,38,'#192833')+p('M583 662L597 693L583 686L569 693Z',white)+t(619,688,'내비게이션 예시',28,white,600);
 m+=b(1450,635,86,85,0,'#1b2931')+line('M1475 658H1511V697H1475Z M1486 668L1502 677L1486 687Z',white,2.9)+t(1565,688,'Bluetooth Audio',28,white,500);
 if(show)m+=signal(960,88,'B',day?examples[0]:examples[4],day?'day':'night');
 return m;
}

function headUnit(picker=false){
 const btn=(x,y,w,s,primary=false,h=75)=>b(x,y,w,h,15,primary?mint:button)+mid(x+w/2,y+h/2+9,s,26,primary?bg:white);
 let a=b(0,0,1920,720,0,bg);
 a+=b(38,24,60,60,12,'#172f49')+c(52,54,7,'#ff505f')+c(68,54,7,'#ffc13d')+c(84,54,7,'#30e3a4');
 a+=t(114,67,'NEEV 신호등',37,white,700)+b(366,33,94,42,10,'#433426')+mid(413,62,'시험용',22,'#ffd185');
 a+=btn(1748,21,137,'닫기',false,66);
 a+=b(35,108,914,536,24,panel)+b(971,108,914,536,24,panel);
 a+=t(64,169,'휴대폰 연결',31,white,700)+end(920,165,'수신 켜짐',23,mint);
 a+=t(64,224,'신호 정보 대기 중',29,mint,700)+t(64,267,'휴대폰 A',24,sub,500);
 a+=btn(64,399,856,'휴대폰 변경',true)+btn(64,488,421,'수신 끄기')+btn(499,488,421,'선택 해제');
 a+=t(64,607,'수신을 켜 두면 재부팅 후에도 자동으로 시작됩니다.',21,sub,500);
 a+=t(1000,169,'빠른 설정',31,white,700);
 ['차량과 페어링한 휴대폰을 선택해 주세요.','휴대폰의 NEEV 신호등에서 차량을 선택하고 접근성 서비스를 켜 주세요.','네이버지도 안전운행을 시작한 뒤 휴대폰을 잠그지 마세요.'].forEach((v,i)=>{
    const y=218+i*66;
    a+=c(1021,y,21,'#1b4149')+mid(1021,y+8,i+1,22,mint)+t(1056,y+9,v,23.5,white,500);
 });
 a+=b(1000,527,856,1,0,'#2b4157')+t(1000,586,'표시 예시 · B',23,sub,700)+signal(1497,540,'B',examples[4],'sample');
 a+=mid(960,689,'신호는 순정 내비 화면에서만 표시됩니다. 운전 중에는 실제 신호를 확인해 주세요.',23,sub,500);
 if(picker){
    a+=group('opacity=".64"',b(0,0,1920,720,0,'#03060a'));
    a+=b(417,106,1086,508,19,bg,'#24384b',1.5);
    a+=t(444,162,'휴대폰 선택',34,white,700)+t(444,202,'등록 기기 3대  ·  선택하면 신호 수신을 시작합니다.',22,sub,500);
    a+=btn(1338,130,138,'취소');
    ['휴대폰 A','휴대폰 B','휴대폰 C'].forEach((title,i)=>{
      const y=235+i*116;
      a+=b(444,y,1032,107,18,i===0?'#15393e':panel)+t(469,y+45,title,29,white,700);
      a+=t(469,y+82,'휴대폰   ·   '+['NEEV 신호등 연결됨','블루투스 연결됨','블루투스 연결 안 됨'][i],22,i===2?sub:mint,500);
      let w=i?90:232;
      a+=b(1450-w,y+28,w,51,16,i?button:mint)+mid(1450-w/2,y+62,i?'선택':'수신 기기로 선택됨',23,i?white:bg);
    });
 }
 return a;
}
function phone(){
 let a=b(0,0,416,938,0,paper);
 const block=(y,h,col='#fff')=>b(19,y,378,h,19,col);
 const title=(y,s)=>t(35,y,s,18,ink,700);
 const action=(y,s)=>b(35,y,346,48,12,pale)+mid(208,y+30,s,15,teal);
 a+=t(20,33,'NEEV    /    차량 연동',13,teal,700)+t(19,76,'신호등',32,ink,800);
 a+=block(98,165,ink)+t(36,133,'차량 연결됨',19,'#76edcb',700);
 a+=t(36,160,'선택한 차량   내 차량',15,'#e6edf5',500)+b(36,179,344,1,0,'#385166');
 a+=t(36,207,'현재 지원되는 앱',14,'#b7cbdc',500)+t(36,238,'네이버 지도',18,white,700);
 a+=block(275,163)+title(313,'차량 팝업 디자인')+b(325,291,56,31,12,pale)+mid(353,312,'변경',14,teal);
 a+=t(35,340,'B · 점등 테두리형   ·   표시 예시',14,muted,500)+signal(208,359,'B',examples[4],'phone',.787);
 a+=block(450,232)+title(487,'1   차량 선택');
 a+=t(35,516,'차량 앱에서 이 휴대폰을 선택해 주세요. 선택한 차량에만',14,muted,500);
 a+=t(35,539,'신호 유무, 색, 화살표, 남은 초와 디자인 번호를 보냅니다.',14,muted,500);
 a+=action(555,'페어링된 차량 선택')+action(614,'차량 연결 해제');
 a+=block(694,224)+title(730,'2   접근성 서비스   켜짐');
 a+=t(35,760,'접근성 → 설치된 앱 → NEEV 신호등',15,ink,700)+t(35,784,'→ 사용함으로 변경 → 허용',15,ink,700);
 a+=t(35,812,'네이버지도 창에서만 신호를 읽습니다. 화면 이미지는',14,muted,500)+t(35,833,'저장하거나 전송하지 않습니다.',14,muted,500);
 a+=action(850,'접근성 설정 열기');
 return a;
}
function design(){
 let a=b(0,0,416,938,0,paper);
 a+=t(21,43,'차량 팝업 디자인',22,ink,700)+end(391,42,'닫기',16,teal);
 a+=t(21,77,'신호 예시를 비교해 보세요. 선택하면 바로 저장됩니다.',14,muted,500);
 a+=b(15,97,386,51,14,'#e1e8ee')+b(245,100,153,45,12,teal);
 for(const [x,title] of [[56,'적색'],[131,'황색'],[207,'직진'],[322,'좌회전 + 직진']])
    a+=mid(x,128,title,14,x>230?white:ink);
 for(let i=0;i<6;i++){
   const y=162+i*128;
   let [k,name]=concepts[i];
   a+=b(15,y,386,119,16,i===1?pale:'#fff',i===1?teal:'none',2);
   a+=t(31,y+30,k+' · '+name,16,ink,700);
   if(i===1)a+=b(333,y+11,52,25,9,teal)+mid(359,y+29,'선택됨',12,white);
   a+=signal(208,y+44,k,examples[4],'opt'+k,.82);
 }
 return a;
}
function pair(){
 let a=b(0,0,1280,1196,0,'#e6eef1');
 a+=t(62,71,'NEEV',26,teal,800)+b(149,51,2,23,1,'#9db2b7')+t(171,71,'신호등',26,muted,600);
 a+=end(1217,70,'휴대폰 화면 예시   /   v0.3.0',22,muted,600);
 for (const [i,x] of [[0,87],[1,688]]){
   a+=mid(x+252,148,i?'팝업 디자인 선택':'차량 연결과 접근성 설정',35,ink);
   a+=b(x+21,186,462,977,49,ink)+b(x+30,195,444,959,41,paper);
   a+=tr(x+44,206,1,i?design():phone());
 }
 return a;
}
async function main(){
 fs.mkdirSync(out,{recursive:true});
 const html=fs.readFileSync(path.join(__dirname,'examples-template.html'),'utf8')
   .replace('__NIGHT__',()=>map(false,false)).replace('__DAY__',()=>map(true,false))
   .replace('/* STATIC_ART */',()=>fs.readFileSync(path.join(__dirname,'lights.js'),'utf8'));
 if(/undefined<|NaN|__NIGHT__|__DAY__/.test(html))throw Error('Invalid example page');
 fs.writeFileSync(path.join(out,'NEEV-Signal-Examples.html'),html);
 await save('map-night',1920,720,map(false));
 await save('map-day',1920,720,map(true));
 await save('car',1920,720,headUnit());
 await save('picker',1920,720,headUnit(true));
 await save('phone',1280,1196,pair());
}
main().catch(e=>{console.error(e);process.exitCode=1});
