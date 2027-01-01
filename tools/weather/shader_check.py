import os,ctypes as c
from pathlib import Path
os.environ['EGL_PLATFORM']='surfaceless'
E=c.CDLL('libEGL.so.1'); G=c.CDLL('libGL.so.1')
P=c.c_void_p; I=c.c_int; U=c.c_uint
def bind(lib,name,restype,*args):
 f=getattr(lib,name);f.restype=restype;f.argtypes=list(args);return f
get=bind(E,'eglGetDisplay',P,P)
init=bind(E,'eglInitialize',U,P,c.POINTER(I),c.POINTER(I))
choose=bind(E,'eglChooseConfig',U,P,c.POINTER(I),c.POINTER(P),I,c.POINTER(I))
bindAPI=bind(E,'eglBindAPI',U,U)
create=bind(E,'eglCreateContext',P,P,P,P,c.POINTER(I))
make=bind(E,'eglMakeCurrent',U,P,P,P,P)
d=get(None);a,b=I(),I(); assert init(d,c.byref(a),c.byref(b)), 'egl init'
assert bindAPI(0x30a2) # OpenGL
config=P(); n=I()
attrs=(I*9)(0x3033,1,0x3040,8,0x3024,8,0x3023,8,0x3038)
assert choose(d,attrs,c.byref(config),1,c.byref(n)) and n.value
context=create(d,config,None,(I*5)(0x3098,3,0x30fb,2,0x3038)); assert context
assert make(d,None,None,context)
glCreateShader=bind(G,'glCreateShader',U,U)
glShaderSource=bind(G,'glShaderSource',None,U,I,c.POINTER(c.c_char_p),c.POINTER(I))
glCompileShader=bind(G,'glCompileShader',None,U)
glGetShaderiv=bind(G,'glGetShaderiv',None,U,U,c.POINTER(I))
glGetShaderInfoLog=bind(G,'glGetShaderInfoLog',None,U,I,c.POINTER(I),c.c_char_p)
glCreateProgram=bind(G,'glCreateProgram',U)
glAttachShader=bind(G,'glAttachShader',None,U,U)
glLinkProgram=bind(G,'glLinkProgram',None,U)
glGetProgramiv=bind(G,'glGetProgramiv',None,U,U,c.POINTER(I))
glGetProgramInfoLog=bind(G,'glGetProgramInfoLog',None,U,I,c.POINTER(I),c.c_char_p)
root=Path(__file__).resolve().parents[2] / 'src/client/resources/assets/basedefense/shaders/core'
compiled={}
for name in ['weather_sky','weather_clouds','weather_wet','weather_terrain','weather_fog','weather_fog_composite']:
    prog=glCreateProgram()
    for typ,ext in [(0x8b31,'vsh'),(0x8b30,'fsh')]:
     s=glCreateShader(typ)
     src=c.c_char_p((root/(('weather_fog' if name=='weather_fog_composite' and ext=='vsh' else 'weather_sky' if name=='weather_clouds' and ext=='vsh' else name)+'.'+ext)).read_bytes())
     glShaderSource(s,1,c.byref(src),None);glCompileShader(s)
     status=I();glGetShaderiv(s,0x8b81,c.byref(status))
     log=c.create_string_buffer(4096);glGetShaderInfoLog(s,len(log),None,log)
     assert status.value,log.value.decode()
     glAttachShader(prog,s)
    glLinkProgram(prog);status=I();glGetProgramiv(prog,0x8b82,c.byref(status));log=c.create_string_buffer(4096);glGetProgramInfoLog(prog,len(log),None,log);assert status.value,log.value.decode()
    compiled[name]=prog
    import json
    shader_json=json.loads((root/(name+'.json')).read_text())
    loc=bind(G,'glGetUniformLocation',I,U,c.c_char_p)
    for spec in shader_json['uniforms']+shader_json['samplers']:
        assert loc(prog,spec['name'].encode())>=0, (name,spec['name'])
    print(name, 'compiled, linked, uniforms verified')

# A synthetic depth scene checks the real fog GLSL (Mesa, not Minecraft or a GPU benchmark).
import numpy as np
F=c.c_float
def gl(name,result,*args):return bind(G,name,result,*args)
def texture(w,h,internal,fmt,typ,data=None):
    t=U();gl('glGenTextures',None,I,c.POINTER(U))(1,c.byref(t))
    gl('glBindTexture',None,U,U)(0x0DE1,t)
    for k,v in [(0x2801,0x2600),(0x2800,0x2600),(0x2802,0x812f),(0x2803,0x812f)]:
        gl('glTexParameteri',None,U,U,I)(0x0DE1,k,v)
    gl('glTexImage2D',None,U,I,I,I,I,I,U,U,P)(0x0DE1,0,internal,w,h,0,fmt,typ,data)
    return t
