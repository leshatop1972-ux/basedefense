"""Render the retained atmospheric sky (the actual cloud mesh belongs to Minecraft)."""
from pathlib import Path
import math
import numpy as np
from PIL import Image
from shader_check import gl, texture, compiled, U, I, F, P, c, loc

w,h=640,360
sky=compiled['weather_sky']
atlas=np.ascontiguousarray(Image.open(Path(__file__).resolve().parents[2]/'src/client/resources/assets/basedefense/textures/environment/cloud_volume.png').convert('RGB'))
noise=texture(atlas.shape[1],atlas.shape[0],0x8051,0x1907,0x1401,atlas.ctypes.data)
def linear(t):
    gl('glBindTexture',None,U,U)(0x0DE1,t)
    for k in (0x2801,0x2800):gl('glTexParameteri',None,U,U,I)(0x0DE1,k,0x2601)
linear(noise)
target=texture(w,h,0x8058,0x1908,0x1401)
fb=U();gl('glGenFramebuffers',None,I,c.POINTER(U))(1,c.byref(fb))
gl('glBindFramebuffer',None,U,U)(0x8d40,fb)
def attach(t,width,height):
    gl('glFramebufferTexture2D',None,U,U,U,U,I)(0x8d40,0x8ce0,0x0de1,t,0)
    assert gl('glCheckFramebufferStatus',U,U)(0x8d40)==0x8cd5
    gl('glViewport',None,I,I,I,I)(0,0,width,height)
    gl('glDisable',None,U)(0x0be2)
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

# Synthetic ordinary sky, with square celestial markers and a nonuniform horizon.
# This is not game artwork: it detects any unexpected alteration of the destination.
yy,xx=np.indices((h,w))
vanilla=np.empty((h,w,4),np.uint8)
vanilla[:,:,0]=35+yy*68//h;vanilla[:,:,1]=65+yy*85//h;vanilla[:,:,2]=102+yy*95//h
vanilla[:,:,3]=255
vanilla[40:62,105:127,:3]=[240,230,180]
vanilla[82:90,280:288,:3]=[230,230,245]
vanilla[100:103,350:353,:3]=[200,215,240]
vanilla=np.ascontiguousarray(vanilla)
def smooth(lo,hi,x):
    t=max(0.,min(1.,(x-lo)/(hi-lo)))
    return t*t*(3-2*t)
def run(name,origin=(760.,77.,940.),forward=(0,.25,-1),sun=(.5,.866,0),rain=0.,day=1.,twilight=0.,violet=0.,flash=0.,eternal=0.,snow=0.,horizon=(.56,.70,.85),aurora=0.,anomaly=0.,kind=0.,save=False,composite=True):
    common=dict(Rain=rain,Snow=snow,Day=day,Twilight=twilight,StormViolet=violet,StormFlash=flash,Eternal=eternal,Horizon=horizon,SunDir=sun,WeatherSkyStrength=smooth(.66,.87,rain))
    attach(target,w,h)
    if composite:
        gl('glBindTexture',None,U,U)(0x0de1,target)
        gl('glTexSubImage2D',None,U,I,I,I,I,I,U,U,P)(0x0de1,0,0,0,w,h,0x1908,0x1401,vanilla.ctypes.data)
        gl('glEnable',None,U)(0x0be2)
        gl('glBlendFunc',None,U,U)(1,0x0303) # GL_ONE, GL_ONE_MINUS_SRC_ALPHA
    program(sky,forward,noise,dict(common,Clock=100.,CameraXZ=(origin[0]/450.,origin[2]/450.),CameraHeight=origin[1],Aurora=aurora,Anomaly=anomaly,AnomalyKind=kind))
    img=read(w,h)
    if composite:assert np.all(img[:,:,3]==255),name
    if save:Image.fromarray(img[:,:,:3]).save('/tmp/bd-sky-'+name+'.png')
    return img

if __name__=='__main__':
    import sys
    save='--images' in sys.argv
    base=run('day',save=save)
    assert np.array_equal(base,vanilla[::-1]),'ordinary sky must remain byte-identical'
    for name,settings in [
        ('sunset',dict(forward=(-1,.15,0),sun=(-.985,.173,0),day=.5,twilight=1.)),
        ('dawn',dict(forward=(1,.15,0),sun=(.985,.173,0),day=.5,twilight=1.)),
        ('night',dict(sun=(.2,-.98,0),day=0.)),
        ('drizzle',dict(rain=.13)),('rain',dict(rain=.58)),('snow',dict(rain=.58,snow=.58))]:
        assert np.array_equal(run(name,save=save,**settings),base),name
    storm=run('storm',rain=1.,violet=.8,horizon=(.31,.29,.42),save=save)
    assert np.abs(base[:,:,:3].astype(float)-storm[:,:,:3]).mean()>15,'storm sky changes'
    # Regional emission layers must not replace the vanilla background or darken markers.
    night=run('night',sun=(.2,-.98,0),day=0.,horizon=(.03,.04,.08),save=save)
    aurora=run('aurora',sun=(.2,-.98,0),day=0.,aurora=1.,horizon=(.03,.04,.08),save=save)
    quiet=run('anomaly',sun=(.2,-.98,0),day=0.,anomaly=1.,horizon=(.03,.04,.08),save=save)
    shimmer=run('shimmer',sun=(.2,-.98,0),day=0.,anomaly=1.,kind=1.,horizon=(.03,.04,.08),save=save)
    assert (aurora[:,:,1].astype(float)-night[:,:,1]).max()>15,'visible aurora'
    assert np.min(aurora.astype(float)-night)>=0,'aurora must only add light'
    horizon_row=int(h*(.5+.25*focal*.5))+1
    assert np.abs(aurora[horizon_row:].astype(float)-night[horizon_row:]).max()<=2,'no aurora below horizon'
    assert np.abs(quiet.astype(float)-night).max()>5 and np.abs(shimmer.astype(float)-quiet).max()>5,'distinct anomalies'
    glow=run('glow-alpha',day=0.,aurora=1.,anomaly=1.,composite=False)
    assert glow[:,:,3].max()==0 and glow[:,:,:3].max()>15,'emission only, no background replacement'
    blizzard=run('blizzard',rain=1.,snow=1.,horizon=(.54,.60,.68),save=save)
    assert np.abs(base.astype(float)-blizzard).mean()>2 and np.abs(storm.astype(float)-blizzard).mean()>2
    flash=run('flash',rain=1.,flash=.85,violet=.8,horizon=(.42,.37,.53),save=save)
    assert flash[:,:,:3].mean()>storm[:,:,:3].mean()
    fog=run('eternal',eternal=1.,horizon=(.33,.35,.39),save=save)
    assert np.abs(fog.astype(float)-base).mean()>10
    for sequence in ([.66,.70,.74,.78,.82,.87],[0,.15,.35,.55,.75,1.]):
        last=-1
        for value in sequence:
            rgba=run('transition',composite=False,**({'rain':value} if sequence[0] else {'eternal':value}))
            alpha=rgba[:,:,3].mean()
            assert alpha>=last and (alpha-last<=100),value
            last=alpha
        assert last==255,last
    print('Ordinary sky byte-identical at all times, smooth storm/fog opacity, aurora/anomalies emission-only.')
