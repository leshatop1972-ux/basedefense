"""Render the existing terrain GLSL with a synthetic top-down chunk plane."""
import numpy as np
from shader_check import gl, texture, compiled, U, I, F, P, c, loc
w=h=192
plane=np.dtype([('pos',np.float32,3),('color',np.float32,4),('uv',np.float32,2),('light',np.int32,2),('normal',np.float32,3)])
corners=[(-260,0,-260),(260,0,-260),(260,0,260),(-260,0,-260),(260,0,260),(-260,0,260)]
vertices=np.zeros(6,dtype=plane)
vertices['pos']=corners;vertices['color']=[.76,.83,.66,1];vertices['uv']=[.5,.5]
vertices['light']=[0,240];vertices['normal']=[0,1,0]
vao=U();vbo=U();gl('glGenVertexArrays',None,I,c.POINTER(U))(1,c.byref(vao));gl('glBindVertexArray',None,U)(vao)
gl('glGenBuffers',None,I,c.POINTER(U))(1,c.byref(vbo));gl('glBindBuffer',None,U,U)(0x8892,vbo)
p=compiled['weather_terrain'];gl('glUseProgram',None,U)(p)
for name,key,size,integer in [('Position','pos',3,False),('Color','color',4,False),('UV0','uv',2,False),('UV2','light',2,True),('Normal','normal',3,False)]:
    a=gl('glGetAttribLocation',I,U,c.c_char_p)(p,name.encode());gl('glEnableVertexAttribArray',None,U)(a)
    off=plane.fields[key][1]
    if integer:gl('glVertexAttribIPointer',None,U,I,U,I,P)(a,size,0x1404,plane.itemsize,off)
    else:gl('glVertexAttribPointer',None,U,I,U,U,I,P)(a,size,0x1406,0,plane.itemsize,off)
white=np.full((16,16,4),255,np.uint8)
gl('glActiveTexture',None,U)(0x84c0);atlas=texture(16,16,0x8058,0x1908,0x1401,white.ctypes.data)
gl('glActiveTexture',None,U)(0x84c2);light=texture(16,16,0x8058,0x1908,0x1401,white.ctypes.data)
gl('glActiveTexture',None,U)(0x84c0);out=texture(w,h,0x8058,0x1908,0x1401)
# Synthetic alpha mask, not a copy of the game's cloud texture.
mask=np.full((256,256,4),255,np.uint8);mask[:,:,3]=0
mask[0:12,0:10,3]=255
mask[10:24,10:19,3]=255
mask[248:256,248:256,3]=255
gl('glActiveTexture',None,U)(0x84c1);cloud=texture(256,256,0x8058,0x1908,0x1401,mask.ctypes.data)
for unit,tex in enumerate([atlas,cloud,light]):
    gl('glActiveTexture',None,U)(0x84c0+unit);gl('glBindTexture',None,U,U)(0x0de1,tex);gl('glUniform1i',None,I,I)(loc(p,('Sampler'+str(unit)).encode()),unit)
fb=U();gl('glGenFramebuffers',None,I,c.POINTER(U))(1,c.byref(fb));gl('glBindFramebuffer',None,U,U)(0x8d40,fb)
gl('glFramebufferTexture2D',None,U,U,U,U,I)(0x8d40,0x8ce0,0x0de1,out,0)
assert gl('glCheckFramebufferStatus',U,U)(0x8d40)==0x8cd5
gl('glViewport',None,I,I,I,I)(0,0,w,h);gl('glDisable',None,U)(0x0be2);gl('glDisable',None,U)(0x0b71);gl('glDisable',None,U)(0x0b44)
proj=np.zeros((4,4),np.float32);proj[0,0]=1/260;proj[1,2]=1/260;proj[2,1]=1;proj[3,3]=1
def matrix(name,m):
    m=np.ascontiguousarray(m.T,np.float32);gl('glUniformMatrix4fv',None,I,I,U,c.POINTER(F))(loc(p,name.encode()),1,0,m.ctypes.data_as(c.POINTER(F)))
matrix('ModelViewMat',np.eye(4,dtype=np.float32));matrix('ProjMat',proj)
def u(k,v):
    a=v if isinstance(v,tuple) else (v,)
    gl('glUniform%df'%len(a),None,I,*([F]*len(a)))(loc(p,k.encode()),*a)
