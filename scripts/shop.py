"""Paints the menus of the Alchemist's Furnace and the Market Stall."""
from grim import *
from props import *
import menus,pouch
W,H,SH=menus.W2,menus.H,menus.H+6      # the stall is a little higher
CX=116
# ---- the furnace: a sheet that lay too close to the fire, nailed to the table ----
MX,MY,RING=CX,80,15.5                  # the medallion with what is in the fire, and the sockets around it
MOUTH=(113,103)                        # the flame
ELEMENTS=["...#...|..#.#..|..#.#..|.#...#.|.#...#.|#.....#|#######","...#...|..#.#..|..#.#..|.#####.|.#...#.|#.....#|#######"]
ELEMENTS=[e.split('|') for e in ELEMENTS]; ELEMENTS=[ELEMENTS[0],ELEMENTS[1],ELEMENTS[0][::-1],ELEMENTS[1][::-1]]
BRICKS=[c('6f2f22'),c('8f4230'),c('a5553c'),c('b96c4e')]
INGOTS="""
......oooooo.....
.....oHMMMMoo....
....oHMMMMMoDo...
....ooooooooDo...
.oooooo.oooooooo.
oHMMMMoooYyyyyoo.
HMMMMMoDYyyyyyoro
oooooooDoooooooro
.oooooooooooooo..""".strip('\n').split('\n')
INGOT={'o':c('17110c'),'H':c('b9bec8'),'M':c('80858f'),'D':c('4b4e56'),'Y':c('ffd98a'),'y':c('f08a2c'),'r':c('a63f12')}
def sockets(): return [menus.whole(menus.at(RING,i*15)) for i in range(24)]
def tray(a,x,y,cols,rows):
    """The same wooden box as in the Condenser, for any number of hollows."""
    w,h=cols*18,rows*18
    for k in range(2): a.rect(x-1,y+h+3+k,w+5,1,c('000000'),.4-.18*k); a.rect(x+w+3+k,y-1,1,h+4,c('000000'),.4-.18*k)
    for k,(lo,hi) in enumerate((('2a1a0e','2a1a0e'),('8a6038','55381d'),('6b4726','6b4726'))):
        b=3-k; ww,hh=w+2*b,h+2*b
        for i in range(ww): a.px(x-b+i,y-b,c(lo)); a.px(x-b+i,y+h+b-1,c(hi))
        for j in range(1,hh-1): a.px(x-b,y-b+j,c(lo)); a.px(x+w+b-1,y-b+j,c(hi))
    for r in range(rows):
        for k in range(cols): well(a,x+k*18,y+r*18)
def nail(a,x,y):
    for j,row in enumerate((".ooo.","oHMMo","oMMDo","oMDDo",".ooo.")):
        for i,ch in enumerate(row):
            if ch!='.': a.px(x+i,y+j,{'o':IRON[0],'H':IRON[4],'M':IRON[2],'D':IRON[1]}[ch])
    a.px(x+3,y+5,c('000000'),.35); a.px(x+4,y+5,c('000000'),.35); a.px(x+5,y+4,c('000000'),.3)
def arrow(a,x,y,w,seed):
    """An arrow with feathers, drawn with a quill."""
    ink=Pen(a,INK,seed,.95); red=Pen(a,BLOOD,seed+1,.9)
    ink.line(x+3,y,x+w-4,y); ink.rows(x+w-6,y-3,("#.....","###...",".####.","..####",".####.","###...","#....."),.95)
    for k in range(3): red.line(x+k*3,y-3,x+3+k*3,y-1); red.line(x+k*3,y+3,x+3+k*3,y+1)
def scorch(a,x0,y0,w,h):
    """Brown and black where the sheet was too close to the fire."""
    n=noise(W,H,7,5,91); fine=noise(W,H,2,2,92)
    for y in range(y0,y0+h):
        for x in range(x0,x0+w):
            if not a.a[y,x]: continue
            d=min(math.hypot(x-(x0+w),(y-(y0+h))*1.1),math.hypot((x-x0)*.9,(y-(y0+h))*1.2)+7,math.hypot((x-(x0+w))*1.1,y-y0)+13)
            v=(26-d)/26+(n[y,x]-.5)*.75+(fine[y,x]-.5)*.2
            if v>.72: a.px(x,y,c('120a06'),.92)
            elif v>.55: a.px(x,y,c('2c170b'),.8)
            elif v>.38: a.px(x,y,c('5b3416'),.55)
            elif v>.2: a.px(x,y,c('7a4a20'),.3)
