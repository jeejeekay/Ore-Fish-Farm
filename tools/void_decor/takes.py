import numpy as np, random, math
from PIL import Image
from ren import *
F=3.0
V='/tmp/van/'
def box(x,y,z,w,h,d,t,uv=None,rot=None,down=True,cap=None):
    fs={}
    for f in ('north','south','east','west','up','down'):
        if f=='down' and not down: continue
        fc={'texture':'#'+(cap if cap and f=='up' else t)}
        if uv: fc['uv']=list(uv)
        fs[f]=fc
    e={'from':[x,y,z],'to':[x+w,y+h,z+d],'faces':fs}
    if rot: e['rotation']=rot
    return e
def cross(x,z,w,h,t,uv,y=F):
    o=[]
    for a in (45,-45):
        o.append({'from':[x-w/2,y,z],'to':[x+w/2,y+h,z],'shade':False,'rotation':{'origin':[x,y,z],'axis':'y','angle':a},
          'faces':{f:{'texture':'#'+t,'uv':list(uv)} for f in('north','south')}})
    return o
# ---------- A chorus
def flower(x,y,z,s=3):  # centre x,z ; bloom with a dark calyx
    return [box(x-s/2+.5,y,z-s/2+.5,s-1,.8,s-1,'stem',(2,2,2+2*(s-1),4)),box(x-s/2,y+.7,z-s/2,s,s-.4,s,'flower',(4.5,3,11.5,10))]
def stem(x,z,y0,y1,w=1.4): return [box(x-w/2,y0,z-w/2,w,y1-y0,w,'stem',(1,0,1+w*2,min(16,(y1-y0)*2)),down=False)]
def arm(x,z,y,dx,dz,L,up,w=1.2,s=2.6):
    a=[x+dx*.7,z+dz*.7];b=[x+dx*L,z+dz*L]
    lo=[min(a[0],b[0])-(0 if dx else w/2),min(a[1],b[1])-(0 if dz else w/2)];hi=[max(a[0],b[0])+(0 if dx else w/2),max(a[1],b[1])+(0 if dz else w/2)]
    cx,cz=b
    return [box(lo[0],y,lo[1],hi[0]-lo[0],w,hi[1]-lo[1],'stem',(3,8,3+L*2,8+w*2)),box(cx-w/2,y,cz-w/2,w,up+w,w,'stem',(8,1,8+w*2,1+(up+w)*2))]+flower(cx,y+up+w,cz,s)
def rock(x,z,w,h,d,t='es'): return [box(x,F-.01,z,w,h,d,t,down=False)]
def rocks(x,z,t='es',s=1): return rock(x,z,2.6*s,1.8*s,2.3*s,t)+rock(x+1.5*s,z+1.4*s,1.9*s,1.0*s,1.8*s,t)
A={'small':rocks(2,10.8)+stem(12.3,3.8,F,7.2,1.2)+arm(12.3,3.8,4.4,-1,0,2.4,1,1,2)+arm(12.3,3.8,5.6,0,1,2,.6,1,1.8)+flower(12.3,7.2,3.8,2.4),
 'medium':rocks(10.8,2)+stem(4,11.8,F,10,1.3)+arm(4,11.8,4.8,1,0,2.7,1.4,1,2.1)+arm(4,11.8,6.6,0,-1,2.6,1.6,1,2.1)+arm(4,11.8,8.2,-1,0,2,.5,1,1.8)+flower(4,10,11.8,2.5)+stem(12.4,12.4,F,4.6,1.1)+arm(12.4,12.4,3.6,0,-1,1.9,.2,1,1.7)+flower(12.4,4.6,12.4,2),
 'large':rocks(10.6,10.8,s=1.15)+stem(3.8,4,F,11.6,1.4)+arm(3.8,4,4.6,0,1,2.8,1.6,1,2.1)+arm(3.8,4,6.6,1,0,2.8,1.8,1,2.1)+arm(3.8,4,8.6,-1,0,2,.8,1,1.9)+arm(3.8,4,9.4,0,-1,2.1,.6,1,1.9)+flower(3.8,11.6,4,2.6)+stem(12.2,3.6,F,7,1.2)+arm(12.2,3.6,4.4,0,1,2.5,1.2,1,2)+arm(12.2,3.6,5.6,-1,0,2.2,.4,1,1.8)+flower(12.2,7,3.6,2.3)+stem(3.6,12.6,F,4.4,1.1)+flower(3.6,4.4,12.6,2)}
