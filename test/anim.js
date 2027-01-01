// motion: every state change ends clean, Stop works mid-animation, a double tap sends one command
const {chromium}=require('playwright');const A=require('assert');const out=process.env.SHOTS;
(async()=>{const b=await chromium.launch();
const mk=async(o={},lang='en',size=[390,845],rm)=>{const p=await b.newPage({viewport:{width:size[0],height:size[1]},reducedMotion:rm?'reduce':'no-preference'});p.errs=[];p.on('pageerror',e=>p.errs.push(e.message));await p.addInitScript(l=>{localStorage.setItem('seen','1');localStorage.setItem('lang',JSON.stringify(l))},lang);await p.goto('file://'+require('path').resolve(__dirname,'../assets/index.html'));
 await p.evaluate(o=>{packs=[{id:'a',name:'F-16',type:1,cells:6,mah:5000,ma:5000},{id:'b',name:'4S 2200',type:1,cells:4,mah:2200,ma:2200}];sel={0:'a',1:'b'};demo(o)},o);await p.waitForTimeout(1500);return p};
const clean=p=>p.evaluate(()=>({mo:document.querySelectorAll('.mo').length,op:[...document.querySelectorAll('.act button,.act .wt,.bat')].filter(e=>e.style.opacity).length}));
const cmds=(p,k)=>p.evaluate(k=>tr.sent.filter(x=>x.slice(8,10)===k).length,k);
const kind=(p,k)=>p.waitForFunction(k=>cards[0].kind===k,k,{timeout:15000});
const act=(p,s)=>p.locator('.ch').first().locator(s);
const shots=async(p,n)=>{if(!out)return;for(let i=0;i<7;i++){await p.screenshot({path:out+'/'+n+i+'.png',clip:{x:0,y:0,width:390,height:460}})}};
for(const v of [0,1,2,3,4])for(const lang of ['en','he']){const p=await mk({},lang,v%2?[360,640]:[390,845]);await p.evaluate(v=>{view=v;draw()},v);
 await act(p,'.act button.go').click();await p.waitForTimeout(700);const st=p.locator('#dlg button.go');const bx=await st.boundingBox();
 await p.mouse.dblclick(bx.x+bx.width/2,bx.y+bx.height/2);await kind(p,'busy');if(v===0&&lang==='en')await shots(p,'a');
 await kind(p,'run');A.equal(await cmds(p,'44'),1,'one start');A.equal(await p.locator('.mo').count(),1,'morph shown');A.equal(await p.locator('#msg').isVisible(),false,'no banner for good news');
 if(v===0&&lang==='en')await shots(p,'b');
 if(v===3){const s=await act(p,'.act .stop').boundingBox();await p.mouse.click(s.x+s.width/2,s.y+s.height/2);await kind(p,'busy');A.equal(await cmds(p,'45')<=1,true)}
 else{await p.waitForTimeout(1500);A.deepEqual(await clean(p),{mo:0,op:0});await p.evaluate(()=>{tr.ch[0].st=3});await kind(p,'fin');if(v===0&&lang==='en')await shots(p,'c');await p.waitForTimeout(1500);A.deepEqual(await clean(p),{mo:0,op:0});await act(p,'.act .fin').click()}
 await kind(p,'idle');if(v===0&&lang==='en')await shots(p,'d');await p.waitForTimeout(1500);A.deepEqual(await clean(p),{mo:0,op:0});A.equal(await cmds(p,'45'),1,'one stop');A.equal(await p.locator('#msg').isVisible(),false);A.equal(await p.evaluate(()=>tr.ch[0].st),0);A.equal(await p.evaluate(()=>$('#dlg').open),false);A.deepEqual(p.errs,[]);await p.close()}
let p=await mk({refuse:1});await p.evaluate(()=>{let k=cards[0].kind;window.seen=[];Object.defineProperty(cards[0],'kind',{get:()=>k,set(v){if(v!==k)seen.push(v);k=v}})});await act(p,'.act button.go').click();await p.waitForTimeout(700);await p.locator('#dlg button.go').click();await p.waitForFunction(()=>seen.length>1);A.deepEqual(await p.evaluate(()=>seen),['busy','idle']);await p.waitForTimeout(1500);A.deepEqual(await clean(p),{mo:0,op:0});A.equal(await act(p,'.act button.go').isVisible(),true);A((await p.locator('.ch').first().locator('.pbx p').textContent()).length>5);A.equal(await p.locator('#msg').isVisible(),false);A.deepEqual(p.errs,[]);
p=await mk({},'en',[390,845],true);await act(p,'.act button.go').click();await p.locator('#dlg button.go').click();A.equal(await p.evaluate(()=>$('#dlg').open),false);await kind(p,'run');A.equal(await p.locator('.mo').count(),0);
p=await mk({stopAll:1});await p.evaluate(()=>{tr.ch.forEach(h=>Object.assign(h,{st:1,type:1,mv:4200}))});await kind(p,'run');await p.waitForTimeout(1000);await act(p,'.act .stop').click();await kind(p,'idle');await p.waitForTimeout(500);A.equal(await p.locator('.ch').nth(1).locator('.pbx').isVisible(),true,'warn on the channel that stopped too');A((await p.locator('.ch').nth(1).locator('.pbx p').textContent()).includes('B'));A.equal(await p.locator('.ch').first().locator('.pbx').isVisible(),false);
console.log('ANIM OK');await b.close()})().catch(e=>{console.error(e);process.exit(1)});
