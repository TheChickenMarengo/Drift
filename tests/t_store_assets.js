// Play Store assets: sizes within Play's limits, listing text lengths, privacy policy present
const assert=require('node:assert');const fs=require('node:fs');const path=require('node:path');
const S=path.join(__dirname,'..','store'),root=path.join(__dirname,'..');
const pngSize=f=>{const b=fs.readFileSync(f);assert.strictEqual(b.toString('ascii',1,4),'PNG',f+' is a PNG');return [b.readUInt32BE(16),b.readUInt32BE(20)];};
assert.deepStrictEqual(pngSize(path.join(S,'feature-graphic.png')),[1024,500],'feature graphic 1024×500');
assert.deepStrictEqual(pngSize(path.join(S,'icon-512.png')),[512,512],'icon 512×512');
const shots=fs.readdirSync(path.join(S,'screens')).filter(f=>f.endsWith('.png'));
assert.ok(shots.length>=3,'at least 3 screenshots');let port=0,land=0;
for(const f of shots){const [w,h]=pngSize(path.join(S,'screens',f));const lo=Math.min(w,h),hi=Math.max(w,h);
  assert.ok(lo>=320&&hi<=3840,f+' size within 320–3840');assert.ok(hi<=2*lo,f+' at most 2:1');if(h>w)port++;else land++;}
assert.ok(port>=2,'2+ portrait');assert.ok(land>=1,'1+ landscape');
const L=fs.readFileSync(path.join(S,'listing.md'),'utf8');
const sec=n=>{const m=L.match(new RegExp('## '+n+'\\n\\n([\\s\\S]*?)(\\n## |$)'));assert.ok(m,'listing has '+n);return m[1].trim();};
assert.ok(sec('Short description').length<=80,'short description ≤ 80');assert.ok(sec('Full description').length<=4000,'full description ≤ 4000');
assert.ok(sec('App name').length<=30,'name ≤ 30');
const P=fs.readFileSync(path.join(root,'privacy.html'),'utf8');assert.match(P,/does not collect/);
assert.ok(fs.existsSync(path.join(S,'play-console-checklist.md')),'checklist');
console.log('t_store_assets: ok ·',shots.length,'screenshots');
