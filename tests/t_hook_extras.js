// v184 app-only pause-menu rows, log sharing, and native orientation / keep-screen-on for FULL and TV view
const assert=require('node:assert');const {open}=require('./harness');
const H={bufferMs:150};
// what actually renders (CSS can override the hidden attribute)
const rowHidden=async(t,id)=>{await t.E("openPause()");const h=await t.page.evaluate(i=>{const e=document.getElementById(i);return !e||getComputedStyle(e).display==='none';},id);await t.E("closePause()");return h;};
const last=async(t,name)=>(await t.calls()).filter(c=>c[0]===name).pop();
const cases={
 async app_rows(){const t=await open({host:H});try{
   assert.strictEqual(await rowHidden(t,'bufRow'),false);assert.strictEqual(await rowHidden(t,'quitRow'),false);
   assert.strictEqual(await rowHidden(t,'bgModeRow'),true);
   assert.strictEqual(await t.page.evaluate(()=>document.querySelector('#bgRow span').textContent),'keep playing in background');
   assert.strictEqual(await t.page.evaluate(()=>document.querySelector('#bufRow [data-buf="150"]').classList.contains('on')),true,'current setting lit');
   await t.page.click('#start');await t.E("openPause()");
   await t.page.click('#bufRow [data-buf="250"]');
   assert.deepStrictEqual(await last(t,'setBufferMs'),['setBufferMs',250]);
   assert.strictEqual(await t.page.evaluate(()=>document.querySelector('#bufRow [data-buf="250"]').classList.contains('on')),true);
   assert.strictEqual(await t.page.evaluate(()=>document.querySelector('#bufRow [data-buf="150"]').classList.contains('on')),false);
   await t.page.click('#quitGo');assert.deepStrictEqual(await last(t,'quit'),['quit']);
   assert.deepStrictEqual(t.errors,[]);}finally{await t.close();}},
 async share_log(){const t=await open({host:H});try{
   await t.page.click('#start');await t.E("openPause()");
   await t.page.evaluate(()=>{const d=document.getElementById('pHelp');if(d)d.open=true;});
   await t.page.evaluate(()=>document.getElementById('diagCopy').click());
   const c=await last(t,'shareLog');assert.ok(c&&c[1].startsWith('Drift v184 audio log'),'log shared');}finally{await t.close();}},
 async tv_view(){const t=await open({host:H});try{
   await t.page.click('#start');await t.E("enterTV()");await t.page.waitForTimeout(300);
   assert.deepStrictEqual(await last(t,'orientation'),['orientation','landscape']);assert.deepStrictEqual(await last(t,'keepScreenOn'),['keepScreenOn',true]);
   await t.E("exitTV()");await t.page.waitForTimeout(300);
   assert.deepStrictEqual(await last(t,'keepScreenOn'),['keepScreenOn',false]);assert.deepStrictEqual(await last(t,'orientation'),['orientation','auto']);
   assert.deepStrictEqual(t.errors,[]);}finally{await t.close();}},
 async full_landscape(){const t=await open({host:H,viewport:{width:915,height:412}});try{
   await t.page.click('#start');await t.page.evaluate(()=>document.getElementById('fsBtn').click());await t.page.waitForTimeout(800);
   assert.deepStrictEqual(await last(t,'orientation'),['orientation','landscape']);
   await t.E("exitImm()");await t.page.waitForTimeout(800);
   assert.deepStrictEqual(await last(t,'orientation'),['orientation','auto']);assert.deepStrictEqual(t.errors,[]);}finally{await t.close();}},
 async full_portrait(){const t=await open({host:H});try{
   await t.page.click('#start');await t.page.evaluate(()=>document.getElementById('fsBtn').click());await t.page.waitForTimeout(800);
   assert.deepStrictEqual(await last(t,'orientation'),['orientation','landscape'],'FULL in portrait asks for landscape');
   assert.strictEqual(await t.E("IMM.on"),true,'full-screen layout on');}finally{await t.close();}},
 async web_rows(){const t=await open();try{
   assert.strictEqual(await rowHidden(t,'bufRow'),true);assert.strictEqual(await rowHidden(t,'quitRow'),true);
   assert.strictEqual(await rowHidden(t,'bgModeRow'),false);
   assert.ok((await t.page.evaluate(()=>document.querySelector('#bgRow span').textContent)).includes('experimental'),'web label unchanged');}finally{await t.close();}},
};
(async()=>{const only=process.argv[2];let fail=0;
 for(const [n,f] of Object.entries(cases)){if(only&&n!==only)continue;try{await f();console.log('PASS',n);}catch(e){fail++;console.log('FAIL',n,'·',e.message.split('\n')[0]);}}
 console.log(fail?fail+' failed':'all passed');process.exit(fail?1:0);})();
