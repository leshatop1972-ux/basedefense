"""Original mono cues for the single spatial cut. Run from project root."""
from pathlib import Path
from foley import LayerMix, RATE, unit
import numpy as np

def render(folder):
    load=LayerMix(1.05,613)
    load.steel(.025,822,.12,.084)
    load.rush(.065,.953,.91,210,2100,.22)
    # Inverted bow resonance gathering at the guard. Drop to silence before the pass.
    t=np.arange(round(.95*RATE))/RATE
    for freq,gain in [(387,.034),(580,.018),(1549,.012)]:
        load.add("metal",.05,unit(np.sin(2*np.pi*freq*(t+.043*t**3))*t**3*np.minimum(1,(.95-t)*32)),gain)
    load.bake(folder/"draw.ogg",.32)
    wind=LayerMix(1.24,582)
    wind.rush(0,.64,.076,3400,96,.31)
    wind.rush(.01,.32,.11,600,80,.19)
    wind.steel(.024,1201,.084,.059)
    wind.rush(.19,.94,.35,118,1180,.048)
    wind.steel(.21,539,.244,.047)
    wind.bounce([(.043,.24),(.073,.10)])
    wind.bake(folder/"pass.ogg",.29)
    # 23 ticks from alignment to lock. Let the dry click precede the fracture.
    slide=LayerMix(1.21,821)
    slide.rush(.01,1.04,.69,880,3100,.09)
    slide.steel(.025,1190,.13,.036)
    slide.rush(.29,.765,.85,210,2900,.085)
    slide.steel(.37,635,.22,.026)
    slide.fracture(1.103,.018,8,(1250,5500),.19)
    slide.body(1.117,296,.059,.24)
    slide.steel(1.121,957,.047,.095)
    slide.bake(folder/"seat.ogg",.229)
    hit=LayerMix(2.22,703)
    # Short crack, descending pressure wave, then a trailing shower of chips.
    hit.body(0,69,.56,.47)
    t=np.arange(round(1.26*RATE))/RATE
    phase=2*np.pi*(46*t+2.8*(1-np.exp(-t*27)))
    hit.add("body",.024,(np.sin(phase)+.44*np.sin(2.03*phase))*
            (1-np.exp(-t*93))*np.exp(-5.8*t),.143)
    hit.body(.014,103,.21,.27)
    hit.fracture(0,.077,28,(1250,10800),.48)
    hit.steel(.003,458,.245,.17)
    hit.rush(.012,.73,.15,1650,91,.21)
    hit.rush(.15,1.46,.23,530,68,.107)
    hit.fracture(.185,.33,47,(440,5800),.18)
    hit.steel(.04,277,.44,.068)
    hit.fracture(.48,1.12,41,(1500,9200),.065)
    for i in range(12):
        hit.steel(.37+.093*i,1210-47*i,.139,.026*(1-i/14))
    for start,pitch in [(.091,1690),(.173,1222),(.266,870),(.461,1280),(.569,689)]:
        hit.steel(start,pitch,.115,.038*(1-start))
    hit.fracture(.14,.59,24,(3600,11500),.07)
    hit.bounce([(.047,.21),(.097,.16),(.156,.11),(.264,.075),(.377,.042)])
    hit.bake(folder/"break.ogg",.399)

if __name__=="__main__":
    render(Path("src/main/resources/assets/basedefense/sounds/skill/space_rift"))
