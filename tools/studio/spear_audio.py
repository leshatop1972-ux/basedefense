"""Build four directional polearm swings and two contact cues with studio foley."""
from pathlib import Path
from foley import LayerMix

out=Path(__file__).resolve().parents[2]/"src/main/resources/assets/basedefense/sounds/item/spear"
for i,(name,low,high) in enumerate((("rise",190,2100),("return",1800,210),("coil",390,3150),("vault",2500,85))):
    # Air reaches its maximum just before the server hit. Keep the metallic
    # contact out of this file: the player hears the swing even on a miss.
    hit=.25 if i<2 else .4
    m=LayerMix(hit+.4,1017+i)
    m.rush(0,hit+.12,(hit-.043)/(hit+.12),low,high,.54)
    m.rush(hit-.14,.31,.44,high,low,.31)
    m.fracture(.015,.076,7,(440,2600),.076)
    m.steel(hit-.093,(510,328,670,213)[i],.064,.053)
    if i==2:
        m.rush(.03,.24,.65,380,1430,.22)
        m.steel(.032,452,.127,.052)
    if i==3:
        m.rush(.008,.26,.54,250,1120,.35)
        m.body(.33,68,.31,.18)
    m.bounce([(.055,.17),(.107,.07)])
    m.bake(out/(name+".ogg"),.205 if i<2 else .236)
for gold in (False,True):
    m=LayerMix(1.02,1425+gold)
    m.body(0,93 if gold else 68,.39,.58)
    m.fracture(0,.083,19,(650,6800),.54)
    m.steel(.004,583 if gold else 264,.178 if gold else .085,.28)
    if gold:
        m.steel(.036,875,.14,.115)
        m.fracture(.056,.21,9,(2650,7500),.11)
    else:
        m.body(.043,54,.38,.28)
        m.fracture(.061,.14,11,(430,3600),.16)
    m.rush(.013,.32,.12,1950,160,.18)
    m.bounce([(.049,.19),(.093,.12),(.144,.07)])
    m.bake(out/("chime.ogg" if gold else "punch.ogg"),.344)
