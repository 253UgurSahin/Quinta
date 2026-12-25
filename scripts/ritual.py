"""Paints the grimoire with the rituals, their little pictures, the Servant of Bone and the Blood Moon."""
from grim import *
from props import *
import menus,letters,dark
from menus import at,whole
W,H=276,238
SX,SY,R0,R1,RM=202,64,53,42.5,14.5      # the star: middle, outer ring, the offerings and the middle hollow
ICONS=(24,42,20,21,9.6)                 # first round hollow, step to the right and down, size
def split(t): return [r.ljust(16,'.')[:16] for r in t.strip('\n').split('\n')]
PICTURES={
'soul_reaper':("""
................
..ooooooooooo...
.oRRRRRRRRRRro..
.oRroooooorRro..
.oRocCCCcorRro..
.oRoCWWWCorRro..
.oRoWkWkWorRro..
.oRoWWWWWorRro..
.oRocWkWcorRro..
.oRrocCcorrRro..
.oRrrooorrrRro..
.oRRRRRRRRRRro..
.orPPPPPPPPPpo..
.orpPpPpPpPppo..
..ooooooooooo...
................""",{'o':'140a12','R':'6b2f8f','r':'45205f','c':'1d7f88','C':'5fd4cc','W':'e4fff6','k':'0c2a30','P':'efe3bd','p':'b9a272'}),
'whispers':("""
................
.oooooooooooooo.
.oPPPpPPPPpPPPo.
.oPrPPPPPPPPPpo.
..oPrPPPkkkPPo..
..oPPrPkWWWkPo..
.oPpPrkWWWWWkPo.
.oPPPPkWkWkWkPo.
.oPPPrkWWkWWkPo.
..oPPPrkWWWkPo..
..oPPPPkWkWkPo..
.oPPRPRPkkkPPpo.
.oPPPRPPPPPrPPo.
.oPpRPRPPpPPPPo.
.oooooooooooooo.
................""",{'o':'3a2612','P':'e2d0a0','p':'c2aa74','r':'8a5a2c','R':'c3231d','k':'2a1a10','W':'fbf3da'}),
'servant':("""
.....oooooo.....
...ooHHHHhhoo...
..oHHHHHHHhhho..
..oHLHHHHHhhho..
.oHLHHHHHHhhhho.
.oHHHHHHHHhhhho.
.oooooooooooooo.
.oWWWWWWWWWwwvo.
.oWookWWkoowwvo.
.oWokrkWkrkowvo.
.oWWkkWkWkkwwvo.
..oWWWkkkWwwvo..
...owwwwwwwvo...
...oWoWoWowvo...
...owowowowvo...
....oooooooo....""",{'o':'100c0c','L':'e4e8ef','H':'9aa1ad','h':'5b616d','W':'e0d4ae','w':'bfae80','v':'8a764c','k':'160d08','r':'e0261c'}),
'pale_horse':("""
....oo..........
...oWoo.o.......
...oWWoomo.o....
..oWWWWmmmom....
..oWWWWWmmmm....
.oWWokWWWmmmo...
.oWWkrkWWwmmo...
.oWWWkWWWwwmmo..
oWWWWWWWwwwmmo..
oWWWWooWwwwvmo..
oWkWoo.oWwwvmo..
oWWoo...oWwvmo..
.oWo.....oWwvo..
..o......oWwwvo.
.........oWwwwvo
..........ooooo.""",{'o':'17110d','W':'ece2c4','w':'c9ba90','v':'94815a','m':'3a3140','k':'1a100a','r':'63d8cf'}),
'return':("""
....oooooooo....
...oGGGGGGggo...
..oLGGGGGGGggo..
..oLGkGGGkGGgo..
..oLGkGkGkGGgo..
..oLGGGkGGGGgo..
..oLkGGGGGkGgo..
..oLkGkkkGkGgo..
..oLGkkkkkGGgo..
..oLGkkkkkGGgo..
..oLGGkGkGGGgo..
..oLGGGGGGGGgo..
.eoLGGGGGGGGgoe.
eEeEGGeGGEGgeEeE
.eEeEeEeEeEeEee.
................""",{'o':'14131a','L':'aab0b8','G':'7f858f','g':'565b66','k':'241f2c','e':'2f5a22','E':'5d9a35'}),
'vampire':("""
o..............o
oo............oo
obo...o..o...obo
obbo.obooBo.obbo
oBbbooBbbBoobbBo
oBbbboBbbBobbbBo
oBBbbbrbbrbbbBBo
oBbBbbbbbbbbBbBo
oBobBbWbbWbBboBo
oo.obbWbbWbbo.oo
o...oobbbboo...o
......obbo......
.......oo.......
.......rr.......
......rRRr......
.......rr.......""",{'o':'0d0a10','b':'4a3d57','B':'2d2438','r':'d8231f','R':'ff7a5c','W':'f4ecd2'}),
'evil_eye':("""
.......r........
..r....r....r...
...r.......r....
.....oooooo.....
...ooWWPPWWoo...
..oWWWPPPPWWWo..
.oWWWPPkkPPWWwo.
oWWrWPPkkPPWrWwo
.oWWrPPkkPPrWwo.
..oWWWPPPPWWwo..
...ooWWPPWwoo...
.....oooooo.....
...r.......r....
..r....r....r...
.......r........
................""",{'o':'140b14','W':'e9dfd0','w':'b9a99a','P':'8a3fd0','k':'0c0510','r':'b3261e'}),
'pact':("""
...oooooooo.....
.oosSSSSSSsoo...
osSSsssssSSSsoo.
oSsooooooosSSSwo
oso.......oosWwo
oo.........oWwo.
..........oWwo..
.........oWwo...
........oWwo....
.......oBbo.....
......oWwo......
.....oWwo.......
....oWwo........
...oBbo.........
..oWwo..........
..ooo...........""",{'o':'120d0c','S':'e6eaf0','s':'8d94a1','W':'9c6f42','w':'5d3d22','B':'d8ae5a','b':'7a5726'}),
'racing_sun':("""
.......y........
..y....y....m...
...y..ooo..m....
.....oYYmo......
....oYYYmmo.....
...oYYYymmMo....
..oYYYYymmmMo...
yyoYYYYymmMMo.mm
..oYYYYymmmMo...
...oYYYymMmo....
....oYYymmo.....
.....oYYmo......
...y..ooo..m....
..y....m....m...
.......m........
................""",{'o':'3a2208','Y':'ffd34d','y':'f0a52c','m':'c6cbe0','M':'8e95b4'}),
'storm':("""
.....oooo.......
...ooCCCLoo.....
..oCCCCCCCLoo...
.oCCCCCCCCCCLo..
oCCcCCCcCCCCCCo.
occcccccccCcCCco
.ocddccddccddco.
..oooooYYoooooo.
..b...oYYo...b..
.b...oYYo...b...
....oYYYYo......
.b...ooYo...b...
b.....oYo..b....
.....oYo........
..b..oo....b....
.b........b.....""",{'o':'15151d','L':'b3b8c6','C':'868c9c','c':'5c6172','d':'3c4050','Y':'ffe67a','b':'4f86c6'}),
}
SMALL={
'soul':("""
....c....
...cL....
..cLLc...
.cLWWLc..
.cWWWWLc.
cLkWkWLc.
cLkWkWLc.
.cGWWLGc.
..c.cc.c.""",{'c':'1d5a63','G':'3fa6a6','L':'7fdcd0','W':'dcfff2','k':'123038'}),
'candle':("""
....y....
...yYy...
...oYo...
....k....
...WWw...
...WWw...
...WWw...
.iIWWwIi.
..iiiii..""",{'y':'f28a1e','o':'f28a1e','Y':'ffe67a','k':'1a0f08','W':'efe3bd','w':'c2ad78','I':'8b909a','i':'43464d'}),
'quint':("""
....g....
....G....
...gGg...
.ggGWGgg.
gGGWWWGGg
.ggGWGgg.
...gGg...
....G....
....g....""",{'g':'3a7a17','G':'6cc128','W':'d6ff86'}),
'blood':("""
.........
.oo...oo.
oRRo.oRRo
oRWRoRRRo
oRRRRRRro
.oRRRRro.
..oRRro..
...oro...
....o....""",{'o':'3c0808','R':'c3231d','r':'861310','W':'ff9a86'}),
}
def icon(name):
    if name=='dark_core': return dark.dark_core()
    if name=='blood_moon': return moon_icon()
    rows,pal=PICTURES[name]; a=Art(16,16); a.paste(0,0,split(rows),{k:c(v) for k,v in pal.items()}); return a
