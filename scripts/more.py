"""Paints and models what version 0.6.0 adds: the magic candles, the furnace, the stall and the decoration."""
from blocks import *
import blocks
from props import SULFUR,SCALES,METALS,SKULL,BONE,JUPITER
from folders import text_file
NIGHT=[c('150f1e'),c('221930'),c('33254a'),c('4a3869'),c('6d5595')]
HONEY=[c('7d5216'),c('a9741f'),c('cf9a34'),c('e9bd55'),c('f9e08f')]
BRICK=[c('4a2018'),c('682e21'),c('86402e'),c('a2563f'),c('bd7355')]
LINEN=[c('8f7b52'),c('b39c6c'),c('d0bb8a'),c('e4d3a6'),c('f3e7c4')]
WHEAT={'a':c('5f7a24'),'b':c('86a032'),'g':c('b98a2c'),'G':c('dcb34a'),'Y':c('f6dc84'),'d':c('8a621c')}
VIOLET={'y':c('fbf4ff'),'Y':c('cdb0ff'),'o':c('8f62f2'),'r':c('4b2cae')}
GREEN={'y':c('fbffe0'),'Y':c('d2fb74'),'o':c('83cf34'),'r':c('3f7f1b')}
def brickwork(a,seed,bw=4,bh=2,shift=3):
    """Red bricks, with mortar that is softer than between the dark stones."""
    keep=blocks.MORTAR; blocks.MORTAR=c('3a241e'); bricks(a,seed,bw,bh,shift,BRICK); blocks.MORTAR=keep
def flames(pal):
    out=[]
    for f in range(8):
        a=Art(16,16); a.paste(0,0,FLAMES[(0,1,2,1,3,0,2,3)[f]],pal); a.paste(8,0,FLAMES[(2,3,0,2,1,3,0,1)[f]],pal); out.append(a)
    return out
def green_fire():
    """The coals of the Condenser, in the green of Quint."""
    look={'fff0b0':'f4ffc8','ffc93c':'c4f766','f0841a':'7cc62e','a8300c':'3a7a18','2a0f06':'0d1a08','d8480f':'5fae22'}
    swap={tuple(c(a)):c(b) for a,b in look.items()}; out=blocks.fire()
    for a in out:
        for y in range(6):
            for x in range(6): a.rgb[y,x]=swap.get(tuple(a.rgb[y,x]),a.rgb[y,x])
    return out
def waxen(a,pal,seed,low=3,high=7):
    """Wax that ran down the sides in thick drops."""
    r=random.Random(seed); lengths=[r.randint(low,high) if r.random()<.62 else 1 for _ in range(a.w)]
    for x in range(a.w):
        for y in range(a.h):
            k=3 if x==0 else 1 if x==a.w-1 else 2
            if y<lengths[x]: k+=1
            elif y==lengths[x] and lengths[x]>1: k-=1
            if y==a.h-1: k-=1
            a.px(x,y,pal[int(np.clip(k,0,4))])
    for x in range(a.w): a.px(x,0,pal[4])
