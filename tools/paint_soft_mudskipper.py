#!/usr/bin/env python3
"""The Mudskipper (1.11.0): wet brown mud with a few shining spots and blue flecks, hands to lean on and a blue-edged sail.
Writes its shape and its texture. Run from the repository root.
"""
import json
import math
import os
import sys
import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
from fishkit import Fish, Sharp, hexes, noise


def P(pal,t):
    t=max(0,min(.999,t))*(len(pal)-1); i=int(t); f=round((t-i)*3)/3
    return tuple(int(round(pal[i][k]*(1-f)+pal[i+1][k]*f)) for k in range(3))
def mix(a,b,f): f=max(0,min(1,f)); return tuple(int(round(a[k]*(1-f)+b[k]*f)) for k in range(3))
def smooth(a,b,v): v=max(0,min(1,(v-a)/(b-a))); return v*v*(3-2*v)
def stroke(x,g,ang,long,short,nf):
    c,s=math.cos(ang),math.sin(ang); return nf((x*c+g*s)/long+50,(-x*s+g*c)/short+50,3.3,sc=1.0)-.5

def soft(f,paint,cut=None):
    """paints a fishkit shape with one of the soft painters; cut(part,x,y,z) says where a flat fin is open"""
    by={}
    for e in f.els: by.setdefault(e['name'][:-2] if e['name'][-2:] in('_n','_s') else e['name'],e)
    def q(p,n,part,s,t):
        e=by[part]; a,b=e['a'],e['b']; x,y,z=p[0],p[1],abs(p[2]-8); hw=(b[2]-a[2])/2; H=b[1]-a[1]
        flat=min(b-a)<.01
        if flat and cut and not cut(part,x,y,z): return None
        zz=abs(p[2]-(a[2]+b[2])/2); N_=[int(round(v)) for v in n]
        G=zz-hw if N_[1]>0 else H+(hw-zz) if N_[1]<0 else b[1]-y
        c=paint(dict(x=x,y=y,z=z,n=N_,part=part,s=s,t=t,G=G,h=(b[1]-y)/H if H else 0,hw=hw,H=H,e=e,side=N_[2]!=0,top=N_[1]>0,low=N_[1]<0,front=N_[0]>0,col=int((b[0]-x)*2),row=int((b[1]-y)*2)))
        return None if c is None else Sharp(tuple(c[:3]))
    f.paint=q; return f.draw()

MU=hexes('#1f1710','#32261b','#493828','#634e39','#7e664c','#9b8164','#b99f80','#d6c0a0')
BL=hexes('#245a86','#3b86b8','#66b4dc','#a6dcf2')
n1,n2,n3,n4=[noise(k) for k in(411,423,437,441)]


