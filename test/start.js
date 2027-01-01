// a start from a battery tag must survive a slow charger and a busy phone; the user's own battery names
const {chromium}=require('playwright');const A=require('assert');const out=process.env.SHOTS;(async()=>{const b=await chromium.launch();
const mk=async(lang='he')=>{const cx=await b.newContext({viewport:{width:390,height:845},deviceScaleFactor:2,reducedMotion:'reduce'});const p=await cx.newPage();p.errs=[];p.on('pageerror',e=>p.errs.push(e.message));
 await p.addInitScript(lang=>{const st=setTimeout.bind(window);window.tag='';window.Native={timer(i,ms){st(()=>onNative({t:'timer',i}),ms)},service(){},notify(){},reconnect(){},connect(){},disconnect(){},write(){},tagged(){const x=tag;tag='';return x},nfc(){return 'on'},tagWrite(){},put(k,x){const f=JSON.parse(window.name||'{}');f[k]=x;window.name=JSON.stringify(f);return true},get(k){return JSON.parse(window.name||'{}')[k]||''}};
  localStorage.setItem('seen','1');localStorage.setItem('lang',JSON.stringify(lang));if(!localStorage.getItem('packs'))localStorage.setItem('packs',JSON.stringify([{id:'s6',name:'6S 7000',type:1,cells:6,mah:7000,ma:7000,da:1000}]))},lang);
 await p.goto('file://'+require('path').resolve(__dirname,'../assets/index.html'));await p.evaluate(()=>{demo({rate:3});S.demo=false});await p.waitForTimeout(1600);return p};
const read=async(p,id='t1')=>{await p.evaluate(id=>{lastTid='';tag=JSON.stringify([2,id,'s6','6S 7000',1,6,7000,7000,1000]);onNative({t:'nfc'})},id);await p.waitForTimeout(600)};
const shot=(p,n)=>out?p.screenshot({path:out+'/'+n+'.png'}):0;
const got=p=>p.evaluate(()=>({st:tr.ch[0].st,n:tr.sent.filter(x=>x.slice(8,10)==='44').length,m:[...document.querySelectorAll('.pbx:not([hidden]) p')].map(x=>x.textContent).join(),d:diary[diary.length-1]}));
const go=async(name,prep,ms,st)=>{const p=await mk();await prep(p);await read(p);await p.locator('.qa').nth(0).click();await p.waitForTimeout(ms);const g=await got(p);console.log(name,JSON.stringify(g));A.equal(g.st,st,name);A.equal(!!g.m,st===0,name+': a failure always says so');A(/^.*CH[AB] tag t1/.test(g.d),'in the diary');A.deepEqual(p.errs,[]);return p};
await go('normal',async()=>{},2500,1);
await go('lost command',p=>p.evaluate(()=>{const o=tr.send;let n=0;tr.send=function(b){if(b[4]===0x44&&!n++)return;return o.call(this,b)}}),5500,1);
await go('refused once',p=>p.evaluate(()=>{const o=tr.send;let n=0;tr.send=function(b){tr.opt.refuse=b[4]===0x44&&!n++;return o.call(this,b)}}),4000,1);
await go('cells found one by one',p=>p.evaluate(()=>{const h=tr.ch[0],c=h.cells.slice();h.cells=[c[0],c[1],c[2],0,0,0];setTimeout(()=>{h.cells=c},1500)}),5000,1);
await go('cells vanish for a moment',p=>p.evaluate(()=>{const o=tr.send;let n=0;tr.send=function(b){if(b[4]===0x44&&!n++){const h=tr.ch[0],c=h.cells;h.cells=[0,0,0,0,0,0];setTimeout(()=>h.cells=c,350);return}return o.call(this,b)}}),6000,1);
await go('another battery is really there',p=>p.evaluate(()=>{const h=tr.ch[0];h.cells=[3800,3801,3802,0,0,0]}),4000,0);
await go('charger never answers the start',p=>p.evaluate(()=>{const o=tr.send;tr.send=function(b){if(b[4]===0x44)return;return o.call(this,b)}}),21000,0);
// own name: from the list, touch the battery, type, touch the next one
let p=await mk();await read(p);await p.locator('#dlg .row button').last().click();await read(p,'t2');await p.locator('#dlg .row button').last().click();await p.waitForTimeout(300);await p.locator('#bmy').click();await p.waitForTimeout(300);await read(p);A.equal(await p.locator('.nm').count(),1);await shot(p,'n1');
await p.locator('.nm').click();A.equal(await p.evaluate(()=>document.activeElement.tagName),'INPUT');await p.keyboard.type('סוללה 1');await p.waitForTimeout(300);await shot(p,'n2');
await read(p,'t2');A.equal(await p.locator('.nm h2').textContent(),'6S 7000');A.equal(await p.evaluate(()=>tags.t1.n),'סוללה 1','kept without pressing save');
await p.locator('.nm').click();await p.keyboard.type('סוללה 2');await p.keyboard.press('Enter');A.equal(await p.locator('.nm h2').textContent(),'סוללה 2');await p.waitForTimeout(200);await shot(p,'n3');
await p.locator('.nm').click();A.equal(await p.evaluate(()=>onBack()),true);A.equal(await p.locator('.nm').count(),1,'Back leaves the editing only');await p.evaluate(()=>onBack());await p.waitForTimeout(300);A.deepEqual(await p.locator('.mr b').allTextContents().then(x=>x.sort()),['סוללה 1','סוללה 2']);await shot(p,'n4');
await p.evaluate(()=>closeD());await p.waitForTimeout(300);await read(p);A.equal(await p.locator('#port').textContent(),'סוללה 1');await shot(p,'n5');await p.locator('.qa').nth(0).click();await p.waitForTimeout(3000);A.equal(await p.locator('.ch').first().locator('.bat b').textContent(),'סוללה 1');await shot(p,'n6');
await p.reload();await p.waitForTimeout(300);A.deepEqual(await p.evaluate(()=>[tags.t1.n,tags.t2.n]),['סוללה 1','סוללה 2']);
// an empty name goes back to the preset's
await p.locator('#bmy').click();await read(p,'t2');await p.locator('.nm').click();await p.keyboard.press('Backspace');await p.keyboard.press('Enter');A.equal(await p.locator('.nm h2').textContent(),'6S 7000');A.deepEqual(p.errs,[]);
await b.close();console.log('START OK')})().catch(e=>{console.error(e);process.exit(1)})
