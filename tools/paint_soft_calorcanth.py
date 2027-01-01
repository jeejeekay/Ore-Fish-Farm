#!/usr/bin/env python3
"""The Calorcanth (1.11.0): heavy overlapping scales in dark and bright calorite red, fleshy round fins, a blunt snout.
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

CA=hexes('#2a0820','#450c2a','#631230','#841a35','#a5283b','#c43f46','#dd665a','#f0957c')
PL=hexes('#c98a78','#e6b29b','#f6d6bf')
HT=hexes('#c23a1c','#e8642a','#ffa04a','#ffd68a')
n1,n2,n3,n4=[noise(k) for k in(1411,1423,1437,1441)]
def at(o,ex,ey):
    """True on the one texel of a side that holds this point (one-pixel eyes)"""
    e=o['e']; w=(e['b'][0]-e['a'][0]); h=(e['b'][1]-e['a'][1]); tw=w/max(1,math.ceil(w*2-1e-6)); th=h/max(1,math.ceil(h*2-1e-6))
    return o['side'] and math.floor((ex-e['a'][0])/tw)==math.floor((o['x']-e['a'][0])/tw) and math.floor((ey-e['a'][1])/th)==math.floor((o['y']-e['a'][1])/th)


LOOK = 'C'      # the look Jake picked; the other letters are the takes he passed on


def calorcanth(kind=LOOK):
    f=Fish('calorcanth',7.6,2.4)
    f.box('head',11.0,13.8,5.3,9.3,1.25,'front'); f.box('snout',13.8,15.0,5.6,8.3,.95,'front',skip=('west',))
    f.box('body_front',7.6,11.0,5.1,9.9,1.4,'front'); f.box('body_rear',4.6,7.6,5.6,9.5,1.1,'body'); f.box('stalk',2.4,4.6,6.3,8.9,.75,'body'); f.box('tail_core',.4,2.4,6.9,8.3,.4,'tail')
    f.fin('tail',-.4,3.4,3.9,11.3,'tail'); f.fin('tail_tip',-2.0,.5,6.5,8.7,'tail'); f.fin('dorsal',7.7,10.7,9.7,12.7,'front')
    f.box('lobe_top',5.0,6.0,9.2,10.2,.35,'body'); f.fin('dorsal_2',2.9,6.0,9.5,12.3,'body'); f.box('lobe_low',4.4,5.4,4.7,5.8,.35,'body'); f.fin('anal',2.4,5.4,2.8,5.5,'body')
    f.pair('arm',9.5,10.6,5.8,6.7,1.3,2.1,'front'); f.wings('pectoral',7.0,10.6,6.25,2.0,4.6,'front',-22.5)
    f.pair('leg',7.8,8.7,4.6,5.5,.5,1.1,'front'); f.sides('pelvic',6.2,8.6,2.9,5.0,.85,'front',flare=22.5)
    def cut(part,x,y,z):
        if part=='tail':                                # two rounded lobes round the middle of the tail
            d=abs(y-7.6)/3.7; c=1.35-.5*d; return abs(x-c)<=1.75*(1-d**2.6)**.55+.05 and not(d<.3 and x<.4)
        if part=='tail_tip': d=abs(y-7.6)/1.1; return x>=-2.0+1.3*d**1.6 and d<=1.0
        if part=='dorsal': b=10.7-x; u=(y-9.9)/2.8; return u<=0 or u*1.0-.1<=b<=2.2+.9*(1-u)**1.5-(.5 if u>.8 and int(x*2)%2 else 0)
        if part=='dorsal_2': c=4.35; return ((x-c)/1.6)**2+((y-10.5)/1.75)**2<=1.05 and x<=5.9-(y-9.5)*.25
        if part=='anal': c=3.85; return ((x-c)/1.6)**2+((y-4.5)/1.7)**2<=1.05 and x<=5.3-(5.5-y)*.25
        if part=='pectoral': o=(z-2.0)/2.6; c=9.2-.9*o; return abs(x-c)<=(.9+.95*math.sin(min(1,o*1.1+.1)*math.pi*.8)) 
        if part=='pelvic': b=8.6-x; u=(5-y)/2.1; return u*.6-.1<=b<=1.3+.9*math.sin(min(1,u*1.2)*math.pi*.7)
        return True
    def paint(o):
        x,y,z,G,part=o['x'],o['y'],o['z'],o['G'],o['part']; top,low=o['top'],o['low']; fs=stroke(x,y,-.9,1.2,.5,n1)
        st=max(-.36,min(.34,stroke(x,G,-.45,1.7,.5,n1))); m=n2(x*.65,G*.9,2,sc=1.3)-.5
        fin=part in('tail','tail_tip','dorsal','dorsal_2','anal','pectoral','pelvic')
        if fin:
            r=abs(y-7.6)/3.7 if part=='tail' else (y-9.8)/2.8 if part.startswith('dorsal') else (z-2)/2.6 if part=='pectoral' else (5.3-y)/2.4 if part!='tail_tip' else (.5-x)/2.5
            ray=.07 if int((y if part in('tail','tail_tip') else x)*2)%2 else -.04; r=max(0,min(1,r))
            if kind=='B': return mix(P(CA,.36+ray+fs*.3),P(HT,.05+.35*r+fs*.3),round(.85*smooth(.45,1,r)*4)/4)
            return P(CA,.40+.14*r+ray+fs*.35)
        if part in('lobe_top','lobe_low','arm','leg','tail_core'): return P(CA,.34+st*.4+.12*top)
        yt=dict(head=9.5,snout=9.2,body_front=9.9,body_rear=9.7,stalk=9.5)[part]; h=0 if top else 1 if low else max(0,min(1,(yt-y)/4.4))
        if part=='head' and at(o,12.9,8.25): return (224,190,106)
        if part=='head' and o['side'] and x<11.45 and .15<h<.9: return P(CA,.14+.16*h)
        if o['n'][0]<0 or o['front'] and part.startswith('body'): return P(CA,.16)
        t=.24+.34*h+st*.5+m*.28+(.07 if top and z<.5 else 0)
        body=part in('body_front','body_rear','stalk')
        if kind=='A':                                   # a coelacanth's pale flecks: small soft patches, no two alike
            def c(a,b_): v=math.sin(math.floor(a*2)*12.9898+math.floor(b_*2)*78.233+(37.7 if top else 0))*43758.5453; return v-math.floor(v)
            if body and h<.9:
                if c(x,G)>.90: return mix(P(CA,t),P(PL,.35+st),.9)
                if max(c(x+.5,G),c(x,G+.5))>.90: return mix(P(CA,t),P(PL,.0),.22)                       # a soft edge beside them
            return P(CA,t)
        if kind=='B':                                   # hot inside: ember colours showing low on the sides and through a few seams
            g=smooth(.35,1.0,h+m*.9+st*.35); q=round(g*4)/4
            return mix(P(CA,t-.05),P(HT,.12+.5*q+st*.4),q*.72*(1 if body or part=='head' else .5))
        j=math.floor(G/.95); u=((x+(.6 if j%2 else 0))%1.2)/1.2; v=(G/.95)%1                                # heavy overlapping scales with paler rims
        if not body: return P(CA,t)
        e=math.hypot((u-.62)*1.25,(v-.5)*.9); rim=u<.38
        return P(CA,t+(.20 if rim and not(v<.25) else -.08 if u>.72 else 0)) if not rim or n3(j*3.1,math.floor((x+(.6 if j%2 else 0))/1.2)*2.3,1,sc=1.0)<.72 else mix(P(CA,t+.2),P(PL,.2),.55)
    return soft(f,paint,cut)


if __name__ == '__main__':
    f = calorcanth()
    Image.fromarray(f.img).save('common/src/main/resources/assets/orefishfarm/textures/item/fish/calorcanth.png')
    with open('common/src/main/fishmodels/fish_category/calorcanth.json', 'w') as out: json.dump(f.model(), out, indent=1)
