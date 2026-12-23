"""The mod's logo: the Quint Core in the magic circle, with the five metals around it. 100 x 100, shown at 400 x 400."""
from grim import *
from blocks import METAL
import menus
S=100; C=50
RED=[c(p) for p in('2b0a0a','431010','5e1715','7c221c','9e3a2b')]
def logo():
    a=Art(S,S); big=noise(S,S,20,15,3); fine=noise(S,S,2.6,2,4)
    # leather, darker towards the edge
    for y in range(S):
        for x in range(S):
            d=math.hypot(x+.5-C,y+.5-C)
            v=2.5+(big[y,x]-.5)*1.6+(fine[y,x]-.5)*1.1-(x+y-S)/130-max(0,d-34)/15
            a.px(x,y,RED[int(np.clip(round(v),0,4))])
    # a forged gold frame
    G=METAL['gold']
    for y in range(S):
        for x in range(S):
            e=min(x,y,S-1-x,S-1-y); lit=x+y<S-1
            if e==0: a.px(x,y,c('0c0704'))
            elif e==1: a.px(x,y,G[4] if lit else G[1])
            elif e==2: a.px(x,y,G[2])
            elif e==3: a.px(x,y,G[1] if lit else G[0])
            elif e==4: a.px(x,y,c('140505'),.75)
    for x,y,fx,fy in((1,1,1,1),(S-2,1,0,1),(1,S-2,1,0),(S-2,S-2,0,0)): corner(a,x,y,fx,fy,17,G)
    # the magic circle
    gold=Pen(a,G[3],6,.95); dim=Pen(a,G[2],7,.8)
    gold.circle(C,C,42.5); dim.circle(C,C,41,.55); gold.circle(C,C,31.5)
    for i,z in enumerate(ZODIAC): x,y=menus.at(36.6,i*30+15); gold.rows(round(C+x-3.5),round(C+y-3.5),z,.95)
    # green light around the core
    for y in range(S):
        for x in range(S):
            d=math.hypot(x+.5-C,y+.5-C)
            if 17<d<31: k=.72*(1-math.floor((d-17)/14*5)/5); a.rgb[y,x]=a.rgb[y,x]*(1-k)+(c('4f8f1c') if d<24 else c('3f6a16'))*k
    # the core: a bronze-gold ring, a dark hollow and the drop of light
    R=20.5
    for y in range(S):
        for x in range(S):
            dx,dy=x+.5-C,y+.5-C; d=math.hypot(dx,dy); t=(dx+dy)/(1.414*max(d,.1))
            if d>R+1: continue
            if d>R: a.px(x,y,c('0b0704'))
            elif d>R-1.2: a.px(x,y,G[4] if t<-.6 else G[3] if t<-.05 else G[2] if t<.5 else G[1])
            elif d>R-3.4: a.px(x,y,G[3] if t<-.6 else G[2] if t<.3 else G[1])
            elif d>R-4.6: a.px(x,y,G[0] if t<.2 else G[2])
            elif d>R-5.6: a.px(x,y,c('0b0704'))
            else: a.px(x,y,c('17110b'))
    ORB=[c('fbffe6'),c('e6ffac'),c('c4f766'),c('98df3c'),c('6cbb28'),c('47931c'),c('2f6b16'),c('1f4a12')]; r=13.6
    for y in range(S):
        for x in range(S):
            dx,dy=x+.5-C,y+.5-C; d=math.hypot(dx,dy)
            if d>=r: continue
            k=math.hypot(dx+4.6,dy+5.2)/2.75+(.35 if (x+y)%2 else 0)*.6; k=min(k,6.6)
            rim=d>r-1.6 and dx+dy>5
            a.px(x,y,ORB[5] if rim else ORB[int(np.clip(k,0,7))])
    for x,y in((C-6,C-7),(C-5,C-7),(C-6,C-6)): a.px(x,y,c('ffffff'))
    # five stones on the rim, one for every metal in the mod
    for i,m in enumerate(('emerald','copper','iron','gold','diamond')):
        M=METAL[m]; x,y=menus.at(R-1.6,i*72); x,y=round(C+x),round(C+y)
        for j,row in enumerate(('..oo..','.oHHo.','oHMMDo','oHMMDo','.oDDo.','..oo..')):
            for q,ch in enumerate(row):
                if ch!='.': a.px(x-3+q,y-3+j,{'o':c('0b0704'),'H':M[4],'M':M[3],'D':M[2]}[ch])
    return a.image().convert('RGB')
def export(root): logo().resize((400,400),0).save(root+'../../logo.png')     # next to the folders assets and data