w,h=240,40
n,f=.05,256.
focal=1./np.tan(np.radians(70)/2)
proj=np.array([[focal/(w/h),0,0,0],[0,focal,0,0],[0,0,-(f+n)/(f-n),-2*f*n/(f-n)],[0,0,-1,0]],np.float32)
# Columns with constant radial distance, not just view-Z (off-axis rays are longer).
xx,yy=np.meshgrid((np.arange(w)+.5)/w*2-1,(np.arange(h)+.5)/h*2-1)
ray_length=np.sqrt(1+(xx/proj[0,0])**2+(yy/proj[1,1])**2)
def depth_at_distance(distance):
    z=distance/ray_length
    return np.minimum(1,((f+n)/(f-n)-2*f*n/(f-n)/z)*.5+.5).astype(np.float32)
depth=np.zeros((h,w),np.float32)
for i,z in enumerate([1.,3.,7.,28.,92.,1e9]):
    depth[:,i*40:(i+1)*40]=depth_at_distance(z)[:,i*40:(i+1)*40]
source=texture(w,h,0x8cac,0x1902,0x1406,depth.ctypes.data)
target=texture(w,h,0x8058,0x1908,0x1401)
fb=U();gl('glGenFramebuffers',None,I,c.POINTER(U))(1,c.byref(fb))
gl('glBindFramebuffer',None,U,U)(0x8d40,fb)
gl('glFramebufferTexture2D',None,U,U,U,U,I)(0x8d40,0x8ce0,0x0de1,target,0)
assert gl('glCheckFramebufferStatus',U,U)(0x8d40)==0x8cd5
vao=U();buf=U();gl('glGenVertexArrays',None,I,c.POINTER(U))(1,c.byref(vao));gl('glBindVertexArray',None,U)(vao)
gl('glGenBuffers',None,I,c.POINTER(U))(1,c.byref(buf));gl('glBindBuffer',None,U,U)(0x8892,buf)
verts=np.array([[-1,-1,0,0,0],[1,-1,0,1,0],[1,1,0,1,1],[-1,-1,0,0,0],[1,1,0,1,1],[-1,1,0,0,1]],np.float32)
gl('glBufferData',None,U,c.c_size_t,P,U)(0x8892,verts.nbytes,verts.ctypes.data,0x88e4)
p=compiled['weather_fog'];gl('glUseProgram',None,U)(p)
for name,size,offset in [(b'Position',3,0),(b'UV0',2,12)]:
    a=gl('glGetAttribLocation',I,U,c.c_char_p)(p,name)
    gl('glEnableVertexAttribArray',None,U)(a);gl('glVertexAttribPointer',None,U,I,U,U,I,P)(a,size,0x1406,0,20,offset)
gl('glActiveTexture',None,U)(0x84c0);gl('glBindTexture',None,U,U)(0x0de1,source)
gl('glUniform1i',None,I,I)(loc(p,b'Sampler0'),0)
# Bind the real volume noise and a synthetic local block-light field.
from PIL import Image
atlas=np.ascontiguousarray(Image.open(root.parents[1]/'textures/environment/cloud_volume.png').convert('RGB'))
def bind_sampler(unit,tex):
    gl('glActiveTexture',None,U)(0x84c0+unit)
    gl('glBindTexture',None,U,U)(0x0de1,tex)
    gl('glUniform1i',None,I,I)(loc(p,('Sampler'+str(unit)).encode()),unit)
def linear(t):
    gl('glBindTexture',None,U,U)(0x0de1,t)
    for k in (0x2801,0x2800):gl('glTexParameteri',None,U,U,I)(0x0de1,k,0x2601)
gl('glActiveTexture',None,U)(0x84c2)
noise=texture(atlas.shape[1],atlas.shape[0],0x8051,0x1907,0x1401,atlas.ctypes.data)
linear(noise);bind_sampler(2,noise)
field=np.zeros((117,13,4),np.uint8)
for z in range(13):
    for y in range(9):
        for x in range(13):
            pos=np.array([2*x-12,2*y-8,2*z-12],float)
            val=int(255*max(0,1-np.linalg.norm(pos-[-4,0,-4])/8))
            field[z*9+y,x]=[val,0,0,255]
