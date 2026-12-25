"""Paints the second sheet of 1024 x 1024: the menus of version 0.7.0 and the small parts that several menus share."""
from grim import *
from props import *
import menus,shop,letters
from menus import at,whole,GOLD
from folders import text_file
W=232
# ---- parts that several menus share ----
def seal(hover=False):
    """A drop of red sealing wax with a question mark pressed into it."""
    a=Art(17,17); base=[c('4a0c0a'),c('741611'),c('97231b'),c('bd3c2e'),c('e0685a')]
    if hover: base=[lum(q,1.28) for q in base]
    n=noise(17,17,4,4,3)
    for y in range(17):
        for x in range(17):
            dx,dy=x+.5-8.5,y+.5-8.5; an=math.atan2(dy,dx); d=math.hypot(dx,dy); r=7.4+.55*math.sin(3*an+1)+.4*math.sin(5*an)
            if d>r+.1: continue
            t=(dx+dy)/(1.414*max(d,.1)); k=2
            if d>r-1.2: k=4 if t<-.6 else 3 if t<0 else 1 if t<.6 else 0
            elif d>5.1: k=2
            elif d>4.2: k=1 if t<.2 else 3
            a.px(x,y,lum(base[k],.94+.12*n[y,x]))
    for j,row in enumerate((".##.","#..#","...#","..#.","..#.","....","..#.")):
        for i,ch in enumerate(row):
            if ch=='#': a.px(6+i+1,5+j+1,base[0]); 
    for j,row in enumerate((".##.","#..#","...#","..#.","..#.","....","..#.")):
        for i,ch in enumerate(row):
            if ch=='#': a.px(6+i,5+j,c('ffdf9a') if hover else c('f0c45c'))
    return a
def sun(lit):
    """The sign of the sun on a medallion: shining when a Light Collector is near."""
    a=Art(17,17); medallion(a,8.5,8.5,8,BRONZE,(c('140d08'),c('1e140d'),c('281b12')))
    gold=[c('fff3b0'),c('ffd34d'),c('f0a52c')] if lit else [c('6b5a3c'),c('584931'),c('4a3d2a')]
    for y in range(17):
        for x in range(17):
            d=math.hypot(x+.5-8.5,y+.5-8.5)
            if d<2.6: a.px(x,y,gold[0] if d<1.4 else gold[1])
            elif lit and d<6 : a.px(x,y,c('5a3d14'),.55*(1-(d-2.6)/3.4))
    for i in range(8):
        x,y=math.cos(i*math.pi/4),math.sin(i*math.pi/4)
        for r in((4.0,4.9) if i%2==0 else (4.2,)): a.px(math.floor(8.5+x*r),math.floor(8.5+y*r),gold[2 if i%2 else 1])
    return a
