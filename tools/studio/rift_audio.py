"""Original mono cues for the single spatial cut. Run from project root."""
from pathlib import Path
from foley import LayerMix, RATE, unit
import numpy as np

def render(folder):
    load=LayerMix(.81,613)
    load.steel(.025,822,.12,.084)
    load.rush(.065,.716,.91,210,2100,.22)
    # Inverted bow resonance gathering at the guard. Drop to silence before the pass.
    t=np.arange(round(.71*RATE))/RATE
    for freq,gain in [(387,.034),(580,.018),(1549,.012)]:
        load.add("metal",.05,unit(np.sin(2*np.pi*freq*(t+.043*t**3))*t**3*np.minimum(1,(.71-t)*32)),gain)
    load.bake(folder/"draw.ogg",.32)
    wind=LayerMix(.61,582)
    wind.rush(0,.48,.1,3400,96,.31)
    wind.rush(.01,.32,.11,600,80,.19)
    wind.steel(.024,1201,.084,.059)
    wind.bounce([(.043,.24),(.073,.10)])
    wind.bake(folder/"pass.ogg",.202)
    # 13 ticks from alignment to lock. Let the dry click precede the fracture.
    slide=LayerMix(.74,821)
    slide.rush(.01,.59,.69,880,3100,.09)
    slide.steel(.025,1190,.13,.036)
    slide.fracture(.603,.018,8,(1250,5500),.19)
    slide.body(.617,296,.059,.24)
    slide.steel(.621,957,.047,.095)
    slide.bake(folder/"seat.ogg",.229)
    hit=LayerMix(1.28,703)
    hit.body(0,66,.47,.47)
    hit.body(.014,103,.21,.27)
    hit.fracture(0,.077,28,(1250,10800),.48)
    hit.steel(.003,458,.245,.17)
    hit.rush(.012,.47,.19,1080,91,.15)
    for start,pitch in [(.091,1690),(.173,1222),(.266,870),(.461,1280),(.569,689)]:
        hit.steel(start,pitch,.115,.038*(1-start))
    hit.fracture(.14,.59,24,(3600,11500),.07)
    hit.bounce([(.047,.21),(.097,.16),(.156,.11),(.264,.075),(.377,.042)])
    hit.bake(folder/"break.ogg",.31)

if __name__=="__main__":
    render(Path("src/main/resources/assets/basedefense/sounds/skill/space_rift"))
