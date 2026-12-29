"""Compare matching stills from four isolated takes. Requires FFmpeg and the studio.

python tools/studio/director.py --light night --frames 53,126,147,214,222
Grid order: original / lift and arc, fracture / chosen live direction.
"""
import argparse
import csv
import json
import subprocess
import sys
from pathlib import Path

HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[1]/"build/studio/severance"
TAKES=("base","arc","fracture","live")

def compare(opts):
    shots=sorted(set(int(x) for x in opts.frames.split(",")))
    if not shots or min(shots)<0 or max(shots)>255:raise ValueError("frames 0..255")
    label=f"Action_{opts.side}_3_{opts.light}"+("_clean" if opts.clean else "")
    folder=ROOT/"comparison"/label
    folder.mkdir(parents=True,exist_ok=True)
    inputs=[]
    rows=[]
    same=None
    for name in TAKES:
        if not opts.reuse:
            cmd=[sys.executable,HERE/"studio.py","--direction",name,"--light",opts.light,
                 "--side",str(opts.side),"--percent","40","--render","Action","--frames",opts.frames]
            if opts.clean:cmd.append("--clean")
            if opts.classpath:cmd.extend(["--classpath",opts.classpath])
            subprocess.run(cmd,check=True)
        path=ROOT if name=="live" else ROOT/"takes"/name
        take=json.loads((path/"take.json").read_text())
        key=(take["hits"],take["armor"],take["target"],take["fps"],
             [(f["root"],f["camera"],f["shade"]) for f in take["frames"]])
        if same is not None and key!=same:raise ValueError("Mismatched camera, move or contacts")
        same=key
        inputs.append(path/"stills"/label)
        with (path/"visibility.csv").open() as f:
            for row in csv.DictReader(f):
                i=int(row["frame"])
                if i in shots:
                    rows.append([i,name,round((i-min(take["hits"],key=lambda x:abs(x-i)))*1000/take["fps"]),
                                 row["Action"],row["edge_min_height"],row["tip_speed"]])
    with (folder/"beats.csv").open("w",newline="") as out:
        w=csv.writer(out)
        w.writerow(["frame","take","ms_from_nearest_hit","edge_visible","edge_min_height","tip_speed"])
        w.writerows(sorted(rows))
    for i in shots:
        file=f"frame{i:04d}.png"
        cmd=["ffmpeg","-loglevel","error","-y"]
        for path in inputs:cmd.extend(["-i",path/file])
        subprocess.run([*cmd,"-filter_complex","xstack=inputs=4:layout=0_0|w0_0|0_h0|w0_h0",
                        "-frames:v","1",folder/file],check=True)
    print(folder)

if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--light",choices=["studio","day","night"],default="night")
    parser.add_argument("--side",type=int,choices=[-1,1],default=-1)
    parser.add_argument("--classpath")
    parser.add_argument("--clean",action="store_true")
    parser.add_argument("--reuse",action="store_true",help="Use previously rendered matching takes")
    parser.add_argument("--frames",default="45,53,56,81,126,138,147,182,214,216,222,228")
    compare(parser.parse_args())
