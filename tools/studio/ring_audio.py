"""Rebuild the hammer's rising overtones and low final toll from the studio layers."""
from pathlib import Path
from foley import LayerMix

out=Path(__file__).resolve().parents[2]/"src/main/resources/assets/basedefense/sounds/skill/metal_ring"
m=LayerMix(.55,719)
m.rush(0,.46,.69,190,1350,.57)
m.rush(.16,.32,.54,440,110,.38)
m.steel(.047,292,.047,.084)
m.rush(.025,.33,.81,390,2900,.21)
m.steel(.203,516,.046,.06)
m.bake(out/"swing.ogg",.156)
for i,name in enumerate(("one","two","three")):
    m=LayerMix(1.07+.26*i,730+i)
    m.body(0,87-i*15,.34+.09*i,.71)
    m.fracture(0,.11,22,(850,7550),.47)
    m.steel(.004,(383,512,256)[i],.21+.096*i,.34)
    m.steel(.022,766,.068+.03*i,.13)
    m.rush(.014,.42+.12*i,.17,1100,82,.27)
    m.fracture(.075,.36,11+i*3,(2400,8400),.13)
    # The peen sings higher. A descending pair of resonances trails the last drive.
    m.steel(.033,(238,642,142)[i],(.13,.22,.37)[i],.22)
    m.fracture(.012,.067,14,(460,2900),.31)
    if i==2:
        m.rush(.04,.66,.15,670,61,.48)
        m.body(.139,63,.64,.23)
        m.fracture(.14,.54,24,(1100,4650),.19)
        m.body(.064,48,.53,.42)
        m.steel(.091,192,.44,.21)
    m.bounce([(.061,.21),(.103,.14),(.174,.09)])
    m.bake(out/(name+".ogg"),(.278,.295,.328)[i])
