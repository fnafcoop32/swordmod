"""Концепт-рендер: берёт те же модели и moves.json, что и мод. Это НЕ скриншот из игры."""
import json, math, os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter
sys.path.insert(0, os.path.dirname(__file__))
from gen_assets import SWORDS as MODELS, EXTRA_MODELS, PALETTE, NAMES, display, build_moves
SWORDS=MODELS

def R(axis,d):
    a=math.radians(d); c,s=math.cos(a),math.sin(a); m=np.eye(4)
    i,j={"x":(1,2),"y":(2,0),"z":(0,1)}[axis]
    m[i,i]=c; m[j,j]=c; m[i,j]=-s; m[j,i]=s; return m
def T(x,y,z): m=np.eye(4); m[:3,3]=(x,y,z); return m
def S(x,y,z): return np.diag([x,y,z,1.0])
def cuboid(a,b,color,M):
    x0,y0,z0=a; x1,y1,z1=b
    c=[(x0,y0,z0),(x1,y0,z0),(x1,y1,z0),(x0,y1,z0),(x0,y0,z1),(x1,y0,z1),(x1,y1,z1),(x0,y1,z1)]
    p=[(M@np.array([*v,1.0]))[:3] for v in c]
    return [([p[i] for i in f],color) for f in ((0,1,2,3),(5,4,7,6),(4,0,3,7),(1,5,6,2),(3,2,6,7),(4,5,1,0))]
