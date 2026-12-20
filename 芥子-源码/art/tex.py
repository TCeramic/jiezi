import numpy as np, math, os
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import geo
rng=np.random.default_rng(64)
OUT='tex'; os.makedirs(OUT,exist_ok=True)
FK='C:/Windows/Fonts/simkai.ttf'; FL='C:/Windows/Fonts/SIMLI.TTF'
def font(sz):
    for f in (FL,FK,'C:/Windows/Fonts/msyh.ttc'):
        if os.path.exists(f): return ImageFont.truetype(f,sz)
def noise(h,w,fy,fx,octv=5,gain=0.5):                   # 可平铺 value noise
    out=np.zeros((h,w),np.float32);amp=1;tot=0
    for o in range(octv):
        gy,gx=max(1,int(fy*2**o)),max(1,int(fx*2**o)); g=rng.random((gy,gx)).astype(np.float32)
        y=np.arange(h)/h*gy; x=np.arange(w)/w*gx; y0=y.astype(int);x0=x.astype(int);ty=y-y0;tx=x-x0
        ty=(ty*ty*(3-2*ty))[:,None];tx=(tx*tx*(3-2*tx))[None]
        a=g[y0%gy][:,x0%gx];b=g[y0%gy][:,(x0+1)%gx];c=g[(y0+1)%gy][:,x0%gx];d=g[(y0+1)%gy][:,(x0+1)%gx]
        out+=amp*((a*(1-tx)+b*tx)*(1-ty)+(c*(1-tx)+d*tx)*ty);tot+=amp;amp*=gain
        if gy>h or gx>w: break
    return out/tot
def ss(a,b,x): t=np.clip((x-a)/(b-a),0,1); return t*t*(3-2*t)
def blur(a,r): # 周期(横向)高斯近似
    n=int(r*3)+1; k=np.exp(-0.5*(np.arange(-n,n+1)/r)**2);k/=k.sum()
    p=np.pad(a,((n,n),(0,0)),'edge'); p=np.apply_along_axis(lambda c:np.convolve(c,k,'valid'),0,p) if r<3 else fftblur(p,k,0)
    q=np.pad(p,((0,0),(n,n)),'wrap'); return np.apply_along_axis(lambda c:np.convolve(c,k,'valid'),1,q) if r<3 else fftblur(q,k,1)
def fftblur(p,k,ax):
    L=p.shape[ax]+len(k)-1; n=1<<int(math.ceil(math.log2(L))); sh=[1,1];sh[ax]=-1
    r=np.fft.irfft(np.fft.rfft(p,n,axis=ax)*np.fft.rfft(k,n).reshape(sh),n,axis=ax)
    s=[slice(None)]*2; s[ax]=slice(len(k)-1,p.shape[ax]); return r[tuple(s)]
def normal(H,mu,mv,strength=1.0):
    du=(np.roll(H,-1,1)-np.roll(H,1,1))/(2*mu); dv=np.gradient(H,axis=0)/mv
    n=np.dstack([-du*strength,-dv*strength,np.ones_like(H)]); n/=np.linalg.norm(n,axis=2,keepdims=True); return n*0.5+0.5
def save(name,rgb,a=None):
    im=np.clip(np.dstack([rgb,a]) if a is not None else rgb,0,1); Image.fromarray((im*255+0.5).astype(np.uint8)).save(f'{OUT}/{name}.png',optimize=True); print(name,im.shape)
