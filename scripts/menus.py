"""Paints the menus and their moving parts on one sheet of 1024 x 1024."""
from grim import *
from props import *
import letters, json
from folders import text_file
W,H=276,228                     # exchange table
CX,CY,R0,R1,R2=203,70,62,50,26  # great circle and its two rings
SX,SY=45,79                     # selling circle
FX,FY=81,97                     # forget medallion
W2=232                          # condenser
TX,TY=116,68                    # its target
PLACES=[(R1,i*30) for i in range(12)]+[(R2,i*45) for i in range(8)]
def at(r,deg): t=math.radians(deg); return r*math.sin(t),-r*math.cos(t)
def whole(p): return tuple(math.floor(v+.5+1e-9) for v in p)
def write(a,x,y,t,col,k=1.0): letters.write(lambda X,Y:a.px(X,Y,col,k),x,y,t)

def table(w,H=H):
    """The dark table top that everything lies on."""
    a=Art(w,H); wood(a,0,0,w,H,7)
    for i in range(w):
        for j in (0,H-1): a.px(i,j,c('050302'))
        a.px(i,1,c('5b4126')); a.px(i,2,c('3a2817')); a.px(i,H-2,c('130c07')); a.px(i,H-3,c('1d130b'))
    for j in range(H):
        for i in (0,w-1): a.px(i,j,c('050302'))
        if 0<j<H-1: a.px(1,j,c('5b4126')); a.px(w-2,j,c('130c07'))
    return a
def inventory(a,x,dy=0):
    """x is the left side of the first hollow."""
    fx,fy,w,h=x-5,140+dy,172,85
    for i in range(w): a.px(fx+i,fy,c('0b0604')); a.px(fx+i,fy+h-1,c('0b0604'))
    for j in range(h): a.px(fx,fy+j,c('0b0604')); a.px(fx+w-1,fy+j,c('0b0604'))
    for i in range(1,w-1): a.px(fx+i,fy+1,c('4d3621'),.8); a.px(fx+i,fy+h-2,c('140d08'),.8)
    for j in range(1,h-1): a.px(fx+1,fy+j,c('4d3621'),.8); a.px(fx+w-2,fy+j,c('140d08'),.8)
    for r in range(3):
        for k in range(9): well(a,x+k*18,145+dy+r*18)
    for k in range(9): well(a,x+k*18,203+dy)
def stand(a,x,y,rows,pal,w):
    for i in range(w): a.px(x+i+1,y+len(rows),c('000000'),.45)
    a.paste(x,y,rows,pal)
def light(a,flames,on_table,on_page):
    for r,k,mask in((34,.55,on_table),(46,.16,on_page)):
        for x,y in flames: glow(a,x+3.5,y+5,r,mask,k)
def initial_box(a,x,y):
    for j in range(19):
        for i in range(19):
            e=min(i,18-i,j,18-j)
            a.px(x+i,y+j,INK if e==0 else BRONZE[2] if e==1 else c('4a0c0a') if e==2 or (i*3+j*5)%7 else c('7c1f16'))

def book():
    a=table(W); x0,y0,x1,y1=4,4,271,137
    for k in range(3): a.rect(x0+1,y1+1+k,x1-x0+1,1,c('000000'),.5-.13*k)
    n=noise(x1-x0+1,y1-y0+1,3,3,5)
    for y in range(y0,y1+1):
        for x in range(x0,x1+1): a.px(x,y,[c('2f120e'),c('381611'),c('431b15')][int(np.clip(n[y-y0,x-x0]*3.2,0,2))])
    for x in range(x0,x1+1): a.px(x,y0,c('6a2f22')); a.px(x,y1,c('190806'))
    for y in range(y0,y1+1): a.px(x0,y,c('6a2f22')); a.px(x1,y,c('190806'))
    for k,col in enumerate(('6b5330','9c8050','7c6138')):       # the pages underneath
        for y in range(8,133+k): a.px(9-k,y,c(col)); a.px(266+k,y,c(col))
        for x in range(9-k,267+k): a.px(x,133+k,c(col))
    parchment(a,10,7,127,126,21,'right'); parchment(a,139,7,127,126,44,'left')
    for y in range(6,136): a.px(137,y,c('2a1a0d')); a.px(138,y,c('3b2614'))
    for fx,fy,x,y in((1,1,x0,y0),(0,1,x1,y0),(1,0,x0,y1),(0,0,x1,y1)): corner(a,x,y,fx,fy,12)
    return a
