"""Measure combat footage locally with FFmpeg and NumPy.

python tools/studio/reference.py clip.mp4 --start 17 --end 20 --height 0.32
Height is the fighter's approximate fraction of frame height at this shot size.
CSV reports image motion, not world velocity. HUD, zooms and cuts can dominate.
"""
import argparse
import csv
import json
import subprocess as sp
from pathlib import Path
import numpy as np

W,H=384,216
RATE=24000

def shift(a,b):
    """Translation estimate from phase correlation. Reject weak/ambiguous peaks."""
    win=np.outer(np.hanning(a.shape[0]),np.hanning(a.shape[1]))
    z=np.fft.rfft2((b-b.mean())*win)*np.fft.rfft2((a-a.mean())*win).conj()
    field=np.fft.irfft2(z/np.maximum(1e-7,abs(z)),s=a.shape,axes=(0,1))
    peak=np.unravel_index(field.argmax(),a.shape)
    score=field[peak]/max(field.std(),1e-8)
    dy,dx=[int(i if i<=n//2 else i-n) for i,n in zip(peak,a.shape)]
    return dx,dy,float(score)

def measure(opts):
    base=["ffmpeg","-v","error","-nostdin","-ss",str(opts.start),"-i",str(opts.video)]
    if opts.end is not None:base+=["-t",str(opts.end-opts.start)]
    audio=sp.check_output(["ffprobe","-v","error","-select_streams","a:0","-show_entries","stream=index",
                           "-of","csv=p=0",str(opts.video)]).strip()
    sound=np.frombuffer(sp.check_output([*base,"-vn","-ac","1","-ar",str(RATE),"-f","f32le","-"]),"<f4") if audio else None
    pts=None
    rate=f"fps={opts.fps}:eof_action=pass,"
    if opts.native:
        # Preserve variable-rate clips, including gaps and repeated exposures.
        frames=json.loads(sp.check_output(["ffprobe","-v","error","-select_streams","v:0",
            "-show_entries","frame=best_effort_timestamp_time","-of","json",str(opts.video)]))["frames"]
        pts=[float(f["best_effort_timestamp_time"]) for f in frames]
        if len(pts)<2:raise ValueError("Need at least two video frames")
        pts=[t-pts[0] for t in pts]
        pts.append(pts[-1]+float(np.median(np.diff(pts))))
        rate=""
    cmd=[*base,"-an","-vf",f"{rate}scale={W}:{H}","-fps_mode","passthrough","-pix_fmt","rgb24","-f","rawvideo","-"]
    prev=None
    x,y,w,h=opts.roi
    crop=np.s_[int(y*H):int((y+h)*H),int(x*W):int((x+w)*W)]
    with sp.Popen(cmd,stdout=sp.PIPE) as proc:
        i=0
        while raw:=proc.stdout.read(W*H*3):
            rgb=np.frombuffer(raw,np.uint8).reshape(H,W,3).astype(np.float32)
            lum=rgb@np.array([.2126,.7152,.0722],np.float32)
            top=lum[H//8:3*H//8, W//16:-W//16]
            local=lum[crop]
            t=pts[i] if pts else i/opts.fps
            end=pts[i+1] if pts else (i+1)/opts.fps
            row=dict(frame=i,seconds=opts.start+t,exposure_ms=1000*(end-t),
                     brightness=local.mean(),contrast=local.std())
            if prev is not None:
                dx,dy,q=shift(prev[0],top)
                u,v,r=shift(prev[1],local)
                row.update(bg_conf=q,roi_conf=r)
                if q>=8:
                    row.update(bg_dx=dx,bg_dy=dy)
                    dt=t-pts[i-1] if pts else 1/opts.fps
                    if r>=8 and dt>0:
                        row["relative_heights_s"]=np.hypot(u-dx,v-dy)/(dt*opts.height*H)
                delta=abs(local-prev[1])
                row["change"]=delta.mean()
                # Bright changed area is a proxy for VFX, not object segmentation.
                yy,xx=np.where((delta>32)&(local>145))
                row["bright_fraction"]=len(xx)/local.size
                if len(xx)>=10:
                    for key,coords in (("width",xx),("height",yy)):
                        lo,hi=np.percentile(coords,[3,97])
                        row[key+"_in_fighters"]=(hi-lo)/(opts.height*H)
            if sound is not None:
                block=sound[round(t*RATE):round(end*RATE)]
                if len(block)>1:
                    row["rms_db"]=20*np.log10(max(1e-6,np.sqrt(np.mean(block**2))))
                    row["attack_db"]=20*np.log10(max(1e-6,np.sqrt(np.mean(np.diff(block)**2))))
            yield {k:round(float(v),5) if k!="frame" else v for k,v in row.items()}
            prev=top,local
            i+=1
        if proc.wait():raise RuntimeError("Video decode failed")
        if pts and len(pts)!=i+1:raise RuntimeError("PTS count differs from decoded video")

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("video",type=Path)
    p.add_argument("--height",required=True,type=float)
    p.add_argument("--roi",type=float,nargs=4,default=(.04,.16,.92,.68),metavar=("X","Y","W","H"))
    p.add_argument("--start",type=float,default=0)
    p.add_argument("--end",type=float)
    p.add_argument("--fps",type=int,choices=[24,25,30,50,60,120],default=30)
    p.add_argument("--native",action="store_true",help="Use all original timestamps for an entire clip")
    o=p.parse_args()
    if o.native and (o.start or o.end is not None):p.error("--native needs the full clip")
    x,y,w,h=o.roi
    if not (0<o.height<=1 and x>=0 and y>=0 and w>=.1 and h>=.1 and x+w<=1 and y+h<=1):
        p.error("Use normalized height and ROI within the picture")
    if not np.isfinite(o.start) or o.end is not None and not np.isfinite(o.end):p.error("Nonfinite time")
    if o.start<0 or o.end is not None and o.end<=o.start:p.error("Invalid interval")
    rows=list(measure(o))
    if not rows:p.error("No frames")
    out=Path(__file__).resolve().parents[2]/"build/studio/references"/o.video.stem
    out.mkdir(parents=True,exist_ok=True)
    with (out/f"{o.start:g}-{o.end or 'end'}-{'native' if o.native else o.fps}.csv").open("w",newline="") as f:
        writer=csv.DictWriter(f,fieldnames=list(dict.fromkeys(k for r in rows for k in r)))
        writer.writeheader()
        writer.writerows(rows)
    print(len(rows),"frames")
    for k in ("change","bright_fraction","attack_db"):
        times=[]
        for r in sorted((r for r in rows if k in r),key=lambda r:-r[k]):
            if all(abs(t-r["seconds"])>=.15 for t in times):times.append(r["seconds"])
            if len(times)==6:break
        print(k,*sorted(times))

if __name__=="__main__":
    main()
