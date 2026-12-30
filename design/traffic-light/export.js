const fs=require('node:fs');
const sharp=require('sharp');
const {concepts,examples,render,box,circle,path,txt,tr}=require('./lights');
const doc=(s,w,h,scale=1)=>'<svg xmlns="http://www.w3.org/2000/svg" width="'+(w*scale)+'" height="'+(h*scale)+'" viewBox="0 0 '+w+' '+h+'">'+s+'</svg>';
const save=(name,source)=>sharp(Buffer.from(source)).png().toFile(name);
function board(first,second,headline){
 const W=1320,H=1050;
 let o=box(0,0,W,H,0,'#e9eff3');
 o+=txt(51,61,'NEEV',24,'#006e5c',800,'start',1.6,'Helvetica Neue, Arial, sans-serif');
 o+=box(144,43,1.6,20,.8,'#b0c0c5');
 o+=txt(163,61,'차량용 신호등',21,'#364e60',600);
 o+=txt(1270,60,'4구 기준    /    디자인 시안',20,'#506879',500,'end');
 o+=txt(48,126,headline,42,'#102537',800,'start',-1.5);
 const a=examples[first],b=examples[second];
 const x1=544,x2=1032;
 o+=txt(54,186,'표시 방식',21,'#485f70',600);
 o+=txt(x1,186,a[0],22,'#213a4b',700,'middle');
 o+=txt(x2,186,b[0],22,'#213a4b',700,'middle');
 for(let i=0;i<concepts.length;i++){
    const [k,title,note]=concepts[i],y=207+i*136;
    o+=box(35,y,1250,123,19,'#ffffff');
    o+=box(57,y+23,36,36,10,'#dcefe9');
    o+=txt(75,y+49,k,22,'#006755',700,'middle',0,'Helvetica Neue, Arial, sans-serif');
    o+=txt(106,y+51,title,26,'#10273a',700,'start',-.7);
    o+=txt(58,y+92,note,19.5,'#526879',500,'start',-.3);
    o+=box(297,y+10,1.3,103,.65,'#e1e8ee');
    o+=box(787,y+22,1.3,79,.65,'#e1e8ee');
    for(const [x,e,side] of [[x1,a,'r'],[x2,b,'g']]){
       let artwork=render(k,e,k+side);
       const scale=1.205;
       o+=tr(x-artwork.w*scale/2,y+(123-76*scale)/2,scale,artwork.svg);
    }
 }
 return doc(o,W,H,1);
}
async function main(){
 await save('compare.png',board(0,4,'꺼진 등과 켜진 등, 여섯 가지 표현'));
 await save('phases.png',board(1,3,'황색과 직진 녹색 표시'));
 const marks=new Set();
 for(const [k] of concepts) for(const ex of examples){
   const a=render(k,ex,'x');
   if(a.w>346||a.h>76||a.svg.includes('NaN')||a.svg.includes('undefined'))throw Error(k);
   if(!ex[1] && a.svg!=='')throw Error('hidden');
   if((ex[2]==null)===a.svg.includes('>초</text>'))throw Error('counter');
   if(ex[1]){
     const im=await sharp(Buffer.from(doc(a.svg,a.w,76))).png().toBuffer();
     const m=await sharp(im).metadata();
     if(m.width!=a.w||m.height!=76)throw Error('size');
     marks.add(k+'-'+ex[0]);
   }
 }
 console.log('Verified',marks.size,'visible UI examples and 6 hidden states');
 if(fs.existsSync('compare-template.html')){
   const js=fs.readFileSync('lights.js','utf8');
   fs.writeFileSync('compare.html',fs.readFileSync('compare-template.html','utf8').replace('/* COMPONENT */',()=>js));
 }
}
main().catch(e=>{console.error(e);process.exitCode=1});
