"""Tools for painting the medieval menus: wood, leather, parchment, ink, medallions and small ornaments."""
import numpy as np, math, random
from PIL import Image
def c(s): return np.array([int(s[i:i+2],16) for i in (0,2,4)],float)
def lum(col,k): return np.clip(col*k,0,255)
class Art:
    def __init__(s,w,h): s.w,s.h=w,h; s.rgb=np.zeros((h,w,3)); s.a=np.zeros((h,w))
    def image(s): return Image.fromarray(np.dstack([np.clip(s.rgb,0,255),s.a*255]).round().astype('uint8'),'RGBA')
    def px(s,x,y,col,t=1.0):
        x,y=int(x),int(y)
        if 0<=x<s.w and 0<=y<s.h: s.rgb[y,x]=s.rgb[y,x]*(1-t)+col*t; s.a[y,x]=max(s.a[y,x],1 if t>0 else 0)
    def rect(s,x,y,w,h,col,t=1.0):
        for j in range(y,y+h):
            for i in range(x,x+w): s.px(i,j,col,t)
    def clear(s,x,y): s.a[y,x]=0; s.rgb[y,x]=0
    def paste(s,x,y,rows,pal,flip=False):
        for j,row in enumerate(rows):
            for i,ch in enumerate(row[::-1] if flip else row):
                if ch in pal: s.px(x+i,y+j,pal[ch])
def noise(w,h,sx,sy,seed):
    """Smooth random field between 0 and 1, with cells of sx by sy pixels."""
    r=np.random.default_rng(seed); gw,gh=int(w/sx)+3,int(h/sy)+3; g=r.random((gh,gw))
    x=np.arange(w)/sx; y=np.arange(h)/sy; xi,yi=x.astype(int),y.astype(int); fx,fy=x-xi,y-yi
    fx,fy=fx*fx*(3-2*fx),fy*fy*(3-2*fy)
    a=g[np.ix_(yi,xi)]*(1-fx)+g[np.ix_(yi,xi+1)]*fx; b=g[np.ix_(yi+1,xi)]*(1-fx)+g[np.ix_(yi+1,xi+1)]*fx
    return a*(1-fy[:,None])+b*fy[:,None]
