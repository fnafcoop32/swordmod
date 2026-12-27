"""Генерирует 3D-модели, палитру, moves.json и ресурсы. Запуск: python3 tools/gen_assets.py"""
import json, os
from PIL import Image
ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources")
def out(path, data):
    p = os.path.join(ROOT, path); os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8") as f: json.dump(data, f, ensure_ascii=False, separators=(",", ":"))

PALETTE = {"steel":(186,196,210),"edge":(240,246,255),"dark":(92,100,118),"gold":(226,176,66),
 "wrap":(32,30,44),"ray":(214,208,190),"red":(160,36,44),"leather":(96,58,36),"gem":(70,200,255),"black":(22,22,28)}
NAMES = list(PALETTE)

def box(x0,y0,z0,x1,y1,z1,color,rot=None):
    i = NAMES.index(color); u, v = (i%4)*4+1, (i//4)*4+1
    e = {"from":[x0,y0,z0],"to":[x1,y1,z1],
         "faces":{f:{"uv":[u,v,u+2,v+2],"texture":"#p"} for f in ("north","south","east","west","up","down")}}
    if rot: e["rotation"] = {"axis":rot[0],"angle":rot[1],"origin":list(rot[2])}
    return e
def sym(w,t,y0,y1,color,dx=0):  # центрированный по (8,8) брусок
    return box(8-w/2+dx,y0,8-t/2,8+w/2+dx,y1,8+t/2,color)

def katana():
    e=[sym(1.7,1.5,-4.6,-3.6,"gold"), sym(1.3,1.1,-3.6,5,"wrap")]
    for y in (-2.8,-1.0,0.8,2.6): e.append(box(7.55,y,7.4,8.45,y+0.9,8.6,"ray",("z",45,(8,y+0.45,8))))
    e += [sym(4.2,3.2,5,5.6,"black"), sym(3.2,4.2,5.05,5.55,"black"), sym(1.7,1.2,5.6,7,"gold")]
    curve=[0,0,0.1,0.25,0.45,0.7,1.0,1.35]; y=7
    for i,dx in enumerate(curve):
        e += [sym(1.3,0.55,y,y+2.75,"steel",-dx), sym(0.55,0.35,y,y+2.75,"edge",0.85-dx), sym(0.4,0.75,y,y+2.75,"dark",-0.75-dx)]
        y += 2.75
    e += [sym(1.3,0.45,29,30.2,"edge",-1.5), sym(0.7,0.35,30.2,31.2,"edge",-1.95)]
    return e
def longsword():
    e=[sym(2.6,2.0,-7,-4.6,"gold"), sym(1.0,2.3,-6.3,-5.3,"gem"), sym(1.3,1.3,-4.6,4.6,"leather")]
    for y in (-2.6,0.4,3.2): e.append(sym(1.6,1.6,y,y+0.6,"gold"))
    e += [sym(8,1.6,4.6,6.2,"gold"), sym(2.6,2.4,4.2,6.8,"gold"), sym(1.1,2.8,4.9,6.0,"gem"),
          sym(1.4,1.7,5.0,7.6,"gold",-4.4), sym(1.4,1.7,5.0,7.6,"gold",4.4)]
    e += [sym(3.0,0.7,6.8,26,"steel"), sym(0.45,0.8,6.8,26,"edge",-1.7), sym(0.45,0.8,6.8,26,"edge",1.7),
          sym(0.7,0.9,7,21,"dark")]
    for y,w in ((26,3.2),(27.5,2.4),(29,1.6),(30.4,0.8)): e.append(sym(w,0.6,y,y+1.5,"edge"))
    return e
def rapier():
    e=[sym(1.8,1.8,-3.8,-2.2,"gold"), sym(1.1,1.1,-2.2,4,"red"), sym(7.5,0.8,4,4.8,"gold"),
       sym(3.6,3.6,4.8,5.4,"gold")]
    for dx in (-2.6,2.6): e.append(sym(0.6,0.8,-1.5,4.4,"gold",dx))
    e += [sym(5.8,0.8,-2,-1.4,"gold"), sym(1.2,1.6,-0.2,1.6,"gem",2.6)]
    e += [sym(1.1,0.6,5.4,18,"steel"), sym(0.8,0.5,18,27,"steel"), sym(0.3,0.75,5.4,25,"edge"),
          sym(0.45,0.4,27,31,"edge")]
    return e
def curved_blade():
    # Длинный изогнутый одноручный клинок с белой рукоятью.
    # Толщина по оси Z сохранена; увеличены только длина Y и ширина X.
    e=[
        box(7.62,-6.2,7.35,8.38,-5.3,8.65,"edge"),
        box(7.48,-5.3,7.35,8.52,4.4,8.65,"ray"),
        box(7.55,4.4,7.30,8.45,5.6,8.70,"edge"),
        box(7.30,5.5,7.20,8.70,6.2,8.80,"black"),
        box(7.18,6.1,7.18,8.82,7.4,8.82,"black"),
    ]
    # Контур близок к референсу: длинная плавная дуга, сужение к острию.
    # Профиль шире на 35% и длиннее на 22%; t (глубина) не масштабируется.
    profile=[
        (7.4,8.8,0.05,1.25,1.15),
        (8.8,10.2,0.12,1.75,1.12),
        (10.2,11.6,0.25,2.20,1.08),
        (11.6,13.0,0.42,2.62,1.04),
        (13.0,14.4,0.60,2.92,1.00),
        (14.4,15.8,0.78,3.18,0.96),
        (15.8,17.2,0.94,3.34,0.92),
        (17.2,18.6,1.06,3.40,0.88),
        (18.6,20.0,1.10,3.36,0.84),
        (20.0,21.4,1.06,3.22,0.80),
        (21.4,22.8,0.96,2.98,0.76),
        (22.8,24.2,0.82,2.66,0.72),
        (24.2,25.6,0.66,2.28,0.68),
        (25.6,27.0,0.48,1.88,0.64),
        (27.0,28.2,0.32,1.45,0.58),
        (28.2,29.3,0.22,1.06,0.52),
        (29.3,30.2,0.14,0.72,0.46),
        (30.2,31.0,0.08,0.40,0.38),
        (31.0,31.6,0.04,0.12,0.28),
    ]
    for y0,y1,dx,w,t in profile:
        # Удлиняем клинок, сохраняя исходные толщины t.
        y0 = 7.4 + (y0 - 7.4) * 1.22
        y1 = 7.4 + (y1 - 7.4) * 1.22
        dx *= 1.18
        w *= 1.35
        cx=8+dx
        left,right=cx-w/2,cx+w/2
        z0,z1=8-t/2,8+t/2
        e.append(box(left,y0,z0,right,y1,z1,"black"))
        bevel=min(w*0.42,1.55)
        e.append(box(right-bevel,y0,z0-0.035,right+0.025,y1,z1+0.035,"steel"))
        e.append(box(right-0.32,y0,z0-0.075,right+0.055,y1,z1+0.075,"edge"))
        e.append(box(left-0.025,y0,z0-0.025,left+0.28,y1,z1+0.025,"dark"))
    # Переносим геометрию вниз на 5 пикселей: после удлинения вершина
    # иначе выходит за лимит BlockModel (Y <= 32) и вся модель не грузится.
    for part in e:
        part["from"][1] -= 5.0
        part["to"][1] -= 5.0
    return e

SWORDS={"katana":katana,"longsword":longsword,"rapier":rapier,"curved_blade":curved_blade}

DISPLAY={
 "thirdperson_righthand":{"rotation":[0,-90,10],"translation":[0,4,0.5],"scale":[0.85]*3},
 "thirdperson_lefthand":{"rotation":[0,90,-10],"translation":[0,4,0.5],"scale":[0.85]*3},
 "firstperson_righthand":{"rotation":[0,-90,-20],"translation":[1.13,3.2,1.13],"scale":[0.6]*3},
 "firstperson_lefthand":{"rotation":[0,90,20],"translation":[1.13,3.2,1.13],"scale":[0.6]*3},
 "gui":{"rotation":[0,0,-45],"translation":[-1.3,-1.3,0],"scale":[0.46]*3},
 "ground":{"rotation":[0,0,0],"translation":[0,2,0],"scale":[0.5]*3},
 "fixed":{"rotation":[0,0,-45],"translation":[-1.6,-1.6,0],"scale":[0.55]*3}}


def display_for(name):
    # У этих двух клинков режущая кромка должна смотреть наружу от игрока.
    # Поворачиваем модель на 180 градусов вокруг продольной оси рукояти,
    # не меняя положение и направление самого оружия в руке.
    result = {
        key: {"rotation": list(value["rotation"]),
              "translation": list(value["translation"]),
              "scale": list(value["scale"])}
        for key, value in DISPLAY.items()
    }
    if name == "katana":
        for context in ("thirdperson_righthand", "thirdperson_lefthand",
                        "firstperson_righthand", "firstperson_lefthand"):
            rotation = result[context]["rotation"]
            rotation[1] = -rotation[1]
    if name == "curved_blade":
        # В третьем лице длинная ось клинка идёт назад по плечу, а не вверх.
        # Для хватки оставляем обычную высоту предмета — без лишнего +5.
        for context in ("thirdperson_righthand", "thirdperson_lefthand"):
            result[context]["rotation"] = [90, 0, 0]
        # В первом лице сохраняем прежний разворот кромки и компенсацию геометрии.
        for context in ("firstperson_righthand", "firstperson_lefthand", "gui", "ground", "fixed"):
            result[context]["translation"][1] += 5.0
        for context in ("firstperson_righthand", "firstperson_lefthand"):
            result[context]["rotation"][1] = -result[context]["rotation"][1]
    return result

def k(t,r,l,body,w=0): return {"t":t,"r":r,"l":l,"body":body,"w":w}
def f(t,*v): return {"t":t,"v":list(v)}   # x,y,z, rx,ry,rz
def move(dur,hit,cancel,dmg,reach,arc,lunge,kb,trail,third,first,heavy=False):
    return dict(duration=dur,hit=hit,cancel=cancel,damage=dmg,reach=reach,arc=arc,lunge=lunge,
                knockback=kb,trail=trail,third=third,first=first,heavy=heavy)
def slash(roll,a,b,r0=0.9,r1=2.6): return {"type":"arc","roll":roll,"from":a,"to":b,"r0":r0,"r1":r1}
def thrust(x,y,l=3.2): return {"type":"thrust","x":x,"y":y,"len":l}
Z=[0,0,0,0,0,0]
def fp(dur,hit,wind,end): return [f(0,*Z),f(max(1,hit-2),*wind),f(hit+1,*end),f(int(dur*0.75),*[v*0.8 for v in end]),f(dur,*Z)]
def tp(dur,hit,guard,wind,end,ww=10,we=-45):   # ww, we: поворот кисти на замахе и в ударе
    return [k(0,*guard),k(max(1,hit-2),*wind,ww),k(hit+1,*end,we),k(int(dur*0.75),*end,we),k(dur,*guard)]

def style(color,guard,combo,heavy): return {"color":color,"guard":{"r":guard[0],"l":guard[1],"body":guard[2],"w":guard[3] if len(guard)>3 else 0},"combo":combo,"heavy":heavy}
def build_moves():
    KG=([-45,-25,0],[-50,40,0],8)
    katana_s=style([90,190,255],KG,[
      move(10,4,7,0.85,3.2,130,0.25,0.3,slash(-25,100,-100), tp(10,4,KG,([-110,45,20],[-80,55,0],35),([-60,-65,0],[-55,0,0],-35)), fp(10,4,[0.25,0.15,0,-10,20,-55],[-0.75,-0.1,-0.15,-35,-25,75])),
      move(10,4,7,0.9,3.2,130,0.25,0.3,slash(25,-100,100), tp(10,4,KG,([-70,-65,0],[-60,0,0],-40),([-100,55,30],[-60,30,0],40)), fp(10,4,[-0.6,-0.05,0,-25,-15,70],[0.35,0.2,-0.15,-20,20,-65])),
      move(16,7,13,1.5,3.6,100,0.6,0.7,slash(-90,110,-60,1.0,3.0), tp(16,7,KG,([-190,-10,0],[-185,25,0],10),([-30,-15,0],[-35,30,0],-5)), fp(16,7,[-0.3,0.45,0.1,30,0,-5],[-0.45,-0.35,-0.3,-95,0,10])),
    ], move(22,11,20,2.2,4.0,200,0.9,1.0,slash(-5,170,-170,1.0,3.4), tp(22,11,KG,([-80,75,30],[-70,75,0],70),([-85,-75,0],[-70,-30,0],-70)), fp(22,11,[0.3,-0.05,0.1,-60,35,-80],[-0.95,0,-0.25,-75,-35,85]),True))

    LG=([-55,-30,0],[-60,45,0],10)
    long_s=style([255,190,70],LG,[
      move(15,7,11,1.0,3.5,140,0.2,0.6,slash(-40,115,-100,1.0,3.0), tp(15,7,LG,([-165,25,25],[-155,55,0],35),([-40,-55,0],[-45,10,0],-35)), fp(15,7,[0.2,0.35,0,20,15,-40],[-0.8,-0.3,-0.2,-60,-20,60])),
      move(15,7,11,1.05,3.5,160,0.2,0.6,slash(10,-120,110,1.0,3.0), tp(15,7,LG,([-75,-75,0],[-70,-15,0],-55),([-90,60,20],[-80,50,0],50)), fp(15,7,[-0.65,0,0,-55,-25,80],[0.35,0.1,-0.15,-50,30,-75])),
      move(22,11,18,1.8,3.9,90,0.55,1.1,slash(-88,140,-65,1.1,3.3), tp(22,11,LG,([-200,-10,0],[-195,30,0],0),([-20,-15,0],[-25,30,0],0)), fp(22,11,[-0.35,0.55,0.15,45,0,0],[-0.45,-0.45,-0.35,-105,0,5])),
    ], move(28,15,26,2.6,4.0,360,0.3,1.4,slash(0,200,-200,1.0,3.6), tp(28,15,LG,([-90,70,30],[-80,75,0],80),([-90,-70,0],[-80,-25,0],-80)), fp(28,15,[0.35,0,0.15,-70,45,-85],[-1.0,0,-0.2,-80,-45,90]),True))

    RG=([-70,-10,0],[25,0,-35],35,-50)
    def stab(dur,hit,x,y,dmg,lunge,ry=0):
        return move(dur,hit,dur-2,dmg,4.0,40,lunge,0.2,thrust(x,y), tp(dur,hit,RG,([-35,15,15],[10,0,-30],55),([-92+y*25,-20+ry,0],[55,0,-45],5),-70,-88), fp(dur,hit,[0.1,-0.05,0.3,-65,5,-10],[-0.4+x*0.3,0.12+y*0.2,-0.75,-88,6,8]))
    rapier_s=style([255,70,110],RG,[stab(8,3,0.0,0.0,0.6,0.2), stab(8,3,0.25,0.2,0.65,0.2,8),
      stab(9,4,-0.2,-0.25,0.75,0.3,-8),
      move(16,7,13,1.3,3.6,110,0.5,0.5,slash(35,-100,100), tp(16,7,RG,([-60,-70,0],[10,0,-30],-20),([-105,55,20],[45,0,-50],45)), fp(16,7,[-0.55,-0.1,0,-30,-20,65],[0.3,0.3,-0.2,-20,20,-60]))],
      move(20,10,18,2.1,5.0,35,1.3,0.9,thrust(0,0,4.8), tp(20,10,RG,([-20,20,20],[-20,0,-40],65),([-95,-15,0],[75,0,-55],-5),-75,-90), fp(20,10,[0.2,-0.1,0.45,-60,10,-20],[-0.45,0.15,-1.1,-90,5,10]),True))
    # Одноручный клинок: в ожидании правая/ведущая рука кладёт его на плечо.
    # Угол кисти 90° разворачивает длинную ось меча горизонтально за плечом.
    CG=([88,0,-12],[0,0,0],0,0)
    curved_s=style([185,205,225],CG,[
      # Быстрый диагональный рубящий удар от плеча вниз.
      move(12,5,9,1.0,3.5,150,0.35,0.45,slash(-48,125,-92,1.0,3.0),
           tp(12,5,CG,([28,18,-62],[0,0,0],10),([-72,-28,-48],[0,0,0],-12),55,28),
           fp(12,5,[0.25,0.18,-0.05,-18,12,-48],[-0.62,-0.12,-0.28,-52,-28,72])),
      # Обратный горизонтальный срез с разворотом корпуса.
      move(12,5,9,1.05,3.6,165,0.32,0.48,slash(42,-118,110,1.0,3.1),
           tp(12,5,CG,([-18,-32,68],[0,0,0],-12),([-96,18,38],[0,0,0],14),38,-18),
           fp(12,5,[-0.54,0.02,-0.08,-25,-14,68],[0.38,0.16,-0.2,-28,22,-62])),
      # Широкий круговой удар одной рукой.
      move(17,8,14,1.55,3.9,190,0.58,0.75,slash(-92,150,-55,1.05,3.25),
           tp(17,8,CG,([-142,8,-28],[0,0,0],8),([-42,42,-62],[0,0,0],-8),18,-5),
           fp(17,8,[-0.24,0.38,0.12,32,4,-18],[-0.48,-0.32,-0.25,-96,4,22]))
    ], move(23,12,21,2.25,4.2,215,0.7,1.15,slash(8,185,-175,1.1,3.55),
           # Тяжёлый удар: замах за плечо и резкое опускание клинка перед собой.
           tp(23,12,CG,([150,-14,22],[0,0,0],18),([-108,4,-72],[0,0,0],-16),-12,-42),
           fp(23,12,[0.35,-0.02,0.22,-72,38,-82],[-0.95,0.02,-0.32,-88,-38,92]),True))

    return {"katana":katana_s,"longsword":long_s,"rapier":rapier_s,"curved_blade":curved_s}

if __name__=="__main__":
    img=Image.new("RGBA",(16,16),(0,0,0,0))
    for i,n in enumerate(NAMES):
        for x in range(4):
            for y in range(4): img.putpixel(((i%4)*4+x,(i//4)*4+y),PALETTE[n]+(255,))
    os.makedirs(os.path.join(ROOT,"assets/bladecraft/textures/item"),exist_ok=True)
    img.save(os.path.join(ROOT,"assets/bladecraft/textures/item/palette.png"))
    for n,fn in SWORDS.items():
        out(f"assets/bladecraft/models/item/{n}.json",{"gui_light":"front","textures":{"p":"bladecraft:item/palette","particle":"bladecraft:item/palette"},"elements":fn(),"display":display_for(n)})
    out("bladecraft/moves.json",build_moves())
    names={"ru_ru":("Катана","Длинный меч","Рапира","Изогнутый клинок","Bladecraft: клинки"),"en_us":("Katana","Longsword","Rapier","Curved Blade","Bladecraft")}
    for lang,(a,b,c,e,d) in names.items():
        out(f"assets/bladecraft/lang/{lang}.json",{"item.bladecraft.katana":a,"item.bladecraft.longsword":b,"item.bladecraft.rapier":c,"item.bladecraft.curved_blade":e,"itemGroup.bladecraft":d,
            "subtitles.bladecraft.swing":"Взмах клинка" if lang=="ru_ru" else "Blade swings",
            "subtitles.bladecraft.hit":"Удар клинком" if lang=="ru_ru" else "Blade hits"})
    for n,pattern in {"katana":["  I"," I ","S  "],"longsword":[" I "," I ","ISI"],"rapier":["  I","GI ","SG "],"curved_blade":[" I ","QI "," S "]}.items():
        keys={"I":"minecraft:iron_ingot","S":"minecraft:stick","G":"minecraft:gold_ingot","Q":"minecraft:quartz"}
        out(f"data/bladecraft/recipe/{n}.json",{"type":"minecraft:crafting_shaped","category":"equipment","pattern":pattern,
            "key":{c:{"item":v} for c,v in keys.items() if any(c in r for r in pattern)},"result":{"id":f"bladecraft:{n}","count":1}})
    out("data/minecraft/tags/item/swords.json",{"values":[f"bladecraft:{n}" for n in SWORDS]})
    out("bladecraft.mixins.json",{"required":True,"package":"dev.bladecraft.mixin","compatibilityLevel":"JAVA_21","client":["PlayerModelMixin","ItemInHandLayerMixin"],"injectors":{"defaultRequire":1}})
