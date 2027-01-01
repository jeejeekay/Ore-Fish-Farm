#!/usr/bin/env python3
"""The Dorado (1.11.0): soft gold scales with teal in their rims, painted round the body in one piece. Writes its shape and its texture. Run from the repository root.
"""
import json
import math
import os
import sys
import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
from fishkit import Fish, Sharp, hexes, noise

OLD = os.path.join(os.path.dirname(__file__), 'old_art/1.10.3/')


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

GOLD=hexes('#98520a','#bd720d','#d99114','#edb022','#f9c935','#ffdb52','#ffe988','#fff5c2')
TEAL=hexes('#14605a','#1f8577','#32a78f','#4fc3a1','#86dab0','#c6ecb6')
n1,n2,n3,n4=[noise(k) for k in(131,147,159,163)]
SPOTS=((9.9,8.6),(8.3,7.7),(6.2,8.5),(10.3,6.9),(5.1,7.6),(12.2,10.2),(7.0,7.0),(8.8,9.5),(3.4,7.9),(11.6,7.4))
def gold(tone,r,lift=0):
    """teal glazed over the gold: where it is thin it turns olive green, so the two run into each other"""
    r=round(smooth(.25,.85,r)*5)/5; c=P(GOLD,tone); return mix(mix(c,(158,178,72),min(1,r*1.7)*.6) if r<.65 else c,P(TEAL,tone*.75+.12+lift),r)
def skin():
    def paint(o):
        x,y,G,part=o['x'],o['y'],o['G'],o['part']; h=o['h']
        fs=stroke(x,y*1.1,-.95,1.3,.5,n1)
        if part=='tail':
            d=abs(y-7.7); root=smooth(1.0,2.6,x)
            return gold(.36+.1*d/4+fs*.35+(.12 if x<.2 else 0),.75*root+fs*.4)
        if part in('crest','crest_f'):
            base=np.interp(x,[3,4.4,7.4,11,12.6],[8.2,9.1,10.0,10.4,10.5]); up=(y-base)/2.5; ray=(.09 if int(x*2.3)%2 else -.05)
            return gold(.42+.36*up+ray+fs*.2,1.0-.95*smooth(.25,.95,up)+fs*.35,.12)
        if part=='anal': return P(GOLD,.4+.3*o['t']+fs*.4)
        if part.startswith('pectoral'): return P(GOLD,.2+.5*(1-o['s'])*.5+.25*o['t']+(.1 if int(x*2.2)%2 else -.04))
        st=max(-.34,min(.3,stroke(x,G,-.62,1.6,.5,n1))); so=n2(x*.8,G,1,sc=1.4)-.5
        head=part in('head','chin','brow')
        if o['low']: return P(GOLD,.9+st*.15)
        if part=='brow':                                                        # the mahi's high forehead, lit from above
            return gold((.56 if o['top'] else .4)+st*.35+.1*(o['top'] and o['z']<.5),(.62 if o['top'] else .5)-(x-10.6)*.3+st*.3-(.3 if o['front'] else 0))
        if part=='chin':
            if o['top']: return P(GOLD,.16 if x<14.0 else .42)
            if o['row']==1: return P(GOLD,.5+st*.2+(.14 if o['front'] or x>13.8 else 0))
            return P(GOLD,.84+st*.15)
        if part=='head':
            if o['side'] and abs(x-13.2)<.26 and abs(y-8.72)<.26: return (24,18,12)
            tone=.3+.54*h+st*.34
            if o['top']: return gold(.5+st*.3,.62-(x-11)*.3+st*.3) if part=='head' else gold(.44+.3*h+st*.3,.1)
            if o['front']: return gold(tone+(.13 if o['z']<.5 else -.03),.3-h*1.5+st*.4)           # a worn stripe down the forehead
            if x<11.5: tone-=.1                                                     # behind the gill cover
            elif x<12.1 and h>.3: tone+=.09
            return gold(tone,.66-h*1.9-(x-11)*.13+st*.7)
        # flanks: one set of heights for body, rear and stalk, so the shades run on from one to the next
        H=max(0,min(1,(10.4-.22*max(0,7.4-x)-.35*max(0,4.4-x)-y)/(4.9-.35*max(0,7.4-x))))
        if o['top']: H=0
        ridge=.1*(o['top'] and o['z']<.5)
        run=max(0,1-(G+.3)/(.7+2.6*n3(x*1.25,0,5,sc=1.0)))                          # teal running down from the fin
        dot=o['side'] and any(abs(x-a)<.24 and abs(y-b)<.24 for a,b in SPOTS)
        Y=int((G+4)*2.2); row=Y//2; a=(int(x*2.2)+(row%2)*2)%4; low=Y%2
        d=-.11 if a==0 else .1 if a==2 and not low else -.05 if low and a==1 else 0
        tone=.32+.54*H+d*.9+so*.08+ridge; r=.3+run*.6-H*.6+(.24 if a==0 else -.02)+so*.3+(.35 if o['top'] else 0)
        if dot: return gold(tone,.72,.1)
        return gold(tone,r)
    return paint

