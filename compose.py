# Render the bundled original instrumental using numpy and ffmpeg.
import numpy as np, subprocess
rate=44100
beat=.72
length=int(64*beat*rate)
out=np.zeros((length,2))
rng=np.random.default_rng(42)
def note(m,start,dur,volume,pan,soft=False):
    t=np.arange(int(dur*rate))/rate
    phase=2*np.pi*440*2**((m-69)/12)*t
    sig=np.sin(phase+.12*np.sin(4*t))+.24*np.sin(phase*2.002)+.09*np.sin(phase*3)
    sig*=volume*(1-np.exp(-t/(.42 if soft else .008)))*np.exp(-t/(1.9 if soft else .6))*np.minimum(1,(dur-t)*3)
    for lag,gain in [(0,1),(.75,.24),(1.5,.12)]:
        idx=(int((start+lag)*rate*beat)+np.arange(len(t)))%length
        out[idx]+=sig[:,None]*gain*np.array([1-pan,1+pan])
        pan=-pan
for bar in range(16):
    chord=[[38,57,60,64,65],[34,53,57,60,62],[41,57,60,64,67],[36,55,58,62,64]][bar%4]
    for j,m in enumerate(chord):note(m,bar*4,7,.17 if not j else .054,rng.uniform(-.35,.35),True)
    for i,j in enumerate([1,3,2,4,3,2,4,2]):
        if i%2 and bar%8<3:continue
        note(chord[j]+(12 if i in (3,6) else 0),bar*4+i/2,4,.09,rng.uniform(-.6,.6))
subprocess.run(['ffmpeg','-loglevel','error','-y','-f','f32le','-ar',str(rate),'-ac','2','-i','-','-c:a','aac','-b:a','160k','res/raw/tide.m4a'],input=np.tanh(out*1.6).astype('float32').tobytes(),check=True)