def great_circle(a):
    ink=Pen(a,INK,3); faint=Pen(a,FADED,4,.75); red=Pen(a,BLOOD,5,.85)
    ink.circle(CX,CY,R0); ink.circle(CX,CY,R0-1.6,.55); ink.circle(CX,CY,51.5,.8)
    for i in range(72):
        if i%6: x,y=at(60.5,i*5); X,Y=at(58.8 if i%3 else 57.6,i*5); faint.line(CX+x-.5,CY+y-.5,CX+X-.5,CY+Y-.5)
    pts=[at(R1,i*30) for i in range(12)]
    for step,pen,k in((5,faint,.6),(4,red,.62)):
        for i in range(12): p,q=pts[i],pts[(i+step)%12]; pen.line(CX+p[0]-.5,CY+p[1]-.5,CX+q[0]-.5,CY+q[1]-.5,k)
    ink.circle(CX,CY,R2+.5,.85); ink.circle(CX,CY,13.5,.8)
    for i,s in enumerate(ZODIAC): x,y=at(55.6,i*30+15); ink.rows(round(CX+x-3.5),round(CY+y-3.5),s,.95)
    for r,d in PLACES: x,y=whole(at(r,d)); medallion(a,CX+x,CY+y,9.6)
    medallion(a,CX,CY,10.4,IRON,(c('2a0c0a'),c('3d120f'),c('4d1813')))
def left_page(a):
    ink=Pen(a,INK,13); faint=Pen(a,FADED,14,.75); red=Pen(a,BLOOD,15,.9)
    vine=[(12+int(round(1.6*math.sin(y/5.2))),y) for y in range(12,130)]
    for x,y in vine: red.dot(x,y,.75)
    for k,y in enumerate(range(36,128,9)):
        x=vine[y-12][0]; d=1 if k%2 else -1
        for dx,dy in((d,0),(2*d,-1),(2*d,-2),(d,-2)): red.dot(x+dx,y+dy,.8)
    initial_box(a,17,11); strip(a,17,34,114,13)
    # a fire triangle with the three primes of alchemy around it
    ink.circle(SX,SY,27.5); ink.circle(SX,SY,25.8,.5); tri=[at(25,d) for d in(0,120,240)]
    for i in range(3): p,q=tri[i],tri[(i+1)%3]; red.line(SX+p[0]-.5,SY+p[1]-.5,SX+q[0]-.5,SY+q[1]-.5,.8)
    for i in range(24): x,y=at(27,i*15+7.5); X,Y=at(29.5,i*15+7.5); faint.line(SX+x-.5,SY+y-.5,SX+X-.5,SY+Y-.5)
    for sign,d in((MERCURY,60),(SALT,180),(SULFUR,300)): x,y=at(19.6,d); ink.rows(round(SX+x-3.5),round(SY+y-3.5),sign,.95)
    medallion(a,SX,SY,13.4); ink.rows(79,65,HAND,.95)
    medallion(a,FX,FY,9.6,IRON); x=Pen(a,c('b32c22'),8,1)
    for i in range(-4,5):
        for w in(0,1): x.dot(FX-.5+i+w-(i>0),FY-.5+i); x.dot(FX-.5+i+w-(i>0),FY-.5-i)
    strip(a,17,113,114,13)
def exchange():
    a=book(); left_page(a); great_circle(a); inventory(a,56)
    stand(a,10,166,candle(52),WAX,13); stand(a,30,184,candle(36),WAX,13)
    stand(a,233,194,SKULL,BONE,18); a.paste(237,172,candle(28)[:23],WAX)
    light(a,FLAMES1,lambda X,Y:Y>139 or Y<4 or X<4 or X>271,lambda X,Y:7<=Y<=134)
    return a
FLAMES1=[(13,158),(33,176),(240,164)]

def rod(a,x,y0,y1):
    """A wooden roller with bronze knobs."""
    for y in range(y0,y1+1):
        for i,col in enumerate(('1d0f07','4a2d17','7a4e28','936338','7a4e28','4a2d17','1d0f07')): a.px(x+i,y,lum(c(col),.92 if (y*7+i)%11==0 else 1))
    for top in(1,0):
        y=y0-5 if top else y1+1
        for j,row in enumerate(('..#####..','.#######.','#########','.#######.','..#####..')):
            for i,ch in enumerate(row):
                if ch=='#': a.px(x-1+i,y+j,BRONZE[3] if i in(2,3) and j in(1,2) else BRONZE[1] if i>5 or j==4 else BRONZE[0] if i in(0,8) else BRONZE[2])
