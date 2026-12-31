const P=require('../proto.js'),A=require('assert');
for(const [t,h] of require('./cases.json'))A.equal(P.hex(P.start(t)),h);
A.equal(P.hex(P.build(0x40,[...Buffer.from('GREPOW')])),'a51120074047524550 4f57'.replace(/ /g,'')+P.hex(P.build(0x40,[...Buffer.from('GREPOW')])).slice(-4));
// round trip with random payload, random chunking, noise, escaped + raw
let n=0;for(let k=0;k<3000;k++){const d=Array.from({length:70},()=>Math.random()<.15?0xA5:Math.random()*256|0);
 const e=[...P.build(0x43,d,0x20,0x11)],p=new P.Parser();let got=[];const s=[1,2,3,...e,...e];
 for(let i=0;i<s.length;){const c=1+(Math.random()*25|0);got.push(...p.push(s.slice(i,i+c)));i+=c}
 if(got.length===2&&got.every(g=>P.hex(g.slice(5,75))===P.hex(d)))n++}
console.log('roundtrip',n,'/ 3000');A(n===3000);
// a corrupted frame is never accepted
let acc=0;for(let k=0;k<3000;k++){const e=[...P.build(0x43,Array.from({length:70},()=>Math.random()*160|0),0x20,0x11)];e[10]^=1<<(Math.random()*7|0);acc+=new P.Parser().push(e).length}
console.log('corrupt accepted',acc);A.equal(acc,0);console.log('ok');
