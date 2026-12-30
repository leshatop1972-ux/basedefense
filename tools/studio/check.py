"""Regression checks for Blender exports, quad streams, sound and view measurements."""
import argparse
from array import array
import sys
import csv
import json
import math
import struct
import wave
from pathlib import Path

root = Path(__file__).resolve().parents[2]/"build/studio"

def visibility(rows,windows):
    # Report the worst frame too. Means alone can conceal the instant of contact.
    cameras=("Action","Side","Reverse","Overhead")
    print("Кромка по ракурсам (%)", *cameras)
    for label,start,end in windows:
        sample=rows[start:end+1]
        averages=[sum(float(r[k]) for r in sample)/len(sample) for k in cameras]
        low=min(sample,key=lambda row:float(row["Action"]))
        print(f"{label} [{start}–{end}]", *(round(100*x) for x in averages),
              f'  минимум Action {float(low["Action"]):.0%} на кадре {low["frame"]}')

def check_sound(mix,hits,tiger,spear=False):
    # Dry mono stress test. No distance, head rotation, device gain or game limiter.
    assert mix.getsampwidth()==2
    samples=array("h",mix.readframes(mix.getnframes()))
    if sys.byteorder!="little":
        samples.byteswap()
    def peak(offsets):
        n=len(samples)
        data=array("h",[0])*max(offsets)+samples+array("h",[0])*max(offsets)
        start=max(offsets)
        return max(abs(sum(data[i-d] for d in offsets)) for i in range(start,start+n+max(offsets)))/32768
    single=peak([0])
    assert 0<single<1
    levels=[single,2*single,peak([0,2205,5072]),peak([0,2205,4410,6615])]
    print("Пик сухого микса (дБFS), один / два синхронно / три и четыре со сдвигом",
          *(round(20*math.log10(x),2) for x in levels))
    accents=[]
    for f in hits:
        i=f*735
        block=samples[i:i+5100]
        assert len(block)==5100 and max(map(abs,block))>300
        accents.append(sum(x*x for x in block))
    if not tiger:
        assert max(levels)<1, "severance overlap"
        if spear:
            assert all(v>0 for v in accents) and len(accents)==10
        elif len(hits)>1: assert accents[-1]>max(accents[:-1]), "lost final accent"

def check_shade(frames,hits,tiger):
    for row in frames:
        divisor,alpha,rim,inner,wash,tint=row["shade"]
        assert divisor==(4 if tiger else 3)
        assert 0<=alpha<=255 and 0<=wash<=47
        assert all(0<=x<=0xffffff for x in (rim,inner,tint))
    def level(f):return frames[f]["shade"][4]
    assert level(0)==level(-1)==0
    if len(hits)==3:
        assert all(level(f)>0 and level(f+18)==0 for f in hits)
        return
    for i in ((0,3,4) if tiger else (0,) if len(hits)==1 else (0,5,9)):
        f=hits[i]
        assert level(f)>level(f-1) and level(f)>level(f+1)
    if tiger:
        assert level(hits[1])==level(hits[2])==0
    else:
        assert frames[45]["shade"][1]>0 and level(96 if len(hits)==1 else 69)==0
        assert len(frames[45]["star"])==120 and all("star" not in f for f in frames[66 if len(hits)==1 else 51:])