gl('glActiveTexture',None,U)(0x84c1)
lamp=texture(13,117,0x8058,0x1908,0x1401,field.ctypes.data)
linear(lamp);bind_sampler(1,lamp)
gl('glActiveTexture',None,U)(0x84c0)
for name,m in [(b'InverseProjection',np.linalg.inv(proj)),(b'InverseView',np.eye(4,dtype=np.float32))]:
    m=np.ascontiguousarray(m.T,dtype=np.float32)
    gl('glUniformMatrix4fv',None,I,I,U,c.POINTER(F))(loc(p,name),1,0,m.ctypes.data_as(c.POINTER(F)))
def u(k,v):
    values=v if isinstance(v,tuple) else (v,)
    gl('glUniform%df'%len(values),None,I,*([F]*len(values)))(loc(p,k.encode()),*values)
for k,v in dict(CameraOrigin=(20.,65.,-4.),MistColor=(.38,.43,.50),Clock=100.,WeatherNoiseOrigin=(3.66,-.832),Flash=0.,Exposure=1.,Detail=2.,LightOrigin=(-12.,-8.,-12.),HasLightVolume=0.).items():u(k,v)
gl('glViewport',None,I,I,I,I)(0,0,w,h)
def run(weather,eternal,light,visibility,snow=0.):
    for k,v in dict(Weather=weather,SnowStorm=snow,Eternal=eternal,LocalLight=light,Visibility=visibility).items():u(k,v)
    gl('glDrawArrays',None,U,I,I)(0x0004,0,6)
    out=np.empty((h,w,4),np.uint8)
    gl('glReadPixels',None,I,I,I,I,U,U,P)(0,0,w,h,0x1908,0x1401,out.ctypes.data)
    return [round(float(np.median(out[10:30,i*40+10:i*40+30,3]))/255,3) for i in range(6)]
rain=run(1.,0.,0.,7.)
blizzard=run(1.,0.,0.,7.,1.)
assert blizzard[3]>rain[3]*2 and blizzard[4]>rain[4] and blizzard[-1]==0
print("Blizzard alpha:",blizzard)
dark=run(0.,1.,0.,9.)
lit=run(0.,1.,1.,33.)
print('Weather alpha:',rain,'event/dark:',dark,'event/lit:',lit)
assert rain[0]<rain[4]<=.21 and rain[-1]==0.
assert dark[1]>dark[0] and dark[2]>dark[1] and dark[3]==0 and dark[-1]==0.
assert lit[1]<dark[1] and lit[2]<dark[2] and lit[4]==0.
# Periodic world-space weather noise: compare both sides of its base grid wrap.
def haze_frame(x):
    u('WeatherNoiseOrigin',(x,.4))
    run(1.,0.,0.,33.,1.)
    out=np.empty((h,w,4),np.uint8)
    gl('glReadPixels',None,I,I,I,I,U,U,P)(0,0,w,h,0x1908,0x1401,out.ctypes.data)
    return out
a=haze_frame(3199.9999);b=haze_frame(.0001)
assert np.abs(a.astype(float)-b).mean()<.12, "weather haze seam"
u('WeatherNoiseOrigin',(3.66,-.832))
print('Weather haze grid wrap verified.')
# Use a constant 6-block surface across the frame to isolate the lighting field.
z=6.
flat=depth_at_distance(z)
gl('glBindTexture',None,U,U)(0x0de1,source)
gl('glTexSubImage2D',None,U,I,I,I,I,I,U,U,P)(0x0de1,0,0,0,w,h,0x1902,0x1406,flat.ctypes.data)
u('HasLightVolume',0.);run(0.,1.,0.,33.)
base=np.empty((h,w,4),np.uint8)
gl('glReadPixels',None,I,I,I,I,U,U,P)(0,0,w,h,0x1908,0x1401,base.ctypes.data)
u('HasLightVolume',1.);run(0.,1.,0.,33.)
with_lamp=np.empty_like(base)
gl('glReadPixels',None,I,I,I,I,U,U,P)(0,0,w,h,0x1908,0x1401,with_lamp.ctypes.data)
diff=with_lamp.astype(float)-base
assert np.max(np.abs(diff[:,:,3]))<=1,"light must not thin fog"
assert diff[12:28,55:100,0].mean()>1.0, "local torch scattering"
assert abs(diff[12:28,160:210,0].mean())<1.0, "not a screen-wide glow"
print('Local light changes volume color without changing density.')
# Clear-air scattering: real block light should produce localized glow, not a full-screen haze.
u('Scattering',1.);u('Daylight',0.);u('Dungeon',0.);run(0.,0.,0.,33.)
clear_lamp=np.empty_like(base)
gl('glReadPixels',None,I,I,I,I,U,U,P)(0,0,w,h,0x1908,0x1401,clear_lamp.ctypes.data)
assert clear_lamp[:,:,3].max()>7 and clear_lamp[:,:,3].max()<=49
assert clear_lamp[12:28,55:100,3].mean()>clear_lamp[12:28,160:210,3].mean()+3
# A column of direct skylight surrounded by darkness; no block light.
shaft=np.zeros_like(field);shaft[:,:,3]=255
for zz in range(13):
    for yy in range(9):
        for xx in range(13):
            shaft[zz*9+yy,xx,1]=255 if 4<=zz<=5 and yy>=3 and 3<=xx<=5 else 0
