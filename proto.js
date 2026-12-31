/* Gens Ace D300 Plus BLE protocol (service FFF0, notify FFF1, write FFF2).
   Frame: A5 11 20 LEN CMD DATA.. SUM_LO SUM_HI ; LEN = data+1 ; SUM over bytes 1..end of data.
   Any A5 after the first byte is doubled on the wire. Charger replies with byte1 = 0x20. */
const P=(()=>{
const TYPES=['LiHv','LiPo','LiIon','LiFe','NiMH'];
const CMD={AUTH:0x40,INFO:0x42,RUN:0x43,START:0x44,STOP:0x45};
function build(cmd,data=[],dst=0x11,src=0x20){
  const b=[0xA5,dst,src,data.length+1,cmd,...data];
  let s=0;for(let i=1;i<b.length;i++)s+=b[i];
  b.push(s&255,(s>>8)&255);
  const out=[b[0]];
  for(let i=1;i<b.length;i++){out.push(b[i]);if(b[i]===0xA5)out.push(0xA5)}
  return Uint8Array.from(out);
}
function sumOk(f){let s=0;for(let i=1;i<f.length-2;i++)s+=f[i];return (s&255)===f[f.length-2]&&((s>>8)&255)===f[f.length-1]}
/* Reassembles frames from BLE chunks. Accepts escaped and, as a fallback, unescaped frames. */
class Parser{
  constructor(){this.buf=[];this.bad=0}
  push(chunk){
    this.buf.push(...chunk);const out=[];
    for(;;){
      while(this.buf.length&&this.buf[0]!==0xA5)this.buf.shift();
      if(this.buf.length<7)break;
      const r=this.tryEsc()||this.tryRaw();
      if(r==='more')break;
      if(r){out.push(Uint8Array.from(r.f));this.buf.splice(0,r.n);continue}
      this.bad++;this.buf.shift();
    }
    if(this.buf.length>400)this.buf=[];
    return out;
  }
  tryEsc(){
    const b=this.buf,f=[0xA5];let i=1;
    while(i<b.length){
      if(b[i]===0xA5){if(i+1>=b.length)return 'more';if(b[i+1]!==0xA5)return null;i++}
      f.push(b[i++]);
      if(f.length>=4&&f.length===f[3]+6)return sumOk(f)?{f,n:i}:null;
    }
    return 'more';
  }
  tryRaw(){
    const b=this.buf,n=b[3]+6;if(b.length<n)return 'more';
    const f=b.slice(0,n);return sumOk(f)?{f,n}:null;
  }
}
const u16=(f,i)=>f[i]|(f[i+1]<<8), i32=(f,i)=>(f[i]|(f[i+1]<<8)|(f[i+2]<<16)|(f[i+3]<<24));
function run(f){
  if(f.length<48)return null;
  const cells=[],res=[];
  for(let k=0;k<6;k++){const i=47+k*2;if(i+1<f.length-2){const v=u16(f,i);cells.push(v===0xFFFF?0:v)}}
  for(let k=0;k<6;k++){const i=59+k*2;if(i+1<f.length-2){const v=u16(f,i);res.push(v===0xFFFF?0:v)}}
  return {ch:f[5],status:f[6],vin:u16(f,7),type:f[9]&0x7F,cellsN:f[10]===255?0:f[10],temp:f[11],pct:f[12],
    h:f[13],m:f[14],s:f[15],err:f[16],conn:f[17],pin:u16(f,18),pout:u16(f,20)===0xFFFF?0:(u16(f,20)<<16>>16),
    vout:u16(f,22),tgtV:u16(f,24),tgtA:i32(f,26),mah:i32(f,32),amps:i32(f,36),cells,res};
}
function info(f){return f.length<23?null:{sw:f[10]+'.'+f[11]+'.'+f[12],channels:f[13]}}
const le32=v=>[v&255,(v>>8)&255,(v>>16)&255,(v>>>24)&255];
/* 30-byte task: ch, mode, type, connection, mV/cell, mA, zeros..., cell count */
function start(t){
  if(!TYPES.slice(0,4)[t.type])throw Error('type');
  return build(CMD.START,[t.ch,t.mode,t.type,t.conn,...le32(t.mv),...le32(t.ma),...Array(17).fill(0),t.cells]);
}
const hex=a=>[...a].map(x=>x.toString(16).padStart(2,'0')).join('');
const unhex=s=>Uint8Array.from((s.match(/../g)||[]).map(x=>parseInt(x,16)));
return {TYPES,CMD,build,Parser,run,info,start,hex,unhex,le32,sumOk};
})();
if(typeof module!=='undefined')module.exports=P;
