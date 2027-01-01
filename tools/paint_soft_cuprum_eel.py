#!/usr/bin/env python3
"""The Cuprum Eel (1.11.0): polished copper with a shine along its side, a painted mouth and one fin running round the tail.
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

CU=hexes('#3a180d','#552616','#743620','#964a2c','#b8623c','#d68157','#eda67c','#fbcda6')
n1,n2,n3,n4=[noise(k) for k in(311,323,337,341)]


def cuprum_eel():
    f=Fish('cuprum_eel',9.4,3.4)
    f.box('head',12.4,15.0,6.1,8.6,.9,'front'); f.box('snout',15.0,15.8,6.3,7.9,.65,'front',skip=('west',))
    f.box('body_1',9.4,12.4,6.1,8.7,1.0,'front'); f.box('body_2',6.2,9.4,6.2,8.6,.9,'body'); f.box('body_3',3.4,6.2,6.4,8.4,.75,'body')
    f.box('tail_body',1.2,3.4,6.7,8.1,.5,'tail')
    f.fin('fin_1',9.4,12.0,8.2,9.8,'front'); f.fin('fin_2',6.2,9.4,8.2,9.8,'body'); f.fin('fin_3',3.4,6.2,8.0,9.8,'body')
    f.fin('anal',3.4,8.0,5.2,6.6,'body'); f.fin('tail_fin',-.9,3.4,5.2,9.8,'tail'); f.sides('pectoral',10.6,12.0,6.5,7.5,1.0,'front',flare=22.5)
    def edge(x): return 9.1+(.5 if x<8.3 else 0)
    def cut(part,x,y,z):
        if part.startswith('fin'): return y<=min(edge(x),8.5+(12.1-x)*.75)
        if part=='anal': return y>=max(5.6,6.6-(8.1-x)*.6)
        if part=='tail_fin':                            # a ribbon running to a soft point
            d=(3.4-x)/4.3; w=2.15*(1-d**2.2)**.6; return abs(y-7.4)<=w+.05
        if part=='pectoral': return not(x<11.1 and y>7.0)
        return True
    def paint(o):
        x,y,G,part=o['x'],o['y'],o['G'],o['part']; fs=stroke(x,y,-1.1,1.2,.5,n1)
        st=max(-.36,min(.34,stroke(x,G,-.4,1.8,.5,n1))); m=n2(x*.75,G*1.0,2,sc=1.25)-.5
        if part.startswith('fin') or part in('anal','tail_fin','pectoral'):
            r=y-8.4 if part.startswith('fin') else 6.4-y if part=='anal' else abs(y-7.4)-.6+(1.2-x)*.35 if part=='tail_fin' else .3
            ray=.07 if int(x*2)%2 else -.05
            if part=='tail_fin' and r<.0: return P(CU,.38+st*.4)
            t=smooth(.0,1.3,r)
            return P(CU,.3+.34*t+ray+fs*.25)
        top,low=o['top'],o['low']; yy=(y-6.1)/2.6; h=0 if top else 1 if low else max(0,min(1,1-yy))
        if part in('head','snout'):
            if o['side'] and abs(x-14.25)<.27 and abs(y-7.85)<.27 and part=='head': return (18,14,14)
            if o['side'] and abs(x-13.75)<.27 and abs(y-7.85)<.27 and part=='head': return P(CU,.95)            # a bright ring behind the eye
            lip=6.85
            if (part=='snout' and not top and not low and abs(y-lip)<.27): return P(CU,.03)
            if part=='head' and o['side'] and x>14.0 and abs(y-lip)<.27: return P(CU,.06)
            if part=='head' and o['side'] and 13.5<x<14.0 and abs(y-lip)<.27: return P(CU,.2)
            if part=='snout' and o['front'] and .2<o['z']<.55 and abs(y-7.4)<.27: return P(CU,.2)              # nostrils
        if o['n'][0]<0: return P(CU,.2)
        # polished copper: a light runs along the flank, over slow dark clouds
        lit=math.exp(-((h-.38)/.15)**2)*(.75+.5*math.sin(x*1.4)*.5); tone=.34+.3*h+lit*.34+st*.5-.14*smooth(.05,.3,m)
        if top: tone=.34+st*.45+(.16 if o['z']<.35 else 0)-.12*smooth(.0,.3,m)
        return P(CU,tone+(.05 if part in('head','snout') else 0))
    return soft(f,paint,cut)


if __name__ == '__main__':
    f = cuprum_eel()
    Image.fromarray(f.img).save('common/src/main/resources/assets/orefishfarm/textures/item/fish/cuprum_eel.png')
    m = f.model()
    with open('common/src/main/fishmodels/fish_category/cuprum_eel.json', 'w') as out: json.dump(m, out, indent=1)
