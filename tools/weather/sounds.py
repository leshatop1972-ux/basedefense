"""Original procedural environmental recordings (no source samples). Rebuild Ogg assets."""
from pathlib import Path
import numpy as np
from scipy.signal import fftconvolve
from scipy.io import wavfile
import subprocess, tempfile, json
SR=32000
ROOT=Path(__file__).resolve().parents[2]/'src/main/resources/assets/basedefense'
OUT=ROOT/'sounds/weather'
OUT.mkdir(parents=True,exist_ok=True)
rng=np.random.default_rng(87822319)
def noise(n,low,high):
    f=np.fft.rfftfreq(n,1/SR)
    lo=1/(1+(low/np.maximum(f,1))**6)
    hi=1/(1+(f/high)**6)
    result=np.fft.irfft(np.fft.rfft(rng.normal(0,1,n))*np.sqrt(lo*hi),n)
    return result/(np.std(result)+1e-9)
def hits(n,rate,decay,low,high,ring=0):
    impulse=np.zeros(n)
    ids=rng.integers(0,n,int(n/SR*rate))
    np.add.at(impulse,ids,rng.uniform(.12,1,len(ids))**2)
    k=max(200,int(SR*decay*6)); t=np.arange(k)/SR
    kernel=noise(k,low,high)*np.exp(-t/decay)
    if ring: kernel+=.7*np.sin(t*ring*2*np.pi)*np.exp(-t/(decay*.8))
    raw=fftconvolve(impulse,kernel)
    raw[:len(raw)-n]+=raw[n:]
    result=raw[:n]
    return result/(np.std(result)+1e-8)
def norm(x,peak=.66):
    x=np.tanh(x*.65)
    return x*(peak/(np.max(np.abs(x))+1e-9))
def save(name,x,peak=.65):
    x=norm(x,peak)
    with tempfile.NamedTemporaryFile(suffix='.wav') as f:
        wavfile.write(f.name,SR,(x*32767).astype(np.int16))
        subprocess.run(['ffmpeg','-hide_banner','-loglevel','error','-y','-i',f.name,'-c:a','libvorbis','-q:a','3',str(OUT/(name+'.ogg'))],check=True)
    print(name,round(len(x)/SR,2),'s',round(20*np.log10(np.sqrt(np.mean(x*x))),1),'dBFS',flush=True)
n=SR*14;t=np.arange(n)/SR
def swell(k=1): return .75+.14*np.sin(2*np.pi*t/14*k+.7)+.09*np.sin(2*np.pi*t/14*(k+2))
save('rain',.55*noise(n,950,8500)+.25*noise(n,180,2200)+.52*hits(n,125,.011,1100,10000)+.16*hits(n,40,.029,250,2700))
save('downpour',(.50*noise(n,550,5800)+.48*noise(n,105,1800)+.50*hits(n,300,.018,540,8200)+.23*hits(n,55,.035,130,1600))*swell(3),.73)
save('wind',(.58*noise(n,45,470)+.39*noise(n,190,1350)+.14*noise(n,500,2900))*swell(2)+.08*noise(n,40,130)*swell(1),.68)
save('leaves',(.49*noise(n,1300,6050)+.24*hits(n,90,.018,850,7500)+.13*hits(n,7,.07,190,1300))*swell(3),.54)
save('roof_wood',.38*noise(n,115,1000)+.51*hits(n,65,.025,180,3000,430)+.23*hits(n,22,.045,130,1450,196),.62)
save('roof_metal',.30*noise(n,260,1800)+.52*hits(n,63,.032,480,8000,1487)+.27*hits(n,27,.052,300,3900,787),.62)
save('shelter',.56*noise(n,65,460)+.30*noise(n,150,1100)+.20*hits(n,26,.032,160,1250),.56)
def thunder(name,distant,variant):
    n=SR*(11 if distant else 9); t=np.arange(n)/SR
    x=np.zeros(n)
    # Successive shock fronts arriving at uneven intervals, with different spectra and tails.
    arrivals=[.13,.31,.68,1.21,2.05,3.04] if not distant else [.23,.72,1.38,2.19,3.24,4.21]
    for j,start in enumerate(arrivals):
        start+=rng.uniform(-.06,.09)
        dt=np.maximum(0,t-start); on=t>=start
        attack=(1-np.exp(-dt/(.08 if distant else .007)))*on
        amp=(.86**j)*attack*np.exp(-dt/(1.05+.18*j))
        bands=.62*noise(n,26,165 if distant else 240)+.45*noise(n,65,380 if distant else 1000)+.16*noise(n,170,620 if distant else 5700)
        x+=amp*bands*(.7+.3*np.sin(dt*(5.1+j))**2)
        if not distant and j<3:
            x+=.56*noise(n,300,10500)*on*np.exp(-dt/.065)*(1-np.exp(-dt/.003))*(.55**j)
    envelope=np.minimum(1,t/.065)*np.minimum(1,(len(t)/SR-t)/1.3)
    save(name+str(variant),x*envelope,.79 if not distant else .74)
for distant in [False,True]:
    for variant in [1,2,3]: thunder('thunder_distant' if distant else 'thunder',distant,variant)
# Retain all existing entries and put the new ones at the end.
p=ROOT/'sounds.json'; data=json.loads(p.read_text())
for name in ['rain','downpour','wind','leaves','roof_wood','roof_metal','shelter','thunder','thunder_distant']:
    choices=[name+str(i) for i in [1,2,3]] if name.startswith('thunder') else [name]
    data['weather.'+name]={**({'subtitle':'subtitles.basedefense.weather.'+name} if name.startswith('thunder') else {}),'sounds':[{'name':'basedefense:weather/'+item,'stream':False,**({'attenuation_distance':96} if name.startswith('thunder') else {})} for item in choices]}
# The weather group is appended separately so unrelated sound definitions retain formatting.
old=p.read_text()
marker='\n  "weather.rain":'
if marker in old and all(k.startswith('weather.') for k in list(data)[list(data).index('weather.rain'):]):
    prefix=old.split(marker,1)[0].rstrip().rstrip(',')
elif marker in old:
    p.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n'); raise SystemExit(0)
else:
    prefix=old[:old.rfind('}')].rstrip().rstrip(',')
added={k:v for k,v in data.items() if k.startswith('weather.')}
p.write_text(prefix+',\n'+json.dumps(added,ensure_ascii=False,indent=2)[2:-2]+'\n}\n')
