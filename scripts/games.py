"""Paints the games of chance: the roulette table and the One-Armed Skeleton, their menus and everything that moves."""
from grim import *
from props import *
import menus,shop,letters,blocks,ritual,copy,json,os
from menus import at
from blocks import Sheet,Model,METAL,PLANK,CLOTH,BONES,WAXES,planks,bevel,corners_,upright,mottle
from folders import text_file
RED=[c('4a0b0a'),c('74120f'),c('97201a'),c('b3322a')]
BLACK=[c('0c0a0d'),c('17141a'),c('221e27'),c('2f2a36')]
GREEN=[c('143a14'),c('1f5a1c'),c('2f7d28'),c('47a03a')]
BAIZE=[c('12301c'),c('163a22'),c('1a4428'),c('1f4e2f')]
GOLD=c('c9a24e'); CREAM=c('f1e4be')
WHEEL=[0,32,15,19,4,21,2,25,17,34,6,27,13,36,11,30,8,23,10,5,24,16,33,1,20,14,31,9,22,18,29,7,28,12,35,3,26]
REDS={1,3,5,7,9,12,14,16,18,19,21,23,25,27,30,32,34,36}
colour=lambda n:GREEN if n==0 else RED if n in REDS else BLACK
# ---- roulette ----
RW,RH=276,238; CX,CY=64,64                      # size of the menu, and the middle of the wheel
BX,BY=14,128                                    # the top left of the numbers on the cloth
def polar(x,y,m):
    dx,dy=x+.5-m,y+.5-m; return math.hypot(dx,dy),math.degrees(math.atan2(dx,-dy))%360