def tray(a,x,y,n):
    """A shallow wooden box with n by n hollows; x,y is the first hollow."""
    s=n*18
    for k in range(2): a.rect(x-1,y+s+3+k,s+5,1,c('000000'),.4-.18*k); a.rect(x+s+3+k,y-1,1,s+4,c('000000'),.4-.18*k)
    for k,(lo,hi) in enumerate((('2a1a0e','2a1a0e'),('8a6038','55381d'),('6b4726','6b4726'))):
        b=3-k; w=s+2*b
        for i in range(w): a.px(x-b+i,y-b,c(lo)); a.px(x-b+i,y+s+b-1,c(hi))
        for j in range(1,w-1): a.px(x-b,y-b+j,c(lo)); a.px(x+s+b-1,y-b+j,c(hi))
    for r in range(n):
        for k in range(n): well(a,x+k*18,y+r*18)
def tube(a,x,y,w):
    """The empty glass tube; the liquid is drawn by the game."""
    for i in range(w):
        for j,col in enumerate(('2a1a0e','5c5a48','2b2419','241d14','241d14','241d14','2b2419','6f6c56','2a1a0e')): a.px(x+i,y+j,c(col))
    for X in(x-3,x+w):
        for i in range(3):
            for j in range(11): a.px(X+i,y-1+j,BRONZE[0] if j in(0,10) else BRONZE[4] if j==2 else BRONZE[3] if j<4 else BRONZE[2] if j<7 else BRONZE[1])
def alembic(a,x,y):
    ink=Pen(a,INK,31,.95); faint=Pen(a,FADED,32,.8)
    ink.circle(x+9,y+13,6.6); faint.circle(x+9,y+13,5.2,.4)
    for i in range(-5,6): faint.dot(x+9+i,y+15,.8)
    ink.line(x+6,y+6,x+6,y+2); ink.line(x+11,y+6,x+11,y+3); ink.line(x+6,y+2,x+8,y); ink.line(x+8,y,x+11,y+1)
    ink.line(x+11,y+1,x+30,y+11); ink.line(x+11,y+4,x+28,y+13)
    ink.circle(x+31,y+19,5); ink.line(x+28,y+12,x+28,y+14); ink.line(x+32,y+11,x+32,y+14)
    for i in range(-4,4): faint.dot(x+31+i,y+21,.8)
    for X in(x+1,x+17): ink.line(X,y+17,X-(1 if X<x+5 else -1),y+29)
    ink.line(x-1,y+30,x+37,y+30)
    for i in range(3): faint.line(x+4+i*5,y+29,x+7+i*5,y+28,.9)
def condenser():
    a=table(W2)
    for k in range(3): a.rect(14,136+k,206,1,c('000000'),.45-.12*k)
    parchment(a,10,5,212,133,87,None,True); rod(a,5,9,131); rod(a,W2-12,9,131)
    ink=Pen(a,INK,23); faint=Pen(a,FADED,24,.75); red=Pen(a,BLOOD,25,.9)
    initial_box(a,17,11)
    ink.circle(TX,TY,21.5); ink.circle(TX,TY,19.8,.5); tri=[at(19.5,d) for d in(90,210,330)]
    for i in range(3): p,q=tri[i],tri[(i+1)%3]; red.line(TX+p[0]-.5,TY+p[1]-.5,TX+q[0]-.5,TY+q[1]-.5,.85)
    for i in range(16): x,y=at(21,i*22.5+11.25); X,Y=at(23,i*22.5+11.25); faint.line(TX+x-.5,TY+y-.5,TX+X-.5,TY+Y-.5)
    medallion(a,TX,TY,10.4)
    alembic(a,TX-19,91); tray(a,20,46,4); tray(a,140,46,4); tube(a,20,124,192)
    for i,sign in enumerate(METALS): faint.rows(114+i*15,17,sign,.85)
    inventory(a,34); stand(a,9,172,candle(46),WAX,13); stand(a,209,204,BOTTLE,GLASS,14)
    for k,(dx,top,ph) in enumerate(((0,150,0),(3,163,2.1),(-3,172,4))):
        for y in range(top,203):
            f=(203-y)/(203-top); wob=(1.2+3.2*f)*math.sin(y/6.5+ph)
            for w in range(1+int(2.2*f)): a.px(217+dx*f+wob+w,y,c('a9e67a'),.34*(1-f)**.8 if (y+w)%5 else .16*(1-f))
    light(a,FLAMES2,lambda X,Y:Y>139,lambda X,Y:5<=Y<=134)
    return a
