"""Fist impacts, compressed wind and resonant tails. Run from repo root."""
from pathlib import Path
from foley import LayerMix, RATE, np, unit

out=Path("src/main/resources/assets/basedefense/sounds/skill/hands")
for seed,(name,hz,duration) in enumerate([
        ("jab",102,.37),("hook",77,.53),("rise",70,.86),("echo",54,1.12),
        ("draw",0,1.16),("sweep",0,.34)]):
    mix=LayerMix(duration,240+seed)
    t=np.arange(mix.n)/RATE
    if hz:
        mix.body(0,hz,duration*.78,.66)
        mix.body(.017,1.84*hz,.13,.21)
        # Knuckle slap leads a falling chest resonance, then a short low rebound.
        fall={"jab":92,"hook":71,"rise":63,"echo":51}[name]
        phase=2*np.pi*(fall*t+2.1*(1-np.exp(-t*88)))
        punch=(np.sin(phase)+.26*np.sin(phase*2.02))*np.exp(-t*(26 if name=="jab" else 17))
        mix.add("weight",.007,punch*(1-np.exp(-t*710)),.21)
        mix.add("skin",.001,unit(mix.noise(len(t),(1250,5900))*np.exp(-t*159)),.42)
        if name!="jab":
            mix.body(.042,fall*1.21,.17,.22)
        mix.fracture(.001,.064,13,(620,4350),.33)
        mix.rush(.004,duration*.66,.08,1320,126,.32)
        if name=="hook":
            mix.fracture(.026,.102,10,(270,1750),.27)
        if name in ("rise","echo"):
            # A short rising harmonic for the uppercut, falling sub and detuned partials for the palm.
            glide=170 if name=="rise" else -46
            for k in [1,2.016,3.07,5.03]:
                phase=2*np.pi*k*(hz*2.3*t+glide*t*t)
                mix.add("tail",0,np.sin(phase)*(1-np.exp(-65*t))*np.exp(-6*t),.145/k)
            mix.fracture(.043,.27,18,(3150,7400),.125)
            if name=="echo":
                mix.body(.083,46,.71,.35)
                mix.rush(.049,.79,.14,440,82,.29)
        mix.bounce([(.047,.19),(.081,.12),(.145,.07)])
    elif name=="draw":
        mix.rush(0,1.15,.86,108,1270,.47)
        mix.rush(.14,.89,.36,1350,94,.19)
        mix.add("pull",0,np.sin(2*np.pi*(85*t+63*t**3))*np.sin(t*2.72)**2,.105)
    else:
        mix.rush(0,.32,.58,135,1260,.48)
        mix.body(.043,102,.135,.25)
        mix.rush(.05,.29,.53,880,93,.32)
    mix.bake(out/(name+".ogg"),.83 if hz else .61)