def small(name):
    rows,pal=SMALL[name]; a=Art(9,9); a.paste(0,0,rows.strip('\n').split('\n'),{k:c(v) for k,v in pal.items()}); return a
def moon_icon():
    a=Art(16,16); pal=[c('ff8a5e'),c('e8412c'),c('c0211f'),c('8c1319'),c('520a12')]; n=noise(16,16,3,3,12)
    for y in range(16):
        for x in range(16):
            d=math.hypot(x+.5-8,y+.5-7)
            if d<6.6: a.px(x,y,c('1c0407') if d>5.8 else pal[int(np.clip((x+y-15)/6+2+(n[y,x]-.5)*2.4,0,4))])
    for x,y0,y1 in((5,12,14),(8,13,15),(11,12,13)):
        for y in range(y0,y1+1): a.px(x,y,c('b01a1c') if y<y1 else c('6d0f14'))
    return a
NAMES=('dark_core','soul_reaper','servant','pale_horse','return','vampire','evil_eye','whispers','pact','racing_sun','storm','blood_moon')

def book():
    a=menus.table(W,H); x0,y0,x1,y1=4,4,271,147
    for k in range(3): a.rect(x0+1,y1+1+k,x1-x0+1,1,c('000000'),.5-.13*k)
    n=noise(x1-x0+1,y1-y0+1,3,3,5)
    for y in range(y0,y1+1):
        for x in range(x0,x1+1): a.px(x,y,[c('1b1013'),c('221417'),c('2a191c')][int(np.clip(n[y-y0,x-x0]*3.2,0,2))])
    for x in range(x0,x1+1): a.px(x,y0,c('54343a')); a.px(x,y1,c('0d0608'))
    for y in range(y0,y1+1): a.px(x0,y,c('54343a')); a.px(x1,y,c('0d0608'))
    for k,col in enumerate(('6b5330','9c8050','7c6138')):
        for y in range(8,143+k): a.px(9-k,y,c(col)); a.px(266+k,y,c(col))
        for x in range(9-k,267+k): a.px(x,143+k,c(col))
    parchment(a,10,7,127,136,91,'right'); parchment(a,139,7,127,136,17,'left')
    for y in range(6,146): a.px(137,y,c('2a1a0d')); a.px(138,y,c('3b2614'))
    for fx,fy,x,y in((1,1,x0,y0),(0,1,x1,y0),(1,0,x0,y1),(0,0,x1,y1)): corner(a,x,y,fx,fy,12,IRON)
    return a
