#!/usr/bin/env python3
"""The Anglowfish (1.11.0): a dark round anglerfish with its glowstone lure lighting its brow.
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

DK=hexes('#15121b','#211c2a','#2f283b','#40374e','#544963','#6d617c','#8b7f98')
GL=hexes('#a8641c','#d9952f','#f6c25a','#ffe39a','#fff6d2')
n1,n2,n3,n4=[noise(k) for k in(1711,1723,1737,1741)]
def at(o,ex,ey):
    """True on the one texel of a side that holds this point (one-pixel eyes)"""
    e=o['e']; w=(e['b'][0]-e['a'][0]); h=(e['b'][1]-e['a'][1]); tw=w/max(1,math.ceil(w*2-1e-6)); th=h/max(1,math.ceil(h*2-1e-6))
    return o['side'] and math.floor((ex-e['a'][0])/tw)==math.floor((o['x']-e['a'][0])/tw) and math.floor((ey-e['a'][1])/th)==math.floor((o['y']-e['a'][1])/th)


LOOK = 'A'      # the look Jake picked; the other letters are the takes he passed on


def anglowfish(kind=LOOK):
    f=Fish('anglowfish',7.6,3.4)
    f.box('head',9.0,12.8,4.8,10.4,2.6,'front'); f.box('face',12.8,13.9,5.1,9.3,2.1,'front',skip=('west',)); f.box('snout',13.9,14.6,5.3,7.5,1.5,'front',skip=('west',))
    f.box('body',5.4,9.0,4.4,11.0,2.9,'body'); f.box('body_b',4.2,5.4,5.3,10.1,2.0,'body'); f.box('stalk',2.8,4.2,6.4,8.8,1.0,'body')
    f.fin('tail',-.5,3.1,4.4,10.8,'tail'); f.fin('dorsal',3.9,7.0,10.0,12.9,'body'); f.fin('anal',3.9,6.6,2.5,5.2,'body'); f.wings('pectoral',5.7,8.3,7.0,2.9,5.1,'body',-22.5)
    f.box('rod',11.8,12.2,10.3,12.1,.2,'front'); f.els[-1]['rot']=dict(angle=-22.5,axis='z',origin=[12,10.4,8]); f.box('lure',12.2,13.6,11.7,13.1,.7,'front'); f.els[-1]['glow']=True
    if kind!='A':
        for nme,x0,x1,y0,y1,hw,g in(('glow_h',9.0,12.8,4.8,10.4,2.6,'front'),('glow_b',5.4,9.0,4.4,11.0,2.9,'body')):   # lit texels a hair outside the skin
            k=len(f.els); f.sides(nme,x0,x1,y0,y1,hw+.02,g)
            for e in f.els[k:]: e['glow']=True
    def hsh(a,b): v=math.sin(math.floor(a*2)*12.9898+math.floor(b*2)*78.233)*43758.5453; return v-math.floor(v)
    def lit(x,y):
        if kind=='B': return .25+.6*hsh(x+9,y) if hsh(x,y)>.93 and y<9.8 and x<11.4 else None                             # loose sparks of glowstone
        for bx,by,d,ln in((10.8,9.0,-1,2.6),(11.7,5.5,1,1.9),(8.3,9.6,-1,3.0),(7.2,5.3,1,2.6),(6.1,8.6,-1,1.6)):     # cracks with light behind them
            u=(y-by)*d
            if 0<=u<ln and abs(x-bx-.32*math.sin(u*2.6+bx)+u*.2)<.26: return .62-.45*u/ln
        return None
    def cut(part,x,y,z):
        if part=='tail': d=abs(y-7.6)/3.2; t=(3.1-x)/3.6; return d<=.36+.66*smooth(0,.55,t) and t<=1.0-.3*d**2.5
        if part=='dorsal': b=7.0-x; top=10.4+2.5*math.sin(min(1,(b+.3)/2.9)*math.pi*.75); return y<=top-(.5 if int((x+20)*2)%2 else 0)
        if part=='anal': b=6.6-x; u=(5.2-y)/2.7; return u<=.25 or u*.8-.1<=b<=1.5+1.2*(1-u)
        if part=='pectoral': o=(z-2.9)/2.2; c=7.0-.3*o; return abs(x-c)<=.75+.6*math.sin(min(1,o+.1)*math.pi*.75)
        return True
    def paint(o):
        x,y,z,G,part=o['x'],o['y'],o['z'],o['G'],o['part']; top,low=o['top'],o['low']; fs=stroke(x,y,-.9,1.2,.5,n1)
        if part.startswith('glow'): v=lit(x,y); return None if v is None else P(GL,v)
        if part=='lure': return P(GL,.62+.5*(n3(x*2.3+z,y*2.3,3,sc=1.0)-.5)*1.6)
        if part=='rod': return P(DK,.3)
        st=max(-.36,min(.34,stroke(x,G,-.5,1.7,.5,n1))); m=n2(x*.5,G*.6,2,sc=1.4)-.5
        if part in('tail','dorsal','anal','pectoral'): return P(DK,.56+fs*.35+(.07 if int((y if part=='tail' else x+20)*2)%2==0 else -.05))
        h=0 if top else 1 if low else max(0,min(1,(10.8-y)/6.2))
        if part=='head' and at(o,12.3,8.7): return (232,186,96)
        if o['n'][0]<0: return P(DK,.1)
        t=.12+.62*h**1.2+st*.38+m*.3+(.06 if top and z<.9 else 0)
        near=math.exp(-(((x-12.9)/2.6)**2+((y-11.5)/2.6)**2)) if kind=='A' else 0                               # the lure's light falling on its brow
        return mix(P(DK,t),P(GL,.25+st),.55*near) if near>.12 else P(DK,t)
    return soft(f,paint,cut)


if __name__ == '__main__':
    f = anglowfish()
    Image.fromarray(f.img).save('common/src/main/resources/assets/orefishfarm/textures/item/fish/anglowfish.png')
    with open('common/src/main/fishmodels/fish_category/anglowfish.json', 'w') as out: json.dump(f.model(), out, indent=1)
