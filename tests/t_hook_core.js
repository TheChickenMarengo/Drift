// v184 Android app hook: the game finds window.DriftHost (the app's bridge) and exposes window.DriftApp
const assert=require('node:assert');const {open}=require('./harness');
const H={bufferMs:150};
const cases={
 async web_unchanged(){const t=await open();try{
   assert.strictEqual(await t.page.evaluate(()=>typeof window.DriftApp),'undefined');
   await t.page.click('#start');await t.page.waitForTimeout(800);
   assert.strictEqual(await t.E("BG.on"),false);assert.strictEqual(await t.E("!!BG.el"),false);
   assert.ok(await t.E("A.ctx.baseLatency")<0.1,'web keeps the playback hint');
   assert.deepStrictEqual(t.errors,[]);}finally{await t.close();}},
 async app_detect(){const t=await open({host:H});try{
   assert.strictEqual(await t.page.evaluate(()=>typeof window.DriftApp),'object');
   assert.ok((await t.calls()).some(c=>c[0]==='ready'),'ready() called');
   await t.page.click('#start');await t.page.waitForTimeout(800);
   assert.ok(await t.E("A.ctx.baseLatency")>0.1,'150 ms buffer asked for');
   const c=await t.calls();assert.ok(c.some(x=>x[0]==='bufferMs'));assert.ok(c.some(x=>x[0]==='playing'&&x[1]===true));
   assert.deepStrictEqual(t.errors,[]);}finally{await t.close();}},
 async no_channel(){const t=await open({host:H});try{
   await t.page.click('#start');await t.page.waitForTimeout(800);
   assert.strictEqual(await t.E("BG.on"),true,'background play on by default in the app');
   assert.strictEqual(await t.E("!!BG.el"),false);assert.strictEqual(await t.E("!!BG.dest"),false);}finally{await t.close();}},
 async hide_tick_show(){const t=await open({host:H});try{
   await t.page.click('#start');await t.page.waitForTimeout(800);
   await t.page.evaluate(()=>DriftApp.hide());
   const a=await t.E("[A.ctx.currentTime,performance.now()]");
   for(let i=0;i<125;i++){await t.page.evaluate(()=>DriftApp.tick());await t.page.waitForTimeout(40);}
   const b=await t.E("[A.ctx.currentTime,performance.now()]");const r=(b[0]-a[0])/((b[1]-a[1])/1000);
   assert.ok(r>0.9&&r<1.1,'audio clock ran at '+r);assert.strictEqual(await t.E("BG.headless"),true);
   await t.page.evaluate(()=>DriftApp.show());
   assert.strictEqual(await t.E("BG.headless"),false);assert.strictEqual(await t.E("S.killed"),false);
   assert.deepStrictEqual(t.errors,[]);}finally{await t.close();}},
 async hide_before_start(){const t=await open({host:H});try{
   await t.page.evaluate(()=>DriftApp.hide());for(let i=0;i<10;i++)await t.page.evaluate(()=>DriftApp.tick());
   await t.page.evaluate(()=>DriftApp.show());
   assert.strictEqual(await t.E("A"),null);assert.deepStrictEqual(t.errors,[]);}finally{await t.close();}},
 async bg_off(){const t=await open({host:H});try{
   await t.page.click('#start');await t.page.waitForTimeout(600);
   await t.E("openPause()");await t.page.click('#bgRow [data-bg="0"]');await t.E("closePause()");await t.page.waitForTimeout(300);
   assert.strictEqual(await t.page.evaluate(()=>localStorage.getItem('driftBgApp')),'0');
   await t.page.evaluate(()=>DriftApp.hide());await t.page.waitForTimeout(200);
   assert.strictEqual(await t.E("S.killed"),true,'paused when hidden');
   let c=await t.calls();assert.deepStrictEqual(c.filter(x=>x[0]==='playing').pop(),['playing',false]);
   await t.page.evaluate(()=>DriftApp.show());await t.page.waitForTimeout(200);
   assert.strictEqual(await t.E("S.killed"),false,'resumes on return');
   await t.E("setKill(true)");await t.page.evaluate(()=>DriftApp.hide());await t.page.evaluate(()=>DriftApp.show());
   assert.strictEqual(await t.E("S.killed"),true,'a pause made before hiding stays');
   assert.deepStrictEqual(t.errors,[]);}finally{await t.close();}},
 async pause_button_reports(){const t=await open({host:H});try{
   await t.page.click('#start');await t.page.waitForTimeout(600);
   await t.page.click('#kill');await t.page.waitForTimeout(200);
   assert.deepStrictEqual((await t.calls()).filter(x=>x[0]==='playing').pop(),['playing',false]);
   await t.page.click('#pResume');await t.page.waitForTimeout(200);
   assert.deepStrictEqual((await t.calls()).filter(x=>x[0]==='playing').pop(),['playing',true]);}finally{await t.close();}},
 async play_after_paused_hide(){const t=await open({host:H});try{
   await t.page.click('#start');await t.page.waitForTimeout(500);
   await t.E("setKill(true)");await t.page.evaluate(()=>DriftApp.hide());
   assert.notStrictEqual(await t.E("BG.headless"),true,'paused: not running headless yet');
   await t.page.evaluate(()=>DriftApp.play());
   assert.strictEqual(await t.E("S.killed"),false);assert.strictEqual(await t.E("BG.headless"),true,'lock-screen play while hidden runs the game headless');
   const c0=await t.E("CLK.n");for(let i=0;i<25;i++){await t.page.evaluate(()=>DriftApp.tick());await t.page.waitForTimeout(40);}
   assert.ok(await t.E("CLK.n")>c0,'beat clock advances from ticks');
   await t.page.evaluate(()=>DriftApp.show());assert.strictEqual(await t.E("BG.headless"),false);}finally{await t.close();}},
 async play_after_bg_off_hide(){const t=await open({host:H});try{
   await t.page.click('#start');await t.page.waitForTimeout(500);
   await t.page.evaluate(()=>localStorage.setItem('driftBgApp','0'));await t.E("BG.on=false");
   await t.page.evaluate(()=>DriftApp.hide());assert.strictEqual(await t.E("S.killed"),true);
   await t.page.evaluate(()=>DriftApp.play());assert.strictEqual(await t.E("BG.headless"),true,'explicit play while hidden runs headless');
   await t.page.evaluate(()=>DriftApp.show());assert.strictEqual(await t.E("S.killed"),false,'still playing after return');}finally{await t.close();}},
 async meta(){const t=await open({host:H});try{
   await t.page.click('#start');await t.page.waitForTimeout(400);await t.E("goWorld('hooktest')");await t.page.waitForTimeout(1200);
   const age=await t.E("AGES[AGE.i].n.toLowerCase()");
   assert.ok((await t.calls()).some(x=>x[0]==='meta'&&x[1]==='hooktest'&&x[2]===age),'meta(world, age)');
   const st=JSON.parse(await t.page.evaluate(()=>DriftApp.state()));
   assert.strictEqual(st.world,'hooktest');assert.strictEqual(st.age,age);assert.strictEqual(st.playing,true);assert.strictEqual(st.started,true);}finally{await t.close();}},
 async periodic_save(){const t=await open({host:H});try{
   await t.page.click('#start');await t.page.waitForTimeout(400);await t.E("goWorld('hooktest')");await t.page.waitForTimeout(1200);
   await t.page.evaluate(()=>DriftApp.hide());await t.page.waitForTimeout(800);
   const before=await t.page.evaluate(()=>localStorage.getItem('driftAge:hooktest'));
   await t.E("AGE.t+=500;BG.saveT=59.9");for(let i=0;i<5;i++){await t.page.evaluate(()=>DriftApp.tick());await t.page.waitForTimeout(40);}
   const after=await t.page.evaluate(()=>localStorage.getItem('driftAge:hooktest'));
   assert.ok(after&&(!before||JSON.parse(after).t>JSON.parse(before).t),'age saved while hidden');}finally{await t.close();}},
 async duck(){const t=await open({host:H});try{
   await t.page.click('#start');await t.page.waitForTimeout(400);
   const lv0=await t.E("A.outG.gain.value");
   await t.page.evaluate(()=>DriftApp.duck(true));await t.page.waitForTimeout(800);
   assert.ok(Math.abs(await t.E("A.duckG.gain.value")-0.3)<0.03,'ducked to 0.3');
   assert.strictEqual(await t.E("A.outG.gain.value"),lv0,'GLOBAL LEVEL output gain untouched');
   await t.page.evaluate(()=>DriftApp.duck(false));await t.page.waitForTimeout(800);
   assert.ok(Math.abs(await t.E("A.duckG.gain.value")-1)<0.03,'back to 1');}finally{await t.close();}},
};
(async()=>{const only=process.argv[2];let fail=0;
 for(const [n,f] of Object.entries(cases)){if(only&&n!==only)continue;try{await f();console.log('PASS',n);}catch(e){fail++;console.log('FAIL',n,'·',e.message.split('\n')[0]);}}
 console.log(fail?fail+' failed':'all passed');process.exit(fail?1:0);})();