def drops(a,seed,places):
    """Old stains of blood."""
    r=random.Random(seed)
    for x,y,s in places:
        for j in range(-s-1,s+2):
            for i in range(-s-1,s+2):
                d=math.hypot(i,j)+r.random()*.9
                if d<s+.3: a.px(x+i,y+j,c('5a100c'),.62 if d<s-.6 else .4)
        for _ in range(s+1): a.px(x+r.randint(-2*s-1,2*s+1),y+r.randint(-2*s-1,2*s+1),c('5a100c'),.5)
def star(a):
    ink=Pen(a,INK,3); faint=Pen(a,FADED,4,.75); red=Pen(a,BLOOD,5,.95)
    ink.circle(SX,SY,R0); ink.circle(SX,SY,R0-1.7,.55); faint.circle(SX,SY,R0-9.6,.55)
    for i in range(60):
        if i%12: x,y=at(R0-2.6,i*6); X,Y=at(R0-(4.6 if i%3 else 6.4),i*6); faint.line(SX+x-.5,SY+y-.5,SX+X-.5,SY+Y-.5)
    pts=[at(R1,i*72) for i in range(5)]
    for i in range(5):
        p,q=pts[i],pts[(i+2)%5]
        red.line(SX+p[0]-.5,SY+p[1]-.5,SX+q[0]-.5,SY+q[1]-.5,.95); red.line(SX+p[0]+.5,SY+p[1]-.5,SX+q[0]+.5,SY+q[1]-.5,.55)
    ink.circle(SX,SY,RM+4,.8)
    for i,s in enumerate((ZODIAC[7],ZODIAC[9],ZODIAC[4],ZODIAC[3],ZODIAC[0])):     # the signs of dark things between the points
        x,y=at(36.2,i*72+36); ink.rows(round(SX+x-3.5),round(SY+y-3.5),s,.95)
    for p in pts: x,y=whole(p); medallion(a,SX+x,SY+y,9.6,IRON)
    medallion(a,SX,SY,RM,IRON,(c('1d0808'),c('33100e'),c('481714')))
