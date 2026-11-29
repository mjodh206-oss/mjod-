import array,math,random,struct,sys,wave
voice_path,bed_path,out_path=sys.argv[1:]
rate=24000;seconds=53.2;frames=round(rate*seconds);rng=random.Random(1908)
# Original synthesized ambience and a gentle airburst; no stock sound samples.
with wave.open(bed_path,'wb') as w:
 w.setnchannels(2);w.setsampwidth(2);w.setframerate(rate);buf=bytearray();lp1=lp2=0.0
 for i in range(frames):
  t=i/rate;lp1=.986*lp1+.014*rng.uniform(-1,1);lp2=.986*lp2+.014*rng.uniform(-1,1)
  age=t-13;burst=math.exp(-age*1.65)*min(1,max(0,age/.08)) if 0<=age<2.8 else 0
  rise=max(0,min(1,(t-10.2)/2))*max(0,min(1,(16.4-t)/3))
  end=t-49;thump=math.sin(2*math.pi*54*end)*math.exp(-max(0,end)*4)*.018 if end>=0 else 0
  l=.012*lp1+.007*math.sin(2*math.pi*43*t)+.004*math.sin(2*math.pi*61.7*t)+rng.uniform(-1,1)*burst*.10+math.sin(2*math.pi*38*t)*burst*.05+math.sin(2*math.pi*36*t)*rise*.02+thump
  r=.011*lp2+.006*math.sin(2*math.pi*43*t+.05)+.004*math.sin(2*math.pi*61.7*t+.4)+rng.uniform(-1,1)*burst*.09+math.sin(2*math.pi*38*t)*burst*.048+math.sin(2*math.pi*36*t)*rise*.019+thump*.9
  buf.extend(struct.pack('<hh',int(max(-.7,min(.7,l))*32767),int(max(-.7,min(.7,r))*32767)))
  if len(buf)>65536:w.writeframesraw(buf);buf.clear()
 if buf:w.writeframesraw(buf)
with wave.open(voice_path,'rb') as w:
 if w.getframerate()!=rate or w.getnchannels()!=2 or w.getsampwidth()!=2:raise SystemExit('Voice WAV must be 24 kHz stereo 16-bit')
 va=array.array('h');va.frombytes(w.readframes(w.getnframes()))
with wave.open(bed_path,'rb') as w:ba=array.array('h');ba.frombytes(w.readframes(w.getnframes()))
count=min(frames,len(ba)//2);va.extend([0]*max(0,2*count-len(va)));va=va[:count*2]
block=480;energy=[]
for st in range(0,count,block):
 en=min(count,st+block);energy.append(math.sqrt(sum(va[2*j]**2+va[2*j+1]**2 for j in range(st,en))/(2*(en-st)))/32768)
env=[];cur=.3
for rms in energy:
 speech=1/(1+math.exp(-max(-20,min(20,(rms-.012)/.004))));goal=.3-.2*speech;cur=goal+.55*(cur-goal);env.append(cur)
out=array.array('h');peak=0
for i in range(count):
 t=i/rate;fade=min(1,t/.08,max(0,(seconds-t)/.32));bg=env[min(i//block,len(env)-1)]*.52*fade
 for c in (0,1):
  v=va[2*i+c]/32768*.92+ba[2*i+c]/32768*bg;peak=max(peak,abs(v));out.append(round(max(-.98,min(.98,v))*32767))
if peak>.97:out=array.array('h',(round(x*.97/peak) for x in out))
with wave.open(out_path,'wb') as w:w.setnchannels(2);w.setsampwidth(2);w.setframerate(rate);w.writeframes(out.tobytes())
print(f'Mixed {count/rate:.3f}s; peak {peak:.3f}')
