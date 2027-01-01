#!/usr/bin/env python3
"""The Sea Brass (1.11.0): a sea bass with a brushed brass back and fins and a silvery zinc belly.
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

from fishkit import Fish
BR=hexes('#4a2c0c','#70480f','#986a18','#bd8a22','#d9a934','#ebc452','#f6dd83','#fdf0bd')
BZ=hexes('#2c1a0c','#452a12','#63401a','#855a24','#a97a35','#c99d55')
VG=hexes('#1f2c22','#2f4535','#45634a','#658564','#90a982')
ZN=hexes('#3a4542','#515f5a','#6c7b75','#889790','#a3b1aa','#c0ccc6','#d8e1dd','#f0f5f3')   # zinc: silver with a green cast
n1,n2,n3,n4=[noise(k) for k in(1311,1323,1337,1341)]
def at(o,ex,ey):
    """True on the one texel of a side that holds this point (one-pixel eyes)"""
    e=o['e']; w=(e['b'][0]-e['a'][0]); h=(e['b'][1]-e['a'][1]); tw=w/max(1,math.ceil(w*2-1e-6)); th=h/max(1,math.ceil(h*2-1e-6))
    return o['side'] and math.floor((ex-e['a'][0])/tw)==math.floor((o['x']-e['a'][0])/tw) and math.floor((ey-e['a'][1])/th)==math.floor((o['y']-e['a'][1])/th)


LOOK = 'A'      # the look Jake picked; the other letters are the takes he passed on


def sea_brass(kind=LOOK):
    f=Fish('sea_brass',7.5,3.0)
    f.box('head',10.5,12.5,5.7,9.3,1.35,'front'); f.box('face',12.5,13.8,6.6,8.6,1.1,'front',skip=('west',)); f.box('snout',13.8,14.5,6.6,7.9,.85,'front',skip=('west',)); f.box('jaw',12.5,14.3,5.95,6.6,.95,'front',skip=('west',))
    f.box('body',7.5,10.5,5.4,9.7,1.55,'front'); f.box('rear',4.9,7.5,5.9,9.2,1.2,'body'); f.box('stalk',3.0,4.9,6.7,8.5,.7,'body')
    f.fin('tail',-.5,3.2,5.1,10.1,'tail'); f.fin('spines',7.5,11.0,9.2,12.7,'front'); f.fin('dorsal',3.5,7.5,8.2,11.7,'body')
    f.fin('anal',3.7,7.0,4.0,6.5,'body'); f.sides('pectoral',7.4,10.2,5.8,7.8,1.56,'front',22.5); f.sides('pelvic',9.5,11.0,3.5,5.7,.7,'front')
    def cut(part,x,y,z):
        i=int(math.floor((x+20)*2))
        if part=='spines':                      # a saw of spines: short at the front, highest third, then falling away
            return y<=(10.4,12.1,11.2,12.7,11.3,12.2,10.9)[max(0,min(6,int((11.0-x)*2)))]
        if part=='dorsal':                      # the soft half: a rounded lobe that leans back
            b=7.5-x; u=(b-2.0)/2.05; top=9.6+1.95*math.sqrt(max(0,1-u*u)); low=8.6+max(0,b-2.5)*.55; return low-.5<=y<=top and (b<2.7 or y>=low)
        if part=='anal':
            b=7.0-x; u=(6.2-y)/2.2; return y>=5.9 and b<2.3 or (.35+u*.75)<=b<=2.4+.95*math.sin(min(1,max(0,u))*3.0)
        if part=='tail':
            d=y-7.6; w=.8+max(0,3.2-x)*.95       # a full fan with a rounded end; its top corner runs out into a point
            return abs(d)<=min(w,2.5) and x>=.15+.13*d*d or (d>1.9 and x<1.2)
        if part=='pectoral': u=(10.2-x)/2.8; v=(y-6.8)/1.02; return ((u-.58)/.46)**2+v*v<=1 or (u<.4 and abs(v)<.45)
        if part=='pelvic': u=(5.7-y)/2.2; c=10.55-.5*u; return abs(x-c)<=(.35+.5*u if u<.55 else .62-.9*(u-.55))
        return True
    FIN=('spines','dorsal','anal','tail','pectoral','pelvic')
    def paint(o):
        x,y,z,G,part=o['x'],o['y'],o['z'],o['G'],o['part']; top,low=o['top'],o['low']; i,j=int(math.floor((x+20)*2)),int(math.floor((y+20)*2))
        st=stroke(x,G,-.5,1.6,.6,n1); m=n2(x*.6,G*.8,2,sc=1.3)-.5
        D,L=BR,ZN; F=ZN if kind=='C' and part!='tail' and part not in('spines','dorsal') else BR; lift={'A':.16,'B':.0,'C':.12}[kind]
        if part in FIN:
            ray=.07 if (i if part in('spines','anal','dorsal') else j)%2 else -.06
            base=dict(A=.5,B=.36,C=.48)[kind]+(0 if part not in('pectoral','pelvic') else .1)
            c=P(F,base+ray+st*.35)
            if part in('spines','dorsal') and (i+2*j)%4==0 and n4(x,y,3)>.34: return mix(c,P(ZN,.85),.85)     # zinc spots through the back fin
            if part=='tail' and x<.7: return P(F,base-.16+st*.2)
            if part=='spines' and y>11.1: return P(F,base+.3)
            return c
        if part=='face' and at(o,13.1,7.9): return (14,10,7)
        h=0 if top else 1 if low else max(0,min(1,(9.7-y)/4.2))
        if part=='jaw': return P(L,(.56 if not low else .7)+st*.3)
        if part=='snout': return P(D ,(.55 if top else .55+lift if y>7.3 else .7)+st*.25)
        if part in('head','face'):                       # smooth head: dark crown, pale cheek, no scales
            c=mix(P(D,.35+lift+st*.3+.25*h),P(L,.46+.30*h+st*.4),smooth(.36,.78,h+m*.4) )
            if part=='head' and o['side'] and x<11.05 and y<8.9: c=mix(c,P(L,.9),.55) if x>10.95-.0 or x<10.99 else c   # pale edge of the gill cover
            return c
        back=smooth(.36,.82,h+m*.45)                      # dark back into bright belly
        c=mix(P(D,.32+lift+.3*h+st*.4),P(L,.40+.36*h+st*.5),back )
        r=j if o['side'] else int(math.floor(z*2)); k=n3(i*1.37,r*1.61,7,sc=.9); near=n4(x*.5,(y if o['side'] else z)*.5,9,sc=1.6)
        # scales: rows a half step apart, but only some of them catch the light, more in some places than others
        if (i+r)%2==0 and not low and k*.6+near*.6>(.52 if o['side'] else .72): c=mix(c,P(L if h>.66 else BR,min(.98,(.5+.36*h if h>.66 else .62+lift)+(k-.5)*.3)),(.62 if kind!='B' else .5)*(.65+.35*k))
        elif (i+r)%2 and k>.72 and not low: c=mix(c,P(D,.42),.2)
        return c
    return soft(f,paint,cut)


if __name__ == '__main__':
    f = sea_brass()
    Image.fromarray(f.img).save('common/src/main/resources/assets/orefishfarm/textures/item/fish/sea_brass.png')
    with open('common/src/main/fishmodels/fish_category/sea_brass.json', 'w') as out: json.dump(f.model(), out, indent=1)
