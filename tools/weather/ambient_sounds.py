"""Original seamless non-musical air/pressure sound effects. No external audio assets."""
import numpy as np
from pathlib import Path
import subprocess
from scipy.io import wavfile
from tempfile import TemporaryDirectory
root=Path(__file__).resolve().parents[2]/'src/main/resources/assets/basedefense/sounds/ambient'
rate=24000; seconds=18;n=rate*seconds
rng=np.random.default_rng(81499)
f=np.fft.rfftfreq(n,1/rate);t=np.arange(n)/rate
def noise(lo,hi):
    z=rng.normal(size=len(f))+1j*rng.normal(size=len(f))
    mask=(1-np.exp(-(f/max(lo,1))**4))*np.exp(-(f/hi)**2)
    a=np.fft.irfft(z*mask,n);return a/(np.std(a)+1e-8)
def save(name,a):
    a=np.tanh(a*.8);a*=.42/max(np.max(np.abs(a)),.01)
    with TemporaryDirectory() as tmp:
        p=Path(tmp)/'sound.wav';wavfile.write(p,rate,np.int16(a*32767))
        subprocess.run(['ffmpeg','-hide_banner','-loglevel','error','-y','-i',str(p),'-c:a','libvorbis','-q:a','4',str(root/(name+'.ogg'))],check=True)
    print(name,round(20*np.log10(np.sqrt(np.mean(a*a))),2),'dBFS')
# Broad moving underground air, filtered rustling and deep non-tonal pressure.
a=noise(38,140)*.46+noise(90,420)*.28+noise(280,1600)*.05
a*=.76+.18*np.sin(2*np.pi*t/seconds)+.06*np.cos(4*np.pi*t/seconds+.7)
save('cave_air',a)
# The quiet anomaly is a distant irregular low pulse beneath a thin band of air, not a tune.
b=noise(23,105)*.55+noise(110,280)*.14+noise(520,1150)*.022
b*=.64+.24*np.sin(2*np.pi*t/seconds+.6)+.12*np.sin(6*np.pi*t/seconds+2.3)
save('anomaly',b)
