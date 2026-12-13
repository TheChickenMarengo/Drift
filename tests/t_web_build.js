// the web app (root index.html) is built from game/index.html by tools/build_web.py
const assert=require('node:assert');const {execFileSync}=require('node:child_process');const fs=require('node:fs');const path=require('node:path');const os=require('node:os');
const root=path.join(__dirname,'..');const out=path.join(fs.mkdtempSync(path.join(os.tmpdir(),'dw-')),'index.html');
execFileSync('python3',[path.join(root,'tools/build_web.py'),'--out',out],{stdio:'inherit'});
const built=fs.readFileSync(out,'utf8'),cur=fs.readFileSync(path.join(root,'index.html'),'utf8');
assert.ok(built.includes("navigator.serviceWorker.register('sw.js')"),'service worker registration added');
assert.ok(built.includes('<link rel="manifest" href="manifest.webmanifest">'),'manifest link added');
const game=fs.readFileSync(path.join(root,'game/index.html'),'utf8');
assert.ok(game.includes('const NATIVE=!!window.DriftHost;'),'app hook present in the source');
// the build only adds the web-app wiring: removing those additions gives back the game source
const back=built.replace("<script>if('serviceWorker' in navigator&&location.protocol.startsWith('http'))window.addEventListener('load',()=>navigator.serviceWorker.register('sw.js').catch(()=>{}));</script>\n</body>",'</body>')
  .replace('<meta name="theme-color" content="#0e0d0b">\n<link rel="manifest" href="manifest.webmanifest">\n<link rel="icon" href="icon-192.png">','<meta name="theme-color" content="#000000">');
const gameNoIcon=game.replace(/<link rel="apple-touch-icon" href="data:[^"]*">/,'<link rel="apple-touch-icon" href="apple-touch-icon.png">');
assert.strictEqual(back,gameNoIcon,'build adds only the web-app wiring');
console.log('t_web_build: ok (web build = game source + web-app wiring)'+(built===cur?' · matches committed web app':' · committed web app is older (rebuilt at release)'));
