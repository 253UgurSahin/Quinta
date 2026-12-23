"""Paints the five pouches: the item and the open pouch on the table."""
from grim import *
from props import *
from blocks import METAL
import menus
from folders import text_file
W,H=menus.W2,menus.H+6      # a little higher than the others, for six rows
KINDS={ # rows, metal, sign, leather from dark to light
'copper':(2,'copper',VENUS,('2a160d','3d2114','52301d','6b4128','8a5836')),
'iron':(3,'iron',MARS,('16171a','222327','2f3036','40424a','585b64')),
'golden':(4,'gold',SUN,('2b0a0a','431010','5e1715','7c221c','9e3a2b')),
'diamond':(5,'diamond',MOON,('0b1322','121e37','1a2c4e','26406a','39598a')),
'emerald':(6,'emerald',MERCURY,('0a1b10','102d1a','184226','245a35','36784a'))}
CX=116; TAG=(12,3,132,23); CLASP=(184,14); FLAMES3=[(12,170)]
ROPE=[c('3a2814'),c('8c6f42'),c('b8985d'),c('d8be86')]
def half(y):
    """Half the width of the open pouch at this height."""
    if y<=22: return 95-5*(y-4)/18
    if y<=42: return 90+21*math.sin(math.pi/2*(y-22)/20)
    if y<=122: return 111
    return 111-24*(1-math.sqrt(max(0,1-((y-122)/22)**2)))
def silhouette():
    m=np.zeros((H,W),bool)
    for y in range(3,144):
        for x in range(W):
            ruffle=5+1.7*math.sin(x/4.3)+1.2*math.sin(x/9.1+1)
            m[y,x]=abs(x+.5-CX)<half(y) and y>=ruffle
    return m
def depth(m,n):
    """How many pixels each spot lies from the edge, up to n."""
    d=np.zeros(m.shape,int); cur=m.copy()
    for k in range(1,n+1):
        d[cur]=k; p=np.pad(cur,1); cur=cur&p[:-2,1:-1]&p[2:,1:-1]&p[1:-1,:-2]&p[1:-1,2:]
    return d
def pocket(a,x,y,lining):
    """A hollow like the ones in the wood, but lined with the pouch's own cloth."""
    well(a,x,y); a.rect(x+1,y+2,16,15,lining); a.rect(x+1,y+1,16,1,lum(lining,.68))
def rope(a,x,y0,y1):
    for y in range(y0,y1):
        for i in range(-1,4): a.px(x+i,y,c('0c0704') if i in(-1,3) else ROPE[1+(y+i)%3])
def tassel(a,x,y,m):
    """A metal bead with a frayed end."""
    for j,row in enumerate(("..ooo..",".oHMDo.","oHHMDDo","oHMMDDo",".oMDDo.","..ooo..",".oababo.","oabababo","oabababo","oababab.","o.b.a.b.")):
        for i,ch in enumerate(row):
            if ch!='.': a.px(x-2+i,y+j,{'o':c('0c0704'),'H':m[4],'M':m[2],'D':m[1],'a':ROPE[2],'b':ROPE[1]}[ch])
