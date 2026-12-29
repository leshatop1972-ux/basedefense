"""Bake Severance from the original master takes. No audio tools needed at runtime.

python tools/studio/katana_audio.py [--source original_ogg_dir] [--stems]
Default output is build/studio/foley. Use --install to write the game's eight OGGs.
"""
import argparse
from pathlib import Path
import subprocess
import numpy as np
from foley import LayerMix,decode,RATE,filtered

ROOT=Path(__file__).resolve().parents[2]
BASE="95fb4854d591f18f67bf981cadca5d3ec96124c4"
ASSETS=Path("src/main/resources/assets/basedefense/sounds/skill/severance")
WORK=ROOT/"build/studio/foley"
# Fundamental, air endpoints, weight, duration, transient ceiling.
CUTS={
    "slice":(1010,3200,570,132,.088,.274),
    "rise":(1280,470,5400,157,.142,.284),
    "flick":(1670,6700,1450,201,.058,.251),
    "cross":(830,2600,480,112,.172,.315),
}

def score(name,m):
    if name=="draw":
        # Thumb releases the guard, then a pull along the mouth at half draw.
        m.fracture(.046,.012,5,(780,7600),.14)
        m.steel(.05,1170,.083,.11)
        m.body(.054,231,.062,.085)
        m.fracture(.363,.20,61,(2300,9100),.048)
        m.rush(.41,.38,.77,330,2140,.122)
        m.steel(.696,1480,.045,.089)
        return .31
    if name in ("pass","reverse"):
        # Maxima straddle contact rather than masking the cut 50 ms later.
        back=name=="reverse"
        m.rush(0,.215,.13,3400 if back else 540,430 if back else 4800,.209)
        m.rush(.056,.31,.19,3600 if back else 2480,245,.107)
        m.fracture(.021,.037,13,(980,8100),.067)
        if back:
            m.body(.098,101,.225,.127)
            m.fracture(.138,.111,11,(420,2880),.071)
        return .269 if back else .264
    if name=="split":
        # The filament snaps first. Delay the massive rupture until it opens.
        m.fracture(0,.024,7,(1600,9700),.246)
        m.steel(.003,1195,.155,.186)
        m.body(.024,83,.427,.173)
        m.fracture(.029,.141,37,(410,6700),.288)
        m.rush(.034,.314,.16,2790,270,.228)
        for t,hz in ((.092,780),(.143,1170),(.244,915)):
            m.steel(t,hz,.089,.072)
            m.fracture(t,.035,7,(1650,7200),.069)
        return .346
    fundamental,lo,hi,weight,length,peak=CUTS[name]
    m.fracture(.001,.018,9,(1280,8750),.133)
    m.steel(.004,fundamental,length*.86,.087)
    m.body(.006,weight,length*1.28,.103)
    m.rush(.007,length,.25,lo,hi,.11)
    if name=="cross":
        m.fracture(.065,.036,11,(570,5800),.128)
        m.steel(.073,1470,.073,.077)
    return peak

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source",type=Path)
    parser.add_argument("--install",action="store_true")
    parser.add_argument("--stems",action="store_true")
    args=parser.parse_args()
    for name in ("draw","pass","reverse",*CUTS,"split"):
        file=name+".ogg"
        source=(args.source/file).read_bytes() if args.source else subprocess.check_output(
            ["git","show",BASE+":"+(ASSETS/file).as_posix()],cwd=ROOT)
        dry=decode(source)
        m=LayerMix(len(dry)/RATE,2026+sum(map(ord,name)))
        if name=="split":
            dry=dry-.37*filtered(dry,146,"lowpass")
            # Let the initial crack speak, then make room for the trailing chips.
            dry=dry*np.interp(np.arange(len(dry))/RATE,[0,.048,.121,.32,.55],[1,1,.42,.75,.98])
        m.add("original",0,dry,.91)
        peak=score(name,m)
        m.bounce([(.021,.151),(.039,-.094),(.068,.071),(.113,-.044)])
        m.bake((ROOT/ASSETS if args.install else WORK)/file,peak,WORK/name if args.stems else None)

if __name__=="__main__":
    main()