# ---------- B drifting isles + obsidian spires
def isle(x,y,z,s=1,top=None):
    o=[box(x-2*s,y,z-1.8*s,4*s,1.2*s,3.6*s,'es'),box(x-1.3*s,y-1*s,z-1.3*s,2.6*s,1.01*s,2.5*s,'es'),box(x-.6*s,y-2*s,z-.5*s,1.2*s,1.01*s,1.2*s,'es')]
    if top=='chorus': o+=stem(x,z,y+1.2*s,y+1.2*s+1.6,1)+flower(x,y+1.2*s+1.6,z,2.1)
    if top=='crystal': o+=spire(x,z,2.6,y+1.2*s,.9)
    return o
def spire(x,z,h,y=F-.01,w=1.6,a=0,ax='z'):
    r={'origin':[x,y,z],'axis':ax,'angle':a} if a else None
    return [box(x-w/2,y,z-w/2,w,h*.7,w,'cry',(2,2,2+w*2,min(16,2+h*1.4)),r,down=False),box(x-w*.3,y+h*.7,z-w*.3,w*.6,h*.3,w*.6,'cry',(9,3,9+w,3+h*.6),r,down=False)]
B={'small':isle(3.8,7.6,11.8,.9,'crystal')+spire(12.3,3.6,4)+spire(11.2,4.6,2.4,w=1.1,a=22.5),
 'medium':isle(3.9,8.4,4,1,'chorus')+spire(12,12,6.4,w=1.9)+spire(13.3,11.2,3.6,w=1.2,a=-22.5)+spire(11,13,3,w=1.1,a=22.5)+rocks(2.2,11.4),
 'large':isle(3.9,10,4,1,'chorus')+isle(12.2,7,12.1,.85,'crystal')+spire(12.2,3.8,8,w=2.1)+spire(13.5,4.6,4.4,w=1.3,a=-22.5)+spire(11,3.2,3.4,w=1.1,a=22.5)+rocks(2.2,11.2)}
# ---------- C void reef (own drawing)
def hx(s): return tuple(int(s[i:i+2],16) for i in(1,3,5))+(255,)
def weedtex():
    im=Image.new('RGBA',(16,16));px=im.load();ramp=[hx(c) for c in('#3a2456','#4b2f70','#5a3f8c','#5f62ad','#5fa0c0','#7fdcd0','#c8fff0')]
    for x0,ph,top in((3,0,4),(8,1.7,0),(12,3.1,6)):
        for y in range(top,16):
            x=int(round(x0+1.1*math.sin(y*.62+ph)));k=(15-y)/(15-top)
            px[x,y]=ramp[min(6,int(k*6.4))]
            if y>top+1: px[min(15,x+1),y]=ramp[max(0,min(6,int(k*6.4)-1))]
            if (y+x0)%4==1 and y>top+2: px[max(0,x-1),y]=ramp[min(5,int(k*5)+1)]
    return im
def fantex():
    im=Image.new('RGBA',(16,16));px=im.load();r=[hx(c) for c in('#4a2350','#75336f','#a04b93','#cf78b8','#f3b4dd')]
    def br(x,y,a,L,d):
        for i in range(int(L)):
            xi,yi=int(round(x)),int(round(y))
            if 0<=xi<16 and 0<=yi<16: px[xi,yi]=r[min(4,d+(1 if i>L*.6 else 0))]
            x+=math.sin(a);y-=math.cos(a)
        if d<3:
            for da in(-.55,.5): br(x,y,a+da,L*.8,d+1)
    br(8,15,0,4.5,0)
    return im
