# v184 review fixes: lock-screen play while hidden runs headless; FULL in portrait works in the app
import os
p=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','..','game','index.html')
s=open(p,encoding='utf-8').read()
def R(a,b):
    global s
    n=s.count(a);assert n==1,(n,a[:90]);s=s.replace(a,b)
R("function browserFS(){if(NATIVE)return;// the app is already full screen\n",
  "function browserFS(){if(NATIVE){enterImm();return;}// the app is already full screen: FULL goes straight to the landscape layout\n")
R("""      BG.wasAuto=S.auto;if(!S.auto&&!SHOP.open&&!RIDE.on)setWander(true);BG.headless=true;last=performance.now();BG.last=0;BG.gN=0;BG.gMax=0;BG.saveT=0;BG.tl=0;},""",
  """      headless();},""")
R("""    play(){ensureAudio();if(PAUSE.open)closePause();if(S.killed)setKill(false);},""",
  """    // play from the notification or lock screen: if the app is hidden, the game must run headless (the screen loop is stopped)
    play(){ensureAudio();if(PAUSE.open)closePause();BG.autoPaused=false;if(S.killed)setKill(false);if(BG.hidden)headless();},""")
R("""    next(){ensureAudio();unison(1,'',false);},
    prev(){ensureAudio();unison(-1,'',false);},""",
  """    next(){ensureAudio();unison(1,'',false);if(BG.hidden&&!S.killed)headless();},
    prev(){ensureAudio();unison(-1,'',false);if(BG.hidden&&!S.killed)headless();},""")
R("""  const ageName=()=>{try{return AGES[AGE.i].n.toLowerCase();}catch(e){return '';}};""",
  """  const ageName=()=>{try{return AGES[AGE.i].n.toLowerCase();}catch(e){return '';}};
  // run the game from native ticks while the app is hidden (WANDER on, as in background play)
  const headless=()=>{if(!A||BG.headless)return;BG.wasAuto=S.auto;if(!S.auto&&!SHOP.open&&!RIDE.on)setWander(true);BG.headless=true;last=performance.now();BG.last=0;BG.gN=0;BG.gMax=0;BG.saveT=0;BG.tl=0;};""")
# in the app, native code owns orientation: the web app's fullscreen-rotation handling must not undo FULL
R("function standaloneOrient(){","function standaloneOrient(){if(NATIVE)return;")
open(p,'w',encoding='utf-8').write(s);print('applied e184_fixes')
