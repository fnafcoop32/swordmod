"""Генерирует 3D-модели, палитру, moves.json, рецепты и lang. Запуск: python3 tools/gen_assets.py"""
import json, os, math
import numpy as np
from PIL import Image
ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources")
def out(path, data):
    p = os.path.join(ROOT, path); os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8") as f: json.dump(data, f, ensure_ascii=False, separators=(",", ":"))

PALETTE = {"steel":(112,119,128),"edge":(190,197,204),"dark":(48,50,58),"gold":(105,82,52),
 "wrap":(24,20,25),"ray":(154,145,125),"red":(105,25,32),"leather":(54,34,28),"gem":(74,42,104),"black":(14,14,18),
 "lacquer":(30,24,34),"lacq_hi":(74,55,82),"bronze":(112,76,42),"pearl":(190,185,170),"iron":(82,88,96),"teal":(28,88,78)}
NAMES = list(PALETTE); assert len(NAMES) <= 16

def box(x0,y0,z0,x1,y1,z1,color,rot=None,uv_size=2):
    i = NAMES.index(color)
    tile_x, tile_y = (i%4)*4, (i//4)*4
    inset = (4-uv_size)//2
    u, v = tile_x+inset, tile_y+inset
    e = {"from":[x0,y0,z0],"to":[x1,y1,z1],
         "faces":{f:{"uv":[u,v,u+uv_size,v+uv_size],"texture":"#p"} for f in ("north","south","east","west","up","down")}}
    if rot: e["rotation"] = {"axis":rot[0],"angle":rot[1],"origin":list(rot[2])}
    return e
def sym(w,t,y0,y1,color,dx=0):
    return box(8-w/2+dx,y0,8-t/2,8+w/2+dx,y1,8+t/2,color)

# ---------- модели. Лезвие катаны: кромка на -x (при руке вперёд смотрит от игрока), изгиб к кромке ----------
CURVE=[0,0,0.1,0.25,0.45,0.7,1.0,1.35]
def katana_hilt():
    e=[sym(1.7,1.5,-4.6,-3.6,"gold"), sym(1.3,1.1,-3.6,5,"wrap")]
    for y in (-2.8,-1.0,0.8,2.6): e.append(box(7.55,y,7.4,8.45,y+0.9,8.6,"red",("z",45,(8,y+0.45,8))))
    e += [sym(0.6,3.8,5.1,5.45,"iron"), sym(4.8,0.6,5.1,5.45,"iron")]
    e += [sym(4.2,3.2,5,5.6,"black"), sym(3.2,4.2,5.05,5.55,"black"), sym(1.7,1.2,5.6,7,"gold")]
    return e
def katana():
    e=katana_hilt(); y=7
    for dx in CURVE:
        e += [sym(1.3,0.55,y,y+2.75,"steel",-dx), sym(0.55,0.35,y,y+2.75,"edge",-0.85-dx), sym(0.4,0.75,y,y+2.75,"dark",0.75-dx)]
        y += 2.75
    e += [sym(1.3,0.45,29,30.2,"edge",-1.5), sym(0.7,0.35,30.2,31.2,"edge",-1.95)]
    return e
def saya():
    e=[sym(2.3,1.9,7,7.9,"gold"), sym(2.1,1.7,12,12.8,"red",-0.1)]; y=7.9
    for i,dx in enumerate(CURVE):
        a=7.0+2.75*i; b=a+2.75
        e += [sym(2.0,1.6,max(a,7.9),b,"lacquer",-dx), sym(0.5,1.7,max(a,7.9),b,"lacq_hi",-dx-0.6)]
    e += [sym(1.9,1.5,29,30.6,"gold",-1.6)]
    return e
def katana_sheathed(): return katana_hilt()+saya()
def katana_scabbard(): return saya()

def shortsword():
    e=[sym(2.2,1.8,-5.5,-4.2,"gold"), sym(1.2,1.2,-4.2,3.6,"leather")]
    for y in (-2.6,0,2.4): e.append(sym(1.6,1.6,y,y+0.6,"iron"))
    for side in (-1,1):
        e.append(box(8+side*3.4-0.45,4.8,7.35,8+side*3.4+0.45,7.2,8.65,"dark",("z",side*22.5,(8+side*3.4,4.8,8))))
    e += [sym(0.8,1.0,-5.8,-4.0,"red")]
    e += [sym(6.4,1.4,3.6,5.0,"gold"), sym(2.2,2.2,3.4,5.4,"gold"), sym(1.0,2.6,3.9,4.9,"gem"),
          sym(1.2,1.5,4.0,6.0,"gold",-3.4), sym(1.2,1.5,4.0,6.0,"gold",3.4)]
    e += [sym(2.6,0.7,5,19,"steel"), sym(0.4,0.8,5,19,"edge",-1.1), sym(0.4,0.8,5,19,"edge",1.1), sym(0.6,0.9,6,15,"dark")]
    for y,w in ((19,2.2),(20.1,1.6),(21.2,0.9)): e.append(sym(w,0.6,y,y+1.1,"edge"))
    return e
def longsword():   # двуручный
    # Длинный меч в стиле тёмного фэнтези: чёрная рукоять, крестообразная гарда и узкий стальной клинок
    e=[sym(2.1,1.7,-14,-12.8,"dark"), sym(2.6,1.9,-14,-13.4,"iron"), sym(1.45,1.35,-12.8,-3,"wrap")]
    for y in (-12.5,-10.3,-7.4,-4.5,-3.6): e.append(sym(1.8,1.65,y,y+0.4,"iron"))
    # Наклонные концы гарды и парирующие крюки как на референсе
    e += [sym(4.4,1.25,-3.1,-2.1,"dark"), sym(2.2,1.6,-3.5,-1.5,"iron")]
    for side in (-1,1):
        e.append(box(8+side*2.2-2.2,-3.05,7.4,8+side*2.2+2.2,-2.2,8.6,"dark",("z",side*22.5,(8,-2.6,8))))
        e.append(box(8+side*5.0-0.7,-1.9,7.35,8+side*5.0+0.7,-0.65,8.65,"iron",("z",side*22.5,(8+side*5.0,-1.5,8))))
        e.append(box(8+side*2.0-1.2,6.2,7.45,8+side*2.0+1.2,6.85,8.55,"dark",("z",side*45,(8+side*2.0,6.5,8))))
    e += [sym(3.0,0.85,-1.5,26,"steel"), sym(0.3,1.0,-1.5,26,"edge",-1.38), sym(0.3,1.0,-1.5,26,"edge",1.38), sym(0.8,0.98,7,24,"dark")]
    for y,w,h in ((26,2.7,1.5),(27.5,2.1,1.5),(29,1.4,1.4),(30.4,0.65,1.1)): e.append(sym(w,0.65,y,y+h,"steel"))
    return e
def zangetsu():
    # The grip is deliberately longer and sits lower than the blade guard.
    # This keeps both first- and third-person fists wrapped around the hilt,
    # rather than making the palm overlap the broad blade.
    front = {"uv":[0,0,16,16],"texture":"#p"}
    back = {"uv":[0,0,16,16],"rotation":180,"texture":"#p"}
    edge = {"uv":[0,0,16,16]}
    cap = {"uv":[0,0,16,16]}
    def palette_sym(w,t,y0,y1,color,dx=0):
        element = sym(w,t,y0,y1,color,dx)
        for face in element["faces"].values():
            face["texture"] = "#palette"
        return element

    e = [
        palette_sym(2.0,1.7,-15.8,-14.8,"gold"),
        palette_sym(2.5,1.9,-14.8,-4.8,"wrap"),
        palette_sym(2.0,1.8,-14.0,-13.4,"iron"),
        palette_sym(2.0,1.8,-11.5,-10.9,"iron"),
        palette_sym(2.0,1.8,-9.0,-8.4,"iron"),
        palette_sym(2.0,1.8,-6.5,-5.9,"iron"),
        palette_sym(8.0,1.2,-5.0,-3.7,"iron")
    ]
    e.append({
        "from":[5.2,-3.7,7.3],
        "to":[10.8,31.5,8.7],
        "faces":{
            "north":dict(front),
            "south":dict(back),
            "east":dict(edge, texture="#side_right"),
            "west":dict(edge, texture="#side_left"),
            "up":dict(cap, texture="#cap_top"),
            "down":dict(cap, texture="#cap_bottom")
        }
    })
    return e

def rapier():
    e=[sym(1.8,1.8,-3.8,-2.2,"gold"), sym(1.1,1.1,-2.2,4,"red"), sym(7.5,0.8,4,4.8,"gold"),
       sym(3.6,3.6,4.8,5.4,"gold")]
    for dx in (-2.6,2.6):
        e.append(sym(0.6,0.8,-1.5,4.4,"iron",dx))
        e.append(sym(0.45,1.0,4.5,6.8,"dark",dx))
    e.append(sym(1.2,2.0,-4.2,-2.4,"red"))
    e += [sym(5.8,0.8,-2,-1.4,"gold"), sym(1.2,1.6,-0.2,1.6,"gem",2.6)]
    e += [sym(1.1,0.6,5.4,18,"steel"), sym(0.8,0.5,18,27,"steel"), sym(0.3,0.75,5.4,25,"edge"),
          sym(0.45,0.4,27,31,"edge")]
    return e
def twinblades():  # один клинок пары; в игре рисуется в обеих руках
    e=[sym(1.9,1.9,-4.6,-3.2,"teal"), sym(1.1,1.1,-3.2,1.8,"wrap")]
    e += [sym(4.8,1.2,1.8,2.8,"gold"), sym(1.8,1.8,2.8,3.5,"teal"), sym(0.9,1.3,2.2,4.4,"gold",-2.5), sym(0.9,1.3,2.2,4.4,"gold",2.5)]
    for y in (-2.6,-1.2,0.2): e.append(sym(1.4,1.4,y,y+0.35,"red"))
    for side in (-1,1):
        e.append(box(8+side*2.3-0.45,2.6,7.4,8+side*2.3+0.45,5.0,8.6,"dark",("z",side*22.5,(8+side*2.3,2.6,8))))
    cv=[0,0.15,0.45,0.9]; y=3.5
    for dx in cv:
        e += [sym(2.0,0.55,y,y+2.6,"steel",-dx), sym(0.5,0.7,y,y+2.6,"edge",-0.85-dx), sym(0.4,0.7,y,y+2.6,"dark",0.8-dx)]
        y += 2.6
    e += [sym(1.6,0.5,13.9,15.0,"edge",-1.0), sym(0.8,0.4,15.0,16.0,"edge",-1.4)]
    return e
SWORDS={"katana":katana,"shortsword":shortsword,"longsword":longsword,"zangetsu":zangetsu,"rapier":rapier,"twinblades":twinblades}
EXTRA_MODELS={"katana_sheathed":katana_sheathed,"katana_scabbard":katana_scabbard}
GRIP_Y={"katana":0.7,"shortsword":0.0,"longsword":-7.0,"zangetsu":-9.5,"rapier":1.0,"twinblades":-1.0}
HAND_SCALE={"katana":0.85,"shortsword":0.85,"longsword":0.72,"zangetsu":0.72,"rapier":0.85,"twinblades":0.85}
FIRST_SCALE={"katana":0.6,"shortsword":0.6,"longsword":0.5,"zangetsu":0.5,"rapier":0.6,"twinblades":0.6}

def ymax_of(els): return max(e["to"][1] for e in els), min(e["from"][1] for e in els)
def Rxyz(rx,ry,rz):
    def r(ax,d):
        a=math.radians(d); c,s=math.cos(a),math.sin(a)
        return {"x":np.array([[1,0,0],[0,c,-s],[0,s,c]]),"y":np.array([[c,0,s],[0,1,0],[-s,0,c]]),"z":np.array([[c,-s,0],[s,c,0],[0,0,1]])}[ax]
    return r("x",rx)@r("y",ry)@r("z",rz)
def aligned_t(rot,s,gy,ref_rot,ref_t,ref_s):
    """Подбирает translation так, чтобы центр рукояти попадал в ту же точку ладони, что у эталона."""
    h0=np.array(ref_t)/16+Rxyz(*ref_rot)@(np.array([0,-8,0])*ref_s)/16
    return list(np.round(16*h0-Rxyz(*rot)@(np.array([0,gy-8,0])*s),3))
def display(name, els):
    top,bot=ymax_of(els); L=top-bot; c=(top+bot)/2
    s=HAND_SCALE[name]; f=FIRST_SCALE[name]
    tr=aligned_t([0,-90,10],s,GRIP_Y[name],[0,-90,10],[0,4,0.5],0.85)
    tf=aligned_t([0,-90,-20],f,GRIP_Y[name],[0,-90,-20],[1.13,3.2,1.13],0.6)
    g=min(0.6,21/L); gt=round(-g*(c-8)*0.7071,3); ft=round(g*1.15,3)
    gs=0.5*36/L
    return {
     "thirdperson_righthand":{"rotation":[0,-90,10],"translation":tr,"scale":[s]*3},
     "thirdperson_lefthand":{"rotation":[0,90,-10],"translation":tr,"scale":[s]*3},
     "firstperson_righthand":{"rotation":[0,-90,-20],"translation":tf,"scale":[f]*3},
     "firstperson_lefthand":{"rotation":[0,90,20],"translation":tf,"scale":[f]*3},
     "gui":{"rotation":[0,0,-45],"translation":[gt,gt,0],"scale":[g]*3},
     "ground":{"rotation":[0,0,0],"translation":[0,2,0],"scale":[gs]*3},
     "fixed":{"rotation":[0,0,-45],"translation":[round(-ft*0+gt*1.1,3)]*2+[0],"scale":[g*1.1]*3}}

# ---------- анимации ----------
def k(t,r,l,body,w=0,w2=0): return {"t":t,"r":r,"l":l,"body":body,"w":w,"w2":w2}
def f(t,*v): return {"t":t,"v":list(v)}
def move(dur,hit,cancel,dmg,reach,arc,lunge,kb,trail,third,first,heavy=False,off=False,side=0.0,dual=False):
    return dict(duration=dur,hit=hit,cancel=cancel,damage=dmg,reach=reach,arc=arc,lunge=lunge,knockback=kb,
                trail=trail,third=third,first=first,heavy=heavy,off=off,side=side,dual=dual)
def slash(roll,a,b,r0=0.9,r1=2.6): return {"type":"arc","roll":roll,"from":a,"to":b,"r0":r0,"r1":r1}
def thrust(x,y,l=3.2): return {"type":"thrust","x":x,"y":y,"len":l}
NOTRAIL={"type":"none"}
Z=[0,0,0,0,0,0]
def fp(dur,hit,wind,end): return [f(0,*Z),f(max(1,hit-2),*wind),f(hit+1,*end),f(int(dur*0.75),*[v*0.8 for v in end]),f(dur,*Z)]
def tp(dur,hit,guard,wind,end,ww=10,we=-45,ww2=0,we2=0):
    gw=guard[3] if len(guard)>3 else 0; gw2=guard[4] if len(guard)>4 else 0
    return [k(0,*guard[:3],gw,gw2),k(max(1,hit-2),*wind,ww,ww2),k(hit+1,*end,we,we2),k(int(dur*0.75),*end,we,we2),k(dur,*guard[:3],gw,gw2)]
def pose(r,l,body,w=0,w2=0): return {"t":0,"r":r,"l":l,"body":body,"w":w,"w2":w2}
def parry_move(dur,guard,P,pw,first):
    gw=guard[3] if len(guard)>3 else 0
    third=[k(0,*guard[:3],gw),k(2,*P,pw),k(dur-5,*P,pw),k(dur,*guard[:3],gw)]
    fr=[f(0,*Z),f(2,*first),f(dur-5,*first),f(dur,*Z)]
    return move(dur,2,dur-3,0,0,0,0,0,NOTRAIL,third,fr)
def mir(v): return [v[0],-v[1],-v[2]]
def mirror_move(m):
    t=json.loads(json.dumps(m))
    t["third"]=[{"t":p["t"],"r":mir(p["l"]),"l":mir(p["r"]),"body":-p["body"],"w":p["w2"],"w2":p["w"]} for p in m["third"]]
    tr=t["trail"]
    if tr["type"]=="arc": tr["roll"]=180-tr["roll"]
    if tr["type"]=="thrust": tr["x"]=-tr["x"]
    t["off"]=not m["off"]; t["side"]=-m["side"]
    return t

def style(color,guard,combo,heavy,parry,carry,block=None,block_first=None):
    g=guard
    return {"color":color,"guard":{"t":0,"r":g[0],"l":g[1],"body":g[2],"w":g[3] if len(g)>3 else 0,"w2":g[4] if len(g)>4 else 0},
            "block":block,"blockFirst":block_first,"combo":combo,"heavy":heavy,"parry":parry,"carry":carry}
def carry_hand(): return {"mode":"hand","t":[0,0,0],"r":[],"s":1}
def R_(a,d): return {"a":a,"d":d}

def build_moves():
    # ---- катана (в ножнах на левом бедре) ----
    KG=([-45,-25,0],[-50,40,0],8)
    katana_s=style([90,190,255],KG,[
      move(14,6,10,0.95,3.2,130,0.25,0.3,slash(-25,100,-100), tp(14,6,KG,([-110,45,20],[-80,55,0],35),([-60,-65,0],[-55,0,0],-35)), fp(14,6,[0.25,0.15,0,-10,20,-55],[-0.75,-0.1,-0.15,-35,-25,75])),
      move(10,4,7,0.9,3.2,130,0.25,0.3,slash(25,-100,100), tp(10,4,KG,([-70,-65,0],[-60,0,0],-40),([-100,55,30],[-60,30,0],40)), fp(10,4,[-0.6,-0.05,0,-25,-15,70],[0.35,0.2,-0.15,-20,20,-65])),
      move(16,7,13,1.5,3.6,100,0.6,0.7,slash(-90,110,-60,1.0,3.0), tp(16,7,KG,([-190,-10,0],[-185,25,0],10),([-30,-15,0],[-35,30,0],-5)), fp(16,7,[-0.3,0.45,0.1,30,0,-5],[-0.45,-0.35,-0.3,-95,0,10])),
    ], move(22,11,20,2.2,4.0,200,0.9,1.0,slash(-5,170,-170,1.0,3.4), tp(22,11,KG,([-80,75,30],[-70,75,0],70),([-85,-75,0],[-70,-30,0],-70)), fp(22,11,[0.3,-0.05,0.1,-60,35,-80],[-0.95,0,-0.25,-75,-35,85]),True),
      parry_move(15,KG,([-125,-35,30],[-50,40,0],10),0,[-0.3,0.3,-0.15,-35,25,35]),
      {"mode":"hip","t":[5.6,10.5,-1.6],"r":[R_("x",-10),R_("z",90),R_("x",-90)],"s":0.5})

    # ---- короткий меч (одноручный) ----
    SG=([-50,-20,0],[-40,35,0],5)
    short_s=style([120,255,170],SG,[
      move(8,3,6,0.8,3.0,120,0.25,0.3,slash(-20,95,-95), tp(8,3,SG,([-105,35,25],[-40,35,0],25),([-60,-60,0],[-40,35,0],-30)), fp(8,3,[0.25,0.1,0,-10,18,-50],[-0.7,-0.08,-0.15,-30,-22,70])),
      move(8,3,6,0.85,3.0,120,0.25,0.3,slash(20,-95,95), tp(8,3,SG,([-65,-60,0],[-40,35,0],-30),([-95,55,25],[-40,35,0],35)), fp(8,3,[-0.55,-0.05,0,-25,-15,65],[0.3,0.2,-0.15,-20,20,-60])),
      move(13,6,10,1.3,3.2,90,0.55,0.8,slash(-88,120,-60,1.0,2.9), tp(13,6,SG,([-185,-10,0],[-40,35,0],8),([-35,-15,0],[-40,35,0],-5)), fp(13,6,[-0.3,0.45,0.1,30,0,-5],[-0.45,-0.35,-0.3,-95,0,10])),
    ], move(18,9,16,2.0,3.4,150,0.9,1.1,slash(-35,150,-130,1.0,3.2), tp(18,9,SG,([-75,70,25],[-40,-30,0],60),([-85,-70,0],[-60,40,0],-55)), fp(18,9,[0.3,0,0.1,-55,30,-70],[-0.9,0,-0.25,-70,-30,80]),True),
      parry_move(14,SG,([-105,-40,25],[-40,35,0],5),0,[-0.3,0.3,-0.15,-30,25,30]),
      carry_hand())

    # ---- длинный меч (двуручный; блок на ПКМ, спина) ----
    LG=([-55,-30,0],[-60,45,0],10)
    long_s=style([255,190,70],LG,[
      move(18,8,14,1.2,4.2,150,0.2,0.8,slash(-40,115,-100,1.1,3.6), tp(18,8,LG,([-165,25,25],[-155,55,0],35),([-40,-55,0],[-45,10,0],-35)), fp(18,8,[0.2,0.35,0,20,15,-40],[-0.8,-0.3,-0.2,-60,-20,60])),
      move(18,8,14,1.25,4.2,170,0.2,0.8,slash(10,-120,110,1.1,3.6), tp(18,8,LG,([-75,-75,0],[-70,-15,0],-55),([-90,60,20],[-80,50,0],50)), fp(18,8,[-0.65,0,0,-55,-25,80],[0.35,0.1,-0.15,-50,30,-75])),
      move(26,13,22,2.2,4.6,100,0.55,1.4,slash(-88,140,-65,1.2,4.0), tp(26,13,LG,([-200,-10,0],[-195,30,0],0),([-20,-15,0],[-25,30,0],0)), fp(26,13,[-0.35,0.55,0.15,45,0,0],[-0.45,-0.45,-0.35,-105,0,5])),
    ], move(34,18,31,3.2,4.8,360,0.3,1.8,slash(0,200,-200,1.1,4.2), tp(34,18,LG,([-90,70,30],[-80,75,0],80),([-90,-70,0],[-80,-25,0],-80)), fp(34,18,[0.35,0,0.15,-70,45,-85],[-1.0,0,-0.2,-80,-45,90]),True),
      None,
      {"mode":"back","t":[0,4.2,3.6],"r":[R_("z",-32)],"s":0.5},
      block=pose([-100,-18,10],[-100,28,-5],0), block_first=[-0.12,0.32,-0.1,-20,20,12])
    # Zangetsu — отдельный двуручный стиль с тем же набором базовых приёмов.
    zangetsu_s=json.loads(json.dumps(long_s))

    # ---- рапира ----
    RG=([-70,-10,0],[25,0,-35],35,-50)
    def stab(dur,hit,x,y,dmg,lunge,ry=0):
        return move(dur,hit,dur-2,dmg,4.0,40,lunge,0.2,thrust(x,y), tp(dur,hit,RG,([-35,15,15],[10,0,-30],55),([-92+y*25,-20+ry,0],[55,0,-45],5),-70,-88), fp(dur,hit,[0.1,-0.05,0.3,-65,5,-10],[-0.4+x*0.3,0.12+y*0.2,-0.75,-88,6,8]))
    rapier_s=style([255,70,110],RG,[stab(8,3,0.0,0.0,0.6,0.2), stab(8,3,0.25,0.2,0.65,0.2,8),
      stab(9,4,-0.2,-0.25,0.75,0.3,-8),
      move(16,7,13,1.3,3.6,110,0.5,0.5,slash(35,-100,100), tp(16,7,RG,([-60,-70,0],[10,0,-30],-20),([-105,55,20],[45,0,-50],45)), fp(16,7,[-0.55,-0.1,0,-30,-20,65],[0.3,0.3,-0.2,-20,20,-60]))],
      move(20,10,18,2.1,5.0,35,1.3,0.9,thrust(0,0,4.8), tp(20,10,RG,([-20,20,20],[-20,0,-40],65),([-95,-15,0],[75,0,-55],-5),-75,-90), fp(20,10,[0.2,-0.1,0.45,-60,10,-20],[-0.45,0.15,-1.1,-90,5,10]),True),
      parry_move(14,RG,([-85,-50,10],[25,0,-35],35),-25,[-0.25,0.28,-0.2,-30,30,25]),
      carry_hand())

    # ---- парные клинки ----
    # Нейтральная стойка держит клинки разнесёнными по сторонам корпуса.
    # Скрещивание остаётся только в отдельной защитной/парирующей позе.
    TG=([-24,-58,-26],[-24,58,26],0,0,0)
    LGd=[-10,30,12]
    m1=move(7,3,5,0.5,2.8,120,0.2,0.2,slash(-30,100,-100,0.7,2.2), tp(7,3,TG,([-115,35,25],LGd,25),([-65,-60,0],LGd,-25),15,-40), fp(7,3,[0.25,0.15,0,-10,20,-55],[-0.75,-0.1,-0.15,-35,-25,75]), side=0.3)
    m3=move(7,3,5,0.55,2.8,120,0.2,0.2,slash(10,-110,100,0.7,2.2), tp(7,3,TG,([-85,-70,0],LGd,-30),([-95,50,20],LGd,30),-10,25), fp(7,3,[-0.6,-0.05,0,-25,-15,70],[0.35,0.2,-0.15,-20,20,-65]), side=0.3)
    m5=move(12,6,9,0.9,3.2,140,0.5,0.6,slash(-40,110,-60,0.8,2.6), tp(12,6,TG,([-128,-58,-28],[-128,58,28],8),([-42,-62,-22],[-42,62,22],-4),-12,-12,-12,-12), fp(12,6,[-0.2,0.3,0.1,20,0,-30],[-0.5,-0.2,-0.3,-70,10,40]), side=0.2, dual=True)
    twin_h=move(20,9,18,1.6,3.0,360,0.3,1.0,slash(0,200,-200,0.8,3.0), tp(20,9,TG,([-82,-24,-12],[-82,24,12],-28),([-78,-62,-18],[-78,62,18],28),-10,-10,-10,-10), fp(20,9,[0.3,0,0.1,-20,30,-60],[-0.5,0,-0.3,-30,-40,60]),True,dual=True)
    TP=([-95,-35,10],[-95,35,-10],0)
    twin_s=style([60,235,200],TG,[m1,mirror_move(m1),m3,mirror_move(m3),m5],twin_h,
      parry_move(13,TG,TP,0,[-0.25,0.3,-0.2,-30,25,25]), carry_hand())
    styles = {"katana":katana_s,"shortsword":short_s,"longsword":long_s,"zangetsu":zangetsu_s,"rapier":rapier_s,"twinblades":twin_s}
    for name, base in styles.items():
        if name != "twinblades":
            base["oneHanded"] = _grip_variant(base, name, False)
            base["twoHanded"] = _grip_variant(base, name, True)
    return styles




def _grip_variant(base, name, two_handed):
    """Create distinct original one-/two-handed attack choreography and balance data."""
    result = json.loads(json.dumps(base))
    tempo = {
        "katana": (0.88, 1.10), "shortsword": (0.91, 1.10),
        "longsword": (1.20, 1.00), "zangetsu": (1.27, 1.00),
        "rapier": (0.98, 1.08)
    }[name][1 if two_handed else 0]
    damage = {
        "katana": (1.00, 1.08), "shortsword": (0.92, 1.10),
        "longsword": (0.90, 1.00), "zangetsu": (0.90, 1.00),
        "rapier": (1.00, 1.08)
    }[name][1 if two_handed else 0]
    free_hand = {
        # Катана: левая кисть лежит на сая у левого бедра.
        # Одноручные короткий и тяжёлый клинки: свободная рука спокойно опущена.
        "katana": [-24, -18, -32], "shortsword": [0, 0, 0],
        "longsword": [0, 0, 0], "zangetsu": [0, 0, 0],
        "rapier": [24, 4, -38]
    }[name]

    def support(main):
        return [round(main[0] * 0.88 - 7, 2),
                round(main[1] * 0.34 + 22, 2),
                round(-main[2] * 0.76 + 4, 2)]

    def pose_variant(p, moving=False):
        p["r"] = list(p["r"])
        if two_handed:
            p["l"] = support(p["r"])
            p["w2"] = round(float(p.get("w", 0)) * 0.52 + 4, 2)
            p["body"] = round(float(p["body"]) * (0.95 if name == "rapier" else 1.08), 2)
        else:
            if moving:
                # The free arm counterbalances the sword arm through the whole
                # swing instead of staying frozen at the idle pose.
                main = p["r"]
                p["l"] = [round(main[0] * 0.42 - 12, 2),
                          round(-main[1] * 0.30 + 8, 2),
                          round(-main[2] * 0.52 + 7, 2)]
            else:
                p["l"] = list(free_hand)
            p["w2"] = 0
            if name in ("longsword", "zangetsu"):
                p["r"] = [round(v * 1.08, 2) for v in p["r"]]
                p["body"] = round(float(p["body"]) * 0.82, 2)
        return p

    result["guard"] = pose_variant(result["guard"])
    if two_handed:
        if result.get("block") is None:
            result["block"] = json.loads(json.dumps(result["guard"]))
            result["block"]["r"] = [result["block"]["r"][0] - 22,
                                     result["block"]["r"][1],
                                     result["block"]["r"][2] - 10]
            result["block"]["l"] = [result["block"]["l"][0] - 18,
                                     result["block"]["l"][1],
                                     result["block"]["l"][2] + 8]
        else:
            result["block"] = pose_variant(result["block"])
        result["blockFirst"] = result.get("blockFirst") or [-0.10, 0.25, -0.12, -24, 16, 10]
        result["parry"] = None
    else:
        result["block"] = None
        result["blockFirst"] = None
        if result.get("parry") is None:
            g = result["guard"]
            guard_tuple = (g["r"], g["l"], g["body"], g.get("w", 0), g.get("w2", 0))
            result["parry"] = parry_move(15, guard_tuple,
                ([-118, -34, 24], list(free_hand), 8), 0,
                [-0.28, 0.30, -0.16, -32, 24, 30])

    def tune(move_data):
        if move_data is None:
            return None
        move_data["duration"] = max(4, round(move_data["duration"] * tempo))
        move_data["hit"] = max(2, round(move_data["hit"] * tempo))
        move_data["cancel"] = max(move_data["hit"] + 1, round(move_data["cancel"] * tempo))
        move_data["damage"] = round(move_data["damage"] * damage, 3)
        for p in move_data["third"]:
            p["t"] = round(p["t"] * tempo, 3)
            pose_variant(p, moving=True)
        for frame in move_data["first"]:
            frame["t"] = round(frame["t"] * tempo, 3)
            v = frame["v"]
            if two_handed:
                v[0] = round(v[0] + 0.035, 3)
                v[1] = round(v[1] - 0.025, 3)
                v[2] = round(v[2] - 0.10, 3)
                v[5] = round(v[5] * 0.88, 3)
            elif name in ("longsword", "zangetsu"):
                v[2] = round(v[2] - 0.035, 3)
        return move_data

    result["combo"] = [tune(m) for m in result["combo"]]
    result["heavy"] = tune(result.get("heavy"))
    result["parry"] = tune(result.get("parry"))
    return result


# ---------- PAL animations ----------
# The JSON layout follows Bedrock/Blockbench animation keys; PAL resolves every
# named clip under assets/bladecraft/player_animations, regardless of source filename.
def _pal_time(value):
    text = f"{float(value):.4f}".rstrip("0").rstrip(".")
    return text if text else "0"

def _pal_mirror_rotation(value):
    return [round(float(value[0]), 3), round(-float(value[1]), 3), round(-float(value[2]), 3)]

def _pal_mirror_frames(frames):
    swap = {
        "right_arm": "left_arm", "left_arm": "right_arm",
        "right_item": "left_item", "left_item": "right_item",
        "right_leg": "left_leg", "left_leg": "right_leg",
        "bladecraft_right_weapon": "bladecraft_left_weapon",
        "bladecraft_left_weapon": "bladecraft_right_weapon"
    }
    mirrored = []
    for time, source in frames:
        target = {}
        for bone, channels in source.items():
            dest_bone = swap.get(bone, bone)
            dest_channels = {}
            for channel, values in channels.items():
                if channel.endswith("_mode"):
                    dest_channels[channel] = values
                elif channel == "rotation":
                    dest_channels[channel] = _pal_mirror_rotation(values)
                elif channel == "position":
                    dest_channels[channel] = [-round(float(values[0]), 3), round(float(values[1]), 3), round(float(values[2]), 3)]
                else:
                    dest_channels[channel] = values
            target[dest_bone] = dest_channels
        mirrored.append((time, target))
    return mirrored

def _pal_pack_clip(length, frames):
    bones = {}
    bone_names = {bone for _, frame in frames for bone in frame}
    for bone in sorted(bone_names):
        channels = {}
        for channel in ("rotation", "position", "scale"):
            samples = []
            for time, frame in frames:
                if bone not in frame or channel not in frame[bone]:
                    continue
                value = frame[bone][channel]
                mode = frame[bone].get(channel + "_mode", "catmullrom")
                samples.append((_pal_time(time), {
                    "post": [round(float(v), 3) for v in value],
                    "lerp_mode": mode
                }))
            if samples:
                channels[channel] = {key: value for key, value in samples}
        if channels:
            bones[bone] = channels
    return {"animation_length": round(float(length), 4), "loop": False, "bones": bones}


def _pal_clamp(value, low, high):
    return round(max(low, min(high, float(value))), 3)

def _pal_weapon_follow(frames, animation_name):
    """Drive the held model itself through the swing, independently of the arm."""
    if not frames:
        return frames
    style_name = next((name for name in SWORDS if animation_name == name or animation_name.startswith(name + "_")), "")
    # Heavy blades remain rigidly attached to the hand bone. Their separate PAL pivot
    # caused visible drift/floating during large two-handed swings.
    if style_name in ("longsword", "zangetsu", "twinblades"):
        return frames
    strength = {
        "katana": 0.34, "shortsword": 0.30, "longsword": 0.37,
        "zangetsu": 0.43, "rapier": 0.29, "twinblades": 0.35
    }.get(style_name, 0.32)
    reach = {
        "katana": 7.5, "shortsword": 6.8, "longsword": 8.5,
        "zangetsu": 10.0, "rapier": 13.0, "twinblades": 8.0
    }.get(style_name, 7.5)
    is_rapier = style_name == "rapier"
    is_zangetsu = style_name == "zangetsu"
    is_twin = style_name == "twinblades"

    first = frames[0][1]
    base = {}
    for side in ("right", "left"):
        base[side] = list(first.get(side + "_arm", {}).get("rotation", [0.0, 0.0, 0.0]))

    result = []
    for time, source in frames:
        frame = json.loads(json.dumps(source))
        for side in ("right", "left"):
            arm_rotation = frame.get(side + "_arm", {}).get("rotation", base[side])
            delta = [float(arm_rotation[i]) - float(base[side][i]) for i in range(3)]
            wrist = frame.get(side + "_item", {}).get("rotation", [0.0, 0.0, 0.0])

            # Normalize real arm travel into a full-strength weapon pivot.
            movement = min(1.0, (
                abs(delta[0]) * 0.78 +
                abs(delta[1]) * 0.68 +
                abs(delta[2]) * 0.65
            ) / 78.0)
            rotation = [
                _pal_clamp(delta[0] * strength * 0.62 + float(wrist[0]) * 0.72, -58, 58),
                _pal_clamp(delta[1] * strength * 0.58 + float(wrist[1]) * 0.42, -48, 48),
                _pal_clamp(delta[2] * strength * 0.76 + float(wrist[2]) * 0.58, -54, 54)
            ]
            pos_x = _pal_clamp(-delta[1] * 0.038, -4.0, 4.0)
            pos_y = _pal_clamp(delta[0] * 0.019, -3.2, 3.2)
            forward = movement
            if is_rapier:
                # A clear, long point-first lunge rather than a wrist-only flick.
                forward = min(1.0, (
                    abs(delta[0]) * 0.92 +
                    abs(delta[1]) * 0.46 +
                    abs(delta[2]) * 0.30
                ) / 68.0)
            pos_z = -reach * forward
            if is_zangetsu:
                # The unusually heavy cleaver pushes farther and dips through contact.
                pos_z = -10.0 * forward
                pos_y += 2.2 * movement
            elif is_twin:
                pos_z = -8.0 * forward

            frame["bladecraft_" + side + "_weapon"] = {
                "rotation": rotation,
                "position": [
                    _pal_clamp(pos_x, -4.0, 4.0),
                    _pal_clamp(pos_y, -3.5, 3.5),
                    _pal_clamp(pos_z, -13.0, 0.0)
                ]
            }
        # The prop uses its own pivot; do not stack PAL's generic item wrist channel.
        frame.pop("right_item", None)
        frame.pop("left_item", None)
        result.append((time, frame))
    return result

def _pal_add_pair(animations, name, length, frames):
    frames = _pal_weapon_follow(frames, name)
    animations[name] = _pal_pack_clip(length, frames)
    animations[name + "_left"] = _pal_pack_clip(length, _pal_mirror_frames(frames))

def _pal_add_raw_pair(animations, name, length, frames, loop=False):
    clip = _pal_pack_clip(length, frames)
    clip["loop"] = loop
    mirror = _pal_pack_clip(length, _pal_mirror_frames(frames))
    mirror["loop"] = loop
    animations[name] = clip
    animations[name + "_left"] = mirror


def _pal_weapon_key(time, rotation, position=(0,0,0), scale=(1,1,1),
                    right_arm=(-55,-30,0), left_arm=(-60,45,0),
                    torso=(0,8,0), body_pos=(0,0,0),
                    right_leg=(0,0,0), left_leg=(0,0,0)):
    return (time, {
        "bladecraft_right_weapon": {
            "rotation": list(rotation),
            "position": list(position),
            "scale": list(scale)
        },
        "right_arm": {"rotation": list(right_arm)},
        "left_arm": {"rotation": list(left_arm)},
        "torso": {"rotation": list(torso)},
        "body": {"position": list(body_pos)},
        "right_leg": {"rotation": list(right_leg)},
        "left_leg": {"rotation": list(left_leg)}
    })

def _pal_move_frames(move, step_sign=1):
    frames = []
    duration = max(1.0, float(move["duration"]))
    keys = move["third"]
    initial_r, initial_l = keys[0]["r"], keys[0]["l"]
    hit_u = max(0.18, min(0.82, float(move["hit"]) / duration))
    for pose in keys:
        time = float(pose["t"])
        u = max(0.0, min(1.0, time / duration))
        if u <= hit_u:
            support = math.sin((u / hit_u) * math.pi * 0.5)
        else:
            support = math.cos(((u - hit_u) / max(0.001, 1.0 - hit_u)) * math.pi * 0.5)
        r, l = pose["r"], pose["l"]
        body_yaw = float(pose.get("body", 0))
        main_wrist, off_wrist = float(pose.get("w", 0)), float(pose.get("w2", 0))
        drive = min(1.0, (abs(r[0] - initial_r[0]) + abs(l[0] - initial_l[0])) / 210.0)
        # Lead foot drives into contact; the rear leg counterbalances and returns.
        stride = (18.0 + 5.0 * drive) * support * (1 if step_sign >= 0 else -1)
        rear = -stride * 0.68
        frames.append((time / 20.0, {
            "body": {"position": [0, -0.68 * support, 0.62 * step_sign * support]},
            "torso": {"rotation": [0, body_yaw, 0]},
            "head": {"rotation": [0, -body_yaw * 0.16, 0]},
            "right_arm": {"rotation": r},
            "left_arm": {"rotation": l},
            "right_item": {"rotation": [main_wrist, 0, 0]},
            "left_item": {"rotation": [off_wrist, 0, 0]},
            "right_leg": {"rotation": [stride, 0, -5.0 * support * step_sign]},
            "left_leg": {"rotation": [rear, 0, 4.0 * support * step_sign]}
        }))
    return frames

def _pal_pose(time, right_arm, left_arm, torso=(0, 0, 0), head=(0, 0, 0),
              right_item=(0, 0, 0), left_item=(0, 0, 0),
              body_pos=(0, 0, 0), right_leg=(0, 0, 0), left_leg=(0, 0, 0)):
    return (time, {
        "body": {"position": list(body_pos)},
        "torso": {"rotation": list(torso)},
        "head": {"rotation": list(head)},
        "right_arm": {"rotation": list(right_arm)},
        "left_arm": {"rotation": list(left_arm)},
        "right_item": {"rotation": list(right_item)},
        "left_item": {"rotation": list(left_item)},
        "right_leg": {"rotation": list(right_leg)},
        "left_leg": {"rotation": list(left_leg)}
    })

def _pal_footwork(frames, length, step_sign=1, intensity=1.0):
    # Add a planted stance transfer to manually authored draw/sheathe choreography.
    result = []
    peak = 0.42
    for time, source in frames:
        u = max(0.0, min(1.0, float(time) / max(0.001, float(length))))
        drive = math.sin((u / peak) * math.pi * 0.5) if u <= peak else math.cos(((u - peak) / (1.0 - peak)) * math.pi * 0.5)
        pose = json.loads(json.dumps(source))
        body = pose.setdefault("body", {})
        pos = body.setdefault("position", [0.0, 0.0, 0.0])
        pos[1] = round(float(pos[1]) - 0.36 * intensity * drive, 3)
        pos[2] = round(float(pos[2]) + 0.10 * step_sign * intensity * drive, 3)
        right = pose.setdefault("right_leg", {}).setdefault("rotation", [0.0, 0.0, 0.0])
        left = pose.setdefault("left_leg", {}).setdefault("rotation", [0.0, 0.0, 0.0])
        right[0] = round(float(right[0]) + step_sign * 19.0 * intensity * drive, 3)
        right[2] = round(float(right[2]) - step_sign * 5.0 * intensity * drive, 3)
        left[0] = round(float(left[0]) - step_sign * 13.0 * intensity * drive, 3)
        left[2] = round(float(left[2]) + step_sign * 4.0 * intensity * drive, 3)
        result.append((time, pose))
    return result


def _pal_iai_draw_combo():
    # 14 ticks total; server damage is scheduled on tick 6, exactly at the draw-cut contact.
    return [
        _pal_pose(0.00, (0,0,0), (0,0,0)),
        _pal_pose(0.06, (-30,-15,-22), (-12,18,12), (-3,-4,0), (0,-2,0), (0,0,-4), (0,0,0), (0,-0.2,0)),
        _pal_pose(0.13, (-58,-27,-42), (-24,32,28), (-6,-12,-2), (2,2,0), (0,0,-12), (0,0,-5), (0,-0.6,0), (2,0,-2), (-2,0,2)),
        _pal_pose(0.20, (-108,-22,-38), (-36,40,30), (-9,-20,2), (4,5,0), (0,0,-30), (0,0,-10), (0,-0.5,0), (5,0,-4), (-4,0,4)),
        _pal_pose(0.265, (-145,-8,-18), (-46,36,22), (-8,8,2), (-2,-3,0), (0,0,-12), (0,0,-4), (0,0,-0.3), (6,0,-5), (-5,0,5)),
        _pal_pose(0.30, (12,6,15), (-45,26,10), (14,18,4), (8,-8,0), (0,0,82), (0,0,12), (0,0.6,-1.2), (-8,0,5), (8,0,-5)),
        _pal_pose(0.40, (28,20,20), (-25,12,8), (10,8,2), (6,-4,0), (0,0,40), (0,0,4), (0,0.2,-0.5), (-5,0,3), (5,0,-3)),
        _pal_pose(0.53, (-42,-18,-10), (-44,34,8), (2,3,0), (0,0,0), (0,0,8), (0,0,0)),
        _pal_pose(0.70, (-45,-25,0), (-50,40,0), (0,8,0))
    ]

def _pal_iai_heavy():
    return [
        _pal_pose(0.00, (0,0,0), (0,0,0)),
        _pal_pose(0.08, (-28,-14,-20), (-14,18,12), (-2,-4,0), (0,-2,0)),
        _pal_pose(0.20, (-58,-26,-40), (-26,32,28), (-6,-12,-2), (2,2,0), (0,0,-10), (0,0,-4), (0,-0.6,0)),
        _pal_pose(0.32, (-102,-22,-36), (-40,38,30), (-10,-18,0), (4,4,0), (0,0,-28), (0,0,-8), (0,-0.4,0)),
        _pal_pose(0.43, (-155,-10,-20), (-55,32,18), (-14,10,4), (-4,-4,0), (0,0,-8), (0,0,-4), (0,0.3,0)),
        _pal_pose(0.55, (28,8,20), (22,20,12), (24,15,8), (10,-8,0), (0,0,128), (0,0,18), (0,0.9,-1.4), (-10,0,6), (9,0,-6)),
        _pal_pose(0.70, (42,15,18), (18,16,8), (15,8,3), (5,-4,0), (0,0,62), (0,0,8), (0,0.3,-0.5)),
        _pal_pose(0.88, (-25,-12,-8), (-35,28,8), (4,3,0), (0,0,0), (0,0,12), (0,0,0)),
        _pal_pose(1.10, (-45,-25,0), (-50,40,0), (0,8,0))
    ]

def _pal_iai_parry():
    return [
        _pal_pose(0.00, (0,0,0), (0,0,0)),
        _pal_pose(0.08, (-32,-18,-25), (-14,20,14), (-4,-6,0), (0,-2,0)),
        _pal_pose(0.18, (-70,-25,-42), (-32,35,28), (-8,-14,0), (2,2,0), (0,0,-14), (0,0,-6)),
        _pal_pose(0.28, (-108,-6,-20), (-55,36,16), (-10,8,2), (-2,-2,0), (0,0,12), (0,0,0)),
        _pal_pose(0.38, (-68,-18,-12), (-48,32,8), (0,8,0), (0,0,0), (0,0,0), (0,0,0)),
        _pal_pose(0.75, (-68,-18,-12), (-48,32,8), (0,8,0), (0,0,0), (0,0,0), (0,0,0))
    ]

def _pal_katana_sheathe():
    return [
        _pal_pose(0.00, (-45,-25,0), (-50,40,0), (0,8,0)),
        _pal_pose(0.10, (-52,-30,-28), (-20,28,24), (-4,-8,0), (0,2,0), (0,0,-12), (0,0,-4)),
        _pal_pose(0.22, (-74,-34,-48), (-14,34,32), (-8,-14,-2), (2,4,0), (0,0,-42), (0,0,-10), (0,-0.4,0)),
        _pal_pose(0.36, (-82,-28,-55), (-18,34,34), (-10,-12,0), (3,4,0), (0,0,-78), (0,0,-8), (0,-0.5,0)),
        _pal_pose(0.50, (-35,-18,-24), (-16,20,16), (-4,-4,0), (0,0,0), (0,0,-25), (0,0,0)),
        _pal_pose(0.65, (0,0,0), (0,0,0))
    ]

def _pal_back_draw():
    return [
        _pal_pose(0.00, (0,0,0), (0,0,0)),
        _pal_pose(0.10, (-42,-20,-34), (-26,28,22), (-6,-8,0), (1,-2,0), (0,0,-8), (0,0,-4)),
        _pal_pose(0.24, (-86,-24,-34), (-72,28,22), (-10,-12,-2), (3,2,0), (0,0,-20), (0,0,-12), (0,-0.4,0)),
        _pal_pose(0.40, (-118,-12,-18), (-108,14,10), (-8,0,0), (0,0,0), (0,0,10), (0,0,8), (0,-0.2,0)),
        _pal_pose(0.56, (-55,-30,0), (-60,45,0), (0,10,0), (0,0,0)),
        _pal_pose(0.70, (-55,-30,0), (-60,45,0), (0,10,0))
    ]

def _pal_back_draw_combo():
    return [
        _pal_pose(0.00, (0,0,0), (0,0,0)),
        _pal_pose(0.08, (-42,-20,-34), (-26,28,22), (-6,-8,0), (1,-2,0)),
        _pal_pose(0.20, (-86,-24,-34), (-72,28,22), (-10,-12,-2), (3,2,0), (0,0,-20), (0,0,-12), (0,-0.4,0)),
        _pal_pose(0.32, (-135,-10,-18), (-108,14,10), (-12,-8,0), (0,0,0), (0,0,10), (0,0,8), (0,-0.2,0)),
        _pal_pose(0.40, (18,8,18), (12,14,8), (18,10,5), (8,-8,0), (0,0,112), (0,0,14), (0,0.7,-1.1), (-8,0,5), (8,0,-5)),
        _pal_pose(0.56, (36,16,18), (20,12,8), (10,6,2), (4,-4,0), (0,0,48), (0,0,6)),
        _pal_pose(0.74, (-20,-15,-8), (-38,30,6), (3,2,0), (0,0,0), (0,0,10), (0,0,0)),
        _pal_pose(0.90, (-55,-30,0), (-60,45,0), (0,10,0))
    ]

def _pal_back_draw_heavy():
    # 34 ticks total; the weighted downward impact lands on server tick 18 (0.90 s).
    return [
        _pal_pose(0.00, (0,0,0), (0,0,0)),
        _pal_pose(0.10, (-42,-20,-34), (-26,28,22), (-6,-8,0), (1,-2,0)),
        _pal_pose(0.26, (-86,-24,-34), (-72,28,22), (-10,-12,-2), (3,2,0), (0,0,-20), (0,0,-12), (0,-0.4,0)),
        _pal_pose(0.44, (-118,-16,-24), (-98,20,16), (-10,-8,0), (2,0,0), (0,0,8), (0,0,4)),
        _pal_pose(0.62, (-155,-10,-20), (-138,12,12), (-14,8,3), (-4,-4,0), (0,0,-8), (0,0,-4), (0,0.2,0)),
        _pal_pose(0.80, (-170,-8,-14), (-152,10,8), (-16,10,4), (-6,-4,0), (0,0,-4), (0,0,-2), (0,0.4,0)),
        _pal_pose(0.90, (34,8,22), (26,18,14), (28,15,8), (10,-8,0), (0,0,145), (0,0,22), (0,1.0,-1.6), (-12,0,7), (10,0,-7)),
        _pal_pose(1.08, (48,18,22), (24,16,10), (17,8,3), (5,-4,0), (0,0,70), (0,0,10), (0,0.3,-0.6)),
        _pal_pose(1.34, (-18,-14,-8), (-40,30,6), (4,3,0), (0,0,0), (0,0,12), (0,0,0)),
        _pal_pose(1.70, (-55,-30,0), (-60,45,0), (0,10,0))
    ]

def build_pal_animations(styles):
    animations = {}
    for style_name, style in styles.items():
        for index, move_data in enumerate(style["combo"]):
            frames = _pal_move_frames(move_data, 1 if index % 2 == 0 else -1)
            _pal_add_pair(animations, f"{style_name}_combo_{index}", move_data["duration"] / 20.0, frames)
        if style.get("heavy"):
            frames = _pal_move_frames(style["heavy"], 1)
            _pal_add_pair(animations, f"{style_name}_heavy", style["heavy"]["duration"] / 20.0, frames)
        if style.get("parry"):
            frames = _pal_move_frames(style["parry"], -1)
            _pal_add_pair(animations, f"{style_name}_parry", style["parry"]["duration"] / 20.0, frames)

    # Separate PAL attack clips for each stance; twin blades deliberately have no grip switch.
    for style_name, style in styles.items():
        if style_name == "twinblades":
            continue
        for grip_key, suffix in (("oneHanded", "1h"), ("twoHanded", "2h")):
            grip = style[grip_key]
            for index, move_data in enumerate(grip["combo"]):
                frames = _pal_move_frames(move_data, 1 if index % 2 == 0 else -1)
                _pal_add_pair(animations, f"{style_name}_{suffix}_combo_{index}",
                              move_data["duration"] / 20.0, frames)
            if grip.get("heavy"):
                frames = _pal_move_frames(grip["heavy"], 1)
                _pal_add_pair(animations, f"{style_name}_{suffix}_heavy",
                              grip["heavy"]["duration"] / 20.0, frames)
            if grip.get("parry"):
                frames = _pal_move_frames(grip["parry"], -1)
                _pal_add_pair(animations, f"{style_name}_{suffix}_parry",
                              grip["parry"]["duration"] / 20.0, frames)

            other = style["twoHanded" if grip_key == "oneHanded" else "oneHanded"]["guard"]
            target = grip["guard"]
            def blend(a, b, amount):
                return [round(float(x) + (float(y) - float(x)) * amount, 3) for x, y in zip(a, b)]
            change_frames = [
                (0.0, {"right_arm":{"rotation":other["r"]}, "left_arm":{"rotation":other["l"]},
                       "torso":{"rotation":[0, other["body"], 0]}}),
                (0.12, {"right_arm":{"rotation":blend(other["r"], target["r"], 0.55)},
                        "left_arm":{"rotation":blend(other["l"], target["l"], 0.55)},
                        "torso":{"rotation":[0, other["body"] + (target["body"]-other["body"])*0.55, 0]}}),
                (0.25, {"right_arm":{"rotation":target["r"]}, "left_arm":{"rotation":target["l"]},
                        "torso":{"rotation":[0, target["body"], 0]}})
            ]
            _pal_add_pair(animations, f"{style_name}_grip_{suffix}", 0.25, change_frames)

    # Direction-specific full-body PAL rolls replace the former RenderPlayerEvent transform.
    dodge_specs = {
        "forward": ("x", -1),
        "back": ("x", 1),
        "left": ("z", 1),
        "right": ("z", -1)
    }
    def _pal_mix_vector(a, b, amount):
        return [round(float(x) + (float(y) - float(x)) * amount, 3) for x, y in zip(a, b)]
    tuck_curve = [0.0, 0.30, 1.0, 1.0, 0.45, 0.0]
    roll_curve = [0, 35, 145, 255, 340, 360]
    roll_times = [0.0, 0.06, 0.16, 0.28, 0.40, 0.50]
    for style_name, style in styles.items():
        guard = style["guard"]
        for direction, (axis, sign) in dodge_specs.items():
            frames = []
            for time, angle, tuck in zip(roll_times, roll_curve, tuck_curve):
                rotation = [sign * angle, 0, 0] if axis == "x" else [0, 0, sign * angle]
                frames.append((time, {
                    "body": {"rotation": rotation, "position": [0, -0.8 * tuck, 0]},
                    "torso": {"rotation": _pal_mix_vector([0, guard["body"], 0], [-12, guard["body"], 0], tuck)},
                    "head": {"rotation": [0, -guard["body"] * 0.16, 0]},
                    "right_arm": {"rotation": _pal_mix_vector(guard["r"], [-78, 0, -28], tuck)},
                    "left_arm": {"rotation": _pal_mix_vector(guard["l"], [-78, 0, 28], tuck)},
                    "right_item": {"rotation": _pal_mix_vector([guard["w"], 0, 0], [0, 0, -12], tuck)},
                    "left_item": {"rotation": _pal_mix_vector([guard["w2"], 0, 0], [0, 0, 12], tuck)},
                    "right_leg": {"rotation": _pal_mix_vector([0, 0, 0], [72, 0, -16], tuck)},
                    "left_leg": {"rotation": _pal_mix_vector([0, 0, 0], [72, 0, 16], tuck)}
                }))
            _pal_add_pair(animations, f"{style_name}_dodge_{direction}", 0.50, frames)

    # Katana draw: left hand braces the saya, right hand takes the hilt, pulls the
    # blade clear, then the short iai cut lands on the server's tick-6 contact.
    _pal_add_pair(animations, "katana_draw_combo_0", 0.70, _pal_footwork(_pal_iai_draw_combo(), 0.70, 1, 1.0))
    _pal_add_pair(animations, "katana_draw_heavy", 1.10, _pal_footwork(_pal_iai_heavy(), 1.10, 1, 1.0))
    _pal_add_pair(animations, "katana_draw_parry", 0.75, _pal_footwork(_pal_iai_parry(), 0.75, -1, 0.7))

    # Alternate katana grip: the saya is still braced during extraction, then the
    # support hand joins the hilt before the two-handed cut reaches its contact frame.
    def _scale_pal_frames(frames, scale):
        return [(round(float(time) * scale, 4), frame) for time, frame in frames]

    def _two_hand_draw_frames(frames, style_name, handoff_time):
        result = []
        for time, source in frames:
            frame = json.loads(json.dumps(source))
            if time >= handoff_time:
                main = frame.get("right_arm", {}).get("rotation", [-55, -30, 0])
                frame["left_arm"] = {"rotation": [
                    round(main[0] * 0.88 - 7, 2),
                    round(main[1] * 0.34 + 22, 2),
                    round(-main[2] * 0.76 + 4, 2)
                ]}
            result.append((time, frame))
        return result

    def _one_hand_draw_frames(frames, style_name):
        result = []
        free_hand = styles[style_name]["oneHanded"]["guard"]["l"]
        for time, source in frames:
            frame = json.loads(json.dumps(source))
            frame["left_arm"] = {"rotation": list(free_hand)}
            result.append((time, frame))
        return result

    katana_2h_combo = _scale_pal_frames(_two_hand_draw_frames(_pal_iai_draw_combo(), "katana", 0.265), 1.10)
    _pal_add_pair(animations, "katana_2h_draw_combo_0", 0.70 * 1.10,
                  _pal_footwork(katana_2h_combo, 0.70 * 1.10, 1, 1.0))
    katana_2h_heavy = _scale_pal_frames(_two_hand_draw_frames(_pal_iai_heavy(), "katana", 0.43), 1.10)
    _pal_add_pair(animations, "katana_2h_draw_heavy", 1.10 * 1.10,
                  _pal_footwork(katana_2h_heavy, 1.10 * 1.10, 1, 1.0))
    katana_draw = [
        _pal_pose(0.00, (0,0,0), (0,0,0)),
        _pal_pose(0.10, (-35,-18,-25), (-14,24,20), (-3,-6,0), (0,-2,0), (0,0,-4), (0,0,-2)),
        _pal_pose(0.20, (-78,-24,-40), (-28,34,28), (-8,-13,-2), (2,2,0), (0,0,-18), (0,0,-8)),
        _pal_pose(0.34, (-115,-12,-24), (-46,34,20), (-9,-4,0), (1,0,0), (0,0,-28), (0,0,-10)),
        _pal_pose(0.45, (-62,-18,-12), (-48,30,8), (0,8,0), (0,0,0)),
        _pal_pose(0.56, (-45,-25,0), (-50,40,0), (0,8,0))
    ]
    _pal_add_pair(animations, "katana_draw", 0.56, _pal_footwork(katana_draw, 0.56, 1, 0.75))
    _pal_add_pair(animations, "katana_sheathe", 0.65, _pal_footwork(_pal_katana_sheathe(), 0.65, -1, 0.65))

    # Back-carried blades use a shoulder-led pull, weight transfer and controlled return.
    _pal_add_pair(animations, "longsword_draw", 0.70, _pal_footwork(_pal_back_draw(), 0.70, 1, 0.65))
    # The supplied Zangetsu draw is emitted as a dedicated animation resource.
    _pal_add_pair(animations, "longsword_draw_combo_0", 0.90, _pal_footwork(_pal_back_draw_combo(), 0.90, 1, 0.9))
    _pal_add_pair(animations, "zangetsu_draw_combo_0", 0.90, _pal_footwork(_pal_back_draw_combo(), 0.90, 1, 0.9))
    _pal_add_pair(animations, "longsword_draw_heavy", 1.70, _pal_footwork(_pal_back_draw_heavy(), 1.70, 1, 1.0))
    _pal_add_pair(animations, "zangetsu_draw_heavy", 1.70, _pal_footwork(_pal_back_draw_heavy(), 1.70, 1, 1.0))

    # One-handed greatsword draws keep the free hand clear instead of reusing
    # the original two-handed reach-back choreography.
    for style_name, tempo in (("longsword", 1.20), ("zangetsu", 1.27)):
        combo_draw = _scale_pal_frames(_one_hand_draw_frames(_pal_back_draw_combo(), style_name), tempo)
        _pal_add_pair(animations, f"{style_name}_1h_draw_combo_0", 0.90 * tempo,
                      _pal_footwork(combo_draw, 0.90 * tempo, 1, 0.9))
        heavy_draw = _scale_pal_frames(_one_hand_draw_frames(_pal_back_draw_heavy(), style_name), tempo)
        _pal_add_pair(animations, f"{style_name}_1h_draw_heavy", 1.70 * tempo,
                      _pal_footwork(heavy_draw, 1.70 * tempo, 1, 1.0))
    back_sheathe = [
        _pal_pose(0.00, (-55,-30,0), (-60,45,0), (0,10,0)),
        _pal_pose(0.16, (-92,-18,-20), (-72,32,18), (-8,-12,0), (2,3,0)),
        _pal_pose(0.34, (-125,-8,-34), (-95,18,26), (-12,-10,0), (3,2,0), (0,0,-12)),
        _pal_pose(0.52, (-70,-22,-24), (-55,35,18), (-4,-4,0), (0,0,0)),
        _pal_pose(0.70, (0,0,0), (0,0,0))
    ]
    _pal_add_pair(animations, "longsword_sheathe", 0.70, _pal_footwork(back_sheathe, 0.70, -1, 0.65))
    _pal_add_pair(animations, "zangetsu_sheathe", 0.70, _pal_footwork(back_sheathe, 0.70, -1, 0.65))

    # Six short and grounded techniques; no oversized blasts or custom VFX.
    techniques = {
        "katana_technique": (0.72, 1.0, [
            _pal_pose(0.00, (-45,-25,0), (-50,40,0), (0,8,0)),
            _pal_pose(0.08, (-34,-22,-28), (-16,28,23), (-4,-8,0), (0,-2,0), (0,0,-5), (0,0,-2)),
            _pal_pose(0.18, (-82,-20,-42), (-34,34,27), (-9,-14,-2), (2,2,0), (0,0,-20), (0,0,-8)),
            _pal_pose(0.29, (-132,-6,-22), (-48,34,18), (-12,-4,0), (1,0,0), (0,0,-10), (0,0,-4)),
            _pal_pose(0.35, (18,16,16), (-30,22,10), (14,16,3), (6,-6,0), (0,0,78), (0,0,10)),
            _pal_pose(0.48, (32,14,12), (-24,18,8), (8,6,1), (3,-2,0), (0,0,34), (0,0,4)),
            _pal_pose(0.60, (-40,-20,-6), (-48,34,2), (0,7,0)),
            _pal_pose(0.72, (-45,-25,0), (-50,40,0), (0,8,0))
        ]),
        "shortsword_technique": (0.62, 0.8, [
            _pal_pose(0.00, (-72,-35,-6), (-44,34,8), (0,-3,0)),
            _pal_pose(0.10, (-98,-24,-22), (-38,30,16), (-7,-9,0), (2,1,0)),
            _pal_pose(0.18, (-42,8,-14), (-62,34,18), (3,8,0), (2,-2,0), (0,0,12)),
            _pal_pose(0.25, (20,18,16), (-22,22,10), (10,15,2), (5,-5,0), (0,0,42)),
            _pal_pose(0.38, (24,14,12), (-16,18,8), (5,5,0), (2,-2,0), (0,0,18)),
            _pal_pose(0.50, (-55,-28,-4), (-42,32,5), (0,0,0)),
            _pal_pose(0.62, (-72,-35,-6), (-44,34,8), (0,-3,0))
        ]),
        "longsword_technique": (0.82, 0.9, [
            _pal_pose(0.00, (-88,-16,-5), (-82,18,5), (0,6,0)),
            _pal_pose(0.14, (-124,-28,-32), (-112,28,30), (-8,-12,0), (2,2,0)),
            _pal_pose(0.30, (-158,-16,-28), (-146,18,26), (-13,-8,2), (3,0,0)),
            _pal_pose(0.45, (12,16,22), (20,18,18), (18,15,4), (8,-6,0), (0,0,92), (0,0,14)),
            _pal_pose(0.58, (30,18,18), (26,20,15), (10,8,2), (4,-3,0), (0,0,54), (0,0,8)),
            _pal_pose(0.70, (-36,-16,-8), (-44,25,8), (2,3,0)),
            _pal_pose(0.82, (-88,-16,-5), (-82,18,5), (0,6,0))
        ]),
        "zangetsu_technique": (0.95, 1.0, [
            _pal_pose(0.00, (-84,-18,-8), (-88,18,8), (0,5,0)),
            _pal_pose(0.18, (-118,-32,-36), (-126,28,32), (-10,-14,0), (2,2,0), (0,0,-8)),
            _pal_pose(0.36, (-154,-20,-34), (-150,18,30), (-14,-10,3), (4,0,0)),
            _pal_pose(0.50, (26,18,24), (30,20,20), (22,18,5), (10,-8,0), (0,0,122), (0,0,18)),
            _pal_pose(0.64, (42,20,20), (38,18,18), (14,10,3), (5,-3,0), (0,0,72), (0,0,10)),
            _pal_pose(0.80, (-28,-14,-8), (-38,22,7), (3,3,0)),
            _pal_pose(0.95, (-84,-18,-8), (-88,18,8), (0,5,0))
        ]),
        "rapier_technique": (0.68, 0.85, [
            _pal_pose(0.00, (-78,-8,-2), (24,0,-35), (0,0,0)),
            _pal_pose(0.11, (-104,-10,-8), (30,2,-42), (-5,-4,0), (0,-2,0)),
            _pal_pose(0.20, (-122,-4,-4), (36,4,-48), (-9,-5,0), (3,-2,0), (0,0,4)),
            _pal_pose(0.25, (-28,0,0), (40,0,-52), (8,0,0), (7,0,0), (0,0,-6)),
            _pal_pose(0.36, (-20,0,0), (28,0,-42), (5,0,0), (4,0,0)),
            _pal_pose(0.52, (-68,-8,-2), (25,0,-36), (1,0,0)),
            _pal_pose(0.68, (-78,-8,-2), (24,0,-35), (0,0,0))
        ]),
        "twinblades_technique": (0.72, 0.9, [
            _pal_pose(0.00, (-72,-28,-18), (-70,28,18), (0,0,0)),
            _pal_pose(0.12, (-18,20,22), (-104,24,-28), (4,8,0), (2,-2,0), (0,0,30), (0,0,-18)),
            _pal_pose(0.25, (12,22,18), (-40,18,-8), (8,10,1), (4,-4,0), (0,0,18), (0,0,-5)),
            _pal_pose(0.35, (-104,-22,-26), (-22,-18,24), (-5,-7,0), (0,2,0), (0,0,-18), (0,0,30)),
            _pal_pose(0.48, (-34,-12,-8), (14,18,16), (5,6,0), (2,-3,0), (0,0,-5), (0,0,18)),
            _pal_pose(0.60, (-62,-25,-15), (-62,25,15), (0,0,0)),
            _pal_pose(0.72, (-72,-28,-18), (-70,28,18), (0,0,0))
        ])
    }
    for name, (length, intensity, frames) in techniques.items():
        _pal_add_pair(animations, name, length, _pal_footwork(frames, length, 1, intensity))

    return {"format_version": "1.8.0", "animations": animations}


def build_zangetsu_animation_pack():
    animations = {}
    idle = [
        _pal_weapon_key(0.0, (0,0,0)),
        _pal_weapon_key(0.5, (0,0,0.35), right_arm=(-54,-30,0), left_arm=(-59,45,0)),
        _pal_weapon_key(1.0, (0,0,0))
    ]
    _pal_add_raw_pair(animations, "zangetsu_idle", 1.0, idle, True)

    # Converted from zangetsu.draw. The 'blade' bone's subtle lag is folded
    # into the root Z rotation: the baked item model has no skeletal child mesh.
    draw = [
        _pal_weapon_key(0.0, (0,0,0), right_arm=(-55,-30,0), left_arm=(-60,45,0), torso=(0,8,0)),
        _pal_weapon_key(0.2, (-35,-30,14), right_arm=(-92,-20,-28), left_arm=(-38,28,18),
                        torso=(-6,-8,0), body_pos=(0,-0.35,0.15), right_leg=(14,0,-4), left_leg=(-9,0,3)),
        _pal_weapon_key(0.4, (-50,-60,28), (0,1.5,0), right_arm=(-128,-10,-42), left_arm=(-46,35,22),
                        torso=(-10,-12,-2), body_pos=(0,-0.6,0.25), right_leg=(20,0,-6), left_leg=(-13,0,4)),
        _pal_weapon_key(0.65, (25,55,-18), (0,0.5,-0.5), right_arm=(-20,18,24), left_arm=(-55,20,12),
                        torso=(5,28,0), body_pos=(0,-0.15,0.12), right_leg=(8,0,-3), left_leg=(-5,0,2)),
        _pal_weapon_key(0.75, (15,65,-20), right_arm=(-35,-2,18), left_arm=(-58,30,8),
                        torso=(3,18,0)),
        _pal_weapon_key(0.9, (4,58,-16), right_arm=(-55,-30,0), left_arm=(-60,45,0), torso=(0,8,0))
    ]
    _pal_add_raw_pair(animations, "zangetsu_draw", 0.9, draw)

    # Converted from zangetsu.bankai, retaining its timing and 1.08 scale pulse.
    bankai = [
        _pal_weapon_key(0.0, (4,58,-16), right_arm=(-55,-30,0), left_arm=(-60,45,0), torso=(0,8,0)),
        _pal_weapon_key(0.3, (0,20,0), right_arm=(-72,-18,-8), left_arm=(-70,35,12),
                        torso=(-4,-8,0), body_pos=(0,-0.2,0.1), right_leg=(7,0,-2), left_leg=(-4,0,2)),
        _pal_weapon_key(0.6, (0,0,0), right_arm=(-90,-8,-18), left_arm=(-78,25,15),
                        torso=(-6,-10,0), body_pos=(0,-0.35,0.16), right_leg=(11,0,-3), left_leg=(-7,0,3)),
        _pal_weapon_key(0.8, (0,0,12), scale=(1.08,1.08,1.08), right_arm=(-70,-14,-12),
                        left_arm=(-74,30,12), torso=(2,10,0), body_pos=(0,0.1,0)),
        _pal_weapon_key(1.0, (0,0,-6), right_arm=(-62,-24,-4), left_arm=(-65,38,5), torso=(1,7,0)),
        _pal_weapon_key(1.2, (0,0,0), right_arm=(-55,-30,0), left_arm=(-60,45,0), torso=(0,8,0))
    ]
    _pal_add_raw_pair(animations, "zangetsu_bankai", 1.2, bankai)
    return {"format_version":"1.8.0", "animations":animations}


def build_tensa_zangetsu_animation_pack():
    animations = {}
    idle = [
        _pal_weapon_key(0.0, (0,0,0), right_arm=(-52,-28,0), left_arm=(-58,42,0)),
        _pal_weapon_key(0.5, (0,0,0.25), right_arm=(-51,-28,0), left_arm=(-57,42,0)),
        _pal_weapon_key(1.0, (0,0,0), right_arm=(-52,-28,0), left_arm=(-58,42,0))
    ]
    _pal_add_raw_pair(animations, "tensa_idle", 1.0, idle, True)

    # Converted from tensa.draw, retaining the faster half-second draw cadence.
    draw = [
        _pal_weapon_key(0.0, (0,0,0), (0,-1.2,0), right_arm=(-54,-28,0), left_arm=(-58,42,0)),
        _pal_weapon_key(0.08, (-12,20,0), right_arm=(-72,-18,-18), left_arm=(-32,25,20), torso=(-3,-5,0)),
        _pal_weapon_key(0.18, (-4,42,-10), (0.3,-0.4,0), right_arm=(-108,-12,-36), left_arm=(-42,34,22),
                        torso=(-7,-8,-1), body_pos=(0,-0.35,0.15), right_leg=(12,0,-4), left_leg=(-8,0,3)),
        _pal_weapon_key(0.3, (4,62,-22), (0.7,0.3,-0.2), right_arm=(-32,15,20), left_arm=(-60,25,12),
                        torso=(4,18,1), body_pos=(0,-0.1,0.1), right_leg=(7,0,-2), left_leg=(-5,0,2)),
        _pal_weapon_key(0.4, (-2,70,-26), right_arm=(-42,4,17), left_arm=(-58,34,8), torso=(2,12,0)),
        _pal_weapon_key(0.5, (0,66,-22), right_arm=(-52,-28,0), left_arm=(-58,42,0), torso=(0,8,0))
    ]
    _pal_add_raw_pair(animations, "tensa_draw", 0.5, draw)

    # Converted from tensa.getsuga with a grounded load, release and recovery.
    getsuga = [
        _pal_weapon_key(0.0, (0,66,-22), right_arm=(-60,-22,-12), left_arm=(-62,38,8), torso=(0,10,0)),
        _pal_weapon_key(0.12, (-70,20,-10), right_arm=(-132,-10,-32), left_arm=(-78,26,15),
                        torso=(-10,-14,-2), body_pos=(0,-0.45,0.2), right_leg=(19,0,-6), left_leg=(-12,0,4)),
        _pal_weapon_key(0.22, (40,-10,30), right_arm=(24,18,24), left_arm=(-34,24,10),
                        torso=(12,24,2), body_pos=(0,-0.1,0.25), right_leg=(10,0,-4), left_leg=(-7,0,3)),
        _pal_weapon_key(0.35, (60,0,45), right_arm=(38,10,30), left_arm=(-28,20,8),
                        torso=(9,14,0), body_pos=(0,0.05,0.15), right_leg=(4,0,-2), left_leg=(-3,0,1)),
        _pal_weapon_key(0.45, (0,66,-22), right_arm=(-60,-22,-12), left_arm=(-62,38,8), torso=(0,10,0))
    ]
    _pal_add_raw_pair(animations, "tensa_getsuga", 0.45, getsuga)
    return {"format_version":"1.8.0", "animations":animations}

LANG={
 "ru_ru":{
   "katana":"Катана","shortsword":"Короткий меч","longsword":"Длинный меч (двуручный)","zangetsu":"Зангецу","rapier":"Рапира","twinblades":"Парные клинки",
   "steel":"Сталь","ground_slam":"Руна удара по земле","dash_strike":"Руна стремительного удара",
   "forge":"Руническая кузница","ability":"Способность","ability_second":"Вторая способность",
   "forge_weapon":"Оружие","forge_rune":"Руна","forge_result":"Результат","forge_ready":"Руна вплавлена!",
   "forge_mismatch":"Эта руна не подходит к мечу","forge_waiting":"Помести вторую часть",
   "forge_instructions":"Меч + руна способности = пробуждённый клинок",
   "katana_rune":"Руна среза из ножен","shortsword_rune":"Руна встречного шага",
   "longsword_rune":"Руна восходящего среза","zangetsu_rune":"Руна рубящего шага",
   "rapier_rune":"Руна точного выпада","twinblades_rune":"Руна перекрёстного среза",
   "tab":"Bladecraft: клинки","heavy":"Сильная атака","dodge":"Уклонение","grip":"Сменить хват","grip_two":"Двуручный хват","grip_one":"Одноручный хват","grip_offhand":"Освободите вторую руку для двуручного хвата","cat":"Bladecraft",
   "swing":"Взмах клинка","hit":"Удар клинком","parry":"Парирование","dodgeS":"Уклонение",
   "draw":"Клинок достают","sheathe":"Клинок убирают"
 },
 "en_us":{
   "katana":"Katana","shortsword":"Shortsword","longsword":"Longsword (two-handed)","zangetsu":"Zangetsu","rapier":"Rapier","twinblades":"Twin Blades",
   "steel":"Steel","ground_slam":"Ground Slam Rune","dash_strike":"Dash Strike Rune",
   "forge":"Runic Forge","ability":"Ability","ability_second":"Second ability",
   "forge_weapon":"Weapon","forge_rune":"Ability rune","forge_result":"Result","forge_ready":"Rune bound!",
   "forge_mismatch":"This rune does not match the sword","forge_waiting":"Insert the other piece",
   "forge_instructions":"Sword + ability rune = awakened blade",
   "katana_rune":"Sheathed Draw Rune","shortsword_rune":"Counterstep Rune",
   "longsword_rune":"Rising Cut Rune","zangetsu_rune":"Weighted Cut Rune",
   "rapier_rune":"Precise Lunge Rune","twinblades_rune":"Cross Cut Rune",
   "tab":"Bladecraft","heavy":"Heavy attack","dodge":"Dodge","grip":"Switch weapon grip","grip_two":"Two-handed grip","grip_one":"One-handed grip","grip_offhand":"Empty your offhand to use a two-handed grip","cat":"Bladecraft",
   "swing":"Blade swings","hit":"Blade hits","parry":"Parry","dodgeS":"Dodge",
   "draw":"Blade drawn","sheathe":"Blade sheathed"
}}

RECIPES={"katana":([" LS","LSL","PL "],{"L":"leather","S":"bladecraft:steel","P":"stick"}),
 "shortsword":([" S "," S "," P "],{"S":"bladecraft:steel","P":"stick"}),
 "longsword":([" S "," S "," I "],{"S":"bladecraft:steel","I":"iron_sword"}),
 "zangetsu":(["SDS"," S "," I "],{"S":"bladecraft:steel","D":"diamond","I":"stick"}),
 "rapier":(["  S"," SI","PI "],{"S":"bladecraft:steel","I":"iron_ingot","P":"stick"}),
 "twinblades":(["S S","S S","P P"],{"S":"bladecraft:steel","P":"stick"}),
 "steel":([" C "," I "," C "],{"I":"iron_ingot","C":"coal"})}

if __name__=="__main__":
    img=Image.new("RGBA",(16,16),(0,0,0,0))
    for i,n in enumerate(NAMES):
        for x in range(4):
            for y in range(4): img.putpixel(((i%4)*4+x,(i//4)*4+y),PALETTE[n]+(255,))
    os.makedirs(os.path.join(ROOT,"assets/bladecraft/textures/item"),exist_ok=True)
    img.save(os.path.join(ROOT,"assets/bladecraft/textures/item/palette.png"))

    # Use the first reference image supplied by the user, not a re-drawn approximation.
    # The source PNG is already tightly cropped and pixel-art quantized at 64x512.
    from PIL import Image
    reference_path = os.path.join(os.path.dirname(__file__), "assets", "zangetsu_reference_texture_128.png")
    with Image.open(reference_path) as reference:
        ztex = reference.convert("RGBA")
    if ztex.size != (64, 512):
        raise ValueError(f"Zangetsu reference texture must be 64x512, got {ztex.size}")
    item_textures = os.path.join(ROOT, "assets/bladecraft", "textures", "item")
    ztex.save(os.path.join(item_textures, "zangetsu.png"))

    # Dedicated edge strips: 16x512 matches the 1.4x45 side-face aspect ratio.
    # These are sampled from the actual left/right borders of the user reference,
    # retaining the dark spine on one side and the silver edge on the other.
    ztex.crop((0, 0, 16, 512)).save(os.path.join(item_textures, "zangetsu_side_left.png"))
    ztex.crop((48, 0, 64, 512)).save(os.path.join(item_textures, "zangetsu_side_right.png"))

    # 64x16 strips match the 5.6x1.4 end-cap faces without squeezing the full atlas.
    ztex.crop((0, 0, 64, 16)).save(os.path.join(item_textures, "zangetsu_cap_top.png"))
    ztex.crop((0, 496, 64, 512)).save(os.path.join(item_textures, "zangetsu_cap_bottom.png"))


    for n,fn in SWORDS.items():
        els=fn()
        assert all(-16<=c<=32 for e in els for c in e["from"]+e["to"]),n
        texture="bladecraft:item/zangetsu" if n=="zangetsu" else "bladecraft:item/palette"
        textures={"p":texture,"particle":texture}
        if n=="zangetsu":
            textures.update({
                "palette":"bladecraft:item/palette",
                "side_left":"bladecraft:item/zangetsu_side_left",
                "side_right":"bladecraft:item/zangetsu_side_right",
                "cap_top":"bladecraft:item/zangetsu_cap_top",
                "cap_bottom":"bladecraft:item/zangetsu_cap_bottom"
            })
        model={"gui_light":"front","textures":textures,"elements":els,"display":display(n,els)}
        out(f"assets/bladecraft/models/item/{n}.json",model)
    for n,fn in EXTRA_MODELS.items():
        out(f"assets/bladecraft/models/item/{n}.json",{"textures":{"p":"bladecraft:item/palette","particle":"bladecraft:item/palette"},"elements":fn()})
    moves = build_moves()
    out("bladecraft/moves.json", moves)
    out("assets/bladecraft/player_animations/combat_moves.json", build_pal_animations(moves))
    out("assets/bladecraft/player_animations/zangetsu.animation.json", build_zangetsu_animation_pack())
    out("assets/bladecraft/player_animations/tensa_zangetsu.animation.json", build_tensa_zangetsu_animation_pack())
    for lang,L in LANG.items():
        d={f"item.bladecraft.{n}":L[n] for n in SWORDS}
        d["item.bladecraft.steel"] = L["steel"]
        d.update({"item.bladecraft.ground_slam_rune":L["ground_slam"],"item.bladecraft.dash_strike_rune":L["dash_strike"],
          **{f"item.bladecraft.{n}_rune":L[f"{n}_rune"] for n in ("katana","shortsword","longsword","zangetsu","rapier","twinblades")}, "block.bladecraft.runic_forge":L["forge"],
          "itemGroup.bladecraft":L["tab"],"bladecraft.forge.weapon":L["forge_weapon"],"bladecraft.forge.rune":L["forge_rune"],"bladecraft.forge.result":L["forge_result"],"bladecraft.forge.ready":L["forge_ready"],"bladecraft.forge.mismatch":L["forge_mismatch"],"bladecraft.forge.waiting":L["forge_waiting"],"bladecraft.forge.instructions":L["forge_instructions"],"key.bladecraft.heavy":L["heavy"],"key.bladecraft.dodge":L["dodge"],"key.bladecraft.ability":L["ability"],"key.bladecraft.ability_second":L["ability_second"],"key.bladecraft.grip":L["grip"],"bladecraft.grip.two_handed":L["grip_two"],"bladecraft.grip.one_handed":L["grip_one"],"bladecraft.grip.offhand_required":L["grip_offhand"],"key.categories.bladecraft":L["cat"],
          "subtitles.bladecraft.swing":L["swing"],"subtitles.bladecraft.hit":L["hit"],"subtitles.bladecraft.parry":L["parry"],
          "subtitles.bladecraft.dodge":L["dodgeS"],"subtitles.bladecraft.draw":L["draw"],"subtitles.bladecraft.sheathe":L["sheathe"]})
        out(f"assets/bladecraft/lang/{lang}.json",d)
    out("assets/bladecraft/models/item/steel.json",{"parent":"minecraft:item/generated","textures":{"layer0":"bladecraft:item/steel"}})
    from PIL import ImageDraw
    steel=Image.new("RGBA",(16,16),(0,0,0,0))
    draw=ImageDraw.Draw(steel)
    # Новая сталь сохраняет узнаваемый силуэт ванильного железного слитка:
    # вытянутый брусок со скошенными торцами, но перекована в палитру Bladecraft.
    # Графитовая основа, холодные серебряные грани, приглушённый алый шов и бронзовая искра.
    draw.polygon([(3,6),(6,3),(11,3),(14,6),(13,9),(10,11),(5,10),(2,8)], fill=(13,16,22,255))
    draw.polygon([(4,6),(6,4),(11,4),(13,6),(12,8),(9,10),(5,9),(3,8)], fill=(43,49,59,255))
    draw.polygon([(5,6),(7,4),(11,4),(12,6),(10,8),(5,8),(4,7)], fill=(91,101,115,255))
    draw.polygon([(6,5),(8,4),(11,4),(12,5),(9,6),(5,6)], fill=(153,164,177,255))
    draw.line([(6,4),(8,3),(11,3),(13,5)], fill=(202,210,217,255), width=1)
    draw.line([(4,6),(5,5),(8,5)], fill=(177,188,199,255), width=1)
    draw.polygon([(5,8),(9,8),(12,7),(11,9),(9,10),(5,9)], fill=(29,34,43,255))
    draw.line([(4,8),(6,9),(9,9)], fill=(82,91,104,255), width=1)
    draw.line([(11,9),(12,8)], fill=(119,42,49,255), width=1)
    draw.point((10,8), fill=(173,74,63,255))
    draw.point((7,7), fill=(203,157,111,255))
    draw.point((3,7), fill=(95,105,119,255))
    steel.save(os.path.join(ROOT,"assets/bladecraft/textures/item/steel.png"))

    os.makedirs(os.path.join(ROOT,"assets/bladecraft/textures/block"), exist_ok=True)
    # Бок кузницы: многослойная стальная броня, медные крепления и красный жар.
    side=Image.new("RGBA",(16,16),(0,0,0,255)); sd=ImageDraw.Draw(side)
    sd.rectangle((0,0,15,15), fill=(25,29,37,255))
    sd.rectangle((1,1,14,14), fill=(62,69,80,255), outline=(14,17,23,255))
    sd.rectangle((2,2,13,13), fill=(35,40,50,255))
    sd.rectangle((3,3,12,12), fill=(50,55,66,255), outline=(126,87,55,255))
    sd.rectangle((4,4,11,11), fill=(24,25,32,255))
    sd.rectangle((5,5,10,10), fill=(65,29,30,255), outline=(157,79,49,255))
    sd.rectangle((6,6,9,9), fill=(158,47,45,255))
    sd.point((7,7), fill=(255,151,94,255)); sd.point((8,8), fill=(255,194,125,255))
    sd.line((1,2,1,13), fill=(127,138,151,255)); sd.line((14,2,14,13), fill=(12,15,21,255))
    for px,py in ((2,2),(13,2),(2,13),(13,13)):
        sd.point((px,py), fill=(202,151,91,255))
    sd.line((4,1,11,1), fill=(109,119,132,255)); sd.line((4,14,11,14), fill=(15,18,24,255))

    # Верх: концентрические металлические рамки вокруг рунического ядра.
    top=Image.new("RGBA",(16,16),(0,0,0,255)); td=ImageDraw.Draw(top)
    td.rectangle((0,0,15,15), fill=(21,25,33,255))
    td.rectangle((1,1,14,14), fill=(70,78,89,255), outline=(10,13,18,255))
    td.rectangle((2,2,13,13), fill=(36,41,51,255), outline=(161,119,73,255))
    td.rectangle((3,3,12,12), fill=(22,26,34,255), outline=(94,103,116,255))
    td.line((4,4,11,4), fill=(173,139,92,255)); td.line((4,11,11,11), fill=(116,77,51,255))
    td.line((4,5,4,10), fill=(139,99,62,255)); td.line((11,5,11,10), fill=(139,99,62,255))
    td.polygon([(8,5),(10,7),(8,10),(6,8)], fill=(82,38,43,255), outline=(190,89,72,255))
    td.point((8,7), fill=(255,127,83,255)); td.point((8,8), fill=(255,207,147,255))
    td.point((5,2), fill=(201,158,99,255)); td.point((10,2), fill=(201,158,99,255))

    bottom=Image.new("RGBA",(16,16),(0,0,0,255)); bd=ImageDraw.Draw(bottom)
    bd.rectangle((1,1,14,14), fill=(22,26,34,255), outline=(9,11,16,255))
    bd.rectangle((3,3,12,12), fill=(36,41,50,255), outline=(86,68,56,255))
    bd.line((4,4,11,4), fill=(65,72,82,255)); bd.line((4,11,11,11), fill=(13,16,21,255))

    trim=Image.new("RGBA",(16,16),(0,0,0,0)); tr=ImageDraw.Draw(trim)
    tr.rectangle((0,0,15,15), fill=(79,63,48,255), outline=(16,18,23,255))
    tr.rectangle((2,2,13,13), fill=(151,111,67,255), outline=(46,36,31,255))
    tr.rectangle((5,5,10,10), fill=(63,71,81,255), outline=(196,149,91,255))
    tr.point((7,7), fill=(250,195,125,255))

    core=Image.new("RGBA",(16,16),(0,0,0,0)); cr=ImageDraw.Draw(core)
    cr.polygon([(8,1),(13,5),(12,12),(8,15),(4,12),(3,5)], fill=(49,22,32,255), outline=(196,92,69,255))
    cr.polygon([(8,3),(11,6),(10,11),(8,13),(6,11),(5,6)], fill=(145,48,49,255), outline=(255,151,95,255))
    cr.line((8,4,8,11), fill=(255,217,161,255)); cr.point((7,6), fill=(255,244,204,255))

    side.save(os.path.join(ROOT,"assets/bladecraft/textures/block/runic_forge_side.png"))
    top.save(os.path.join(ROOT,"assets/bladecraft/textures/block/runic_forge_top.png"))
    bottom.save(os.path.join(ROOT,"assets/bladecraft/textures/block/runic_forge_bottom.png"))
    trim.save(os.path.join(ROOT,"assets/bladecraft/textures/block/runic_forge_trim.png"))
    core.save(os.path.join(ROOT,"assets/bladecraft/textures/block/runic_forge_core.png"))

    # Пять отдельных пиктограмм, каждая с собственным знаком оружия.
    rune_specs={
      "katana":((44,197,185),"katana"),
      "shortsword":((105,195,109),"short"),
      "longsword":((202,157,83),"long"),
      "zangetsu":((125,126,139),"zangetsu"),
      "rapier":((157,132,224),"rapier"),
      "twinblades":((221,94,85),"cross"),
      "ground_slam":((185,75,220),"legacy"),
      "dash_strike":((40,210,170),"legacy2")
    }
    for name,(color,kind) in rune_specs.items():
        out(f"assets/bladecraft/models/item/{name}_rune.json",{"parent":"minecraft:item/generated","textures":{"layer0":f"bladecraft:item/{name}_rune"}})
        rune=Image.new("RGBA",(16,16),(0,0,0,0)); rd=ImageDraw.Draw(rune)
        # Тёмный обсидиановый медальон с металлической окантовкой.
        rd.polygon([(8,0),(14,3),(15,8),(12,14),(8,16),(4,14),(1,8),(2,3)], fill=(15,19,27,255), outline=(83,91,105,255))
        rd.polygon([(8,2),(12,4),(13,8),(11,12),(8,14),(5,12),(3,8),(4,4)], fill=(37,44,55,255), outline=(164,128,82,255))
        rd.line((4,5,7,3), fill=(209,170,113,255)); rd.line((9,3,12,5), fill=(209,170,113,255))
        rd.point((3,8), fill=(206,169,112,255)); rd.point((12,8), fill=(206,169,112,255))
        # Внутренний цветной кристалл.
        rd.polygon([(8,4),(11,7),(8,12),(5,7)], fill=color+(255,), outline=tuple(max(0,c-48) for c in color)+(255,))
        light=tuple(min(255,c+65) for c in color)+(255,)
        shadow=tuple(max(0,c-65) for c in color)+(255,)
        # Силуэт знака различается по типу оружия.
        if kind == "katana":
            rd.line((5,5,10,10), fill=(12,20,27,255), width=3)
            rd.line((5,5,10,10), fill=light, width=1)
            rd.line((4,6,6,4), fill=(239,235,215,255), width=1)
            rd.line((9,11,12,8), fill=shadow, width=1)
        elif kind == "short":
            rd.line((8,5,8,10), fill=(17,25,29,255), width=3)
            rd.line((8,5,8,10), fill=light, width=1)
            rd.line((6,7,10,7), fill=(229,232,210,255), width=1)
            rd.point((8,4), fill=(244,246,222,255))
        elif kind == "long":
            rd.line((8,4,8,11), fill=(20,22,30,255), width=3)
            rd.line((8,4,8,11), fill=light, width=1)
            rd.line((5,7,11,7), fill=(245,215,157,255), width=1)
            rd.line((6,11,10,11), fill=shadow, width=1)
            rd.point((8,3), fill=(255,241,199,255))
        elif kind == "zangetsu":
            rd.polygon([(4,5),(10,9),(12,11),(10,12),(5,8)], fill=(12,16,22,255))
            rd.line((4,4,11,10), fill=light, width=1)
            rd.line((5,5,12,12), fill=(202,207,215,255), width=1)
            rd.point((4,4), fill=(238,239,231,255))
        elif kind == "rapier":
            rd.line((8,3,8,11), fill=(16,21,30,255), width=2)
            rd.line((8,3,8,11), fill=light, width=1)
            rd.line((5,8,11,6), fill=(238,229,248,255), width=1)
            rd.line((7,11,9,11), fill=shadow, width=1)
        elif kind == "cross":
            rd.line((5,5,11,11), fill=(17,22,29,255), width=3)
            rd.line((11,5,5,11), fill=(17,22,29,255), width=3)
            rd.line((5,5,11,11), fill=light, width=1)
            rd.line((11,5,5,11), fill=(255,197,160,255), width=1)
            rd.point((8,8), fill=(255,238,206,255))
        elif kind == "legacy":
            rd.line((5,9,8,5,11,9), fill=light, width=2)
            rd.line((5,10,11,10), fill=shadow, width=1)
        else:
            rd.line((5,8,8,5,11,8), fill=light, width=2)
            rd.point((8,10), fill=(247,247,218,255))
        rd.point((8,13), fill=(232,199,143,255))
        rune.save(os.path.join(ROOT,"assets/bladecraft/textures/item",f"{name}_rune.png"))

    def block_element(x0,y0,z0,x1,y1,z1,side_ref="side",top_ref="top",bottom_ref="bottom"):
        faces={}
        for face in ("north","south","east","west"):
            faces[face]={"uv":[0,0,16,16],"texture":f"#{side_ref}"}
        faces["up"]={"uv":[0,0,16,16],"texture":f"#{top_ref}"}
        faces["down"]={"uv":[0,0,16,16],"texture":f"#{bottom_ref}"}
        return {"from":[x0,y0,z0],"to":[x1,y1,z1],"faces":faces}

    for n,(pattern,keys) in RECIPES.items():
        out(f"data/bladecraft/recipe/{n}.json",{"type":"minecraft:crafting_shaped","category":"equipment","pattern":pattern,
            "key":{c:{"item":v if ":" in v else "minecraft:"+v} for c,v in keys.items()},"result":{"id":f"bladecraft:{n}","count":1}})
    out("data/minecraft/tags/item/swords.json",{"values":[f"bladecraft:{n}" for n in SWORDS]})
    out("assets/bladecraft/blockstates/runic_forge.json",{"variants":{"":{"model":"bladecraft:block/runic_forge"}}})
    forge_elements=[
        block_element(1,0,1,15,3,15),
        block_element(2,3,2,14,11,14),
        block_element(0,11,0,16,13,16,"side","top","bottom"),
        block_element(3,13,3,13,15,13,"trim","trim","bottom"),
        block_element(5,14,5,11,16,11,"core","core","trim"),
        block_element(2,13,2,4,15,4,"trim","trim","bottom"),
        block_element(12,13,2,14,15,4,"trim","trim","bottom"),
        block_element(2,13,12,4,15,14,"trim","trim","bottom"),
        block_element(12,13,12,14,15,14,"trim","trim","bottom")
    ]
    out("assets/bladecraft/models/block/runic_forge.json",{"parent":"minecraft:block/block","ambientocclusion":True,
        "textures":{"side":"bladecraft:block/runic_forge_side","top":"bladecraft:block/runic_forge_top","bottom":"bladecraft:block/runic_forge_bottom","trim":"bladecraft:block/runic_forge_trim","core":"bladecraft:block/runic_forge_core","particle":"bladecraft:block/runic_forge_side"},
        "elements":forge_elements})
    out("assets/bladecraft/models/item/runic_forge.json",{"parent":"bladecraft:block/runic_forge"})
    out("assets/bladecraft/models/item/ground_slam_rune.json",{"parent":"minecraft:item/generated","textures":{"layer0":"bladecraft:item/ground_slam_rune"}})
    out("assets/bladecraft/models/item/dash_strike_rune.json",{"parent":"minecraft:item/generated","textures":{"layer0":"bladecraft:item/dash_strike_rune"}})
    out("data/bladecraft/recipe/runic_forge.json",{"type":"minecraft:crafting_shaped","pattern":["IFI","BDB","III"],"key":{"I":{"item":"minecraft:iron_ingot"},"F":{"item":"minecraft:flint"},"B":{"item":"minecraft:iron_block"},"D":{"item":"minecraft:diamond"}},"result":{"id":"bladecraft:runic_forge","count":1}})
    out("data/bladecraft/loot_table/blocks/runic_forge.json",{"type":"minecraft:block","pools":[{"rolls":1.0,"entries":[{"type":"minecraft:item","name":"bladecraft:runic_forge"}]}]})
    out("bladecraft.mixins.json",{"required":True,"package":"dev.bladecraft.mixin","compatibilityLevel":"JAVA_21","client":["PlayerModelMixin","ItemInHandLayerMixin"],"injectors":{"defaultRequire":1}})
