#!/usr/bin/env python3
"""The Sandshark (1.11.0): a flat, round-winged angel shark with wind ripples running over its back and out along the fins.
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

SA=hexes('#4f3d22','#6d5632','#8f7344','#b09157','#c9ac70','#dcc48d','#ebdaae','#f7edcf')
n1,n2,n3,n4=[noise(k) for k in(511,523,537,541)]


def sandshark():
    """flat as a ray in front, a shark behind"""
    f=Fish('sandshark',8.0,2.4)
    f.box('head',11.2,14.6,5.5,7.1,2.2,'front'); f.box('snout',14.6,15.3,5.6,6.8,1.8,'front',skip=('west',))
    f.box('body_front',8.0,11.2,5.4,7.3,1.9,'front'); f.box('body_rear',5.2,8.0,5.5,7.1,1.25,'body'); f.box('body_end',3.4,5.2,5.7,6.9,.8,'body'); f.box('stalk',2.0,3.4,5.9,6.7,.45,'body')
    zi=1.9; zo=5.8
    f.wings('pectoral',6.9,12.4,5.85,zi,zo,'front',0); f.wings('pelvic',3.6,7.0,5.8,1.2,3.7,'body',0)
    f.fin('dorsal_1',4.0,5.5,6.8,8.5,'body'); f.fin('dorsal_2',2.3,3.7,6.6,8.1,'body'); f.fin('tail',-1.2,2.3,4.3,8.7,'tail')
    f.pair('barbel',15.3,15.7,5.5,5.9,.5,.8,'front')
    def cut(part,x,y,z):
        if part=='pectoral':                            # big angel wings: a shoulder lobe in front, swept corners
            o=(z-zi)/(zo-zi)
            lead=12.45-3.9*o**2.4; trail=7.0+2.2*o**2.5
            return trail<=x<=lead+.02
        if part=='pelvic': o=(z-1.2)/2.5; return 3.7+.1*o+1.0*max(0,o-.6)<=x<=7.05-2.0*o**1.5
        if part=='dorsal_1': b=5.5-x; u=(y-6.9)/1.6; return u<=0 or u*.9-.1<=b<=.95+.6*(1-u)**1.5
        if part=='dorsal_2': b=3.7-x; u=(y-6.7)/1.4; return u<=0 or u*.9-.1<=b<=.95+.5*(1-u)**1.5
        if part=='tail': d=abs(y-6.35)/2.2; lead=2.3-1.9*d; return lead-(1.5*(1-d)+.6)*(1 if y>6.35 else 1.15)<=x<=lead+.1
        return True
    def paint(o):
        x,y,z,part=o['x'],o['y'],o['z'],o['part']; top,low=o['top'],o['low']; G=-z if top else 7.2-y; fs=stroke(x,y,-.9,1.2,.5,n1)
        m=n2(x*.6,z*.7 if top or part in('pectoral','pelvic') else y,2,sc=1.25)-.5; c=n3(math.floor(x*2)*3.1,math.floor(z*2)*2.7,1,sc=1.0); st=max(-.36,min(.34,stroke(x,G,-.35,1.8,.5,n1)))
        def dune(zz):                                   # wind ripples bowing back from the spine, running on from the body out over the wings
            ph=(x*.50+.13*zz*zz**.35+.2*math.sin(zz*1.3+x*.45)+m*.4)%1.0; return .76-.44*smooth(0,.8,ph)
        if part in('pectoral','pelvic'):
            if o['n'][1]<0: return P(SA,.9+.05*fs)
            edge=not cut(part,x-.5,y,z) or not cut(part,x+.5,y,z) or not cut(part,x,y,z+.5) if z<(zo if part=='pectoral' else 3.7)-.5 else True
            return P(SA,dune(z)-(.16 if edge else 0)+st*.15)
        if part.startswith('dorsal') or part=='tail':
            r=(y-6.8)/1.6 if part!='tail' else abs(y-6.35)/2.2; return P(SA,.46-.26*max(0,r)+fs*.4+(.08 if int(x*2)%2 else -.03))
        if part=='barbel': return P(SA,.5)
        if low: return P(SA,.93+st*.15)
        hw=o['hw']
        if part=='head':
            if top and abs(x-13.39)<.2 and 1.1<z<1.5: return (20,15,11)                          # small eyes on top of the head, looking up
            if top and abs(x-13.87)<.2 and 1.0<z<1.5: return P(SA,.84)
            if top and abs(x-12.41)<.2 and 1.05<z<1.5: return P(SA,.1)                            # breathing holes behind them
            if o['side'] and x>13.3 and 5.9<y<6.4: return P(SA,.04)
            if o['side'] and x<11.8 and y<6.8: return P(SA,.16)
        if part=='snout' and not top and 5.9<y<6.45: return P(SA,.03)                            # a wide mouth right at the front
        if part=='snout' and o['front'] and y<5.9: return (244,238,220) if int((z+.02)*2)%2==0 else P(SA,.7)
        if o['n'][0]<0: return P(SA,.24)
        h=0 if top else max(0,min(1,(7.3-y)/1.9)); belly=smooth(.45,.8,h+st*.3)
        return P(SA,(dune(z if top else hw)+(.06 if top and z<.5 else 0)+st*.2)*(1-belly)+(.9+st*.15)*belly)
    return soft(f,paint,cut)


if __name__ == '__main__':
    f = sandshark()
    Image.fromarray(f.img).save('common/src/main/resources/assets/orefishfarm/textures/item/fish/sandshark.png')
    with open('common/src/main/fishmodels/fish_category/sandshark.json', 'w') as out: json.dump(f.model(), out, indent=1)