for k,v in dict(ChunkOffset=(0.,0.,0.),ColorModulator=(1.,1.,1.,1.),FogColor=(0.,0.,0.,0.),FogStart=0.,FogEnd=10000.,SurfaceOrigin=(1292.,1598.,.4,.6),WaterPhase=(0.,0.,0.),WeatherWet=0.,WeatherDay=1.,WeatherFlash=0.,Cutout=0.,WeatherRain=0.,SunDir=(.5,.866,0.),Twilight=0.,StormViolet=0.,CloudHeight=128.).items():u(k,v)
gl('glUniform1i',None,I,I)(loc(p,b'FogShape'),0)
def run(strength,offset,sky=240,block=0):
    vertices['light']=[block,sky]
    gl('glBufferData',None,U,c.c_size_t,P,U)(0x8892,vertices.nbytes,vertices.ctypes.data,0x88e4)
    u('ShadowStrength',strength);u('CloudPhase',offset)
    gl('glDrawArrays',None,U,I,I)(0x0004,0,6)
    im=np.empty((h,w,4),np.uint8);gl('glReadPixels',None,I,I,I,I,U,U,P)(0,0,w,h,0x1908,0x1401,im.ctypes.data)
    return im
clear=run(0.,(0.,0.));shadow=run(.24,(0.,0.));moved=run(.24,(80./3072.,50./3072.))
cave=run(.24,(0.,0.),0);cave_base=run(0.,(0.,0.),0)
lamp=run(.24,(0.,0.),240,240)
delta=clear[:,:,:3].astype(float)-shadow[:,:,:3]
assert 8<delta.max()<60 and delta.min()>=0 and delta[:,:,1].std()>2
assert np.abs(moved.astype(float)-shadow).mean()>1
assert np.array_equal(cave,cave_base)
assert (clear[:,:,1].astype(float)-lamp[:,:,1]).mean()<delta[:,:,1].mean()*.4
assert gl('glGetError',U)()==0
# Projected mask must give no shadow above the layer or when cloud coverage is off.
u('CloudHeight',-1.)
assert np.array_equal(run(.24,(0.,0.)),clear)
u('CloudHeight',128.)
assert np.array_equal(run(.24,(0.,0.)),run(.24,(1.,1.)))
assert np.abs(run(.24,(.9999999,0.)).astype(float)-run(.24,(.0000001,0.))).mean()<.10
# Alpha is authoritative: RGB is white everywhere, including clear parts.
assert delta[:,:,1].min()==0 and delta[:,:,1].max()>40
print('Vanilla-aligned moving cloud mask, wrap, height and underground/block light protection verified.')

# Sub-pixel camera motion over the old 4096-block seams, the new periodic grain
# boundary and the old 12000-second clock wrap must not change surface patterns.
import math
def surface(x,z,t):
    u('SurfaceOrigin',(x*1.7%4096,z*1.7%4096,x*.79%1,z*.79%1))
    u('WaterPhase',((x*8.7+z*4.6+t*3.3)%(2*math.pi),
                   (z*7.2-x*3.1-t*2.7)%(2*math.pi),(t*5.1)%(2*math.pi)))
    return run(0.,(0.,0.))
for cutout in (0.,-1.):
    u('Cutout',cutout);u('WeatherWet',.98);u('WeatherRain',.9)
    vertices['color']=[.28,.85,.92,1.]
    for x,z,t,dx,dz,dt in [(4096.,-940.,700.,1e-4,0,0),(-4096.,940.,700.,1e-4,0,0),
                            (4096/1.7,940.,700.,1e-4,0,0),(760.,1/.79,700.,0,1e-4,0),
                            (760.,940.,12000.,0,0,1e-4)]:
        a=surface(x-dx,z-dz,t-dt);b=surface(x+dx,z+dz,t+dt)
        delta=np.abs(a.astype(float)-b)
        assert delta.mean()<.12 and np.percentile(delta,99)<2,(cutout,x,z,t,delta.mean())
print('Wet terrain and water stable across spatial and time phase boundaries.')
