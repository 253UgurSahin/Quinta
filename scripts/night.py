"""Paints what version 0.8.0 adds: those who come at night, what they carry, the coffins, and what helps the Light Collectors."""
from blocks import *
from props import SKULL
from more import flames
from folders import text_file
SOULS={'y':c('eafffb'),'Y':c('8ff0e6'),'o':c('3cb8c0'),'r':c('1c5f78')}
IRONS,GOLDS=METAL['iron'],METAL['gold']
RED=[c('3a0508'),c('5c0a0e'),c('86131a'),c('b3232a'),c('dc4a48')]
BLACK=[c('0b090d'),c('151118'),c('201a25'),c('2d2533'),c('3e3446')]
# ---- people: a sheet of 128 x 64, with the boxes of client/DarkModel.java ----
class Skin(Art):
    def __init__(s,seed): Art.__init__(s,128,64); s.r=random.Random(seed)
    def box(s,u,v,w,h,d,f):
        """f(side,x,y,w,h) gives the colour or None. The sides are top, bottom, right, front, left and back."""
        for side,(X,Y,sw,sh) in dict(top=(u+d,v,w,d),bottom=(u+d+w,v,w,d),right=(u,v+d,d,h),front=(u+d,v+d,w,h),left=(u+d+w,v+d,d,h),back=(u+2*d+w,v+d,w,h)).items():
            for y in range(sh):
                for x in range(sw):
                    q=f(side,x,y,sw,sh)
                    if q is not None: s.px(X+x,Y+y,q*(.95+.08*s.r.random()))
def folds(pal,seed,sx=1.6):
    """Cloth that hangs down."""
    n=noise(64,40,sx,9,seed); at={'right':0,'front':12,'left':26,'back':38,'top':50,'bottom':50}
    return lambda side,x,y,k=0: pal[int(np.clip(n[y%40,(at[side]+x)%64]*5-.6+k,0,4))]
def ragged(seed,low,high):
    r=random.Random(seed); ends=[r.randint(low,high) for _ in range(64)]
    return lambda side,x: ends[({'right':0,'front':12,'left':26,'back':38}.get(side,0)+x)%64]
def pixels(a,x,y,rows,look):
    for j,row in enumerate(rows):
        for i,ch in enumerate(row):
            if ch in look: a.px(x+i,y+j,look[ch])
def glowing(points):
    a=Art(128,64)
    for x,y,col in points: a.px(x,y,c(col))
    return a