def athanor(a):
    """The furnace itself in the middle of the sheet, the way it stands in old books."""
    ink=Pen(a,INK,41)
    def inside(x,y):
        if 112<=y<=116: return abs(x-CX+.5)<30
        if 66<=y<112: return abs(x-CX+.5)<26
        if 54<=y<66: return ((x-CX+.5)/26)**2+((y-66)/12.5)**2<1
        return 47<=y<54 and abs(x-CX+.5)<6
    r=random.Random(4); shade={}
    for y in range(47,117):
        for x in range(CX-31,CX+31):
            if not inside(x,y): continue
            row=(y-47)//5; k=(x+4*(row%2))//9
            if (y-47)%5==4 or (x+4*(row%2))%9==8: a.px(x,y,c('6a4530'),.55); continue
            shade.setdefault((row,k),r.randint(0,2)); v=shade[(row,k)]+(1 if x<CX-10 else 0)-(1 if x>CX+15 else 0)
            a.px(x,y,BRICKS[int(np.clip(v,0,3))],.62)
    for y in range(46,118):
        for x in range(CX-32,CX+32):
            if not inside(x,y) and any(inside(x+i,y+j) for i,j in((1,0),(-1,0),(0,1),(0,-1))): ink.dot(x,y)
    ink.line(CX-26,66,CX+25,66,.8); ink.line(CX-30,112,CX+29,112,.8); ink.line(CX-7,47,CX+6,47)
    for i in range(CX-28,CX+28): ink.dot(i,117,.9)
    # the light behind the medallion and its sockets
    for y in range(MY-19,MY+19):
        for x in range(CX-19,CX+19):
            d=math.hypot(x+.5-CX,y+.5-MY)
            if d<=18.4: a.px(x,y,c('2b1a10') if d>17.2 else c('4a3018') if d>16.4 else c('38240f') if d>12 else c('2b1a10'))
    for x,y in sockets(): a.rect(CX+x-1,MY+y-1,2,2,c('120a06'))
    medallion(a,CX,MY,10.4)
    # the mouth
    for y in range(101,113):
        for x in range(CX-8,CX+8):
            d=math.hypot(x+.5-CX,(y+.5-108)) if y<108 else abs(x+.5-CX)
            if d<=8: a.px(x,y,INK if d>7 or y==112 else c('0c0805') if d<5.6 else BRICKS[0])
def furnace():
    a=menus.table(W)
    for k in range(3): a.rect(14,137+k,208,1,c('000000'),.45-.12*k)
    parchment(a,8,5,216,133,53,None,True); scorch(a,8,5,216,133)
    for x,y in((13,8),(214,8),(13,129),(214,129)): nail(a,x,y)
    menus.initial_box(a,22,11); faint=Pen(a,FADED,24,.75)
    for i,e in enumerate(ELEMENTS): faint.rows(171+i*10,17,e,.85)
    athanor(a); arrow(a,67,80,21,61); arrow(a,145,80,21,63)
    tray(a,24,49,2,3); tray(a,172,49,2,3); menus.tube(a,20,124,192)
    menus.inventory(a,34); menus.stand(a,9,172,candle(46),WAX,13); menus.stand(a,208,216,INGOTS,INGOT,17)
    menus.light(a,FLAMES4,lambda X,Y:Y>139,lambda X,Y:5<=Y<=134)
    return a
FLAMES4=[(12,164)]
# ---- the stall: three shelves under a striped awning ----
GOODS=(36,40,48,31)                    # the first hollow and the steps, as in StallMenu
TAG=(44,11)                            # a price tag; it hangs from the shelf below the goods
BOARD=(74,23)
RED=[c('5a1110'),c('7a1a17'),c('9a2a22'),c('b8463a')]; CREAM=[c('a08a58'),c('c4b07c'),c('dccb9a'),c('efe3bd')]
def tag_at(slot): return GOODS[0]+slot%4*GOODS[2]-14,GOODS[1]+slot//4*GOODS[3]+17
def post(a,x,y0,y1):
    for y in range(y0,y1):
        for i,col in enumerate(('0c0704','4a2f1a','5e3e22','4a2f1a','382312','281809','0c0704')): a.px(x+i,y,lum(c(col),.9 if (y*5+i*3)%13==0 else 1))
    for y in (y0+34,y1-14):
        for j,k in enumerate((0,3,2,1,0)):
            for i in range(-1,8): a.px(x+i,y+j,BRONZE[0] if i in(-1,7) or k==0 else BRONZE[min(4,k+(i<2))])
def price_tag(a,x,y,seed=1,field=False):
    """A strip of parchment on a thread. field: the dark one in which the owner writes a price."""
    w,h=TAG
    if field:
        for j in range(h):
            for i in range(w):
                e=min(i,w-1-i,j,h-1-j); a.px(x+i,y+j,BRONZE[3] if e==0 else c('17100b') if j==1 else c('241a12'))
        return
    r=random.Random(seed)
    for i in range(1,w): a.px(x+i,y+h,c('000000'),.4)
    for j in range(h):
        for i in range(w):
            if (i,j) in((0,0),(w-1,0),(0,h-1),(w-1,h-1)): continue
            e=min(i,w-1-i,j,h-1-j); k=3+(j<4)+(r.random()<.25)-(j>8); a.px(x+i,y+j,PARCH[0] if e==0 else PARCH[min(5,k)])
    for i in(3,w-4): a.px(x+i,y+1,c('1a0f08')); a.px(x+i,y,ROPE); a.px(x+i,y-1,ROPE); a.px(x+i,y-2,ROPE)
