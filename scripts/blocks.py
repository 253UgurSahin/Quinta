"""Paints and models the blocks in the style of the menus.
Models are built with their front to the south (x to the right, z towards the viewer) and turned around on export."""
import json, os, copy
from grim import *
from props import MOON,VENUS,MARS,SUN,MERCURY,FLAMES,FIRE
from folders import text_file
STONE=[c('2b2a2c'),c('39383b'),c('474649'),c('565459'),c('69666c')]
PALE=[c('454347'),c('565458'),c('68656a'),c('7c797f'),c('949098')]
PLANK=[c('2c1b10'),c('3b2616'),c('4a321e'),c('5b3f27'),c('6d4e32')]
CLOTH=[c('3a0b09'),c('521010'),c('6e1614'),c('8a201b'),c('a83227')]
WAXES=[c('9c8652'),c('c4af78'),c('dccb98'),c('efe3bd'),c('fbf5dc')]
BONES=[c('6b5a3a'),c('97855c'),c('bfae80'),c('dccfa6'),c('f0e7c8')]
METAL={'copper':[c('4a2114'),c('7d3b24'),c('b05a38'),c('d98660'),c('f5b794')],'iron':[c('2a2c31'),c('4c5058'),c('7b808a'),c('adb2ba'),c('e3e7ec')],
       'gold':[c('5a3c0e'),c('94681a'),c('d09a2a'),c('f0c850'),c('fff0a0')],'diamond':[c('0e4a52'),c('1f8a90'),c('3cc8c4'),c('8af0e4'),c('e4fffb')],
       'emerald':[c('07391c'),c('0f6b32'),c('1fa64e'),c('52dd80'),c('c4ffd4')]}
MORTAR=c('18171a')
class Sheet:
    """One texture that holds many small parts by name."""
    def __init__(s,n=64): s.a=Art(n,n); s.n=n; s.r={}; s.x=s.y=s.h=0
    def add(s,name,w,h,paint):
        if s.x+w>s.n: s.x,s.y,s.h=0,s.y+s.h,0
        assert s.y+h<=s.n,name
        p=Art(w,h); paint(p); s.a.rgb[s.y:s.y+h,s.x:s.x+w]=p.rgb; s.a.a[s.y:s.y+h,s.x:s.x+w]=p.a
        s.r[name]=(s.x,s.y,w,h); s.x+=w; s.h=max(s.h,h)
SIDES=('north','south','west','east')
class Model:
    def __init__(s,sheet): s.sheet=sheet; s.e=[]
    def box(s,a,b,rotation=None,glow=False,shade=True,**faces):
        """A face is a part's name, or (name, x, y) to start further into that part. 'side' means all four sides."""
        if 'all' in faces: v=faces.pop('all'); faces={**{d:v for d in SIDES+('up','down')},**faces}
        if 'side' in faces: v=faces.pop('side'); faces={**{d:v for d in SIDES},**faces}
        out={}
        for d,v in faces.items():
            if v is None: continue
            name,ox,oy,*size=v if isinstance(v,tuple) else (v,0,0)
            w=b[2]-a[2] if d in('west','east') else b[0]-a[0]; h=b[2]-a[2] if d in('up','down') else b[1]-a[1]
            if size: w,h=size
            if name.startswith('#'): tex,x,y,k=name,ox,oy,1
            else: X,Y,_,_=s.sheet.r[name]; tex,x,y,k='#sheet',X+ox,Y+oy,16/s.sheet.n
            f={'uv':[round(q*k,4) for q in(x,y,x+w,y+h)],'texture':tex}
            axis={'west':0,'east':0,'down':1,'up':1,'north':2,'south':2}[d]; edge=a[axis] if d in('west','down','north') else b[axis]
            if not rotation and edge==(0 if d in('west','down','north') else 16): f['cullface']=d
            out[d]=f
        e={'from':list(a),'to':list(b)}
        if rotation: e['rotation']=rotation
        if not shade: e['shade']=False
        if glow: e['forge_data']={'block_light':15,'sky_light':15}
        e['faces']=out; s.e.append(e)
    def flame(s,x,y,z,which):
        """Two crossed pictures of a flame."""
        for angle in(45,-45):
            s.box([x-1.4,y,z],[x+1.4,y+3.6,z],{'origin':[x,y,z],'axis':'y','angle':angle},True,False,north=('#flame',which*8,0,7,9),south=('#flame',which*8,0,7,9))
    def turned(s):
        """The same model with its front to the north, as the game expects."""
        out=[]; swap={'north':'south','south':'north','west':'east','east':'west','up':'up','down':'down'}
        for e in copy.deepcopy(s.e):
            a,b=e['from'],e['to']; e['from'],e['to']=[round(16-b[0],3),a[1],round(16-b[2],3)],[round(16-a[0],3),b[1],round(16-a[2],3)]
            if 'rotation' in e:
                r=e['rotation']; o=r['origin']; r['origin']=[16-o[0],o[1],16-o[2]]
                if r['axis']!='y': r['angle']=-r['angle']
            faces={}
            for d,f in e['faces'].items():
                if d in('up','down'): f['rotation']=(f.get('rotation',0)+180)%360
                if 'cullface' in f: f['cullface']=swap[f['cullface']]
                faces[swap[d]]=f
            e['faces']=faces; out.append(e)
        return out
