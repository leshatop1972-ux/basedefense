"""Regression checks for Blender exports, quad streams, sound and view measurements."""
import argparse
import csv
import json
import math
import struct
import wave
from pathlib import Path

root = Path(__file__).resolve().parents[2]/"build/studio"

def check(skill):
    out = root/skill
    take = json.loads((out/"take.json").read_text())
    frames = take["frames"]
    tiger = skill=="strength"
    hits = take["hits"]
    assert take["skill"]==skill and take["fps"]==60
    assert len(frames)==(532 if tiger else 256)
    assert hits==([144,186,222,312,441] if tiger else [51,69,87,105,123,144,162,180,198,216])
    parts = ("body","head","cleaver") if tiger else ("body","head","katana","saya")
    for i,row in enumerate(frames):
        assert all(math.isfinite(x) for v in row.values() for x in (v if isinstance(v,list) else [v]))
        for part in parts:
            assert abs(math.hypot(*row[part][3:])-1)<1e-5
        for hand in ("left","right"):
            p = row[hand]
            assert math.dist(p[:3],p[3:6])>3 and math.dist(p[3:6],p[6:9])>4
        x,z,yaw = row["root"]
        if tiger:
            if i in hits:
                assert math.dist(row["foe"][:2],(x,z))<3.65
                assert abs(row["foe"][2]-yaw-180)<.001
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
    counts = []
    with (out/"impact.bin").open("rb") as file:
        for _ in frames:
            n, = struct.unpack(">I",file.read(4))
            assert 0<=n<10000
            counts.append(n)
            buf = file.read(n*64)
            assert len(buf)==n*64
            for color,*coords in struct.iter_unpack(">I3f",buf):
                assert (tiger or color>>24) and all(abs(c)<50 for c in coords)
        assert not file.read(1)
    assert all(counts[i]>0 for i in hits)
    if tiger:
        assert counts[hits[-1]+36]>0 and not any(counts[hits[-1]+45:])
        assert frames[hits[1]]["root"][0]<frames[hits[2]]["root"][0]
    else:
        assert not any(counts[:start]) and counts[216]>counts[210]
    with wave.open(str(out/"mix.wav")) as mix:
        assert mix.getframerate()==44100 and mix.getnchannels()==1
        assert mix.getnframes()/44100>(len(frames)-1)/60
    with (out/"visibility.csv").open() as f:
        measures=list(csv.DictReader(f))
    assert len(measures)==len(frames)
    for i,row in enumerate(measures):
        assert int(row["frame"])==i and math.isfinite(float(row["tip_speed"]))
        assert all(0<=float(row[k])<=1 for k in ("Action","Side","Reverse","Overhead"))
    fits=json.loads((out/"fittings.json").read_text())
    assert set(fits)==({"cleaver","drum"} if tiger else {"katana","saya"})
    assert all(len(v)>0 and len(v)%4==0 for v in fits.values())
    assert (out/(skill+".blend")).stat().st_size>0
    print(skill,"OK",len(frames),"samples,",sum(counts),"quads")

if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--skill",choices=["severance","strength","all"],default="severance")
    args=parser.parse_args()
    for skill in (["severance","strength"] if args.skill=="all" else [args.skill]):
        check(skill)
