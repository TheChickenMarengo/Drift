// Play Store pictures, captured from the game: node tools/store_shots.js
const {chromium}=require('playwright');const path=require('node:path');const {debugCopy}=require('../tests/harness');
const S=path.join(__dirname,'..','store');const src='file://'+debugCopy();
async function page(b,vp,dsf,world,ageFrac){const ctx=await b.newContext({viewport:vp,deviceScaleFactor:dsf,hasTouch:true});const pg=await ctx.newPage();
  await pg.addInitScript(([w,a])=>{try{localStorage.setItem('driftAge:'+w,JSON.stringify({t:Math.round(3600*a),c:0,v:3}));localStorage.setItem('driftFogOn','0');}catch(e){}},[world,ageFrac]);
  await pg.goto(src+'#'+world);await pg.waitForTimeout(1500);await pg.click('#start');await pg.waitForTimeout(800);
  const E=js=>pg.evaluate(j=>__E(j),js);await E("setWander(true);['hum','pad','keys'].forEach(p=>S.on[p]=true);");return {pg,E};}
(async()=>{const b=await chromium.launch({args:['--autoplay-policy=no-user-gesture-required']});
  const shots=[['screens/1-portrait-settlement.png',{width:412,height:824},2,'riverhome',0.35,null],
               ['screens/2-portrait-medieval.png',{width:412,height:824},2,'oldkeep',0.5,null],
               ['screens/3-landscape-full.png',{width:824,height:412},2,'riverhome',0.35,'full'],
               ['feature-graphic.png',{width:1024,height:500},1,'oldkeep',0.5,'tv']];
  for(const [f,vp,dsf,w,a,mode] of shots){const {pg,E}=await page(b,vp,dsf,w,a);
    if(mode==='full')await pg.evaluate(()=>document.getElementById('fsBtn').click());
    if(mode==='tv')await E("enterTV()");
    await pg.waitForTimeout(9000);await pg.screenshot({path:path.join(S,f)});console.log('saved',f);await pg.context().close();}
  await b.close();})();
