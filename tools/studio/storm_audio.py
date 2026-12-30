"""Original wind, guard and blade layers for the three storm contacts."""
from pathlib import Path
from foley import LayerMix

out=Path(__file__).resolve().parents[2]/"src/main/resources/assets/basedefense/sounds/skill/storm_wing"
out.mkdir(exist_ok=True,parents=True)

def air(name,seed,duration,notes,wind,peak):
    m=LayerMix(duration,seed)
    for cue in wind:m.rush(*cue)
    for cue in notes:m.steel(*cue)
    m.bounce([(.042,.13),(.107,.09)])
    m.bake(out/(name+".ogg"),peak)

air("draw",812,1.12,[(.16,681,.087,.13),(.19,1022,.11,.08)],
    [(0,.72,.4,155,701,.19),(.52,.47,.73,243,3800,.58),(.72,.31,.45,650,102,.49)],.144)
air("spiral",813,1.83,[(.44,461,.17,.07),(.76,688,.22,.08),(1.2,925,.21,.085)],
    [(0,1.57,.65,111,611,.37),(.17,.67,.33,1350,241,.19),(.45,.78,.5,231,1341,.25),
     (.91,.42,.52,1770,373,.34),(1.19,.54,.71,239,4100,.64)],.135)
air("focus",814,1.12,[(.09,346,.24,.14),(.102,695,.27,.06),(.27,1387,.13,.04)],
    [(0,.66,.29,781,143,.21),(.48,.38,.86,163,4340,.68),(.69,.32,.57,760,71,.42)],.156)
for i,name in enumerate(("slice","wheel","pierce")):
    m=LayerMix((.88,1.13,1.77)[i],820+i)
    m.fracture(0,.052,17,(1800,8100),.4)
    m.body(0,(119,92,68)[i],.26+.09*i,.49)
    m.steel(.005,(689,461,346)[i],.11+.051*i,.23)
    m.rush(.008,.29+.12*i,.13,2600,153,.36)
    m.fracture(.048,.24+.09*i,14,(3280,8660),.13)
    if i==0:
        m.rush(.075,.34,.24,3400,212,.29)
        m.fracture(.14,.19,10,(1260,5450),.1)
    if i==1:
        m.rush(.24,.31,.46,650,3670,.45)
        m.steel(.388,921,.12,.17)
        m.rush(.19,.44,.45,2030,151,.29)
        m.body(.42,71,.32,.19)
    if i==2:
        m.fracture(.009,.084,24,(1500,9200),.45)
        m.rush(.109,.44,.22,1940,79,.34)
        m.steel(.021,1038,.39,.13)
        m.body(.038,51,.74,.53)
        for j in range(3):
            m.rush(.052+j*.046,.17,.24,3700-j*550,420,.33)
        m.fracture(.173,.67,33,(750,5520),.24)
        m.rush(.24,1.28,.19,811,113,.24)
        m.steel(1.027,693,.127,.085)
    m.bounce([(.066,.17),(.117,.11),(.21,.08)])
    m.bake(out/(name+".ogg"),(.23,.25,.365)[i])
