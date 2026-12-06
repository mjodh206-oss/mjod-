#!/usr/bin/env python3
"""Synthesize an original atmospheric score and effects bed for the Pan Am 914 legend short."""
import math, random, struct, wave
RATE=24000; DURATION=70.0; N=round(RATE*DURATION)
rng=random.Random(9141955)
low_noise=0.0; high_noise=0.0; prev_tick=-1
path='public/soundscape.wav'
with wave.open(path,'wb') as w:
    w.setnchannels(2); w.setsampwidth(2); w.setframerate(RATE)
    buf=bytearray()
    for i in range(N):
        t=i/RATE
        # A dark, slowly shifting minor-key drone, subdued beneath the narrator.
        active=1.0 if t<49.5 else (0.0 if 50.0<=t<62.5 else (max(0,min(1,(t-62.5)/1.5)) if t>=62.5 else 0.0))
        swell=.36+.23*(.5+.5*math.sin(2*math.pi*t/15.0))
        tension=max(0,min(1,(t-12)/17))
        drone=(.052*math.sin(2*math.pi*43.65*t)+.033*math.sin(2*math.pi*65.41*t+.2)+.019*math.sin(2*math.pi*(87.31+1.4*math.sin(t*.17))*t)+.012*math.sin(2*math.pi*130.8*t+.5*math.sin(t*.4)))
        drone+=.012*(.5+.5*math.sin(t*2.1))*math.sin(2*math.pi*220*t)
        # Rising dissonant string-like harmonic as the impossible return approaches.
        drone+=.016*tension*math.sin(2*math.pi*(246.9+5*math.sin(t*.28))*t)
        # Distant prop-engine rumble, pulsed and stereo-offset.
        engine_env=math.exp(-max(0,t-1.2)/22) if t<24 else (math.exp(-max(0,t-27)/22) if t<49 else 0)
        engine_env*=max(0,min(1,t/.8))
        low_noise=.992*low_noise+.008*rng.uniform(-1,1)
        engine=.12*engine_env*(.45+.55*math.sin(2*math.pi*12.5*t)**2)*(low_noise+.6*math.sin(2*math.pi*34*t))
        # Windy air and cloud movement; filtered noise with gentle slow modulation.
        high_noise=.84*high_noise+.16*rng.uniform(-1,1)
        wind_env=.44 if t<50 else 0
        wind=.026*wind_env*high_noise*(.4+.6*math.sin(t*.31)**2)
        left=active*swell*drone+engine+wind
        right=active*swell*(.96*drone)+engine*.91+wind*.83
        # Slow whooshes at vanishing/reappearance cuts.
        for center,amp,width in ((4.18,.31,.22),(16.6,.15,.75),(26.9,.2,.7),(27.55,.48,.20),(50.42,.20,.22),(59.5,.38,.19)):
            age=t-center
            if -width<age<width*4:
                env=math.exp(-max(0,age)*3)*max(0,min(1,(age+width)/width))
                left+=amp*env*(.25*high_noise+.75*math.sin(2*math.pi*(48-23*max(0,age))*t))
                right+=amp*env*(.23*high_noise+.7*math.sin(2*math.pi*(48-23*max(0,age))*t+.3))
        # Clock ticks during the imagined 37-year jump.
        if 40.0<=t<50.0:
            tick=int((t-40.0)*1.45)
            tick_age=(t-40.0)-tick/1.45
            if tick!=prev_tick and tick_age<.001: prev_tick=tick
            if tick_age>=0:
                tick_env=math.exp(-tick_age*90)
                tickwave=math.sin(2*math.pi*(1650 if tick%2 else 1250)*tick_age)*tick_env*.095
                left+=tickwave; right+=tickwave*.86
        # Quiet airport/runway ambience in the fictional landing sequence.
        if 27<t<40:
            a=t-27
            runway=.018*high_noise*math.exp(-a/24)
            left+=runway; right+=runway*.9
        # Radio tuning static around the disappearance and the fact-check reveal.
        if 15.6<t<17.8 or 50.35<t<51.25:
            stat=.065*rng.uniform(-1,1)
            left+=stat; right-=stat*.8
        # Paper rustle from shifting filtered noise, deliberately subtle under speech.
        if 53.0<t<57.5:
            x=t-53.0
            paper=.035*high_noise*(.25+.75*max(0,math.sin(2*math.pi*.72*x)))
            left+=paper; right+=paper*.75
        # Soft final resolving note / small bell-like chime.
        if 63.25<t<65.4:
            x=t-63.25
            bell=.105*math.sin(2*math.pi*659*x)*math.exp(-x*2.7)+.055*math.sin(2*math.pi*987.8*x)*math.exp(-x*3.2)
            left+=bell; right+=bell*.85
        # Fade all generated elements gracefully at the edit points and ending.
        fade=min(1.0,t/.30,max(0.0,(70.0-t)/.65))
        left*=fade; right*=fade
        left=max(-.88,min(.88,left)); right=max(-.88,min(.88,right))
        buf.extend(struct.pack('<hh',int(left*32767),int(right*32767)))
        if len(buf)>=65536:
            w.writeframesraw(buf); buf.clear()
    if buf:w.writeframesraw(buf)
print(f'Created {path}: {DURATION:.2f}s stereo at {RATE} Hz')
