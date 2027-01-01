#!/usr/bin/env python3
"""The Desh Snapper (1.11.0): a soft sunset from red back to sandy belly, and sharp separate spines on its back.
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

RE=hexes('#4f1a20','#6f2526','#8f342a','#af4a2f','#c96736','#dc8a42','#eab05a','#f3d28a')
PU=hexes('#4a1c33','#6b2a40','#8b3c4b')
n1,n2,n3,n4=[noise(k) for k in(1511,1523,1537,1541)]
def at(o,ex,ey):
    """True on the one texel of a side that holds this point (one-pixel eyes)"""
    e=o['e']; w=(e['b'][0]-e['a'][0]); h=(e['b'][1]-e['a'][1]); tw=w/max(1,math.ceil(w*2-1e-6)); th=h/max(1,math.ceil(h*2-1e-6))
    return o['side'] and math.floor((ex-e['a'][0])/tw)==math.floor((o['x']-e['a'][0])/tw) and math.floor((ey-e['a'][1])/th)==math.floor((o['y']-e['a'][1])/th)


LOOK = 'A'      # the look Jake picked; the other letters are the takes he passed on


def desh_snapper(kind=LOOK):
    f=Fish('desh_snapper',7.2,2.7)
    f.box('head',10.6,13.2,5.5,9.7,1.1,'front'); f.box('snout',13.2,14.7,5.7,8.1,.8,'front',skip=('west',))
    f.box('body_front',7.2,10.6,5.1,10.4,1.25,'front'); f.box('body_mid',4.6,7.2,5.7,9.8,1.0,'body'); f.box('stalk',2.7,4.6,6.7,8.8,.6,'body')
    f.fin('tail',-.4,3.0,4.2,11.4,'tail'); f.fin('dorsal',7.2,10.8,10.1,13.6,'front'); f.fin('dorsal_2',3.4,7.2,8.7,11.7,'body'); f.fin('anal',3.6,6.8,3.6,6.0,'body')
    f.sides('pectoral',7.0,10.0,6.0,7.6,1.27,'front',flare=22.5); f.sides('pelvic',7.5,9.6,3.3,5.2,.6,'front',flare=22.5)
    def cut(part,x,y,z):
        if part=='dorsal':                              # a snapper's spines: sharp, one apart, standing well clear of the low web between them
            k=min(7,int((10.8-x)/.45)); return y<=([12.0,0,13.2,0,13.6,0,13.0,0][k] if k%2==0 else [0,10.7,0,11.2,0,11.4,0,11.3][k])
        if part=='dorsal_2': b=7.2-x; return y<=max(9.0,11.5+.15*b-.19*b*b)      # the soft back half, rounded off behind
        if part=='anal': b=6.8-x; u=(6-y)/2.4; return u<=.2 or u*.9-.1<=b<=1.6+1.6*(1-u)**1.2
        if part=='tail': d=abs(y-7.8)/3.6; lead=3.0-2.0*d; return lead-(1.35*(1-d)+1.0)<=x<=lead+.1
        if part=='pectoral': b=10.0-x; u=(7.6-y)/1.6; return abs(u-.42-.06*b)<=.6-.15*b*(b>1.4)
        if part=='pelvic': b=9.6-x; u=(5.2-y)/1.9; return u*.8-.1<=b<=1.3+.5*(1-u)
        return True
    def paint(o):
        x,y,z,G,part=o['x'],o['y'],o['z'],o['G'],o['part']; top,low=o['top'],o['low']; fs=stroke(x,y,-.9,1.2,.5,n1)
        st=max(-.36,min(.34,stroke(x,G,-.5,1.7,.5,n1))); m=n2(x*.65,G*.9,2,sc=1.3)-.5
        if part in('tail','dorsal','dorsal_2','anal','pectoral','pelvic'):
            if part=='dorsal' and y>11.5: return P(RE,.12+.10*(y<12.3))                                     # dark spine tips
            r=abs(y-7.8)/3.6 if part=='tail' else (y-9.8)/2.8 if part.startswith('dorsal') else .35; ray=.06 if int((x+20)*2)%2==0 else -.03
            return P(RE,(.38 if part!='pectoral' else .62)-.14*max(0,r)+ray+fs*.35)
        yt=dict(head=10.0,snout=9.4,body_front=10.4,body_mid=10.1,stalk=9.7)[part]; h=0 if top else 1 if low else max(0,min(1,(yt-y)/5.0))
        if part=='head' and at(o,12.3,8.35): return (20,12,10)
        if part=='head' and o['side'] and x<11.05 and .15<h<.85: return P(RE,.22+.3*h)
        if o['n'][0]<0: return P(RE,.2)
        t=max(.24,.32+.66*h+st*.36+m*.2+(.06 if top and z<.5 else 0)); body=part in('body_front','body_mid','stalk')
        if kind=='A': return P(RE,t)                                                                       # one soft sunset from red back to sandy belly
        if kind=='B':                                   # the same colours laid in scales, darker at their roots
            if not body: return P(RE,t)
            j=math.floor(G/.95); u=((x+(.6 if j%2 else 0))%1.2)/1.2; v=(G/.95)%1
            return P(RE,t+(.13 if u<.38 and v>.2 else -.10 if u>.72 else 0))
        b=math.cos((x+G*.35)*1.75+.6)+m*1.1; s=smooth(.15,.75,b)*(1-smooth(.45,.8,h+st*.3))                  # dust bands: dusky plum saddles fading down the sides
        return mix(P(RE,t),P(PU,.45+st*.9+.3*h),round(s*3)/3*.8) if body else P(RE,t)
    return soft(f,paint,cut)


if __name__ == '__main__':
    f = desh_snapper()
    Image.fromarray(f.img).save('common/src/main/resources/assets/orefishfarm/textures/item/fish/desh_snapper.png')
    with open('common/src/main/fishmodels/fish_category/desh_snapper.json', 'w') as out: json.dump(f.model(), out, indent=1)