FLAMES2=[(12,164)]

GOLD=c('f0c45c')
def soft(w,h,f):
    a=Art(w,h)
    for y in range(h):
        for x in range(w):
            r=f(x,y)
            if r: a.rgb[y,x]=r[0]; a.a[y,x]=r[1]
    return a
def halo(r):
    """Light around and inside a medallion that the mouse is on."""
    n=int(r+4)*2; m=n/2
    def f(x,y):
        d=math.hypot(x+.5-m,y+.5-m)
        if d>r+3: return None
        if d>r: return GOLD,.75*(1-(d-r)/3.2)
        if d>r-2: return c('ffe9a8'),1
        return GOLD,.30
    return soft(n,n,f)
def round_shade(r):
    n=int(r+1)*2; m=n/2; return soft(n,n,lambda x,y:(c('1c130c'),.62) if math.hypot(x+.5-m,y+.5-m)<=r else None)
def banner(w=118,h=17):
    """A parchment speech scroll with folded, notched ends."""
    a=Art(w,h)
    for y in range(3,h):
        cut=max(0,round(5*(1-abs(y-9.5)/6.5)))
        for x in range(cut,10):
            col=INK if y in(3,h-1) or x==cut else c('a07f4c') if x>7 else c('c4a669')
            a.px(x,y,col); a.px(w-1-x,y,col)
    for y in range(14,h):
        for x in range(9,13-(y-14)): a.px(x,y,c('3b2614')); a.px(w-1-x,y,c('3b2614'))
    for y in range(14):
        for x in range(9,w-9): a.px(x,y,INK if y in(0,13) or x in(9,w-10) else c('f7ebc4') if y==1 else c('cdb67f') if y==12 else c('ead9a8'))
    return a
# where the moving parts are on the sheet: name -> (x, y, painter)
def one(rows,col,flip=False):
    a=Art(len(rows[0]),len(rows)); a.paste(0,0,rows,{'#':col},flip); return a
def liquid(w=192,h=7):
    a=Art(w,h); n=noise(w,h,5,3,77)
    for x in range(w):
        for y,col in enumerate(('d6ff86','8fdc36','6cc128','4f9a1f','4f9a1f','3a7a17','2c5a14')):
            a.px(x,y,c(col) if n[y,x]<.8 or y in(0,6) else c('b9f25e'))
    return a
SPRITES={}
def sheet():
    import pouch,shop
    big=Image.new('RGBA',(1024,1024),(0,0,0,0)); big.paste(exchange().image(),(0,0)); big.paste(condenser().image(),(W,0))
    for kind,at in zip(pouch.KINDS,((512,0),(744,0),(0,278),(232,278),(464,278))): big.paste(pouch.panel(kind).image(),at)
    big.paste(shop.furnace().image(),(0,512)); big.paste(shop.stall().image(),(232,512))
    def add(name,x,y,a):
        SPRITES[name]=(x,y,a.w,a.h); big.paste(a.image(),(x,y))
        for n,(X,Y,w,h) in SPRITES.items(): assert n==name or x>=X+w or X>=x+a.w or y>=Y+h or Y>=y+a.h,(name,'lies over',n)
    for i,f in enumerate(FLAMES): a=Art(7,9); a.paste(0,0,f,FIRE); add(f'flame{i}',i*7,232,a)
    add('next',32,232,one(POINT,INK)); add('next_hover',32,243,one(POINT,c('b3261c')))
    add('previous',49,232,one(POINT,INK,True)); add('previous_hover',49,243,one(POINT,c('b3261c'),True))
    add('scales',68,232,one(SCALES,c('a4553f'))); add('halo',84,232,halo(9.6)); add('big_halo',112,232,halo(13.4)); add('shade',148,232,round_shade(7.8))
    add('banner',168,232,banner()); add('liquid',0,268,liquid())
    for i,a in enumerate(shop.green_flames()): add(f'green_flame{i}',i*7,752,a)
    field=Art(*shop.TAG); shop.price_tag(field,0,0,field=True); add('board',32,752,shop.board()); add('field',112,752,field)
    return big
def export(root):
    sheet().save(root+'textures/gui/menus.png')
    for name,glyphs,order,cw,ch,cols,ascent in (('gothic',letters.LETTERS,letters.ORDER,11,11,16,8),('initials',letters.INITIALS,'ECDGIBFLPQSAMWHKTOR',13,13,6,7)):
        im,chars=letters.sheet(glyphs,order,cw,ch,cols); im.save(root+f'textures/font/{name}.png')
        json.dump({'providers':[{'type':'bitmap','file':f'quinta:font/{name}.png','ascent':ascent,'height':ch,'chars':chars},{'type':'reference','id':'minecraft:default'}]},text_file(root+f'font/{name}.json'),indent=2)
