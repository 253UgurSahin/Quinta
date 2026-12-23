"""Paints the Book of Quint: the open book on the table, its loose parts, and the item."""
from grim import *
from props import *
from blocks import METAL
import menus, letters
from folders import text_file
W,H=300,224
X0,Y0,X1,Y1=4,4,295,181            # the cover
LEFT,RIGHT,PAGE_W,PAGE_Y,PAGE_H=10,151,139,7,170
HOLES,HOLE_X,HOLE_Y=11,48,195       # the chapters in the wood
FLAMES=[(11,180),(29,188),(262,178)]
def panel():
    a=menus.table(W,H)
    for k in range(3): a.rect(X0+1,Y1+1+k,X1-X0+1,1,c('000000'),.5-.13*k)
    n=noise(X1-X0+1,Y1-Y0+1,3,3,5)
    for y in range(Y0,Y1+1):
        for x in range(X0,X1+1): a.px(x,y,[c('2f120e'),c('381611'),c('431b15')][int(np.clip(n[y-Y0,x-X0]*3.2,0,2))])
    for x in range(X0,X1+1): a.px(x,Y0,c('6a2f22')); a.px(x,Y1,c('190806'))
    for y in range(Y0,Y1+1): a.px(X0,y,c('6a2f22')); a.px(X1,y,c('190806'))
    for k,col in enumerate(('6b5330','9c8050','7c6138')):
        for y in range(8,Y1-4+k): a.px(9-k,y,c(col)); a.px(X1-5+k,y,c(col))
        for x in range(9-k,X1-4+k): a.px(x,Y1-4+k,c(col))
    parchment(a,LEFT,PAGE_Y,PAGE_W,PAGE_H,31,'right'); parchment(a,RIGHT,PAGE_Y,PAGE_W,PAGE_H,58,'left')
    for y in range(6,Y1-1): a.px(149,y,c('2a1a0d')); a.px(150,y,c('3b2614'))
    # a red vine down both outer edges
    red=Pen(a,BLOOD,15,.9)
    for side in(0,1):
        vine=[(12+int(round(1.6*math.sin(y/5.2+side*2))),y) for y in range(12,172)]
        if side: vine=[(W-1-x,y) for x,y in vine]
        for x,y in vine: red.dot(x,y,.75)
        for k,y in enumerate(range(36,170,9)):
            x=vine[y-12][0]; d=(1 if k%2 else -1)*(-1 if side else 1)
            for dx,dy in((d,0),(2*d,-1),(2*d,-2),(d,-2)): red.dot(x+dx,y+dy,.8)
    for fx,fy,x,y in((1,1,X0,Y0),(0,1,X1,Y0),(1,0,X0,Y1),(0,0,X1,Y1)): corner(a,x,y,fx,fy,13)
    # the row of chapters
    fx,fy,w,h=HOLE_X-5,HOLE_Y-5,HOLES*18+10,28
    for i in range(w): a.px(fx+i,fy,c('0b0604')); a.px(fx+i,fy+h-1,c('0b0604'))
    for j in range(h): a.px(fx,fy+j,c('0b0604')); a.px(fx+w-1,fy+j,c('0b0604'))
    for i in range(1,w-1): a.px(fx+i,fy+1,c('4d3621'),.8); a.px(fx+i,fy+h-2,c('140d08'),.8)
    for j in range(1,h-1): a.px(fx+1,fy+j,c('4d3621'),.8); a.px(fx+w-2,fy+j,c('140d08'),.8)
    for k in range(HOLES): well(a,HOLE_X+k*18,HOLE_Y)
    menus.stand(a,8,188,candle(26),WAX,13); menus.stand(a,26,196,candle(18),WAX,13)
    menus.stand(a,255,200,SKULL,BONE,18); a.paste(259,186,candle(20)[:15],WAX)
    inkwell(a,276,203)
    menus.light(a,FLAMES,lambda X,Y:Y>Y1+2 or Y<4 or X<4 or X>X1,lambda X,Y:PAGE_Y<=Y<=PAGE_Y+PAGE_H)
    return a