def hexc(h): return np.array([int(h[i:i+2],16)/255 for i in (1,3,5)],np.float32)
def mix(a,b,t): t=t[...,None]; return a*(1-t)+b*t
# ============ 须弥座 ============
W=2048;H_=2048
P=geo.seat_profile();S=np.array(geo.cumlen(P));T=S[-1]; s=(np.arange(H_)+.5)/H_*T; u=(np.arange(W)+.5)/W
pr=np.interp(s,S,[p[0] for p in P]);py=np.interp(s,S,[p[1] for p in P])
circ=2*math.pi*1.4/geo.SEAT_REPEAT; mu=circ/W; mv=T/H_
def zone(i,j): return S[i],S[j]
idx=lambda r,y:min(range(len(P)),key=lambda i:abs(P[i][0]-r)+abs(P[i][1]-y))
i_lo0,i_lo1=5,12; i_up0=idx(1.135,0.292); i_up1=i_up0+7; i_w0=idx(1.075,0.182); i_w1=idx(1.075,0.268); i_b0=idx(1.455,0.388);i_b1=idx(1.455,0.434); i_bowl=idx(1.30,0.35)
hgt=np.zeros((H_,W),np.float32); gold=np.zeros_like(hgt)
U,SV=np.meshgrid(u,s)
def lotus(s0,s1,n,flip,off=0.0,amp=0.016,narrow=1.0):
    t=(SV-s0)/(s1-s0); t=1-t if flip else t               # t=0 花瓣根, 1 尖
    x=((U*n+off)%1-0.5)*2                                  # -1..1
    w=np.where(t<0.55,1.0,np.sqrt(np.clip(1-((t-0.55)/0.43)**2,0,1)))*0.94*narrow
    d=w-np.abs(x); inside=ss(0.0,0.10,d)*((t>0.0)&(t<1.0))
    dome=np.sqrt(np.clip(1-(np.abs(x)/np.maximum(w,1e-3))**2,0,1))
    body=inside*(0.45+0.55*dome)*amp*(0.65+0.35*t)
    rim=np.exp(-((d-0.12)/0.035)**2)*((t>0.02)&(t<0.97))*amp*0.28
    curl=np.exp(-((x)**2)/0.10-((t-0.80)/0.10)**2)*amp*0.35
    vein=np.exp(-((np.abs(x)-0.33*(1-t*0.55))/0.03)**2)*inside*(t<0.78)*amp*0.16
    return body+rim+curl-vein,inside
for (a,b,f) in ((i_lo0,i_lo1,False),(i_up0,i_up1,False)):
    s0,s1=S[a],S[b]
    h2,_=lotus(s0-0.004,s1+0.002,6,f,0.5,0.010); h1,m1=lotus(s0-0.004,s1-0.012,6,f,0.0,0.017)
    if a==i_lo0: # 覆莲：尖朝下(靠近 s0)
        h2,_=lotus(s0-0.002,s1+0.004,6,True,0.5,0.010); h1,m1=lotus(s0+0.010,s1+0.004,6,True,0.0,0.017)
    hgt=np.maximum(hgt,np.maximum(h2,h1))
# 束腰：五壶门，每格一字
s0,s1=S[i_w0],S[i_w1]; t=(SV-s0)/(s1-s0); x=((U*5)%1-0.5)*2; band=(t>0)&(t<1)
panel=ss(0.0,0.06,0.80-np.abs(x))*ss(0,0.10,t)*ss(0,0.10,1-t)
frame=np.exp(-((0.80-np.abs(x))/0.035)**2)*band+ (np.exp(-((t-0.08)/0.04)**2)+np.exp(-((t-0.92)/0.04)**2))*(np.abs(x)<0.8)
hgt+=np.where(band,0.012*(1-panel)+0.004*np.clip(frame,0,1),0)
gold=np.maximum(gold,np.clip(frame,0,1)*band*0.9)
ph=int((s1-s0)/mv); cell=W//5; im=Image.new('L',(W,H_),0); d=ImageDraw.Draw(im)
for k,c in enumerate('芥子納須彌'):
    g=Image.new('L',(300,300),0); ImageDraw.Draw(g).text((150,150),c,font=font(240),fill=255,anchor='mm')
    hpx=int(ph*0.74); wpx=int(hpx*mv/mu); g=g.resize((wpx,hpx),Image.LANCZOS).transpose(Image.FLIP_LEFT_RIGHT).transpose(Image.FLIP_TOP_BOTTOM)
    im.paste(g,(int((k+0.5)*cell-wpx/2),int((s0+s1)/2/mv-hpx/2)))
ch=np.asarray(im.filter(ImageFilter.GaussianBlur(0.8)),np.float32)/255
hgt-=ch*0.006; gold=np.maximum(gold,ch)
# 上枋：嵌金回纹
def meander(n,s0,s1):
    key=["11111110","10000010","10111010","10101010","10001010","11111011"]
    K=np.array([[int(c) for c in r] for r in key]); t=(SV-s0)/(s1-s0); ok=(t>=0)&(t<1)
    yy=np.clip((t*6).astype(int),0,5); xx=((U*n*8)%8).astype(int); return K[yy,xx]*ok