def mudskipper():
    f=Fish('mudskipper',6.6,3.0)
    f.box('head',10.6,13.8,5.4,8.0,1.25,'front'); f.box('snout',13.8,14.4,5.5,7.2,1.0,'front',skip=('west',))
    f.box('body_front',6.6,10.6,5.4,7.8,1.0,'front'); f.box('body_rear',3.0,6.6,5.8,7.4,.7,'body')
    f.pair('eye',11.8,13.1,8.0,9.1,0,1.0,'front')
    f.fin('dorsal_front',7.2,10.2,7.5,10.9,'front'); f.fin('dorsal_rear',3.2,7.0,7.1,8.9,'body'); f.fin('pelvic',7.6,9.0,4.7,5.6,'front'); f.fin('anal',3.6,6.0,5.0,6.0,'body')
    f.fin('tail',-.2,3.1,4.7,8.6,'tail'); f.pair('arm',9.4,10.6,5.0,6.1,1.0,1.6,'front'); f.wings('hand',8.4,10.8,5.05,1.2,2.8,'front',-22.5)
    def cut(part,x,y,z):
        if part=='dorsal_front': b=10.2-x; return y<=min(10.95,8.3+b*3.2)-max(0,b-1.0)*.95
        if part=='dorsal_rear': return y<=8.55-abs(x-5.4)*.22
        if part=='anal': return y>=5.3+abs(x-4.8)*.25
        if part=='pelvic': return y>=5.6-(x-7.5)*.9
        if part=='tail': d=(3.1-x)/3.3; return abs(y-6.65)<=(.75+1.25*smooth(0,.5,d))*(1-max(0,d-.6)**2*3)+.02
        if part=='hand': o=(z-1.2)/1.6; return 8.9-.5*o<=x<=10.85-.6*o*o and not(z>2.3 and int(x*2)%2==0)
        return True
    def paint(o):
        x,y,G,part=o['x'],o['y'],o['G'],o['part']; fs=stroke(x,y,-1.1,1.2,.5,n1); top,low=o['top'],o['low']
        st=max(-.36,min(.34,stroke(x,G,-.5,1.5,.5,n1))); m=n2(x*.8,G,2,sc=1.2)-.5; c=n3(math.floor(x*2)*3.1,math.floor(G*2)*2.7,1,sc=1.0)
        if part=='eye':                                 # small dull eyes on the sides of the bumps, under a heavy lid: no whites, nothing looking forward
            out=o['n'][2]*(o['e']['a'][2]+o['e']['b'][2]-16)>0
            if out and abs(y-8.325)<.28 and 12.2<x<12.7: return (13,10,9)
            if out and abs(y-8.325)<.28 and x>12.7: return (122,92,48)
            if o['z']<.5 and not o['side']: return P(MU,.16+.1*top)                # a dark fold between the two bumps
            return P(MU,.44+st*.2 if top else .26+st*.25 if y>8.55 else .34+st*.25)
        if part.startswith('dorsal'):
            b=(y-7.5)/(3.2 if part=='dorsal_front' else 1.3); ray=.08 if int(x*2)%2 else -.05
            rim=not cut(part,x,y+.5,0); 
            if rim: return P(BL,.55+fs*.5)
            if int(x*2)%2==0 and int(y*2)%2==0 and b>.25: return P(BL,.3+.3*b)
            return P(MU,.24+.2*b+ray+fs*.25)
        if part=='tail': return P(MU,.26+.22*smooth(3,0,x)+(.1 if int(y*2)%2 else -.04)+fs*.25)
        if part in('pelvic','anal'): return P(MU,.42+fs*.3)
        if part=='hand': return P(MU,.46+.14*(o['z']>2)+(.08 if int(x*2)%2 else 0)+fs*.2)
        if part=='arm': return P(MU,.42+.1*top+st*.3)
        h=0 if top else 1 if low else max(0,min(1,(8.0-y)/2.5))
        if part in('head','snout'):
            lip=6.2                                     # a wide, easy mouth, curling up at the back
            if part=='snout' and not top and not low and abs(y-lip)<.27: return P(MU,.02)
            if part=='head' and o['side'] and x>12.8 and abs(y-lip)<.27: return P(MU,.05)
            if part=='head' and o['side'] and 12.3<x<12.8 and abs(y-lip-.5)<.27: return P(MU,.12)
            if o['side'] and x<11.15 and .2<h<.9: return P(MU,.2+.3*h)                                         # gill edge
        if o['n'][0]<0: return P(MU,.2)
        tone=.28+.5*smooth(.15,1.0,h)+st*.4
        fl=(part in('head','body_front') and .15<h<.75 and not top)
        # wet: slow brown clouds and a few shining wet spots
        tone+=-.16*smooth(.02,.25,m)+.06
        if top: tone=.34+st*.4-.14*smooth(.0,.22,m)
        if h<.5 and c>.80: return P(MU,.86)
        if fl and c<.2: return P(BL,.45+st*.5)
        return P(MU,tone)
    return soft(f,paint,cut)


if __name__ == '__main__':
    f = mudskipper()
    Image.fromarray(f.img).save('common/src/main/resources/assets/orefishfarm/textures/item/fish/mudskipper.png')
    m = f.model()
    parts = {g['name']: g for g in m['groups']}         # it swims in two parts, body and tail, as before
    parts['body']['children'] = sorted(parts.pop('front')['children'] + parts['body']['children']); parts['body']['origin'] = [8, 8, 8]
    m['groups'] = list(parts.values())
    with open('common/src/main/fishmodels/fish_category/mudskipper.json', 'w') as out: json.dump(m, out, indent=1)