def button(w,h,hover=False):
    """A leather strap with a bronze frame, to click on."""
    a=Art(w,h); n=noise(w,h,5,2,w+h); k=1.5 if hover else 1
    for y in range(h):
        for x in range(w):
            e=min(x,w-1-x,y,h-1-y)
            if e==0 and (x in(0,w-1)) and (y in(0,h-1)): continue
            if e==0: a.px(x,y,BRONZE[3] if y==0 or x==0 else BRONZE[1])
            elif e==1: a.px(x,y,c('0c0704') if y==1 or x==1 else BRONZE[0])
            else: a.px(x,y,lum((c('4a1712') if n[y,x]<.5 else c('551c15')) if y<h-3 else c('3a100d'),k))
    for x,y in((3,h//2),(w-4,h//2)): a.px(x,y,BRONZE[4]); a.px(x,y+1,BRONZE[1])
    return a
# ---- the Light Collector: a dial that shows the light, around the basin with what it caught ----
CH=188; DX,DY=62,82; BASIN=22.4; DIAL=32.5      # height, middle of the dial, and the two circles
def light_at(i):
    """Where the lamp of light level i+1 is. They run from the lower left over the top to the lower right."""
    return at(DIAL,-133+i*19)
USERS=(45,163,18.4)                             # the first round hollow and the step, as in CollectorScreen
def collector(users=10):
    a=menus.table(W,CH)
    for k in range(3): a.rect(14,131+k,208,1,c('000000'),.45-.12*k)
    parchment(a,8,5,216,126,71,None,True)
    for x,y in((13,8),(214,8),(13,122),(214,122)): shop.nail(a,x,y)
    menus.initial_box(a,22,11); ink=Pen(a,INK,51); faint=Pen(a,FADED,52,.75); red=Pen(a,BLOOD,53,.9)
    # rays of the sun behind the dial
    for i in range(24):
        x,y=at(38.5,i*15); X,Y=at(43.5 if i%2==0 else 41,i*15); (red if i%2==0 else faint).line(DX+x-.5,DY+y-.5,DX+X-.5,DY+Y-.5,.85)
    for y in range(DY-40,DY+40):
        for x in range(DX-40,DX+40):
            d=math.hypot(x+.5-DX,y+.5-DY)
            if d<=37.2: a.px(x,y,c('1a1009') if d>36.2 else BRONZE[3 if (x-DX)+(y-DY)<-14 else 2 if (x-DX)+(y-DY)<18 else 1] if d>35 else c('3a2614') if d>34.2 else c('2a1b10') if d>27.6 else BRONZE[1])
    for i in range(15):
        x,y=light_at(i); X,Y=math.floor(DX+x),math.floor(DY+y)
        for j in range(-2,3):
            for k in range(-2,3):
                if abs(j)+abs(k)<4: a.px(X+k,Y+j,c('0c0704') if abs(j)==2 or abs(k)==2 else c('1a110a'))
    for i,row in enumerate(SUN):
        for k,ch in enumerate(row):
            if ch=='#': a.px(DX-4+k,DY+DIAL-4+i,BRONZE[3])
    medallion(a,DX,DY,BASIN+3,BRONZE,(c('0a080c'),c('100e15'),c('17141e')))
    r=random.Random(3)
    for _ in range(26):
        an,d=r.random()*2*math.pi,r.random()**.5*(BASIN-2); a.px(DX+d*math.cos(an),DY+d*math.sin(an),c(r.choice(('5a4a22','7d6427','c9a040','3a3018'))))
    medallion(a,180,20,9.6)                     # where the lens lies
    faint.line(112,68,213,68,.7)
    for x in range(-3,4): faint.dot(162+x,68+abs(x)-3 if abs(x)<3 else 68,.9)
    # the shelf with what is near
    x0=USERS[0]-14; wide=int(USERS[2]*(users-1))+29
    for y in range(USERS[1]-13,USERS[1]+14):
        for x in range(x0,x0+wide):
            e=min(x-x0,x0+wide-1-x,y-USERS[1]+13,USERS[1]+13-y)
            a.px(x,y,c('0b0604') if e==0 else c('5d4327') if e==1 and (y<USERS[1] ) else c('2a1a0e') if e==1 else c('160d07') if e==2 else lum(a.rgb[y,x],.55))
    for i in range(users): medallion(a,round(USERS[0]+i*USERS[2]),USERS[1],9.6)
    menus.stand(a,9,154,candle(24),WAX,13)
    menus.light(a,[(12,146)],lambda X,Y:Y>133,lambda X,Y:5<=Y<=128)
    return a
def quint_disc():
    """The Quint in the basin. The game draws only as much of it as there is."""
    n=2*math.ceil(BASIN); a=Art(n,n); m=n/2; w=noise(n,n,7,3,9)
    pal=[c('d6ff86'),c('a6e84a'),c('8fdc36'),c('6cc128'),c('4f9a1f'),c('3a7a17')]
    for y in range(n):
        for x in range(n):
            d=math.hypot(x+.5-m,y+.5-m)
            if d>BASIN: continue
            k=1.2+y/n*3+(w[y,x]-.5)*1.4+(1 if d>BASIN-2 else 0); a.px(x,y,pal[int(np.clip(k,0,5))])
    r=random.Random(8)
    for _ in range(16): an,d=r.random()*6.28,r.random()**.5*(BASIN-4); a.px(m+d*math.cos(an),m+d*math.sin(an),c('e9ffb8'))
    return a
def lamp():
    a=Art(5,5)
    for j in range(5):
        for k in range(5):
            if abs(j-2)+abs(k-2)<4: a.px(k,j,c('8a5a14') if j in(0,4) or k in(0,4) else c('fff3b0') if (j,k)==(1,1) else c('ffd34d') if j<3 else c('f0a52c'))
    return a
# ---- the sheet ----
SPRITES={}
def sheet():
    big=Image.new('RGBA',(1024,1024),(0,0,0,0))
    def add(name,x,y,a):
        SPRITES[name]=(x,y,a.w,a.h); big.paste(a.image(),(x,y))
        for n,(X,Y,w,h) in SPRITES.items(): assert n==name or x>=X+w or X>=x+a.w or y>=Y+h or Y>=y+a.h,(name,'lies over',n)
    add('seal',0,0,seal()); add('seal_hover',17,0,seal(True)); add('sun',34,0,sun(True)); add('no_sun',51,0,sun(False)); add('lamp',68,0,lamp())
    add('disc',0,24,quint_disc()); add('take',80,0,button(104,19)); add('take_hover',80,19,button(104,19,True))
    add('collector',0,72,collector())
    import ritual
    add('ritual',240,72,ritual.panel())
    for i,n in enumerate(ritual.NAMES): add('ritual_'+n,i*16,264,ritual.icon(n))
    for i,n in enumerate(('soul','quint','candle','blood')): add('need_'+n,200+i*10,264,ritual.small(n))
    import games
    games.put(add); games.overlays(big)
    return big
def spark(k):
    """A spark of Quint in four sizes."""
    rows=(("...#....","...#....","..###...","#######.","..###...","...#....","...#....","........"),
          ("........","...#....","...#....",".#####..","...#....","...#....","........","........"),
          ("........","........","...#....","..###...","...#....","........","........","........"),
          ("........","........","........","...#....","........","........","........","........"))[k]
    a=Art(8,8)
    for y,row in enumerate(rows):
        for x,ch in enumerate(row):
            if ch=='#': d=abs(x-3)+abs(y-3); a.px(x,y,c('f7ffd8') if d==0 else c('c8f25e') if d==1 else c('8fdc36') if d==2 else c('5fae22'))
    return a
def export(out):
    import os,json
    sheet().save(out+'textures/gui/magic.png')
    os.makedirs(out+'textures/particle',exist_ok=True); os.makedirs(out+'particles',exist_ok=True)
    for k in range(4): spark(k).image().save(out+f'textures/particle/spark_{k}.png')
    json.dump({'textures':[f'quinta:spark_{k}' for k in range(4)]},text_file(out+'particles/spark.json'),indent=1)
def gothic(im,x,y,t,col):
    letters.write(lambda X,Y: im.putpixel((X,Y),col) if 0<=X<im.width and 0<=Y<im.height else None,x,y,t)
def initial(im,x,y,ch,col=(240,196,92,255)):
    for j,row in enumerate(letters.INITIALS[ch]):
        for i,p in enumerate(row):
            if p=='#': im.putpixel((x+i,y+j),col)
INK_,RED_,GOLD_,DIM_=(33,19,11,255),(124,23,18,255),(240,196,92,255),(190,164,118,255)
def sprite(big,im,name,x,y,crop=None):
    X,Y,w,h=SPRITES[name]; s=big.crop((X,Y,X+w,Y+h))
    if crop: top=round(h*(1-crop)); s=s.crop((0,top,w,h)); y+=top
    im.alpha_composite(s,(x,y))
if __name__=='__main__':
    from folders import save_preview
    import mock
    big=sheet(); X,Y,w,h=SPRITES['collector']; im=big.crop((X,Y,X+w,Y+h))
    initial(im,25,14,'L'); gothic(im,44,17,'ight Collector III',INK_)
    r=math.ceil(BASIN); sprite(big,im,'disc',DX-r,DY-r,.62)
    for i in range(11): x,y=light_at(i); sprite(big,im,'lamp',math.floor(DX+x)-2,math.floor(DY+y)-2)
    gothic(im,112,42,'154,200 Quint',INK_); gothic(im,112,55,'146 per second',INK_); gothic(im,112,76,'It is evening',RED_)
    sprite(big,im,'take_hover',111,94); t='Take it'; gothic(im,163-letters.width(t)//2,99,t,GOLD_)
    gothic(im,37,137,'Shares its Quint with',DIM_)
    for i,n in enumerate(('blast_furnace_front','furnace_front','coal','honeycomb','book')): mock.put(im,n,round(USERS[0]+i*USERS[2])-8,USERS[1]-8,(1,2,1,None,1)[i])
    sprite(big,im,'seal',192,12); 
    out=Image.new('RGBA',(W+90,CH),(40,40,46,255)); out.paste(im,(0,0))
    for i,n in enumerate(('seal','seal_hover','sun','no_sun','lamp')): sprite(big,out,n,W+4+i*17,4)
    sprite(big,out,'disc',W+20,30)
    for k in range(4): out.alpha_composite(spark(k).image(),(W+4+k*12,90))
    save_preview(out.resize((out.width*4,out.height*4),0),'magic')