sb0,sb1=S[i_b0],S[i_b1]; m=meander(44,sb0+0.004,sb1-0.004).astype(np.float32); m=np.asarray(Image.fromarray((m*255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(0.9)),np.float32)/255
hgt-=m*0.0022; gold=np.maximum(gold,m)
# 钵内：星图
bowl=ss(S[i_bowl]-0.05,S[i_bowl]+0.01,SV); star=np.zeros_like(hgt); simg=Image.new('L',(W,H_),0); sd=ImageDraw.Draw(simg)
pts=[]
for k in range(120):
    a=rng.random(); q=S[i_bowl]+0.03+(T-S[i_bowl]-0.35)*rng.random()**0.8; rr=np.interp(q,S,[p[0] for p in P]); e=rng.choice([1.4,2,2,3,4]); asp=1.4/max(rr,0.25)
    X,Y=a*W,q/mv; pts.append((X,Y))
    for dx in (-W,0,W): sd.ellipse((X+dx-e*asp,Y-e*0.75,X+dx+e*asp,Y+e*0.75),fill=255)
for k in range(0,110,2):
    X,Y=pts[k]; c=sorted(pts,key=lambda p:(p[0]-X)**2+(p[1]-Y)**2)[1:3]
    for p in c[:1+(k%4==0)]: sd.line((X,Y,p[0],p[1]),fill=110,width=1)
star=np.asarray(simg.filter(ImageFilter.GaussianBlur(0.7)),np.float32)/255
for q in (0.12,0.30,0.52): star=np.maximum(star,np.exp(-((SV-(S[i_bowl]+q))/0.0022)**2)*0.8)
gold=np.maximum(gold,star*bowl)
# 磨损、石纹
n1=noise(H_,W,6,5,6);n2=noise(H_,W,40,30,4);n3=noise(H_,W,200,160,3); vein=np.abs(noise(H_,W,3,3,6,0.55)-0.5); veins=np.exp(-(vein/0.012)**2)*ss(.45,.6,noise(H_,W,4,4,3))
hgt+=(n3-0.5)*0.0011*(1-bowl)+(n2-0.5)*0.0016*(1-bowl)
chips=ss(0.70,0.78,noise(H_,W,28,24,4))*(1-bowl); hgt-=chips*0.0016
low=blur(hgt,14); cav=np.clip((low-hgt)/0.006,0,1); edge=np.clip((hgt-low)/0.006,0,1); low2=blur(hgt,4); cav2=np.clip((low2-hgt)/0.0025,0,1)
# 剖面遮蔽（二维半球投线）
pp=np.array(P); ao=[]
for q in np.linspace(0,T,240):
    r=np.interp(q,S,pp[:,0]);y=np.interp(q,S,pp[:,1]); i=min(len(P)-2,np.searchsorted(S,q,side='right')-1); tx,ty=pp[i+1]-pp[i]; L=math.hypot(tx,ty);nx,ny=ty/L,-tx/L
    if i>=idx(1.335,0.438): nx,ny=-ty/L*(-1),-tx/L*1
    vis=0;tot=0; o=np.array([r+nx*0.002,y+ny*0.002])
    for a in np.linspace(-1.45,1.45,31):
        dx=nx*math.cos(a)-ny*math.sin(a);dy=nx*math.sin(a)+ny*math.cos(a); w=math.cos(a);tot+=w;hit=(dy<-0.02 and o[1]+dy*0.6<0)
        if not hit:
            A=pp[:-1]-o;B=pp[1:]-o;e=B-A;den=dx*e[:,1]-dy*e[:,0];den=np.where(abs(den)<1e-9,1e-9,den);tt=(A[:,0]*e[:,1]-A[:,1]*e[:,0])/den;uu=(A[:,0]*dy-A[:,1]*dx)/den
            hit=bool(np.any((tt>0.004)&(tt<0.7)&(uu>=0)&(uu<=1)))
        vis+=w*(not hit)
    ao.append(vis/tot)
pao=np.interp(s,np.linspace(0,T,240),np.convolve(np.pad(ao,2,'edge'),[.1,.2,.4,.2,.1],'valid'))[:,None]
AO=np.clip(0.25+0.75*pao,0,1)*(1-0.55*cav)*(1-0.35*cav2)
stone=mix(hexc('#cfcabd')[None,None]*np.ones((H_,W,3),np.float32),hexc('#e9e5da')[None,None],ss(.3,.7,n1))
stone=mix(stone,hexc('#8f9a90')[None,None],veins*0.45); stone=mix(stone,hexc('#b7a98c')[None,None],ss(.55,.8,n2)*0.35)
damp=ss(0.16,0.0,py)[:,None]*ss(.3,.65,n1); stone=mix(stone,hexc('#6d7a58')[None,None],np.clip(damp*0.75+cav*ss(.5,.7,n2)*0.35,0,1))
stone=mix(stone,hexc('#6b6152')[None,None],np.clip(cav*0.5+cav2*0.35,0,0.8)); stone=mix(stone,hexc('#f6f3ea')[None,None],edge*0.45)
lac=mix(hexc('#0d1418')[None,None]*np.ones((H_,W,3),np.float32),hexc('#1c2a2c')[None,None],n2*0.8)
alb=mix(stone,lac,bowl); wear=1-ss(.60,.74,n2)*0.75; g=np.clip(gold*wear,0,1); alb=mix(alb,mix(hexc('#c8963c')[None,None]*np.ones((H_,W,3),np.float32),hexc('#f2cf7c')[None,None],n2),g)
rough=np.clip(0.62+0.25*(n2-.5)+cav*0.2-edge*0.12,0,1)*(1-bowl)+0.16*bowl; rough=rough*(1-g)+0.30*g
save('seat_albedo',alb,g); save('seat_normal',normal(hgt,mu,mv,1.0)); save('seat_orm',np.dstack([AO,rough,g]))
# ============ 莲瓣 ============
W2=1024;Hh=1024; v=(np.arange(Hh)+.5)/Hh; uu=(np.arange(W2)+.5)/W2; UU,V=np.meshgrid(uu,v); t=np.clip((V-0.0075)/0.985,0,1); sx=(UU-0.5)/0.48
hw=np.array([geo.petal_half_width(q) for q in t[:,0]])[:,None]
wob=(noise(Hh,W2,5,4,4)-.5); fan=sx*(1.0-0.10*t)+wob*0.05
nv=13; vv=fan*nv*(1-0.45*ss(.5,1,t)); dist=np.abs((vv+0.5)%1-0.5); vmain=np.exp(-(dist/0.045)**2)*(1-ss(.80,.99,t))*(0.55+0.45*(1-np.abs(sx)))
mid=np.exp(-(sx/0.022)**2)*(1-ss(.75,.98,t))
br=np.abs(((t*26+np.abs(sx)*5+wob*3)%1)-0.5); cross=np.exp(-(br/0.06)**2)*0.28*ss(.1,.3,np.abs(dist)*2)*(1-ss(.7,.95,t))
veinm=np.clip(vmain+mid+cross,0,1)
ph=-(vmain*0.0022+mid*0.004+cross*0.0008)+(noise(Hh,W2,160,160,2)-.5)*0.0005+(noise(Hh,W2,300,30,2)-.5)*0.0007
base=hexc('#dfe7c4');body=hexc('#f7f3ea');tip=hexc('#e98fa4');deep=hexc('#c44a72')
o=np.ones((Hh,W2,3),np.float32); col=mix(o*base,o*body,ss(0.02,0.30,t+wob*0.12)); bl=ss(0.48,1.0,t+wob*0.22+0.10*np.abs(sx)**2); col=mix(col,o*tip,bl*0.85); col=mix(col,o*deep,ss(.82,1.04,t+wob*0.10+0.06*np.abs(sx)**3)*0.75)
edge_=ss(0.90,1.0,np.abs(sx))*ss(0.15,.5,t); col=mix(col,o*hexc('#f3b9c4'),edge_*0.5); col=mix(col,col*hexc('#f3d7d2'),veinm*0.45); col*= (0.95+0.1*noise(Hh,W2,60,60,3))[...,None]
save('petal_albedo',col,np.clip(vmain*0.9+mid,0,1)); pw=2*0.58
save('petal_normal',normal(ph,pw/W2,geo.PETAL_L/Hh,1.0)); save('petal_orm',np.dstack([np.clip(0.62+0.38*ss(0,.22,t),0,1)*(1-0.15*veinm),np.clip(0.42+0.12*noise(Hh,W2,30,30,3),0,1),np.zeros_like(t)]))
# ============ 时辰环 ============
Wh=8192;Hr=256; hh=np.zeros((Hr,Wh),np.float32); ins=Image.new('L',(Wh,Hr),0); dd=ImageDraw.Draw(ins); fn=font(62); fs=font(26)
names='卯辰巳午未申酉戌亥子丑寅'
for face in (0,128):
    dd.line((0,face+5,Wh,face+5),fill=200,width=2); dd.line((0,face+90,Wh,face+90),fill=200,width=2)
    for k in range(12):
        cx=int(k*Wh/12)
        for ox in (0,Wh): dd.text((cx+ox,face+48),names[k],font=fn,fill=255,anchor='mm')
        for j in range(1,24):
            x=cx+int(j*Wh/288); big=(j%12==0);mid_=(j%3==0)
            if j<2 or j>22: continue
            if big: dd.ellipse((x-9,face+39,x+9,face+57),outline=255,width=3); dd.line((x,face+12,x,face+32),fill=255,width=3); dd.line((x,face+64,x,face+84),fill=255,width=3)
            else: L=15 if mid_ else 8; dd.line((x,face+10,x,face+10+L),fill=255,width=2); dd.line((x,face+85-L,x,face+85),fill=255,width=2)
ic=np.asarray(ins.filter(ImageFilter.GaussianBlur(0.7)),np.float32)/255
a=noise(Hr,Wh,4,128,5);b=noise(Hr,Wh,24,768,3); pat=ss(.46,.66,a*0.7+b*0.3)
o=np.ones((Hr,Wh,3),np.float32); br=mix(o*hexc('#5a3f22'),o*hexc('#8f6a37'),b); br=mix(br,o*hexc('#4e7f70'),pat*0.62); br=mix(br,o*hexc('#f0cd7a'),ic)
hh=-(ic*0.0016)+(b-.5)*0.0008-pat*0.0005
save('hoop_albedo',br,ic); save('hoop_normal',normal(hh,11.3/Wh,0.11/96,1.0)); save('hoop_orm',np.dstack([1-0.35*pat*b,np.clip(0.34+0.42*pat+0.1*(b-.5),0,1)*(1-ic)+0.24*ic,np.clip(1-0.8*pat,0,1)*(1-ic)+ic]))
# ============ 花蕊 / 日珠 ============
Hs=256;Ws=64; v=(np.arange(Hs)+.5)/Hs; o=np.ones((Hs,Ws,3),np.float32); V2=np.repeat(v[:,None],Ws,1); nn=noise(Hs,Ws,60,16,3)
c=mix(o*hexc('#f2e9c6'),o*hexc('#f4d98a'),ss(0,.6,V2)); c=mix(c,o*hexc('#f0a52a'),ss(.64,.72,V2)*(0.6+0.4*nn)); save('stamen_albedo',c,ss(.66,.74,V2))
save('stamen_normal',np.dstack([np.full((Hs,Ws),.5),np.full((Hs,Ws),.5),np.ones((Hs,Ws))])); save('stamen_orm',np.dstack([0.45+0.55*V2,np.full((Hs,Ws),.6),np.zeros((Hs,Ws))]))
# ============ 芥子（网纹种皮） ============
Wq,Hq=1024,512; th=(np.arange(Hq)+.5)/Hq*math.pi; phq=(np.arange(Wq)+.5)/Wq*2*math.pi; PH,TH=np.meshgrid(phq,th); X=np.dstack([np.sin(TH)*np.cos(PH),np.cos(TH),np.sin(TH)*np.sin(PH)]).astype(np.float32)
n=190; k=np.arange(n)+.5; fy=1-2*k/n; ga=math.pi*(1+5**.5)*k; C=np.stack([np.sqrt(1-fy*fy)*np.cos(ga),fy,np.sqrt(1-fy*fy)*np.sin(ga)],1)+rng.normal(0,.035,(n,3)); C/=np.linalg.norm(C,axis=1,keepdims=True)
D=X.reshape(-1,3)@C.T.astype(np.float32); top=np.partition(D,n-2,axis=1)[:,-2:]; f1=np.arccos(np.clip(top.max(1),-1,1));f2=np.arccos(np.clip(top.min(1),-1,1)); e=(f2-f1).reshape(Hq,Wq); net=np.exp(-(e/0.035)**2); pit=ss(0.02,.16,e); id_=D.argmax(1).reshape(Hq,Wq); cr=rng.random(n)[id_]
hs=net*0.02-pit*0.012; o=np.ones((Hq,Wq,3),np.float32); c=mix(o*hexc('#b5731f'),o*hexc('#e2a53a'),cr*0.7+0.3*noise(Hq,Wq,12,24,4)); c=mix(c,o*hexc('#6e3d12'),pit*0.35); c=mix(c,o*hexc('#ffdf8c'),net*0.8)
save('seed_albedo',c,net); sl=np.maximum(np.sin(TH),0.08); du=(np.roll(hs,-1,1)-np.roll(hs,1,1))/(2*2*math.pi*0.5*sl/Wq); dv=np.gradient(hs,axis=0)/(math.pi*0.5/Hq); nm=np.dstack([-du,-dv,np.ones_like(hs)]);nm/=np.linalg.norm(nm,axis=2,keepdims=True); save('seed_normal',nm*.5+.5); save('seed_orm',np.dstack([1-pit*0.35,0.5-0.25*net,np.zeros_like(hs)]))
