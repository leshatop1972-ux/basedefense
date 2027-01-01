"""Run from a checkout with Fabric Loom, Blender 4.3 and FFmpeg. Output stays in build/."""
import argparse
import json
import os
import shutil
import struct
import subprocess
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
OUT = ROOT/"build/studio"
CL = "com.lesha_top1972.basedefense.client.weapon.Export"

def run(*args):
    subprocess.run([str(x) for x in args],cwd=ROOT,check=True)

def export(opts):
    args = [OUT/"take.json",opts.distance,str(not opts.unarmored).lower(),opts.side,opts.skill,str(opts.moving).lower(),opts.direction]
    if opts.classpath:
        # Alternative for offline workers with already compiled project and mapped jars.
        target = OUT/"classes"
        target.mkdir(exist_ok=True)
        run("java",HERE/"Compile.java","-proc:none","-source",17,"-target",17,"-classpath",opts.classpath,
            "-d",target,*sorted(p for p in HERE.glob("*.java") if p.name!="Compile.java"))
        run("java","-cp",str(target)+os.pathsep+opts.classpath,CL,*args)
    else:
        wrapper = ROOT/("gradlew.bat" if os.name=="nt" else "gradlew")
        gradle = str(wrapper) if wrapper.is_file() else shutil.which("gradle")
        if not gradle:
            raise SystemExit("Use Gradle or --classpath with compiled main, client and mapped dependencies.")
        run(gradle,"-I",HERE/"studio.gradle","studioTake","-PstudioArgs="+json.dumps(list(map(str,args))))

def combat_time(take):
    # Keep source takes intact. The client and server supply the same 60 Hz frame map.
    samples = json.loads((OUT/"tempo.json").read_text())
    assert samples[0] == 0 and samples[-1] == len(take["frames"])-1
    assert all(a < b for a,b in zip(samples,samples[1:]))
    path = OUT/"impact.bin"
    with path.open("rb") as stream:
        chunks = []
        for _ in take["frames"]:
            head = stream.read(4)
            chunks.append(head + stream.read(64*struct.unpack(">I",head)[0]))
        assert not stream.read(1)
    path.write_bytes(b"".join(chunks[i] for i in samples))
    take["frames"] = [take["frames"][i] for i in samples]
    take["hits"] = [samples.index(i) for i in take["hits"]]
    take["score"] = samples
    (OUT/"take.json").write_text(json.dumps(take))