gl('glActiveTexture',None,U)(0x84c1);gl('glBindTexture',None,U,U)(0x0de1,lamp)
gl('glTexSubImage2D',None,U,I,I,I,I,I,U,U,P)(0x0de1,0,0,0,13,117,0x1908,0x1401,shaft.ctypes.data)
gl('glActiveTexture',None,U)(0x84c0)
u('Daylight',1.);u('SunDir',(.5,.866,0.));run(0.,0.,0.,33.)
sunshaft=np.empty_like(base)
gl('glReadPixels',None,I,I,I,I,U,U,P)(0,0,w,h,0x1908,0x1401,sunshaft.ctypes.data)
print('Sunshaft alpha min/max:',sunshaft[:,:,3].min(),sunshaft[:,:,3].max())
assert sunshaft[:,:,3].max()>3 and sunshaft[:,:,3].min()==0,'localized skylight shaft'
# A real narrow opening remains visible, with a stronger warm low-sun shaft.
u('Twilight',1.);run(0.,0.,0.,33.)
twilight_shaft=np.empty_like(base)
gl('glReadPixels',None,I,I,I,I,U,U,P)(0,0,w,h,0x1908,0x1401,twilight_shaft.ctypes.data)
assert twilight_shaft[:,:,3].max()>sunshaft[:,:,3].max(),'twilight shaft not washed out'
u('Twilight',0.)
# The light-field transition itself is continuous, rather than toggling a fog plate.
previous=-1
for strength in (0.,.25,.5,.75,1.):
    u('Scattering',strength);run(0.,0.,0.,33.)
    frame=np.empty_like(base)
    gl('glReadPixels',None,I,I,I,I,U,U,P)(0,0,w,h,0x1908,0x1401,frame.ctypes.data)
    total=frame[:,:,3].sum()
    assert total>=previous and (strength!=0. or total==0)
    previous=total
print('Localized shaft and continuous intensity verified.')
# Regression for the forest/coast daytime video. Diffuse leaf shade and a
# one-sided woodland boundary are not shafts, including the longer rays.
flat_far=depth_at_distance(14.)
gl('glBindTexture',None,U,U)(0x0de1,source)
gl('glTexSubImage2D',None,U,I,I,I,I,I,U,U,P)(0x0de1,0,0,0,w,h,0x1902,0x1406,flat_far.ctypes.data)
def set_field(new):
    gl('glActiveTexture',None,U)(0x84c1);gl('glBindTexture',None,U,U)(0x0de1,lamp)
    gl('glTexSubImage2D',None,U,I,I,I,I,I,U,U,P)(0x0de1,0,0,0,13,117,0x1908,0x1401,new.ctypes.data)
    gl('glActiveTexture',None,U)(0x84c0)
def read_alpha():
    run(0.,0.,0.,33.)
    frame=np.empty_like(base)
    gl('glReadPixels',None,I,I,I,I,U,U,P)(0,0,w,h,0x1908,0x1401,frame.ctypes.data)
    return frame[:,:,3]
forest=np.zeros_like(field);forest[:,:,3]=255
shore=np.zeros_like(field);shore[:,:,3]=255
shore_z=np.zeros_like(field);shore_z[:,:,3]=255
open_air=np.zeros_like(field);open_air[:,:,3]=255;open_air[:,:,1]=255
for zz in range(13):
    for yy in range(9):
        for xx in range(13):
            # Even the bright canopy layer over shaded leaf columns must not
            # turn a broad horizontal light gradient into a white fog bank.
            forest[zz*9+yy,xx,1]=17*([9,9,9,10,12,14,15,15,15][yy])
            shore[zz*9+yy,xx,1]=17*min(15,9+max(0,xx-4)*3)
            shore_z[zz*9+yy,xx,1]=17*min(15,9+max(0,8-zz)*3)