def inkwell(a,x,y):
    """A squat pot of ink with a goose feather in it."""
    for i in range(14): a.px(x+i,y+12,c('000000'),.45)
    # the feather, from the pot up to its tip
    base,tip=(x+7,y+1),(x+13,y-20); n=60; F=[c('8f7b52'),c('bfae80'),c('dccfa6'),c('f4ecd2')]
    pts=[]
    for k in range(n+1):
        t=k/n; px_=base[0]+(tip[0]-base[0])*t+2.6*math.sin(math.pi*t); py=base[1]+(tip[1]-base[1])*t; pts.append((t,px_,py))
    body=set()
    for t,u,v in pts:
        if t<.22: continue
        half=3.4*math.sin(math.pi*min(1,(t-.2)/.86))**.8
        for s in range(-4,5):
            if abs(s)<=half: body.add((int(round(u+s*.86)),int(round(v+s*.5)),s))
    for X,Y,s in body: a.px(X,Y,F[1] if s>1 else F[2] if s>-2 else F[3])
    cells={(X,Y) for X,Y,_ in body}
    for X,Y in cells:
        for dx,dy in((1,0),(-1,0),(0,1),(0,-1)):
            if (X+dx,Y+dy) not in cells: a.px(X+dx,Y+dy,c('2a1c10'))
    for t,u,v in pts:
        if t<.95: a.px(round(u),round(v),c('7d6a3f') if t>.2 else c('dccfa6'))
    for X,Y in sorted(cells):
        if (X*3+Y*5)%11==0: a.px(X,Y,F[0],.7)
    G=[c('0b0a10'),c('1c1a28'),c('34314a'),c('6b688c'),c('a9a6c4')]
    rows=("...oooooo...","..oCccccCo..","..okkkkkko..",".oo222222oo.","o3422222221o","o3222222211o","o2222222111o","o2222221111o","o1222211111o",".o11111111o.","..oooooooo..")
    look={'o':G[0],'C':BRONZE[4],'c':BRONZE[3],'k':BRONZE[1],'1':G[1],'2':G[2],'3':G[3],'4':G[4]}
    for j,row in enumerate(rows):
        for i,ch in enumerate(row):
            if ch!='.': a.px(x+1+i,y+1+j,look[ch])
def tray():
    """The crafting grid: nine hollows in a bronze frame."""
    a=Art(60,60)
    for y in range(60):
        for x in range(60):
            e=min(x,y,59-x,59-y)
            if e<3: a.px(x,y,c('1c100a') if e==0 else (BRONZE[3] if x+y<59 else BRONZE[1]) if e==1 else BRONZE[0])
    for r in range(3):
        for k in range(3): well(a,3+k*18,3+r*18)
    return a