def paltex(cols):
    im=Image.new('RGBA',(16,16));random.seed(4)
    for y in range(16):
        for x in range(16): im.putpixel((x,y),hx(cols[min(len(cols)-1,int(random.random()**1.5*len(cols)))]))
    return im
def pearl(x,z,s=1.5,y=F-.01):
    return [box(x-s/2,y,z-s/2,s,s,s,'pearl',(1,1,1+2*s,1+2*s),down=False)]
def clam(x,z):
    hinge={'origin':[x,F+.8,z-1.6],'axis':'x','angle':-45}
    lid=box(x-1.9,F+.8,z-1.6,3.8,.7,3.3,'shell',(1,1,9,8),hinge);lid['faces']['down']['texture']='#lip'
    o=[box(x-1.9,F-.01,z-1.6,3.8,.9,3.3,'shell',(1,1,9,8),down=False,cap='lip'),lid]
    return o+pearl(x,z+.2,1.7,F+.85)
C={'small':clam(3.9,11.9)+cross(12.2,4,5,6.5,'weed',(0,0,16,16)),
 'medium':rock(2.2,2.4,3,1.6,2.8,'dark')+cross(3.7,3.8,6,6,'fan',(0,0,16,16),y=4.5)+cross(12,12,6,9,'weed',(0,0,16,16))+pearl(12.6,3.4)+pearl(11.2,4.4,1),
 'large':rock(10.6,10.8,3.6,2.4,3.4,'dark')+rock(11.4,11.2,2,4,2.2,'dark')+cross(11.6,12.6,6,6.4,'fan',(0,0,16,16),y=5.3)+cross(3.8,3.8,7,11.5,'weed',(0,0,16,16))+cross(12.2,4,5,7.5,'weed',(0,0,16,16))+clam(3.9,11.9)}
T={'es':tex(V+'end_stone.png'),'stem':tex(V+'chorus_plant.png'),'flower':tex(V+'chorus_flower.png'),'cry':tex(V+'crying_obsidian.png'),'purpur_block':tex(V+'purpur_block.png'),'wood':tex(V+'oak_planks.png')}
arr=lambda im:np.array(im.convert('RGBA'),float)
T['weed']=arr(weedtex());T['fan']=arr(fantex());T['pearl']=arr(paltex(['#e9fff8','#c4f2ea','#a8dcdc','#bfb4ea']));T['shell']=arr(paltex(['#8d74b5','#7a5fa3','#a98fd0','#64498c']));T['lip']=arr(paltex(['#e3b6d8','#d49cc8','#f0cfe6']));T['dark']=arr(paltex(['#4a3a63','#3d2f55','#584775','#6a5788']))
LQ=tex('/home/claude/ore-fish-farm/common/src/main/resources/assets/orefishfarm/textures/block/tank_void.png');T2={'liq':LQ,'glass':np.zeros((16,16,4))+[200,215,235,40]}
base=[{'from':[0,0,0],'to':[16,2.99,16],'faces':{f:{'texture':'#wood'} for f in('north','south','east','west')}},{'from':[0,0,0],'to':[16,F,16],'faces':{'up':{'texture':'#es'}}}]
liq=[{'from':[.1,F,.1],'to':[15.9,13,15.9],'shade':False,'faces':{f:{'texture':'#liq'} for f in('north','south','east','west','up')}}]
gl=[{'from':[0,F,0],'to':[16,16,16],'shade':False,'faces':{f:{'texture':'#glass'} for f in('north','south','east','west','up')}}]
if __name__=='__main__':
    from PIL import ImageDraw,ImageFont
    ft=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',22)
    for n,t,S in(('A','Chorus garden',A),('B','Drifting isles and crystals',B),('C','Void reef',C)):
        W=Image.new('RGB',(3*400,840),(40,40,48));d=ImageDraw.Draw(W);d.text((12,6),f'{n}   {t}',font=ft,fill='white')
        for i,k in enumerate(('small','medium','large')):
            e=base+S[k]
            W.paste(render((e,T),(gl,T2),396,yaw=32),(i*400+2,36));W.paste(render((e,T),(liq+gl,T2),396,yaw=32),(i*400+2,438))
        W.save(f'take_{n}.png')
