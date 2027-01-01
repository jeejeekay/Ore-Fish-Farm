#!/usr/bin/env python3
"""The Lazulionfish (1.11.0): wavering white stripes on lapis blue, gold-tipped spines and side fins spread like a real lionfish.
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

LA=hexes('#10245e','#173484','#1f48a6','#2c60c2','#4580d8','#6fa2e6')
WH=hexes('#8fa6cc','#b3c6e4','#d3e0f4','#eff5ff')
GO=hexes('#9c741c','#c99a2b','#edc14a','#ffe28a')
n1,n2,n3,n4=[noise(k) for k in(1611,1623,1637,1641)]
def at(o,ex,ey):
    """True on the one texel of a side that holds this point (one-pixel eyes)"""
    e=o['e']; w=(e['b'][0]-e['a'][0]); h=(e['b'][1]-e['a'][1]); tw=w/max(1,math.ceil(w*2-1e-6)); th=h/max(1,math.ceil(h*2-1e-6))
    return o['side'] and math.floor((ex-e['a'][0])/tw)==math.floor((o['x']-e['a'][0])/tw) and math.floor((ey-e['a'][1])/th)==math.floor((o['y']-e['a'][1])/th)


LOOK = 'A'      # the look Jake picked; the other letters are the takes he passed on


def lazulionfish(kind=LOOK):
    f=Fish('lazulionfish',7.6,3.0)
    f.box('head',10.8,13.3,5.7,9.5,1.4,'front'); f.box('snout',13.3,14.4,5.9,8.2,1.0,'front',skip=('west',))
    f.box('body',7.6,10.8,5.4,9.9,1.5,'front'); f.box('rear',4.6,7.6,5.9,9.3,1.15,'body'); f.box('stalk',3.0,4.6,6.7,8.5,.7,'body')
    f.fin('tail',-.4,3.3,4.6,10.8,'tail'); f.fin('spines',6.3,11.6,9.6,14.1,'front'); f.fin('soft',3.0,6.3,8.3,11.9,'body'); f.fin('anal',3.4,6.6,3.3,6.1,'body')
    f.wings('fan',4.6,10.6,6.7,1.45,7.0,'front',-22.5); f.pair('brow',12.3,12.8,9.5,10.6,.9,1.3,'front')
    def cut(part,x,y,z):
        if part=='spines':                              # long separate spines over a low web
            w=5.3/11; k=min(10,int((11.6-x)/w)); return y<=([12.0,0,13.3,0,14.1,0,14.1,0,13.5,0,12.4][k] if k%2==0 else 10.35)
        if part=='soft': b=6.3-x; c=4.7; return y<=9.2 and x<5.6 or ((x-c)/1.65)**2+((y-9.9)/1.95)**2<=1.03
        if part=='anal': c=5.0; return ((x-c)/1.6)**2+((y-4.8)/1.55)**2<=1.03
        if part=='tail': d=abs(y-7.7)/3.1; t=(3.3-x)/3.7; return d<=.34+.68*smooth(0,.5,t) and t<=1.0-.35*d**2.5
        if part=='fan':                                 # lionfish rays held out to the side: five ribbons spreading from the shoulder, free at their ends
            dx,dz=9.7-x,z-1.3; r=math.hypot(dx,dz); a=math.degrees(math.atan2(dx,dz))
            if r<2.3 and a>-25: return True
            return any(r<lim and abs(a-d)<60 and abs(r*math.sin(math.radians(a-d)))<.29 for d,lim in((-6,4.6),(13,5.7),(32,6.1),(51,5.8),(71,4.9)))
        return True
    def paint(o):
        x,y,z,G,part=o['x'],o['y'],o['z'],o['G'],o['part']; top,low=o['top'],o['low']; fs=stroke(x,y,-.9,1.2,.5,n1)
        st=max(-.36,min(.34,stroke(x,G,-.5,1.7,.5,n1))); m=n2(x*.65,G*.9,2,sc=1.3)-.5
        if part=='spines':
            if y>12.3+.0: return P(GO,.45+.4*(y>13.0)+fs*.2)
            return P(WH,.5+fs*.3) if 11.3<y<=12.3 else P(LA,.45+fs*.4)
        if part=='fan':
            r=math.hypot(9.7-x,z-1.3)
            if r>4.3: return P(GO,.5+.1*(r>5)+fs*.3)
            return P(WH,.6+fs*.4) if 1.5<r<2.3 or 3.3<r<=4.3 else P(LA,.55+fs*.3)
        if part in('tail','soft','anal'):
            q=math.hypot(x-4.6,(y-7.7)*.9) if part=='tail' else math.hypot(x-6.4,y-(8.6 if part=='soft' else 6.2)); w=(q+.3*math.sin(y*1.7))%1.5
            return P(WH,.45+fs*.4) if w<.5 else P(LA,.48+fs*.4)
        if part=='brow': return P(LA,.6)
        yt=dict(head=9.5,snout=9.1,body=9.9,rear=9.6,stalk=9.2)[part]; h=0 if top else 1 if low else max(0,min(1,(yt-y)/4.2))
        if part=='head' and at(o,12.6,8.3): return (14,14,22)
        if o['n'][0]<0: return P(LA,.1)
        t=.24+.48*h+st*.42+m*.22+(.08 if top and z<.5 else 0)
        if part=='snout': return P(LA,t)
        if kind=='A':                                   # stripes that waver, split and change width like a real lionfish's
            w=(x*.72+.16*math.sin(G*1.5+x*.5)+.5*m); q=w-math.floor(w); wd=.30+.12*math.sin(math.floor(w)*2.4)
            if o['front']: return P(LA,t)
            return P(WH,.55+st*.7-.15*(1-h)) if q<wd else P(WH,.0) if q<wd+.07 and st>0 else P(LA,t)
        if kind=='B':                                   # polished lapis: clouds of deeper blue, gold flecks, one faint stripe here and there
            v=math.sin(math.floor(x*2)*12.9898+math.floor(G*2)*78.233+(37.7 if top else 0))*43758.5453; v-=math.floor(v)
            if v>.925 and part!='head': return P(GO,.35+3*(v-.9))
            c=n4(x*.6,G*.7,6,sc=1.2)-.5; return mix(P(LA,t+c*.55),P(WH,.3+st),.55*smooth(.17,.3,c)) 
        a=n3(x*.5,G*.55,4,sc=1.4)*9+x*1.1; q=math.sin(a)                                                      # marbled: pale swirls run through the blue
        return mix(P(LA,t),P(WH,.45+st*.8),round(smooth(.35,.9,q)*3)/3*.9)
    return soft(f,paint,cut)


if __name__ == '__main__':
    f = lazulionfish()
    Image.fromarray(f.img).save('common/src/main/resources/assets/orefishfarm/textures/item/fish/lazulionfish.png')
    with open('common/src/main/fishmodels/fish_category/lazulionfish.json', 'w') as out: json.dump(f.model(), out, indent=1)
