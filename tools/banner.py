"""Octavia's banner: name and links on the left, two octopus arms on the right.

For a new release, change RELEASE, then run tools/readme_art.py.
"""
import math
import random

RELEASE = "RC XVII Mesonix"
W,H=1280,620
def walk(x,y,h,w0,steps):
    """steps: (length, k0, k1, w1) bends with changing curvature; ('curl', dir, r0, c, turns) tapers into a spiral."""
    P=[]; w=w0
    for st in steps:
        if st[0]=='curl':
            _,d,r0,c,turns=st; r=r0; q=w/r0; total=0
            while total<turns*2*math.pi and r>1.5:
                ds=max(.25,min(1,r*.03)); dh=ds/r; h+=d*dh; total+=dh; x+=math.cos(h)*ds; y+=math.sin(h)*ds; r-=c*ds; P.append((x,y,h,r*q,d))
        else:
            n,k0,k1,w1=st; wa=w
            for i in range(n):
                t=i/n; h+=k0+(k1-k0)*t; x+=math.cos(h); y+=math.sin(h); w=wa+(w1-wa)*t; P.append((x,y,h,w,0))
            w=w1
    return P
up=-math.pi/2
main=walk(1072,690,up-.06,64,[(235,-.0008,-.0016,54),(150,.0006,.0042,44),(60,.0042,.0100,41),('curl',1,100,.205,1.75)])
fx,fy,fh,fw,_=main[215]
side=walk(fx-4,fy,fh-.22,38,[(110,-.0050,-.0010,35),(80,-.001,-.0085,31),('curl',-1,82,.205,1.75)])
def mix(a,b,t): return tuple(round(a[i]+(b[i]-a[i])*t) for i in range(3))
def ramp(stops,t):
    t=max(0,min(1,t))*(len(stops)-1); i=min(int(t),len(stops)-2); return mix(stops[i],stops[i+1],t-i)
SH=[(28,18,92),(44,30,128),(66,46,168)]; LI=[(122,100,240),(158,138,255),(206,194,255)]
out=[]
arms=[(side,-1,.35),(main,1,0)]
def off(p,side_,k): x,y,h,w,_=p; return x-math.sin(h)*w*side_*k, y+math.cos(h)*w*side_*k
N=22
for arm in arms:
  for P,d,t0 in [arm]:
    for p in P[::2]: out.append(f'<circle cx="{p[0]:.1f}" cy="{p[1]:.1f}" r="{p[3]+2.6:.2f}" fill="#0B0726"/>')
  for L in range(N):
    f=L/(N-1)
    for P,d,t0 in [arm]:
        n=len(P); step=1
        for i in range(0,n,1 if P[0][3]<5 else step):
            p=P[i]; t=t0+(1-t0)*i/n
            X,Y=off(p,-d,.46*f)  # light comes from the outer side of the curl
            out.append(f'<circle cx="{X:.1f}" cy="{Y:.1f}" r="{p[3]*(1-.80*f):.2f}" fill="rgb{mix(ramp(SH,t),ramp(LI,t),f**1.25)}"/>')
  for P,d,t0 in [arm]:
    i=30 if P is main else 46
    dist=0; last=None; n=len(P); acc=0; need=0
    for j in range(i,n-1):
        x,y,h,w,_=P[j]; acc+=math.hypot(P[j+1][0]-x,P[j+1][1]-y)
        if acc<need or w<1.6: continue
        acc=0; need=w*.98
        X,Y=off(P[j],d,.50); rx,ry=w*.40,w*.27; a=math.degrees(h); t=t0+(1-t0)*j/n
        ring=ramp([(168,150,250),(206,192,255),(236,230,255)],t)
        out.append(f'<g transform="translate({X:.1f} {Y:.1f}) rotate({a:.1f})"><ellipse rx="{rx*1.12:.2f}" ry="{ry*1.16:.2f}" cy="{.05*w*d:.2f}" fill="#1A1157" opacity=".75"/><ellipse rx="{rx:.2f}" ry="{ry:.2f}" fill="rgb{ring}"/><ellipse rx="{rx*.60:.2f}" ry="{ry*.58:.2f}" fill="#2B1C84"/><ellipse rx="{rx*.30:.2f}" ry="{ry*.28:.2f}" cy="{-.05*w*d:.2f}" fill="#120A45"/></g>')
random.seed(7)
bub=''.join(f'<circle cx="{random.uniform(690,1260):.0f}" cy="{random.uniform(20,520):.0f}" r="{random.choice([1.5,2,2.5,4,6]):.1f}" fill="none" stroke="#B9ACFF" stroke-width="1" opacity="{random.uniform(.12,.4):.2f}"/>' for _ in range(34))

def banner_html(logo):
    return f'''<html><style>*{{margin:0;box-sizing:border-box}}body{{width:{W}px;height:{H}px;background:#0A0918;font-family:Inter;color:#fff;position:relative;overflow:hidden}}
.m{{font-family:"DejaVu Sans Mono";letter-spacing:.14em;text-transform:uppercase}}
.bg{{position:absolute;inset:0;background:radial-gradient(620px 520px at 1010px 290px,#2D2378 0,#1a1550 45%,transparent 100%)}}
.gr{{position:absolute;inset:0;background-image:linear-gradient(#ffffff07 1px,transparent 1px),linear-gradient(90deg,#ffffff07 1px,transparent 1px);background-size:40px 40px}}
.a{{position:absolute;left:80px;white-space:nowrap}}</style><body><div class=bg></div><div class=gr></div>
<svg style="position:absolute;inset:0" width={W} height={H}><defs><radialGradient id=t><stop offset=0 stop-color="#E3DCFF" stop-opacity=.75 /><stop offset=1 stop-color="#8E7CFF" stop-opacity=0 /></radialGradient></defs>{bub}<g transform="translate(1062 560) scale(1.12) translate(-1062 -560)">{''.join(out)}</g></svg>
<div class=a style="top:84px;display:flex;align-items:center;gap:26px"><div style="width:112px;height:112px;border-radius:26px;overflow:hidden;box-shadow:0 0 0 1.5px #ffffff26">{logo(112)}</div>
<div><div style="font:700 68px/1 'Inter Display';letter-spacing:-.025em">Octavia</div><div style="font-size:25px;color:#C3BFE0;margin-top:12px">Your GitHub, in Material You</div></div></div>
<div class=a style="top:236px;border:1.5px solid #ffffff2e;background:#0D0B22;border-radius:10px;padding:14px 20px;font:700 20px 'DejaVu Sans Mono'"><span style="color:#A99CFF">↓</span> Octavia.apk <span style="color:#A99CFF">·</span> {RELEASE}</div>
<div class="a m" style="top:326px;font-size:15px;color:#ADA3F5">Android 8.0+ · Kotlin · Material 3 · 1.9 MB</div>
<div class=a style="top:372px;width:520px;height:1px;background:#ffffff24"></div>
<div class=a style="top:396px;font:700 21px 'DejaVu Sans Mono';color:#C9C0FF">github.com/Entomonyx-Adi/Octavia</div>
<div class="a m" style="top:438px;font-size:14px;color:#8F8AB5">Apache 2.0 · Open source · By Entomonyx-Adi</div>
<div style="position:absolute;left:0;right:0;top:536px;height:84px;border-top:1px solid #ffffff1c;background:#0B0A1B"></div>
<div class="a m" style="top:568px;font-size:14.5px;letter-spacing:.1em;color:#A5A0CC">Uploads · Downloads · Releases · Live chart · Inbox · Offline mode · App lock · Authenticator</div>
</body></html>'''