if __name__=='__main__':
    import mock; from mock import put
    from folders import save_preview
    big=sheet()
    def sprite(im,name,x,y): X,Y,w,h=SPRITES[name]; s=big.crop((X,Y,X+w,Y+h)); im.alpha_composite(s,(x,y))
    def gothic(im,x,y,t,col,shadow=False):
        def dot(k,col): return lambda X,Y: im.putpixel((X+k,Y+k),col) if 0<=X+k<im.width and 0<=Y+k<im.height else None
        if shadow: letters.write(dot(1,tuple(v//4 for v in col[:3])+(255,)),x,y,t)
        letters.write(dot(0,col),x,y,t)
    def initial(im,x,y,ch,col):
        for j,row in enumerate(letters.INITIALS[ch]):
            for i,p in enumerate(row):
                if p=='#': im.putpixel((x+i,y+j),col)
    ink,red,gold,dim=(33,19,11,255),(124,23,18,255),(240,196,92,255),(190,164,118,255)
    def exchange_mock(names,page='1/3',hint=None,poor=(),hover=None,balance='88,392',buttons=True):
        im=big.crop((0,0,W,H)); initial(im,20,14,'E',gold); gothic(im,39,17,'xchange Table',ink)
        mock.text(im,21,37,'Search...',(150,126,88,255),True); gothic(im,79,51,'Sell',red); gothic(im,93,93,'Forget',red)
        gothic(im,21,115,'Balance',dim,True); gothic(im,127-letters.width(balance),115,balance,gold,True)
        gothic(im,260-letters.width(page),13,page,(84,58,32,255))
        if buttons: sprite(im,'previous',142,119); sprite(im,'next_hover',247,119)
        for i,n in enumerate(names):
            x,y=whole(at(*PLACES[i])); 
            if hover==i: sprite(im,'halo',CX+x-13,CY+y-13)
            put(im,n,CX-8+x,CY-8+y)
            if i in poor: sprite(im,'shade',CX+x-8,CY+y-8)
        sprite(im,'scales',CX-6,CY-5)
        if hint: sprite(im,'banner',CX-59,CY+17); gothic(im,CX-letters.width(hint)//2,CY+20,hint,red)
        for i,(x,y) in enumerate(FLAMES1): sprite(im,f'flame{i}',x,y)
        for k,(n,q) in enumerate((('iron_ingot',64),('oak_log',12),('coal',30),('netherite_ingot',2),('obsidian',9),('bread',5))): put(im,n,57+k*18,204,q)
        return im
    items='diamond_pickaxe iron_block golden_apple ender_pearl gold_ingot emerald diamond bow compass_00 iron_ingot copper_ingot lapis_lazuli bucket bookshelf glass oak_log redstone coal netherite_ingot obsidian'.split()
    A=exchange_mock(items,poor=(8,9,10),hover=2); B=exchange_mock([],page='',hint='Sell an item',balance='0',buttons=False)
    im=big.crop((W,0,W+W2,H)); initial(im,20,14,'C',gold); gothic(im,39,17,'ondenser',ink); t='1,234 / 1,820 Quint'; gothic(im,TX-letters.width(t)//2,33,t,ink)
    gothic(im,18,33,'In',red); gothic(im,215-letters.width('Out'),33,'Out',red)
    X,Y,w,h=SPRITES['liquid']; im.alpha_composite(big.crop((X,Y,X+int(192*1234/1820),Y+h)),(20,125))
    put(im,'ender_pearl',TX-8,TY-8)
    for k,(n,q) in enumerate((('iron_ingot',64),('coal',30),('redstone',12))): put(im,n,21+k*18,47,q)
    for k,q in enumerate((16,16,9)): put(im,'ender_pearl',141+k*18,47,q)
    sprite(im,'flame1',12,164); sprite(im,'flame2',TX-13,110)
    out=Image.new('RGBA',(W*2+4,H*2+4),(40,40,46,255)); out.paste(A,(0,0)); out.paste(B,(W+4,0)); out.paste(im,(0,H+4)); out.paste(big.crop((0,228,W,272)),(W+4,H+4),big.crop((0,228,W,272)))
    save_preview(out.resize((out.width*3,out.height*3),0),'menus')