def bones(a,x,y):
    """Two crossed bones in ink."""
    ink=Pen(a,INK,8,.9)
    for s in(1,-1):
        for i in range(-4,5): ink.dot(x+i,y+s*round(i*.55)); ink.dot(x+i,y+1+s*round(i*.55),.55)
        for e in(-1,1): ink.dot(x+e*5,y+s*e*2-1); ink.dot(x+e*5,y+s*e*2+2); ink.dot(x+e*6,y+s*e*2)
def panel():
    a=book(); ink=Pen(a,INK,51); faint=Pen(a,FADED,52,.75); red=Pen(a,BLOOD,53,.9)
    menus.initial_box(a,15,10)
    x0,y0,dx,dy,r=ICONS
    for i in range(12): medallion(a,x0+i%6*dx,y0+i//6*dy,r,IRON,(c('150a0a'),c('2a1210'),c('3c1a16')))
    faint.line(17,76,130,76,.8)
    for x in range(-4,5): red.dot(74+x,76+(abs(x)-4 if abs(x)<4 else 0),.9)
    for x in range(-2,3): red.dot(74+x,76+2-abs(x),.8)
    faint.line(17,116,130,116,.5)
    star(a); drops(a,4,((252,18,2),(147,108,1),(257,112,1),(20,136,1)))
    menus.inventory(a,57,10)
    menus.stand(a,10,177,candle(50),WAX,13); menus.stand(a,30,195,candle(32),WAX,13)
    menus.stand(a,236,204,SKULL,BONE,18); a.paste(240,180,candle(30)[:25],WAX)
    menus.light(a,FLAMES2,lambda X,Y:Y>149 or Y<4 or X<4 or X>271,lambda X,Y:7<=Y<=143)
    return a
FLAMES2=[(13,169),(33,187),(243,172)]

# ---- the Servant of Bone, 64 x 32 ----
def servant(eyes=False):
    a=Art(64,32); b=[c('5e5138'),c('8d7c58'),c('b3a27a'),c('d2c49c'),c('e8ddbd')]; dk=c('1a1110'); r=random.Random(6)
    cloth=[c('2a0a0c'),c('3e0f10'),c('541615'),c('6b1f1a')]
    if eyes:
        for x in(10,13): a.px(x,12,c('ff5a3c')); a.px(x,13,c('c01c14'))
        return a
    def box(u,v,w,h,d,f):
        """f(side,x,y) gives the colour. Sides: top, bottom, right, front, left and back."""
        for side,(X,Y,sw,sh) in dict(top=(u+d,v,w,d),bottom=(u+d+w,v,w,d),right=(u,v+d,d,h),front=(u+d,v+d,w,h),left=(u+d+w,v+d,d,h),back=(u+2*d+w,v+d,w,h)).items():
            for y in range(sh):
                for x in range(sw):
                    q=f(side,x,y,sw,sh)
                    if q is not None: a.px(X+x,Y+y,q*(.94+.1*r.random()))
    face=("33444433","34444443","34444443","31144113","2dd33dd2","2dd3kdd2","13322331","1w1w1w11".replace('w','4'))
    def head(s,x,y,w,h):
        if s=='front': ch=face[y][x]; return dk if ch in'dk' else b[int(ch)]
        if s=='bottom': return b[0]
        if s in('right','left') and y>5: return b[1] if (x>3)==(s=='left') or y==6 else dk
        return b[min(4,3+(s=='top')-(y>4)-(x in(0,w-1)))]
    box(0,0,8,8,8,head)
    edge=noise(40,12,2,2,9)
    def hood(s,x,y,w,h):
        fold=cloth[int(np.clip(1+(x*3+y)%5/3+(y<2),0,3))]
        if s=='top': return cloth[2 if (x+y)%5 else 1]
        if s=='bottom': return None
        if s=='front': return fold if y<1 or (y<2 and x in(0,1,6,7)) or x in(0,7) and y<7 else None
        return fold if y<7+(edge[1,x+(8 if s=='back' else 0)]>.45) else None
    box(32,0,8,8,8,hood)
    def body(s,x,y,w,h):
        if s=='top': return b[3]
        if s=='bottom': return b[1]
        cape=cloth[int(np.clip(1+(x*2+y//3)%3*.8,0,3))]
        if s=='back': return cape if y<9+(edge[3,x*2]>.4)+(edge[4,x*2]>.6) else (b[2] if x in(3,4) else None) if y<10 else (b[2] if 0<x<7 else None)
        if s in('right','left'):
            if (x>1)==(s=='left'): return cape if y<9 else None
            return (b[3] if y%2==0 else dk) if y<7 else None if y<9 else b[1]
        if y==0: return cloth[3] if x in(0,1,6,7) else b[4]
        if y<7:
            if x in(3,4): return b[3 if x==3 else 2]
            return (b[4 if x<3 else 3] if y%2==1 else dk)
        if y<9: return b[3 if x==3 else 2] if x in(3,4) else None
        if y==9: return BRONZE[2+(x in(3,4))]
        return cloth[1+(x+y)%2] if 1<x<6 and (y==10 or x!=2) else b[2]
    box(16,16,8,12,4,body)
    def limb(s,x,y,w,h,arm):
        if s in('top','bottom'): return b[3 if s=='top' else 1]
        if arm and y in(8,9): return BRONZE[3 if y==8 and x==0 else 2]
        k=3-(x==w-1)-(s=='back')+(y in(0,5,h-1))-(y==6); return b[max(0,min(4,k))]
    box(40,16,2,12,2,lambda *q:limb(*q,True)); box(0,16,2,12,2,lambda *q:limb(*q,False))
    return a
# ---- the sky ----
def moon():
    """A swollen red moon with a halo, 64 x 64."""
    n=64; a=Art(n,n); seas=noise(n,n,5,4,31)*.65+noise(n,n,2.3,2.3,32)*.35; pal=[c('ffb08a'),c('f4664a'),c('d63a30'),c('b02425'),c('86161c'),c('5a0c14')]
    for y in range(n):
        for x in range(n):
            d=math.hypot(x+.5-n/2,y+.5-n/2)
            if d<=12.4:
                k=1.2+(d/12.4)**3*1.8+(seas[y,x]-.42)*5.2+(x+y-n)/22; a.px(x,y,pal[int(np.clip(k,0,5))])
            elif d<31: a.rgb[y,x]=c('b3141a'); a.a[y,x]=(.46*(1-(d-12.4)/18.6)**2)
    return a
def glowing_circle():
    """The drawing on the floor in white, with a soft glow around the lines. The game gives it a colour."""
    import more
    s=more.circle().a; n=48; a=Art(n,n)
    for y in range(n):
        for x in range(n):
            near=max((s[j,i]*(.34 if abs(i-x)+abs(j-y)==1 else .18) for j in range(max(0,y-1),min(n,y+2)) for i in range(max(0,x-1),min(n,x+2)) if (i,j)!=(x,y)),default=0)
            v=max(s[y,x],near)
            if v>0: a.rgb[y,x]=c('ffffff'); a.a[y,x]=v
    return a
def effect(name):
    a=Art(18,18); p=icon(name)
    for y in range(16):
        for x in range(16):
            if p.a[y,x]: a.px(x+1,y+1,p.rgb[y,x]); a.a[y+1,x+1]=p.a[y,x]
    return a
def export(out):
    import os
    for d in('mob_effect','entity','environment'): os.makedirs(out+'textures/'+d,exist_ok=True)
    for n in('vampire','evil_eye'): effect(n).image().save(out+f'textures/mob_effect/{n}.png')
    servant().image().save(out+'textures/entity/servant_of_bone.png'); servant(True).image().save(out+'textures/entity/servant_of_bone_eyes.png')
    glowing_circle().image().save(out+'textures/entity/circle_glow.png'); moon().image().save(out+'textures/environment/blood_moon.png')
if __name__=='__main__':
    from folders import save_preview
    from PIL import Image as I
    import mock,magic
    im=panel().image(); INKC,REDC,GOLDC=(33,19,11,255),(124,23,18,255),(240,196,92,255)
    magic.initial(im,18,13,'S'); magic.gothic(im,37,16,'ervant of Bone',INKC)
    x0,y0,dx,dy,r=ICONS
    for i,n in enumerate(NAMES): p=icon(n).image(); im.alpha_composite(p,(x0+i%6*dx-8,y0+i//6*dy-8))
    p=icon('servant').image(); im.alpha_composite(p,(SX-8,SY-8))
    for i,n in enumerate(('iron_sword','iron_helmet','bone_block_side','string','leather')): x,y=whole(at(R1,i*72)); mock.put(im,n,SX+x-8,SY+y-8)
    for k,t in enumerate(('A skeleton rises to','serve you. It fights at','your side, and bones','make it well again.')): mock.text(im,17,80+k*9,t,INKC)
    for i,(n,t) in enumerate((('soul','20'),('quint','20,000'),('candle','4 / 6'),('blood','4'))):
        x,y=17+i%2*50,120+i//2*11; im.alpha_composite(small(n).image(),(x,y)); mock.text(im,x+12,y+1,t,REDC if n=='candle' else INKC)
    b=magic.button(104,19).image(); im.alpha_composite(b,(150,121)); t='Begin'; magic.gothic(im,202-letters.width(t)//2,126,t,GOLDC)
    im.alpha_composite(magic.seal().image(),(36,152))
    s=2; pic=I.new('RGB',(W*s+20+480,H*s+20),(90,90,96)); im=im.resize((W*s,H*s),0); pic.paste(im,(10,10),im)
    x=W*s+20
    for i,n in enumerate(NAMES): p=icon(n).image().resize((80,80),0); pic.paste(p,(x+i%6*80,10+i//6*92),p)
    p=servant().image().resize((64*5,32*5),0); pic.paste((60,60,70),(x,200,x+320,360)); pic.paste(p,(x,200),p)
    p=moon().image().resize((128,128),0); pic.paste((8,8,20),(x+330,200,x+458,328)); pic.paste(p,(x+330,200),p)
    p=glowing_circle().image().resize((96,96),0); pic.paste((30,20,20),(x,370,x+96,466)); pic.paste(p,(x,370),p)
    for i,n in enumerate(SMALL): p=small(n).image().resize((54,54),0); pic.paste(p,(x+110+i*60,380),p)
    save_preview(pic,'ritual')
