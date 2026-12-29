"""Offline combat layers. Python + NumPy + SciPy + FFmpeg, never loaded by the game."""
import subprocess
import numpy as np
from scipy import signal

RATE=44100

def audio(args,data=None):
    return subprocess.run(["ffmpeg","-loglevel","error",*args],input=data,stdout=subprocess.PIPE,check=True).stdout

def decode(source):
    args=["-i","pipe:0"] if isinstance(source,bytes) else ["-i",str(source)]
    return np.frombuffer(audio([*args,"-ac","1","-ar",str(RATE),"-f","f32le","-"],
                               source if isinstance(source,bytes) else None),"<f4")

def filtered(x,band,mode="bandpass"):
    return signal.sosfilt(signal.butter(3,band,mode,fs=RATE,output="sos"),x)

def unit(x):
    return x/max(1e-8,np.max(np.abs(x)))

class LayerMix:
    def __init__(self,length,seed):
        self.n=round(length*RATE)
        self.rng=np.random.default_rng(seed)
        self.layers={}

    def add(self,name,start,x,gain):
        bus=self.layers.setdefault(name,np.zeros(self.n))
        i=round(start*RATE)
        if i<0 or i>=self.n:raise ValueError(start)
        bus[i:i+len(x)]+=gain*x[:self.n-i]

    def noise(self,n,band):
        return filtered(self.rng.standard_normal(n),band)

    def rush(self,start,length,peak,lo,hi,gain):
        """Moving band of air, with turbulence and independently placed maximum."""
        t=np.arange(round(length*RATE))/RATE
        travel=t/length
        env=np.where(travel<peak,(travel/peak)**1.7,((1-travel)/(1-peak))**2.6)
        gust=self.noise(len(t),(21,72))
        air=self.noise(len(t),(75,700))
        # Moving resonances use complex modulation of two low-pass noise bands.
        phase=2*np.pi*np.cumsum(lo*(hi/lo)**travel)/RATE
        for mult,w in ((1,.8),(1.87,.25)):
            air+=w*self.noise(len(t),(12,310))*np.cos(phase*mult)
        self.add("air",start,unit(air*env*(1+.31*unit(gust))),gain)

    def steel(self,start,base,decay,gain):
        """Several slightly detuned, inharmonic modes of a struck blade."""
        t=np.arange(round(5*decay*RATE))/RATE
        x=np.zeros_like(t)
        for ratio,level in ((1,.3),(1.43,1),(2.37,.78),(3.91,.48),(5.42,.29),(7.86,.12)):
            f=base*ratio
            for detune in (1,1+self.rng.uniform(.002,.009)):
                phase=2*np.pi*f*detune*(t+.00012*(1-np.exp(-t*110)))
                x+=level*np.sin(phase+self.rng.uniform(-3,3))*np.exp(-t*ratio**.45/decay)
        self.add("metal",start,unit(x*(1-np.exp(-t*3800))),gain)

    def fracture(self,start,length,count,band,gain):
        """Uneven splinters. High grains die out first, separated chips trail off."""
        x=np.zeros(round((length+.035)*RATE))
        for j in range(count):
            offset=(j/count)**2*self.rng.uniform(.76,1)
            i=round(offset*length*RATE)
            t=np.arange(round(.032*RATE))/RATE
            dry=self.noise(len(t),band)
            env=(1-np.exp(-t*4800))*np.exp(-t/self.rng.uniform(.001,.008))
            x[i:i+len(t)]+=dry*env*(1-.64*offset)
        self.add("crack",start,unit(x),gain)

    def body(self,start,pitch,length,gain):
        t=np.arange(round(length*RATE))/RATE
        phase=2*np.pi*pitch*(t+.012*(1-np.exp(-t*160)))
        x=np.sin(phase)+.31*np.sin(phase*2.11)+1.8*self.noise(len(t),(80,530))
        self.add("body",start,unit(x*(1-np.exp(-t*1300))*np.exp(-5*t/length)),gain)

    def bounce(self,delays):
        # Short, asymmetric early reflections, kept off the bass bus.
        dry=sum(x for name,x in self.layers.items() if name in ("crack","air","metal"))
        for delay,gain in delays:
            self.add("room",delay,filtered(dry,(410,4850)),gain)

    def bake(self,path,ceiling,stems=None):
        y=filtered(sum(self.layers.values()),33,"highpass")
        y[-1323:]*=np.linspace(1,0,1323)
        y[:24]*=np.linspace(0,1,24)
        y=unit(np.tanh(y*3.65))*ceiling
        def save(x,out,codec):
            audio(["-y","-f","f32le","-ac","1","-ar",str(RATE),"-i","-",*codec,str(out)],x.astype("<f4").tobytes())
        if stems:
            stems.mkdir(exist_ok=True,parents=True)
            for name,x in self.layers.items():
                save(x,stems/(name+".wav"),["-c:a","pcm_f32le"])
        path.parent.mkdir(exist_ok=True,parents=True)
        save(y,path,["-c:a","libvorbis","-q:a","6","-fflags","+bitexact"])