def trader(eyes=False):
    """A robe of the colour of the night with gold on its edges, and nothing under the hood but two eyes."""
    if eyes: return glowing([(x,y,q) for x0 in(9,13) for x,y,q in((x0,12,'ffe9a0'),(x0+1,12,'ffc24a'))])
    a=Skin(3); N=[c('140f22'),c('1e1733'),c('2b2148'),c('3b2f61'),c('54447f')]; robe=folds(N,4); G=GOLDS
    a.box(0,0,8,8,8,lambda s,x,y,w,h:c('07050a') if s in('front','bottom') else N[0])
    def hood(s,x,y,w,h):
        if s=='bottom': return None
        if s=='front':
            if 0<x<w-1 and 1<y: return None
            return G[3] if (y==1 and 0<x<w-1) or (x in(0,w-1) and y>1 and y%3) else robe(s,x,y,1)
        if s in('right','left') and x==(w-1 if s=='right' else 0): return G[2]
        return robe(s,x,y,1 if s=='top' else 0)
    a.box(64,0,9,10,9,hood); a.box(100,0,4,4,4,lambda s,x,y,w,h:robe(s,x,y,1))
    def body(s,x,y,w,h):
        if s=='front' and x in(3,4) and y<9: return G[3 if x==3 else 1] if y%3!=2 else N[0]
        if y in(9,10) and s not in('top','bottom'): return G[4 if s=='front' and x in(3,4) else 2] if y==9 else c('4a2414')
        return robe(s,x,y)
    a.box(16,16,8,12,4,body)
    def arm(s,x,y,w,h):
        if s=='bottom': return c('3b2a1c')
        if s!='top' and y>9: return [c('6b4a2e'),c('4f3520')][y-10]
        if s!='top' and y in(8,9): return G[3 if y==8 else 1]
        return robe(s,x,y,1 if s=='top' else 0)
    a.box(40,16,4,12,4,arm); a.box(0,16,4,12,4,lambda s,x,y,w,h:c('241810') if y<9 else c('3d2817'))
    end=ragged(5,10,12)
    def skirt(s,x,y,w,h):
        if s in('top','bottom'): return N[1] if s=='top' else None
        if y>=end(s,x): return None
        star=(x*7+y*3+len(s))%31==0 and y>2
        return G[4] if star else G[2] if y==9 else robe(s,x,y)
    a.box(64,32,10,12,6,skirt)
    L=[c('2f1c10'),c('452a17'),c('5c3a20'),c('77502e'),c('946a40')]; hide=folds(L,8,2.5)
    def pack(s,x,y,w,h):
        if s=='back':
            if x in(2,7): return L[0] if y!=5 else G[3]
            if y==4: return L[0]
        if s=='top': return L[1]
        return hide(s,x,y,.3 if y<4 else 0)
    a.box(0,34,10,11,6,pack)
    R=[c('5a1616'),c('7a2320'),c('9c3a30'),c('b8564a'),c('cf7a68')]
    def roll(s,x,y,w,h):
        if s in('right','left'): return R[4] if (x+y)%3==0 else R[1]
        return L[1] if x in(3,8) else R[2+(x//2+y)%2]
    a.box(0,52,12,4,4,roll)
    return a
def nosferatu(eyes=False):
    """Bald, grey and hungry."""
    if eyes: return glowing([(9,12,'ff3b22'),(10,12,'ffb070'),(13,12,'ffb070'),(14,12,'ff3b22')])
    a=Skin(11); S=[c('4c4f44'),c('6b6f5f'),c('8a8e7a'),c('a5a992'),c('bfc2a9')]; skin=folds(S,6,2.6); coat=folds(BLACK,9); dark=c('1c1a18')
    face=("33444433","34444443","23344332","21122112","1kk22kk1","2k1331k2","23kkkk32","12f11f21")
    def head(s,x,y,w,h):
        if s=='front': ch=face[y][x]; return dark if ch=='k' else BONES[4] if ch=='f' else S[int(ch)]
        if s=='bottom': return S[0]
        if s in('right','left') and y>5: return S[1]
        # veins on the bald head
        if (s=='top' and (x*2+y*3)%11==0) or (s in('right','left') and y<4 and (x+y*2)%7==0): return c('6a5560')
        return skin(s,x,y,1.2 if s=='top' else .5)
    a.box(0,0,8,8,8,head)
    def body(s,x,y,w,h):
        if s=='front' and x in(3,4) and y<11: return c('b8b09a') if x==3 and y<5 else c('85806f') if y<5 else BLACK[0] if y%3 else GOLDS[2]
        if s=='front' and y<3 and x in(2,5): return RED[1]
        return coat(s,x,y,.7 if y==0 else 0)
    a.box(16,16,8,12,4,body)
    a.box(40,16,3,12,4,lambda s,x,y,w,h:S[1] if s=='bottom' else skin(s,x,y) if y>9 and s!='top' else RED[1] if y==9 and s!='top' else coat(s,x,y))
    torn=ragged(13,7,11)
    a.box(0,16,4,12,4,lambda s,x,y,w,h:coat(s,x,y,-.4) if s in('top',) or y<torn(s,x) else skin(s,x,y,-.8))
    def claw(s,x,y,w,h):
        if s=='bottom': return None
        if s=='top': return S[1]
        if x%2==(0 if w==4 else 1) and y>0: return None
        return skin(s,x,y) if y<1 else BONES[3 if y<2 else 1 if y<3 else 4]
    a.box(64,0,3,4,4,claw)
    def ear(s,x,y,w,h):
        if s in('front','back'):
            if (y==0 and x!=(0 if s=='front' else 2)) or (y==1 and x==(2 if s=='front' else 0)): return None
            return c('7d5a58') if s=='front' and x==1 and y>1 else S[3 if y<3 else 2]
        return S[2]
    a.box(80,0,3,6,1,ear); a.box(90,0,2,3,2,lambda s,x,y,w,h:S[3] if s=='front' and y<2 else S[1] if s!='top' else S[2])
    return a
def gravekeeper(eyes=False):
    """A skull under a hood of rotten cloth, with iron and moss on it."""
    if eyes: return glowing([(x,y,q) for x0 in(9,13) for x,y,q in((x0,12,'dffff8'),(x0+1,12,'54e0d8'),(x0,13,'2b9aa8'),(x0+1,13,'2b9aa8'))])
    a=Skin(21); C=[c('14170f'),c('1f241a'),c('2d3326'),c('3e4635'),c('56604a')]; cloth=folds(C,12); b=[c('5e5138'),c('8d7c58'),c('b3a27a'),c('d2c49c'),c('e8ddbd')]; dk=c('0f0a08')
    face=("33444433","34444443","34444443","31144113","1dd33dd1","1dd3kdd1","13322331","4k4k4k41")
    def head(s,x,y,w,h):
        if s=='front': ch=face[y][x]; return dk if ch in'dk' else b[int(ch)]
        return b[1] if s=='bottom' else b[2+(x+y)%2]
    a.box(0,0,8,8,8,head)
    def hood(s,x,y,w,h):
        if s=='bottom': return None
        if s=='front': return cloth(s,x,y,1) if y<2 or x in(0,w-1) else None
        if s!='top' and (x*5+y*3)%17==0: return c('4e7a2c')
        return cloth(s,x,y,.8 if s=='top' else 0)
    a.box(64,0,9,10,9,hood); a.box(100,0,4,4,4,lambda s,x,y,w,h:cloth(s,x,y,.5))
    def body(s,x,y,w,h):
        if s=='front' and 1<x<6 and y<8: return dk if y%2==0 and x not in(3,4) else b[3 if x<4 else 2]
        if y in(8,9) and s not in('top','bottom'): return IRONS[(3 if (x+y)%2 else 1)]
        return cloth(s,x,y)
    a.box(16,16,8,12,4,body)
    def arm(s,x,y,w,h):
        if s!='top' and y>9 or s=='bottom': return b[3 if (x+y)%3 else 1]
        if s!='top' and 6<y<10: return IRONS[3 if y==7 else 0 if (x==1 and y==8) else 2 if y==8 else 1]
        return cloth(s,x,y)
    a.box(40,16,4,12,4,arm); a.box(0,16,4,12,4,lambda s,x,y,w,h:cloth(s,x,y,-.5) if y<8 else IRONS[1+(y==8)+(x==0)])
    end=ragged(22,6,11)
    def skirt(s,x,y,w,h):
        if s in('top','bottom'): return C[1] if s=='top' else None
        if y>=end(s,x): return None
        return c('4e7a2c') if (x*5+y*7)%29==0 else cloth(s,x,y,-.3 if y>6 else 0)
    a.box(64,32,11,11,7,skirt)
    def shoulders(s,x,y,w,h):
        if s=='bottom': return IRONS[0]
        mid=5<x<13 and s in('top','front','back')
        if mid: return cloth('front' if s=='top' else s,x,y,.6) if s!='front' or y<2 or x not in(8,9,10) else b[3]
        if s=='top': return IRONS[4] if (x in(2,16) and y in(2,3)) else IRONS[2+(x+y)%2]
        return IRONS[3 if y==0 else 0 if y==3 else 4 if y==1 and x%4==1 else 2]
    a.box(0,34,19,4,6,shoulders)
    return a
def countess(eyes=False):
    """Pale, with black hair, a crown and a dress of blood."""
    if eyes: return glowing([(9,12,'ff5a4a'),(10,12,'ff1f2a'),(13,12,'ff1f2a'),(14,12,'ff5a4a')])
    a=Skin(31); S=[c('8c7a80'),c('b8a5a6'),c('d8c8c5'),c('ece0da'),c('fbf4ee')]; H=[c('0a070d'),c('130e18'),c('1e1724'),c('2c2334'),c('40354a')]
    hair=folds(H,33,1.2); dress=folds(RED,35); black=folds(BLACK,37); G=GOLDS
    face=("hhhhhhhh","h333333h","33344333","3hh33hh3","2ee33ee2","33344333","333rr333","1333333f")
    def head(s,x,y,w,h):
        if s=='front': ch=face[y][x]; return H[1] if ch=='h' else c('2a0a12') if ch=='e' else RED[3] if ch=='r' else S[2 if ch=='f' else int(ch)]
        return S[1] if s=='bottom' else hair(s,x,y)
    a.box(0,0,8,8,8,head)
    fall=ragged(38,13,17)
    def locks(s,x,y,w,h):
        if s=='bottom': return None
        if s=='front': return hair(s,x,y,.5) if y<2 and x not in(4,) or x in(0,w-1) and y<11 else None
        if s in('right','left') and (x>5 if s=='right' else x<3) and y>8: return None
        return hair(s,x,y,.6 if s=='top' or y<2 else 0) if s=='top' or y<fall(s,x) else None
    a.box(64,0,9,17,9,locks)
    def crown(s,x,y,w,h):
        if s in('top','bottom'): return None
        if y==0: return G[4] if x%4==0 else None
        if y==1: return G[3] if x%4!=2 else None
        return c('ff4a4a') if x%4==0 else G[2+(x%2)]
    a.box(0,34,9,3,9,crown)
    def body(s,x,y,w,h):
        if s=='front':
            if y<3 and 1<x<6: return S[3 if y<2 else 2] if (x,y)!=(4,2) else RED[4]
            if y in(3,): return G[3]
            if x in(3,4): return BLACK[0] if y%2 else G[2]
        if y==10 and s not in('top','bottom'): return G[3 if x%2 else 2]
        return black(s,x,y,.3) if s=='back' or x in(0,w-1) else dress(s,x,y)
    a.box(16,16,8,12,4,body)
    def arm(s,x,y,w,h):
        if s=='bottom' or s!='top' and y>9: return S[3 if y==10 else 2] if s!='bottom' else RED[2]
        if s!='top' and y in(1,8): return G[2]
        return dress(s,x,y,.4) if s=='top' or y<2 else black(s,x,y)
    a.box(40,16,3,12,4,arm); a.box(0,16,4,12,4,lambda s,x,y,w,h:black(s,x,y))
    def skirt(s,x,y,w,h):
        if s in('top','bottom'): return RED[1] if s=='top' else None
        if y==h-1: return G[3 if x%2 else 1]
        if s=='front' and abs(x-5.5)<1.2+y*.24: return black(s,x,y,.6) if (x+y)%5 else RED[2]
        return dress(s,x,y,-.3 if y>8 else .2)
    a.box(64,32,12,12,9,skirt)
    def collar(s,x,y,w,h):
        if s not in('front','back'): return G[2]
        top=abs(x-5.5)<2 and y<2
        return None if top else G[3] if y==0 or (y==2 and abs(x-5.5)<2) else (dress(s,x,y,1) if s=='front' else black(s,x,y))
    a.box(0,48,12,7,1,collar)
    return a
MOBS={'night_trader':trader,'nosferatu':nosferatu,'gravekeeper':gravekeeper,'blood_countess':countess}
# ---- items ----
def drawn(text,look):
    a=Art(16,16)
    for y,row in enumerate(text.strip('\n').split('\n')):
        for x,ch in enumerate(row):
            if ch in look: a.px(x,y,look[ch])
    return a
SCYTHE="""
....ooooooo.....
..ooWWHHHHHoo...
.oWWHHMMMMMHHoo.
oWHMMooooooMMboo
oWMoo.....rogGGo
oMo.......obGbo.
oo.......owwoo..
........oWwo....
.......oWwo.....
......orro......
.....oWro.......
....oWwo........
...oWwo.........
..oWwo..........
.oGbo...........
.ooo............"""
def scythe():
    return drawn(SCYTHE,{'o':c('0e0b10'),'W':c('e6fbf6'),'H':c('9fc4c4'),'M':c('55787c'),'w':c('4a3222'),'r':c('7a1a17'),'b':BRONZE[1],'g':BRONZE[2],'G':BRONZE[4]})
CHALICE="""
................
...oooooooooo...
..oGgRRRRRRgGo..
..ogRrRrRRrRgo..
..oGgggggggGbo..
..oGGrGGrGGgbo..
...oGGgggggbo...
...oWGrGGrgbo...
....oGGgggbo....
.....ooGgoo.....
......oGbo......
......oRro......
......oGbo......
.....oGGgbo.....
....oGGgggbo....
....oooooooo...."""
def chalice():
    return drawn(CHALICE,{'o':c('1f0d08'),'W':GOLDS[4],'G':GOLDS[3],'g':GOLDS[2],'b':GOLDS[1],'R':c('d3202a'),'r':c('7a0c16')})
GLASS={'sun':[c('fffbe0'),c('ffe27a'),c('ffc03a'),c('e08a1e'),c('8f4a10')],'moon':[c('f4f0ff'),c('c9c4f0'),c('9a90d8'),c('6656a8'),c('352b62')],'far':[c('e6fff6'),c('8ff0d4'),c('3cc09c'),c('1c7f74'),c('0c4147')]}
def lens(kind):
    """Coloured glass in a ring of gold, with its sign in the middle."""
    a=Art(16,16); medallion(a,8,8,7.4,BRONZE,(GLASS[kind][4],)*3); g=GLASS[kind]
    for y in range(16):
        for x in range(16):
            dx,dy=x+.5-8,y+.5-8; d=math.hypot(dx,dy)
            if d<5.3: a.px(x,y,g[int(np.clip(1.9+(dx+dy)/4.4+(d>4.3)*.8,0,4))])
    if kind=='sun':
        for x in range(16):
            for y in range(16):
                d=math.hypot(x+.5-8,y+.5-8)
                if d<2: a.px(x,y,g[0])
        for x,y in((8,4),(7,11),(4,7),(11,8),(5,5),(10,10),(10,5),(5,10)): a.px(x,y,g[0])
    elif kind=='moon':
        for x in range(16):
            for y in range(16):
                if math.hypot(x+.5-8,y+.5-8)<3.6 and math.hypot(x+.5-9.7,y+.5-7)>3.1: a.px(x,y,g[0])
    else:
        for x in range(16):
            for y in range(16):
                dx,dy=abs(x+.5-8),abs(y+.5-8)
                if dx/4.2+dy/2.6<1: a.px(x,y,g[0])
        for x,y in((7,7),(8,7),(7,8),(8,8)): a.px(x,y,g[4])
    a.px(5,4,c('ffffff'),.8); a.px(4,5,c('ffffff'),.8)
    return a
ITEMS={'reapers_scythe':scythe,'blood_chalice':chalice,**{k+'_lens':(lambda k=k:lens(k)) for k in GLASS}}
# ---- blocks ----
def glass_disc(kind):
    """The lens in the basin of a collector, seen from above. The middle is open, so the water shows through it."""
    a=Art(16,16); g=GLASS[kind]
    for y in range(16):
        for x in range(16):
            dx,dy=x+.5-8,y+.5-8; d=math.hypot(dx,dy)
            if 4.7<d<6: a.px(x,y,GOLDS[int(np.clip(2.4-(dx+dy)/4,0,4))])
            elif d<=4.7 and (d>3.6 or (kind=='sun' and (x+y)%4==0) or (kind=='moon' and math.hypot(dx-1.4,dy+.8)>3) or (kind=='far' and (d<1.5 or 2.4<d<3.1))): a.px(x,y,g[1 if dx+dy<0 else 2])
    for i in range(16):
        for k in(7,8):
            for x,y in((i,k),(k,i)):
                if math.hypot(x+.5-8,y+.5-8)>=5.8 and 1<i<14: a.px(x,y,GOLDS[2 if k==7 else 1])
    return a
def vessel(filled):
    """A big jar in a frame of bronze, with room for a lot of Quint."""
    s=Sheet(); m=Model(s); G=BRONZE
    def foot(a): mottle(a,STONE,3); bevel(a); [a.px(x,1,G[3]) for x in range(0,a.w,2)] if a.w>12 else None
    def metal(a):
        for y in range(a.h):
            for x in range(a.w): a.px(x,y,G[4 if y==0 and x%4==0 else 3 if y==0 or x==0 else 1 if y==a.h-1 or x==a.w-1 else 2])
    def pane(a):
        for y in range(a.h):
            for x in range(a.w):
                if x in(0,a.w-1) or y in(0,a.h-1): a.px(x,y,c('b9d8d0') if x==0 or y==0 else c('6f938f'))
        for x,y in((2,2),(2,3),(3,2),(2,4),(8,6),(8,7)): a.px(x,y,c('e8fbf6'))
    def lid(a):
        for y in range(a.h):
            for x in range(a.w):
                e=min(x,y,a.w-1-x,a.h-1-y); a.px(x,y,G[(3 if x+y<a.w-1 else 1) if e in(0,2) else 2])
    s.add('foot',14,3,foot); s.add('post',1,10,metal); s.add('pane',11,10,pane); s.add('rim',12,1,metal); s.add('lid',12,12,lid); s.add('knob',4,2,metal)
    s.add('floor',14,14,lambda a:mottle(a,PALE,9)); s.add('sign',5,5,lambda a:pixels(a,0,0,('..o..','.oYo.','oYWGo','.oGo.','..o..'),{'o':G[1],'Y':QP[4],'W':QP[5],'G':QP[3]})); s.add('neck',8,1,metal)
    m.box([1,0,1],[15,2,15],side='foot',up='floor',down='floor')
    m.box([2,2,2],[14,3,14],side='rim',up=('lid',0,0),down='lid')
    m.box([2.5,3,2.5],[13.5,13,13.5],side='pane')
    for x in(2,13):
        for z in(2,13): m.box([x,3,z],[x+1,13,z+1],side='post')
    if filled: m.box([3,3,3],[13,3+filled*2.4,13],None,True,side=('#quint',3,1),up=('#quint',3,1))
    m.box([2,13,2],[14,14,14],side='rim',up='lid',down='lid'); m.box([4,14,4],[12,15,12],side='neck',up=('lid',2,2)); m.box([6,15,6],[10,16,10],side=('knob',0,0,4,1),up=('lid',4,4))
    m.box([5.5,6,14.05],[10.5,11,14.05],south='sign')
    return s,m
def soul_collector(lit):
    """A cage on a foot of dark stone. The fire in it burns without any warmth."""
    s=Sheet(); m=Model(s); I=IRONS
    def bar(a):
        for y in range(a.h):
            for x in range(a.w): a.px(x,y,I[2 if (x+y)%3 else 1] if a.w<3 else I[3 if y==0 else 1])
    def plate(a):
        for y in range(a.h):
            for x in range(a.w):
                e=min(x,y,a.w-1-x,a.h-1-y); a.px(x,y,I[(3 if x+y<a.w else 1) if e==0 else 1 if (x*3+y*5)%7 else 0])
    def bone(a):
        for y in range(a.h):
            for x in range(a.w): a.px(x,y,BONES[int(np.clip(3-y*.7+(x+y)%2,0,4))])
    def skull(a): pixels(a,0,0,(".WWWw.","WWWWWw","WkWWkw","WkWWkw","WWkWWw",".kWkW."),{'W':BONES[4],'w':BONES[2],'k':c('0c2a30')})
    s.add('base',12,2,lambda a:(bricks(a,12,3,1,2),bevel(a))); s.add('floor',12,12,lambda a:mottle(a,STONE,7)); s.add('step',10,2,lambda a:(mottle(a,PALE,5),bevel(a))); s.add('bar',1,8,bar); s.add('hoop',10,1,bar); s.add('plate',10,10,plate)
    s.add('bone',4,1,bone); s.add('skull',6,6,skull); s.add('ash',10,10,lambda a:mottle(a,[c('16202a'),c('1f2c36'),c('2a3b46'),c('365060'),c('4a6c7a')],4))
    m.box([2,0,2],[14,2,14],side='base',up='floor',down='floor'); m.box([3,2,3],[13,4,13],side='step',up='ash')
    for i in(3,7.5,12):
        for a,b in(((i,3),(i,12)) if i in(3,12) else ((i,3),(i,12),(3,i),(12,i))): m.box([a,4,b],[a+1,12,b+1],all=('bar',0,0),up=None,down=None)
    m.box([2.8,7.5,2.8],[13.2,8.5,13.2],side='hoop')
    m.box([3,12,3],[13,13,13],side='hoop',up='plate',down='plate'); m.box([5,13,5],[11,14,11],side=('hoop',0,0,6,1),up=('plate',2,2)); m.box([7,14,7],[9,15,9],side=('hoop',0,0,2,1),up=('plate',4,4))
    m.box([5,1,14.05],[11,7,14.05],south='skull')
    if lit:
        for angle in(45,-45): m.box([4.6,4,8],[11.4,11.6,8],{'origin':[8,4,8],'axis':'y','angle':angle},True,False,north=('#flame',0,0,7,9),south=('#flame',0,0,7,9))
    return s,m
COFFINS={'gravekeeper':([c('1f2322'),c('2e3432'),c('3f4744'),c('545d58'),c('6e7871')],IRONS,c('54e0d8')),'countess':([c('1c0f16'),c('2c1620'),c('3e202c'),c('54303c'),c('704654')],GOLDS,c('ff3a40'))}
def coffin(kind,is_open):
    """Two blocks long, with the head at the front. Open, the lid leans against its side."""
    S,M,gem=COFFINS[kind]; s=Sheet(128); m=Model(s)
    def side(a):
        mottle(a,S,8,3,2); bevel(a,1.3,.6)
        for x in range(a.w):
            if x%8 in(0,7): a.px(x,a.h//2,S[0])
            if 1<x%8<6 and a.h>8: a.px(x,2,S[0]); a.px(x,a.h-2,S[4]); 
        if a.h>8:
            for x0 in range(0,a.w,8):
                for y in range(3,a.h-2): a.px(x0+1,y,S[0]); a.px(x0+6,y,S[4])
                pixels(a,x0+2,4,(".##.","####","#..#",".##."),{'#':S[3] if kind=='gravekeeper' else M[2]})
    def lid(a):
        mottle(a,S,19,3,3); bevel(a,1.35,.6)
        for y in range(a.h):
            for x in range(a.w):
                e=min(x,y,a.w-1-x,a.h-1-y)
                if e==0: a.px(x,y,M[3 if x==0 or y==0 else 1])
                elif e==2: a.px(x,y,S[0])
        # a long cross, with a skull or a rose where the face is (the head lies at the bottom of the picture)
        for y in range(5,18): a.px(6,y,M[3]); a.px(7,y,M[1])
        for x in range(3,11): a.px(x,14,M[3]); a.px(x,15,M[1])
        if kind=='gravekeeper': pixels(a,3,19,(".WWWWWw.","WWWWWWWw","WkkWWkkw","WkgWWgkw","WWWkkWWw",".WkWWkw.",".WkWkWw."),{'W':BONES[3],'w':BONES[1],'k':c('0c0c0e'),'g':gem})
        else: pixels(a,3,19,("..rRRr..",".rRrrRr.","rRrWRrRr","rRrRrrRr",".rRRRRr.","..rrrr..","...gg..."),{'r':RED[2],'R':RED[4],'W':c('ff9a90'),'g':c('3f7a2c')})
    def inside(a):
        for y in range(a.h):
            for x in range(a.w): a.px(x,y,(RED if kind=='countess' else [c('120f0c'),c('1c1712'),c('2a2219'),c('362c20'),c('443828')])[int(np.clip(1+(x*3+y*2)%5/2.5+(noise(1,1,1,1,x*31+y)[0,0]-.5),0,4))])
        for y in range(a.h-9,a.h-3): 
            for x in range(3,a.w-3): a.px(x,y,lum(RED[2],.9+.12*((x+y)%3)) if kind=='countess' else c('5a4c36'))
    s.add('side',30,9,side); s.add('end',14,9,side); s.add('foot',32,2,lambda a:(mottle(a,STONE,5),bevel(a))); s.add('floor',32,2,lambda a:mottle(a,STONE,6)); s.add('lid',14,30,lid); s.add('edge',30,3,lambda a:(mottle(a,S,3),bevel(a)))
    s.add('inside',14,30,inside); s.add('base',16,32,lambda a:mottle(a,S,13)); s.add('gem',4,4,lambda a:(medallion(a,2,2,2,M,(gem,)*3)))
    m.box([0,0,-16],[16,2,16],north=('foot',0,0),south=('foot',0,0),west=('foot',0,0),east=('foot',0,0),up='base',down='base')
    m.box([1,2,-15],[15,11,15],south='end',north='end',west='side',east='side',up='inside' if is_open else None)
    m.box([6,5,15.05],[10,9,15.05],south='gem')
    if is_open:
        # the walls stick out above what is inside
        m.box([1,11,-15],[2,12,15],west=('edge',0,0),east=('edge',0,0),up=('lid',0,0,1,30)); m.box([14,11,-15],[15,12,15],west=('edge',0,0),east=('edge',0,0),up=('lid',13,0,1,30))
        m.box([2,11,14],[14,12,15],south=('edge',0,0),north=('edge',0,0),up=('edge',0,0)); m.box([2,11,-15],[14,12,-14],south=('edge',0,0),north=('edge',0,0),up=('edge',0,0))
        m.box([13,12,-14],[27,14,16],{'origin':[14,12,0],'axis':'z','angle':-45},south=('edge',0,0,14,2),north=('edge',0,0,14,2),west=('edge',0,0,30,2),east=('edge',0,0,30,2),up='lid',down='base')
    else: m.box([1,11,-15],[15,14,15],south=('edge',0,0),north=('edge',0,0),west='edge',east='edge',up='lid')
    return s,m
def export(root):
    from PIL import Image as I
    os.makedirs(root+'textures/entity',exist_ok=True)
    def write(path,o):
        with text_file(root+path+'.json') as f: json.dump(o,f,indent=1); f.write('\n')
    for name,paint in MOBS.items(): paint().image().save(root+f'textures/entity/{name}.png'); paint(True).image().save(root+f'textures/entity/{name}_eyes.png')
    B='quinta:block/'
    for name,paint in ITEMS.items(): paint().image().save(root+f'textures/item/{name}.png'); write('models/item/'+name,{'parent':'minecraft:item/generated','textures':{'layer0':'quinta:item/'+name}})
    # the scythe is as long as the one who carries it
    write('models/item/reapers_scythe',{'parent':'minecraft:item/handheld','textures':{'layer0':'quinta:item/reapers_scythe'},'display':{
        'thirdperson_righthand':{'rotation':[0,-90,55],'translation':[0,7,1],'scale':[1.7,1.7,1]},'thirdperson_lefthand':{'rotation':[0,90,-55],'translation':[0,7,1],'scale':[1.7,1.7,1]},
        'firstperson_righthand':{'rotation':[0,-90,25],'translation':[1.13,4.2,1.13],'scale':[.95,.95,.8]},'firstperson_lefthand':{'rotation':[0,90,-25],'translation':[1.13,4.2,1.13],'scale':[.95,.95,.8]}}})
    fires=[f.image() for f in flames(SOULS)]; im=I.new('RGBA',(16,16*len(fires)))
    for i,f in enumerate(fires): im.paste(f,(0,16*i))
    im.save(root+'textures/block/soul_flame.png'); json.dump({'animation':{'frametime':2}},text_file(root+'textures/block/soul_flame.png.mcmeta'))
    show=lambda scale,down:{'gui':{'rotation':[30,225,0],'translation':[0,-down,0],'scale':[scale]*3},'firstperson_righthand':{'rotation':[0,135,0],'translation':[0,0,0],'scale':[.4]*3}}
    def model(name,m,particle,display=None,**textures):
        write('models/block/'+name,{'parent':'minecraft:block/block','render_type':'minecraft:cutout','textures':{'particle':'minecraft:block/'+particle,**{k:B+v for k,v in textures.items()}},**({'display':display} if display else {}),'elements':m.turned()})
    turn=lambda name,y=0:{'model':B+name,**({'y':y} if y else {})}; SIDE=(('north',0),('east',90),('south',180),('west',270)); states={}
    for k in range(5): s,m=vessel(k); model(f'quint_vessel_{k}',m,'glass',show(.62,.5),sheet='quint_vessel',quint='quint')
    s.a.image().save(root+'textures/block/quint_vessel.png'); states['quint_vessel']={'filled=%d'%k:turn(f'quint_vessel_{k}') for k in range(5)}; write('models/item/quint_vessel',{'parent':B+'quint_vessel_3'})
    for lit in(False,True): s,m=soul_collector(lit); model('soul_collector'+('_lit' if lit else ''),m,'iron_block',show(.68,.5),sheet='soul_collector',flame='soul_flame')
    s.a.image().save(root+'textures/block/soul_collector.png'); states['soul_collector']={f'lit={str(l).lower()}':turn('soul_collector'+('_lit' if l else '')) for l in(False,True)}; write('models/item/soul_collector',{'parent':B+'soul_collector_lit'})
    states['ancient_coffin']={}
    for kind in COFFINS:
        for o in(False,True):
            name=f'{kind}_coffin'+('_open' if o else ''); s,m=coffin(kind,o); model(name,m,'deepslate_bricks',sheet=f'{kind}_coffin')
            for d,y in SIDE:
                for main in('false','true'): states['ancient_coffin'][f'facing={d},main={main},open={str(o).lower()},sleeper={kind}']=turn(name,y)
        s.a.image().save(root+f'textures/block/{kind}_coffin.png')
    for n,v in states.items(): write('blockstates/'+n,{'variants':v})
    # a lens lies on the water in the basin of a collector
    for kind in GLASS:
        glass_disc(kind).image().save(root+f'textures/block/{kind}_lens.png')
        write(f'models/block/{kind}_lens_in_place',{'parent':'minecraft:block/block','ambientocclusion':False,'render_type':'minecraft:cutout','textures':{'particle':B+kind+'_lens','lens':B+kind+'_lens'},
            'elements':[{'from':[0,15.2,0],'to':[16,15.2,16],'forge_data':{'block_light':9,'sky_light':9},'shade':False,'faces':{f:{'uv':[0,0,16,16],'texture':'#lens'} for f in('up','down')}}]})
if __name__=='__main__':
    from preview import render
    from folders import save_preview
    T=lambda a:np.asarray(a.image()).astype(float); base={'#quint':T(quint(True)[0]),'#flame':T(flames(SOULS)[0]),'#stars':T(stars()[2])}
    # the parts of client/DarkModel.java: where the box is, its size, its place on the sheet, and where and how it is turned
    limbs=lambda w:[((-4,-8,-4),(8,8,8),(0,0)),((-4,0,-2),(8,12,4),(16,16)),((-4-w,0,-2),(w,12,4),(40,16)),((4,0,-2),(w,12,4),(40,16)),((-3.9,12,-2),(4,12,4),(0,16)),((-.1,12,-2),(4,12,4),(0,16))]
    hood=[((-4.5,-8.8,-4.6),(9,10,9),(64,0)),((-2,-9,4),(4,4,4),(100,0),('x',-28,(0,-7,4)))]
    MODELS={'night_trader':limbs(4)+hood+[((-5,.5,2.2),(10,11,6),(0,34)),((-6,-3.5,3.2),(12,4,4),(0,52)),((-5,11.5,-3),(10,12,6),(64,32))],
        'nosferatu':limbs(3)+[((-7,12,-2),(3,4,4),(64,0)),((4,12,-2),(3,4,4),(64,0)),((-7,-8,0),(3,6,1),(80,0),('z',-20,(-4,-3,0))),((4,-8,0),(3,6,1),(80,0),('z',20,(4,-3,0))),((-1,-4,-6),(2,3,2),(90,0))],
        'gravekeeper':limbs(4)+hood+[((-9.5,-1,-3),(19,4,6),(0,34)),((-5.5,11.5,-3.5),(11,11,7),(64,32))],
        'blood_countess':limbs(3)+[((-4.5,-8.6,-4.2),(9,17,9),(64,0)),((-4.5,-11,-4.5),(9,3,9),(0,34)),((-6,-6,2.4),(12,7,1),(0,48),('x',-20,(0,0,2.4))),((-6,11.5,-4.5),(12,12,9),(64,32))]}
    def person(name):
        out=[]
        for (x,y,z),(w,h,d),(u,v),*turned in MODELS[name]:
            f=lambda X,Y,W,H,t:{'uv':[X/8,Y/8*1,(X+W)/8,(Y+H)/8],'texture':t}
            e={'from':[8+x,24-y-h,8-z-d],'to':[8+x+w,24-y,8-z],'faces':{'south':f(u+d,v+d,w,h,'#skin'),'west':f(u,v+d,d,h,'#skin'),'east':f(u+d+w,v+d,d,h,'#skin'),'north':f(u+2*d+w,v+d,w,h,'#skin'),'up':f(u+d,v,w,d,'#skin'),'down':f(u+d+w,v,w,d,'#skin')}}
            if turned: axis,angle,(X,Y,Z)=turned[0]; e['rotation']={'axis':axis,'angle':angle if axis=='x' else -angle,'origin':[8+X,24-Y,8-Z]}
            out.append(e)
        return out
    big=Image.new('RGBA',(1320,1500),(92,104,124,255))
    for i,name in enumerate(MOBS):
        skin=np.zeros((128,128,4)); skin[:64]=T(MOBS[name]()); e=T(MOBS[name](True)); skin[:64][e[...,3]>0]=e[e[...,3]>0]
        for k,yaw in enumerate((25,205)): big.alpha_composite(render(person(name),{'#skin':skin},yaw=yaw,pitch=8,scale=7,size=(165,330),at=(8,16,8)),(i*330+k*165,0))
    for i,paint in enumerate(ITEMS.values()): bg=Image.new('RGBA',(16,16),(139,139,139,255)); bg.alpha_composite(paint().image()); big.paste(bg.resize((192,192),0),(i*200,340)); big.paste(bg.resize((32,32),0),(i*200,535))
    for i,(s,m) in enumerate((vessel(0),vessel(2),soul_collector(False),soul_collector(True))): big.alpha_composite(render(m.e,{**base,'#sheet':T(s.a)},scale=13),(i*330,580))
    for i,(kind,o) in enumerate(((k,o) for k in COFFINS for o in(False,True))): s,m=coffin(kind,o); big.alpha_composite(render(m.e,{**base,'#sheet':T(s.a)},yaw=40,pitch=35,scale=9,at=(8,6,0)),(i*330,900))
    s,m=collector(2)
    for i,kind in enumerate(GLASS):
        lens_=[{'from':[0,15.2,0],'to':[16,15.2,16],'shade':False,'faces':{'up':{'uv':[0,0,16,16],'texture':'#lens'}}}]
        big.alpha_composite(render(m.e+lens_,{**base,'#sheet':T(s.a),'#lens':T(glass_disc(kind))},pitch=40,scale=12,size=(330,270)),(i*330,1230))
    save_preview(big,'night')
