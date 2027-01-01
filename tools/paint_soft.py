#!/usr/bin/env python3
"""The soft painted textures (1.11.0). Strokes and scales are painted round the body, over the back and down the sides in
one piece, in blended shades. So far the Ironpaima (Jake's pick "Scales"): iron scales with rust in their rims, all rust
toward the tail. Writes the texture for the shape as it is. Run from the repository root.
"""
import json
import math
import os
import sys
import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
from fishkit import noise, hexes

M=json.load(open('common/src/main/fishmodels/fish_category/ironpaima.json'))
AX={'north':((0,1,0),(1,1,0)),'south':((0,0,1),(1,1,0)),'east':((2,1,0),(1,1,0)),'west':((2,0,1),(1,1,0)),'up':((0,0,1),(2,0,1)),'down':((0,0,1),(2,1,0))}
N={'north':(0,0,-1),'south':(0,0,1),'east':(1,0,0),'west':(-1,0,0),'up':(0,1,0),'down':(0,-1,0)}
def texture(paint):
    im=np.zeros((32,32,4),np.uint8)
    for e in M['elements']:
        a,b=e['from'],e['to']
        for q,f in e['faces'].items():
            u0,v0,u1,v1=[c*2 for c in f['uv']]; (ia,sa,sb),(ja,ta,tb)=AX[q]; nrm=N[q]
            fix=[i for i in range(3) if i not in(ia,ja)][0]
            for y in range(int(min(v0,v1)),int(math.ceil(max(v0,v1)))):
                for x in range(int(min(u0,u1)),int(math.ceil(max(u0,u1)))):
                    s=(x+.5-u0)/(u1-u0); t=(y+.5-v0)/(v1-v0)
                    p=[0,0,0]; p[fix]=b[fix] if sum(nrm)>0 else a[fix]
                    p[ia]=(b if sa else a)[ia]*(1-s)+(b if sb else a)[ia]*s; p[ja]=(b if ta else a)[ja]*(1-t)+(b if tb else a)[ja]*t
                    c=paint(p,nrm,e,q,s,t)
                    im[y,x]=(0,0,0,0) if c is None else tuple(c[:3])+(c[3] if len(c)>3 else 255,)
    return Image.fromarray(im)
# cool in the shade, warm in the light
IRON=hexes('#363b44','#4a505a','#5f666e','#767d82','#8f9596','#a9adab','#c3c5c0','#dcdcd5')
RUST=hexes('#55291f','#743624','#924629','#ae5933','#c67443','#d99560')
BLACK=(20,20,22)
def P(pal,t):
    """a colour in between two neighbours, in quarter steps: soft, but still clear pixels"""
    t=max(0,min(.999,t))*(len(pal)-1); i=int(t); f=round((t-i)*3)/3
    return tuple(int(round(pal[i][k]*(1-f)+pal[i+1][k]*f)) for k in range(3))
def mix(a,b,f): f=max(0,min(1,f)); return tuple(int(round(a[k]*(1-f)+b[k]*f)) for k in range(3))
def smooth(a,b,v): v=max(0,min(1,(v-a)/(b-a))); return v*v*(3-2*v)
n1,n2,n3=noise(31),noise(47),noise(59)
def girth(p,n,e):
    """How far round the body from the spine (0) over the edge and down to the keel, and that as 0..1."""
    a,b=e['from'],e['to']; hw=(b[2]-a[2])/2; H=b[1]-a[1]
    g=abs(p[2]-8) if n[1]>0 else hw+H+(hw-abs(p[2]-8)) if n[1]<0 else hw+(b[1]-p[1])
    return g,hw,H
def stroke(x,g,ang,long,short,N):
    c,s=math.cos(ang),math.sin(ang); u=x*c+g*s; v=-x*s+g*c
    return N(u/long+50,v/short+50,3.3,sc=1.0)-.5
def metal(tone,r):
    """iron with rust glazed over it; where both meet the rust is thin and brownish, so it feathers in"""
    r=smooth(.3,.8,r); r=round(r*5)/5
    c=P(IRON,tone); k=P(RUST,tone*.9+.06)
    thin=mix(c,(122,84,66),min(1,r*1.6)*.55) if r<.6 else c
    return mix(thin,k,r)