for name,cached in [('forest',forest),('shore X',shore),('shore Z',shore_z),('open',open_air)]:
    set_field(cached)
    peak=0
    for detail in (1.,2.):
        u('Detail',detail)
        for origin in ((-12.,-8.,-12.),(-10.,-8.,-12.)):
            u('LightOrigin',origin);u('Daylight',1.);u('Dungeon',0.);u('Scattering',1.)
            alpha=read_alpha()
            peak=max(peak,int(alpha.max()))
            assert alpha.max()<=1,(name,detail,origin,'unwanted clear-weather veil',alpha.max())
    print(name,'clear-weather haze alpha, both modes:',peak)
u('Detail',2.)
u('LightOrigin',(-12.,-8.,-12.))
# Even if a recently exited cave still has its eased room signal, sunlit air
# must not inherit dust from the room. Real dark cave remains nonzero below.
u('Dungeon',.85);u('Scattering',0.);set_field(open_air)
assert read_alpha().max()==0,'dungeon dust leaking outside'
set_field(shaft)
gl('glBindTexture',None,U,U)(0x0de1,source)
gl('glTexSubImage2D',None,U,I,I,I,I,I,U,U,P)(0x0de1,0,0,0,w,h,0x1902,0x1406,flat.ctypes.data)
u('Scattering',0.);u('Dungeon',.85);run(0.,0.,0.,33.)
dungeon=np.empty_like(base)
gl('glReadPixels',None,I,I,I,I,U,U,P)(0,0,w,h,0x1908,0x1401,dungeon.ctypes.data)
assert 0<dungeon[:,:,3].mean()<12,'subtle dust'
u('Dungeon',0.);u('Scattering',0.)
print('Clear-air local lighting, skylight shafts and dungeon dust verified.')
# Restore original depth for the composition check.
gl('glBindTexture',None,U,U)(0x0de1,source)
gl('glTexSubImage2D',None,U,I,I,I,I,I,U,U,P)(0x0de1,0,0,0,w,h,0x1902,0x1406,depth.ctypes.data)
u('HasLightVolume',0.);run(0.,1.,1.,33.)
assert gl('glGetError',U)()==0
print('Depth / visibility / clear sky checks passed.')
# Verify compositing into a DIFFERENT attachment. A clear sky sample must preserve background.
fog_pixels=np.empty((h,w,4),np.uint8)
gl('glReadPixels',None,I,I,I,I,U,U,P)(0,0,w,h,0x1908,0x1401,fog_pixels.ctypes.data)
output=texture(w,h,0x8058,0x1908,0x1401)
gl('glFramebufferTexture2D',None,U,U,U,U,I)(0x8d40,0x8ce0,0x0de1,output,0)
assert gl('glCheckFramebufferStatus',U,U)(0x8d40)==0x8cd5
p=compiled['weather_fog_composite']
gl('glUseProgram',None,U)(p)
for name,size,offset in [(b'Position',3,0),(b'UV0',2,12)]:
    a=gl('glGetAttribLocation',I,U,c.c_char_p)(p,name)
    gl('glEnableVertexAttribArray',None,U)(a);gl('glVertexAttribPointer',None,U,I,U,U,I,P)(a,size,0x1406,0,20,offset)
gl('glBindTexture',None,U,U)(0x0de1,target)
gl('glUniform1i',None,I,I)(loc(p,b'Sampler0'),0)
gl('glClearColor',None,F,F,F,F)(.12,.24,.36,1.)
gl('glClear',None,U)(0x4000)
gl('glEnable',None,U)(0x0be2)
gl('glBlendFunc',None,U,U)(0x0302,0x0303)
gl('glDrawArrays',None,U,I,I)(0x0004,0,6)
out=np.empty((h,w,4),np.uint8)
gl('glReadPixels',None,I,I,I,I,U,U,P)(0,0,w,h,0x1908,0x1401,out.ctypes.data)
alpha=fog_pixels[:,:,3:4].astype(float)/255
expected=alpha*fog_pixels[:,:,:3]+(1-alpha)*np.array([.12,.24,.36])*255
assert np.max(np.abs(out[:,:,:3].astype(float)-expected))<=2
assert gl('glGetError',U)()==0
print('Separate-target alpha composition verified.')