FACE = 'none'      # A, B and C are faces waiting for Jake's pick


def dorado(kind=None):
    kind=kind or FACE
    f=Fish('dorado',7.4,2.4); old=json.load(open(OLD+'fishmodels/dorado.json')); im=Image.open(OLD+'fish/dorado.png').convert('RGBA')   # the fins' outlines come from the old picture
    E={e['name']:e for e in old['elements']}
    f.box('head',11.0,14.0,5.7,11.0,1.35,'front')
    if kind=='A': f.box('face',14.0,14.8,5.9,8.2,1.05,'front',skip=('west',))                                   # one low muzzle under a steep forehead
    if kind=='B': f.box('face',14.0,14.7,5.8,9.6,1.1,'front',skip=('west',)); f.box('muzzle',14.7,15.3,5.9,7.6,.8,'front',skip=('west',))      # the forehead steps down to the muzzle
    if kind=='C': f.box('face',14.0,15.1,6.2,7.9,.85,'front',skip=('west',))                                   # smaller and longer
    f.box('throat',11.0,13.4,5.2,5.7,1.05,'front',skip=('up',))
    f.box('brow',10.6,13.2,11.0,11.6,.95,'front',skip=('down',))
    f.box('body',7.4,11.0,5.2,10.4,1.3,'body'); f.box('rear',4.4,7.4,5.9,9.6,1.0,'body'); f.box('stalk',2.4,4.4,6.8,8.6,.55,'body')
    f.fin('tail',-.6,2.6,3.6,11.8,'tail'); f.fin('crest_f',7.4,12.6,10.2,13.0,'front'); f.fin('crest',3.0,7.4,8.4,12.4,'body'); f.fin('anal',3.4,8.0,4.2,6.2,'body')
    f.sides('pectoral',8.4,10.8,6.4,7.6,1.35,'front',flare=22.5)
    gr={i:g['name'] for g in old['groups'] for i in g['children']}
    for e in f.els:                                     # fins stay in the group they were in
        for i,o in enumerate(old['elements']):
            if o['name']==e['name']: e['group']=gr[i]
    def cut(part,x,y,z):
        e=E.get(part) or E[part+'_n']; u0,v0,u1,v1=[c*4 for c in e['faces']['south']['uv']]; a,b=e['from'],e['to']
        return im.getpixel((int(u0+(x-a[0])/(b[0]-a[0])*(u1-u0)-1e-6),int(v0+(b[1]-y)/(b[1]-a[1])*(v1-v0)-1e-6)))[3]>0
    base=skin()
    def paint(o):
        x,y,part=o['x'],o['y'],o['part']
        if part=='throat': return P(GOLD,.86 if not o['front'] else .7)
        if part in('head','face','muzzle'):
            st=max(-.34,min(.3,stroke(x,11-y,-.62,1.6,.5,n1))); h=(11-y)/5.5
            if o['low']: return P(GOLD,.88)
            if o['side'] and abs(x-13.25)<.26 and abs(y-8.72)<.26: return (24,18,12)
            if o['top']: return gold(.5+st*.3,.62-(x-11)*.3+st*.3) if part=='head' else gold(.44+.3*h+st*.3,.1)
            tone=.3+.54*h+st*.34
            if o['front']: return gold(tone+(.13 if o['z']<.5 else -.03),.3-h*1.5+st*.4)
            if x<11.5: tone-=.1
            elif x<12.1 and h>.3: tone+=.09
            return gold(tone,.66-h*1.9-(x-11)*.13+st*.7)
        return base(o)
    return soft(f,paint,cut)


if __name__ == '__main__':
    f = dorado()
    Image.fromarray(f.img).save('common/src/main/resources/assets/orefishfarm/textures/item/fish/dorado.png')
    with open('common/src/main/fishmodels/fish_category/dorado.json', 'w') as out: json.dump(f.model(), out, indent=1)
