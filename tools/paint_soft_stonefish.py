#!/usr/bin/env python3
"""The Stonefish (1.11.0): weathered grey stone with moss on its back and rounded brown fins.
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
        return None if c is None else Sharp(tuple(c))
    f.paint=q; return f.draw()

ST=hexes('#2c2b2b','#3f3e3d','#535250','#686663','#7e7c78','#96938e','#afaca6','#c9c6bf')
FN=hexes('#4a3326','#654635','#815b43','#9b7153','#b58a68')
MO=hexes('#2f3f22','#43582d','#5b733b','#77904e')
n1,n2,n3,n4=[noise(k) for k in(1111,1123,1137,1141)]


LOOK = 'C'      # the look Jake picked; the other letters are the takes he passed on


def stonefish(kind=LOOK):
    f=Fish('stonefish',7.6,3.4)
    f.box('head',9.8,12.6,4.6,8.3,2.9,'front'); f.box('snout',12.6,13.6,4.7,7.6,2.5,'front',skip=('west',)); f.box('lip',13.6,14.3,5.1,7.3,2.0,'front',skip=('west',))
    f.pair('ridge',10.4,12.2,8.3,8.9,1.1,2.5,'front')
    f.box('body',6.4,9.8,4.6,8.1,2.4,'body'); f.box('hump',6.9,9.4,8.1,8.7,1.5,'body',skip=('down',)); f.box('rear',4.0,6.4,4.8,7.3,1.6,'body'); f.box('stalk',2.8,4.0,5.1,6.7,.8,'body')
    f.fin('tail',-.2,3.2,3.5,8.3,'tail'); f.fin('dorsal',3.6,9.6,7.0,10.4,'body'); f.wings('pectoral',5.9,10.7,5.3,2.4,6.2,'body',-22.5)
    def cut(part,x,y,z):
        if part=='dorsal':                              # blunt spines with webbing between, lower toward the tail
            base=(8.7 if x>6.8 else 8.1 if x>6.4 else 7.3); k=int((x+20)*2)%3; top=base+.35+1.35*math.sin(max(0,min(1,(x-3.3)/6.6))*2.6+.35); return y<=top-(0 if k==0 else .55)
        if part=='tail': d=(3.2-x)/3.4; hh=.8+1.55*smooth(0,.55,d); return abs(y-5.9)<=hh and (d<.95-.35*(abs(y-5.9)/2.4)**2)
        if part=='pectoral':                            # a broad round fan
            o=(z-2.4)/3.8; c=8.5-.3*o; w=1.3+1.25*math.sin(min(1,o*1.15)*math.pi*.72); return abs(x-c)<=w and o<=1.02-.35*((x-c)/2.5)**2
        return True
    def paint(o):
        x,y,z,G,part=o['x'],o['y'],o['z'],o['G'],o['part']; top,low=o['top'],o['low']; fs=stroke(x,y,-.9,1.2,.5,n1)
        st=max(-.36,min(.34,stroke(x,G,-.5,1.6,.5,n1))); q=z*1.0 if top else y; u=x if not o['n'][0] else z
        if part in('dorsal','tail','pectoral'):
            r=(z-2.4)/3.8 if part=='pectoral' else (3.2-x)/3.4 if part=='tail' else (y-8)/2.2; ray=(int((x+20)*2)%3==0) if part!='tail' else int(y*2)%3==0
            band=math.sin(r*7+.4); return P(FN,.42+(.13 if ray else -.02)+.11*band+fs*.3)
        h=0 if top else 1 if low else max(0,min(1,(8.6-y)/4))
        if part=='head' and o['side'] and abs(x-12.02)<.24 and abs(y-8.07)<.2: return (16,15,15)
        if part in('ridge','hump'): h=.02
        m=n2(u*.55,q*.6,2,sc=1.3)-.5; mm=n4(u*.9,q*.9,5,sc=1.1)-.5
        if kind=='A':                                   # cobbles: rounded stones, each its own grey, lit at the top edge
            a,b=1.5,1.25; pts=[((i+.5+.6*(n3(i*3.1,j*5.3,1,sc=1.0)-.5))*a,(j+.5+.6*(n3(i*4.7,j*2.9,7,sc=1.0)-.5))*b,i,j) for i in range(int(u//a)-1,int(u//a)+3) for j in range(int(q//b)-1,int(q//b)+3)]
            d=sorted((math.hypot(u-p,(q-r)*1.1),p,r,i,j) for p,r,i,j in pts); e=d[1][0]-d[0][0]; c=n3(d[0][3]*5.1,d[0][4]*4.3,4,sc=1.0)-.5
            if e<.2: return P(ST,.20+.1*(1-h)+st*.2)
            return P(ST,.50+c*.45+.16*(1 if q>d[0][2]+.2 and not top else 0)+st*.3-.12*h)
        t=.60-.30*h+m*.45+st*.5+(.05 if top else 0)
        if kind=='B': return P(ST,t+(.12 if mm>.24 else -.12 if mm<-.24 else 0))                         # weathered stone: soft cloudy greys, paler where the light falls
        g=smooth(.0,.22,n4(u*.55,q*.6,9,sc=1.3)-.5+.16*(1-h*2.0)+st*.2)                                   # mossy: the same stone with moss settling on top
        if g>.55: return P(MO,.35+st*.9+m*.5+.2*(1-h))
        return P(ST,t)
    return soft(f,paint,cut)


if __name__ == '__main__':
    f = stonefish()
    Image.fromarray(f.img).save('common/src/main/resources/assets/orefishfarm/textures/item/fish/stonefish.png')
    with open('common/src/main/fishmodels/fish_category/stonefish.json', 'w') as out: json.dump(f.model(), out, indent=1)
