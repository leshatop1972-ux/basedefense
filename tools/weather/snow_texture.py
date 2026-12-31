"""Create a small procedural alpha atlas of snow grains, no painted sky images."""
from pathlib import Path
from PIL import Image
import numpy as np
S=64
y,x=np.indices((S,S),dtype=float)
x=(x-(S-1)/2)/(S/2)
y=(y-(S-1)/2)/(S/2)
r=np.hypot(x,y)
a=np.arctan2(y,x)
atlas=np.zeros((S*2,S*2,4),np.uint8)
for i in range(4):
    # Irregular compact snow cluster; two variants have tiny crystalline branches.
    edge=.59+.06*np.cos(a*(5+i)+i*1.7)+.035*np.sin(a*9-i)
    base=np.clip((edge-r)/.27,0,1)
    core=np.exp(-r*r*6)*.86
    mask=np.maximum(base*.84,core)
    if i>=2:
        axis=np.abs(np.sin((a+i*.6)*3))*r
        arms=np.exp(-axis*axis/0.004)*np.clip((.86-r)/.39,0,1)
        mask=np.maximum(mask,arms*.65)
    mask*=np.clip((.975-r)/.14,0,1)
    rgba=np.empty((S,S,4),np.uint8);rgba[:,:,:3]=255;rgba[:,:,3]=(np.clip(mask,0,1)*255).astype(np.uint8)
    atlas[(i//2)*S:(i//2+1)*S,(i%2)*S:(i%2+1)*S]=rgba
path=Path(__file__).resolve().parents[2]/'src/client/resources/assets/basedefense/textures/environment/snowflakes.png'
Image.fromarray(atlas).save(path,optimize=True)
path.with_suffix('.png.mcmeta').write_text('{"texture":{"blur":true,"clamp":true}}\n')