def pool(a,pal,wick='1a0f08'):
    n=a.w
    for y in range(n):
        for x in range(n):
            d=math.hypot(x+.5-n/2,y+.5-n/2)/(n/2); e=min(x,y,n-1-x,n-1-y)
            a.px(x,y,pal[4] if e==0 and x+y<n else pal[2] if e==0 else pal[3] if d>.62 else lum(pal[4],1.05))
    for x in range(n//2-1,n//2+1):
        for y in range(n//2-1,n//2+1): a.px(x,y,c(wick))
# ---- the two magic candles ----
def dish(s,m,pal,wax):
    def plate(a):
        for y in range(10):
            for x in range(10):
                d=math.hypot(x+.5-5,y+.5-5); a.px(x,y,pal[1] if d>4.6 else pal[2] if (x+y)%5 else pal[3])
        for y in range(1,9):
            for x in range(1,9):
                if math.hypot(x+.5-5,y+.5-5)<3.9+.5*math.sin(x*2.1+y): a.px(x,y,wax[2] if (x*3+y)%4 else wax[1])
    def rim(a):
        for x in range(a.w): a.px(x,0,pal[4 if x%3==0 else 3]); a.px(x,1,pal[1])
    def ring(a):
        for x in range(a.w):
            for y in range(a.h): a.px(x,y,pal[4] if (x+y)%6==0 else pal[3])
    s.add('plate',10,10,plate); s.add('rim',10,2,rim); s.add('ring',10,1,ring); s.add('under',10,10,lambda a:mottle(a,pal,5))
    m.box([3,0,3],[13,1,13],side=('rim',0,1),up='plate',down='under')
    m.box([3,1,3],[13,2,4],side='rim',up='ring',down=None); m.box([3,1,12],[13,2,13],side='rim',up='ring',down=None)
    m.box([3,1,4],[4,2,12],west='rim',east='rim',up=('ring',0,0,8,1)); m.box([12,1,4],[13,2,12],west='rim',east='rim',up=('ring',0,0,8,1))
def burning(m,lit,y,pal):
    m.box([7.5,y,7.5],[8.5,y+1,8.5],side='wick',up='wick')
    if lit:
        for angle in(45,-45): m.box([5.9,y+.4,8],[10.1,y+5.8,8],{'origin':[8,y,8],'axis':'y','angle':angle},True,False,north=('#flame',0,0,7,9),south=('#flame',0,0,7,9))
def ward(lit):
    s=Sheet(); m=Model(s); G=BRONZE; dish(s,m,IRON,NIGHT)
    def side(a):
        waxen(a,NIGHT,4); a.rect(0,3,6,1,G[1]); a.rect(0,7,6,1,G[1])
        for j,row in enumerate((".####.","#.pp.#",".####.")):
            for i,ch in enumerate(row): a.px(i,4+j,{'#':G[4 if j==0 else 3],'p':c('d9b8ff'),'.':NIGHT[0]}[ch])
    s.add('side',6,9,side); s.add('top',6,6,lambda a:pool(a,NIGHT)); s.add('drop',1,4,lambda a:[a.px(0,y,NIGHT[(4,3,3,2)[y]]) for y in range(4)]); s.add('wick',1,1,lambda a:a.px(0,0,c('0c0808')))
    m.box([5,2,5],[11,11,11],side='side'); m.box([5,11,5],[11,11,11],None,lit,up='top')
    for a,b in(([4.5,7,6],[5,11,7]),([11,8,9],[11.5,11,10]),([9,7.5,11],[10,11,11.5]),([6,8,4.5],[7,11,5])): m.box(a,b,side=('drop',0,0,1,3),up=('drop',0,0,1,1))
    burning(m,lit,11,VIOLET); return s,m
EAR="""
..Y...Y...
.GYg.GYg.Y
.gGg.gGgGY
.GYgGgYggG
.gGgYggGgg
..g.gG.g..
..b.g..b..
.b..b..b..
..b.a.b...
...bab....""".strip('\n').split('\n')
def harvest(lit):
    s=Sheet(); m=Model(s); dish(s,m,BRONZE,HONEY)
    def side(a):
        waxen(a,HONEY,9)
        for x in range(6): a.px(x,6,c('5f7a24') if x%2 else c('86a032')); a.px(x,7,c('4a6119'))
    def ears(a): a.paste(0,0,EAR,WHEAT)
    s.add('side',6,9,side); s.add('top',6,6,lambda a:pool(a,HONEY)); s.add('drop',1,4,lambda a:[a.px(0,y,HONEY[(4,3,3,2)[y]]) for y in range(4)]); s.add('wick',1,1,lambda a:a.px(0,0,c('0c0808'))); s.add('ears',10,10,ears)
    m.box([5,2,5],[11,11,11],side='side'); m.box([5,11,5],[11,11,11],None,lit,up='top')
    for a,b in(([4.5,8,8],[5,11,9]),([11,7.5,6],[11.5,11,7]),([7,8,11],[8,11,11.5])): m.box(a,b,side=('drop',0,0,1,3),up=('drop',0,0,1,1))
    for z in(4.3,11.7): m.box([3,2,z],[13,12,z],shade=False,north='ears',south='ears')
    for x in(4.3,11.7): m.box([x,2,3],[x,12,13],shade=False,west='ears',east='ears')
    burning(m,lit,11,GREEN); return s,m
# ---- the Alchemist's Furnace: a brick tower with a chimney and a green fire ----
def furnace(lit):
    s=Sheet(); G=BRONZE
    def wall(a,seed=6): brickwork(a,seed)
    def mouth(a):
        wall(a)
        arch=[(3,6),(3,5),(3,4),(3,3),(4,2),(5,1),(6,1),(7,1),(8,1),(9,2),(10,3),(10,4),(10,5),(10,6)]
        for i,(x,y) in enumerate(arch): a.px(x,y,PALE[4 if i%2 else 3])
        for y in range(2,7):
            for x in range(4,10):
                if (x,y) not in arch: a.px(x,y,c('0a0c07') if y<5 else c('141a0c'))
        for x in(5,8):
            for y in range(2,7): a.px(x,y,c('2a2a2e') if y>2 else c('43464d'))
        for x in range(3,11): a.px(x,7,PALE[2 if x%2 else 3])
    def signed(a):
        wall(a,8)
        for x in range(3,12):
            for y in range(8): a.px(x,y,c('17110b') if 3<x<11 else G[2 if x==3 else 1])
        rows(a,4,0,SULFUR,[G[2],G[3],G[3],G[4]],c('080503'))
    def slab(a):
        mottle(a,PALE,14); bevel(a,1.2,.62)
        for x in range(16): a.px(x,0,G[3 if x%4 else 4])
    def flags(a):
        mottle(a,PALE,27)
        for i in range(16): a.px(i,0,PALE[4]); a.px(0,i,PALE[3]); a.px(i,15,PALE[0]); a.px(15,i,PALE[0])
        for y in range(16):
            for x in range(16):
                e=max(abs(x+.5-8),abs(y+.5-8))
                if 5<=e<6.4: a.rgb[y,x]=lum(a.rgb[y,x],.62)
    def step(a): mottle(a,PALE,4); bevel(a,1.15,.75)
    def soot(a):
        for y in range(a.h):
            for x in range(a.w):
                e=min(x,y,a.w-1-x,a.h-1-y); a.px(x,y,[c('0a0c07'),c('16200c'),c('2f5514'),c('4f8f20')][min(3,e)] if lit else [c('0c0b0c'),c('121113'),c('19181b'),c('1f1e22')][min(3,e)])
    s.add('mouth',14,8,mouth); s.add('sign',14,8,signed); s.add('wall',14,8,wall); s.add('slab',16,2,slab); s.add('plinth',16,2,lambda a:(mottle(a,STONE,2),bevel(a)))
    s.add('flags',16,16,flags); s.add('floor',16,16,lambda a:(mottle(a,PALE,22),[a.px(i,0,PALE[4]) for i in range(16)],[a.px(i,15,PALE[0]) for i in range(16)])); s.add('under',16,16,lambda a:mottle(a,STONE,40))
    s.add('step',10,1,step); s.add('lip',10,10,step); s.add('hole',5,5,soot); s.add('stack',8,3,lambda a:brickwork(a,31,3,1,2))
    m=Model(s)
    m.box([0,0,0],[16,2,16],side='plinth',up='floor',down='under')
    m.box([1,2,1],[15,10,15],side='sign',north='wall',south='mouth')
    if lit: m.box([5,3,15.03],[11,8,15.03],None,True,False,south=('#fire',0,1))
    m.box([0,10,0],[16,12,16],side='slab',up='flags',down='under')
    m.box([4,12,4],[12,15,12],side='stack')
    for a,b in(([3,15,3],[13,16,5.5]),([3,15,10.5],[13,16,13]),([3,15,5.5],[5.5,16,10.5]),([10.5,15,5.5],[13,16,10.5])): m.box(a,b,side='step',up=('lip',a[0]-3,a[2]-3),down='under')
    m.box([5.5,15.2,5.5],[10.5,15.2,10.5],None,lit,up='hole')
    return s,m
# ---- the Market Stall ----
def stall():
    s=Sheet(); G=BRONZE; gold=METAL['gold']
    def post(a):
        upright(a,12)
        for y in(2,a.h-3): a.rect(0,y,a.w,1,G[3]); a.rect(0,y+1,a.w,1,G[1])
    def weave(a,seed,pal=CLOTH):
        n=noise(a.w,a.h,2.5,2.5,seed)
        for y in range(a.h):
            for x in range(a.w): a.px(x,y,pal[2 if n[y,x]<.55 else 3] if (x+y)%2 else pal[2 if n[y,x]>.35 else 1])
    def front(a):
        planks(a,24,3)
        for y in range(a.h):
            for x in(0,a.w-1): a.px(x,y,PLANK[0])
        cloth=Art(9,9); weave(cloth,7)
        for y in range(8):
            for x in range(9): a.px(x+3,y,cloth.rgb[y,x])
        for y in range(8): a.px(3,y,G[3]); a.px(11,y,G[2])
        for x in range(9): a.px(x+3,7,G[3 if x%2 else 2]); a.px(x+3,8,G[2 if x%2 else 1]) if x%2 else None
        for y in range(7):                              # a gold coin
            for x in range(7):
                d=math.hypot(x-3,y-3)
                if d<3.3: a.px(x+4,y,gold[0] if d<.5 else gold[4] if d>2.4 and x+y<6 else gold[1] if d>2.4 else gold[3 if x+y<8 else 2])
    def panel(a):
        planks(a,28,3)
        for x in range(a.w): a.px(x,0,PLANK[0])
        for y in range(a.h):
            for x in(0,a.w-1): a.px(x,y,PLANK[0])
    def top(a): planks(a,3); corners_(a,G,4); [a.px(x,y,G[4]) for x,y in((1,1),(14,1),(1,14),(14,14))]
    def edge(a):
        planks(a,5,9); bevel(a)
        for x in(0,1,2,13,14,15): a.px(x,0,G[3]); a.px(x,1,G[1])
    def runner(a):
        weave(a,3,LINEN)
        for x in range(a.w):
            for y in(0,a.h-1): a.px(x,y,CLOTH[3])
        for y in range(a.h):
            for x in(0,a.w-1): a.px(x,y,CLOTH[3] if y%2 else CLOTH[2])
    def stripes(a,shade=1,seed=5):
        n=noise(a.w,a.h,3,4,seed)
        for y in range(a.h):
            for x in range(a.w):
                pal=CLOTH if x//4%2==0 else LINEN; k=3 if n[y,x]>.42 else 2
                if x%4==3: k-=1
                a.px(x,y,lum(pal[k],shade))
    def valance(a):
        stripes(a,.93,8)
        for x in range(16):
            i=x%4
            a.px(x,0,G[3 if x%2 else 2])
            if i in(0,3): a.clear(x,3)
            a.px(x,2 if i in(0,3) else 3,G[3 if i<2 else 2])
    s.add('post',2,16,post); s.add('front',14,9,front); s.add('panel',13,9,panel); s.add('back',14,9,panel); s.add('top',16,16,top); s.add('edge',16,2,edge); s.add('runner',11,12,runner)
    s.add('cover',16,18,stripes); s.add('inside',16,18,lambda a:stripes(a,.62)); s.add('valance',16,4,valance); s.add('beam',12,2,lambda a:(planks(a,9,2),bevel(a))); s.add('hem',16,1,lambda a:[a.px(x,0,G[3 if x%2 else 2]) for x in range(16)]); s.add('rod',14,1,lambda a:[a.px(x,0,IRON[3 if x%4 else 4]) for x in range(14)])
    s.add('wax',2,5,lambda a:waxen(a,WAXES,3)); s.add('wax_top',2,2,lambda a:[a.px(x,y,WAXES[4-x-y]) for x in(0,1) for y in(0,1)]); s.add('wood',16,16,lambda a:planks(a,21))
    low,up=Model(s),Model(s)
    for x in(0,14): low.box([x,0,0],[x+2,16,2],side='post',down=('wood',0,0),up=None); up.box([x,0,0],[x+2,13,2],side=('post',0,0,2,13),up=('post',0,2,2,2))
    low.box([1,0,2],[15,9,15],south='front',west='panel',east='panel',north='back',down='wood')
    low.box([0,9,1],[16,11,16],up=('top',0,1),side='edge',down='wood')
    low.box([1.5,11,3.5],[12.5,11.1,15.5],up='runner')
    low.box([13,11,3],[15,15,5],side='wax',up='wax_top'); low.flame(14,15,4,0)
    up.box([2,10,.4],[14,12,1.6],all='beam',west=None,east=None,down=('beam',0,0,12,1),up=('beam',0,0,12,1))
    slope={'origin':[8,13.6,0],'axis':'x','angle':22.5}
    up.box([0,13.2,-.2],[16,13.7,17.1],slope,up='cover',down='inside',west=('cover',0,0,17,1),east=('cover',12,0,17,1),north='hem',south='hem')
    up.box([0,3.6,15.75],[16,7.2,15.75],south='valance',north='valance')
    for x in(.6,14.6): up.box([x,6.4,2],[x+.8,7.2,15.5],all='rod')
    return s,low,up
# ---- decoration ----
def candles(lit):
    s=Sheet(); m=Model(s)
    def tray(a):
        for y in range(a.h):
            for x in range(a.w): e=min(x,y,a.w-1-x,a.h-1-y); a.px(x,y,IRON[3] if e==0 and x+y<12 else IRON[1] if e==0 else IRON[2] if (x*5+y*3)%7 else IRON[3])
        for X,Y,r in((3,4,2.9),(9,4,3.1),(6,5,2)):
            for y in range(a.h):
                for x in range(a.w):
                    if math.hypot(x+.5-X,y+.5-Y)<r: a.px(x,y,WAXES[2] if (x+y)%3 else WAXES[3])
    s.add('tray',12,8,tray); s.add('edge',12,1,lambda a:[a.px(x,0,IRON[3 if x%4 else 4]) for x in range(12)]); s.add('tall',4,11,lambda a:waxen(a,WAXES,3)); s.add('short',4,6,lambda a:waxen(a,WAXES,11)); s.add('top',4,4,lambda a:pool(a,WAXES)); s.add('drop',1,4,lambda a:[a.px(0,y,WAXES[(4,3,3,2)[y]]) for y in range(4)])
    m.box([2,0,4],[14,1,12],side='edge',up='tray',down='tray')
    m.box([3,1,6],[7,12,10],side='tall'); m.box([3,12,6],[7,12,10],None,lit,up='top'); m.box([9,1,6],[13,7,10],side='short'); m.box([9,7,6],[13,7,10],None,lit,up='top')
    for a,b in(([2.5,8,7],[3,12,8]),([5,7,10],[6,11.5,10.5]),([13,3,8],[13.5,7,9]),([10,4,10],[11,7,10.5])): m.box(a,b,side=('drop',0,0,1,4),up=('drop',0,0,1,1))
    if lit: m.flame(5,12.2,8,0); m.flame(11,7.2,8,1)
    return s,m
FACE="""
.33443.2
33444332
33343322
2kk32kk1
2kr32kr1
23k1k321
.2k2k2k."""
def skull(lit):
    s=Sheet(); m=Model(s); bone=BONES
    def face(a):
        for j,row in enumerate(("33444332","34444332","34343322","3kk33kk2","3kr32kr1","2332k321","1k2k2k2k")):
            for i,ch in enumerate(row): a.px(i,j,c('1a0f08') if ch=='k' else c('b0281c') if ch=='r' else bone[int(ch)])
    def side(a):
        mottle(a,[bone[2],bone[2],bone[3],bone[3],bone[4]],31)
        for x in range(8): a.px(x,0,bone[4]); a.px(x,6,bone[1])
        for x,y in((3,3),(4,4)): a.px(x,y,bone[1])
    def crown(a):
        mottle(a,[bone[2],bone[3],bone[3],bone[4],bone[4]],33)
        for y in range(8):
            for x in range(8):
                if math.hypot(x+.5-4,y+.5-4)<3.1+.5*math.sin(3*math.atan2(y-3.5,x-3.5)): a.px(x,y,WAXES[3] if (x+y)%3 else WAXES[2])
    def drop(a):
        for y in range(4): a.px(0,y,WAXES[(4,3,3,2)[y]])
    s.add('face',8,7,face); s.add('side',8,7,side); s.add('crown',8,8,crown); s.add('wax',4,5,lambda a:waxen(a,WAXES,6)); s.add('top',4,4,lambda a:pool(a,WAXES)); s.add('drop',1,4,drop)
    m.box([4,0,4],[12,7,12],south='face',west='side',east='side',north='side',up='crown',down='side')
    m.box([6,7,6],[10,12,10],side='wax'); m.box([6,12,6],[10,12,10],None,lit,up='top')
    for a,b in(([5,4,12],[6,7.3,12.4]),([10,5,12],[11,7.3,12.4]),([12,3.5,6],[12.4,7.3,7]),([3.6,4.5,9],[4,7.3,10]),([7,4,3.6],[8,7.3,4])): m.box(a,b,side=('drop',0,0,1,3),up=('drop',0,0,1,1))
    if lit: m.flame(8,12.2,8,0)
    return s,m
def candelabra(lit):
    s=Sheet(); m=Model(s); G=BRONZE
    def metal(a):
        for y in range(a.h):
            for x in range(a.w): a.px(x,y,G[3 if x==0 else 2 if x<a.w-1 else 1] if a.h>a.w else G[4 if y==0 and x%3==0 else 3 if y==0 else 1 if y==a.h-1 else 2])
    def square(a):
        for y in range(a.h):
            for x in range(a.w): e=min(x,y,a.w-1-x,a.h-1-y); a.px(x,y,G[(4 if x+y<a.w-1 else 1) if e==0 else 2 if e==1 else 3])
    s.add('foot',6,1,metal); s.add('step',4,1,metal); s.add('foot_top',6,6,square); s.add('stem',2,6,metal); s.add('arm',12,1,metal); s.add('cup',3,1,metal); s.add('cup_top',3,3,square); s.add('rise',1,2,metal)
    s.add('wax',2,5,lambda a:waxen(a,WAXES,3)); s.add('wax_top',2,2,lambda a:[a.px(x,y,WAXES[4-x-y]) for x in(0,1) for y in(0,1)]); s.add('gem',2,2,lambda a:[a.px(x,y,METAL['emerald'][(4,3,2,1)[x+2*y]]) for x in(0,1) for y in(0,1)])
    m.box([5,0,5],[11,1,11],side='foot',up='foot_top',down='foot_top'); m.box([6,1,6],[10,2,10],side='step',up=('foot_top',1,1))
    m.box([7,2,7],[9,8,9],side='stem'); m.box([6.5,4,6.5],[9.5,5,9.5],side='cup',up='cup_top',down='cup_top')
    m.box([2,7,7.5],[14,8,8.5],south='arm',north='arm',up='arm',down='arm',west=('cup',0,0,1,1),east=('cup',0,0,1,1))
    for x in(2.5,13.5):
        m.box([x-.5,8,7.5],[x+.5,8.6,8.5],side=('rise',0,0,1,1)); m.box([x-1.5,8.6,6.5],[x+1.5,9.6,9.5],side='cup',up='cup_top',down='cup_top'); m.box([x-1,9.6,7],[x+1,13.4,9],side='wax',up='wax_top')
        if lit: m.flame(x,13.4,8,1 if x<8 else 0)
    m.box([7.2,7.2,8.5],[8.8,8.6,8.9],south='gem',up='gem',side='gem')
    m.box([6.5,8.6,6.5],[9.5,9.6,9.5],side='cup',up='cup_top',down='cup_top'); m.box([7,9.6,7],[9,15,9],side=('wax',0,0,2,5),up='wax_top'); m.box([7.5,8,7.5],[8.5,8.6,8.5],side=('rise',0,0,1,1))
    if lit: m.flame(8,15,8,0)
    return s,m
def bottle():
    s=Sheet(); m=Model(s)
    def glass(a):
        for y in range(a.h):
            for x in range(a.w):
                if x in(0,a.w-1) or (y==a.h-1 and x%3) or (y==0 and a.w>3): a.px(x,y,c('b9d8d0') if x==0 or y==0 else c('6f938f'))
        if a.w>4 and a.h>4: a.px(1,1,c('ffffff')); a.px(1,2,c('d5ece4'))
    def label(a):
        for y in range(a.h):
            for x in range(a.w): a.px(x,y,c('e8d8a8') if (x*3+y)%4 else PARCH[5])
        for x in range(3): a.px(x,1,FADED)
        a.px(0,2,FADED); a.px(3,2,c('a3281f'))
    def lid(a):
        for y in range(a.h):
            for x in range(a.w):
                if x in(0,a.w-1) or y in(0,a.h-1): a.px(x,y,c('d5ece4') if x==0 or y==0 else c('86a8a4'))
    s.add('glass',6,6,glass); s.add('lid',6,6,lid); s.add('neck',2,4,glass); s.add('label',4,3,label); s.add('lip',3,1,lambda a:[a.px(x,0,c('d5ece4') if x==0 else c('8fb4ae')) for x in range(3)]); s.add('lip_top',3,3,lambda a:[a.px(x,y,c('1c3010') if x==1 and y==1 else c('b9d8d0')) for x in range(3) for y in range(3)])
    m.box([5,0,5],[11,6,11],side='glass',up='lid',down='lid'); m.box([5.3,.2,5.3],[10.7,4.4,10.7],None,True,side=('#quint',0,0,6,5),up=('#quint',1,1))
    m.box([6,6,6],[10,7,10],side=('glass',0,5,4,1),up=('lid',0,0,4,4)); m.box([7,7,7],[9,10.4,9],side='neck'); m.box([6.5,10.4,6.5],[9.5,11,9.5],side='lip',up='lip_top',down='lip_top')
    m.box([6,1.2,11.05],[10,4.2,11.05],south='label')
    return s,m
def gilded(half=False):
    """Dark boards with gold corners. For a slab each half has corners of its own."""
    a=Art(16,16); G=BRONZE; planks(a,3)
    if half:
        for y0 in(0,8):
            p=Art(16,8); p.rgb[:]=a.rgb[y0:y0+8]; p.a[:]=1; corners_(p,G,3)
            for x,y in((1,1),(14,1),(1,6),(14,6)): p.px(x,y,G[4])
            a.rgb[y0:y0+8]=p.rgb
    else:
        corners_(a,G,4)
        for x,y in((1,1),(14,1),(1,14),(14,14)): a.px(x,y,G[4])
    return a
def seamless(seed,cells):
    """Noise that goes on without a seam from one block to the next."""
    r=np.random.default_rng(seed).random((cells,cells)); out=np.zeros((16,16)); f=lambda t:t*t*(3-2*t)
    for y in range(16):
        for x in range(16):
            i,j=x*cells//16,y*cells//16; u,v=f(x*cells/16-i),f(y*cells/16-j); at=lambda k,l:r[(j+l)%cells,(i+k)%cells]
            out[y,x]=(at(0,0)*(1-u)+at(1,0)*u)*(1-v)+(at(0,1)*(1-u)+at(1,1)*u)*v
    return out
def vellum(kind):
    a=Art(16,16); big,fine=seamless(3,3),seamless(9,8)
    for y in range(16):
        for x in range(16): a.px(x,y,PARCH[int(np.clip(round(3.6+(big[y,x]-.5)*2.6+(fine[y,x]-.5)*1.5),1,5))])
    ink,red,faint=Pen(a,INK,3,.8),Pen(a,BLOOD,5,.8),Pen(a,FADED,7,.7)
    if kind=='text':
        for k,(y,w) in enumerate(((2,13),(5,14),(8,12),(11,14),(14,7))):
            x=1
            while x<w:
                n=2+(x*7+k*5)%4
                for i in range(n):
                    if x+i<w: (red if k==0 and x==1 else ink).dot(x+i,y,.75); 
                    if x+i<w and (x*3+i*5+k)%4==0: ink.dot(x+i,y-1,.6)
                x+=n+1
    if kind=='sun':
        ink.circle(8,8,4.4); red.circle(8,8,2.2,.8)
        for i in range(8): x,y=math.cos(i*math.pi/4),math.sin(i*math.pi/4); red.line(8+x*5.6-.5,8+y*5.6-.5,8+x*7-.5,8+y*7-.5,.8)
        ink.dot(7,7); ink.dot(8,8,.9); ink.dot(7,8); ink.dot(8,7)
    if kind=='stars':
        pts=[(2,11),(5,7),(9,8),(12,3)]
        for p,q in zip(pts,pts[1:]): faint.line(*p,*q,.5)
        for k,(x,y) in enumerate(pts):
            pen=red if k==2 else ink; pen.dot(x,y,1)
            for dx,dy in((1,0),(-1,0),(0,1),(0,-1)): pen.dot(x+dx,y+dy,.62)
        ink.rows(10,11,('.##','#..','#..','.##'),.85); ink.dot(4,2,.7); ink.dot(7,13,.7)
    if kind=='sign':
        ink.circle(8,8,6.6,.8); faint.circle(8,8,5.4,.5); ink.rows(5,5,JUPITER,.95)
    return a
DAMASK="""
.......dd.......
......dLLd......
.....dL..Ld.....
....dL....Ld....
...dL..g...Ld...
..dL..gGg...Ld..
.dL...gGg....Ld.
dL..g..g..g...Ld
L..gGg.g.gGg...L
dL..ggGGGgg...Ld
.dL....g.....Ld.
..dL..gGg...Ld..
...dL..g...Ld...
....dL....Ld....
.....dL..Ld.....
......dLLd......"""
def damask():
    a=Art(16,16); n=seamless(6,5); G=BRONZE
    for y in range(16):
        for x in range(16): a.px(x,y,CLOTH[2 if n[y,x]<.6 else 3] if (x+y)%2 else CLOTH[2 if n[y,x]>.3 else 1])
    for y,row in enumerate(DAMASK.strip('\n').split('\n')):
        for x,ch in enumerate(row):
            if ch!='.': a.px(x,y,{'d':CLOTH[0],'L':CLOTH[4],'g':G[2],'G':G[3]}[ch])
    return a
def circle():
    """A star with seven points and the signs of the seven metals, in chalk and blood."""
    n=48; a=Art(n,n); r=random.Random(4); m=n/2
    def dot(x,y,col): a.px(x,y,lum(col,.86+.2*r.random()))
    chalk,blood=c('e6dcc0'),c('a92c20')
    def ring(rad,col,skip=0):
        seen=set()
        for i in range(int(rad*16)):
            an=i*2*math.pi/int(rad*16); p=(math.floor(m+rad*math.cos(an)),math.floor(m+rad*math.sin(an)))
            if p not in seen:
                seen.add(p)
                if not skip or r.random()>skip: dot(*p,col)
    def line(p,q,col):
        k=int(max(abs(q[0]-p[0]),abs(q[1]-p[1])))+1
        for i in range(k): f=i/max(1,k-1); dot(round(p[0]+(q[0]-p[0])*f),round(p[1]+(q[1]-p[1])*f),col)
    at=lambda rad,deg:(m+rad*math.sin(math.radians(deg))-.5,m-rad*math.cos(math.radians(deg))-.5)
    pts=[at(14.2,i*360/7) for i in range(7)]
    for i in range(7): line(pts[i],pts[(i+3)%7],blood)
    ring(23.4,chalk); ring(22.2,chalk,.55); ring(14.6,chalk)
    for i,sign in enumerate(METALS):
        x,y=at(18.6,(i+.5)*360/7); x,y=round(x-3),round(y-3)
        for j,row in enumerate(sign):
            for k,ch in enumerate(row):
                if ch=='#': dot(x+k,y+j,chalk)
    for i in range(7): line(at(15.4,i*360/7),at(22,i*360/7),chalk)
    return a
# ---- items ----
def circle_icon():
    a=Art(16,16); chalk,blood=c('e6dcc0'),c('b5352a'); m=8
    pts=[(m+4.6*math.sin(math.radians(i*72))-.5,m-4.6*math.cos(math.radians(i*72))-.5) for i in range(5)]
    for i in range(5):
        p,q=pts[i],pts[(i+2)%5]; k=12
        for t in range(k): f=t/(k-1); a.px(round(p[0]+(q[0]-p[0])*f),round(p[1]+(q[1]-p[1])*f),blood)
    for rad,col in((7.4,chalk),(5.6,lum(chalk,.8))):
        for i in range(200): an=i*math.pi/100; a.px(math.floor(m+rad*math.cos(an)),math.floor(m+rad*math.sin(an)),col)
    return a
SHOE="""
.......SS.......
......S..S......
.....S....S.....
.ooooS....Soooo.
oHHMoS....SoMDDo
oHMMo......oMMDo
.oHkMo....oMkDo.
.oHMMo.ee.oMMDo.
.oHkMoeLGeoMkDo.
.oHMMoeGgeoMMDo.
.oHMkMoeeoMkMDo.
..oHMMMooMMMDo..
..oHMMkMMkMMDo..
...oHMMMMMMDo...
....ooMDDDoo....
......oooo......"""
def charm():
    """A lucky horseshoe on a string, with a drop of Quint in the middle."""
    a=Art(16,16); m=METAL['iron']; look={'o':c('15161a'),'H':m[4],'M':m[2],'D':m[1],'k':m[0],'S':c('c9a86a'),'s':c('8c6f42'),'e':BRONZE[1],'L':c('f7ffd8'),'G':c('a9e64c'),'g':c('4f9a1f')}
    for y,row in enumerate(SHOE.strip('\n').split('\n')):
        for x,ch in enumerate(row):
            if ch!='.': a.px(x,y,look[ch])
    return a
def coin(metal,sign):
    a=Art(16,16); m=METAL[metal]
    for y in range(16):
        for x in range(16):
            d=math.hypot(x+.5-8,y+.5-8); t=(x+y+1-16)/11.3
            if d<7.4: a.px(x,y,lum(m[0],.55))
            if d<6.6: a.px(x,y,m[4] if t<-.45 else m[3] if t<.1 else m[2] if t<.5 else m[1])
            if d<5.4: a.px(x,y,lum(m[2],.94) if t<-.25 else m[2] if t<.3 else lum(m[2],1.1))
    for col,d in((m[4],1),(lum(m[0],.8),0)):
        for j,row in enumerate(sign):
            for i,ch in enumerate(row):
                if ch=='#' and (d==0 or j>4 or i>4): a.px(4+i+d,4+j+d,col)
    return a
COINS={'copper':VENUS,'iron':MARS,'golden':SUN}

def raised(s,low,up):
    """Both halves of the stall in one model."""
    m=Model(s); m.e=copy.deepcopy(low.e)
    for e in copy.deepcopy(up.e):
        for k in('from','to'): e[k]=[e[k][0],e[k][1]+16,e[k][2]]
        if 'rotation' in e: o=e['rotation']['origin']; e['rotation']['origin']=[o[0],o[1]+16,o[2]]
        m.e.append(e)
    return m
def stair_states(name):
    """The same forty variants that every staircase of the game has."""
    B='quinta:block/'+name; out={}; turn={'east':0,'south':90,'west':180,'north':270}
    for facing,y in turn.items():
        for half in('bottom','top'):
            for shape in('straight','outer_right','outer_left','inner_right','inner_left'):
                kind='' if shape=='straight' else '_'+shape.split('_')[0]; left=shape.endswith('left')
                Y=y if shape=='straight' else (y-(90 if left else 0) if half=='bottom' else y+(0 if left else 90))%360
                v={'model':B+kind}
                if half=='top': v['x']=180
                if Y: v['y']=Y
                if half=='top' or Y: v['uvlock']=True
                out[f'facing={facing},half={half},shape={shape}']=v
    return out
def export(root):
    """Writes every texture, model and blockstate."""
    tex,B='textures/','quinta:block/'
    def save(path,frames,time=None):
        frames=frames if isinstance(frames,list) else [frames]; ims=[f.image() for f in frames]; w,h=ims[0].size; im=Image.new('RGBA',(w,h*len(ims)))
        for i,f in enumerate(ims): im.paste(f,(0,i*h))
        im.save(root+tex+path+'.png')
        if time: json.dump({'animation':{'frametime':time}},text_file(root+tex+path+'.png.mcmeta'))
    def write(path,o):
        with text_file(root+path+'.json') as f: json.dump(o,f,indent=1); f.write('\n')
    show=lambda scale,down=0,turn=225:{'gui':{'rotation':[30,turn,0],'translation':[0,-down,0],'scale':[scale]*3},'firstperson_righthand':{'rotation':[0,135,0],'translation':[0,0,0],'scale':[.4]*3}}
    def model(name,m,particle,display=None,folder='block/',**textures):
        write('models/'+folder+name,{'parent':'minecraft:block/block','render_type':'minecraft:cutout','textures':{'particle':'minecraft:block/'+particle,**{k:B+v for k,v in textures.items()}},'display':display or show(.56,1),'elements':m.turned()})
    turn=lambda name,y=0:{'model':B+name,**({'y':y} if y else {})}; SIDE=(('north',0),('east',90),('south',180),('west',270)); states,items={},{}
    save('block/ward_flame',flames(VIOLET),2); save('block/harvest_flame',flames(GREEN),2); save('block/green_fire',green_fire(),3)
    for name,make,flame,particle in(('ward_candle',ward,'ward_flame','purple_terracotta'),('harvest_candle',harvest,'harvest_flame','honeycomb_block')):
        for lit in(False,True): s,m=make(lit); model(name+('_lit' if lit else ''),m,particle,show(.84,2),sheet=name,flame=flame)
        save('block/'+name,s.a); states[name]={f'lit={str(l).lower()}':turn(name+('_lit' if l else '')) for l in(False,True)}; items[name]=name+'_lit'
    for lit in(False,True): s,m=furnace(lit); model('alchemists_furnace'+('_lit' if lit else ''),m,'bricks',sheet='alchemists_furnace'+('_lit' if lit else ''),fire='green_fire'); save('block/alchemists_furnace'+('_lit' if lit else ''),s.a)
    for name,make,particle,scale in(('dripping_candles',candles,'white_terracotta',.8),('skull_candle',skull,'bone_block_side',.84),('candelabra',candelabra,'raw_gold_block',.78)):
        for lit in(False,True): s,m=make(lit); model(name+('_lit' if lit else ''),m,particle,show(scale,2,200 if name=='candelabra' else 225),sheet=name,flame='flame')
        save('block/'+name,s.a); items[name]=name+'_lit'
    for name in('alchemists_furnace','dripping_candles','skull_candle','candelabra'): states[name]={f'facing={d},lit={str(l).lower()}':turn(name+('_lit' if l else ''),y) for d,y in SIDE for l in(False,True)}
    items['alchemists_furnace']='alchemists_furnace_lit'
    s,m=bottle(); save('block/smoking_bottle',s.a); model('smoking_bottle',m,'lime_stained_glass',show(1,1),sheet='smoking_bottle',quint='quint'); states['smoking_bottle']={f'facing={d}':turn('smoking_bottle',y) for d,y in SIDE}; items['smoking_bottle']='smoking_bottle'
    s,low,up=stall(); save('block/market_stall',s.a); model('market_stall',low,'dark_oak_planks',sheet='market_stall',flame='flame'); model('market_stall_top',up,'dark_oak_planks',sheet='market_stall')
    states['market_stall']={f'facing={d},half={h}':turn('market_stall'+('_top' if h=='upper' else ''),y) for d,y in SIDE for h in('lower','upper')}
    small=show(.42,4.6); small.update({k:{'rotation':r,'translation':t,'scale':[z]*3} for k,r,t,z in(('ground',[0,0,0],[0,2,0],.17),('fixed',[0,180,0],[0,-4,0],.34),('thirdperson_righthand',[75,45,0],[0,2,0],.25))}); small['firstperson_righthand']={'rotation':[0,135,0],'translation':[0,-1.5,0],'scale':[.26]*3}
    model('market_stall',raised(s,low,up),'dark_oak_planks',small,'item/',sheet='market_stall',flame='flame')
    # whole blocks
    save('block/gilded_planks',gilded()); save('block/gilded_edge',gilded(True)); save('block/red_damask',damask()); full,edge=B+'gilded_planks',B+'gilded_edge'
    write('models/block/gilded_planks',{'parent':'minecraft:block/cube_all','textures':{'all':full}}); write('models/block/red_damask',{'parent':'minecraft:block/cube_all','textures':{'all':B+'red_damask'}})
    for k in('stairs','inner_stairs','outer_stairs'): write('models/block/gilded_stairs'+{'stairs':'','inner_stairs':'_inner','outer_stairs':'_outer'}[k],{'parent':'minecraft:block/'+k,'textures':{'bottom':full,'top':full,'side':edge}})
    for k in('slab','slab_top'): write('models/block/gilded_'+k,{'parent':'minecraft:block/'+k,'textures':{'bottom':full,'top':full,'side':edge}})
    states['gilded_planks']={'':turn('gilded_planks')}; states['red_damask']={'':turn('red_damask')}; states['gilded_stairs']=stair_states('gilded_stairs')
    states['gilded_slab']={'type=bottom':turn('gilded_slab'),'type=top':turn('gilded_slab_top'),'type=double':turn('gilded_planks')}
    kinds={'plain':9,'text':3,'sun':1,'stars':1,'sign':1}
    for k in kinds: name='parchment_block'+('' if k=='plain' else '_'+k); save('block/'+name,vellum(k)); write('models/block/'+name,{'parent':'minecraft:block/cube_all','textures':{'all':B+name}})
    states['parchment_block']={'':[{**turn('parchment_block'+('' if k=='plain' else '_'+k)),'weight':w} for k,w in kinds.items()]}
    items.update({k:k for k in('gilded_planks','red_damask','gilded_stairs','gilded_slab','parchment_block')})
    # the circle lies flat and is three blocks wide
    save('block/magic_circle',circle()); face=lambda flip:{'uv':[0,16,16,0] if flip else [0,0,16,16],'texture':'#circle'}
    write('models/block/magic_circle',{'parent':'minecraft:block/block','ambientocclusion':False,'render_type':'minecraft:cutout','textures':{'particle':'minecraft:block/calcite','circle':B+'magic_circle'},'elements':[{'from':[-16,.25,-16],'to':[32,.25,32],'shade':False,'faces':{'up':face(False),'down':face(True)}}]}); states['magic_circle']={'':turn('magic_circle')}
    for n,v in states.items(): write('blockstates/'+n,{'variants':v})
    for n,parent in items.items(): write('models/item/'+n,{'parent':B+parent})
    flat={'mending_charm':charm(),'magic_circle':circle_icon(),**{k+'_quint_coin':coin({'golden':'gold'}.get(k,k),z) for k,z in COINS.items()}}
    for n,a in flat.items(): save('item/'+n,a); write('models/item/'+n,{'parent':'minecraft:item/generated','textures':{'layer0':'quinta:item/'+n}})
if __name__=='__main__':
    from preview import render
    from folders import save_preview
    T=lambda a:np.asarray(a.image()).astype(float)
    base={'#flame':T(blocks.flames()[0]),'#fire':T(green_fire()[0]),'#quint':T(quint(True)[0])}; big=Image.new('RGBA',(330*5,330*4),(120,140,160,255)); n=0
    def show(s,m,**kw):
        global n
        t={**base,**kw.pop('tex',{}),'#sheet':T(s.a)}; big.alpha_composite(render(m.e,t,**{'scale':13,**kw}),(n%5*330,n//5*330)); n+=1
    v,g={'#flame':T(flames(VIOLET)[0])},{'#flame':T(flames(GREEN)[0])}
    show(*ward(True),tex=v,scale=17); show(*ward(False),yaw=-20,scale=17); show(*harvest(True),tex=g,scale=17); show(*harvest(False),yaw=-20,scale=17); show(*candles(True),scale=17)
    show(*furnace(True)); show(*furnace(False),yaw=-35,pitch=45); show(*skull(True),scale=17); show(*candelabra(True),scale=16); show(*bottle(),scale=18)
    s,low,up=stall(); both=raised(s,low,up)
    for yaw,pitch in((30,18),(-25,8),(0,30),(150,20)): show(s,both,yaw=yaw,pitch=pitch,scale=8,at=(8,15,8))
    show(*skull(False),yaw=0,pitch=10,scale=20)
    y=990
    def wall(a,x):
        im=a.image() if isinstance(a,Art) else a
        for i in range(3):
            for j in range(3): big.paste(im.resize((80,80),0),(x+i*80,y+j*80))
    wall(gilded(),0); wall(gilded(True),245); wall(damask(),490); k=[vellum(q).image() for q in('plain','text','sun','stars','sign')]
    for i in range(3):
        for j in range(3): big.paste(k[(0,1,0,2,0,3,4,0,1)[i+3*j]].resize((80,80),0),(735+i*80,y+j*80))
    big.alpha_composite(Image.new('RGBA',(300,300),(60,58,64,255)),(985,y)); big.alpha_composite(circle().image().resize((288,288),0),(991,y+6))
    for i,a in enumerate([charm()]+[coin({'golden':'gold'}.get(q,q),z) for q,z in COINS.items()]+[circle_icon()]):
        bg=Image.new('RGBA',(16,16),(139,139,139,255)); bg.alpha_composite(a.image()); big.paste(bg.resize((112,112),0),(1295+i%3*116,y+i//3*116))
    save_preview(big,'more')
