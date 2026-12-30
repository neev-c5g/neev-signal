// Four-lens concept artwork at native 76-pixel height. No device or map data.
const concepts=[
  ['A','렌즈형','유리 질감과 어두운 원색'],
  ['B','점등 테두리형','켜진 등에만 흰 테두리'],
  ['C','LED형','점등 무늬와 전자식 숫자'],
  ['D','윤곽형','꺼지면 윤곽만, 켜지면 채움'],
  ['E','소형','켜진 등만 크게 표시'],
  ['F','문자 병기형','기호와 신호명을 함께 표시']
];
const examples=[
  ['적색','R',42,'적색'], ['황색','Y',null,'황색'], ['좌회전','L',9,'좌회전'],
  ['직진','G',32,'직진'], ['좌회전 + 직진','LG',15,'좌회전·직진'],
  ['적색 + 좌회전','RL',12,'적색·좌회전'], ['세 자리','R',111,'적색'],
  ['초 정보 없음','R',null,'적색'],['신호 없음','',null,'']
];
const paint={
 R:{main:'#ff3634',hi:'#ff7971',lo:'#d70b10',edge:'#ffaba0',tone:'#802c2c',rim:'#b53e3b',dull:'#501c20',dim:'#371a1f'},
 Y:{main:'#ffb710',hi:'#ffdc59',lo:'#f88200',edge:'#ffe394',tone:'#775317',rim:'#b2802a',dull:'#483512',dim:'#332a18'},
 G:{main:'#13ed82',hi:'#6affae',lo:'#01bd55',edge:'#a0ffd1',tone:'#0a6445',rim:'#23865e',dull:'#0b3e2c',dim:'#103527'}
};
paint.L=paint.G;
function txt(x,y,s,size,color,weight=600,anchor='start',ls=0,font='Apple SD Gothic Neo, Malgun Gothic, sans-serif'){
 return '<text x="'+x+'" y="'+y+'" font-family="'+font+'" font-size="'+size+'" font-weight="'+weight+'" fill="'+color+'" text-anchor="'+anchor+'" letter-spacing="'+ls+'">'+s+'</text>';
}
function box(x,y,w,h,r,fill,stroke='none',sw=1){
 return '<rect x="'+x+'" y="'+y+'" width="'+w+'" height="'+h+'" rx="'+r+'" fill="'+fill+'" stroke="'+stroke+'" stroke-width="'+sw+'"/>';
}
function circle(x,y,r,fill,stroke='none',sw=1){
 return '<circle cx="'+x+'" cy="'+y+'" r="'+r+'" fill="'+fill+'" stroke="'+stroke+'" stroke-width="'+sw+'"/>';
}
function path(d,fill,stroke='none',sw=1){
 return '<path d="'+d+'" fill="'+fill+'" stroke="'+stroke+'" stroke-width="'+sw+'" stroke-linejoin="round" stroke-linecap="round"/>';
}
function tr(x,y,s,content){
 return '<g transform="translate('+x+' '+y+') scale('+s+')">'+content+'</g>';
}
function arr(color,line='none',sw=1,size=1){
 return tr(0,0,size,path('M-18.6 0 L-2.3 -15.6 Q-.6 -17 -.6 -14.3 L-.6 -5.55 H15.7 Q17 -5.55 17 -4.2 V4.2 Q17 5.55 15.7 5.55 H-.6 V14.3 Q-.6 17 -2.3 15.6 Z',color,line,sw));
}
function defs(id){
 const gradient=(name,stops,attr='',kind='linearGradient')=>'<'+kind+' id="'+id+name+'" '+attr+'>'+stops.map(s=>'<stop offset="'+s[0]+'" stop-color="'+s[1]+'" stop-opacity="'+(s[2]===undefined?1:s[2])+'"/>').join('')+'</'+kind+'>';
 const vertical='x1="0%" x2="0%" y1="0%" y2="100%"';
 let out=gradient('base',[[0,'#222934'],[.5,'#10151c'],[1,'#090c11']],vertical)
 + gradient('rim',[[0,'#020408'],[.6,'#171e25'],[1,'#64707a']],vertical)
 + gradient('tint',[[0,'#ffffff',.14],[1,'#ffffff',0]],vertical);
 for(let k of 'RYG'){
  const c=paint[k];
  out+=gradient(k+'lit',[[0,c.hi],[.62,c.main],[1,c.lo]],'cx="48%" cy="41%" r="61%"','radialGradient')
    +gradient(k+'off',[[0,c.dull],[.63,c.dim],[1,'#0d1015']],'cx="48%" cy="51%" r="58%"','radialGradient')
    +gradient(k+'halo',[[0,c.main,.36],[.58,c.main,.32],[.76,c.main,.14],[1,c.main,0]],'','radialGradient');
 }
 return '<defs>'+out+'</defs>';
}
function watch(x,w,sec,kind){
 if(sec==null)return '';
 if(kind==='C')return digits(x,w,sec);
 const ink=kind==='E'?'#101b27':'#f7faff';
 const unit=kind==='E'?'#313f4c':'#c7d1dc';
 const s=''+sec;
 const size=s.length===3?39:48;
 const digitW=s.length===3?22:27;
 const cx=x+w/2;
 const start=cx-(s.length*digitW+23)/2;
 let o='';
 for(let i=0;i<s.length;i++)o+=txt(start+digitW*(i+.5),38+size*.36,s[i],size,ink,700,'middle',0,'Helvetica Neue, Arial, sans-serif');
 o+=txt(start+digitW*s.length+13,53,'초',20,unit,600,'middle');
 return o;
}
function digits(x,w,sec){
 const s=String(sec), scale=s.length>2?.83:1;
 const rows=['abcdef','bc','abdeg','abcdg','bcfg','acdfg','acdefg','abc','abcdefg','abcdfg'];
 const pieces=['M4 0H20L22 2L18 6H6L2 2Z','M23 3L25 5V18L22 21L19 18V7Z','M22 22L25 25V38L23 40L19 36V25Z','M4 43L2 41L6 37H18L22 41L20 43Z','M1 40L-1 38V25L2 22L5 25V36Z','M1 3L5 7V18L2 21L-1 18V5Z','M2.8 21.5L6 18.5H18L21.2 21.5L18 24.5H6Z'];
 let o='';
 for(let i=0;i<s.length;i++){
   const d=rows[Number(s[i])];
   o+=tr(29*i,0,1,pieces.map((seg,j)=>path(seg,d.includes('abcdefg'[j])?'#f6fbff':'#222a31')).join(''));
 }
 const X=x+(w-29*s.length*scale-21)/2;
 return tr(X,38-21.5*scale,scale,o)+txt(X+29*s.length*scale+11,54,'초',19,'#d7e0e8',600,'middle');
}
function lens(k,on,kind,id){
 const c=paint[k], a=k==='L';
 const fill=key=>'url(#'+id+(a?'G':k)+key+')';
 let s='';
 if(kind==='A'){
   s+=circle(0,0,23.5,'url(#'+id+'rim)')+circle(0,0,21.8,'#030609');
   if(on)s+=circle(0,0,29,fill('halo'));
   if(a){
     s+=circle(0,0,20.5,'#071710',on?'#347758':'#203f34',1);
     if(on)s+=arr(c.hi,'#18915c',2,1);
     s+=arr(on?c.main:'#21644c',on?'#6cffa5':'#397a60',.9,1);
   } else {
     s+=circle(0,0,20.3,fill(on?'lit':'off'),on?c.edge:c.tone,on?1.2:1);
     s+=path('M-15 -9 Q-8 -23 9 -15 Q15 -12 15 -8 Q-4 -14 -15 -5Z','url(#'+id+'tint)');
   }
 }else if(kind==='B'){
   s+=circle(0,0,22,on?'#0a1016':c.dim,on?'#f7fbff':c.tone,on?2.7:1.35);
   if(a){
     s+=arr(on?c.main:'#237256','none',0,on?.97:.91);
   }else s+=circle(0,0,17.8,on?c.main:c.dull);
 }else if(kind==='C'){
   if(on)s+=circle(0,0,25.5,fill('halo'));
   s+=circle(0,0,22.6,'#070b0f',on?c.rim:'#393f45',1.25);
   let dots='';
   for(let yi=-5;yi<=5;yi++)for(let xi=-5;xi<=5;xi++){
      const x=xi*3.65,y=yi*3.65;
      if(x*x+y*y>19.6*19.6)continue;
      let emits=!a || ((xi>=-5 && xi<=-1 && Math.abs(yi)<=xi+5) || (xi>=-1 && xi<=4 && Math.abs(yi)<=1));
      dots+=circle(x,y,emits?(on?1.61:1.39):1.22,emits?(on?(a?c.hi:c.main):c.tone):'#1e2c2a');
   }
   s+=dots;
 }else if(kind==='D'){
   if(a)s+=arr(on?c.main:'none',on?c.main:'#298563',on?1:2.9,1.02);
   else s+=circle(0,0,on?20.5:19.2,on?c.main:'none',on?c.main:c.rim,on?1:3);
 }else if(kind==='E'){
   if(a)s+=arr('#00894c','none',0,1.34);
   else s+=circle(0,0,23.5,k==='R'?'#ef2627':k==='Y'?'#ffae00':'#00a75b',k==='R'?'#ca161b':k==='Y'?'#e49b00':'#008e49',1.25);
 }else if(kind==='F'){
   s+=a?arr(c.main,'none',0,.92):circle(0,0,16.5,c.main);
 }
 return s;
}
function render(kind,example,id='sig'){
 const [name,active,sec,label]=example;
 const full='ABCD'.includes(kind);
 const sep=kind==='D',white=kind==='E',caption=kind==='F',digital=kind==='C';
 const pattern=full?'RYLG':active;
 const step=caption?39:white?56:52;
 const left=full?36:white?40:32;
 const lensWidth=full?228:white?80+(pattern.length-1)*step:228;
 const timerW=sec===null?0:sep?110:118;
 const w=lensWidth+timerW+(sec!==null&&sep?8:0);
 let s=defs(id);
 if(active.length===0)return {w:346,h:76,svg:''};
 if(sep){
   s+=box(1,1,lensWidth-2,74,37,'#0d141b','#42505a',1.25);
   if(sec!==null)s+=box(lensWidth+8,1,timerW-1,74,20,'#0d141b','#42505a',1.25);
 }else{
   const base=white?'#f6faff':kind==='A'?'url(#'+id+'base)':digital?'#060a0e':'#0b1119';
   s+=box(1,1,w-2,74,white?36:digital?11:20,base,white?'#c5d0da':digital?'#52616b':'#47545f',1.6);
   if(sec!==null)s+=box(lensWidth,16,1.4,44,.7,white?'#bec8d1':'#3b4854');
 }
 for(let i=0;i<pattern.length;i++){
   const k=pattern.charAt(i);
   s+=tr(left+i*step,38,1,lens(k,active.includes(k),kind,id));
 }
 if(caption){
   const x0=left+(pattern.length-1)*step+31;
   s+=txt(x0,47,label,pattern.length>1?24:27,'#f6faff',700,'start',-.7);
 }
 s+=watch(lensWidth+(sep?8:0),timerW,sec,kind);
 return {w,h:76,svg:s};
}
if(typeof module!=='undefined')module.exports={concepts,examples,render,box,circle,path,txt,tr,defs,lens,digits};
