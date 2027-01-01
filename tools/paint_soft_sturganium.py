#!/usr/bin/env python3
"""The Sturganium (1.11.0): the Sturgzinc's shape in dark uranium green with bright green plates. Writes its texture only.
Run from the repository root, after paint_soft_sturgzinc.py if that shape changed.
"""
import math
import os
import sys
from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
from fishkit import hexes, noise
from paint_soft_sturgzinc import P, mix, smooth, stroke, soft, sturgzinc

GN=hexes('#0d1811','#16281b','#213b28','#305338','#47724a','#659659','#8fc272','#c4ea9f')
GW=hexes('#067a14','#0cae1c','#22dc2a','#62f550','#b6ffa0')
n1,n2,n3,n4=[noise(k) for k in(1311,1323,1337,1341)]


def sturganium():
    f=sturgzinc(); cut=f.cut; f.name=f.texture='sturganium'
    def paint(o):
        x,y,G,part=o['x'],o['y'],o['G'],o['part']; fs=stroke(x,y,-.9,1.2,.5,n1); top,low=o['top'],o['low']
        st=max(-.36,min(.34,stroke(x,G,-.35,1.8,.5,n1))); m=n2(x*.7,G,2,sc=1.25)-.5
        if part.startswith('scute'): return P(GW,.72 if top else .52 if o['side'] else .4)
        if part in('dorsal','anal','pelvic','pectoral','tail'):
            r=(y-8.1)/2 if part=='dorsal' else abs(y-7.5)/3.7 if part=='tail' else (o['z']-1.1)/2.2 if part=='pectoral' else .4
            if r>.74 and part in('tail','dorsal'): return P(GW,.2+fs*.3)                         # lit tips
            return P(GN,.34-.10*max(0,r)+fs*.35+(.08 if int(x*2)%2 else -.03))
        if part=='barbels': return P(GN,.55)
        yt=dict(head=8.9,snout=8.5,tip=8.3,body_front=9.0,body_rear=8.9,stalk=8.6)[part]; h=0 if top else 1 if low else max(0,min(1,(yt-y)/2.8))
        if part=='head' and o['side'] and abs(x-13.21)<.2 and abs(y-8.01)<.2: return (214,255,190)   # its eye was always pale, the head is too dark for a black one
        if part=='head' and o['side'] and x<12.15 and .2<h<.85: return P(GN,.12+.25*h)
        if o['n'][0]<0: return P(GN,.12)
        if low: return P(GN,.84+st*.15)
        belly=smooth(.55,.9,h+st*.25); t=.20+.30*h+st*.4+m*.2+(.08 if top and o['z']<.4 else 0)+(.10 if part in('snout','tip') else 0)
        t=t*(1-belly)+(.76+st*.25)*belly
        # a row of bright plates along each side, like the Sturgzinc's
        row=((.33<h<.50 if part=='body_front' else .36<h<.55) and o['side'] and part.startswith('body')); px=(x+.12)%1.36
        if row: return P(GW,.55 if px>.9 else .34) if px>.45 else P(GN,.10)
        return P(GN,t)
    return soft(f,paint,cut)


if __name__ == '__main__':
    Image.fromarray(sturganium().img).save('common/src/main/resources/assets/orefishfarm/textures/item/fish/sturganium.png')
