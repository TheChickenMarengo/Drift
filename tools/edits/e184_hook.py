# v184: Android app hook. Everything new happens only when window.DriftHost (the app's bridge) exists.
import sys,os
p=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','..','game','index.html')
s=open(p,encoding='utf-8').read()
def R(a,b):
    global s
    n=s.count(a);assert n==1,(n,a[:90]);s=s.replace(a,b)
# detection, at the top of the closed script
R('(()=>{\n"use strict";\n','(()=>{\n"use strict";\n// Android app: the app adds window.DriftHost before the page loads (see the ANDROID APP HOOK block at the end)\nconst NATIVE=!!window.DriftHost;\n')
# audio buffer from the app's setting
R("return new AC({latencyHint:'playback'});","if(NATIVE){try{return new AC({latencyHint:(+DriftHost.bufferMs()||150)/1000});}catch(e2){}}return new AC({latencyHint:'playback'});")
# duck stage (app only) between the limiter and the output
R("lim.connect(ana);ana.connect(ctx.destination);","const duckG=g(1);if(NATIVE){lim.connect(duckG);duckG.connect(ana);}else lim.connect(ana);ana.connect(ctx.destination);")
R("A={ctx,","A={ctx,duckG,")
# background play: own key in the app, on by default
R("BG.on=false;try{if(localStorage.getItem('driftBg2')==='1')BG.on=true;}catch(e){}",
  "BG.on=false;try{if(localStorage.getItem('driftBg2')==='1')BG.on=true;}catch(e){}\nif(NATIVE){BG.on=true;try{if(localStorage.getItem('driftBgApp')==='0')BG.on=false;}catch(e){}}")
R("function setBg(on){const was=BG.on;BG.on=on;try{localStorage.setItem('driftBg2',on?'1':'0');}catch(e){}",
  "function setBg(on){const was=BG.on;BG.on=on;try{localStorage.setItem(NATIVE?'driftBgApp':'driftBg2',on?'1':'0');}catch(e){}if(NATIVE){bgUI();return;}")
# the app needs no channel element, recorder or in-page media session
R("function bgPrep(){if(!A||BG.el)return;if(!BG.on){bgSession();bgWatch();return;}",
  "function bgPrep(){if(!A||BG.el)return;if(NATIVE){bgWatch();return;}if(!BG.on){bgSession();bgWatch();return;}")
R("try{if(navigator.mediaSession)navigator.mediaSession.playbackState=v?'paused':'playing';}catch(e){}",
  "try{if(NATIVE){if(A)DriftHost.playing(!v);}else if(navigator.mediaSession)navigator.mediaSession.playbackState=v?'paused':'playing';}catch(e){}")
R("function ensureAudio(){if(!A){try{initAudio();if(S.killed)setKill(true);}catch(e){toast('AUDIO UNAVAILABLE');}}",
  "function ensureAudio(){if(!A){try{initAudio();if(S.killed)setKill(true);if(NATIVE)DriftHost.playing(!S.killed);}catch(e){toast('AUDIO UNAVAILABLE');}}")
# in the app, native code tells the game when it is hidden or shown
R("bgVisT=setTimeout(()=>{try{if(document.hidden===BG.hidden)return;","bgVisT=setTimeout(()=>{try{if(NATIVE||document.hidden===BG.hidden)return;")
# world and age for the app's notification
R("document.getElementById('worldIn').value=name;}\nconst RESERVED=","document.getElementById('worldIn').value=name;if(NATIVE)hostMeta();}\nconst RESERVED=")
R("function ageTick(dt){","function ageTick(dt){if(NATIVE&&AGE.i!==hostMeta.i)hostMeta();")
R("'Drift v183 audio log","'Drift v184 audio log")
# the hook itself, at the end of the closed script
a="window.addEventListener('hashchange',"
i=s.index(a);j=s.index('\n',i)
block=r"""
/* ==== ANDROID APP HOOK (only when window.DriftHost exists) ====
   The app (Kotlin) calls DriftApp.* and the game calls DriftHost.*: see docs/superpowers/specs/2026-12-13-android-app-design.md */
function hostMeta(){hostMeta.i=AGE.i;try{DriftHost.meta(worldName||'',AGES[AGE.i].n.toLowerCase());}catch(e){}}
if(NATIVE){
  const ageName=()=>{try{return AGES[AGE.i].n.toLowerCase();}catch(e){return '';}};
  window.DriftApp={
    // the app went to the background: keep playing headless (native ticks us), or fade out and pause if background play is off
    hide(){if(BG.hidden)return;BG.hidden=true;dlog('→ background'+(BG.on?'':' (background play off)')+(S.killed?' (paused)':''));dsave();if(!A)return;
      if(!BG.on||S.killed){if(!S.killed){BG.autoPaused=true;setKill(true);}return;}
      BG.wasAuto=S.auto;if(!S.auto&&!SHOP.open&&!RIDE.on)setWander(true);BG.headless=true;last=performance.now();BG.last=0;BG.gN=0;BG.gMax=0;BG.saveT=0;BG.tl=0;},
    show(){if(!BG.hidden)return;BG.hidden=false;dlog('→ foreground · ctx '+(A?A.ctx.state:'none'));
      if(BG.headless){BG.headless=false;last=performance.now();if(!BG.wasAuto&&S.auto)setWander(false);}
      if(BG.autoPaused){BG.autoPaused=false;if(S.killed)setKill(false);}
      if(A&&!S.killed&&A.ctx.state!=='running')A.ctx.resume().catch(()=>{});},
    // one background step, every 40 ms from native while hidden; saves the world every 60 s
    tick(){if(!BG.headless)return;bgTick();const now=performance.now(),dt=BG.tl?Math.min(.25,(now-BG.tl)/1000):0;BG.tl=now;
      BG.saveT=(BG.saveT||0)+dt;if(BG.saveT>=60){BG.saveT=0;try{ageSave();fogSave();}catch(e){}}},
    play(){ensureAudio();if(PAUSE.open)closePause();if(S.killed)setKill(false);},
    pause(){if(A&&!S.killed)setKill(true);},
    toggle(){if(!A||S.killed)DriftApp.play();else DriftApp.pause();},
    next(){ensureAudio();unison(1,'',false);},
    prev(){ensureAudio();unison(-1,'',false);},
    duck(on){if(!A)return;const g=A.duckG.gain,t=A.ctx.currentTime;g.cancelScheduledValues(t);g.setValueAtTime(g.value,t);g.linearRampToValueAtTime(on?.3:1,t+.3);},
    state(){return JSON.stringify({playing:!!A&&!S.killed,started:!!A,world:worldName||'',age:ageName()});},
    back(){PAUSE.open?closePause():openPause();},
    saveNow(){try{ageSave();fogSave();dsave();}catch(e){}},
    log(t){dlog('NATIVE '+t);}};
  try{DriftHost.ready();}catch(e){}
}
"""
s=s[:j+1]+block.lstrip('\n')+s[j+1:]
open(p,'w',encoding='utf-8').write(s);print('applied e184_hook')
