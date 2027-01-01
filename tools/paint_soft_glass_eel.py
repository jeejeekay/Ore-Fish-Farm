#!/usr/bin/env python3
"""The Glass Eel (1.11.0): clear glass with its spine and red heart showing through.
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

GL=hexes('#3f7f8c','#5fa3ad','#86c3c9','#aeddde','#d3f0ee','#f5fffd')
GR=hexes('#1c5a4a','#2f7f67','#4fa586','#7fc9a9','#b3e6cd','#eafff4')
PA=[hexes('#8c2f4a','#cf5f78','#f2a3b0'),hexes('#a8741f','#e0aa44','#f8dc94'),hexes('#2a6a94','#4f9fca','#a2d8ee'),hexes('#2f7d55','#55b583','#aee5c4'),hexes('#5f4796','#9377c9','#cdbcf0')]
n1,n2,n3,n4=[noise(k) for k in(811,823,837,841)]


LOOK = 'A'      # the look Jake picked; the other letters are the takes he passed on


def glass_eel(kind=LOOK):
    f=Fish('glass_eel',9.6,4.4)
    f.fin('spine_f',9.6,13.4,7.2,8.0,'front'); f.fin('spine_b',4.4,9.6,7.2,8.0,'body'); f.fin('spine_t',1.9,4.4,7.2,8.0,'tail')     # seen through the glass, so drawn first
    f.box('head',12.8,14.6,6.8,8.4,.6,'front'); f.box('snout',14.6,15.5,7.0,7.9,.42,'front',skip=('west',))
    f.box('body_1',9.6,12.8,6.8,8.4,.55,'front',skip=('east','west')); f.box('body_2',7.0,9.6,6.8,8.4,.5,'body',skip=('east','west')); f.box('body_3',4.4,7.0,6.9,8.3,.45,'body',skip=('east','west')); f.box('tail_body',1.8,4.4,7.1,8.1,.35,'tail',skip=('east',))
    f.fin('fin_1',9.6,11.2,8.4,8.9,'front'); f.fin('fin_2',4.4,9.6,8.35,8.85,'body'); f.fin('anal',4.4,8.2,6.4,6.9,'body'); f.fin('tail_fin',-.6,4.4,6.6,8.6,'tail'); f.sides('pectoral',11.6,12.6,7.0,7.5,.55,'front',flare=22.5)
    def cut(part,x,y,z):
        if part=='tail_fin': d=(4.4-x)/5; w=1.0*(1-d**3)**.6; return abs(y-7.6)<=w+.05
        if part.startswith('spine'): return abs(y-(7.6+.0))<.25 or (int(x*2)%2==0 and y<7.5 and x>5)                       # a thread of bone with little ribs
        return True
    def paint(o):
        x,y,G,part=o['x'],o['y'],o['G'],o['part']; top,low=o['top'],o['low']; fs=stroke(x,y,-.9,1.2,.5,n1)
        st=max(-.36,min(.34,stroke(x,G,-.3,1.9,.5,n1))); m=n2(x*.7,G,2,sc=1.25)-.5; pal=GR if kind=='B' else GL
        if part.startswith('spine'):
            if part=='spine_f' and 11.6<x<12.6 and y<7.9: return (206,62,72,255)                                # the little red heart
            return {'A':(238,246,240,255),'B':(214,240,222,255),'C':(70,72,84,255)}[kind]
        if part in('fin_1','fin_2','anal','tail_fin','pectoral'):
            edge=not cut(part,x,y+.5,0) or not cut(part,x,y-.5,0) or not cut(part,x-.5,y,0) if part=='tail_fin' else y>8.8 or y<6.45
            return P(pal,.8+fs*.3+(.1 if int(x*2)%3==0 else 0))+((140 if int(x*2)%3==0 else 95),)
        if part=='head' and o['side'] and abs(x-13.95)<.27 and abs(y-7.85)<.27: return (12,16,20,255)
        lip=7.2
        if part=='snout' and not top and not low and abs(y-lip)<.24: return P(pal,.12)+(225,)
        if part=='head' and o['side'] and x>14.1 and abs(y-lip)<.27: return P(pal,.12)+(225,)
        h=0 if top else 1 if low else max(0,min(1,(8.4-y)/1.6)); hd=part in('head','snout')
        if kind in 'AB':                                # clear glass: bright along the edges, nearly empty in the middle
            rim=abs(h-.5)*2; gl=((x+h*1.5)%2.7<.5)*(h<.7)
            if gl and not hd: return P(pal,1.0)+(205,)
            a=(62 if kind=='A' else 88)+80*rim**2+st*60+(35 if hd else 0); t=(.5 if kind=='A' else .42)+.35*rim*(h<.5)-.18*(h>.7)+st*.4+(.12 if top else 0)
            return P(pal,t)+(int(max(45,min(235,a))),)
        k=(x*.52+h*.55); i=math.floor(k); q=k-i                 # stained: panes of colour set in dark leading
        lead=q<.25
        if lead and not hd: return (46,48,58,255)
        if hd: return P(PA[2],.5+st*.5+.2*top)+(200,)
        c=PA[(i*3)%5]; return P(c,.5+st*.8+.35*(q>.8 or top)-.15*(h>.8))+(185,)
    return soft(f,paint,cut)


if __name__ == '__main__':
    f = glass_eel()
    Image.fromarray(f.img).save('common/src/main/resources/assets/orefishfarm/textures/item/fish/glass_eel.png')
    with open('common/src/main/fishmodels/fish_category/glass_eel.json', 'w') as out: json.dump(f.model(), out, indent=1)