# ---- materials ----
def mottle(a,pal,seed,sx=3.2,sy=2.2,lo=.22,gain=8):
    n=noise(a.w,a.h,sx,sy,seed)*.55+noise(a.w,a.h,1.5,1.3,seed+1)*.45
    for y in range(a.h):
        for x in range(a.w): a.px(x,y,pal[int(np.clip((n[y,x]-lo)*gain,0,4))])
def planks(a,seed,ph=4,pal=PLANK,first=0):
    n=noise(a.w,a.h,7,1.05,seed)*.65+noise(a.w,a.h,3,1,seed+1)*.35
    for y in range(a.h):
        r=random.Random(seed*13+(y+first)//ph); tone=(r.random()-.5)*.22; joint=r.randrange(3,14)
        for x in range(a.w):
            col=pal[int(np.clip((n[y,x]+tone-.22)*8,0,4))]; k=(y+first)%ph
            if k==ph-1 or x==joint: col=lum(pal[0],.72)
            a.px(x,y,col)
def upright(a,seed,pal=PLANK):
    n=noise(a.w,a.h,1.1,6,seed)
    for y in range(a.h):
        for x in range(a.w): a.px(x,y,pal[int(np.clip((n[y,x]-.15)*6,0,4))] if x<a.w-1 else pal[0])
def bricks(a,seed,bw=5,bh=3,shift=3,pal=STONE):
    mottle(a,pal,seed)
    for y in range(a.h):
        row,j=divmod(y,bh+1); r=random.Random(seed+row*7)
        for x in range(a.w):
            i=(x+row%2*shift)%(bw+1); tone=.88+.26*random.Random(seed*3+row*17+(x+row%2*shift)//(bw+1)).random()
            if j==bh or i==bw: a.px(x,y,MORTAR)
            else: a.px(x,y,lum(a.rgb[y,x],tone*(1.2 if j==0 else .84 if j==bh-1 else 1)))
def bevel(a,light=1.25,dark=.7):
    for x in range(a.w): a.rgb[0,x]=lum(a.rgb[0,x],light); a.rgb[-1,x]=lum(a.rgb[-1,x],dark)
def corners_(a,pal,n):
    """Metal fittings on the four corners of a square."""
    for i in range(n):
        for j in range(n-i):
            col=pal[3] if i==0 or j==0 else pal[1] if i+j==n-1 else pal[2]
            for x,y,k in((i,j,1),(a.w-1-i,j,.95),(i,a.h-1-j,.9),(a.w-1-i,a.h-1-j,.82)): a.px(x,y,lum(col,k))
def rows(a,x,y,sign,col,shadow=None):
    if shadow is not None:
        for j,r in enumerate(sign):
            for i,ch in enumerate(r):
                if ch=='#': a.px(x+i+1,y+j+1,shadow)
    for j,r in enumerate(sign):
        for i,ch in enumerate(r):
            if ch=='#': a.px(x+i,y+j,col[min(4,max(0,3-j//3))] if isinstance(col,list) else col)

# ---- exchange table: a spell book on an altar cloth, by candlelight ----
def table():
    s=Sheet(); G=BRONZE
    def top(a): planks(a,3); corners_(a,G,4); [a.px(x,y,G[4]) for x,y in((1,1),(14,1),(1,14),(14,14))]
    def edge(a):
        planks(a,5,9); bevel(a)
        for x in(0,1,2,13,14,15): a.px(x,0,G[3]); a.px(x,1,G[1])
        for x in(1,14): a.px(x,0,G[4])
    def leg(a):
        upright(a,8)
        for x in range(3): a.px(x,0,lum(PLANK[0],.8)); a.px(x,6,G[3]); a.px(x,7,G[1])
    def weave(a,seed):
        n=noise(a.w,a.h,2.5,2.5,seed)
        for y in range(a.h):
            for x in range(a.w): a.px(x,y,CLOTH[2 if n[y,x]<.55 else 3] if (x+y)%2 else CLOTH[2 if n[y,x]>.35 else 1])
        for y in range(a.h):
            for x,k in((0,3),(a.w-1,2)): a.px(x,y,G[k])
    def drop(a):
        weave(a,4)
        for x in range(10): a.px(x,5,G[3 if x%2 else 2]); 
        for x in range(10):
            a.px(x,6,G[2 if x%2 else 1])
            if x%2==0: a.a[6,x]=0
        rows(a,1,0,["..####..",".#....#.","#..##..#",".#....#.","..####.."],G[3])
    def cover(a):
        n=noise(a.w,a.h,2,2,9)
        for y in range(a.h):
            for x in range(a.w): a.px(x,y,[c('1d0f0a'),c('2b1710'),c('3a2015')][int(np.clip(n[y,x]*3.2,0,2))])
        for x,y in((0,0),(1,0),(0,1),(12,0),(11,0),(12,1),(0,9),(1,9),(0,8),(12,9),(11,9),(12,8)): a.px(x,y,G[3])
    def page(a,seed,spine):
        n=noise(a.w,a.h,2.5,2.5,seed)
        for y in range(a.h):
            for x in range(a.w): a.px(x,y,PARCH[int(np.clip(2.4+n[y,x]*3.4,2,5))])
        for y in range(a.h): a.px(5 if spine else 0,y,PARCH[1])
    def left(a):
        page(a,11,True)
        for y,w in((1,5),(3,4),(4,5),(6,5),(7,3)):
            for x in range(1,w): a.px(x,y,FADED if (x*5+y*3)%4 else c('8c6f42'))
        for x in(1,2):
            for y in(1,2): a.px(x,y,c('9b2a20'))
    def right(a):
        page(a,17,False)
        for j,r in enumerate(("..rrr.",".r...r",".r.d.r",".r...r","..rrr.")):
            for i,ch in enumerate(r):
                if ch!='.': a.px(i,j+1,{'r':c('a3281f'),'d':INK}[ch],.95)
        for x in(1,2,3,5): a.px(x,7,FADED)
    def leaves(a):
        for y in range(a.h):
            for x in range(a.w): a.px(x,y,PARCH[4 if y%2==0 else 1] if (x*3)%7 else PARCH[2])
    s.add('top',16,16,top); s.add('plank',16,16,lambda a:planks(a,21)); s.add('cloth',10,16,lambda a:weave(a,2)); s.add('cover',13,10,cover)
    s.add('edge',16,2,edge); s.add('drop',10,7,drop); s.add('left',6,9,left); s.add('right',6,9,right); s.add('leg',3,8,leg); s.add('leaves',12,2,leaves)
    def wax(a):
        for y in range(a.h):
            for x in range(2): a.px(x,y,WAXES[4 if y==0 else 3 if x==0 else 2 if y<3 else 1])
        a.px(1,1,WAXES[3]); a.px(0,4,WAXES[2])
    def skull(a):
        for j,r in enumerate(("44332","4k3k2","3r3r1","32k21","2k2k1")):
            for i,ch in enumerate(r): a.px(i,j,c('1a0f08') if ch=='k' else c('5a120e') if ch=='r' else BONES[int(ch)])
    s.add('wax',2,6,wax); s.add('wax_top',2,2,lambda a:[a.px(0,0,WAXES[4]),a.px(1,0,WAXES[3]),a.px(0,1,WAXES[3]),a.px(1,1,c('3a2614'))]); s.add('skull',5,5,skull)
    s.add('bone',5,5,lambda a:mottle(a,BONES[1:]+[BONES[4]],31)); s.add('iron',4,4,lambda a:(mottle(a,IRON,8),bevel(a)))
    m=Model(s)
    for x in(1,12):
        for z in(1,12): m.box([x,0,z],[x+3,8,z+3],side='leg',down='plank')
    m.box([3,2,3],[13,3,13],all='plank')
    m.box([0,8,0],[16,10,16],up='top',down='plank',side='edge')
    m.box([3,10,0],[13,10.1,16],up='cloth'); m.box([3,3,16],[13,10.1,16.1],south='drop',west=('cloth',0,0),east=('cloth',9,0)); m.box([3,3,-.1],[13,10.1,0],north='drop',west=('cloth',0,0),east=('cloth',9,0))
    m.box([1.5,10.1,5],[14.5,10.7,15],up='cover',side='cover')
    m.box([2,10.7,5.5],[8,11.7,14.5],up='left',side='leaves',east=None); m.box([8,10.7,5.5],[14,11.7,14.5],up='right',side='leaves',west=None)
    m.box([1,10,1],[5,10.5,5],up='iron',side='iron'); m.box([2,10.5,2],[4,15.5,4],side='wax',up='wax_top'); m.flame(3,15.5,3,0)
    m.box([6,10.1,1],[8,13.1,3],side='wax',up='wax_top'); m.flame(7,13.1,2,1)
    m.box([10,10,.3],[15,15,5.3],south='skull',side='bone',up='bone'); m.box([11.5,15,2],[13.5,16.5,4],side='wax',up='wax_top'); m.flame(12.5,16.5,3,0)
    return s,m
# ---- moving pictures ----
def flames():
    """Two flames side by side, so that candles next to each other do not move alike."""
    out=[]
    for f in range(8):
        a=Art(16,16); a.paste(0,0,FLAMES[(0,1,2,1,3,0,2,3)[f]],FIRE); a.paste(8,0,FLAMES[(2,3,0,2,1,3,0,1)[f]],FIRE); out.append(a)
    return out
def fire():
    """Burning coals behind two iron bars."""
    out=[]
    for f in range(8):
        a=Art(16,16)
        for x in range(6):
            top=3.4+1.5*math.sin(2*math.pi*(f/8+x*.31))+1.0*math.sin(2*math.pi*(f/4+x*.57))
            for y in range(6):
                up=5-y; v=up/max(top,.8)
                if v<1.05: a.px(x,y,c('fff0b0') if v<.25 else c('ffc93c') if v<.5 else c('f0841a') if v<.8 else c('a8300c'))
                else: a.px(x,y,c('2a0f06'))
            if (x+f//2)%3==0: a.px(x,5,c('d8480f'))
        for x in(1,4):
            for y in range(6): a.px(x,y,c('141316') if y else c('2a2a2e'))
        out.append(a)
    return out
def quint(bright):
    """The green liquid from the condenser's tube, with bubbles rising through it."""
    out=[]; r=random.Random(5); bubbles=[(r.randrange(16),r.randrange(16)) for _ in range(9)]; g=['d6ff86','a6e84a','8fdc36','74c42b','5fae22','4f9a1f','468c1c','3f8019']
    for f in range(8):
        a=Art(16,16)
        for y in range(16):
            for x in range(16): a.px(x,y,lum(c(g[min(7,y)]),1 if bright else .8))
        for x,y in bubbles: a.px(x,(y-2*f)%16,c('d6ff86') if bright else c('8fc850'))
        out.append(a)
    return out
def stars():
    """A black mirror of water in which caught light twinkles."""
    r=random.Random(12); n=noise(16,16,5,5,3); out=[]
    ring=[(x,y) for y in range(16) for x in range(16) if 4<=math.hypot(x+.5-8,y+.5-8)<5]
    free=[(x,y) for y in range(2,14) for x in range(2,14) if (x,y) not in ring]; r.shuffle(free)
    spots=[(x,y,r.random(),r.choice(('fff3b0','ffd34d','f7c65a','ffe9a8'))) for x,y in free[:17]]
    for f in range(12):
        a=Art(16,16)
        for y in range(16):
            for x in range(16): a.px(x,y,[c('0b0a0e'),c('121118'),c('1a1822')][int(np.clip(n[y,x]*3.4,0,2))])
        for x,y in ring: a.px(x,y,c('463312') if (x+y)%3 else c('6e5220'))
        for x,y,p,col in spots:
            k=max(0,math.sin(2*math.pi*(f/12+p))); a.px(x,y,c(col),k**.7)
            if k>.8:
                for dx,dy in((1,0),(-1,0),(0,1),(0,-1)): a.px(x+dx,y+dy,c(col),.32)
        out.append(a)
    return out
# ---- condenser: an alchemist's furnace with a still on top ----
def condenser(lit):
    s=Sheet(); G=BRONZE
    def mouth(a):
        bricks(a,6)
        arch=[(3,5),(3,4),(3,3),(3,2),(4,1),(5,0),(6,0),(7,0),(8,0),(9,1),(10,2),(10,3),(10,4),(10,5)]
        for i,(x,y) in enumerate(arch): a.px(x,y,PALE[4 if i%2 else 3])
        for y in range(1,6):
            for x in range(4,10):
                if (x,y) in arch: continue
                a.px(x,y,c('0c0807') if y<4 else c('1c100b'))
        for x in(5,8):
            for y in range(1,6): a.px(x,y,c('2a2a2e') if y>1 else c('43464d'))
    def pillar(a):
        mottle(a,PALE,9)
        for y in range(a.h): a.rgb[y,-1]=lum(a.rgb[y,-1],.72)
        for x in range(2): a.px(x,0,G[3]); a.px(x,1,G[1]); a.px(x,a.h-1,PALE[0])
    def slab(a):
        mottle(a,PALE,14); bevel(a,1.2,.62)
        for x in range(16): a.px(x,0,G[3 if x%4 else 4]) if a.h==2 else None
    def flags(a,seed):
        mottle(a,PALE,seed)
        for i in range(16): a.px(i,0,PALE[4]); a.px(0,i,PALE[3]); a.px(i,15,PALE[0]); a.px(15,i,PALE[0])
        for i in range(1,15): a.px(i,8,PALE[0],.7); a.px(5 if i<8 else 11,i,PALE[0],.7)
    def scorched(a):
        flags(a,18)
        for y in range(16):
            for x in range(16):
                for X,Y,r in((5,8,5.2),(12,8,3)):
                    if math.hypot(x+.5-X,y+.5-Y)<r: a.rgb[y,x]=lum(a.rgb[y,x],.55)
    def glass(a):
        for y in range(a.h):
            for x in range(a.w):
                if (x in(0,a.w-1)) or (y==a.h-1 and x%3): a.px(x,y,c('b9d8d0') if x==0 else c('6f938f'))
        if a.w>4 and a.h>2: a.px(2,1,c('ffffff')); a.px(2,2,c('d5ece4')); a.px(3,1,c('d5ece4'))
    def lid(a):
        for y in range(a.h):
            for x in range(a.w):
                if x in(0,a.w-1) or y in(0,a.h-1): a.px(x,y,c('d5ece4') if x==0 or y==0 else c('86a8a4'))
    def plinth(a): mottle(a,STONE,2); bevel(a)
    s.add('mouth',14,6,mouth); s.add('brick',14,6,lambda a:bricks(a,6)); s.add('pillar',2,6,pillar); s.add('slab',16,2,slab); s.add('plinth',16,2,plinth)
    s.add('scorched',16,16,scorched); s.add('floor',16,16,lambda a:flags(a,22)); s.add('soot',16,16,lambda a:mottle(a,STONE,40))
    for n,w,h,f in(('bulb',8,4,glass),('bulb_top',8,8,lid),('shoulder',6,1,glass),('shoulder_top',6,6,lid),('neck',2,2,glass),('small',4,3,glass),('small_top',4,4,lid)): s.add(n,w,h,f)
    def bronze(a):
        for y in range(a.h):
            for x in range(a.w): a.px(x,y,G[4 if x==1 and y==0 else 3 if y==0 else 2 if y<2 else 1])
    s.add('bronze',8,3,bronze)
    m=Model(s)
    m.box([0,0,0],[16,2,16],side='plinth',up='floor',down='soot')
    m.box([1,2,1],[15,8,15],side='brick',south='mouth')
    for x in(0,14):
        for z in(0,14): m.box([x,2,z],[x+2,8,z+2],side='pillar')
    if lit: m.box([5,3,15.03],[11,7,15.03],None,True,False,south=('#fire',0,2))
    m.box([0,8,0],[16,10,16],side='slab',up='scorched',down='soot')
    m.box([1,10,4],[9,14,12],side='bulb',up='bulb_top'); m.box([2,14,5],[8,15,11],side='shoulder',up='shoulder_top'); m.box([4,15,7],[6,16,9],side='neck')
    m.box([1.3,10.1,4.3],[8.7,12.8,11.7],None,lit,side='#quint',up=('#quint',1,1))
    m.box([3.5,16,6.5],[6.5,17.5,9.5],all='bronze'); m.box([6.5,16.3,7.5],[12.5,17.3,8.5],all='bronze',west=None); m.box([11.5,14,7.5],[12.5,16.3,8.5],side='bronze')
    m.box([10,10,6],[14,13,10],side='small',up='small_top'); m.box([11,13,7],[13,14,9],side='neck',up='neck'); m.box([10.3,10.1,6.3],[13.7,11.4,9.7],None,lit,side='#quint',up=('#quint',1,1))
    return s,m
# ---- light collectors: an altar with a scrying basin, marked with the sign of its metal ----
TIERS=[('copper','copper',None,VENUS),('iron','iron',None,MARS),('gold','gold',None,SUN),('diamond','iron','diamond',MOON),('emerald','gold','emerald',MERCURY)]
def collector(tier):
    ink,metal,gem,sign=TIERS[tier]; I,M=METAL[ink],METAL[metal]; s=Sheet()
    def body(a):
        bricks(a,33+tier,5,3,2)
        for x in range(2,11):
            for y in range(8): a.px(x,y,lum(STONE[1 if (x+y*3)%5 else 2],.72))
        for y in range(8): a.px(2,y,STONE[0]); a.px(10,y,STONE[3])
        rows(a,3,0,sign,[I[2],I[2],I[3],I[3],I[4]],c('0c0b0d'))
    def column(a):
        for y in range(a.h):
            for x in range(2): a.px(x,y,M[3 if x==0 else 1])
        for x in range(2):
            for y,k in((0,4),(1,1),(6,1),(7,2)): a.px(x,y,M[k-(x and k>1)])
    def rim(a):
        for y in range(3):
            for x in range(a.w): a.px(x,y,M[4 if y==0 else 2 if y==1 else 1])
        for x in range(1,a.w,3 if gem else 4):
            if gem:
                a.px(x,1,METAL[gem][3]); a.px(x+1,1,METAL[gem][2]) if x+1<a.w else None
            else: a.px(x,1,M[4]); a.px(x,2,M[0])
    def ring(a):
        for y in range(16):
            for x in range(16):
                e=min(x,y,15-x,15-y)
                if e<2: a.px(x,y,M[4] if e==0 and (x==0 or y==0) else M[1] if e==1 and (x==1 or y==1) else M[3] if e==1 else M[2])
        for x,y in((0,0),(14,0),(0,14),(14,14)):
            for i in range(2):
                for j in range(2): a.px(x+i,y+j,(METAL[gem] if gem else M)[4 if i+j==0 else 2 if i+j==1 else 1])
    def frieze(a):
        mottle(a,PALE,50); bevel(a,1.18,.6)
        for x in range(2,16,4): a.px(x,1,STONE[0]); a.px(x+1,0,PALE[1]) if x<15 else None
    def plinth(a): mottle(a,STONE,2+a.h); bevel(a)
    s.add('body',13,8,body); s.add('column',2,8,column); s.add('rim',16,3,rim); s.add('frieze',16,2,frieze); s.add('plinth',16,2,plinth); s.add('step',14,1,lambda a:mottle(a,PALE,4))
    s.add('ring',16,16,ring); s.add('floor',16,16,lambda a:(mottle(a,PALE,61),[a.px(i,0,PALE[4]) for i in range(16)],[a.px(i,15,PALE[0]) for i in range(16)])); s.add('soot',16,16,lambda a:mottle(a,STONE,40))
    m=Model(s)
    m.box([0,0,0],[16,2,16],side='plinth',up='floor',down='soot'); m.box([1,2,1],[15,3,15],side='step',up=('floor',1,1))
    m.box([1.5,3,1.5],[14.5,11,14.5],side='body')
    for x in(1,13):
        for z in(1,13): m.box([x,3,z],[x+2,11,z+2],side='column')
    m.box([0,11,0],[16,13,16],side='frieze',down='soot')
    m.box([0,13,14],[16,16,16],up=('ring',0,14),north=('rim',0,0),south='rim',west=('rim',14,0),east=('rim',0,0)); m.box([0,13,0],[16,16,2],up='ring',south=('rim',0,0),north='rim',west=('rim',0,0),east=('rim',14,0))
    m.box([0,13,2],[2,16,14],up=('ring',0,2),west=('rim',2,0),east=('rim',2,0)); m.box([14,13,2],[16,16,14],up=('ring',14,2),west=('rim',2,0),east=('rim',2,0))
    m.box([2,14.5,2],[14,14.5,14],None,True,False,up=('#stars',2,2))
    return s,m
# ---- quintium: a dark metal with a green edge ----
QP=[c('10150d'),c('26351d'),c('44602f'),c('719442'),c('add35c'),c('e4fba8')]
def flat(text,shift=0):
    a=Art(16,16)
    for j,r in enumerate(text.strip('\n').split('\n')):
        for i,ch in enumerate(r):
            if ch!='.': a.px(i,j,QP[min(5,int(ch)+shift)])
    return a
RAW="""
................
................
......1111......
....113443111...
...13445332221..
..1345433322210.
..13443322221110
.124433222211110
.134432213221110
.133322114432100
.123221144321000
..11113443222100
...0113332221100
....000111100000
........0000....
................"""
INGOT="""
................
................
................
.........00000..
......000455430.
...000445554320.
.00445554443210.
.05555444332210.
.03444433322110.
.02333333221110.
.02223332211100.
.01122221110000.
..011221100.....
...0000000......
................
................"""
ORE="""
................
....33..........
...3421......3..
...221......341.
....1...33...21.
.......3421.....
..3...342210....
.3421..2210.....
.221....0....33.
..1.........3421
......3.....2210
.....341.....10.
..3..2210.......
.3421.10...33...
.2210.....34210.
...0.......110.."""
def ore():
    a=flat(ORE)
    for y in range(16):
        for x in range(16):
            if a.a[y,x]:
                k=int(ORE.strip('\n').split('\n')[y][x]); a.px(x,y,[QP[0],QP[1],QP[3],QP[4],QP[5]][k])
    return a
SEAL=[(7,3),(8,3),(6,4),(9,4),(6,5),(9,5),(5,6),(10,6),(5,7),(10,7),(4,8),(11,8),(4,9),(11,9)]+[(x,10) for x in range(3,13)]+[(7,7),(8,7),(7,8),(8,8)]
def metal_block():
    a=Art(16,16); n=noise(16,16,6,1.4,5)
    for y in range(16):
        for x in range(16):
            e=min(x,y,15-x,15-y); lit=x+y<15
            a.px(x,y,(QP[3] if lit else QP[0]) if e==0 else (QP[2] if lit else QP[1]) if e==1 else lum(QP[1],.8+.5*n[y,x]))
    for x,y in SEAL: a.px(x+1,y+2,QP[0])
    for x,y in SEAL: a.px(x,y+1,QP[5] if y<6 else QP[4])
    corners_(a,BRONZE,4)
    for x,y in((1,1),(14,1),(1,14),(14,14)): a.px(x,y,BRONZE[4])
    return a
def core():
    """A bronze amulet with a drop of light in it and four red stones on the rim."""
    a=Art(16,16); medallion(a,8,8,7,BRONZE,(c('0d0a07'),c('17110b'),c('21180f')))
    g=[c('f7ffd8'),c('d6ff86'),c('8fdc36'),c('4f9a1f'),c('2c5a14')]
    for y in range(16):
        for x in range(16):
            d=math.hypot(x+.5-8,y+.5-8)
            if d<4.1: k=math.hypot(x+.5-6.8,y+.5-6.6)/1.45; a.px(x,y,g[min(4,int(k))])
    for x,y in((7,1),(1,7),(7,14),(14,7)):
        for i in(0,1): X,Y=(x+i,y) if y in(1,14) else (x,y+i); a.px(X,Y,c('ff6a55') if i==0 else c('a81e18'))
    return a
def stone():
    """A flat river stone with the mark cut into it."""
    a=Art(16,16); n=noise(16,16,3,3,8); m=noise(16,16,2,1.6,9)
    for y in range(16):
        for x in range(16):
            dx,dy=(x+.5-8)/7.2,(y+.5-8.2)/6.6; d=math.hypot(dx,dy)+(n[y,x]-.5)*.12
            if d>1: continue
            t=dx+dy; k=2.4-t*1.5+(m[y,x]-.5)*1.6; a.px(x,y,c('1b1a1d') if d>.86 and t>-.3 else c('333136') if d>.86 else PALE[int(np.clip(k,0,4))])
    for x,y in SEAL: a.px(x+1,y+1,c('2a0a08'),.8)
    for x,y in SEAL: a.px(x,y,c('d04a3a') if y<8 else c('b0342a'))
    return a

def export(root):
    """Writes every texture, model and blockstate."""
    tex,models=root+'textures/',root+'models/'
    def save(path,frames,time=None,smooth=False):
        frames=frames if isinstance(frames,list) else [frames]; ims=[f.image() for f in frames]; w,h=ims[0].size; im=Image.new('RGBA',(w,h*len(ims)))
        for i,f in enumerate(ims): im.paste(f,(0,i*h))
        os.makedirs(os.path.dirname(tex+path),exist_ok=True); im.save(tex+path+'.png')
        if time: json.dump({'animation':{'frametime':time,**({'interpolate':True} if smooth else {})}},text_file(tex+path+'.png.mcmeta'))
    def write(path,o):
        os.makedirs(os.path.dirname(root+path),exist_ok=True)
        with text_file(root+path+'.json') as f: json.dump(o,f,indent=1); f.write('\n')
    B='quinta:block/'
    SLOT={'gui':{'rotation':[30,225,0],'translation':[0,-1,0],'scale':[.56]*3},'firstperson_righthand':{'rotation':[0,135,0],'translation':[0,0,0],'scale':[.4]*3}}
    def model(name,m,particle,**textures):
        write('models/block/'+name,{'parent':'minecraft:block/block','render_type':'minecraft:cutout','textures':{'particle':particle,**{k:B+v for k,v in textures.items()}},**({} if name.startswith('collector') else {'display':SLOT}),'elements':m.turned()})
    save('block/flame',flames(),2); save('block/fire',fire(),3); save('block/quint',quint(True),4); save('block/quint_still',quint(False)[0]); save('block/star_water',stars(),6,True)
    s,m=table(); save('block/exchange_table',s.a); model('exchange_table',m,'minecraft:block/dark_oak_planks',sheet='exchange_table',flame='flame')
    s,m=condenser(False); save('block/condenser',s.a); model('condenser',m,'minecraft:block/deepslate_bricks',sheet='condenser',quint='quint_still')
    s,m=condenser(True); model('condenser_lit',m,'minecraft:block/deepslate_bricks',sheet='condenser',quint='quint',fire='fire')
    names=['collector']+[f'collector_{i}' for i in range(2,6)]
    for i,n in enumerate(names): s,m=collector(i); save('block/'+n,s.a); model(n,m,'minecraft:block/deepslate_bricks',sheet=n,stars='star_water')
    save('block/quintium_block',metal_block())
    save('item/quintium_ingot',flat(INGOT)); save('item/quint_core',core()); save('item/shifting_stone',stone())
    write('models/block/quintium_block',{'parent':'minecraft:block/cube_all','textures':{'all':B+'quintium_block'}})
    turn=lambda name,y:{'model':B+name,**({'y':y} if y else {})}; SIDE=(('north',0),('east',90),('south',180),('west',270))
    states={n:{'':turn(n,0)} for n in names+['quintium_block']}
    states['exchange_table']={f'facing={d}':turn('exchange_table',y) for d,y in SIDE}
    states['condenser']={f'facing={d},lit={str(l).lower()}':turn('condenser'+('_lit' if l else ''),y) for d,y in SIDE for l in(False,True)}
    for n,v in states.items(): write('blockstates/'+n,{'variants':v}); write('models/item/'+n,{'parent':B+n})
    # a collector can have a lens in it, which night.py paints
    for n in names: write('blockstates/'+n,{'multipart':[{'apply':turn(n,0)}]+[{'when':{'lens':k},'apply':turn(k+'_lens_in_place',0)} for k in('sun','moon','far')]})
    for n in 'quintium_ingot quint_core shifting_stone'.split(): write('models/item/'+n,{'parent':'minecraft:item/generated','textures':{'layer0':'quinta:item/'+n}})
if __name__=='__main__':
    from preview import render
    from folders import minecraft,save_preview
    T=lambda a:np.asarray(a.image()).astype(float)
    anim={'#flame':T(flames()[0]),'#fire':T(fire()[0]),'#quint':T(quint(True)[0]),'#stars':T(stars()[2])}
    tiles=[]
    for sheet,model in [table(),condenser(False),condenser(True)]+[collector(i) for i in range(5)]:
        tiles.append((model,{**anim,'#sheet':T(sheet.a)}))
    big=Image.new('RGBA',(330*4,330*3+165),(120,140,160,255))
    for i,(model,tex) in enumerate(tiles):
        im=render(model.e,tex,scale=13); big.alpha_composite(im,(i%4*330,i//4*330))
    big.alpha_composite(render(tiles[0][0].e,tiles[0][1],yaw=0,pitch=50,scale=16),(0,660)); big.alpha_composite(render(tiles[0][0].e,tiles[0][1],yaw=-35,pitch=30,scale=14),(330,660))
    big.alpha_composite(render(tiles[2][0].e,tiles[2][1],yaw=-30,pitch=20,scale=14,night=True),(660,660)); big.alpha_composite(render(tiles[5][0].e,tiles[5][1],yaw=0,pitch=8,scale=16),(990,660))
    rock=lambda n:minecraft('block/'+n)
    both=[]
    for n in('stone','deepslate'): im=rock(n); im.alpha_composite(ore().image()); both.append(im)
    row=[both[0],rock('emerald_ore'),both[1],metal_block().image(),core().image(),stone().image(),flat(RAW).image(),flat(INGOT).image()]
    for i,im in enumerate(row): im=im.resize((160,160),0); big.paste(im,(i*165,990),im)
    save_preview(big,'blocks')
