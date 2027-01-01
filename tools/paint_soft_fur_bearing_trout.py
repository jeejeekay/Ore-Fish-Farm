#!/usr/bin/env python3
"""The Fur-Bearing Trout (1.11.0): a rainbow trout under long shaggy fur; sheared, the trout shows.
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

TR=hexes('#2b3722','#40502f','#5b6d40','#7b8b55','#a0a878','#c6c8a2','#e6e4cd','#f6f3e6')
PK=hexes('#a8485a','#cc6f7c','#e59ba2')
WL=hexes('#857d73','#a39b90','#c0b9ad','#d9d4c9','#ece8df','#fbf9f4')
n1,n2,n3,n4=[noise(k) for k in(1011,1023,1037,1041)]
COAT=('coat_f','coat_b','puff','fringe_f','fringe_b','ruff')


LOOK = 'B'      # the look Jake picked; the other letters are the takes he passed on


def fur_bearing_trout(kind=LOOK,show='wool'):
    f=Fish('fur_bearing_trout',8.0,4.2)
    f.box('head',11.8,13.9,6.7,9.4,.85,'front'); f.box('snout',13.9,14.7,6.9,8.5,.6,'front',skip=('west',))
    f.box('body_f',8.0,11.8,6.3,9.9,1.0,'front'); f.box('body_b',4.2,8.0,6.8,9.5,.85,'front'); f.box('stalk',2.4,4.2,7.4,8.8,.5,'tail'); f.fin('tail_fin',-.7,2.7,5.3,10.9,'tail')
    if show!='wool': f.fin('dorsal_fin',6.6,9.2,9.4,11.5,'front'); f.fin('belly_fin',6.6,8.4,5.2,7.0,'front')
    if show!='bare':
        f.box('coat_f',7.8,12.2,5.8,10.5,1.7,'front'); f.box('coat_b',4.1,7.8,6.2,10.0,1.4,'front'); f.box('puff',7.9,11.5,10.5,11.2,1.15,'front',skip=('down',))
        f.sides('fringe_f',7.8,12.2,4.7,5.8,1.68,'front'); f.sides('fringe_b',4.1,7.8,5.1,6.2,1.38,'front')
    if show!='bare': f.sides('pectoral',9.6,11.3,6.4,7.4,1.72,'front',flare=22.5)
    if show!='wool': f.sides('pectoral_bare',9.6,11.3,6.4,7.4,1.0,'front',flare=22.5)
    def cut(part,x,y,z):
        if part=='tail_fin': d=abs(y-8.1)/2.8; lead=2.7-1.9*d; return lead-(1.3*(1-d)+.9)<=x<=lead+.1
        if part=='dorsal_fin': b=9.2-x; u=(y-9.7)/1.8; return u<=0 or u*.9-.1<=b<=1.3+1.2*(1-u)**1.4
        if part=='belly_fin': b=8.4-x; u=(6.6-y)/1.4; return u<=0 or u*.6-.1<=b<=1.8-u*.6
        if part.startswith('pectoral'): return not(x<10.1 and y>6.9)
        if part.startswith('fringe'): top=5.8 if part=='fringe_f' else 6.2; i=int((x+20)*2); return top-y<=[1.1,.5,1.1,.5,.0,.5][i%6] if kind!='B' else top-y<=[1.1,1.1,.5,1.1,.5,.5,1.1][i%7]
        return True
    def paint(o):
        x,y,G,part=o['x'],o['y'],o['G'],o['part']; fs=stroke(x,y,-.9,1.2,.5,n1); top,low=o['top'],o['low']
        st=max(-.36,min(.34,stroke(x,G,-.4,1.8,.5,n1))); m=n2(x*.7,G,2,sc=1.25)-.5; c=n3(math.floor(x*2)*3.1,math.floor(G*2)*2.7,1,sc=1.0)
        if part in('coat_f','coat_b','puff') or part.startswith('fringe'):
            h=0 if top else 1 if low else max(0,min(1,(10.5-y)/4.9)); w=x if not(o['n'][0]) else o['z']
            if part.startswith('fringe'): h=1
            if kind=='A':                               # curls: round locks, each lit on top and dark at its foot
                j=math.floor(G/1.5); u=((w+(1.0 if j%2 else 0))%2.0)/2.0; v=(G/1.5)%1; r=math.hypot(u-.5,(v-.5)*.9); an=math.atan2(v-.5,u-.5)
                t=.92-.14*h-.42*smooth(.36,.52,r)-.22*(r<.17)+.1*(v<.4)+m*.12+.07*math.cos(an*1.0+2)
            elif kind=='B':                             # long shaggy fur, hanging in leaning strands
                q=w+.30*(y if not top else o['z'])+.4*(n2(x*.5,y*.4,7,sc=1.0)-.5); s=n1(q*2.3,y*.28,4,sc=1.0)-.5; t=.72-.14*h+s*1.15+(.1 if top else 0)
            else:                                       # winter coat: the trout's own colours grown into the wool
                t=.78-.2*h+st*.6+m*.25; bare=stroke(x,G,-1.2,1.3,.45,n4)
                if o['side'] and abs(y-8.1+st*.9)<.55 and not part.startswith('fringe'): return mix(P(WL,t),P(PK,.7+st),.62)
                if (top or y>8.8) and c<.24: return mix(P(TR,.1),P(WL,.2),.35)
                if top or y>8.9: return mix(P(WL,t-.1),P(TR,.55+st*.5),.42)
            return P(WL,t)
        if part in('tail_fin','dorsal_fin','belly_fin','pectoral','pectoral_bare'):
            if not part.startswith('pectoral') and c<.24: return P(TR,.05)
            return P(TR,.42+fs*.45+(.08 if int(x*2)%2 else -.03))
        yt=dict(head=9.4,snout=9.0,body_f=9.9,body_b=9.7,stalk=9.4)[part]; h=0 if top else 1 if low else max(0,min(1,(yt-y)/3.2))
        if part=='head' and o['side']:
            if abs(x-13.27)<.2 and abs(y-8.63)<.25: return (14,14,12)
            if x<12.3 and .25<h<.85: return mix(P(TR,.3),P(PK,.2),.5)
        if o['n'][0]<0: return P(TR,.25)
        if low: return P(TR,.95)
        t=.24+.72*h+st*.45
        if o['side'] and 7.8<y<8.45 and part!='snout': return P(PK,.5+st*.8)
        if (top or h<.42) and c<.25 and part not in('head','snout'): return P(TR,.03)
        return P(TR,t)
    return soft(f,paint,cut)


if __name__ == '__main__':
    f = fur_bearing_trout(show='both')
    Image.fromarray(f.img).save('common/src/main/resources/assets/orefishfarm/textures/item/fish/fur_bearing_trout.png')
    path = 'common/src/main/fishmodels/fish/fur_bearing_trout.json'
    with open(path) as old: credit = json.load(old)['credit']
    m = f.model(); els = m['elements']; m['credit'] = credit
    wool = [e for e in els if e['name'].startswith(COAT) or e['name'] in ('pectoral_n', 'pectoral_s')]
    bare = [e for e in els if e['name'] in ('dorsal_fin', 'belly_fin') or e['name'].startswith('pectoral_bare')]
    tail = [e for e in els if e['name'] in ('stalk', 'tail_fin')]
    fish = [e for e in els if not any(e is q for q in wool + bare + tail)]      # head and body are in both
    parts = (('body', [8, 8, 8], fish + wool), ('sheared', [8, 8, 8], fish + bare), ('tail', [4.2, 8, 8], tail))
    m['elements'] = []; m['groups'] = []
    for name, origin, mine in parts:
        m['groups'].append({'name': name, 'origin': origin, 'color': 0, 'children': list(range(len(m['elements']), len(m['elements']) + len(mine)))})
        m['elements'] += mine
    with open(path, 'w') as out: json.dump(m, out, indent=1)
