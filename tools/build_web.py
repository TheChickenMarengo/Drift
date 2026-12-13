# builds the installable web app (index.html at the repo root) from the game source: python3 tools/build_web.py [--out PATH]
import re,os,sys
here=os.path.dirname(os.path.abspath(__file__));root=os.path.dirname(here)
src=os.path.join(root,'game','index.html');out=os.path.join(root,'index.html')
if '--out' in sys.argv:out=sys.argv[sys.argv.index('--out')+1]
s=open(src,encoding='utf-8').read()
s=re.sub(r'<link rel="apple-touch-icon" href="data:[^"]*">','<link rel="apple-touch-icon" href="apple-touch-icon.png">',s,count=1)
s=s.replace('<meta name="theme-color" content="#000000">','<meta name="theme-color" content="#0e0d0b">\n<link rel="manifest" href="manifest.webmanifest">\n<link rel="icon" href="icon-192.png">',1)
reg="<script>if('serviceWorker' in navigator&&location.protocol.startsWith('http'))window.addEventListener('load',()=>navigator.serviceWorker.register('sw.js').catch(()=>{}));</script>\n</body>"
assert s.count('</body>')==1
s=s.replace('</body>',reg)
open(out,'w',encoding='utf-8').write(s);print('built',out,len(s))