def mix(take):
    # Dry close perspective. Match Severance and StrengthTest without 3D attenuation.
    h = take["hits"]
    assets = ROOT/"src/main/resources/assets/basedefense/sounds"
    if take["skill"]=="strength":
        cues = [(0,"load",1,1),(240,"ignite",.86,.64),(339,"load",1.56,1)]
        for i,f in enumerate(h):
            cues.append((f-(15 if i in (1,2) else 18),"drive" if i==3 else "cut",[1,1.26,1.09,1,.82][i],1))
            cues.append((f,"break" if i==4 else "hit",[1.1,1.1,1.1,.76,.82][i],1))
        folder = "skill/strength_test"
    elif take["skill"]=="storm_wing":
        folder="skill/storm_wing"
        cues=[(0,"draw",1,.68),(87,"spiral",1,.68),(231,"focus",1,.68)]
        cues.extend((f,n,1,.68) for f,n in zip(h,("slice","wheel","pierce")))
    elif take["skill"]=="spear":
        folder="item/spear"
        gold=take["target"]-.3>=3
        cues=[]
        for i,f in enumerate(h):
            k=i%5
            start=f-3*[4,5,9,7,11][k]
            cues.append((start,"grip",.8 if k in (2,4) else 1.08,.243))
            if k<3:
                cues.append((f-(12 if k==2 else 9),["thrust","sweep","drive","sweep","sweep","drive"][i if i<3 else i-2],
                             ([1.21,1.08,.94] if i<5 else [.92,1.29,.92])[k],.184))
                if i==7:cues.extend([(start+6,"sweep",.87,.18),(start+21,"thrust",1.24,.14)])
            else:
                cues.append((start+(6 if k==3 else 9),("rise","coil","return","vault")[k-3+2*(i>=5)],1,.88 if k==3 else .95))
            if gold or k==4:cues.append((f,"chime" if gold else "punch",.86 if k==4 else 1,.74))
            else:cues.append((f,"hit",.81 if k==2 else 1,.274))
    elif take["skill"]=="metal_ring":
        folder="skill/metal_ring"
        cues=[(0,"grip",.83,.36)]
        for i,f in enumerate(h):
            cues.extend([(f-21,"swing",1.06 if i==1 else 1,.58),(f,("one","two","three")[i],1,.76)])
    elif take["skill"]=="space_rift":
        folder="skill/space_rift"
        cues=[(0,"draw",1,.88),(63,"pass",1,1),(135,"seat",1,.98),(h[0],"break",1,1)]
    else:
        folder = "skill/severance"
        cues = [(0,"draw",1,.88),(h[0]-3,"pass",1.05,1),(h[5]-3,"reverse",.87,1)]
        names = "slice rise flick slice cross rise slice flick cross split".split()
        pitches = [.86,1.12,.98,1.23,.79,1.01,.89,1.18,1.32,.96]
        assert len(h)==len(names)
        cues += [(f,n,p,1 if n=="split" else .87) for f,n,p in zip(h,names,pitches)]
    if "score" in take:
        # Hit-relative cues already use real frames. Retarget the absolute cues.
        absolute = {"ignite","load","spiral","focus","pass","seat"}
        cues = [(take["score"].index(f) if n in absolute else f,n,p,v) for f,n,p,v in cues]
    inputs,fx = [],[]
    for i,(frame,name,pitch,volume) in enumerate(cues):
        inputs.extend(["-i",assets/("item/hammer" if name=="grip" and folder!="item/spear" else "item/cleaver" if name=="ignite" else folder)/(name+".ogg")])
        samples = round(frame*44100/take["fps"])
        fx.append(f"[{i}:a]asetrate={round(44100*pitch)},aresample=44100,volume={volume},adelay={samples}S[a{i}]")
    fx.append("".join(f"[a{i}]" for i in range(len(cues)))+f"amix=inputs={len(cues)}:normalize=0[out]")
    run("ffmpeg","-loglevel","error","-y",*inputs,"-filter_complex",";".join(fx),"-map","[out]",OUT/"mix.wav")

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    global OUT
    parser.add_argument("--skill",choices=["severance","strength","space_rift","metal_ring","spear","storm_wing"],default="severance")
    parser.add_argument("--light",choices=["studio","day","night"],default="studio",
                        help="Neutral floor, bright test platform or low blue ambient light")
    parser.add_argument("--moving",action="store_true",help="Approaching target in strength or space_rift")
    parser.add_argument("--distance",type=float,default=3.)
    parser.add_argument("--side",type=int,choices=(-1,1),default=-1,help="SkillView prefers -1 with equal clearance")
    parser.add_argument("--unarmored",action="store_true")
    parser.add_argument("--classpath")
    parser.add_argument("--combat",action="store_true",help="Use live weapon tempo in a separate take")
    parser.add_argument("--blender",default="blender")
    parser.add_argument("--render",choices=["Action","Side","Reverse","Overhead"])
    parser.add_argument("--frames",help="Only render selected frame numbers, e.g. 51,90,144")
    parser.add_argument("--percent",type=int,choices=range(10,101,10),metavar="10,20,...,100",default=100)
    parser.add_argument("--clean",action="store_true",help="Hide impact meshes for the optional movie")
    parser.add_argument("--direction",choices=["live","base","arc","fracture"],default="live")
    opts = parser.parse_args()
    if opts.direction!="live" and opts.skill in ("strength","metal_ring","spear","storm_wing"):
        parser.error("These directions require a katana")
    if opts.moving and opts.skill in ("severance","metal_ring","spear","storm_wing"):
        parser.error("--moving requires --skill strength or space_rift")
    OUT = ROOT/"build/studio"/opts.skill
    if opts.combat:
        if opts.skill=="spear":parser.error("Spear basics already use live time")
        OUT=OUT/"combat"
    if opts.direction!="live":OUT=OUT/"takes"/opts.direction
    if opts.frames and (not opts.render or not all(i.isdecimal() for i in opts.frames.split(","))):
        parser.error("--frames requires --render and comma-separated nonnegative frame numbers")
    OUT.mkdir(parents=True,exist_ok=True)
    export(opts)
    take = json.loads((OUT/"take.json").read_text())
    if opts.combat:combat_time(take)
    selected = sorted(set(map(int,opts.frames.split(",")))) if opts.frames else []
    if selected and selected[-1]>=len(take["frames"]):
        parser.error(f"Max frame is {len(take['frames'])-1}")
    mix(take)
    run(opts.blender,"-b","-t","4","--factory-startup","--python-exit-code",1,
        "-P",HERE/"scene.py","--",OUT,opts.light)
    if opts.render:
        label = f"{opts.render}_{opts.side}_{opts.distance:g}_{opts.light}" + ("_moving" if opts.moving else "")
        label += ("_clean" if opts.clean else "") + ("_bare" if opts.unarmored else "")
        render = OUT/("stills" if selected else "frames")/label
        render.mkdir(parents=True,exist_ok=True)
        expr = f'import bpy;s=bpy.context.scene;s.render.resolution_percentage={opts.percent};s.camera=bpy.data.objects["{opts.render}"];bpy.data.collections["Impacts"].hide_render={opts.clean};s.render.use_compositing={not opts.clean and opts.render=="Action"}'
        action = ["-f",",".join(map(str,selected))] if selected else ["-a"]
        run(opts.blender,"-b",OUT/(opts.skill+".blend"),"-t",4,"--python-exit-code",1,
            "--python-expr",expr,"-o",render/"frame####","-F","PNG",*action)
        if selected:
            return
        run("ffmpeg","-loglevel","error","-y","-framerate",take["fps"],"-start_number",0,
            "-i",render/"frame%04d.png","-i",OUT/"mix.wav","-frames:v",len(take["frames"]),
            "-c:v","libx264","-pix_fmt","yuv420p","-crf",16,"-c:a","aac",OUT/(label+".mp4"))

if __name__=="__main__":
    main()
