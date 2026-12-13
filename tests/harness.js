// test helpers: a debug copy of the game (with window.__E to reach inside its closed script) and a page opener
// with an optional stub DriftHost (the Android app's bridge) that records every call in window.__hostCalls
const fs=require('node:fs'),path=require('node:path'),os=require('node:os');
const {chromium}=require('playwright');
const GAME=path.join(__dirname,'..','game','index.html');
function debugCopy(src=GAME){let s=fs.readFileSync(src,'utf8');const k="document.getElementById('devSynth').addEventListener";
  if(s.split(k).length!==2)throw new Error('debug hook anchor not found once');s=s.replace(k,'window.__E=s=>eval(s);'+k);
  const out=path.join(fs.mkdtempSync(path.join(os.tmpdir(),'drift-')),'index.html');fs.writeFileSync(out,s);return out;}
async function open({host=null,viewport={width:412,height:915},src}={}){
  const browser=await chromium.launch({args:['--autoplay-policy=no-user-gesture-required']});
  const ctx=await browser.newContext({viewport,hasTouch:true});const page=await ctx.newPage();const errors=[];
  page.on('pageerror',e=>errors.push(e.message));page.on('console',m=>{if(m.type()==='error')errors.push(m.text().slice(0,300));});
  if(host)await page.addInitScript(h=>{window.__hostCalls=[];const o={};
    for(const name of ['ready','playing','meta','bufferMs','setBufferMs','shareLog','orientation','keepScreenOn','quit'])
      o[name]=(...a)=>{window.__hostCalls.push([name,...a]);return h[name];};
    window.DriftHost=o;},host);
  await page.goto('file://'+(src||debugCopy()));await page.waitForTimeout(600);
  const E=js=>page.evaluate(j=>__E(j),js);
  const calls=()=>page.evaluate(()=>window.__hostCalls||[]);
  return {browser,page,E,errors,calls,close:()=>browser.close()};}
module.exports={debugCopy,open,GAME};
if(require.main===module)console.log('harness ok',debugCopy());
