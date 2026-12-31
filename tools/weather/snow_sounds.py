"""Original periodic snow ambience; four independent, loop-safe environmental layers."""
from pathlib import Path
import numpy as np
from scipy.io import wavfile
import tempfile,subprocess,json
SR=24000
ROOT=Path(__file__).resolve().parents[2]/'src/main/resources/assets/basedefense'
T=12
n=SR*T;t=np.arange(n)/SR
rng=np.random.default_rng(7351922)
def band(lo,hi):
    freqs=np.fft.rfftfreq(n,1/SR)
    filt=1/np.sqrt((1+(lo/np.maximum(freqs,1))**8)*(1+(freqs/hi)**8))
    x=np.fft.irfft(np.fft.rfft(rng.normal(0,1,n))*filt,n)
    return x/(np.std(x)+1e-9)
def gust(k,phase):
    a=2*np.pi*t/T
    return .64+.22*np.sin(a*k+phase)+.10*np.sin(a*(k+2)-phase)+.04*np.sin(a*(k+7))
def save(name,x,peak):
    x=np.tanh(x*.48);x*=peak/np.max(np.abs(x))
    with tempfile.NamedTemporaryFile(suffix='.wav') as f:
        wavfile.write(f.name,SR,(x*32767).astype(np.int16))
        subprocess.run(['ffmpeg','-v','error','-y','-i',f.name,'-c:a','libvorbis','-q:a','2',str(ROOT/'sounds/weather'/f'{name}.ogg')],check=True)
    print(name,round(20*np.log10(np.sqrt(np.mean(x*x))),1),'dBFS')
# Sparse high-frequency powder hiss, not wet drops/patter. Periodic filters avoid loop clicks.
save('snow',(.45*band(180,950)+.35*band(1200,5600)+.18*band(55,180))*gust(2,.5),.51)
# Wide gust fronts with airy resonance in the wind, no music/tones.
save('blizzard',(.67*band(34,220)+.53*band(150,940)+.33*band(550,2600)+.10*band(2500,6400))*gust(3,1.7)+.25*band(90,460)*gust(1,2.4),.73)
save('snow_drift',(.48*band(620,2800)+.49*band(1450,7200))*gust(5,3.4)*gust(2,.8),.57)
save('snow_shelter',(.73*band(35,300)+.31*band(130,860)+.12*band(480,1500))*gust(2,1.1),.62)
p=ROOT/'sounds.json'
s=p.read_text();data=json.loads(s)
names=['snow','blizzard','snow_drift','snow_shelter']
new={f'weather.{name}':{'sounds':[{'name':f'basedefense:weather/{name}','stream':False}]} for name in names}
if any(k in data for k in new):
    data.update(new);p.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n')
else:p.write_text(s[:s.rfind('}')].rstrip().rstrip(',')+',\n'+json.dumps(new,indent=2)[2:-2]+'\n}\n')
