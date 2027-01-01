#!/usr/bin/env python3
"""The Shardine (1.11.0): a silvery sardine with loose dark spots and ice shards of different sizes on its back.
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

IC=hexes('#2f4763','#456487','#5f85ab','#82a8c9','#a9cbe2','#cfe6f4','#edf8fd')
n1,n2,n3,n4=[noise(k) for k in(1811,1823,1837,1841)]
def at(o,ex,ey):
    """True on the one texel of a side that holds this point (one-pixel eyes)"""
    e=o['e']; w=(e['b'][0]-e['a'][0]); h=(e['b'][1]-e['a'][1]); tw=w/max(1,math.ceil(w*2-1e-6)); th=h/max(1,math.ceil(h*2-1e-6))
    return o['side'] and math.floor((ex-e['a'][0])/tw)==math.floor((o['x']-e['a'][0])/tw) and math.floor((ey-e['a'][1])/th)==math.floor((o['y']-e['a'][1])/th)


LOOK = 'A'      # the look Jake picked; the other letters are the takes he passed on


def shardine(kind=LOOK):
    f=Fish('shardine',7.6,3.4)
    f.box('head',10.6,13.0,5.9,8.7,1.1,'front'); f.box('snout',13.0,14.2,6.1,7.9,.8,'front',skip=('west',))
    f.box('body',7.0,10.6,5.7,9.1,1.2,'front'); f.box('rear',4.6,7.0,6.0,8.7,.95,'body'); f.box('stalk',3.0,4.6,6.6,8.1,.55,'body')
    for i,(x,h,w,g,an) in enumerate(((9.5,2.3,.42,'front',22.5),(8.3,3.2,.5,'front',22.5),(7.1,2.5,.42,'front',22.5),(5.9,1.6,.34,'body',45))):      # ice shards, each its own size and lean
        y0=8.8 if g=='front' else 8.4; f.box(f'shard{i}',x-w,x+w,y0,y0+h,w*.85,g); f.els[-1]['rot']=dict(angle=an,axis='z',origin=[x,y0,8])
    f.fin('tail',-.2,3.5,4.0,10.6,'tail'); f.fin('anal',4.2,7.2,3.7,6.2,'body'); f.wings('pectoral',8.3,10.6,6.4,1.2,3.6,'front',-22.5)
    def cut(part,x,y,z):
        if part=='tail': d=abs(y-7.3)/3.3; lead=3.5-2.3*d; return lead-(1.3*(1-d)+.9)<=x<=lead+.1
        if part=='anal': b=7-x; u=(6.0-y)/2.1; return u<=.1 or u*.9-.1<=b<=1.2+1.4*(1-u)
        if part=='pectoral': o=(z-1.2)/2.4; lead=10.65-1.2*o**1.3; return lead-(1.4*(1-o)+.6)<=x<=lead+.05
        return True
    def paint(o):
        x,y,z,G,part=o['x'],o['y'],o['z'],o['G'],o['part']; top,low=o['top'],o['low']; fs=stroke(x,y,-.9,1.2,.5,n1)
        st=max(-.36,min(.34,stroke(x,G,-.45,1.8,.5,n1))); m=n2(x*.65,G*.9,2,sc=1.3)-.5
        if part.startswith('shard'):
            v=(y-o['e']['a'][1])/o['H']; return P(IC,.45+.55*v+(.10 if (o['col']+o['row'])%2==0 and o['side'] else -.04)) if not top else P(IC,1.0)
        if part in('tail','anal','pectoral'):
            r=abs(y-7.3)/3.3 if part=='tail' else (z-1.2)/2.4 if part=='pectoral' else (6-y)/2.1
            return P(IC,.48+.40*max(0,min(1,r))+fs*.3+(.05 if int((x+20)*2)%2 else -.03))
        yt=dict(head=8.9,snout=8.6,body=9.1,rear=8.9,stalk=8.7)[part]; h=0 if top else 1 if low else max(0,min(1,(yt-y)/3.3))
        if part=='head' and at(o,12.3,7.9): return (13,16,24)
        if part=='head' and o['side'] and x<11.05 and .15<h<.85: return P(IC,.22+.4*h)
        if o['n'][0]<0 or o['front'] and part in('body','rear'): return P(IC,.18)
        t=.24+.86*h+st*.38+m*.2+(.08 if top and z<.45 else 0); body=part in('body','rear','stalk')
        if kind=='A':                                   # a sardine's loose dark spots, no longer in a ruled row
            for sx,sy in((9.9,7.9),(8.8,7.4),(7.7,7.9),(6.3,7.4),(5.2,7.7)):
                if o['e']['a'][0]<=sx<o['e']['b'][0] and at(o,sx,sy): return P(IC,.06)
            return P(IC,t)
        if kind=='B' and body:                          # frost: pale ferns of rime creeping down from the back
            k=math.floor(x*2); d=(math.sin(k*12.9898)*43758.5453)%1; reach=.10+.34*d*d+.16*(math.sin(x*1.3)+1)/2
            if top: return P(IC,.84+st*.35)
            return P(IC,.97-.5*h+st*.2) if h<reach else mix(P(IC,t),P(IC,.9),.4) if h<reach+.13 else P(IC,t)
        if kind=='C' and body:                          # cracked ice: clear plates with pale seams
            pts=[((i+.5+.75*(n3(i*3.1,j*5.3,1,sc=1.0)-.5))*1.6,(j+.5+.75*(n3(i*4.7,j*2.9,7,sc=1.0)-.5))*1.4,i,j) for i in range(int(x//1.6)-1,int(x//1.6)+3) for j in range(int(G//1.4)-1,int(G//1.4)+3)]
            d=sorted((math.hypot(x-p,(G-r)*1.1),i,j) for p,r,i,j in pts); e=d[1][0]-d[0][0]
            return P(IC,.97) if e<.17 else P(IC,t*.9+.28*(n3(d[0][1]*5.1,d[0][2]*4.3,4,sc=1.0)-.5))
        return P(IC,t)
    return soft(f,paint,cut)


if __name__ == '__main__':
    f = shardine()
    Image.fromarray(f.img).save('common/src/main/resources/assets/orefishfarm/textures/item/fish/shardine.png')
    with open('common/src/main/fishmodels/fish_category/shardine.json', 'w') as out: json.dump(f.model(), out, indent=1)