def check(skill):
    out = root/skill
    take = json.loads((out/"take.json").read_text())
    frames = take["frames"]
    tiger = skill=="strength"
    spear = skill=="spear"
    ring = skill=="metal_ring"
    storm = skill=="storm_wing"
    rift = skill=="space_rift"
    hits = take["hits"]
    assert take["skill"]==skill and take["fps"]==60
    assert len(frames)==(361 if storm else 394 if spear else 259 if ring else 532 if tiger else 313 if rift else 256)
    assert hits==([54,180,282] if storm else [12,36,72,114,162,198,222,258,300,348] if spear else [60,132,192] if ring else [144,186,222,312,441] if tiger else [204] if rift else [51,69,87,105,123,144,162,180,198,216])
    parts = ("body","head","spear") if spear or storm else ("body","head","hammer") if ring else ("body","head","cleaver") if tiger else ("body","head","katana","saya")
    for i,row in enumerate(frames):
        assert all(math.isfinite(x) for v in row.values() for x in (v if isinstance(v,list) else [v]))
        for part in parts:
            assert abs(math.hypot(*row[part][3:])-1)<1e-5
        for hand in ("left","right"):
            p = row[hand]
            assert math.dist(p[:3],p[3:6])>3 and math.dist(p[3:6],p[6:9])>4
        x,z,yaw = row["root"]
        if storm:
            assert 0<=yaw<=180 and 0<=row["lift"]<=1.13
            if i in hits: assert z>take["target"]
            if i==hits[1]: assert row["lift"]>.8
            if i==hits[2]: assert row["tip"][1]<take["target"]
            continue
        if spear:
            assert x==0 and z==0 and 0<=row["lift"]<=1.05
            if i in hits: assert row["lift"]==0
            if i: assert math.dist(row["camera"][:3],frames[i-1]["camera"][:3])<.15
            continue
        if ring:
            if i in hits: assert 0<take["target"]-z<=2.48
            if i>0: assert 0<=z-frames[i-1]["root"][1]<=.84
            continue
        if tiger:
            if i in hits:
                assert math.dist(row["foe"][:2],(x,z))<3.65
                assert abs(row["foe"][2]-yaw-180)<.001
            continue
        if rift:
            start=66
            if "foe" in row and i in hits:
                assert .59<math.dist(row["foe"][:2],(x,z))<.7
            assert yaw==0
            if i<=start-3: assert z==0
            if i>=start: assert z==frames[start]["root"][1] and z>take["target"]
            if i in (0,len(frames)-1): assert math.dist(row["katana"],row["saya"])<1e-5
            continue
        start,back = hits[::5]
        if i<=start-3:
            assert z==0
        if start<=i<=back-3:
            assert z>take["target"] and yaw==0
        if i>=back:
            assert z<take["target"] and yaw==180
        if i in (0,255):
            assert math.dist(row["katana"],row["saya"])<1e-5
    if not spear:check_shade(frames,hits,tiger)
    counts = []
    with (out/"impact.bin").open("rb") as file:
        for _ in frames:
            n, = struct.unpack(">I",file.read(4))
            assert 0<=n<10000
            counts.append(n)
            buf = file.read(n*64)
            assert len(buf)==n*64
            for color,*coords in struct.iter_unpack(">I3f",buf):
                if not tiger and not ring and not spear and not storm and len(counts)<=start:
                    assert (23 if rift else 28)<=len(counts)-1<=(62 if rift else 50) and abs(coords[1])<2.4
                assert (tiger or color>>24) and all(abs(c)<50 for c in coords)
        assert not file.read(1)
    assert all(counts[i]>0 for i in hits)
    if tiger:
        assert counts[hits[-1]+36]>0 and not any(counts[hits[-1]+45:])
        assert frames[hits[1]]["root"][0]<frames[hits[2]]["root"][0]
    elif storm:
        assert not any(counts[:6]) and counts[156]>0 and counts[288]>counts[276]
        assert not any(counts[348:])
    elif spear:
        assert not any(counts[:hits[0]]) and not any(counts[hits[-1]+39:])
        assert counts[hits[9]]>counts[hits[0]]
    elif ring:
        assert not any(counts[:hits[0]]) and not any(counts[hits[-1]+54:])
        assert counts[hits[-1]+8]>counts[hits[0]+8]
    elif rift:
        assert not any(counts[:23]) and 0<counts[48]<counts[hits[0]]
        assert counts[start]>0 and max(counts[134:165])>0 and counts[start]<counts[hits[0]]
        assert counts[203]<counts[204] and counts[290]>0
        for f in range(135,251):
            row=frames[f]
            assert max(row["left"][7],row["right"][7])<row["head"][1]-9
            gap=math.dist(row["saya"][:3],row["katana"][:3])
            assert gap>.001 if f<204 else gap<.001
    else:
        # Guard flash dies before contact. Final debris outlives the stance.
        assert not any(counts[:28]) and 0<counts[45]<counts[start]
        assert counts[50]==0 and counts[216]>counts[210] and 0<counts[-1]<counts[221]
    with wave.open(str(out/"mix.wav")) as mix:
        assert mix.getframerate()==44100 and mix.getnchannels()==1
        assert mix.getnframes()/44100>(len(frames)-1)/60
        check_sound(mix,hits,tiger,spear)
    with (out/"visibility.csv").open() as f:
        measures=list(csv.DictReader(f))
    assert len(measures)==len(frames)
    for i,row in enumerate(measures):
        assert int(row["frame"])==i and math.isfinite(float(row["tip_speed"]))
        assert all(0<=float(row[k])<=1 for k in ("Action","Side","Reverse","Overhead"))
    windows=([(f"Удар {j+1}",f-5,f+5) for j,f in enumerate(hits)] if tiger or ring or spear or storm else [("Проход",63,71),("Подъём",72,134),("Ножны",135,204)] if rift else [
        ("Рывок",start-3,start+4),("Верхняя стойка",hits[1],hits[4]),
        ("Возврат",back-3,back+7),("Боковая стойка",hits[6],hits[9])])
    visibility(measures,windows)
    fits=json.loads((out/"fittings.json").read_text())
    assert set(fits)==({"spear"} if spear or storm else {"hammer"} if ring else {"cleaver","drum"} if tiger else {"katana","saya"})
    assert all(len(v)>0 and len(v)%4==0 for v in fits.values())
    assert (out/(skill+".blend")).stat().st_size>0
    print(skill,"OK",len(frames),"samples,",sum(counts),"quads")

if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--skill",choices=["severance","strength","space_rift","metal_ring","spear","storm_wing","all"],default="severance")
    args=parser.parse_args()
    for skill in (["severance","strength","space_rift","metal_ring","spear","storm_wing"] if args.skill=="all" else [args.skill]):
        check(skill)
