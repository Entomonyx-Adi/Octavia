import math, cairosvg, json, sys

def bez(p0,p1,p2,p3,n=24):
    pts=[]
    for i in range(n+1):
        t=i/n; u=1-t
        x=u**3*p0[0]+3*u*u*t*p1[0]+3*u*t*t*p2[0]+t**3*p3[0]
        y=u**3*p0[1]+3*u*u*t*p1[1]+3*u*t*t*p2[1]+t**3*p3[1]
        pts.append((x,y))
    return pts

def chain(segs):
    pts=[]
    for s in segs:
        p=bez(*s)
        pts += p if not pts else p[1:]
    return pts

def taper(pts, w0, w1):
    # arclength
    L=[0]
    for a,b in zip(pts,pts[1:]): L.append(L[-1]+math.dist(a,b))
    tot=L[-1]; left=[]; right=[]
    for i,p in enumerate(pts):
        a=pts[max(i-1,0)]; b=pts[min(i+1,len(pts)-1)]
        dx,dy=b[0]-a[0],b[1]-a[1]; d=math.hypot(dx,dy) or 1
        nx,ny=-dy/d,dx/d
        f=L[i]/tot; w=(w0+(w1-w0)*(f**0.9))/2
        left.append((p[0]+nx*w,p[1]+ny*w)); right.append((p[0]-nx*w,p[1]-ny*w))
    # round tip: semicircle approx
    tip=pts[-1]; w=w1/2
    poly=left+[tip]+right[::-1]
    return "M"+" L".join(f"{x:.2f},{y:.2f}" for x,y in poly)+"Z"

def mirror(segs): return [tuple((108-x,y) for x,y in s) for s in segs]

# --- tentacle centrelines (left side) ---
outer=[((46,55),(38,58),(27,56),(25.5,47)),((25.5,47),(25,41.5),(30.5,40),(32,44))]
middle=[((48.5,57),(41,63),(32.5,67),(32.5,75)),((32.5,75),(32.5,80),(38,81),(38.5,77))]
inner=[((51.5,58),(50.5,66),(45.5,72),(46.5,80)),((46.5,80),(47,84.5),(51.5,85),(52,81.5))]
W={'outer':(7.2,1.5),'middle':(7.6,1.5),'inner':(6.8,1.4)}

head="M54,21 C64.5,25 70,33.5 69.5,42 C69.2,48 66.5,52 62,54 L46,54 C41.5,52 38.8,48 38.5,42 C38,33.5 43.5,25 54,21Z"
face="M40.5,47.5 C44,52 48.5,53 54,53 C59.5,53 64,52 67.5,47.5 C69,55.5 63,61 54,61 C45,61 39,55.5 40.5,47.5Z"
eyes=[(48,54.2),(60,54.2)]
def eye(cx,cy,left):
    # Angry wedge: inner corner pulled down towards the centre, sharp outer tip.
    if left:
        return f"M{cx-4.2},{cy-2.0} L{cx+3.4},{cy+1.6} Q{cx+1.6},{cy+2.9} {cx-1.2},{cy+1.9} Q{cx-3.2},{cy+0.8} {cx-4.2},{cy-2.0}Z"
    return f"M{cx+4.2},{cy-2.0} L{cx-3.4},{cy+1.6} Q{cx-1.6},{cy+2.9} {cx+1.2},{cy+1.9} Q{cx+3.2},{cy+0.8} {cx+4.2},{cy-2.0}Z"
swirl="M56,38.5 C59,36.5 58,32 54.5,32 C50.5,32 48.5,36 50,39.5 C51.5,43 57,44 61,41"

def parts():
    t={}
    t['outer']=[taper(chain(outer),*W['outer']), taper(chain(mirror(outer)),*W['outer'])]
    t['middle']=[taper(chain(middle),*W['middle']), taper(chain(mirror(middle)),*W['middle'])]
    t['inner']=[taper(chain(inner),*W['inner']), taper(chain(mirror(inner)),*W['inner'])]
    return t
T=parts()
eyepath=" ".join(eye(x,y,i==0) for i,(x,y) in enumerate(eyes))

PAL={'bg':'#EEF2F3','teal':'#1E6B80','tealdark':'#134B5B','body':'#1D2329','grey':'#5E6A73'}
def svg_icon(p=PAL, mono=None, guide=False):
    c=lambda k: mono or p[k]
    out=[]
    if not mono: out.append(f'<rect width="108" height="108" fill="{p["bg"]}"/>')
    for d in T['inner']: out.append(f'<path d="{d}" fill="{c("grey")}"/>')
    for d in T['middle']: out.append(f'<path d="{d}" fill="{c("body")}"/>')
    for d in T['outer']: out.append(f'<path d="{d}" fill="{c("teal")}"/>')
    out.append(f'<path d="{head}" fill="{c("teal")}"/>')
    out.append(f'<path d="{face} {eyepath}" fill-rule="evenodd" fill="{c("body")}"/>')
    if not mono:
        out.append(f'<path d="{swirl}" fill="none" stroke="{p["tealdark"]}" stroke-width="3" stroke-linecap="round"/>')
        # dark lower face band behind eyes
    if guide: out.append('<circle cx="54" cy="54" r="33" fill="none" stroke="red" stroke-width=".4"/>')
    return "".join(out)

if __name__=="__main__":
    W2=1180
    s=f'<svg xmlns="http://www.w3.org/2000/svg" width="{W2}" height="430"><rect width="{W2}" height="430" fill="#DADDE3"/>'
    # big with guide
    s+=f'<g transform="translate(30,30) scale(3.4)">{svg_icon(guide=True)}</g>'
    # masked circle sizes
    for i,(sz,x) in enumerate([(180,440),(96,660),(56,790),(40,880)]):
        sc=sz/108
        s+=f'<g transform="translate({x},60) scale({sc})"><defs><clipPath id="c{i}"><circle cx="54" cy="54" r="54"/></clipPath></defs><g clip-path="url(#c{i})">{svg_icon()}</g></g>'
    # mono themed sample
    s+=f'<g transform="translate(440,260) scale(1.2)"><defs><clipPath id="m"><circle cx="54" cy="54" r="54"/></clipPath></defs><g clip-path="url(#m)"><rect width="108" height="108" fill="#D8E6EB"/>{svg_icon(mono="#1F4E5C")}</g></g>'
    # dark home-screen sample
    s+=f'<g transform="translate(640,260) scale(1.2)"><rect x="-20" y="-20" width="148" height="148" rx="20" fill="#14181C"/><defs><clipPath id="d"><rect width="108" height="108" rx="26"/></clipPath></defs><g clip-path="url(#d)">{svg_icon()}</g></g>'
    s+='</svg>'
    cairosvg.svg2png(bytestring=s.encode(),write_to="preview.png")
    json.dump({'T':T,'head':head,'face':face,'eyes':eyepath,'swirl':swirl,'PAL':PAL},open("parts.json","w"))