COINS="""
......ooooo.......
.....oYYYYYo......
....oYyyyyyYo.....
....oyYYYYYyo.....
....oDyyyyyDo.....
...oooDDDDDoo.....
..oYYYYoooooo.....
.oYyyyyYoYYYYo....
.oyYYYYyYyyyyYo...
.oDyyyyDyYYYYyo...
..oDDDDoDyyyyDo...
...ooooo.oDDDo....
..........ooo.....""".strip('\n').split('\n')
GOLDEN={'o':c('2a1a08'),'Y':c('f4dc98'),'y':c('d8a63e'),'D':c('8a5c1c')}
def panel(kind):
    n,metal,sign,pal=KINDS[kind]; pal=[c(p) for p in pal]; m=METAL[metal]
    a=menus.table(W,H); s=silhouette(); d=depth(s,9)
    for y in range(H-3):
        for x in range(W-2):
            if s[y,x] and not s[min(H-1,y+3),x+2]: a.px(x+2,y+3,c('000000'),.42)
    big=noise(W,H,22,16,3); fine=noise(W,H,2.6,2,4)
    for y in range(3,144):
        fold=1.5 if y<20 else max(0,1.5*(1-(y-20)/34))
        for x in range(W):
            if not s[y,x]: continue
            v=2+(big[y,x]-.5)*1.7+(fine[y,x]-.5)*1.1+fold*math.sin(x*.42+1.5*math.sin(x*.11))-(x-CX)/220-(y-74)/110
            if y in(19,20,25,26): v-=.9
            if d[y,x]==1: col=lum(pal[0],.45)
            elif d[y,x]==2: col=pal[4] if (x<CX and y<126) or y<9 else pal[0]
            else: col=pal[int(np.clip(round(v),0,4))]
            a.px(x,y,col)
    # embroidery that disappears behind the hollows
    thread=lum(m[2],.8); gold=Pen(a,thread,6,.8); dim=Pen(a,lum(m[1],1.05),7,.75); cy=84
    gold.circle(CX,cy,50.5); dim.circle(CX,cy,48.5,.6); gold.circle(CX,cy,40)
    for i,z in enumerate(ZODIAC): x,y=menus.at(44.4,i*30+15); gold.rows(round(CX+x-3.5),round(cy+y-3.5),z,.9)
    pts=[menus.at(39,k) for k in range(0,360,30)]
    for i in range(12): p,q=pts[i],pts[(i+5)%12]; dim.line(CX+p[0]-.5,cy+p[1]-.5,CX+q[0]-.5,cy+q[1]-.5,.5)
    # stitches along the edge
    for y in range(44,144):
        for x in range(W):
            if d[y,x]==6 and ((x if y>132 else y)%5)<3:
                a.px(x,y+1,lum(pal[0],.6),.8); a.px(x,y,ROPE[3] if (x+y)%2 else ROPE[2])
    # the drawstring
    for x in range(CX-89,CX+89):
        for y in(20,24): a.px(x,y,c('0c0704'),.8)
        for y in(21,22,23): a.px(x,y,ROPE[1+(x+y)%3])
    for x in(20,210):
        rope(a,x,24,58 if x<CX else 66); tassel(a,x,58 if x<CX else 66,m)
        for j in range(5):
            for i in range(7):
                e=min(i,6-i,j,4-j)
                if (i,j) not in((0,0),(6,0),(0,4),(6,4)): a.px(x-2+i,20+j,c('0c0704') if e==0 else ROPE[3 if j<2 else 2])
    # slots
    top=30+(108-18*n)//2; lining=(c('31241a')*.55+pal[1]*.45)
    x0,y0,w,h=34,top,162,18*n
    for k,col in enumerate((c('0c0704'),m[1],m[3],c('0c0704'))):
        e=k+1
        for i in range(-e,w+e): a.px(x0+i,y0-e,col); a.px(x0+i,y0+h-1+e,lum(col,.7))
        for j in range(-e,h+e): a.px(x0-e,y0+j,col); a.px(x0+w-1+e,y0+j,lum(col,.7))
    for r in range(n):
        for k in range(9): pocket(a,x0+k*18,y0+r*18,lining)
    # clasp with the sign of the metal
    X,Y=CLASP; medallion(a,X,Y,10.4,m,(c('0d0907'),c('17100b'),c('21180f')))
    for j,row in enumerate(sign):
        for i,ch in enumerate(row):
            if ch=='#': a.px(X-3+i,Y-3+j,m[4 if j<2 else 3])
    # a label of parchment with the name
    x,y,w,h=TAG
    for i in range(w):
        for k in range(2): a.px(x+i+1,y+h+k,c('000000'),.45-.2*k)
    parchment(a,x,y,w,h,31+n)
    for i in range(w): a.px(x+i,y,PARCH[0]); a.px(x+i,y+h-1,lum(PARCH[0],.7))
    for j in range(h): a.px(x,y+j,PARCH[0]); a.px(x+w-1,y+j,lum(PARCH[0],.7))
    for i,j in((0,0),(w-1,0),(0,h-1),(w-1,h-1)): a.px(x+i,y+j,lum(pal[1],.9))
    menus.initial_box(a,17,5)
    menus.inventory(a,34,6); menus.stand(a,9,178,candle(46),WAX,13); menus.stand(a,206,213,COINS,GOLDEN,15)
    menus.light(a,FLAMES3,lambda X,Y:Y>145,lambda X,Y:s[Y,X])
    return a
