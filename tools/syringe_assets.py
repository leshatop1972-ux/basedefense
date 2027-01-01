"""Generate the original item geometry, pixel-material atlas and four quiet foley cues."""
from pathlib import Path
import json, tempfile, subprocess, wave
import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/basedefense"
variants = {"adrenaline_syringe": 0xe9aa42, "neurostim_syringe": 0x4ab7ce, "overdrive_syringe": 0xd95368}
colors = [0xc0d1dc, 0x596c78, 0xdbe4df, 0x344953, 0xb7c9cb, 0xe6e9df, 0x52636c,
          0xa9bbc0, 0x293d45, *variants.values()]
# Pixel texture blocks with subtle machining striations. UVs occupy the inner 6 pixels of each tile.
atlas = Image.new("RGB", (64,64), (43,55,61))
draw = ImageDraw.Draw(atlas)
for i, color in enumerate(colors):
    x,y = (i%8)*8,(i//8)*8
    rgb=tuple((color>>s)&255 for s in (16,8,0))
    draw.rectangle((x,y,x+7,y+7),fill=rgb)
    for yy in range(1,7):
        for xx in range(1,7):
            factor=1.09 if xx==1 else .85 if xx==6 else .98+.035*((xx+yy)%3)
            draw.point((x+xx,y+yy),fill=tuple(min(255,int(c*factor)) for c in rgb))
texture = ROOT/"textures/item/syringe_materials.png"
atlas.save(texture)

def model(color):
    boxes=[]
    def box(lo, hi, c):
        i=colors.index(c); x,y=(i%8)*2,(i//8)*2
        uv=[x+.25,y+.25,x+1.75,y+1.75]
        boxes.append({"from":[round(a+8,3) for a in lo],"to":[round(a+8,3) for a in hi],
                      "faces":{f:{"uv":uv,"texture":"#surface"} for f in ("north","south","west","east","up","down")}})
    box((-.20,-7,-.20),(.20,-3.9,.20),0xc0d1dc)
    box((-.47,-4.25,-.47),(.47,-3.15,.47),0x596c78)
    box((-1.43,-3.35,-1.43),(1.43,-2.70,1.43),0xdbe4df)
    box((-1.18,-2.70,-1.18),(1.18,2.4,1.18),0x344953)
    box((-.86,-2.64,-1.30),(.86,2.26,-.82),color)
    box((-.86,-2.64,.82),(.86,2.26,1.30),color)
    box((-1.30,-2.64,-.72),(-.82,2.26,.72),color)
    box((.82,-2.64,-.72),(1.30,2.26,.72),color)
    for x in (-1,1):
        for z in (-1,1):
            box((x*1.16-.26,-2.68,z*1.16-.26),(x*1.16+.26,2.45,z*1.16+.26),0xb7c9cb)
    for i in range(4):
        y=-1.95+i*1.02
        box((-1.16,y,-1.34),(-.48,y+.095,-1.30),0xe6e9df)
        box((.48,y,1.30),(1.16,y+.095,1.34),0xe6e9df)
    box((-1.56,2.38,-1.56),(1.56,3.04,1.56),0xdbe4df)
    box((-2.28,2.46,-.64),(2.28,3.02,.64),0x52636c)
    box((-.74,3.04,-.74),(.74,7.40,.74),0xa9bbc0)
    box((-1.72,7.40,-1.46),(1.72,7.96,1.46),0x293d45)
    box((-1.48,7.96,-1.20),(1.48,8.18,1.20),color)
    return {"gui_light":"side","textures":{"surface":"basedefense:item/syringe_materials","particle":"basedefense:item/syringe_materials"},
        "elements":boxes,"display":{
        "gui":{"rotation":[15, -28, -42],"translation":[0,-.2,0],"scale":[1.10]*3},
        "ground":{"rotation":[0,0,45],"translation":[0,2.5,0],"scale":[.52]*3},
        "fixed":{"rotation":[0,0,-45],"translation":[0,0,0],"scale":[.95]*3},
        "thirdperson_righthand":{"rotation":[0,0,-20],"translation":[0,1.5,0],"scale":[.72]*3},
        "thirdperson_lefthand":{"rotation":[0,0,20],"translation":[0,1.5,0],"scale":[.72]*3},
        "firstperson_righthand":{"rotation":[4,-22,-32],"translation":[1,1,1],"scale":[.79]*3},
        "firstperson_lefthand":{"rotation":[4,22,32],"translation":[-1,1,1],"scale":[.79]*3}}}

for name,color in variants.items():
    # Keep one element per line to support easy changes and compact diffs.
    m=model(color); elements=m.pop("elements")
    head=json.dumps(m,indent=2,ensure_ascii=False)
    content=head[:-2]+',\n  "elements": [\n'+',\n'.join('    '+json.dumps(e,separators=(',',':')) for e in elements)+'\n  ]\n}\n'
    (ROOT/"models/item"/(name+".json")).write_text(content,encoding="utf-8")

# Original short foley (no tune or sampled copyrighted recordings).
RATE=44100
rng=np.random.default_rng(411)
def hiss(t, strength):
    n=rng.normal(0,1,len(t)); high=np.diff(n,prepend=0)*.58
    return strength*high
def click(t, start, freq, gain, decay=45):
    v=np.maximum(t-start,0)
    return (t>=start)*gain*np.exp(-decay*v)*(np.sin(2*np.pi*freq*v)+.3*np.sin(2*np.pi*freq*2.37*v))
def rustle(t,start,end,gain):
    u=np.clip((t-start)/(end-start),0,1)
    return hiss(t,gain)*(np.sin(np.pi*u)**2)
def sound(name,duration,make):
    t=np.arange(int(RATE*duration))/RATE; y=make(t)
    y*=np.minimum(1,t/.004)*np.minimum(1,(duration-t)/.025)
    y=np.tanh(y*1.2)*.75
    out=ROOT/"sounds/item/syringe"/(name+".ogg")
    out.parent.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory() as d:
        path=Path(d)/"foley.wav"
        with wave.open(str(path),"wb") as w:
            w.setparams((1,2,RATE,len(t),"NONE","not compressed"))
            w.writeframes((y*32767).astype("<i2").tobytes())
        subprocess.run(["ffmpeg","-v","error","-y","-i",str(path),"-c:a","libvorbis","-q:a","5",str(out)],check=True)
sound("ready",.58,lambda t:rustle(t,.01,.46,.085)+click(t,.07,1700,.12)+click(t,.28,980,.15)+click(t,.34,2200,.06))
sound("contact",.20,lambda t:click(t,.025,740,.15,60)+click(t,.028,1300,.09,100)+rustle(t,.005,.12,.04))
sound("press",1.17,lambda t:rustle(t,.035,1.07,.062)+click(t,.04,380,.075,32)+click(t,.42,160,.042,15)
      +click(t,.94,540,.07,55)+click(t,1.025,1470,.12,75))
sound("release",.37,lambda t:click(t,.025,1090,.1,65)+rustle(t,.035,.28,.085)+click(t,.17,1960,.08,70))
