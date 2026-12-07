import json
d=json.load(open('/home/claude/kraken/parts.json'))
T,head,face,eyes,swirl,P=d['T'],d['head'],d['face'],d['eyes'],d['swirl'],d['PAL']
res="/home/claude/Octavia/app/src/main/res/"
def vec(layers, size="108dp"):
    return f'''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="{size}" android:height="{size}" android:viewportWidth="108" android:viewportHeight="108">
    ''' + "\n    ".join(layers) + "\n</vector>\n"
def fill(d,c,eo=False): return f'<path android:fillColor="{c}"{" android:fillType=\"evenOdd\"" if eo else ""} android:pathData="{d}" />'
def colored(c=None):
    k=lambda n: c or P[n]
    L=[fill(x,k('grey')) for x in T['inner']]+[fill(x,k('body')) for x in T['middle']]+[fill(x,k('teal')) for x in T['outer']]
    L+= [fill(head+" "+eyes,k('teal'),True), fill(face+" "+eyes,k('body'),True)]
    if not c: L.append(f'<path android:strokeColor="{P["tealdark"]}" android:strokeWidth="3" android:strokeLineCap="round" android:pathData="{swirl}" />')
    return L
open(res+"drawable/ic_launcher_foreground.xml","w").write(vec(colored()))
open(res+"drawable/ic_launcher_monochrome.xml","w").write(vec(colored("#FFFFFFFF")))
open(res+"drawable/ic_octavia_logo.xml","w").write(vec(colored("#FF000000"),"96dp"))
open(res+"drawable/ic_launcher_splash.xml","w").write(vec(colored(),"200dp"))
open(res+"drawable/ic_launcher_background.xml","w").write(vec([fill("M0,0h108v108h-108z","@color/octavia_bg")]))
frag=''.join([f'<path d="{x}" fill="{P["grey"]}"/>' for x in T['inner']]+[f'<path d="{x}" fill="{P["body"]}"/>' for x in T['middle']]+[f'<path d="{x}" fill="{P["teal"]}"/>' for x in T['outer']]
  +[f'<path d="{head} {eyes}" fill-rule="evenodd" fill="{P["teal"]}"/>',f'<path d="{face} {eyes}" fill-rule="evenodd" fill="{P["body"]}"/>',f'<path d="{swirl}" fill="none" stroke="{P["tealdark"]}" stroke-width="3" stroke-linecap="round"/>'])
open("/home/claude/Octavia/tools/octavia_logo.svgfrag","w").write(frag)
print("exported")