ICON="""
................
....oo.ooo.oo...
...oHLoMLMoLDo..
...oMLMMLMMDDo..
....oMLMDMDDo...
.....rrRRrro....
....oMLMMDDor...
...oHLLMMMDDor..
..oHLLMMMMMDDo..
.oHLLMMMMMMDDDo.
.oHLMMMMMMMDDDo.
.oLLMMMMMMMDDDo.
.oLMMMMMMMMDDdo.
..oMMMMMMMDDdo..
...ooDDDDDddo...
.....oooooo....."""
def icon(kind):
    """A tied pouch with its sign in metal thread."""
    n,metal,sign,pal=KINDS[kind]; pal=[c(p) for p in pal]; m=METAL[metal]; a=Art(16,16); k=1.18
    look={'o':lum(pal[0],.55),'d':pal[0],'D':pal[1],'M':pal[2],'L':pal[3],'H':pal[4],'r':m[2],'R':m[4]}
    for y,row in enumerate(ICON.strip('\n').split('\n')):
        for x,ch in enumerate(row):
            if ch!='.': a.px(x,y,look[ch] if ch in 'orR' else lum(look[ch],k))
    for j,row in enumerate(sign):
        for i,ch in enumerate(row):
            if ch=='#': a.px(4+i,7+j,m[4] if i+j<5 else m[3] if i+j<9 else m[2])
    return a
def export(root):
    import json
    for k in KINDS:
        icon(k).image().save(root+f'textures/item/{k}_pouch.png')
        with text_file(root+f'models/item/{k}_pouch.json') as f: json.dump({'parent':'minecraft:item/generated','textures':{'layer0':f'quinta:item/{k}_pouch'}},f,indent=1); f.write('\n')
if __name__=='__main__':
    from folders import save_preview
    import mock, letters; from mock import put
    out=Image.new('RGBA',(W*3+8,H*2+4),(40,40,46,255))
    for i,k in enumerate(KINDS):
        im=panel(k).image(); name=k.capitalize()+' Pouch'
        for j,row in enumerate(letters.INITIALS.get(name[0],[])):
            for q,p in enumerate(row):
                if p=='#': im.putpixel((20+q,8+j),(240,196,92,255))
        letters.write(lambda X,Y:im.putpixel((X,Y),(33,19,11,255)),39,11,name[1:])
        top=30+(108-18*KINDS[k][0])//2
        for q,(it,cnt) in enumerate((('iron_ingot',64),('oak_log',12),('coal',30),('ender_pearl',9),('bread',5),('diamond',3))): put(im,it,35+q*18,top+1,cnt)
        f=Art(7,9); f.paste(0,0,FLAMES[i%4],FIRE); g=f.image(); im.alpha_composite(g,FLAMES3[0]); out.paste(im,(i%3*(W+4),i//3*(H+4)))
    for i,k in enumerate(KINDS): ic=icon(k).image(); out.alpha_composite(ic.resize((64,64),0),(W*2+12+i%3*72,H+10+i//3*72)); out.alpha_composite(ic,(W*2+12+i*20,H+170))
    save_preview(out.resize((out.width*2,out.height*2),0),'pouches')
