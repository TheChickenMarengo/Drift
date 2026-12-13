# Bundles the game's Google Fonts into the Android app (it has no internet): python3 tools/fetch_fonts.py
# Saves each stylesheet and every font file it names under android/app/src/main/assets/fonts/. The app serves them
# in place of fonts.googleapis.com / fonts.gstatic.com (see FontMap.kt). All four families are under the SIL Open Font License.
import os,re,subprocess
root=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
out=os.path.join(root,'android','app','src','main','assets','fonts');os.makedirs(out,exist_ok=True)
UA='Mozilla/5.0 (Linux; Android 14; Pixel 6) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Mobile Safari/537.36'
SHEETS={'silkscreen-plex.css':'https://fonts.googleapis.com/css2?family=Silkscreen&family=IBM+Plex+Mono:wght@400;500&display=swap',
        'barlow-sharetech.css':'https://fonts.googleapis.com/css2?family=Barlow+Condensed:wght@500;600;700&family=Share+Tech+Mono&display=swap'}
def get(url):return subprocess.run(['curl','-sSfL','-A',UA,url],check=True,capture_output=True).stdout
n=0
for name,url in SHEETS.items():
    css=get(url).decode();open(os.path.join(out,name),'w').write(css)
    for f in sorted(set(re.findall(r'url\((https://fonts\.gstatic\.com/[^)]+)\)',css))):
        fn=f.rsplit('/',1)[1];open(os.path.join(out,fn),'wb').write(get(f));n+=1
print('saved',len(SHEETS),'stylesheets and',n,'font files')
