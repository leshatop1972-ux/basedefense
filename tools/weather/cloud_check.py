"""Render the real two-pass sky through Mesa, with cloud/horizon/altitude regressions."""
from pathlib import Path
import math
import numpy as np
from PIL import Image
from shader_check import gl, texture, compiled, U, I, F, P, c, loc

w,h=640,360
cw,ch=w,h
cloud=compiled['weather_clouds'];sky=compiled['weather_sky']
atlas=np.ascontiguousarray(Image.open(Path(__file__).resolve().parents[2]/'src/client/resources/assets/basedefense/textures/environment/cloud_volume.png').convert('RGB'))
noise=texture(atlas.shape[1],atlas.shape[0],0x8051,0x1907,0x1401,atlas.ctypes.data)
def linear(t):
    gl('glBindTexture',None,U,U)(0x0DE1,t)
    for k in (0x2801,0x2800):gl('glTexParameteri',None,U,U,I)(0x0DE1,k,0x2601)
linear(noise)
layer=texture(cw,ch,0x8058,0x1908,0x1401);linear(layer)
normal_layer=texture(w*3//4,h*3//4,0x8058,0x1908,0x1401);linear(normal_layer)
target=texture(w,h,0x8058,0x1908,0x1401)
fb=U();gl('glGenFramebuffers',None,I,c.POINTER(U))(1,c.byref(fb))
gl('glBindFramebuffer',None,U,U)(0x8d40,fb)
def attach(t,width,height):
    gl('glFramebufferTexture2D',None,U,U,U,U,I)(0x8d40,0x8ce0,0x0de1,t,0)
    assert gl('glCheckFramebufferStatus',U,U)(0x8d40)==0x8cd5
    gl('glViewport',None,I,I,I,I)(0,0,width,height)
    gl('glDisable',None,U)(0x0be2)  # cloud output is already premultiplied
    gl('glClearColor',None,F,F,F,F)(0,0,0,0);gl('glClear',None,U)(0x4000)
vao=U();buf=U();gl('glGenVertexArrays',None,I,c.POINTER(U))(1,c.byref(vao));gl('glBindVertexArray',None,U)(vao)
gl('glGenBuffers',None,I,c.POINTER(U))(1,c.byref(buf));gl('glBindBuffer',None,U,U)(0x8892,buf)
faces=[[0,1,3,2],[5,4,6,7],[4,0,2,6],[1,5,7,3],[2,3,7,6],[4,5,1,0]]
data=[]
for face in faces:
    for i in [0,1,2,0,2,3]:
        k=face[i];v=np.array([1 if k&1 else -1,1 if k&2 else -1,1 if k&4 else -1],np.float32)
        data.extend([*v*32,*((v+1)/2),1])
data=np.array(data,np.float32)
gl('glBufferData',None,U,c.c_size_t,P,U)(0x8892,data.nbytes,data.ctypes.data,0x88e4)
focal=1/math.tan(math.radians(75)/2)
proj=np.array([[focal/(w/h),0,0,0],[0,focal,0,0],[0,0,-1.001,-.1],[0,0,-1,0]],np.float32)
def program(p,forward,tex,uniforms):
    gl('glUseProgram',None,U)(p)
    for name,size,offset in [(b'Position',3,0),(b'Color',4,12)]:
        a=gl('glGetAttribLocation',I,U,c.c_char_p)(p,name)
        gl('glEnableVertexAttribArray',None,U)(a);gl('glVertexAttribPointer',None,U,I,U,U,I,P)(a,size,0x1406,0,28,offset)
    gl('glActiveTexture',None,U)(0x84c0);gl('glBindTexture',None,U,U)(0x0DE1,tex)
    gl('glUniform1i',None,I,I)(loc(p,b'Sampler0'),0)
    if p==sky:
        gl('glActiveTexture',None,U)(0x84c1);gl('glBindTexture',None,U,U)(0x0DE1,noise)
        gl('glUniform1i',None,I,I)(loc(p,b'Sampler1'),1)
        gl('glActiveTexture',None,U)(0x84c0)
    forward=np.array(forward,np.float32);forward/=np.linalg.norm(forward)
    right=np.cross(forward,[0,1,0]);right/=np.linalg.norm(right)
    up=np.cross(right,forward)
    view=np.eye(4,dtype=np.float32);view[0,:3]=right;view[1,:3]=up;view[2,:3]=-forward
    for name,m in [(b'ModelViewMat',view),(b'ProjMat',proj)]:
        m=np.ascontiguousarray(m.T,np.float32)
        gl('glUniformMatrix4fv',None,I,I,U,c.POINTER(F))(loc(p,name),1,0,m.ctypes.data_as(c.POINTER(F)))
    for k,v in uniforms.items():
        index=loc(p,k.encode())
        if index<0:continue
        vals=v if isinstance(v,tuple) else (v,)
        gl('glUniform%df'%len(vals),None,I,*([F]*len(vals)))(index,*vals)
    gl('glDrawArrays',None,U,I,I)(0x0004,0,len(data)//7)
def read(width,height):
    out=np.empty((height,width,4),np.uint8)
    gl('glReadPixels',None,I,I,I,I,U,U,P)(0,0,width,height,0x1908,0x1401,out.ctypes.data)
    return out[::-1].copy()

def run(name,origin=(760.,77.,940.),forward=(0,.25,-1),sun=(.5,.866,0),rain=0.,day=1.,twilight=0.,violet=0.,flash=0.,eternal=0.,detail=2.,snow=0.,horizon=(.56,.70,.85),aurora=0.,anomaly=0.,kind=0.,clouds=True,save=False):
    common=dict(Rain=rain,Snow=snow,Day=day,Twilight=twilight,StormViolet=violet,StormFlash=flash,Eternal=eternal,Horizon=horizon,SunDir=sun)
    surface,sw,sh=(normal_layer,w*3//4,h*3//4) if detail<1.5 else (layer,cw,ch)
    attach(surface,sw,sh)
    program(cloud,forward,noise,dict(common,CameraOrigin=origin,CloudOffset=(92.,48.),Detail=detail))
    alpha=read(sw,sh)
    attach(target,w,h)
    program(sky,forward,surface,dict(common,Clock=100.,CameraXZ=(origin[0]/450.,origin[2]/450.),CameraHeight=origin[1],MoonPhase=1.,CloudLayer=float(clouds),Aurora=aurora,Anomaly=anomaly,AnomalyKind=kind,TargetSize=(w,h)))
    img=read(w,h)
    if save:Image.fromarray(img[:,:,:3]).save('/tmp/bd-volume-'+name+'.png')
    print(name,'nonzero',round(float((alpha[:,:,3]>12).mean()),3),'opaque',round(float((alpha[:,:,3]>220).mean()),3),'max',alpha[:,:,3].max())
    assert np.all(alpha[:,:,:3]<=alpha[:,:,3,None]+0.5),'non-premultiplied color'
    return alpha,img

if __name__=='__main__':
    import sys
    save='--images' in sys.argv
    clear,base=run('day',save=save)
    shifted,_=run('shifted',origin=(820.,77.,940.),save=save)
    higher,_=run('higher',origin=(760.,170.,940.),save=save)
    above,_=run('above',origin=(760.,310.,940.),forward=(0,-.35,-1),save=save)
    below,_=run('below',forward=(0,-2,-1),save=save)
    horizon,_=run('horizon',forward=(0,0,-1),save=save)
    storm,_=run('storm',rain=1.,violet=.8,horizon=(.31,.29,.42),save=save)
    run('sunset',forward=(-1,.15,0),sun=(-.985,.173,0),day=.5,twilight=1.,horizon=(.65,.35,.29),save=save)
    run('dawn',forward=(1,.15,0),sun=(.985,.173,0),day=.5,twilight=1.,horizon=(.64,.43,.42),save=save)
    _,night=run('night',sun=(.2,-.98,0),day=0.,horizon=(.03,.04,.08),save=save)
    _,aurora=run('aurora',sun=(.2,-.98,0),day=0.,aurora=1.,horizon=(.03,.04,.08),save=save)
    _,open_aurora=run('aurora_open',sun=(.2,-.98,0),day=0.,aurora=1.,clouds=False,horizon=(.03,.04,.08),save=save)
    _,quiet=run('anomaly',sun=(.2,-.98,0),day=0.,anomaly=1.,horizon=(.03,.04,.08),save=save)
    _,shimmer=run('shimmer',sun=(.2,-.98,0),day=0.,anomaly=1.,kind=1.,horizon=(.03,.04,.08),save=save)
    assert (aurora[:,:,1].astype(float)-night[:,:,1]).max()>15,'visible aurora'
    # The camera is tilted upward by atan(.25); actual horizon is not the image center.
    horizon_row=int(h*(.5+.25*focal*.5))+1
    assert np.abs(aurora[horizon_row:].astype(float)-night[horizon_row:]).max()<=2,'no aurora below horizon'
    assert np.abs(quiet.astype(float)-night).max()>5 and np.abs(shimmer.astype(float)-quiet).max()>5,'distinct anomalies'
    print('Aurora and two anomaly palettes verified.')
    snowfall,_=run('snow',rain=.58,snow=.58,horizon=(.50,.56,.64),save=save)
    blizzard,_=run('blizzard',rain=1.,snow=1.,horizon=(.54,.60,.68),save=save)
    assert blizzard[:,:,3].mean()>snowfall[:,:,3].mean()
    run('flash',rain=1.,flash=.85,violet=.8,horizon=(.42,.37,.53),save=save)
    fog,_=run('eternal',eternal=1.,horizon=(.33,.35,.39),save=save)
    normal,_=run('normal',detail=1,save=save)
    assert clear[:,:,3].max()>100
    assert np.mean(np.abs(clear[:,:,3].astype(float)-shifted[:,:,3]))>5
    assert higher[:,:,3].max()>100 and above[:,:,3].max()>100
    assert below[:,:,3].max()==0 and horizon[ch//2:,:,3].max()==0
    assert storm[:,:,3].mean()>clear[:,:,3].mean()
    assert fog[:,:,3].max()==0
    assert normal[:,:,3].max()>100
    print('Volume parallax, altitude, horizon clipping, storm density, eternal fog and normal mode verified.')
