"""Shows a menu texture as it would look in the game, with sample items and text."""
from PIL import Image
from folders import minecraft
F=minecraft('font/ascii')
def glyph(ch):
    o=ord(ch) if ord(ch)<128 else ord('?'); g=F.crop((o%16*8,o//16*8,o%16*8+8,o//16*8+8)); w=0
    for x in range(8):
        if any(g.getpixel((x,y))[3] for y in range(8)): w=x+1
    return g,(w+1 if ch!=' ' else 4)
def width(t): return sum(glyph(c)[1] for c in t)-1
def text(im,x,y,t,c=(64,64,64,255),shadow=False):
    if shadow: text(im,x+1,y+1,t,tuple(v//4 for v in c[:3])+(255,))
    for ch in t:
        g,w=glyph(ch)
        for j in range(8):
            for i in range(8):
                if g.getpixel((i,j))[3] and 0<=x+i<im.width and 0<=y+j<im.height: im.putpixel((x+i,y+j),c)
        x+=w
def icon(n):
    flat=minecraft('item/'+n)
    if flat: return flat.crop((0,0,16,16))
    t=minecraft('block/'+n).crop((0,0,16,16))
    o=Image.new('RGBA',(16,16)); 
    for (dx,dy,s) in ((0,0,1),): 
        for y in range(16):
            for x in range(16):
                u=(x-8)/7.0; v=(y-0.5)
                # small isometric cube
                top=abs(u)*3.5+abs(v-4)<=3.6
                if top:
                    a=int((u*8+(v-4)*16/7*1.0)+8)%16; b=int((-u*8+(v-4)*16/7)+8)%16; p=t.getpixel((a,b)); o.putpixel((x,y),p[:3]+(255,))
                elif abs(u)<=1.0 and 4<=v<=15.2-abs(u)*3.5:
                    a=int((u+1)*16)%16; b=int((v-4-3.5*(1-abs(u)))*16/8.2)%16; p=t.getpixel((a,max(0,b))); k=.8 if u<0 else .6; o.putpixel((x,y),tuple(int(q*k) for q in p[:3])+(255,))
    return o
def put(im,n,x,y,count=None,dim=False):
    i=icon(n); im.paste(i,(x,y),i)
    if dim: im.alpha_composite(Image.new('RGBA',(16,16),(139,139,139,170)),(x,y))
    if count: s=str(count); text(im,x+17-width(s)-0,y+9,s,(255,255,255,255),True)
