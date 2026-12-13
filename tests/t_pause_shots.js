// pause menu screenshots: app (stub host) and web; the web menu must look exactly like v183's
const assert=require('node:assert');const fs=require('node:fs');const path=require('node:path');const {open,debugCopy}=require('./harness');
const OUT=path.join(__dirname,'out');fs.mkdirSync(OUT,{recursive:true});
const V183=process.argv[2];
async function shot(opts,file){const t=await open(opts);await t.page.addStyleTag({content:'*{animation:none!important;transition:none!important}'});await t.E("openPause()");await t.page.waitForTimeout(500);
  const el=await t.page.$('#pause');await t.page.evaluate(()=>{const s=document.querySelectorAll('#pause section')[1];if(s)s.scrollIntoView();});await t.page.waitForTimeout(200);
  await t.page.screenshot({path:path.join(OUT,file)});const secs=await t.page.$$('#pause .pSec');const bufs=[];for(const x of secs)bufs.push(await x.screenshot());await t.close();return Buffer.concat(bufs);}
(async()=>{await shot({host:{bufferMs:150}},'pause_app.png');const w=await shot({},'pause_web.png');
 if(V183){const o=await shot({src:debugCopy(V183)},'pause_web_v183.png');assert.ok(w.equals(o),'web pause menu identical to v183');console.log('web pause menu identical to v183');}
 console.log('shots in',OUT);})();