def hollow(r):
    n=int(r+1.4)*2; a=Art(n,n); medallion(a,n//2,n//2,r); return a
def frame(col,n=22):
    """Lies around the hollow of the chapter that is open."""
    a=Art(n,n); G=METAL['gold']
    for y in range(n):
        for x in range(n):
            e=min(x,y,n-1-x,n-1-y)
            if e==0: a.px(x,y,c('0c0704'))
            elif e==1: a.px(x,y,G[4] if x+y<n-1 else G[2])
    return a
def initial(): a=Art(19,19); menus.initial_box(a,0,0); return a
def emblem():
    """The magic circle on the first page, with room for the Quint Core."""
    n=84; m=n/2; a=Art(n,n); ink=Pen(a,INK,3); faint=Pen(a,FADED,4,.75); red=Pen(a,BLOOD,5,.85)
    ink.circle(m,m,41); ink.circle(m,m,39.4,.55); ink.circle(m,m,29.5,.8)
    for i,z in enumerate(ZODIAC): x,y=menus.at(34.4,i*30+15); ink.rows(round(m+x-3.5),round(m+y-3.5),z,.95)
    pts=[menus.at(29,i*72) for i in range(5)]
    for i in range(5): p,q=pts[i],pts[(i+1)%5]; red.line(m+p[0]-.5,m+p[1]-.5,m+q[0]-.5,m+q[1]-.5,.8)
    for i in range(24): x,y=menus.at(29,i*15+7.5); X,Y=menus.at(31.5,i*15+7.5); faint.line(m+x-.5,m+y-.5,m+X-.5,m+Y-.5)
    medallion(a,m,m,17)
    return a
def ground(w=118,h=50):
    """A circle in ink, seen from the side, for the little setups to stand on."""
    a=Art(w,h); ink=Pen(a,INK,3); faint=Pen(a,FADED,4,.75); red=Pen(a,BLOOD,5,.8)
    def ring(pen,k,t=None):
        seen=set()
        for i in range(900):
            an=i*2*math.pi/900; p=(math.floor(w/2+(w/2-1)*k*math.cos(an)),math.floor(h/2+(h/2-1)*k*math.sin(an)))
            if p not in seen: seen.add(p); pen.dot(*p,t)
    ring(ink,1); ring(ink,.95,.5); ring(faint,.76,.8)
    for i in range(36):
        an=i*math.pi/18; f=lambda k:(w/2+(w/2-1)*k*math.cos(an)-.5,h/2+(h/2-1)*k*math.sin(an)-.5); faint.line(*f(.95),*f(.88 if i%3 else .78))
    q=[(w/2+(w/2-1)*.76*math.sin(i*2*math.pi/5)-.5,h/2-(h/2-1)*.76*math.cos(i*2*math.pi/5)-.5) for i in range(5)]
    for i in range(5): red.line(*q[i],*q[(i+1)%5],.6)
    return a
def spot(w=52,h=22):
    """The same circle for one block. Too small for the signs, so only the rings."""
    a=Art(w,h); ink=Pen(a,INK,3); faint=Pen(a,FADED,4,.75)
    for pen,k in((ink,1),(faint,.8)):
        seen=set()
        for i in range(400):
            an=i*math.pi/200; p=(math.floor(w/2+(w/2-1)*k*math.cos(an)),math.floor(h/2+(h/2-1)*k*math.sin(an)))
            if p not in seen: seen.add(p); pen.dot(*p)
    return a
def pocket(rows=6,columns=13):
    """The holes of a pouch or a chest in small: thirteen by six, of which a smaller one shows less."""
    a=Art(columns*8+1,rows*8+1)
    for y in range(a.h):
        for x in range(a.w):
            i,j=x%8,y%8
            a.px(x,y,BRONZE[0] if i==0 or j==0 else c('1f1510') if i==1 or j==1 else c('33261d'))
    return a
def pick(n=28):
    """A ring of gold around the hollow that was picked."""
    a=Art(n,n); G=METAL['gold']
    for y in range(n):
        for x in range(n):
            r=math.hypot(x+.5-n/2,y+.5-n/2)
            if 10.6<=r<12.5: a.px(x,y,G[4] if x+y<n-3 else G[3] if x+y<n+4 else G[2])
            elif 12.5<=r<13.5: a.px(x,y,c('0c0704'))
    return a
ICON="""
................
..ooooooooooo...
.oSRRRRRRRRRRo..
.oSBbrrrrrrbBdo.
.oSbrrrrrrrrbdo.
.oSrrrryyrrrrdo.
.oSrrryGgyrrrdo.
.oSrryGLggyrrdo.
.oSrryGggkyrrdo.
.oSrrrygkyrrrdo.
.oSrrrryyrrrrdo.
.oSbrrrrrrrrbdo.
.oSBbrrrrrrbBdo.
.osPPPPPPPPPPPo.
.osppppppppppo..
..ooooooooooo..."""
def icon():
    a=Art(16,16); look={'o':c('1b0806'),'S':c('7a2a1f'),'s':c('4a1510'),'R':c('9c3a2a'),'r':c('6e2018'),'d':c('4a1510'),'B':BRONZE[4],'b':BRONZE[2],'y':BRONZE[3],
        'L':c('f3ffd0'),'G':c('c4f766'),'g':c('8fdc36'),'k':c('4f9a1f'),'P':c('e6d6a4'),'p':c('b8985d')}
    for y,row in enumerate(ICON.strip('\n').split('\n')):
        for x,ch in enumerate(row):
            if ch!='.': a.px(x,y,look[ch])
    return a
PARTS={}
def sheet():
    big=Image.new('RGBA',(512,256),(0,0,0,0)); big.paste(panel().image(),(0,0))
    def add(name,x,y,a):
        PARTS[name]=(x,y,a.w,a.h); assert x+a.w<=512 and y+a.h<=256,name; big.paste(a.image(),(x,y))
        for n,(X,Y,w,h) in PARTS.items(): assert n==name or x>=X+w or X>=x+a.w or y>=Y+h or Y>=y+a.h,(name,'lies over',n)
    add('tray',300,0,tray()); add('emblem',362,0,emblem()); add('initial',448,0,initial()); add('chosen',470,0,frame(None))
    add('result',300,62,hollow(13.4)); add('tab',330,62,hollow(9.6)); add('ground',300,92,ground()); add('spot',420,92,spot()); add('pocket',300,144,pocket()); add('pick',476,92,pick())
    return big
def export(root):
    import json
    sheet().save(root+'textures/gui/guide.png'); icon().image().save(root+'textures/item/book_of_quint.png')
    with text_file(root+'models/item/book_of_quint.json') as f: json.dump({'parent':'minecraft:item/generated','textures':{'layer0':'quinta:item/book_of_quint'}},f,indent=1); f.write('\n')
if __name__=='__main__':
    import mock
    from folders import save_preview
    big=sheet(); print(PARTS); im=big.crop((0,0,W,H)); ink,red,gold=(33,19,11,255),(124,23,18,255),(240,196,92,255)
    def part(name,x,y): X,Y,w,h=PARTS[name]; s=big.crop((X,Y,X+w,Y+h)); im.alpha_composite(s,(x,y))
    def gothic(x,y,t,col): letters.write(lambda X,Y:im.putpixel((X,Y),col),x,y,t)
    def title(x,t):
        part('initial',x-3,11)
        for j,row in enumerate(letters.INITIALS[t[0]]):
            for i,q in enumerate(row):
                if q=='#': im.putpixel((x+i,14+j),gold)
        gothic(x+19,17,t[1:],ink)
    title(20,'Quintium'); title(161,'Quint Core')
    for k,l in enumerate(('An alloy of what five vanilla','ores give you. It does not','matter where you put them.')): mock.text(im,20,37+k*10,l,ink)
    part('tray',20,98); part('result',112,114); part('tray',161,98); part('ground',30,60)
    for i,n in zip((0,2,4,6,8),('copper_ingot','iron_ingot','gold_ingot','redstone','lapis_lazuli')): mock.put(im,n,24+i%3*18,102+i//3*18)
    for i,f in enumerate(FLAMES):
        s=Art(7,9); import props; s.paste(0,0,props.FLAMES[i%4],FIRE); im.alpha_composite(s.image(),f)
    part('chosen',HOLE_X+18-2,HOLE_Y-2)
    out=Image.new('RGBA',(W*4+20,H*4+520),(40,40,46,255)); out.paste(im.resize((W*4,H*4),0),(0,0))
    x=10
    for n in('emblem','tab','initial'): X,Y,w,h=PARTS[n]; s=big.crop((X,Y,X+w,Y+h)); bg=Image.new('RGBA',(w,h),(196,166,105,255)); bg.alpha_composite(s); out.paste(bg.resize((w*4,h*4),0),(x,H*4+10)); x+=w*4+10
    ic=icon().image(); bg=Image.new('RGBA',(16,16),(139,139,139,255)); bg.alpha_composite(ic); out.paste(bg.resize((256,256),0),(x,H*4+10)); out.paste(bg.resize((48,48),0),(x+270,H*4+10)); out.alpha_composite(ic.resize((48,48),0),(x+270,H*4+80))
    for k,ch in enumerate('BLPQS'):
        for j,row in enumerate(letters.INITIALS[ch]):
            for i,q in enumerate(row):
                if q=='#': out.paste(gold,(x+k*64+i*4,H*4+290+j*4,x+k*64+i*4+4,H*4+294+j*4))
    save_preview(out,'guide')