def wheel(n=96):
    """The part that turns, with the 0 at the top. It has no light from one side, because that would turn along."""
    a=Art(n,n); m=n/2; k=n/96; s=360/37; w=noise(n,n,5,5,4)
    for y in range(n):
        for x in range(n):
            d,t=polar(x,y,m); d/=k
            if d>47.6: continue
            p=(t+s/2)%360; pocket=int(p//s); off=p%s; edge=min(off,s-off)*math.pi/180*d*k
            if d>45: col=BRONZE[3 if d<46.4 else 1]
            elif d>31.5:
                pal=colour(WHEEL[pocket]); col=pal[2] if d>40 else pal[1]
                if d>43.6: col=pal[3]
                if edge<.62: col=BRONZE[3] if d>38 else BRONZE[2]
                elif d<33: col=pal[0]
            elif d>30: col=BRONZE[3 if d>30.8 else 1]
            else:
                q=(t+11.25)%22.5; col=lum(PLANK[2+int(w[y,x]>.5)] if int((t+11.25)//22.5)%2 else PLANK[1+int(w[y,x]>.5)],.78+d/60)
                if min(q,22.5-q)*math.pi/180*d<.55: col=PLANK[0]
                if d<17: col=BRONZE[1 if d>15.8 else 0]
            a.px(x,y,col)
    return a
def shine(n=96):
    """The light on the wheel, which stands still."""
    im=Image.new('RGBA',(n,n),(0,0,0,0)); m=n/2
    for y in range(n):
        for x in range(n):
            d,t=polar(x,y,m)
            if d>47.6: continue
            k=(x+y+1-n)/(1.414*m)
            if k<-.62: im.putpixel((x,y),(255,232,170,34))
            elif k<-.4: im.putpixel((x,y),(255,232,170,16))
            elif k>.62: im.putpixel((x,y),(0,0,0,70))
            elif k>.36: im.putpixel((x,y),(0,0,0,34))
    return im
def ball():
    a=Art(5,5)
    for y in range(5):
        for x in range(5):
            if (x in(0,4)) and (y in(0,4)): continue
            a.px(x,y,c('fffdf0') if x+y<3 else c('e6dcc0') if x+y<5 else c('b0a27e') if x+y<7 else c('6b5f46'))
    return a
def chip(metal):
    """What lies on the cloth: a coin, seen from above."""
    m=METAL[metal]; a=Art(9,9)
    for y in range(9):
        for x in range(9):
            d=math.hypot(x+.5-4.5,y+.5-4.5)
            if d>4.5: continue
            a.px(x,y,lum(m[0],.55) if d>3.7 else (m[4] if x+y<6 else m[1] if x+y>10 else m[3]) if d>2.6 else m[2])
    for x,y in((4,3),(3,4),(5,4),(4,5)): a.px(x,y,m[4])
    return a
def bowl(a):
    """Dark wood around the wheel, where the ball runs."""
    n=noise(120,120,3,9,6)
    for y in range(CY-59,CY+60):
        for x in range(CX-59,CX+60):
            dx,dy=x+.5-CX,y+.5-CY; d=math.hypot(dx,dy); t=(dx+dy)/(1.414*max(d,.1))
            if d>58.6: 
                if d<59.6 and t>0: a.px(x,y,c('000000'),.5)
                continue
            if d>57: col=BRONZE[4] if t<-.7 else BRONZE[3] if t<0 else BRONZE[1]
            elif d>55.6: col=BRONZE[1] if t<0 else BRONZE[2]
            else:
                v=1.6+(n[y-CY+59,x-CX+59]-.5)*2.4+(t*1.5 if d<54.6 else -1)
                col=PLANK[int(np.clip(round(v),0,4))]
                if d<49: col=lum(col,.55)
            a.px(x,y,col)
    for i in range(8):                          # bronze studs that make the ball jump
        x,y=at(52.6,i*45+22.5); X,Y=math.floor(CX+x),math.floor(CY+y)
        for j in range(-2,3):
            for k in range(-2,3):
                if abs(j)+abs(k)<3: a.px(X+k,Y+j,BRONZE[4 if j+k<-1 else 3 if j+k<1 else 1])
def cell(place):
    """x, y, width and height of a place on the cloth. The game knows the same ones."""
    if place==0: return BX,BY,16,42
    if place<37: return BX+16+(place-1)//3*18,BY+(2-(place-1)%3)*14,18,14
    if place<40: return BX+16+(place-37)*72,BY+42,72,13
    if place<43: return BX+232,BY+(2-(place-40))*14,16,14
    return BX+16+(place-43)*36,BY+55,36,13
def cloth(a):
    x0,y0,x1,y1=8,BY-4,267,BY+71; n=noise(x1-x0+1,y1-y0+1,2.2,2.2,31)
    for k in range(3): a.rect(x0+1,y1+1+k,x1-x0+1,1,c('000000'),.45-.12*k)
    for y in range(y0,y1+1):
        for x in range(x0,x1+1):
            e=min(x-x0,x1-x,y-y0,y1-y)
            a.px(x,y,c('0b0604') if e==0 else BRONZE[3 if y==y0+1 or x==x0+1 else 1] if e==1 else c('0c1c10') if e==2 else BAIZE[int(np.clip(n[y-y0,x-x0]*3.4+(.5 if (x+y)%2 else 0),0,3))])
    r=random.Random(5)
    def frame(x,y,w,h):
        for i in range(w+1):
            for j in(0,h): a.px(x+i,y+j,GOLD,.9 if r.random()<.86 else .55)
        for j in range(h+1):
            for i in(0,w): a.px(x+i,y+j,GOLD,.9 if r.random()<.86 else .55)
    for p in range(49):
        x,y,w,h=cell(p)
        if p<37:
            pal=colour(p); q=noise(w,h,3,3,p)
            for j in range(1,h):
                for i in range(1,w): a.px(x+i,y+j,lum(pal[2] if q[j,i]>.42 else pal[1],1.12 if j==1 else .8 if j==h-1 else .95))
    for p in range(49): frame(*cell(p))
    for p,pal in((45,RED),(46,BLACK)):
        x,y,w,h=cell(p); X,Y=x+w//2,y+h//2+(h%2)
        for j in range(-5,6):
            for i in range(-13,14):
                d=abs(i)/13+abs(j)/5
                if d<=1.02: a.px(X+i,Y+j-1,GOLD if d>.84 else lum(pal[3 if j<0 else 2],1.05))
def cross(col=c('b3221a')):
    """Two strokes to take everything off the table."""
    a=Art(11,11)
    for i in range(11):
        for k,z in((0,1),(1,.72)):
            for x,y in((i,i+k),(i,10-i+k)):
                if y<11: a.px(x,y,lum(col,z))
    return a
CHIPS=(22,46,70); CHIP_Y=219                    # the coins to choose from; the cross comes after them
def roulette():
    a=menus.table(RW,RH); bowl(a)
    parchment(a,129,7,138,113,83,None,True)
    for x,y in((133,10),(262,10),(133,116),(262,116)): shop.nail(a,x,y)
    menus.initial_box(a,136,12); faint=Pen(a,FADED,52,.75); red=Pen(a,BLOOD,53,.9); ink=Pen(a,INK,51)
    for i in range(8):                          # hollows for the last numbers
        x=136+i*16
        for y in range(36,50):
            for q in range(x,x+15): e=min(q-x,x+14-q,y-36,49-y); a.px(q,y,c('140c07') if e==0 else BRONZE[2 if y<43 else 1] if e==1 else c('241810'))
    faint.line(136,85,260,85,.7)
    for x in range(-4,5): red.dot(198+x,85+(abs(x)-4 if abs(x)<4 else 0),.9)
    for x in range(-2,3): red.dot(198+x,85+2-abs(x),.8)
    cloth(a)
    for x in CHIPS: medallion(a,x,CHIP_Y,10.4)
    medallion(a,96,CHIP_Y,9,IRON,(c('150a0a'),c('2a1210'),c('3c1a16')))
    menus.stand(a,122,209,candle(25),WAX,13)
    menus.light(a,[(125,201)],lambda x,y:y>200,lambda x,y:y<=200)
    return a
# ---- the One-Armed Skeleton ----
SW,SH=232,218; WINDOWS=(83,111,139); WY=84; STEP=20            # the windows are 24 by 52
def split(t): return [r.ljust(16,'.')[:16] for r in t.strip('\n').split('\n')]
BONE_=("""
................
..........oo....
.........oWWo...
.........oWWWoo.
..........oWWWWo
.........oWWWWwo
........oWWwoooo
.......oWWwo....
......oWWwo.....
.....oWWwo......
ooooWWWwo.......
oWWWWWwo........
oWWWWwo.........
.ooWWWo.........
...oWwo.........
....oo..........""",{'o':'3a2a16','W':'efe4c0','w':'b39c6c'})
CANDLE_=("""
.......r........
.......o........
......oYo.......
......oYo.......
......rYr.......
.......k........
.....oWWwo......
.....oWWwo......
....oWWWwo......
....oWWWwo......
.....oWWwo......
.....oWWwo......
.....oWWwo......
..oooiiiiiooo...
...oIIIIiiio....
....oooooooo....""",{'r':'c8511a','o':'5a4526','Y':'ffd84a','k':'1a0f08','W':'fbf0cc','w':'c9b27c','I':'8b909a','i':'5a5e68'})
def picture(name):
    if name in('bone','candle'):
        rows,pal={'bone':BONE_,'candle':CANDLE_}[name]; a=Art(16,16); a.paste(0,0,split(rows),{k:c(v) for k,v in pal.items()}); return a
    if name=='core': return blocks.core()
    return ritual.icon({'bat':'vampire','eye':'evil_eye','moon':'blood_moon'}[name])
PICTURES=('bone','candle','bat','eye','moon','core')
REEL=[{'B':'bone','C':'candle','V':'bat','E':'eye','M':'moon','Q':'core'}[q] for q in 'BCVBECBMCBVQBCEVBCMBECVQ']
def paper(a,seed):
    n=noise(a.w,a.h,4,5,seed)
    for y in range(a.h):
        for x in range(a.w): a.px(x,y,PARCH[int(np.clip(3.1+n[y,x]*2.4-(1 if x in(0,a.w-1) else 0),2,5))])
def reel():
    """A whole reel, unrolled: 24 pictures below each other."""
    a=Art(24,STEP*24); paper(a,61)
    for i,name in enumerate(REEL):
        for x in range(24): a.px(x,i*STEP,FADED,.55 if x%2 else .35)
        p=picture(name)
        for y in range(16):
            for x in range(16):
                if p.a[y,x]: a.px(4+x,i*STEP+2+y,p.rgb[y,x])
    return a
def shadow():
    """Makes a reel look round."""
    im=Image.new('RGBA',(24,52),(0,0,0,0))
    for y in range(52):
        d=abs(y+.5-26)/26; k=0 if d<.42 else int((d-.42)/.58*4+1)/4
        for x in range(24): im.putpixel((x,y),(12,6,3,round(205*k**1.5)))
    return im
def skull(a,x0,y0,w=34,h=33,lit=False):
    """A big skull, seen from the front."""
    n=noise(w,h,5,5,8)
    for y in range(h):
        for x in range(w):
            u=(x+.5-w/2)/(w/2); v=(y+.5)/h
            if v<.7: r=math.hypot(u,(v-.42)/.42); inside=r<1
            else: inside=abs(u)<(.62 if v<.93 else .52); r=abs(u)/.62
            if not inside: continue
            k=2.6-(u+ (v-.4)*1.2)*1.7+(n[y,x]-.5)*1.4; edge=r>.93 or (v>.7 and abs(u)>.54) or y==h-1
            a.px(x0+x,y0+y,c('2a1d10') if edge else BONES[int(np.clip(round(k),0,4))])
    ey=y0+round(h*.46)
    for side in(-1,1):
        ex=x0+w/2+side*7.4
        for y in range(-6,7):
            for x in range(-7,8):
                d=math.hypot(x/5.4,(y+side*x*.12)/4.9)
                if d<1: a.px(ex+x-.5,ey+y,c('0d0705') if d<.8 else c('3a2614'))
        if lit:
            for y in range(-2,3):
                for x in range(-2,3):
                    d=abs(x)+abs(y)
                    if d<4: a.px(ex+x-.5,ey+y,c('ffd0a0') if d==0 else c('ff5a34') if d==1 else c('c81f16') if d==2 else c('5a0d0a'))
    nx,ny=x0+w//2,y0+round(h*.62)
    for y,ws in enumerate(((0,),(-1,0),(-2,-1,0,1),(-2,1))):
        for x in ws: a.px(nx+x,ny+y,c('160c07'))
    ty=y0+round(h*.79)
    for x in range(-8,9):
        a.px(nx+x-.5,ty,c('4a3820')); a.px(nx+x-.5,ty+4,c('6b5a3a'))
        for y in range(1,7):
            if x%3==0: a.px(nx+x-.5,ty+y-1,c('3a2a16'))
def limb(a,p,q,r=2.4,knob=3.6):
    """A bone from one point to another."""
    n=int(max(abs(q[0]-p[0]),abs(q[1]-p[1]))*2)+1; L=math.hypot(q[0]-p[0],q[1]-p[1]); ux,uy=(q[0]-p[0])/L,(q[1]-p[1])/L
    for y in range(a.h):
        for x in range(a.w):
            dx,dy=x+.5-p[0],y+.5-p[1]; along=dx*ux+dy*uy; off=dx*-uy+dy*ux
            d=99
            if 0<=along<=L: d=abs(off)-(r-.5*math.sin(math.pi*along/L))
            for e in(p,q):
                for s in(-1,1): d=min(d,math.hypot(x+.5-e[0]+uy*s*knob*.55,y+.5-e[1]-ux*s*knob*.55)-knob*.72)
            if d<1:
                light=(-off*(-uy+ux) if True else 0); k=2.6-(dx*.0)+(1.2 if off*(ux-uy)<-.4 else -1 if off*(ux-uy)>.9 else 0)
                a.px(x,y,c('2a1d10') if d>0 else BONES[int(np.clip(round(k),0,4))])
ARM=(56,116); FRAMES=5
def arm(p):
    """The arm with a red ball in its hand. It is up with 0 and down with 1."""
    a=Art(*ARM); t=math.radians(-62+p*124); S=(5,58); E=(S[0]+19*math.cos(t*.62),S[1]+19*math.sin(t*.62)); H=(E[0]+27*math.cos(t*1.28),E[1]+27*math.sin(t*1.28))
    limb(a,S,E,2.7,4); limb(a,E,H,2.2,3.4)
    for y in range(a.h):
        for x in range(a.w):
            d=math.hypot(x+.5-H[0],y+.5-H[1]); k=(x+.5-H[0])+(y+.5-H[1])
            if d<6.4: a.px(x,y,c('260504') if d>5.4 else c('ff9a80') if math.hypot(x+.5-H[0]+2,y+.5-H[1]+2)<1.3 else c('d8342a') if k<-1.5 else c('a81c16') if k<3 else c('6e0f0c'))
    ux,uy=(H[0]-E[0])/27,(H[1]-E[1])/27
    for i,off in enumerate((-4.4,-1.6,1.4,4.2)):       # fingers around the ball
        fx,fy=H[0]-uy*off,H[1]+ux*off
        for s in range(9): u=-5.5+s*.9*(1 if abs(off)<4 else .8); a.px(fx+ux*u,fy+uy*u,BONES[3 if s%3 else 1]); 
    return a
def cabinet(a):
    x0,y0,x1,y1=76,35,170,151
    for k in range(3): a.rect(x0+1,y1+1+k,x1-x0+1,1,c('000000'),.45-.12*k)
    w=Art(x1-x0+1,y1-y0+1); planks(w,71,9,[c('24110d'),c('301712'),c('3c1e17'),c('48261c'),c('553024')])
    for y in range(w.h):
        for x in range(w.w):
            e=min(x,w.w-1-x,y,w.h-1-y)
            a.px(x0+x,y0+y,c('0b0604') if e==0 else BRONZE[3 if y<3 or x<3 else 1] if e==1 else BRONZE[2 if (x+y)%7 else 4] if e==2 else c('0f0806') if e==3 else w.rgb[y,x])
    for fx,fy,x,y in((1,1,x0,y0),(0,1,x1,y0),(1,0,x0,y1),(0,0,x1,y1)): corner(a,x,y,fx,fy,11)
    skull(a,x0+31,y0+8)
    for s in(-1,1):                             # ribs on both sides of the skull
        for i in range(4):
            for t in range(24):
                f=t/23; x=123+s*(19.5+f*17); y=y0+13+i*7+f*f*6-(2.5*math.sin(f*math.pi))
                a.px(x,y,BONES[3 if t%5 else 4]); a.px(x,y+1,BONES[1]); a.px(x,y+2,c('150a08'),.6)
    for x in WINDOWS:
        for y in range(WY-3,WY+55):
            for q in range(x-3,x+27):
                e=min(q-x+3,x+26-q,y-WY+3,WY+54-y)
                if e<3: a.px(q,y,c('0b0604') if e==2 else BRONZE[3 if y<WY or q<x else 1] if e==1 else BRONZE[0])
                else: a.px(q,y,c('1a0f08'))
    for x,flip in((79,False),(166,True)):       # where the line is that counts
        for j in range(-4,5):
            for i in range(5-abs(j)): a.px(x+(-i if flip else i),WY+26+j,c('d8342a') if j<1 else c('8c1512'))
def skeleton():
    a=menus.table(SW,SH)
    parchment(a,8,5,216,25,72,None,True); menus.initial_box(a,13,8)
    parchment(a,8,35,64,117,73,None,True)
    for x,y in((12,38),(67,38),(12,148),(67,148)): shop.nail(a,x,y)
    faint=Pen(a,FADED,52,.75)
    for i in range(6): faint.line(14,51+i*16,66,51+i*16,.4)
    cabinet(a)
    # where the arm is fixed
    medallion(a,178,93,8.6,IRON,(c('17181b'),c('2a2c31'),c('43464d')))
    for xs in((36,41),(57,62,67)):              # two and three of a kind
        for x in xs:
            for j in range(-2,3):
                for i in range(abs(j)-2,3-abs(j)): a.px(x+i,45+j,BLOOD,.95 if abs(i)+abs(j)<2 else .55)
    parchment(a,8,156,216,30,74,None,True)
    for x in CHIPS: medallion(a,x-2,201,10.4)
    menus.stand(a,212,121,candle(30),WAX,13)
    menus.light(a,[(215,113)],lambda x,y:x>170 and 30<y<157,lambda x,y:x>90 and y>=157)
    return a
# ---- the blocks ----
def table_models():
    """Two blocks: the wheel on the left and the cloth on the right. The wheel and the ball are models of their own."""
    s=Sheet(128); G=BRONZE
    def leg(a):
        upright(a,8)
        for x in range(a.w): a.px(x,0,lum(PLANK[0],.8)); a.px(x,a.h-2,G[3]); a.px(x,a.h-1,G[1])
    def apron(a,flip=False):
        planks(a,26,4); 
        for x in range(a.w): a.px(x,0,PLANK[0]); a.px(x,a.h-1,G[2 if x%2 else 1])
        for q in(3,10):
            for j in range(-2,3):
                for i in range(-2,3):
                    if abs(i)+abs(j)<3 and 0<=2+j<a.h: a.px(q+i,2+j,CLOTH[3 if abs(i)+abs(j)<2 else 1])
    def edge(a):
        planks(a,5,9)
        for x in range(a.w): a.px(x,0,lum(PLANK[4],1.1)); a.px(x,a.h-1,G[1]); a.px(x,a.h-2,G[3 if x%4 else 4])
    def base(a):
        """Wood with a round basin in it for the wheel."""
        planks(a,3)
        for y in range(16):
            for x in range(16):
                d=math.hypot(x+.5-8,y+.5-8)
                if d<7.2: a.px(x,y,G[1] if d>6.6 else c('120b07') if x+y<18 else c('1d130c'))
                elif d<7.9: a.px(x,y,G[3 if x+y<15 else 2])
    def felt(a):
        n=noise(a.w,a.h,2.2,2.2,31)
        for y in range(a.h):
            for x in range(a.w): a.px(x,y,BAIZE[int(np.clip(n[y,x]*3.4+(.6 if (x+y)%2 else 0),0,3))])
        for i in range(12):
            for j in range(3):
                pal=RED if (i+j)%2 else BLACK
                a.px(2+i,5+j*2,pal[3]); a.px(2+i,6+j*2,pal[2])
        for y in range(5,11): a.px(1,y,GREEN[3])
        for x in range(1,14): a.px(x,4,GOLD); a.px(x,11,GOLD)
        for x in range(2,14):
            a.px(x,13,GOLD if x in(2,5,10,13) else BAIZE[1])
            if x in(6,7): a.px(x,13,RED[3])
            if x in(8,9): a.px(x,13,BLACK[2])
    def rim(a):
        planks(a,9,3)
        for y in range(a.h):
            for x in range(a.w): a.px(x,y,lum(a.rgb[y,x],1.3 if y==0 else 1.05))
        for x in(0,1,a.w-2,a.w-1): a.px(x,0,G[4 if x in(0,a.w-1) else 3]); a.px(x,a.h-1,G[2])
    s.add('leg',3,10,leg); s.add('apron',15,5,apron); s.add('apron_end',14,5,lambda a:apron(a)); s.add('edge',16,3,edge); s.add('base',16,16,base); s.add('felt',16,16,felt); s.add('rim',16,2,rim); s.add('under',16,16,lambda a:planks(a,21,4,[lum(p,.6) for p in PLANK]))
    s.add('bronze',8,8,lambda a:(mottle(a,G,8),bevel(a))); s.add('wheel',48,48,lambda a:big_wheel(a))
    s.add('ball',2,2,lambda a:[a.px(0,0,c('fffdf0')),a.px(1,0,c('efe6cc')),a.px(0,1,c('efe6cc')),a.px(1,1,c('c9bd98'))])
    for m in('copper','gold','iron'): s.add('coin_'+m,3,3,lambda a,m=m:[a.px(x,y,METAL[m][4 if x+y<2 else 3 if x+y<4 else 2]) for x in range(3) for y in range(3)])
    s.add('wax',2,6,lambda a:[a.px(x,y,WAXES[4 if y==0 else 3 if x==0 else 2 if y<3 else 1]) for x in range(2) for y in range(6)])
    s.add('wax_top',2,2,lambda a:[a.px(0,0,WAXES[4]),a.px(1,0,WAXES[3]),a.px(0,1,WAXES[3]),a.px(1,1,c('3a2614'))])
    main,cloth_,turning,rolling=Model(s),Model(s),Model(s),Model(s)
    for z in(1,12): main.box([1,0,z],[4,10,z+3],side='leg',down='under'); cloth_.box([12,0,z],[15,10,z+3],side='leg',down='under')
    main.box([1.5,5,1.5],[16,10,14.5],south='apron',north='apron',west='apron_end',down='under'); cloth_.box([0,5,1.5],[14.5,10,14.5],south='apron',north='apron',east='apron_end',down='under')
    main.box([0,10,0],[16,12,16],up='base',down='under',south='edge',north='edge',west='edge'); cloth_.box([0,10,0],[16,12,16],up='felt',down='under',south='edge',north='edge',east='edge')
    for m in(main,cloth_):
        for z in(0,15): m.box([0,12,z],[16,13,z+1],south='rim',north='rim',up='rim',west=('rim',0,0,1,1) if m is main else None,east=('rim',15,0,1,1) if m is cloth_ else None)
    main.box([0,12,1],[1,13,15],west=('rim',1,0,14,1),east=('rim',1,0,14,1),up=('rim',1,0,1,1)); cloth_.box([15,12,1],[16,13,15],west=('rim',1,0,14,1),east=('rim',1,0,14,1),up=('rim',1,0,1,1))
    # a few bets, and light to see them by
    for x,z,m,h in((3,6,'gold',1.2),(8.4,9.2,'copper',.8),(11,5.4,'iron',1.6)): cloth_.box([x,12,z],[x+1.6,12+h*.5,z+1.6],all=('coin_'+m,0,0,2,2))
    cloth_.box([12,12,1.6],[14,16,3.6],side='wax',up='wax_top'); cloth_.flame(13,16,2.6,0)
    turning.box([1.8,12.55,1.8],[14.2,12.55,14.2],up=('wheel',0,0,48,48)); turning.box([7,12.5,7],[9,14,9],all=('bronze',0,0,2,2),down=None)
    turning.box([5.4,13.2,7.6],[10.6,13.8,8.4],all=('bronze',0,1,5,1)); turning.box([7.6,13.2,5.4],[8.4,13.8,10.6],all=('bronze',1,0,1,5))
    for x,z in((5,7.4),(10.2,7.4),(7.4,5),(7.4,10.2)): turning.box([x,13.1,z],[x+.8,13.9,z+1.2] if z==7.4 else [x+1.2,13.9,z+.8],all=('bronze',0,0,1,1))
    rolling.box([7.5,12.6,7.5],[8.5,13.6,8.5],all='ball')
    return s,main,cloth_,turning,rolling
def big_wheel(a):
    w=wheel(48)
    for y in range(48):
        for x in range(48):
            if w.a[y,x]: a.px(x,y,w.rgb[y,x])
def cabinet_models():
    """The cabinet with the reels, the skull on top of it, and the arm on its right side."""
    s=Sheet(128); G=BRONZE; dark=[c('24110d'),c('351a14'),c('44231b'),c('542d22'),c('683b2c')]
    def boards(a,seed): planks(a,seed,5,dark)
    def front(a):
        boards(a,71)
        for y in range(a.h):
            for x in(0,a.w-1): a.px(x,y,G[2 if y%5 else 4])
        for y in(0,a.h-1):
            for x in range(a.w): a.px(x,y,G[3 if x%3 else 4])
        for x in range(1,a.w-1):                    # a tray for the coins
            for y in(10,11,12): a.px(x,y,c('0c0605') if 2<x<a.w-3 else dark[1])
    def side(a):
        boards(a,75)
        for y in range(a.h):
            for x in(0,a.w-1): a.px(x,y,G[2 if y%5 else 4])
        for x in range(a.w): a.px(x,0,G[3]); a.px(x,a.h-1,G[1])
    def band(a):
        for x in range(a.w):
            for y in range(a.h): a.px(x,y,G[4 if y==0 and x%4==1 else 3 if y==0 else 1])
    def cloth_(a):
        n=noise(a.w,a.h,2.5,2.5,3)
        for y in range(a.h):
            for x in range(a.w):
                e=min(x,y,a.w-1-x,a.h-1-y); a.px(x,y,G[3 if (x+y)%2 else 2] if e==0 else CLOTH[2 if n[y,x]<.55 else 3] if (x+y)%2 else CLOTH[2 if n[y,x]>.35 else 1])
    def face(a):
        for j,row in enumerate(("33444433","34444443","34444432","3kk44kk2","3rk44kr2","3kk33kk1",".34kk32.",".2k2k21.")):
            for i,ch in enumerate(row):
                if ch!='.': a.px(i,j,c('120a06') if ch=='k' else c('ff4a2a') if ch=='r' else BONES[int(ch)])
                else: a.px(i,j,BONES[0])
    def skull_side(a):
        mottle(a,BONES[1:]+[BONES[4]],31)
        for x in range(8):
            for y in(6,7): a.px(x,y,BONES[1] if x<5 else BONES[0])
        a.px(5,5,c('2a1d10')); a.px(6,5,c('2a1d10'))
    s.add('front',12,15,front); s.add('side',11,15,side); s.add('top',14,14,cloth_); s.add('under',14,14,lambda a:boards(a,22)); s.add('band',14,2,band); s.add('face',8,8,face); s.add('skull',8,8,skull_side); s.add('bone',8,8,lambda a:mottle(a,BONES[1:]+[BONES[4]],37))
    s.add('bronze',12,8,lambda a:[a.px(x,y,G[4 if (x+y)%7==0 else 3 if y<4 else 2]) for x in range(12) for y in range(8)]); s.add('iron',4,4,lambda a:(mottle(a,IRON,8),bevel(a)))
    s.add('ball',3,3,lambda a:[a.px(x,y,c('ff9a80') if x+y==0 else c('e0392d') if x+y<3 else c('a81c16')) for x in range(3) for y in range(3)])
    s.add('wax',2,6,lambda a:[a.px(x,y,WAXES[4 if y==0 else 3 if x==0 else 2 if y<3 else 1]) for x in range(2) for y in range(6)])
    s.add('wax_top',2,2,lambda a:[a.px(0,0,WAXES[4]),a.px(1,0,WAXES[3]),a.px(0,1,WAXES[3]),a.px(1,1,c('3a2614'))]); s.add('dark',4,4,lambda a:a.rect(0,0,4,4,c('0f0705')))
    low,up,arm_=Model(s),Model(s),Model(s)
    low.box([1,0,2],[13,1,14],side='band',down='under',up='under'); low.box([1,1,3],[13,16,13],south='front',north='front',west='side',east='side')
    # a frame around the three reels, which are drawn between its bars
    low.box([1.5,13.5,13],[12.5,14.5,14],all=('bronze',0,0,11,1)); low.box([1.5,6.5,13],[12.5,7.5,14],all=('bronze',0,4,11,1))
    for x in(1.5,4.9,8.2,11.6): low.box([x,7.5,13],[x+.9,13.5,14],all=('bronze',0,0,1,6))
    low.box([2,2,13],[12,2.6,14.6],all=('iron',0,0,4,1),up=('iron',0,0,4,2)); low.box([2,2.6,14.1],[12,3.6,14.6],all=('iron',0,1,4,1))
    low.box([13,8.6,6.6],[13.8,11.4,9.4],all=('iron',0,0,3,3))
    up.box([0,0,1],[14,1,15],up='top',down='under',side='band')
    up.box([5.5,1,6.5],[8.5,3,9.5],side=('bone',0,0,3,2)); up.box([3,3,4],[11,11,12],south='face',west='skull',east='skull',north='skull',up='bone',down='bone')
    for y in(3,):                                    # its eyes glow in the dark
        for x in(4,9): up.box([x,6,12],[x+1,7,12.05],glow=True,south=('ball',1,0,1,1))
    for x,h,k in((1,4,0),(11,3,1)): up.box([x,1,11.6],[x+2,1+h,13.6],side='wax',up='wax_top'); up.flame(x+1,1+h,12.6,k)
    arm_.box([13.8,9,7.2],[15.2,16.4,8.8],side=('bone',0,0,2,7),up=('bone',0,0,2,2),down=('bone',0,0,2,2)); arm_.box([13.5,8.9,6.9],[15.5,11.1,9.1],all=('bone',2,2,2,2)); arm_.box([13.5,14.8,6.9],[15.5,16.6,9.1],all=('bone',4,1,2,2))
    arm_.box([13,16.6,6.5],[16,19.6,9.5],all='ball')
    return s,low,up,arm_
def moved(m,x,y,*others):
    """Several models in one, with the last ones shifted."""
    out=Model(m.sheet); out.e=copy.deepcopy(m.e)
    for o in others:
        for e in copy.deepcopy(o.e):
            for k in('from','to'): e[k]=[e[k][0]+x,e[k][1]+y,e[k][2]]
            if 'rotation' in e: p=e['rotation']['origin']; e['rotation']['origin']=[p[0]+x,p[1]+y,p[2]]
            out.e.append(e)
    return out
def with_reels(low):
    """For the item: the reels as they stand in the beginning."""
    m=Model(low.sheet); m.e=copy.deepcopy(low.e)
    for i,x in enumerate((2.4,5.8,9.1)): m.e.append({'from':[x,7.5,13.3],'to':[x+2.5,13.5,13.3],'faces':{'south':{'uv':[i*24*16/80,0,(i+1)*24*16/80,16],'texture':'#reels'}}})
    return m
def still_reels():
    im=Image.new('RGBA',(80,48),(0,0,0,0)); r=reel().image()
    for i,s in enumerate((2,11,14)): im.paste(r.crop((0,s*STEP+10-24,24,s*STEP+10+24)),(i*24,0))
    return im
def export(root):
    B='quinta:block/'
    def write(path,o):
        os.makedirs(os.path.dirname(root+path),exist_ok=True)
        with text_file(root+path+'.json') as f: json.dump(o,f,indent=1); f.write('\n')
    def model(path,m,particle,display=None,**textures):
        write('models/'+path,{'parent':'minecraft:block/block','render_type':'minecraft:cutout','textures':{'particle':'minecraft:block/'+particle,**{k:B+v for k,v in textures.items()}},**({'display':display} if display else {}),'elements':m.turned()})
    os.makedirs(root+'textures/block',exist_ok=True); os.makedirs(root+'textures/gui',exist_ok=True)
    s,main,cl,turning,rolling=table_models(); s.a.image().save(root+'textures/block/roulette_table.png'); t=dict(sheet='roulette_table',flame='flame')
    model('block/roulette_table',main,'dark_oak_planks',**t); model('block/roulette_table_cloth',cl,'dark_oak_planks',**t); model('block/roulette_wheel',turning,'dark_oak_planks',**t); model('block/roulette_ball',rolling,'dark_oak_planks',**t)
    both=moved(moved(main,0,0,turning,rolling),16,0,cl); wide=lambda scale,x,y:{'gui':{'rotation':[30,225,0],'translation':[x,y,0],'scale':[scale]*3},'firstperson_righthand':{'rotation':[0,135,0],'translation':[0,1,0],'scale':[.25]*3},'thirdperson_righthand':{'rotation':[75,45,0],'translation':[0,2,0],'scale':[.22]*3},'ground':{'rotation':[0,0,0],'translation':[0,2,0],'scale':[.17]*3},'fixed':{'rotation':[0,180,0],'translation':[-2.6,0,0],'scale':[.34]*3}}
    model('item/roulette_table',both,'dark_oak_planks',wide(.42,-3.3,-1.2),**t)
    s,low,up,arm_=cabinet_models(); s.a.image().save(root+'textures/block/one_armed_skeleton.png'); t=dict(sheet='one_armed_skeleton',flame='flame'); still_reels().save(root+'textures/block/one_armed_skeleton_reels.png')
    model('block/one_armed_skeleton',low,'dark_oak_planks',**t); model('block/one_armed_skeleton_skull',up,'dark_oak_planks',**t); model('block/one_armed_skeleton_arm',arm_,'bone_block_side',**t)
    whole_=moved(moved(with_reels(low),0,0,arm_),0,16,up); tall={'gui':{'rotation':[30,225,0],'translation':[0,-4.2,0],'scale':[.4]*3},'firstperson_righthand':{'rotation':[0,135,0],'translation':[0,-1.5,0],'scale':[.26]*3},'thirdperson_righthand':{'rotation':[75,45,0],'translation':[0,2,0],'scale':[.25]*3},'ground':{'rotation':[0,0,0],'translation':[0,2,0],'scale':[.17]*3},'fixed':{'rotation':[0,180,0],'translation':[0,-4,0],'scale':[.34]*3}}
    model('item/one_armed_skeleton',whole_,'dark_oak_planks',tall,reels='one_armed_skeleton_reels',**t)
    for name,other in(('roulette_table','_cloth'),('one_armed_skeleton','_skull')):
        write('blockstates/'+name,{'variants':{f'facing={d},main={str(q).lower()}':{'model':B+name+('' if q else other),**({'y':y} if y else {})} for d,y in(('north',0),('east',90),('south',180),('west',270)) for q in(True,False)}})
    reel().image().save(root+'textures/gui/reel.png')
def put(add):
    """Everything for the sheet with menus."""
    add('roulette',0,310,roulette()); add('wheel',276,310,wheel()); add('ball',276,406,ball())
    for i,m in enumerate(('copper','iron','gold')): add('chip_'+m,282+i*9,406,chip(m))
    add('cross',309,406,cross()); add('cross_dim',320,406,cross(c('5a3a34')))
    hub=Art(27,27); medallion(hub,13.5,13.5,12,BRONZE,(c('120b07'),c('1c120b'),c('2a1b10'))); add('hub',331,406,hub)
    add('skeleton',0,550,skeleton())
    for i in range(FRAMES): add(f'arm_{i}',232+i*ARM[0],550,arm(i/(FRAMES-1)))
    glow=Art(34,33); skull(glow,0,0,34,33,True); add('skull_lit',232,668,glow)
    for i,n in enumerate(PICTURES): add('picture_'+n,266+i*16,668,picture(n))
def overlays(big):
    big.paste(shine(),(372,310)); big.paste(shadow(),(468,310))
if __name__=='__main__':
    import mock
    from preview import render
    from folders import RESOURCES,save_preview
    T=lambda a:np.asarray(a.image() if isinstance(a,Art) else a).astype(float); base={'#flame':T(blocks.flames()[0]),'#reels':T(still_reels())}
    s,main,cl,turning,rolling=table_models(); ball_=copy.deepcopy(rolling); [e.update({k:[e[k][0]+3,e[k][1],e[k][2]-3.4] for k in('from','to')}) for e in ball_.e]; both=moved(moved(main,0,0,turning,ball_),16,0,cl)
    s2,low,up,arm_=cabinet_models(); whole_=moved(moved(with_reels(low),0,0,arm_),0,16,up)
    big=Image.new('RGBA',(1500,1000),(120,140,160,255))
    for i,(yaw,pitch) in enumerate(((25,30),(-30,20),(0,65))): big.alpha_composite(render(both.e,{**base,'#sheet':T(s.a)},yaw=yaw,pitch=pitch,scale=14,size=(500,500),at=(16,8,8)),(i*500,0))
    for i,(yaw,pitch) in enumerate(((25,15),(-30,20),(150,20))): big.alpha_composite(render(whole_.e,{**base,'#sheet':T(s2.a)},yaw=yaw,pitch=pitch,scale=15,size=(500,500),at=(7,15,8)),(i*500,500))
    save_preview(big,'game_blocks')
    big=Image.new('RGBA',(1024,1024),(0,0,0,0)); S={}
    def add(n,x,y,a): S[n]=(x,y,a.w,a.h); big.paste(a.image(),(x,y))
    put(add); overlays(big); r=reel().image()
    def sp(im,n,x,y): X,Y,w,h=S[n]; im.alpha_composite(big.crop((X,Y,X+w,Y+h)),(x,y))
    def gothic(im,x,y,t,col): letters.write(lambda X,Y:im.putpixel((X,Y),col) if 0<=X<im.width and 0<=Y<im.height else None,x,y,t)
    def initial(im,x,y,ch):
        for j,row in enumerate(letters.INITIALS[ch]):
            for i,p in enumerate(row):
                if p=='#': im.putpixel((x+i,y+j),(240,196,92,255))
    ink,red,gold=(33,19,11,255),(124,23,18,255),(240,196,92,255)
    im=big.crop((0,310,RW,310+RH)); sp(im,'wheel',CX-48,CY-48); im.alpha_composite(shine(),(CX-48,CY-48)); sp(im,'hub',CX-13,CY-13)
    x,y=at(37,WHEEL.index(17)*360/37); sp(im,'ball',round(CX+x-2.5),round(CY+y-2.5)); mock.text(im,CX-5,CY-4,'17',(255,255,255,255))
    initial(im,139,15,'R'); gothic(im,158,18,'oulette Table',ink); gothic(im,136,57,'17 Black',ink); gothic(im,136,70,'You win 3,600 Quint',red)
    for i,q in enumerate((17,0,32,5,20,36,11,8)):
        X=136+i*16; pal=colour(q); im.paste(tuple(int(v) for v in pal[2])+(255,),(X+2,38,X+13,48)); t=str(q); mock.text(im,X+8-mock.width(t)//2,39,t,(241,228,190,255))
    gothic(im,136,93,'Your Quint: 154,200',ink); gothic(im,136,106,'On the table: 1,200',ink)
    for p in range(49):
        x,y,w,h=cell(p); t=str(p) if p<37 else {37:'1 - 12',38:'13 - 24',39:'25 - 36',40:'2:1',41:'2:1',42:'2:1',43:'1-18',44:'Even',45:'',46:'',47:'Odd',48:'19-36'}[p]
        mock.text(im,x+w//2-mock.width(t)//2+(1 if p<37 else 0),y+(h-7)//2+1,t,(241,228,190,255))
    sp(im,'chip_gold',cell(17)[0]+8,cell(17)[1]+4); sp(im,'chip_copper',cell(45)[0]+14,cell(45)[1]+2)
    sp(im,'cross',96-5,CHIP_Y-5)
    im2=big.crop((0,550,SW,550+SH)); initial(im2,16,11,'O'); gothic(im2,35,14,'ne-Armed Skeleton',ink)
    for i,(x,s) in enumerate(zip(WINDOWS,(2,11,23))):
        strip=Image.new('RGBA',(24,52)); top=int((s+.5)*STEP-26)
        for y in range(52): strip.paste(r.crop((0,(top+y)%480,24,(top+y)%480+1)),(0,y))
        strip.alpha_composite(shadow()); im2.paste(strip,(x,WY))
    for i,n in enumerate(PICTURES):
        sp(im2,'picture_'+n,13,52+i*16); two,three=((0,3),(1,5),(2,10),(2,20),(4,50),(5,250))[i]
        for v,X in((two,40),(three,67)): mock.text(im2,X+3-mock.width('x'+str(v)),56+i*16,'x'+str(v) if v else '-',ink)
    sp(im2,'arm_0',178-5,93-58); gothic(im2,16,161,'You get 3,600 Quint',red); gothic(im2,16,172,'Your Quint: 154,200',ink)
    but=Image.open(RESOURCES+'assets/quinta/textures/gui/magic.png').crop((80,0,184,19)); im.alpha_composite(but,(160,210)); im2.alpha_composite(but,(118,192)); t='Spin'; gothic(im,212-letters.width(t)//2,215,t,gold); t='Pull the arm'; gothic(im2,170-letters.width(t)//2,197,t,gold)
    out=Image.new('RGBA',(RW+SW+300,240),(40,40,46,255)); out.paste(im,(0,0)); out.paste(im2,(RW+4,0))
    for i in range(1,5): sp(out,f'arm_{i}',RW+SW+8+(i-1)*58,0)
    sp(out,'skull_lit',RW+SW+10,120)
    for i in range(6): out.alpha_composite(r.crop((0,i*60,24,i*60+60)),(RW+SW+60+i*26,120))
    save_preview(out.resize((out.width*2,out.height*2),0),'games')
