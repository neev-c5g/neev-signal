// Rebuild the shared PNG sprite sheet from the exact design components.
// The committed asset makes the Android build independent of Node.
const {concepts,defs,lens,tr,digits}=require('./lights');
const sharp=require('sharp');
const path=require('node:path');
const tile=64, scale=2;
let content='';
for(let row=0;row<6;row++){
 const key=concepts[row][0],id='row'+key;
 content+=defs(id);
 for(let i=0;i<8;i++){
    const active=i>=4;
    if(!active && row>=4)continue;
    content+=tr(i*tile+32,row*tile+32,1,lens('RYLG'[i%4],active,key,id));
 }
}
// Ten unlabelled seven-segment digits. The app handles all text and spacing.
for(let i=0;i<10;i++){
 const x=(i%5)*32+2,y=6*64+Math.floor(i/5)*48+2;
 content+=tr(x,y-16.5,1,digits(0,50,i).split('<text')[0]);
}
const svg='<svg xmlns="http://www.w3.org/2000/svg" width="'+512*scale+'" height="'+480*scale+'" viewBox="0 0 512 480">'+content+'</svg>';
sharp(Buffer.from(svg)).png().toFile(path.join(__dirname,'../../shared/assets/signal-art.png')).then(x=>console.log(x.width,x.height,x.size));
