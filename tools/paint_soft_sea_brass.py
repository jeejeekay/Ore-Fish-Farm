#!/usr/bin/env python3
"""The Sea Brass (1.11.0): brushed brass between its bronze bands and bright rivets.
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

BR=hexes('#5e3c0e','#875817','#b17c1f','#d09b2a','#e6b63c','#f3cf60','#fae38e','#fef3c2')
BZ=hexes('#47280f','#673c17','#8a531f','#a96b2b','#c6883c','#dca458')
VG=hexes('#2f5f50','#458069','#63a086','#8cc0a6')
n1,n2,n3,n4=[noise(k) for k in(1211,1223,1237,1241)]


LOOK = 'A'      # the look Jake picked; the other letters are the takes he passed on


def sea_brass(kind=LOOK):
    f=Fish('sea_brass',7.6,3.4)
    f.box('head',11.0,13.4,5.1,9.9,1.65,'front'); f.box('snout',13.4,14.2,5.6,7.9,1.1,'front',skip=('west',)); f.box('body',7.6,10.8,4.9,10.1,1.8,'front'); f.box('band',10.7,11.2,4.7,10.3,2.0,'front')
    f.box('rear',5.2,7.4,5.4,9.6,1.45,'body'); f.box('band2',7.2,7.7,5.0,10.0,1.75,'body'); f.box('stalk',3.4,5.2,6.4,8.6,.8,'body')
    f.fin('tail',.2,3.6,4.2,10.8,'tail'); f.fin('dorsal',7.5,10.8,9.9,12.2,'front'); f.fin('dorsal_b',4.6,7.5,8.4,11.9,'body'); f.fin('anal',4.8,7.3,3.5,6.4,'body'); f.wings('pectoral',7.9,10.3,6.6,1.8,4.1,'front',-22.5)
    for i,(x,y,z,g) in enumerate(((10.0,9.0,1.8,'front'),(10.0,5.6,1.8,'front'),(8.2,9.0,1.8,'front'),(8.2,5.6,1.8,'front'),(6.4,8.6,1.45,'body'),(6.4,6.0,1.45,'body'))): f.pair(f'rivet{i}',x-.25,x+.25,y-.25,y+.25,z-.1,z+.2,g)
    def cut(part,x,y,z):
        if part=='dorsal': b=10.8-x; top=10.1+min(1.95,.5+b*1.3); return y<=top-(0 if int((x+20)*2)%2==0 else .45)
        if part=='dorsal_b': b=7.5-x; top=(9.6 if x>5.2 else 8.6)+max(.2,2.2-b*.62); return y<=top
        if part=='anal': b=7.3-x; u=(6.2-y)/2.5; return u<=.3 or u*.7-.1<=b<=1.2+1.3*(1-u)
        if part=='tail': d=abs(y-7.5)/3.3; lead=3.6-2.2*d; return lead-(1.5*(1-d)+.95)<=x<=lead+.1
        if part=='pectoral': o=(z-1.8)/2.3; lead=10.35-1.1*o**1.4; return lead-(1.5*(1-o)+.7)<=x<=lead+.05
        return True
    def paint(o):
        x,y,z,G,part=o['x'],o['y'],o['z'],o['G'],o['part']; top,low=o['top'],o['low']; fs=stroke(x,y,-.9,1.2,.5,n1)
        st=max(-.36,min(.34,stroke(x,G,-.5,1.7,.5,n1))); m=n2(x*.6,G*.8,2,sc=1.3)-.5; w=st
        if part in('dorsal','dorsal_b','anal','tail','pectoral'):
            r=abs(y-7.5)/3.3 if part=='tail' else (y-9.8)/2.3 if part.startswith('dorsal') else (z-1.8)/2.3 if part=='pectoral' else (6.2-y)/2.5
            return P(BZ,.72-.26*max(0,r)+fs*.35+(.08 if int((x+20)*2)%2==0 else -.03))
        if part in('band','band2'):
            c=P(BZ,(.66 if top else .44)+.10*math.sin(y*1.7+1)+st*.2+(.0 if not low else -.1)); g=n4(x*.5,y*.9+z,4,sc=1.1)
            return mix(c,P(VG,.5+st),.75) if kind=='C' and g>.57 else c
        if part.startswith('rivet'): return P(BR,.97 if top or o['side'] else .7)
        if part=='head' and o['side'] and abs(x-12.69)<.22 and abs(y-8.69)<.22: return (16,12,8)
        h=0 if top else 1 if low else max(0,min(1,(10.1-y)/5.2)); t=.30+.5*h+st*.5+m*.22
        if top: t=.44+st*.4+m*.25+(.1 if z<.6 else 0)
        if kind=='A': return P(BR,t+.14*math.exp(-((h-.36)/.11)**2)*(not top))                            # brushed: a soft long shine high on the side
        if kind=='B':                                   # hammered: shallow round dents, each catching the light on its lower edge
            q=z if top else y; a=1.3; j=math.floor(q/a); uu=((x+(a/2 if j%2 else 0))%a)/a-.5; vv=(q%a)/a-.5; r=math.hypot(uu,vv)
            return P(BR,t*.8+.12+(.0 if r>.46 else -.15*vv*2-.05)+(.07 if r>.5 else 0))
        g=smooth(.02,.3,n4(x*.6,(z if top else y)*.7,8,sc=1.25)-.5+.15*(abs(x-10.95)<1.0 or abs(x-7.45)<.9)-.04)   # old brass: brown tarnish and a little green, thickest beside the bands
        c=mix(P(BR,t),P(BZ,.30+st*.5+.35*h),.72*g); return mix(c,P(VG,.5+st),.7) if g>.93 else c
    return soft(f,paint,cut)


if __name__ == '__main__':
    f = sea_brass()
    Image.fromarray(f.img).save('common/src/main/resources/assets/orefishfarm/textures/item/fish/sea_brass.png')
    with open('common/src/main/fishmodels/fish_category/sea_brass.json', 'w') as out: json.dump(f.model(), out, indent=1)
