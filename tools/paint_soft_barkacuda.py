#!/usr/bin/env python3
"""The Barkacuda (1.11.0): furrowed bark with moss along its back and fin tips, and a long painted mouth with teeth.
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

BA=hexes('#1c130b','#2e2014','#443020','#5d4430','#785b40','#957655','#b2946c','#ccb186')
WO=hexes('#8a6538','#ab8249','#c69f60','#dcbb7d','#ecd39c')
MO=hexes('#26381a','#3a5424','#53722f','#73923f','#97b25a')
n1,n2,n3,n4=[noise(k) for k in(611,623,637,641)]


def barkacuda():
    f=Fish('barkacuda',8.0,2.0)
    f.box('head',11.8,14.0,6.1,8.2,.95,'front'); f.box('snout',14.0,16.4,6.1,7.6,.7,'front',skip=('west',))
    f.box('body_front',8.0,11.8,5.9,8.4,1.05,'front'); f.box('body_rear',3.8,8.0,6.1,8.2,.9,'body'); f.box('stalk',1.8,3.8,6.6,7.7,.5,'body')
    f.fin('dorsal_1',8.6,10.6,8.1,10.2,'front'); f.fin('dorsal_2',3.8,5.8,7.9,9.9,'body'); f.fin('anal',3.8,5.8,4.5,6.3,'body'); f.fin('pelvic',8.8,10.0,5.0,6.1,'front')
    f.fin('tail',-1.1,2.1,4.2,10.1,'tail'); f.sides('pectoral',9.5,11.3,6.2,7.2,1.05,'front',flare=22.5)
    def cut(part,x,y,z):
        if part=='dorsal_1': b=10.6-x; u=(y-8.3)/1.9; return u<=0 or u*.8-.1<=b<=1.95-u*.9+(.5 if int(y*2)%2 else 0)
        if part=='dorsal_2': b=5.8-x; u=(y-8.1)/1.8; return u<=0 or u*1.1-.1<=b<=1.1+.9*(1-u)**1.5
        if part=='anal': b=5.8-x; u=(6.2-y)/1.7; return u<=0 or u*1.1-.1<=b<=1.1+.9*(1-u)**1.5
        if part=='pelvic': b=10-x; u=(6-y); return u*.6-.1<=b<=1.2-u*.2
        if part=='pectoral': return not(x<10.1 and y>6.7)
        if part=='tail': d=abs(y-7.15)/2.95; lead=2.1-2.3*d; return lead-(1.3*(1-d)**.8+.55)<=x<=lead+.1
        return True
    def grain(x,G):                                     # long furrows that wander, split and join again
        w=G*.92+.30*math.sin(x*.8+.5)+.7*(n2(x*.42,G*.4,3,sc=1.2)-.5)+.1; k=w-math.floor(w); pl=n3(math.floor(w)*3.3,math.floor(x/2.6+math.floor(w)*.5)*2.1,1,sc=1.0)
        gap=(x/2.6+math.floor(w)*.5)%1<.17
        return k,pl-.5,gap
    def paint(o):
        x,y,G,part=o['x'],o['y'],o['G'],o['part']; fs=stroke(x,y,-.9,1.2,.5,n1); top,low=o['top'],o['low']
        st=max(-.36,min(.34,stroke(x,G,-.3,1.9,.5,n1))); m=n4(x*.75,G,2,sc=1.25)-.5
        if part in('dorsal_1','dorsal_2','anal','pelvic','pectoral','tail'):
            r=(y-8.2)/1.8 if part.startswith('dorsal') else abs(y-7.15)/2.95 if part=='tail' else (6.2-y)/1.7 if part!='pectoral' else .3
            if r>.55: return P(MO,.3+.4*r+fs*.4)
            return P(BA,.26+.16*r+fs*.4+(.08 if int(x*2)%2 else -.03))
        ytop=dict(head=8.2,snout=8.2,chin=8.2,body_front=8.4,body_rear=8.3,stalk=8.1)[part]; h=0 if top else 1 if low else max(0,min(1,(ytop-y)/2.3))
        if part=='snout' and not top and not low:       # a long mouth along the bottom of the snout, teeth showing
            if y<6.6: return P(BA,.68+st*.3)
            if y<7.1:
                if o['front']: return P(BA,.0)
                return (240,232,208) if int((x-14)*2)%2==0 else P(BA,.0)
        if part=='head':
            if o['side'] and abs(x-13.25)<.27 and abs(y-7.45)<.27: return (12,9,6)
            if o['side'] and (abs(x-12.75)<.27 and abs(y-7.45)<.27): return P(WO,.45)
            if o['side'] and x>12.9 and 6.55<y<6.9: return P(BA,.02)
            if o['side'] and x<12.3 and .25<h<.9: return P(BA,.1+.2*h)
        if o['n'][0]<0: return P(BA,.18)
        if low: return P(BA,.9+st*.2)
        k,pl,gap=grain(x,G if not top else -o['z']*1.1); belly=smooth(.55,.95,h+st*.25); ridge=.36+.34*(1-abs(k-.62)*1.7)+pl*.3+st*.2
        if k<.36: ridge=.12+st*.15
        elif gap: ridge-=.17
        if part=='head' and o['side'] and x>12.3 and 6.9<y<7.95: ridge=.5+st*.3        # calmer bark round the eye
        # moss gathers in the furrows along the back
        g=smooth(.55,.05,h-m*.7+st*.25)
        if g>.45 and (k<.5 or m>.08): return P(MO,.22+.45*(k if k>.26 else .1)+.25*(m+.3)+st*.3)
        return P(BA,ridge*(1-belly)+(.78+st*.3)*belly)
    return soft(f,paint,cut)


if __name__ == '__main__':
    f = barkacuda()
    Image.fromarray(f.img).save('common/src/main/resources/assets/orefishfarm/textures/item/fish/barkacuda.png')
    with open('common/src/main/fishmodels/fish_category/barkacuda.json', 'w') as out: json.dump(f.model(), out, indent=1)
