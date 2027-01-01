import numpy as np, math
from PIL import Image
SHADE={'up':1,'down':.5,'north':.8,'south':.8,'east':.6,'west':.6}
def quad(e,f):
    a,b=e['from'],e['to'];x0,y0,z0=a;x1,y1,z1=b
    # corners: TL,TR,BL as seen from outside (MC uv)
    q={'north':((x1,y1,z0),(x0,y1,z0),(x1,y0,z0)),'south':((x0,y1,z1),(x1,y1,z1),(x0,y0,z1)),
       'west':((x0,y1,z0),(x0,y1,z1),(x0,y0,z0)),'east':((x1,y1,z1),(x1,y1,z0),(x1,y0,z1)),
       'up':((x0,y1,z0),(x1,y1,z0),(x0,y1,z1)),'down':((x0,y0,z1),(x1,y0,z1),(x0,y0,z0))}[f]
    uv=e['faces'][f].get('uv') or {'north':(16-x1,16-y1,16-x0,16-y0),'south':(x0,16-y1,x1,16-y0),'west':(z0,16-y1,z1,16-y0),
       'east':(16-z1,16-y1,16-z0,16-y0),'up':(x0,z0,x1,z1),'down':(x0,16-z1,x1,16-z0)}[f]
    q=[np.array(p,float) for p in q]
    r=e.get('rotation')
    if r:
        o=np.array(r['origin'],float);t=math.radians(r['angle']);c,s=math.cos(t),math.sin(t)
        M={'x':[[1,0,0],[0,c,-s],[0,s,c]],'y':[[c,0,s],[0,1,0],[-s,0,c]],'z':[[c,-s,0],[s,c,0],[0,0,1]]}[r['axis']]
        q=[o+np.array(M)@(p-o) for p in q]
    return q,uv
def render(solid,trans,size=420,yaw=35,pitch=24,bg=(150,170,200),dist=44,fov=34,center=(8,7.5,8)):
    """solid/trans: (elements, tex dict name->np RGBA float)"""
    W=size;y,p=math.radians(yaw),math.radians(pitch);C=np.array(center,float)
    d=np.array([math.sin(y)*math.cos(p),-math.sin(p),-math.cos(y)*math.cos(p)]);eye=C-d*dist
    rt=np.cross(d,[0,1,0]);rt/=np.linalg.norm(rt);up=np.cross(rt,d)
    k=math.tan(math.radians(fov/2));g=(np.arange(W)+.5)/W*2-1;X,Y=np.meshgrid(g,-g)
    D=d+X[...,None]*k*rt+Y[...,None]*k*up
    img=np.zeros((W,W,3))+bg;zb=np.full((W,W),1e9)
    def hits(els,tex):
        for e in els:
            for f,fc in e['faces'].items():
                (A,B,Cc),uv=quad(e,f);U=B-A;V=Cc-A;n=np.cross(V,U);nn=np.linalg.norm(n)
                if nn<1e-9: continue
                n/=nn
                if n@(eye-A)<=0: continue
                dn=D@n;t=((A-eye)@n)/np.where(abs(dn)<1e-9,1e-9,dn);P=eye+D*t[...,None]-A
                u=P@U/(U@U);v=P@V/(V@V);m=(u>=0)&(u<1)&(v>=0)&(v<1)&(t>0)
                T=tex[fc['texture'].lstrip('#')];h=T.shape[0]
                tx=np.clip((uv[0]+(uv[2]-uv[0])*u)*T.shape[1]/16,0,T.shape[1]-1e-3);ty=np.clip((uv[1]+(uv[3]-uv[1])*v)*T.shape[1]/16,0,T.shape[1]-1e-3)
                tx=np.where(m,tx,0).astype(int);ty=np.where(m,ty,0).astype(int);c=T[ty,tx]
                sh=1 if e.get('shade') is False else SHADE[f]
                yield m,t,c,sh
    for m,t,c,sh in hits(*solid):
        m=m&(c[...,3]>128)&(t<zb);img[m]=c[m][:,:3]*sh;zb[m]=t[m]
    L=sorted(hits(*trans),key=lambda h:-np.mean(h[1][h[0]]) if h[0].any() else 0)
    for m,t,c,sh in L:
        m=m&(t<zb);a=c[...,3:]/255;img[m]=(img*(1-a)+c[...,:3]*sh*a)[m]
    return Image.fromarray(np.clip(img,0,255).astype('uint8'))
def tex(p,frame=True):
    a=np.array(Image.open(p).convert('RGBA'),float);return a[:a.shape[1]]