def els_faces(els,M):
    out=[]
    for e in els:
        u,v=e["faces"]["up"]["uv"][:2]; color=PALETTE[NAMES[(v//4)*4+u//4]]
        E=np.eye(4)
        if "rotation" in e:
            r=e["rotation"]; o=r["origin"]; E=T(*o)@R(r["axis"],r["angle"])@T(*[-c for c in o])
        out+=cuboid(e["from"],e["to"],color,M@E)
    return out
def sword_faces(name,M): return els_faces(MODELS[name](),M)
P_=1/16
def item_M(armM,left,name,w):
    d=display(name,MODELS[name]())["thirdperson_righthand"]; rx,ry,rz=d["rotation"]
    piv=(0,-2*P_,0.5*P_)
    return armM@R("x",-90)@R("y",180)@T((-1 if left else 1)*P_,0.125,-0.625)@T(*[v*P_ for v in d["translation"]])@T(*piv)@R("x",w)@T(*[-v for v in piv])@R("x",rx)@R("y",ry)@R("z",rz)@S(*d["scale"])@T(-.5,-.5,-.5)@S(P_,P_,P_)

def player(name,st,pose,drawn=True):
    """Повторяет HumanoidModel + ItemInHandLayer + CarryLayer. pose=None — руки опущены."""
    ent=T(0,1.501,0)@S(-1,-1,1); P=P_; faces=[]
    if pose is None: pose={"r":[0,0,0],"l":[0,0,0],"body":0,"w":0,"w2":0}
    by=math.radians(pose["body"])
    def part(pivot,rot,boxes):
        M=ent@T(*[v*P for v in pivot])@R("z",rot[2])@R("y",rot[1])@R("x",rot[0])
        for a,b,col in boxes: faces.extend(cuboid([v*P for v in a],[v*P for v in b],col,M))
        return M
    skin,shirt,pants,hair=(198,150,118),(46,52,70),(34,34,44),(40,28,22)
    part((0,0,0),(0,0,0),[((-4,-8,-4),(4,0,4),skin),((-4.3,-8.3,-3.6),(4.3,-5.5,4.3),hair),((-2.8,-4,-4.1),(-1,-3,-4),(30,30,40)),((1,-4,-4.1),(2.8,-3,-4),(30,30,40))])
    BM=part((0,0,0),(0,pose["body"],0),[((-4,0,-2),(4,12,2),shirt),((-4.1,10,-2.1),(4.1,12,2.1),(150,40,48))])
    part((-1.9,12,0),(8,8,3),[((-2,0,-2),(2,12,2),pants)]); part((1.9,12,0),(-10,-8,-3),[((-2,0,-2),(2,12,2),pants)])
    def arm(side,a):
        pv=(-math.cos(by)*5*side, 2, math.sin(by)*5*side); x0,x1=(-3,1) if side==1 else (-1,3)
        return part(pv,(a[0],a[1]+pose["body"],a[2]),[((x0,-2,-2),(x1,6,2),shirt),((x0,6,-2),(x1,10,2),skin)])
    RM=arm(1,pose["r"]); LM=arm(-1,pose["l"])
    mode=st["carry"]["mode"]; dual=name=="twinblades"
    if mode=="hand" or drawn: faces+=sword_faces(name,item_M(RM,False,name,pose.get("w",0)))
    if dual: faces+=sword_faces(name,item_M(LM,True,name,pose.get("w2",0)))
    if mode!="hand":
        c=st["carry"]; M=BM@T(*[v*P for v in c["t"]])
        for r in c["r"]: M=M@R(r["a"],r["d"])
        M=M@S(c["s"],-c["s"],-c["s"])@T(-.5,-.5,-.5)@S(P,P,P)
        if name=="katana": faces+=els_faces(EXTRA_MODELS["katana_scabbard" if drawn else "katana_sheathed"](),M)
        elif not drawn: faces+=sword_faces(name,M)
    return faces

def trail_quads(tr,color,head=1.0,side=0.0,mirror=False):
    fwd,right,up=np.array([0,0,-1.]),np.array([1.,0,0]),np.array([0,1.,0])
    mir=-1 if mirror else 1; origin=np.array([0,1.17,0])+np.array([1.,0,0])*side*mir; q=[]; n=28; tail=max(0,head-0.75)
    for i in range(n):
        a=tail+(head-tail)*i/n; b=tail+(head-tail)*(i+1)/n; al=(i+1)/n
        if tr["type"]=="thrust":
            base=origin+right*tr["x"]*mir+up*tr["y"]; p=base+fwd*(.8+a*tr["len"]); s=base+fwd*(.8+b*tr["len"])
            for side in (up,right):
                wa,wb=.12*a,.12*b
                q.append(([p+side*wa,s+side*wb,s-side*wb,p-side*wa],color,al*.8))
                q.append(([p+side*wa*.3,s+side*wb*.3,s-side*wb*.3,p-side*wa*.3],(235,245,255),al*.8))
        else:
            ro=math.radians(180-tr["roll"] if mirror else tr["roll"]); side=right*math.cos(ro)+up*math.sin(ro)
            def d(k):
                g=math.radians(tr["from"]+(tr["to"]-tr["from"])*k); return fwd*math.cos(g)+side*math.sin(g)
            mid=tr["r0"]+(tr["r1"]-tr["r0"])*.8
            q.append(([origin+d(a)*tr["r0"],origin+d(b)*tr["r0"],origin+d(b)*mid,origin+d(a)*mid],color,al*.4))
            q.append(([origin+d(a)*mid,origin+d(b)*mid,origin+d(b)*tr["r1"],origin+d(a)*tr["r1"]],(235,245,255),al*.8))
    return q

def render(faces,quads,w,h,scale,center,yaw,pitch,bg=(16,18,28)):
    SS=2; W,H=w*SS,h*SS
    V=R("x",pitch)@R("y",yaw)@T(*[-c for c in center])
    def proj(p):
        v=(V@np.array([*p,1.0]))[:3]; return np.array([W/2+v[0]*scale*SS, H/2-v[1]*scale*SS, v[2]])
    img=np.zeros((H,W,3))+np.array(bg); img*=np.linspace(1.25,.7,H)[:,None,None]
    z=np.full((H,W),-1e9); glow=np.zeros((H,W,3))
    def raster(pts):
        for tri in ((0,1,2),(0,2,3)):
            a,b,c=(pts[i] for i in tri)
            x0,y0=np.floor(np.minimum(np.minimum(a,b),c)[:2]).astype(int); x1,y1=np.ceil(np.maximum(np.maximum(a,b),c)[:2]).astype(int)
            x0,y0=max(x0,0),max(y0,0); x1,y1=min(x1,W-1),min(y1,H-1)
            den=(b[1]-c[1])*(a[0]-c[0])+(c[0]-b[0])*(a[1]-c[1])
            if x1<x0 or y1<y0 or abs(den)<1e-9: continue
            X,Y=np.meshgrid(np.arange(x0,x1+1)+.5,np.arange(y0,y1+1)+.5)
            l1=((b[1]-c[1])*(X-c[0])+(c[0]-b[0])*(Y-c[1]))/den; l2=((c[1]-a[1])*(X-c[0])+(a[0]-c[0])*(Y-c[1]))/den; l3=1-l1-l2
            m=(l1>=0)&(l2>=0)&(l3>=0)
            yield (slice(y0,y1+1),slice(x0,x1+1)), m, l1*a[2]+l2*b[2]+l3*c[2]
    light=np.array([.4,.7,.6]); light/=np.linalg.norm(light)
    for pts,col in faces:
        p=[proj(v) for v in pts]
        v=[(V@np.array([*q,1.0]))[:3] for q in pts]
        n=np.cross(v[1]-v[0],v[2]-v[0]); n/=np.linalg.norm(n)+1e-12
        sh=.55+.45*abs(n@light)
        for sl,m,d in raster(p):
            hit=m&(d>z[sl]); z[sl][hit]=d[hit]; img[sl][hit]=np.array(col)*sh
    for pts,col,al in quads:
        layer=np.zeros((H,W),bool); p=[proj(v) for v in pts]
        for sl,m,d in raster(p): layer[sl]|=m&(d>z[sl])
        glow[layer]=np.maximum(glow[layer],np.array(col)*al)
    g=Image.fromarray(np.clip(glow,0,255).astype(np.uint8))
    halo=np.array(g.filter(ImageFilter.GaussianBlur(9*SS)),float)
    img=np.clip(img+glow*.85+halo*.8,0,255)
    return Image.fromarray(img.astype(np.uint8)).resize((w,h),Image.LANCZOS)

def font(n):
    try: return ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",n)
    except OSError: return ImageFont.load_default()
TITLES={"katana":"КАТАНА","shortsword":"КОРОТКИЙ МЕЧ","longsword":"ДЛИННЫЙ МЕЧ (двуручный)","rapier":"РАПИРА","twinblades":"ПАРНЫЕ КЛИНКИ"}
def pose_of(m,i=2): return m["third"][i]
if __name__=="__main__":
    os.makedirs("concept",exist_ok=True); moves=build_moves()
    names=list(MODELS)
    sheet=Image.new("RGB",(250*len(names)+0,760))
    for i,n in enumerate(names):
        fs=sword_faces(n,S(1/16,1/16,1/16)@T(-8,-12,-8))
        top=max(e["to"][1] for e in MODELS[n]()); sc=min(270,640/ (top+8)*1.0)
        im=render(fs,[],250,760,sc*0.95,(0,(top-8)/32-0.0,0),28,8); ImageDraw.Draw(im).text((125,20),TITLES[n].split(" (")[0],font=font(18),fill=(255,255,255),anchor="ma")
        sheet.paste(im,(i*250,0))
    sheet.save("concept/1_swords.png")
    for idx,n in enumerate(names,2):
        st=moves[n]; carried=st["carry"]["mode"]!="hand"
        shots=[]
        if carried: shots+=[("ношение: спереди",None,False,125),("ношение: сзади",None,False,305),("ношение: сбоку",None,False,35)]
        else: shots+=[("в руке, не в бою",None,False,125)]
        shots+=[("стойка",st["guard"],True,125)]
        shots+=[(f"удар {i+1}"+(" (лев.)" if m["off"] else ""),m,True,125) for i,m in enumerate(st["combo"])]
        shots+=[("сильный (R)",st["heavy"],True,125)]
        if st["parry"]: shots+=[("парирование (ПКМ)",st["parry"],True,125)]
        if st["block"]: shots+=[("блок (ПКМ)",st["block"],True,125)]
        cols=4; rows=math.ceil(len(shots)/cols); page=Image.new("RGB",(cols*430,rows*400+56),(16,18,28))
        ImageDraw.Draw(page).text((cols*215,12),TITLES[n]+" — концепт",font=font(28),fill=tuple(st["color"]),anchor="ma")
        for i,(label,m,drawn,yaw) in enumerate(shots):
            if m is None: pose=None; q=[]
            elif "third" in m:
                pose=m["third"][2]; tr=m["trail"]
                q=[] if tr["type"]=="none" else trail_quads(tr,tuple(st["color"]),side=m["side"])+(trail_quads(tr,tuple(st["color"]),side=m["side"],mirror=True) if m["dual"] else [])
            else: pose=m; q=[]
            im=render(player(n,st,pose,drawn),q,430,400,82,(0,1.2,-0.5 if pose else 0),yaw,18)
            ImageDraw.Draw(im).text((14,10),label,font=font(20),fill=(255,255,255))
            page.paste(im,((i%cols)*430,(i//cols)*400+56))
        page.save(f"concept/{idx}_{n}.png")
