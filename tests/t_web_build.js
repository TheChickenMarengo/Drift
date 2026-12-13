// the web app (root index.html) is built from game/index.html by tools/build_web.py
const assert=require('node:assert');const {execFileSync}=require('node:child_process');const fs=require('node:fs');const path=require('node:path');const os=require('node:os');
const root=path.join(__dirname,'..');const out=path.join(fs.mkdtempSync(path.join(os.tmpdir(),'dw-')),'index.html');
execFileSync('python3',[path.join(root,'tools/build_web.py'),'--out',out],{stdio:'inherit'});
const built=fs.readFileSync(out,'utf8'),cur=fs.readFileSync(path.join(root,'index.html'),'utf8');
assert.ok(built.includes("navigator.serviceWorker.register('sw.js')"),'service worker registration added');
assert.ok(built.includes('<link rel="manifest" href="manifest.webmanifest">'),'manifest link added');
assert.strictEqual(built,cur,'build output matches the committed web app');
console.log('t_web_build: identical');
