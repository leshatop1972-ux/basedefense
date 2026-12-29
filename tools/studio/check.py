"""Offline regression test for the two-pass take and the impact stream."""
import json
import math
import struct
import wave
from pathlib import Path

out = Path(__file__).resolve().parents[2]/"build/studio"
take = json.loads((out/"take.json").read_text())
frames = take["frames"]
assert take["fps"]==60 and len(frames)==256
assert take["hits"]==[51,69,87,105,123,144,162,180,198,216]
start,back = take["hits"][::5]
for i,row in enumerate(frames):
    assert all(math.isfinite(x) for values in row.values() for x in values)
    for part in ("body","head","katana","saya"):
        assert abs(math.hypot(*row[part][3:])-1)<1e-5
    for hand in ("left","right"):
        p = row[hand]
        assert math.dist(p[:3],p[3:6])>3 and math.dist(p[3:6],p[6:9])>4
    z,yaw = row["root"]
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
    for i in range(len(frames)):
        n, = struct.unpack(">I",file.read(4))
        assert 0<=n<10000
        counts.append(n)
        buf = file.read(n*52)
        assert len(buf)==n*52
        for color,*coords in struct.iter_unpack(">I12f",buf):
            assert color>>24 and all(abs(c)<50 for c in coords)
    assert not file.read(1)
assert not any(counts[:start])
assert all(counts[i]>0 for i in take["hits"])
assert counts[216]>counts[210]
with wave.open(str(out/"mix.wav")) as mix:
    assert mix.getframerate()==44100 and mix.getnchannels()==1
    assert mix.getnframes()/44100>4.25
print("Studio OK",len(frames),"samples,",sum(counts),"quads")