ROPE=c('8c6f42')
def awning(a):
    """Stripes that hang over the front, with scallops and a golden hem."""
    n=noise(W,40,3,4,17)
    for y in range(3,35):
        for x in range(5,W-5):
            u=(x-5)//17; pal=RED if u%2==0 else CREAM; m=(x-5)%17
            low=26+max(0,round(8*math.sqrt(max(0,1-((m-8)/8.6)**2)))) if y>=24 else 99
            if y>low: continue
            v=3-(y-3)/11+(n[y,x]-.5)*1.2 if y<24 else 2.2-(abs(m-8)/8)*1.6
            if m in(0,16): v-=.7
            if y in(23,24): v=0
            col=pal[int(np.clip(round(v),0,3))]
            if y>=low-1: col=BRONZE[3] if (x+y)%3 else BRONZE[4]
            if y==low: col=BRONZE[1]
            a.px(x,y,col)
    for x in range(5,W-5): a.px(x,3,lum(RED[0] if (x-5)//17%2==0 else CREAM[0],.6))
def board(name=True):
    """A wooden board for the name of whoever owns the stall."""
    w,h=BOARD; a=Art(w,h); wood(a,0,0,w,h,12,8,1.5)
    for i in range(w):
        for j in range(h):
            e=min(i,w-1-i,j,h-1-j)
            if e<3: a.px(i,j,(c('0c0704'),BRONZE[3] if j<h//2 else BRONZE[1],c('0c0704'))[e])
    for x,y in((0,0),(w-1,0),(0,h-1),(w-1,h-1)): a.clear(x,y)
    return a
def stall():
    a=menus.table(W,SH)
    # the back wall in the shade
    for y in range(14,146):
        for x in range(12,W-12): a.px(x,y,c('0a0604'),.45)
    x0,y0,dx,dy=GOODS
    for row in range(3):
        y=y0+row*dy
        for x in range(15,W-15):                       # a shelf
            for j,col in enumerate(('0c0704','6b4726','4a2f1a','0c0704')): a.px(x,y+17+j,c(col))
            a.px(x,y+21,c('000000'),.45); a.px(x,y+22,c('000000'),.25)
        for k in range(4):
            well(a,x0-1+k*dx,y-1); x=x0-1+k*dx
            for i in range(-1,19): a.px(x+i,y-2,BRONZE[1])
            for j in range(-1,18): a.px(x-1,y-1+j,BRONZE[1]); a.px(x+18,y-1+j,BRONZE[0])
    post(a,8,22,146); post(a,W-15,22,146)
    for slot in range(12): price_tag(a,*tag_at(slot),slot)
    for y in range(35,40):
        for x in range(12,W-12): a.px(x,y,c('000000'),.5-.1*(y-35))
    awning(a)
    # the scales on a clasp; in somebody else's stall a board with a name covers it
    X,Y=pouch.CLASP; medallion(a,X,Y,10.4,BRONZE,(c('0d0907'),c('17100b'),c('21180f')))
    for j,row in enumerate(SCALES):
        for i,ch in enumerate(row):
            if ch=='#': a.px(X-6+i,Y-5+j,BRONZE[4 if j<4 else 3])
    x,y,w,h=pouch.TAG
    for i in range(w):
        for k in range(2): a.px(x+i+1,y+h+k,c('000000'),.45-.2*k)
    parchment(a,x,y,w,h,38)
    for i in range(w): a.px(x+i,y,PARCH[0]); a.px(x+i,y+h-1,lum(PARCH[0],.7))
    for j in range(h): a.px(x,y+j,PARCH[0]); a.px(x+w-1,y+j,lum(PARCH[0],.7))
    for i,j in((0,0),(w-1,0),(0,h-1),(w-1,h-1)): a.px(x+i,y+j,RED[1])
    menus.initial_box(a,17,5); strip(a,59,132,114,13)
    menus.inventory(a,34,6); menus.stand(a,9,178,candle(46),WAX,13); menus.stand(a,206,213,pouch.COINS,pouch.GOLDEN,15)
    menus.light(a,pouch.FLAMES3,lambda X,Y:Y>146,lambda X,Y:False)
    return a
def green_flames():
    import more
    pal={'y':c('f4ffc8'),'Y':c('c8f25e'),'o':c('6cc128'),'r':c('2f6e16')}; out=[]
    for f in FLAMES: a=Art(7,9); a.paste(0,0,f,pal); out.append(a)
    return out
if __name__=='__main__':
    from folders import save_preview
    im=Image.new('RGBA',(W*2+4,SH),(40,40,46,255)); im.paste(furnace().image(),(0,0)); im.paste(stall().image(),(W+4,0)); im.alpha_composite(board().image(),(W+4+148,3))
    save_preview(im.resize((im.width*3,im.height*3),0),'shop')
