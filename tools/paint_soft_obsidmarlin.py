#!/usr/bin/env python3
"""The Obsidmarlin (1.11.0): a sleek marlin, striped, with a few chips of glass. Writes its shape and its texture.
Run from the repository root.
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

OBS=hexes('#0f0b18','#171124','#211933','#2f2446','#41335e','#584779','#745f9a')
GL=hexes('#41335e','#574880','#7565a3','#a394c8')
PALE=hexes('#6f698a','#8e88a4','#aca6bd','#c6c1d2','#dcd8e4','#efedf3')
n1,n2,n3,n4=[noise(k) for k in(231,247,259,263)]
def skin(dark,tone,r):
    """r: 1 = obsidian, 0 = belly; a smoky violet where they meet"""
    r=round(smooth(.2,.8,r)*5)/5; a=P(OBS,dark); b=P(PALE,tone); return mix(mix(b,(92,76,126),min(1,r*1.6)*.55) if r<.65 else b,a,r)
def chip(x,G):
    """a chip of knapped glass: slanted cells, each with a lit front edge"""
    u=(x*1.0+G*.75); v=(x*.55-G*1.05); a,b=math.floor(u/1.45),math.floor(v/1.15); fu,fv=u/1.45-a,v/1.15-b
    return n3(a*1.7,b*2.3,7,sc=1.0)-.5,fu,fv


def obsidmarlin():
    f=Fish('obsidmarlin',7.6,1.8)
    f.box('bill',13.9,16.8,7.25,7.6,.18,'front'); f.box('bill_base',12.4,13.9,7.0,7.8,.45,'front')
    f.box('head',10.6,12.4,6.3,8.4,.9,'front'); f.box('body_front',7.6,10.6,5.8,8.9,1.15,'front'); f.box('hump',8.2,10.6,8.9,9.3,.65,'front',skip=('down',))
    f.box('body_mid',5.0,7.6,6.1,8.5,.95,'body'); f.box('body_rear',3.1,5.0,6.5,8.1,.65,'body'); f.box('stalk',1.6,3.1,6.9,7.7,.35,'body')
    f.fin('sail',7.6,10.9,8.6,12.4,'front'); f.fin('sail_b',3.4,7.6,7.8,10.2,'body')
    f.fin('anal',4.4,6.6,4.6,6.4,'body'); f.fin('tail',-1.2,1.9,3.5,11.1,'tail'); f.wings('pectoral',7.9,10.1,6.3,1.1,4.2,'front',-22.5)
    top0=12.4; xf=10.9
    def cut(part,x,y,z):
        if part=='sail':                                # tall and hooked in front, then falling away fast
            back=xf-x; lead=max(0,(y-8.9))*.42
            return back>=lead-.25 and y<=max(9.55,top0+.1-max(0,back-1.5)*2.3)
        if part=='sail_b': return y<=9.35-(7.6-x)*.26 and not(x<4.3 and y>8.75)
        if part=='anal': return y>=6.4-max(0,min(1.8,(x-4.3)*.95)) and x<=6.7-(6.0-y)*.35
        if part=='tail':                                # a thin crescent, swept back
            d=abs(y-7.3)/3.8; lead=1.9-2.6*d**1.25; w=1.35*(1-d)**.75+.35; return lead-w<=x<=lead+.05
        if part=='pectoral':
            o=(z-1.1)/3.2; lead=10.1-1.5*o**1.4; return lead-(1.9*(1-o)**.9+.35)<=x<=lead+.05
        return True
    def paint(o):
        x,y,G,part=o['x'],o['y'],o['G'],o['part']; h=o['h']; fs=stroke(x,y*1.1,-1.0,1.3,.5,n1)
        if part in('sail','sail_b'):
            up=(y-8.8)/3.4; return P(OBS,.3+.42*up+(.15 if int(x*2)%2 else -.06)+fs*.25)
        if part=='tail': return P(OBS,.26+.22*(1-smooth(.4,2.8,abs(y-7.3)))+fs*.35+(.2 if x<.2 else 0))
        if part=='pectoral': o_=(o['z']-1.1)/3.2; return P(OBS,.52-.26*o_+fs*.25+(.1 if int(o['z']*2)%2 else 0))
        if part=='anal': return P(OBS,.34+fs*.3)
        if part=='bill': return P(OBS,(.56 if o['top'] else .32 if not o['low'] else .2)+.2*(x-13.9)/2.9)
        st=max(-.36,min(.34,stroke(x,G,-.55,1.5,.45,n1)))
        if part=='bill_base':
            if o['low']: return P(PALE,.55)
            if o['top']: return P(OBS,.42+.14*(o['z']<.3))
            return P(OBS,.36) if o['row']==0 else P(OBS,.06)                                    # lower edge dark: the mouth starts here
        if part=='hump': return P(OBS,(.44 if o['top'] else .3)+st*.5+.1*(o['top'] and o['z']<.4))
        if part=='stalk': return skin(.3+fs*.3+(.15 if o['top'] and o['z']<.3 else 0),.4,1.2-.7*(h>.6)*(x>2.3))
        if o['low']: return P(PALE,.86+st*.15)
        top=8.4
        if part=='head':
            if o['side'] and abs(x-11.65)<.26 and abs(y-7.65)<.27: return (214,202,240)
            if o['top']: return P(OBS,.38+.16*(o['z']<.5)+st*.3-(.1 if x<11.1 else 0))
            if o['front']: return P(OBS,.3) if y>7.0 else P(PALE,.6)
            m=6.95
            if x>11.3 and abs(y-m)<.27: return P(OBS,.08)                                       # the mouth runs on from the bill
            if x<11.1: return skin(.24+st*.2,.4,1.1-h*1.0)                                      # gill cover edge
            return skin(.36+st*.3,.45+.45*h,1.3-h*1.45+st*.25)
        # body: the border between black and pale falls gently toward the tail
        yy=8.9-.2*max(0,7.6-x); H=3.1-.42*max(0,7.6-x); k=0 if o['top'] else max(0,min(1,(yy-y)/max(.8,H)))
        ridge=.13*(o['top'] and o['z']<.5); dark=.3+ridge+.1*k; line=.5+.09*math.sin(x*1.15+.8); r=.5+(line-k)*2.3+(.4 if o['top'] else 0)
        if o['n'][0]: return skin(.24,.5,1.05-h*1.1)
        b=smooth(.25,.9,math.cos((x-G*.35)*2.9)); c,fu,fv=chip(x,G)
        if r+b*.3>.8 and c>.24 and fv<.4 and fu<.7: return P(GL,.1+.9*(c-.2)+.2*(fu<.35))        # a few chips of glass
        return skin(dark+st*.4+b*.2,.34+.64*k+st*.2,r+b*.6*(1-smooth(.55,.95,k))-.12+st*.35)
    return soft(f,paint,cut)


if __name__ == '__main__':
    f = obsidmarlin()
    Image.fromarray(f.img).save('common/src/main/resources/assets/orefishfarm/textures/item/fish/obsidmarlin.png')
    with open('common/src/main/fishmodels/fish_category/obsidmarlin.json', 'w') as out: json.dump(f.model(), out, indent=1)
