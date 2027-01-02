"""Blood skill accents. Run from the repository root."""
from pathlib import Path
from foley import LayerMix, RATE, np, unit

out=Path('src/main/resources/assets/basedefense/sounds/skill/crimson')
for seed,(name,length) in enumerate([('crown',1.88),('volley',1.14),('impale',.86)]):
    mix=LayerMix(length,480+seed)
    t=np.arange(mix.n)/RATE
    if name=='crown':
        mix.rush(0,1.77,.82,95,840,.28)
        for i,r in enumerate((1,1.125,1.19,1.498,1.587,1.78,2,2.38)):
            tone=np.sin(2*np.pi*246*r*(t-.003*np.exp(-32*t)))
            tone+=.33*np.sin(2*np.pi*493*r*t)
            mix.add('resonance',i*.15,tone*(1-np.exp(-120*t))*np.exp(-6*t),.095)
            mix.fracture(i*.15,.042,6,(650,3100),.095)
        mix.rush(1.16,.66,.74,320,2280,.22)
    elif name=='volley':
        mix.fracture(0,.056,23,(1150,5300),.48)
        mix.body(.006,68,.64,.51)
        mix.rush(0,.77,.09,1200,89,.48)
        for i in range(4):
            mix.rush(.009+i*.019,.42+i*.05,.16,2700-i*380,230,.14)
        mix.bounce([(.063,.33),(.137,.18),(.221,.10)])
    else:
        mix.body(0,92,.38,.53)
        mix.fracture(0,.14,22,(350,1800),.46)
        mix.rush(.016,.46,.19,128,1900,.28)
        mix.fracture(.082,.25,14,(2450,6700),.2)
        mix.steel(.022,405,.23,.135)
        mix.bounce([(.071,.24),(.13,.16)])
    mix.bake(out/(name+'.ogg'),.68 if name=='crown' else .82)
