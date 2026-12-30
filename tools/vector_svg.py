"""Turns Android vector drawables into SVG markup, so README graphics show the real app icon."""
import xml.etree.ElementTree as ET
A='{http://schemas.android.com/apk/res/android}'
def conv(paths):
    """Returns (defs, body) SVG markup for the given vector drawable files, drawn in their 108 x 108 viewport."""
    defs=''; body=''; gid=0
    for f in paths:
        r=ET.parse(f).getroot()
        for p in r.iter('path'):
            d=p.get(A+'pathData'); rule='evenodd' if p.get(A+'fillType')=='evenOdd' else 'nonzero'
            c=p.get(A+'fillColor'); alpha=p.get(A+'fillAlpha','1')
            if c:
                h=c.lstrip('#'); a=int(h[:2],16)/255; fill=f'#{h[2:]}'; op=a*float(alpha)
                body+=f'<path d="{d}" fill="{fill}" fill-opacity="{op:.3f}" fill-rule="{rule}"/>'
            else:
                g=p.find('.//gradient'); gid+=1; t=g.get(A+'type')
                stops=''.join(f'<stop offset="{i.get(A+"offset")}" stop-color="#{i.get(A+"color")[3:]}" stop-opacity="{int(i.get(A+"color")[1:3],16)/255:.3f}"/>' for i in g.findall('item'))
                if t=='linear': defs+=f'<linearGradient id="g{gid}" gradientUnits="userSpaceOnUse" x1="{g.get(A+"startX")}" y1="{g.get(A+"startY")}" x2="{g.get(A+"endX")}" y2="{g.get(A+"endY")}">{stops}</linearGradient>'
                else: defs+=f'<radialGradient id="g{gid}" gradientUnits="userSpaceOnUse" cx="{g.get(A+"centerX")}" cy="{g.get(A+"centerY")}" r="{g.get(A+"gradientRadius")}">{stops}</radialGradient>'
                body+=f'<path d="{d}" fill="url(#g{gid})" fill-rule="{rule}"/>'
    return defs, body