WOOD=[c('1d130c'),c('241810'),c('2b1d13'),c('332317'),c('3c2a1b')]
def wood(a,x,y,w,h,seed,plank=19,shade=1.0):
    n=noise(w,h,26,1.3,seed)*.6+noise(w,h,9,1.0,seed+1)*.4; off=noise(1,h//plank+2,1,1,seed+2)
    for j in range(h):
        p=j//plank; r=random.Random(seed*31+p); joint=r.randrange(20,max(21,w-20)); tone=(r.random()-.5)*.18
        for i in range(w):
            v=n[j,i]+tone; col=WOOD[int(np.clip((v-.22)*9,0,4))]
            if j%plank==0: col=c('0e0805')
            elif j%plank==1: col=lum(col,1.25)
            if i==joint and j%plank: col=c('120b06')
            a.px(x+i,y+j,lum(col,shade))
PARCH=[c('8c6f42'),c('a5864f'),c('b8985d'),c('c4a669'),c('cfb378'),c('d8be86')]
def parchment(a,x,y,w,h,seed,spine=None,torn=False):
    """Old vellum: blotchy, browned at the edges and darker towards the spine of the book."""
    big=noise(w,h,30,26,seed); mid=noise(w,h,9,8,seed+1); fine=noise(w,h,2.2,1.6,seed+2); edge=noise(w,h,7,7,seed+3)
    for j in range(h):
        for i in range(w):
            d=min(i,w-1-i,j,h-1-j)
            if spine=='right': d=min(i,j,h-1-j)
            if spine=='left': d=min(w-1-i,j,h-1-j)
            v=3.4+(big[j,i]-.5)*2.2+(mid[j,i]-.5)*1.3+(fine[j,i]-.5)*.9
            if torn and min(j,h-1-j)<edge[j if j<h/2 else 0,i]*3.4-.6: continue
            burn=d-edge[j,i]*7
            if burn<-1: v-=2.6
            elif burn<1.5: v-=1.6
            elif burn<5: v-=.8
            if spine:
                k=(w-1-i) if spine=='right' else i
                if k<14: v-=(14-k)*.16
            col=PARCH[int(np.clip(round(v),0,5))]
            a.px(x+i,y+j,col)
INK,FADED,BLOOD,DIM=c('21130b'),c('6d5230'),c('7c1712'),c('8a6b3f')
class Pen:
    """Draws thin lines that are a little uneven, as if written with a quill."""
    def __init__(s,a,col=INK,seed=1,strength=.9): s.a,s.col,s.r,s.k=a,col,random.Random(seed),strength
    def dot(s,x,y,t=None): s.a.px(x,y,s.col,(t or s.k)*(1 if s.r.random()<.82 else .62))
    def line(s,x0,y0,x1,y1,t=None):
        n=int(max(abs(x1-x0),abs(y1-y0)))+1; seen=set()
        for i in range(n):
            f=i/max(1,n-1); p=(round(x0+(x1-x0)*f),round(y0+(y1-y0)*f))
            if p not in seen: seen.add(p); s.dot(*p,t)
    def circle(s,cx,cy,r,t=None,skip=None):
        seen=set(); n=int(r*14)
        for i in range(n):
            an=i*2*math.pi/n
            if skip and skip(an): continue
            p=(math.floor(cx+r*math.cos(an)),math.floor(cy+r*math.sin(an)))
            if p not in seen: seen.add(p); s.dot(*p,t)
    def rows(s,x,y,rows,t=None):
        for j,row in enumerate(rows):
            for i,ch in enumerate(row):
                if ch!='.' and ch!=' ': s.dot(x+i,y+j,t)
BRONZE=[c('4a3316'),c('7a5726'),c('ab7f38'),c('d8ae5a'),c('f4dc98')]
IRON=[c('17181b'),c('2a2c31'),c('43464d'),c('62666f'),c('8b909a')]
# Light, because most things in the game are dark or brown: on this nearly all of them stand out.
HOLLOW=(c('ab9468'),c('d9c79c'),c('e6d8b2'))
def medallion(a,cx,cy,r,metal=BRONZE,fill=HOLLOW):
    """A round hollow with a metal rim, lit from the top left. cx,cy lies between pixels."""
    for y in range(math.floor(cy-r)-1,math.ceil(cy+r)+1):
        for x in range(math.floor(cx-r)-1,math.ceil(cx+r)+1):
            dx,dy=x+.5-cx,y+.5-cy; d=math.hypot(dx,dy)
            if d>r+.9: continue
            t=(dx+dy)/(1.414*max(d,.1))
            if d>r: a.px(x,y,c('0b0704'),.55 if t>0 else .28)
            elif d>r-1: a.px(x,y,metal[4] if t<-.75 else metal[3] if t<-.2 else metal[2] if t<.4 else metal[1])
            elif d>r-2: a.px(x,y,metal[0] if t<.2 else metal[1])
            else: a.px(x,y,fill[0] if t<-.2 and d>r-4 else fill[2] if t>.4 and d>r-4 else fill[1])
def well(a,x,y,w=18,h=18):
    """A square inventory hollow in the wood."""
    a.rect(x,y,w,h,c('31241a'))
    for i in range(w): a.px(x+i,y,c('080503')); a.px(x+i,y+h-1,c('5d4327'))
    for j in range(h): a.px(x,y+j,c('080503')); a.px(x+w-1,y+j,c('5d4327'))
    a.px(x+w-1,y,c('2e2014')); a.px(x,y+h-1,c('2e2014'))
    for i in range(1,w-1): a.px(x+i,y+1,c('21170f'))
def strip(a,x,y,w,h):
    """A dark leather strip for text."""
    n=noise(w,h,6,2,x+y)
    for j in range(h):
        for i in range(w): a.px(x+i,y+j,c('20130d') if n[j,i]<.55 else c('26180f'))
    for i in range(w): a.px(x+i,y,c('0c0704')); a.px(x+i,y+h-1,BRONZE[1])
    for j in range(h): a.px(x,y+j,c('0c0704')); a.px(x+w-1,y+j,BRONZE[1])
def corner(a,x,y,fx,fy,size=15,metal=BRONZE):
    """A forged book corner with a rivet; fx,fy tell which corner it is."""
    for j in range(size):
        for i in range(size-j):
            curve=(i+j)==size-1 or ((i+j)==size-2 and i%4==1)
            px,py=(x+i if fx else x-i),(y+j if fy else y-j)
            k=metal[2]
            if i==0 or j==0: k=metal[3] if (fx and i==0) or (fy and j==0) else metal[1]
            if curve: k=metal[0]
            elif (i+j)==size-3: k=metal[1]
            a.px(px,py,k)
    for dx,dy,k in((4,4,4),(5,4,2),(4,5,2),(5,5,0)):
        a.px(x+dx if fx else x-dx,y+dy if fy else y-dy,metal[k])
def glow(a,cx,cy,r,mask=None,k=.5):
    """Warm candlelight in a few steps."""
    for y in range(max(0,int(cy-r)),min(a.h,int(cy+r)+1)):
        for x in range(max(0,int(cx-r)),min(a.w,int(cx+r)+1)):
            d=math.hypot(x-cx,(y-cy)*1.05)/r
            if d<1 and a.a[y,x] and (mask is None or mask(x,y)):
                s=k*(1-math.floor(d*5)/5)
                a.rgb[y,x]=np.clip(a.rgb[y,x]*(1+s*1.3)+c('5a2a08')*s*.35,0,255)
Z={ # the twelve signs of the zodiac, 7 x 7
'aries':"##...##|#.#.#.#|..#.#..|...#...|...#...|...#...|...#...",
'taurus':"#.....#|.#...#.|..###..|.#...#.|.#...#.|.#...#.|..###..",
'gemini':"#######|..#.#..|..#.#..|..#.#..|..#.#..|..#.#..|#######",
'cancer':".#####.|##....#|##.....|.......|.....##|#....##|.#####.",
'leo':".##....|#..#...|#..#...|.###...|...#...|...#..#|....##.",
'virgo':"#.#.#..|##.#.#.|#..#.##|#..#.##|#..#.#.|#..###.|....#.#",
'libra':"..###..|.#...#.|.#...#.|..#.#..|###.###|.......|#######",
'scorpio':"#.#.#..|##.#.#.|#..#.#.|#..#.#.|#..#.#.|#..#.#.#|.....##",
'sagittarius':"...####|.....##|....#.#|#..#..#|.##....|.##....|#..#...",
'capricorn':"#..##..|##...#.|#.#..#.|#.#.##.|#.##..#|..#...#|.#.###.",
'aquarius':"..#..#.|.#.##.#|#......|.......|..#..#.|.#.##.#|#......",
'pisces':"#.....#|.#...#.|.#...#.|#######|.#...#.|.#...#.|#.....#"}
ZODIAC=[[r[:7].ljust(7,'.') for r in v.split('|')] for v in Z.values()]
