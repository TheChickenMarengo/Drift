# v184: app-only pause-menu rows (sound buffer, quit), log sharing, native orientation / keep-screen-on for FULL and TV view
import os
p=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','..','game','index.html')
s=open(p,encoding='utf-8').read()
def R(a,b):
    global s
    n=s.count(a);assert n==1,(n,a[:90]);s=s.replace(a,b)
R('<button data-bgm="direct">direct</button></div><div class="wsize" id="tvRow">',
  '<button data-bgm="direct">direct</button></div><div class="wsize" id="bufRow" hidden><span>sound buffer</span><button data-buf="40">low lag</button><button data-buf="150">steady</button><button data-buf="250">extra steady</button></div><div class="wsize" id="tvRow">')
R('<button id="tvGo">start</button></div></section>',
  '<button id="tvGo">start</button></div><div class="wsize" id="quitRow" hidden><span>close drift</span><button id="quitGo">quit</button></div></section>')
R("document.getElementById('diagCopy').addEventListener('click',()=>{const t='Drift v184 audio log\\n'+navigator.userAgent+'\\n'+DIAG.log.join('\\n');",
  "document.getElementById('diagCopy').addEventListener('click',()=>{const t='Drift v184 audio log\\n'+navigator.userAgent+'\\n'+DIAG.log.join('\\n');if(NATIVE){try{DriftHost.shareLog(t);}catch(e){}return;}")
# rows with the hidden attribute stay hidden even though .wsize sets display
R('<style id="consoleSkin">','<style id="consoleSkin">\n#pause .wsize[hidden]{display:none}')
R("function browserFS(){","function browserFS(){if(NATIVE)return;// the app is already full screen\n")
R("function enterImm(auto){if(IMM.on)return;","function enterImm(auto){if(IMM.on)return;if(NATIVE)try{DriftHost.orientation('landscape');}catch(e){}")
R("function exitImm(keepFS){if(!IMM.on)return;","function exitImm(keepFS){if(!IMM.on)return;if(NATIVE&&!(typeof TV!=='undefined'&&TV.on))try{DriftHost.orientation('auto');}catch(e){}")
R("function tvWake(){","function tvWake(){if(NATIVE)return;")
R("function enterTV(){if(TV.on)return;","function enterTV(){if(TV.on)return;if(NATIVE)try{DriftHost.orientation('landscape');DriftHost.keepScreenOn(true);}catch(e){}")
R("function exitTV(){if(!TV.on)return;","function exitTV(){if(!TV.on)return;if(NATIVE)try{DriftHost.keepScreenOn(false);if(!IMM.on)DriftHost.orientation('auto');}catch(e){}")
# row wiring and labels, inside the hook block
R("  try{DriftHost.ready();}catch(e){}\n}",
r"""  // pause menu in the app: buffer setting and quit; background play has one simple on/off row
  {const $=id=>document.getElementById(id);$('bufRow').hidden=false;$('quitRow').hidden=false;$('bgModeRow').hidden=true;
    const lab=document.querySelector('#bgRow span');if(lab)lab.textContent='keep playing in background';
    const bufUI=ms=>document.querySelectorAll('#bufRow [data-buf]').forEach(b=>b.classList.toggle('on',+b.dataset.buf===ms));
    let ms=150;try{ms=+DriftHost.bufferMs()||150;}catch(e){}bufUI(ms);
    document.querySelectorAll('#bufRow [data-buf]').forEach(b=>b.addEventListener('click',()=>{const v=+b.dataset.buf;try{DriftHost.setBufferMs(v);}catch(e){}bufUI(v);toast('SOUND BUFFER · '+b.textContent.toUpperCase()+' · NEXT START');}));
    $('quitGo').addEventListener('click',()=>{DriftApp.saveNow();try{DriftHost.quit();}catch(e){}});}
  try{DriftHost.ready();}catch(e){}
}""")
open(p,'w',encoding='utf-8').write(s);print('applied e184_extras')
