"""Paints and models the five medieval chests: painted oak with iron straps, a round lid and a big lock."""
from grim import *
from props import *
import blocks, json, copy, os
from blocks import Sheet, Model, METAL, planks, bevel
from folders import text_file
KINDS={ # columns, rows, metal, sign, wood from dark to light, cloth
'copper':(9,4,'copper',VENUS,('3a2416','4b301d','5d3e26','6f4c30','82603e'),('3a0b09','521010','6e1614')),
'iron':(9,5,'iron',MARS,('2b2929','383535','464241','55504e','66605c'),('16202c','20303f','2c4255')),
'golden':(9,6,'gold',SUN,('3a0f0d','4c1512','5f1b17','74241d','8a3227'),('2a1606','43260c','613a14')),
'diamond':(11,6,'diamond',MOON,('152036','1d2c49','26395d','314973','40598a'),('260a26','3a123a','521d52')),
'emerald':(13,6,'emerald',MERCURY,('14281a','1b3724','23462e','2d583a','3b6c49'),('3a0b09','521010','6e1614'))}
def grain(a,seed,pal,ph=4,first=0,joints=True):
    """Boards of oak, stained in the colour of the chest."""
    n=noise(a.w,a.h,7,1.05,seed)*.6+noise(a.w,a.h,2.4,1.1,seed+1)*.4
    for y in range(a.h):
        r=random.Random(seed*13+(y+first)//ph); tone=(r.random()-.5)*.9; joint=r.randrange(4,a.w-3); k=(y+first)%ph
        for x in range(a.w):
            v=2+(n[y,x]-.5)*5.5+tone+(.7 if k==0 else 0)
            col=pal[int(np.clip(round(v),0,4))]
            if k==ph-1: col=lum(pal[0],.72)
            elif joints and x==joint: col=pal[0]
            a.px(x,y,col)
def model(kind):
    """The body, and the lid when it is closed."""
    cols,rows_,metal,sign,wood,cloth=KINDS[kind]; pal=[c(p) for p in wood]; m=METAL[metal]; lin=[c(p) for p in cloth]
    s=Sheet(); edge=lum(pal[0],.6)
    def strap(a,x,first=1):
        """A forged strap with a nail every few pixels."""
        for y in range(a.h):
            nail=y%4==first
            a.px(x,y,m[4] if nail else m[2]); a.px(x+1,y,m[2] if nail else m[1])
    def fittings(a,n=3):
        """Metal on the corners."""
        for i in range(n):
            for x,y in((i,0),(0,i),(a.w-1-i,0),(a.w-1,i),(i,a.h-1),(0,a.h-1-i),(a.w-1-i,a.h-1),(a.w-1,a.h-1-i)): a.px(x,y,m[3 if y<2 else 2 if x<a.w//2 else 1])
    def frame(a):
        for x in range(a.w): a.px(x,a.h-1,edge)
        for y in range(a.h): a.px(0,y,edge); a.px(a.w-1,y,edge)
    def body(a,seed=3,straps=(2,10)):
        grain(a,seed,pal); frame(a)
        for x in straps: strap(a,x)
        fittings(a,2)
    s.add('front',14,8,body); s.add('side',12,8,lambda a:body(a,7,())); s.add('back',14,8,lambda a:body(a,11))
    def border(a):
        for x in range(a.w):
            for y in range(a.h):
                if x in(0,a.w-1) or y in(0,a.h-1): a.px(x,y,pal[3 if (x+y)%5 else 2])
        for x in(2,3,10,11):
            for y in(0,a.h-1): a.px(x,y,m[2 if x in(2,10) else 1])
        fittings(a,2)
    def lining(a,k=1.0,seed=9):
        n=noise(a.w,a.h,2.5,2.5,seed)
        for y in range(a.h):
            for x in range(a.w): a.px(x,y,lum(lin[2 if n[y,x]>.5 else 1] if (x+y)%2 else lin[1 if n[y,x]>.4 else 0],k))
    s.add('rim',14,12,lambda a:(lining(a,.7,5),border(a)))
    s.add('under',14,12,lambda a:grain(a,21,[lum(p,.6) for p in pal]))
    s.add('lining',12,10,lining); s.add('wall',12,6,lambda a:lining(a,.8,4))
    def lidtop(a):
        """Seen from above, from the back to the front."""
        grain(a,17,pal,4,1)
        for y in range(a.h): a.px(0,y,edge); a.px(a.w-1,y,edge)
        for x in(2,10): strap(a,x,2)
    s.add('lid',14,16,lidtop)
    def low(a,seed):
        """The lowest board of the lid."""
        grain(a,seed,pal,4)
        for y in range(a.h): a.px(0,y,m[2]); a.px(a.w-1,y,m[1])
        for x in(1,a.w-2): a.px(x,a.h-1,m[1])
        for x in(2,10): a.px(x,0,m[2]); a.px(x+1,0,m[1]); a.px(x,1,m[4]); a.px(x+1,1,m[2])
    s.add('low',14,2,lambda a:low(a,23)); s.add('low_back',14,2,lambda a:low(a,25))
    def end(a):
        """The round ends of the lid, 5 high."""
        grain(a,19,pal,5,0,False)
        for y in range(a.h):
            for x in range(a.w):
                left=(3,1,1,0,0)[y]
                if x in(left,a.w-1-left): a.px(x,y,m[2 if x<6 else 1])
                elif y==0 and left<x<a.w-1-left: a.px(x,y,m[3])
        for x in range(a.w): a.px(x,a.h-1,m[1])
    s.add('end',12,5,end)
    def plate(a,shut):
        """The lock: a shield with a keyhole, and a red seal over it while it is locked."""
        for y in range(a.h):
            for x in range(a.w):
                edge=x in(0,a.w-1) or y in(0,a.h-1)
                a.px(x,y,m[4] if edge and x+y<3 else m[1] if edge and x+y>5 else m[3] if edge else m[2])
        for y in(1,2,3): a.px(1,y,c('0c0704')); a.px(2,y,c('0c0704'))
        if shut: a.px(1,1,c('d8281c')); a.px(2,1,c('a01a12')); a.px(1,2,c('a01a12')); a.px(2,2,c('7c120c'))
        a.clear(0,a.h-1); a.clear(a.w-1,a.h-1)
    s.add('lock',4,5,lambda a:plate(a,False)); s.add('locked',4,5,lambda a:plate(a,True))
    s.add('metal',4,4,lambda a:[a.px(x,y,m[3 if x+y<3 else 2 if x+y<5 else 1]) for x in range(4) for y in range(4)])
    s.add('hasp',2,4,lambda a:[a.px(x,y,m[4 if y==0 else 2 if x==1 or y==3 else 3]) for x in range(2) for y in range(4)])
    def body_model(locked):
        b=Model(s)
        b.box([1,1,2],[15,9,14],south='front',north='back',west='side',east='side',down='under')
        for x0,x1,z0,z1,u,v in((1,15,2,3,0,0),(1,15,13,14,0,11),(1,2,3,13,0,1),(14,15,3,13,13,1)): b.box([x0,8,z0],[x1,9,z1],up=('rim',u,v))
        b.box([2,3,3],[14,3.02,13],up='lining')
        # the inside of the four walls
        b.box([2,3,3],[14,9,3.02],south='wall'); b.box([2,3,12.98],[14,9,13],north='wall')
        b.box([2,3,3],[2.02,9,13],east=('wall',0,0)); b.box([13.98,3,3],[14,9,13],west=('wall',0,0))
        for x in(1,12.5):
            for z in(2.2,11.3): b.box([x,0,z],[x+2.5,1,z+2.5],side=('metal',0,0),down=('metal',1,1))
        b.box([6,3,14],[10,8,14.7],south='locked' if locked else 'lock',west=('metal',0,0,1,4),east=('metal',2,0,1,4),up=('metal',0,0,4,1),down=('metal',0,3,4,1))
        for x0,x1 in((.2,1),(15,15.8)): # rings to carry it
            b.box([x0,5.4,6],[x1,6.4,10],all=('metal',0,0)); b.box([x0,3.6,6],[x1,5.4,7],all=('metal',1,0)); b.box([x0,3.6,9],[x1,5.4,10],all=('metal',1,0)); b.box([x0,2.8,6],[x1,3.6,10],all=('metal',0,2,4,1))
        return b
    lid=Model(s)
    lid.box([1,9,2],[15,11,14],south='low',north='low_back',west=('end',0,3),east=('end',0,3),up=('lid',0,2),down='rim')
    lid.box([1,11,3],[15,12.6,13],south=('lid',0,13,14,2),north=('lid',0,1,14,2),west=('end',1,1,10,2),east=('end',1,1,10,2),up=('lid',0,3,14,10))
    lid.box([1,12.6,5],[15,13.7,11],south=('lid',0,11,14,1),north=('lid',0,4,14,1),west=('end',3,0,6,1),east=('end',3,0,6,1),up=('lid',0,5,14,6))
    lid.box([7,6.9,14.7],[9,10.6,15.2],south='hasp',west=('hasp',0,0,1,4),east=('hasp',1,0,1,4),up=('hasp',0,0,2,1),down=('hasp',0,3,2,1),north='hasp')
    lid.box([7,9.6,14],[9,10.6,14.7],up=('hasp',0,0,2,1),west=('hasp',0,0,1,1),east=('hasp',1,0,1,1))
    return s,body_model,lid
def both(kind,locked=False,angle=0):
    s,body,lid=model(kind); m=body(locked); out=Model(s); out.e=m.e+copy.deepcopy(lid.e); return s,out
# ---- the open chest on the table ----
import menus, pouch, letters
H=menus.H+6; TAG=(12,3,132,23)
def width(kind): return {9:232,11:240,13:276}[KINDS[kind][0]]
def places(kind):
    """Where the hollows, the inventory, the candle and the buttons are."""
    n,r=KINDS[kind][:2]; w=width(kind); return dict(slots=(w//2-9*n,30+(108-18*r)//2),inventory=w//2-81,candle=w//2-107,lock=(w-54,4),sort=(w-79,4))
PADLOCK=["...oooo...","..oHMMDo..",".oHo..oDo.",".oMo..oDo.","oooooooooo","oHMMMMMMDo","oMMMooMMDo","oMMMooMMDo","oMMMMoMMDo","oDDDDDDDDo",".oooooooo."]
OPEN=["...oooo...","..oHMMDo..",".oHo..oDo.",".oMo...o..",".oMo......","oooooooooo","oHMMMMMMDo","oMMMooMMDo","oMMMooMMDo","oMMMMoMMDo","oDDDDDDDDo",".oooooooo."]
def lock(kind,shut,hover):
    """The round button that locks and unlocks the chest."""
    k={'o':c('0a0604'),'H':c('f4dc98'),'M':c('d8a63e'),'D':c('8a5c1c')} if not shut else {'o':c('0a0604'),'H':c('ff9a80'),'M':c('c9281c'),'D':c('7c1712')}
    return button(kind,hover,PADLOCK if shut else OPEN,k)
SORT=["HHHHHHHHHH","MMMMMMMMMM","","HHHHHHH...","MMMMMMM...","","HHHH......","MMMM......"]
def button(kind,hover,rows,k):
    """A round button on the lid."""
    m=METAL[KINDS[kind][2]]; a=Art(23,23); fill=(c('0d0907'),c('17100b'),c('21180f')) if not hover else (c('24170c'),c('3a2613'),c('4a311a'))
    medallion(a,11.5,11.5,10.4,[lum(q,1.15) for q in m] if hover else m,fill); a.paste(12-(len(rows[0])+1)//2,11-len(rows)//2,rows,k); return a
def sort(kind,hover):
    """The round button that puts everything in order."""
    return button(kind,hover,SORT,{'H':c('f4dc98'),'M':c('d8a63e')})
def panel(kind):
    cols,n,metal,sign,wood,cloth=KINDS[kind]; pal=[c(p) for p in wood]; lin=[c(p) for p in cloth]; m=METAL[metal]
    W=width(kind); at=places(kind); x0,y0=at['slots']; w,h=18*cols,18*n; a=menus.table(W,H)
    L,R,T,B=x0-17,x0+w+17,25,146              # the body
    def shadow(x,y,k): 
        if 0<=x<W and 0<=y<H: a.px(x,y,c('000000'),k)
    for x in range(L+3,R+4):
        for k in range(3): shadow(x,B+k,.5-.13*k)
    for y in range(8,B):
        for k in range(3): shadow(R+k,y,.45-.12*k)
    straps=(x0+w//5-6,x0+w-w//5-2)
    def boards(x,y,ww,hh,seed,k=1.0,ph=8,up=False):
        b=Art(hh,ww) if up else Art(ww,hh); q=noise(b.w,b.h,18,1.2,seed)*.55+noise(b.w,b.h,5,1.05,seed+1)*.45
        for j in range(b.h):
            r=random.Random(seed*7+j//ph); tone=(r.random()-.5)*.8; joint=r.randrange(12,max(13,b.w-12))
            for i in range(b.w):
                v=2+(q[j,i]-.5)*6+tone+(.8 if j%ph==0 else 0); col=pal[int(np.clip(round(v),0,4))]
                if j%ph==ph-1 or i==joint: col=lum(pal[0],.6)
                b.px(i,j,lum(col,k))
        for j in range(b.h):
            for i in range(b.w): a.px(x+(j if up else i),y+(i if up else j),b.rgb[j,i])
    def strap(x,y,hh,k=1.0,first=3):
        for j in range(hh):
            for i in range(8):
                col=m[3] if i==0 else m[1] if i==7 else m[2]
                a.px(x+i,y+j,lum(col,k*.82))
            if j%12==first:
                for dx,dy,q in((3,0,4),(4,0,3),(3,1,3),(4,1,1)): a.px(x+dx,y+j+dy,lum(m[q],k))
        for j in range(hh): shadow(x+8,y+j,.4)
    # the lid lies open behind the body: we look at the inside of it
    boards(L+3,5,R-L-6,T-5,31+n,.62,7)
    for x in straps: strap(x,5,T-5,.7,6)
    for i in range(L+3,R-3):
        a.px(i,4,c('080503')); a.px(i,5,lum(m[3],.85)); a.px(i,6,lum(m[1],.85)); a.px(i,T-1,c('080503')); a.px(i,T-2,lum(pal[0],.45))
    for j in range(4,T):
        for i,q in((L+3,3),(L+4,1),(R-5,2),(R-4,1)): a.px(i,j,lum(m[q],.8) if 5<=j<T-1 else c('080503'))
        a.px(L+2,j,c('080503')); a.px(R-3,j,c('080503'))
    # the four walls, seen from above
    boards(L,T,R-L,14,41+n); boards(L,B-10,R-L,10,51+n); boards(L,T,14,B-T,61+n,1,7,True); boards(R-14,T,14,B-T,71+n,1,7,True)
    for x in straps: strap(x,T,14); strap(x,B-10,10)
    for i in range(L,R): a.px(i,T,lum(pal[4],1.2)); a.px(i,B-1,c('080503')); a.px(i,B-2,lum(pal[0],.6))
    for j in range(T,B): a.px(L,j,lum(pal[4],1.05)); a.px(R-1,j,c('080503')); a.px(R-2,j,lum(pal[0],.6))
    for x in straps:
        for i in range(8): a.px(x+i,T,m[4]); a.px(x+i,B-2,m[1])
    # inside: cloth, with a gilded edge
    il,ir,it,ib=x0-5,x0+w+5,min(y0-5,T+9),max(y0+h+5,B-9); ib=min(ib,B-6)
    it,ib=y0-5 if n==6 else T+10,y0+h+5 if n==6 else B-8
    f=noise(W,H,14,9,81+n); g=noise(W,H,2.4,2.2,82+n)
    for y in range(it,ib):
        for x in range(il,ir):
            v=1+(f[y,x]-.5)*2.6+(g[y,x]-.5)*1.2+.8*math.sin((x+y*.4)*.22+3*f[y,x])
            col=lin[int(np.clip(round(v),0,2))]
            if (x+y)%9==0 and (x-y)%9==0: col=lum(m[2],.75)
            a.px(x,y,lum(col,.9 if (x+y)%2 else 1))
    for x in range(il,ir): a.px(x,it,c('080503')); a.px(x,it+1,lum(lin[0],.5)); a.px(x,ib-1,lum(m[1],.9)); a.px(x,ib,c('080503'))
    for y in range(it,ib): a.px(il,y,c('080503')); a.px(il+1,y,lum(lin[0],.55)); a.px(ir-1,y,lum(m[1],.9)); a.px(ir,y,c('080503'))
    for k,col in enumerate((c('0c0704'),lum(m[2],.9))):
        e=k+1
        if n==6 and k==1: break
        for i in range(-e,w+e): a.px(x0+i,y0-e,col); a.px(x0+i,y0+h-1+e,lum(col,.7))
        for j in range(-e,h+e): a.px(x0-e,y0+j,col); a.px(x0+w-1+e,y0+j,lum(col,.7))
    hollow=(c('31241a')*.5+lin[1]*.5)
    for r in range(n):
        for k in range(cols): pouch.pocket(a,x0+k*18,y0+r*18,hollow)
    for x,y,fx,fy in((L,T,1,1),(R-1,T,0,1),(L,B-1,1,0),(R-1,B-1,0,0)): corner(a,x,y,fx,fy,12,m)
    # a label of parchment with the name
    x,y,ww,hh=TAG
    for i in range(ww):
        for k in range(2): a.px(x+i+1,y+hh+k,c('000000'),.45-.2*k)
    parchment(a,x,y,ww,hh,31+n)
    for i in range(ww): a.px(x+i,y,PARCH[0]); a.px(x+i,y+hh-1,lum(PARCH[0],.7))
    for j in range(hh): a.px(x,y+j,PARCH[0]); a.px(x+ww-1,y+j,lum(PARCH[0],.7))
    menus.initial_box(a,17,5)
    menus.inventory(a,at['inventory'],6); X=at['candle']; menus.stand(a,X,178,candle(46),WAX,13); menus.stand(a,X+197,213,pouch.COINS,pouch.GOLDEN,15)
    menus.light(a,[(X+3,170)],lambda q,z:z>147,lambda q,z:L<=q<R and 4<=z<B)
    return a
SHEET_AT={'copper':(0,0),'iron':(232,0),'golden':(464,0),'diamond':(696,0),'emerald':(0,234)}
def sheet():
    big=Image.new('RGBA',(1024,1024),(0,0,0,0))
    for i,k in enumerate(KINDS):
        big.paste(panel(k).image(),SHEET_AT[k])
        for j,(shut,hover) in enumerate(((False,False),(True,False),(False,True),(True,True))): big.paste(lock(k,shut,hover).image(),(276+j*23,234+i*23))
        for j in(0,1): big.paste(sort(k,j==1).image(),(276+(4+j)*23,234+i*23))
    return big
def export(root):
    """Writes the textures, the models, the blockstates and the sheet of the menus."""
    B='quinta:block/'
    def write(path,o):
        os.makedirs(os.path.dirname(root+path),exist_ok=True)
        with text_file(root+path+'.json') as f: json.dump(o,f,indent=1); f.write('\n')
    show={'gui':{'rotation':[30,225,0],'translation':[0,-.2,0],'scale':[.66]*3},'firstperson_righthand':{'rotation':[0,135,0],'translation':[0,0,0],'scale':[.4]*3}}
    for k in KINDS:
        s,body,lid=model(k); name=k+'_chest'; s.a.image().save(root+f'textures/block/{name}.png'); particle='minecraft:block/dark_oak_planks'
        def put(path,elements,display=None): write(path,{'parent':'minecraft:block/block','render_type':'minecraft:cutout','textures':{'particle':particle,'sheet':B+name},**({'display':display} if display else {}),'elements':elements})
        put('models/block/'+name,body(False).turned()); put('models/block/'+name+'_locked',body(True).turned()); put('models/block/'+name+'_lid',lid.turned())
        both_=both(k)[1]; put('models/item/'+name,both_.turned(),show)
        write('blockstates/'+name,{'variants':{f'facing={d},lid={str(l).lower()},locked={str(q).lower()}':{'model':B+name+('_lid' if l else '_locked' if q else ''),**({'y':y} if y else {})}
            for d,y in(('north',0),('east',90),('south',180),('west',270)) for l in(False,True) for q in(False,True)}})
    sheet().save(root+'textures/gui/chests.png')
if __name__=='__main__':
    from preview import render
    from folders import save_preview
    T=lambda a:np.asarray(a.image()).astype(float)
    big=Image.new('RGBA',(330*5,330*3),(120,140,160,255))
    for i,k in enumerate(KINDS):
        s,m=both(k); big.alpha_composite(render(m.e,{'#sheet':T(s.a)},yaw=30,pitch=25,scale=17),(i*330,0))
        s,body,lid=model(k); b=body(True)
        big.alpha_composite(render(b.e,{'#sheet':T(s.a)},yaw=-25,pitch=40,scale=15),(i*330,330))
        big.alpha_composite(render(lid.e,{'#sheet':T(s.a)},yaw=20,pitch=-30 if i%2 else 35,scale=15),(i*330,660))
    save_preview(big,'chests')
    from mock import put as item
    big=sheet(); out=Image.new('RGBA',(232*2+276+12,234*2+4),(40,40,46,255))
    for i,k in enumerate(('copper','iron','golden','diamond','emerald')):
        X,Y=SHEET_AT[k]; W=width(k); im=big.crop((X,Y,X+W,Y+H)); name=k.capitalize()+' Chest'; at=places(k)
        for j,row in enumerate(letters.INITIALS.get(name[0],[])):
            for q,p in enumerate(row):
                if p=='#': im.putpixel((20+q,8+j),(240,196,92,255))
        letters.write(lambda X,Y:im.putpixel((X,Y),(33,19,11,255)),39,11,name[1:])
        im.alpha_composite(lock(k,i%2==1,i==2).image(),at['lock']); im.alpha_composite(sort(k,i==1).image(),at['sort'])
        for q,(it,cnt) in enumerate((('iron_ingot',64),('oak_log',12),('coal',30),('ender_pearl',9),('bread',5),('diamond',3))): item(im,it,at['slots'][0]+1+q*18,at['slots'][1]+1,cnt)
        out.paste(im,((0,236,0,236,472)[i],(0,0,238,238,238)[i]))
    save_preview(out.resize((out.width*2,out.height*2),0),'chest_menus')
