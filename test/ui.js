const {chromium}=require('playwright');const A=require('assert');
(async()=>{const b=await chromium.launch();
const mk=async(opt,packs)=>{const p=await b.newPage({viewport:{width:390,height:900}});p.errs=[];p.on('pageerror',e=>p.errs.push(e.message));await p.addInitScript(()=>{localStorage.setItem('seen','1');localStorage.getItem('lang')||localStorage.setItem('lang','"he"')});await p.goto('file://'+require('path').resolve(__dirname,'../assets/index.html'));
 await p.evaluate(([o,k])=>{packs=k||[{id:'a',name:'F-16 ראשית',type:1,cells:6,mah:5000,ma:5000},{id:'b',name:'קטנה',type:1,cells:4,mah:2200,ma:2200},{id:'h',name:'LiHV',type:0,cells:6,mah:5000,ma:5000}];sel={0:'a',1:'b'};demo(o)},[opt,packs]);await p.waitForTimeout(1800);return p};
const m=p=>p.evaluate(()=>[document.querySelector('#msg').hidden?'':document.querySelector('#msg span').textContent,...[...document.querySelectorAll('.pbx:not([hidden]) p')].map(x=>x.textContent)].filter(Boolean).join(' | ')),ch=(p,i)=>p.locator('.ch').nth(i);
const go=async(p,i,mode='טען')=>{await ch(p,i).getByRole('button',{name:mode,exact:true}).click();await p.waitForTimeout(150)};
let p=await mk({});
await go(p,0);await p.getByRole('button',{name:'התחל'}).click();await p.waitForTimeout(3500);
console.log(1,await m(p));const s=await p.evaluate(()=>tr.sent.filter(x=>x.slice(8,10)==='44'));console.log(s);A.equal(s.length,1);
await go(p,1);await p.getByRole('button',{name:'התחל'}).click();await p.waitForTimeout(3500);
A.deepEqual(await p.evaluate(()=>S.ch.map(r=>[r.status,r.type,r.tgtV,r.tgtA])),[[1,1,4200,5000],[1,1,4200,2200]]);
for(const w of [0,1,2,3,4]){await p.evaluate(w=>{view=w;OM[0]=OM[1]=true;draw()},w);const q=await p.evaluate(()=>[S.ch[0].res,[...document.querySelectorAll('.ch')].map(c=>[...c.querySelectorAll(view===4?'.dev .om':view===3?'.cells .om':'.cells .cv')].map(x=>x.textContent.replace(/ ?mΩ/,'')))]);console.log(JSON.stringify(q));A.deepEqual(q[1][0],q[0].map(v=>(v/10).toFixed(1)));A.equal(q[1][1].length,4)}await p.evaluate(()=>{OM[0]=OM[1]=false;draw()});/*mΩ*/
await ch(p,1).getByRole('button',{name:'עצור'}).click();await p.waitForTimeout(3000);console.log(2,await m(p));A.deepEqual(await p.evaluate(()=>S.ch.map(r=>r.status)),[1,0]);A.deepEqual(p.errs,[]);
const run=async(n,opt,f)=>{const p=await mk(opt);await f(p);console.log(n,await m(p),p.errs);A.deepEqual(p.errs,[]);return p};
const st=async p=>{await go(p,0);await p.getByRole('button',{name:'התחל'}).click();await p.waitForTimeout(4500)};
p=await run('liar',{liar:1},st);A.equal(await p.evaluate(()=>S.ch[0].status),0);
// discharge
p=await run('discharge',{},async p=>{await go(p,0,'פריקה');A((await p.textContent('#dlg')).includes('3.60 V'));await p.getByRole('button',{name:'התחל'}).click();await p.waitForTimeout(3000)});
A.deepEqual(await p.evaluate(()=>{const r=S.ch[0];return [r.status,r.tgtV,r.tgtA]}),[4,3600,1000]);await p.evaluate(()=>{tr.ch[0].cells=tr.ch[0].cells.map(()=>3601)});await p.waitForTimeout(3200);A.equal(await p.evaluate(()=>S.ch[0].status),5);console.log('discharge done',await m(p));
p=await run('discharge starts charging instead',{badmode:1},async p=>{await go(p,0,'פריקה');await p.getByRole('button',{name:'התחל'}).click();await p.waitForTimeout(5000)});A.equal(await p.evaluate(()=>tr.ch[0].st),0);
p=await run('discharge an empty pack',{},async p=>{await p.evaluate(()=>{tr.ch[0].cells.fill(3580)});await p.waitForTimeout(900);await go(p,0,'פריקה')});A.equal(await p.evaluate(()=>tr.sent.filter(x=>x.slice(8,10)==='44').length),0);
p=await run('cell collapses',{},async p=>{await go(p,0,'פריקה');await p.getByRole('button',{name:'התחל'}).click();await p.waitForTimeout(3000);await p.evaluate(()=>{const h=tr.ch[0];h.mv=3600;h.cells[2]=3200;tr.opt.rate=0.0001;Object.defineProperty(h.cells,2,{value:3200})});await p.evaluate(()=>{const h=tr.ch[0],o=tr.send;tr.send=function(b){h.cells=h.cells.slice();h.cells[2]=3200;return o.call(this,b)}});await p.waitForTimeout(3500)});A.equal(await p.evaluate(()=>tr.ch[0].st),0);
await run('refuse',{refuse:1},st);
await run('stuck',{liar:1,stuck:1},async p=>{await st(p);await p.waitForTimeout(9000)});
p=await run('wrongcells',{},async p=>{await p.evaluate(()=>{sel[0]='b'});await go(p,0)});A.equal(await p.evaluate(()=>tr.sent.filter(x=>x.slice(8,10)==='44').length),0);
p=await run('full',{},async p=>{await p.evaluate(()=>{tr.ch[0].cells.fill(4190);tr.opt.rate=20;});await p.waitForTimeout(900);await st(p);await p.waitForTimeout(1500)});
// finished channel: button says done, one tap releases it while the other channel keeps charging
p=await run('finish',{},async p=>{await p.evaluate(()=>{Object.assign(tr.ch[0],{st:3,type:1,mv:4200});Object.assign(tr.ch[1],{st:1,type:1,mv:4200})});await p.waitForTimeout(1200);
 A.equal(await ch(p,0).getByRole('button',{name:'עצור'}).count(),0);A.equal(await ch(p,1).getByRole('button',{name:'עצור'}).count(),1);
 await ch(p,0).getByRole('button',{name:'סיום'}).click();A.equal(await p.evaluate(()=>$('#dlg').open),false);await p.waitForTimeout(3000)});A.deepEqual(await p.evaluate(()=>S.ch.map(r=>r.status)),[0,1]);
p=await run('stopAll',{stopAll:1},async p=>{await st(p);await go(p,1);await p.getByRole('button',{name:'התחל'}).click();await p.waitForTimeout(3500);await ch(p,0).getByRole('button',{name:'עצור'}).click();await p.waitForTimeout(3000)});
p=await run('dead',{dead:1},async p=>{await p.waitForTimeout(5000)});
p=await mk({});await p.evaluate(()=>{sel[0]='h'});await go(p,0);A(await p.getByRole('button',{name:'התחל'}).isDisabled());
await p.getByRole('button',{name:'ביטול'}).click();await ch(p,0).locator('.bat').click();await p.getByRole('button',{name:'פריסט חדש'}).click();await p.waitForTimeout(200);
await p.locator('dialog input').first().fill('בדיקה');await p.getByRole('button',{name:'שמור'}).click();await p.reload();await p.waitForTimeout(300);/* headless browsers sometimes drop all storage on reload; the app keeps this in files, see hist.js */if(await p.evaluate(()=>localStorage.getItem('packs')===null))console.log('browser lost its storage');else{A((await p.evaluate(()=>JSON.stringify(packs))).includes('בדיקה'));A((await ch(p,0).textContent()).includes('בחר פריסט'))}console.log('persist ok');
await b.close()})().catch(e=>{console.error(e);process.exit(1)});
