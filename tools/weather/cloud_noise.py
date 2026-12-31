"""Generate periodic 48^3 RGB volume data packed as padded bilinear 2D slices."""
from pathlib import Path
import numpy as np
from PIL import Image

N=48
rng=np.random.default_rng(81752)
grid=np.indices((N,N,N),dtype=np.float32).transpose(1,2,3,0)/N
def value(cells):
    lattice=rng.random((cells,cells,cells),dtype=np.float32)
    p=grid*cells; i=p.astype(int); f=p-i; f=f*f*(3-2*f)
    out=np.zeros(grid.shape[:3],np.float32)
    for x in (0,1):
        for y in (0,1):
            for z in (0,1):
                d=np.array([x,y,z])
                w=np.prod(np.where(d,f,1-f),axis=-1)
                j=(i+d)%cells
                out+=w*lattice[j[...,0],j[...,1],j[...,2]]
    return out
def cells(n):
    points=rng.uniform(.18,.82,(n,n,n,3)).astype(np.float32)
    p=grid*n; i=p.astype(int)
    d2=np.full(grid.shape[:3],100.,np.float32)
    for x in (-1,0,1):
        for y in (-1,0,1):
            for z in (-1,0,1):
                j=i+[x,y,z]; a=j%n
                delta=j+points[a[...,0],a[...,1],a[...,2]]-p
                d2=np.minimum(d2,np.sum(delta*delta,axis=-1))
    return np.clip(1-np.sqrt(d2)*.91,0,1)
r=.58*value(4)+.25*value(8)+.12*value(16)+.05*value(24)
g=.62*cells(4)+.27*cells(8)+.11*cells(16)
b=.48*cells(8)+.28*cells(16)+.14*value(24)+.10*cells(24)
volume=np.uint8(np.clip(np.stack([r,g,b],axis=-1),0,1)*255+.5)
# grid axis 0 is x, 1 is y, 2 is z; texture rows are y. Wrap the one-texel border.
atlas=np.zeros((6*(N+2),8*(N+2),3),np.uint8)
for z in range(N):
    tile=np.pad(volume[:,:,z,:].transpose(1,0,2),((1,1),(1,1),(0,0)),mode='wrap')
    y,x=divmod(z,8);atlas[y*(N+2):(y+1)*(N+2),x*(N+2):(x+1)*(N+2)]=tile
path=Path(__file__).resolve().parents[2]/'src/client/resources/assets/basedefense/textures/environment/cloud_volume.png'
path.parent.mkdir(parents=True,exist_ok=True)
Image.fromarray(atlas).save(path,optimize=True)
print(path,atlas.shape)