def ironpaima():
    def paint(p,n,e,q,s,t):
        part=e['name']; x=p[0]; side=n[2]!=0
        st_f=stroke(x,p[1]*1.3,-.9,1.1,.5,n1)
        if part=='tail':
            if x>1.2 and (p[1]>8.4 or p[1]<6.5): return None
            d=abs(p[1]-7.45)
            return P(RUST,.3+.34*smooth(0,1.5,1.6-x)*.6+.22*(1-smooth(.5,1.3,d))+st_f*.3+(.12 if x<.5 and d<1 else 0))
        if part=='dorsal':
            if n[1]>0: return P(RUST,.6+stroke(x,p[2],-.7,1.0,.5,n1)*.35+(.1 if x>5.6 else 0))
            return P(RUST,(.52 if t<.5 else .24)+stroke(x,t*1.2,-.8,1.2,.6,n1)*.4)
        if 'fin' in part: return P(RUST,.58-.3*t+(.1 if s>.5 else -.02))
        g,hw,H=girth(p,n,e); G=g+1.2-hw
        k=min(1,max(0,(G-.5)/3.5)); st=stroke(x,G,-.62,1.5,.45,n1); so=n2(x*.8,G,1,sc=1.4)-.5
        base=.17+.72*k**1.15
        if part in('head','mid') and n[1]==0:
            h=(e['to'][1]-p[1])/H; base=.27+.52*h**1.2+(.13*(stroke(x,(e['to'][1]-p[1])*1.5,-.8,1.1,.7,n3)>.02)-.06)
        if part in('head','mid'):
            if part=='head':
                if n[0]>0:
                    lip=.34<t<.67
                    edge=abs(p[2]-8)>.55
                    return P(IRON,.1 if lip and not edge else .22 if lip else .34+.12*(not edge) if t<.34 else .72)
                if side:
                    col=int((x-12.15)/.47); row=int(t*3)
                    if col==2 and row==0: return BLACK
                    if row==1 and col==4: return P(IRON,.2)                     # the mouth runs round the corner
                    if row==1 and col==3: return P(IRON,.36)
                    return P(IRON,base+st*.18+(.08 if row==0 and col==3 else 0)-(.05 if row==2 and col>3 else 0))
            if part=='mid' and side:
                col=int((x-9.8)/.47)                                            # gill cover: a dark slit, a lit curved plate in front
                if col==0: return metal(base-.2,.36+.25*(k<.6))
                if col==1: return P(IRON,base+(.1 if .2<t<.8 else -.04))
                return P(IRON,base+st*.3)
            if n[1]>0:                                                          # crown: a soft ridge that widens into the brow
                z=abs(p[2]-8); ridge=.13*(1-smooth(.1,.75,z))
                plate=-.1 if part=='mid' and x<10.3 else -.07 if part=='head' and x<12.65 else .05 if part=='head' and x>14 else 0
                return P(IRON,.2+ridge+plate+st*.16)
            if n[1]<0: return P(IRON,.9+st*.1)
            return P(IRON,.18+.3*(e['to'][1]-p[1]))
        tongue=max(0,1-G/(.8+2.2*n3(x*1.5,0,5,sc=1.0)))*(x<7.0)                 # runs down from the back fin
        near=(6.6-x)/5.0
        spine=.06*(1-smooth(0,.55,G)); st=max(-.34,min(.26,st))
        Y=int(G*2); row=Y//2; X=int(x*2)+(row%2)*2; a=X%4; low=Y%2
        d=(-.1 if a==0 else .07 if a==2 and not low else -.05 if low and a in(1,) else 0)
        tone=base+d+so*.08+spine*.7; r=near+tongue*.35+(.22 if a==0 or (low and a==1) else -.04)+so*.25+.06
        if n[1]<0: tone=.9+st*.1; r=min(r,.9)-.22
        if r>.5: tone+=.1*k
        return metal(tone,r)
    return paint


if __name__ == '__main__':
    texture(ironpaima()).save('common/src/main/resources/assets/orefishfarm/textures/item/fish/ironpaima.png')
