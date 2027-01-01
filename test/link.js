const {chromium}=require('playwright');const A=require('assert');(async()=>{const b=await chromium.launch();
const packsJS=()=>{packs=[{id:'a',name:'a',type:1,cells:6,mah:5000,ma:1000},{id:'b',name:'b',type:1,cells:4,mah:2200,ma:1000}];sel={0:'a',1:'b'}};
const mk=async(nat)=>{const p=await b.newPage({viewport:{width:420,height:845}});p.errs=[];p.on('pageerror',e=>p.errs.push(e.message));
 if(nat)await p.addInitScript(()=>{const st=window.setTimeout.bind(window);window.calls=[];window.Native={timer(i,ms){st(()=>onNative({t:'timer',i}),ms)},service(on,t){calls.push(['svc',on,t])},notify(t){calls.push(['notify',t])},reconnect(){},connect(){},disconnect(){},scan(){},stopScan(){},write(){}};
   });
 await p.addInitScript(()=>{localStorage.setItem('seen','1');localStorage.getItem('lang')||localStorage.setItem('lang','"he"')});await p.goto('file://'+require('path').resolve(__dirname,'../assets/index.html'));await p.evaluate(packsJS);await p.evaluate(()=>demo());await p.waitForTimeout(1500);return p};
const run=p=>p.evaluate(()=>{tr.ch.forEach(h=>{h.st=1;h.type=1;h.mv=4200;h.ma=1000})});
for(const nat of [false,true]){
 let p=await mk(nat);await run(p);await p.waitForTimeout(900);
 // charger stops answering; one channel finishes meanwhile
 await p.evaluate(()=>{tr.opt.hang=true;tr.ch[0].st=3});await p.waitForTimeout(5800);
 await p.waitForTimeout(4000);
 const o=await p.evaluate(()=>({st:S.ch.map(r=>r.status),ready:S.ready,re:tr.reopens,m:document.querySelector('#msg span').textContent,h:document.querySelector('#st').textContent,c:window.calls}));console.log(nat?'native':'web',JSON.stringify(o));
 A.deepEqual(o.st,[3,1]);A(o.ready&&o.re>=1);if(nat)A(o.c.some(x=>x[0]==='notify'&&x[1].includes('הושלמה')));
 // explicit drop, connection refused for a while, then back
 await p.evaluate(()=>{tr.opt.noConn=true;dropped()});await p.waitForTimeout(3500);A.equal(await p.evaluate(()=>S.ready),false);A.equal(await p.textContent('#bcon'),'ניתוק');
 await p.evaluate(()=>{tr.opt.noConn=false;resumed()});await p.waitForTimeout(1800);A.equal(await p.evaluate(()=>S.ready),true);console.log('  back after resume');
 // user disconnect stops retrying
 await p.evaluate(()=>{tr.opt.noConn=true;dropped();window.t0=tr});await p.waitForTimeout(400);await p.click('#bcon');const n=await p.evaluate(()=>t0.reopens);await p.waitForTimeout(5000);
 A.equal(await p.evaluate(()=>t0.reopens),n);A.equal(await p.textContent('#st'),'לא מחובר');if(nat)A.equal(await p.evaluate(()=>calls.filter(c=>c[0]==='svc').pop()[1]),false);A.deepEqual(p.errs,[]);console.log('  user disconnect is final')}
// link lost right after START with a wrong type: guard must still stop it after reconnect
let p=await mk(true);await p.evaluate(()=>{tr.opt.liar=true;const o=tr.send;tr.send=function(b){const r=o.call(this,b);if(b[4]===0x44)setTimeout(()=>{dropped()},30);return r}});
await p.locator('.ch').first().getByRole('button',{name:'טען',exact:true}).click();await p.getByRole('button',{name:'התחל'}).click();await p.waitForTimeout(6500);console.log('guard',await p.evaluate(()=>tr.ch[0].st),await p.evaluate(()=>[document.querySelector('#msg span').textContent,...[...document.querySelectorAll('.pbx:not([hidden]) p')].map(x=>x.textContent)].join('')));A.equal(await p.evaluate(()=>tr.ch[0].st),0);
// dead link discovered only when pressing start / stop
p=await mk(true);await p.evaluate(()=>{tr.opt.hang=true});await p.locator('.ch').first().getByRole('button',{name:'טען',exact:true}).click();await p.getByRole('button',{name:'התחל'}).click();await p.waitForTimeout(6000);
console.log('start over dead link',await p.evaluate(()=>[tr.ch[0].st,tr.reopens,tr.sent.filter(x=>x.slice(8,10)==='44').length]),await p.evaluate(()=>[document.querySelector('#msg span').textContent,...[...document.querySelectorAll('.pbx:not([hidden]) p')].map(x=>x.textContent)].join('')));A.deepEqual(await p.evaluate(()=>[tr.ch[0].st,tr.sent.filter(x=>x.slice(8,10)==='44').length]),[1,1]);
await p.evaluate(()=>{tr.opt.hang=true});await p.locator('.ch').first().getByRole('button',{name:'עצור'}).click();await p.waitForTimeout(7000);A.equal(await p.evaluate(()=>tr.ch[0].st),0);console.log('stop over dead link',await p.evaluate(()=>[document.querySelector('#msg span').textContent,...[...document.querySelectorAll('.pbx:not([hidden]) p')].map(x=>x.textContent)].join('')));A.deepEqual(p.errs,[]);
await b.close();console.log('LINK OK')})().catch(e=>{console.error(e);process.exit(1)})
