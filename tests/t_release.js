// checks what android/release.sh produced: a signed APK and AAB with the right identity, version and permissions
const assert=require('node:assert');const {execFileSync}=require('node:child_process');const fs=require('node:fs');const path=require('node:path');
const V=process.argv[2]||'184',B=+(process.argv[3]||0);
const SDK=process.env.ANDROID_HOME||'/home/user/android-sdk',BT=path.join(SDK,'build-tools','36.0.0');
const dist=path.join(__dirname,'..','android','dist'),apk=path.join(dist,`Drift-${V}.apk`),aab=path.join(dist,`Drift-${V}.aab`);
assert.ok(fs.existsSync(apk),'APK built');assert.ok(fs.existsSync(aab),'AAB built');
const badge=execFileSync(path.join(BT,'aapt2'),['dump','badging',apk],{encoding:'utf8'});
assert.match(badge,/package: name='io\.github\.thechickenmarengo\.drift'/);
assert.match(badge,new RegExp(`versionCode='${+V*10+B}'`));assert.match(badge,new RegExp(`versionName='${V}'`));
assert.match(badge,/application-label:'Drift'/);assert.match(badge,/application-icon-\d+:'res\//,'has an icon');
assert.ok(!badge.includes("uses-permission: name='android.permission.INTERNET'"),'no internet permission');
for(const p of ['FOREGROUND_SERVICE','FOREGROUND_SERVICE_MEDIA_PLAYBACK','WAKE_LOCK','POST_NOTIFICATIONS'])assert.ok(badge.includes(`android.permission.${p}'`),p);
const ver=execFileSync(path.join(BT,'apksigner'),['verify','--print-certs',apk],{encoding:'utf8',stdio:['ignore','pipe','ignore']});
assert.match(ver,/Signer #1 certificate DN: CN=Drift/,'signed with the Drift upload key');assert.ok(!/Android Debug/.test(ver),'not the debug key');
const game=execFileSync('unzip',['-p',apk,'assets/index.html'],{encoding:'utf8',maxBuffer:1<<25});
assert.ok(game.includes(`'Drift v${V} audio log`),'game file inside is v'+V);assert.ok(!game.includes('serviceWorker.register'),'raw game, not the web build');
console.log('t_release: ok ·',path.basename(apk),fs.statSync(apk).size,'bytes ·',path.basename(aab),fs.statSync(aab).size,'bytes');
