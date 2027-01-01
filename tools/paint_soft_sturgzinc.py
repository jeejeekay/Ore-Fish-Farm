#!/usr/bin/env python3
"""The Sturgzinc (1.11.0): brushed zinc with a row of plates along each side and bright diamond plates on its back.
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

ZI=hexes('#232b33','#37434e','#4d5c69','#677886','#8496a3','#a3b3be','#c3d0d8','#e3ecf0')
WP=hexes('#6f8c9c','#93adb9','#b6cbd2','#d8e5e6','#f2f8f5')
n1,n2,n3,n4=[noise(k) for k in(711,723,737,741)]


LOOK = 'B'      # the look Jake picked; the other letters are the takes he passed on


def sturgzinc(kind=LOOK):
    f=Fish('sturgzinc',8.0,2.6)
    f.box('head',11.6,13.9,6.4,8.7,.95,'front'); f.box('snout',13.9,15.5,6.9,8.0,.6,'front',skip=('west',)); f.box('tip',15.5,16.4,7.3,8.0,.32,'front',skip=('west',))
    f.box('body_front',8.0,11.6,6.1,9.0,1.1,'front'); f.box('body_rear',4.8,8.0,6.4,8.7,.9,'body'); f.box('stalk',2.6,4.8,6.8,8.2,.55,'body')
    for i,(x,y,g,r) in enumerate(((5.6,8.8,'body',.4),(7.0,8.9,'body',.45),(8.6,9.2,'front',.5),(10.0,9.2,'front',.5),(11.3,9.1,'front',.4))):      # its row of diamond plates
        f.box(f'scute{i}',x-r,x+r,y-r,y+r,.3,g); f.els[-1]['rot']=dict(angle=45,axis='z',origin=[x,y,8])
    f.fin('dorsal',2.9,4.9,8.0,10.1,'body'); f.fin('anal',3.0,4.7,5.3,7.0,'body'); f.fin('pelvic',5.4,6.8,5.2,6.6,'body')
    f.fin('tail',-1.4,2.9,5.2,11.2,'tail'); f.wings('pectoral',8.9,11.4,6.3,1.1,3.3,'front',-22.5); f.fin('barbels',14.0,15.0,6.1,6.9,'front')
    def cut(part,x,y,z):
        if part=='dorsal': b=4.9-x; u=(y-8.1)/2.0; return u<=0 or u*.9-.1<=b<=.9+1.1*(1-u)**1.3
        if part=='anal': b=4.7-x; u=(6.9-y)/1.6; return u<=0 or u*.7-.1<=b<=1.6-u*.5
        if part=='pelvic': b=6.8-x; u=(6.5-y)/1.3; return u<=0 or u*.5-.1<=b<=1.35-u*.4
        if part=='tail':
            if y>=7.5: u=(y-7.5)/3.7; lead=2.9-3.3*u; return lead-(1.2*(1-u)+.55)<=x<=lead+.1
            u=(7.5-y)/2.3; lead=2.9-1.5*u; return lead-(1.1*(1-u)+.4)<=x<=lead+.1
        if part=='pectoral': o=(z-1.1)/2.2; lead=11.45-1.3*o**1.3; return lead-(1.6*(1-o)+.6)<=x<=lead+.05
        if part=='barbels': return int((x-14)*2)%2==0
        return True
    def spangle(x,G):                                   # zinc's frost: big flat crystals, each at its own brightness, feathered inside
        pts=[((i+.5+.8*(n3(i*3.1,j*5.3,1,sc=1.0)-.5))*1.9,(j+.5+.8*(n4(i*4.7,j*2.9,1,sc=1.0)-.5))*1.5,i,j) for i in range(int(x//1.9)-1,int(x//1.9)+3) for j in range(int(G//1.5)-1,int(G//1.5)+3)]
        d=sorted((math.hypot(x-a,(G-b)*1.1),a,b,i,j) for a,b,i,j in pts); q=d[0]; an=n1(q[3]*2.3,q[4]*3.1,3,sc=1.0)*6.3
        return n3(q[3]*5.1,q[4]*4.3,4,sc=1.0)-.5,d[1][0]-d[0][0],math.sin(((x-q[1])*math.cos(an)+(G-q[2])*math.sin(an))*5)
    def paint(o):
        x,y,G,part=o['x'],o['y'],o['G'],o['part']; fs=stroke(x,y,-.9,1.2,.5,n1); top,low=o['top'],o['low']
        st=max(-.36,min(.34,stroke(x,G,-.35,1.8,.5,n1))); m=n2(x*.7,G,2,sc=1.25)-.5
        if part.startswith('scute'): return P(ZI,1.0 if o['top'] else .9 if o['side'] else .8)
        if part in('dorsal','anal','pelvic','pectoral','tail'):
            r=(y-8.1)/2 if part=='dorsal' else abs(y-7.5)/3.7 if part=='tail' else (o['z']-1.1)/2.2 if part=='pectoral' else .4
            return P(ZI,.54-.24*max(0,r)+fs*.4+(.09 if int(x*2)%2 else -.03))
        if part=='barbels': return P(ZI,.7)
        yt=dict(head=8.9,snout=8.5,tip=8.3,body_front=9.0,body_rear=8.9,stalk=8.6)[part]; h=0 if top else 1 if low else max(0,min(1,(yt-y)/2.8))
        if part=='head':
            if o['side'] and abs(x-13.21)<.2 and abs(y-8.01)<.2: return (13,14,17)
            if o['side'] and x<12.15 and .2<h<.85: return P(ZI,.2+.25*h)
            if o['side'] and x>13.4 and y<6.8: return P(ZI,.32)                                # the small mouth sits low, behind the whiskers
        if part=='snout' and low: return P(ZI,.8)
        if o['n'][0]<0: return P(ZI,.2)
        if low: return P(ZI,.93+st*.15)
        belly=smooth(.6,.95,h+st*.25); snout=part in('snout','tip')
        row=((.33<h<.50 if part=='body_front' else .36<h<.55) and o['side'] and part.startswith('body'))                            # the sturgeon's row of side plates
        px=(x+.12)%1.36; plate=row and px>.45
        if kind=='A':
            b,e,ft=spangle(x,G if not top else -o['z']); t=.60+b*.62+ft*.05-(.09 if e<.2 else 0)
            return P(ZI,t*(1-belly)+(.84+st*.2)*belly)
        t=.46+.32*h+st*.55+m*.25+(.08 if snout else 0)+(.1 if top and o['z']<.4 else 0)
        if kind=='B':
            if plate: return P(ZI,.90 if px>.9 else .74)
            if row: return P(ZI,.38)
            if o['side'] and part.startswith('body') and .60<h<.72: return P(ZI,t-.1)
            return P(ZI,t*(1-belly)+(.86+st*.2)*belly)
        c=n3(x*.8,G*.9+ (2 if top else 0),4,sc=1.15)+st*.35; w=smooth(.5,.66,c)                    # weathered: chalky pale bloom over dark metal
        t=.36+.26*h+st*.5+(.1 if snout else 0)+(-.08 if .42<c<.5 else 0)
        col=mix(P(ZI,t),P(WP,.45+st*.9+.3*(c-.55)+.2*h),round(w*3)/3)
        return mix(col,P(WP,.72+st*.3),belly*.8)
    return soft(f,paint,cut)


if __name__ == '__main__':
    f = sturgzinc()
    Image.fromarray(f.img).save('common/src/main/resources/assets/orefishfarm/textures/item/fish/sturgzinc.png')
    with open('common/src/main/fishmodels/fish_category/sturgzinc.json', 'w') as out: json.dump(f.model(), out, indent=1)
