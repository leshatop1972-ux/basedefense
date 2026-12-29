"""Rebuild the hammer's rising overtones and low final toll from the studio layers."""
from pathlib import Path
from foley import LayerMix

out=Path(__file__).resolve().parents[2]/"src/main/resources/assets/basedefense/sounds/skill/metal_ring"
m=LayerMix(.55,719)
m.rush(0,.46,.69,190,1350,.57)
m.rush(.16,.32,.54,440,110,.38)
m.steel(.047,292,.047,.084)
m.bake(out/"swing.ogg",.185)
for i,name in enumerate(("one","two","three")):
    m=LayerMix(1.07+.26*i,730+i)
    m.body(0,87-i*15,.34+.09*i,.71)
    m.fracture(0,.11,22,(850,7550),.47)
    m.steel(.004,(383,512,256)[i],.21+.096*i,.34)
    m.steel(.022,766,.068+.03*i,.13)
    m.rush(.014,.42+.12*i,.17,1100,82,.27)
    m.fracture(.075,.36,11+i*3,(2400,8400),.13)
    if i==2:
        m.body(.064,48,.53,.42)
        m.steel(.091,192,.44,.21)
    m.bounce([(.061,.21),(.103,.14),(.174,.09)])
    m.bake(out/(name+".ogg"),.325+.023*i)
