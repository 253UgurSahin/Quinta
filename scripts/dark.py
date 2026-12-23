"""Paints what black magic adds to the items: the soul, the Dark Core and the Ritual Dagger."""
from grim import *
from blocks import METAL,QP
import json,os
from folders import text_file
SOUL="""
................
.......cc.......
......cLc.......
......cLLc......
.....cLWLc......
.....cLWWLc.....
....cLWWWLLc....
...cLWWWWWLLc...
...cLWkWWkWLc...
...cLWkWWkWLc...
...cLWWWWWWLc...
...cGLWkkWLGc...
....cGLWWLGc....
....gcGGLcGg....
.....g.cG.c.....
........g......."""
GHOST={'c':c('1d5a63'),'g':c('12404a'),'G':c('3fa6a6'),'L':c('7fdcd0'),'W':c('dcfff2'),'k':c('123038')}
def soul():
    """A small wisp with an empty look in its eyes. The rim fades away."""
    a=Art(16,16)
    for y,row in enumerate(SOUL.strip('\n').split('\n')):
        for x,ch in enumerate(row):
            if ch!='.': a.px(x,y,GHOST[ch]); a.a[y,x]=.62 if ch=='g' else .82 if ch=='c' else 1
    return a
def dark_core():
    """The Quint Core after the ritual: black iron with thorns, and an eye of blood in the middle."""
    a=Art(16,16); m=[c('0e0d12'),c('1c1a22'),c('302d3a'),c('4b4759'),c('77718a')]
    for x,y in((7,0),(8,0),(0,7),(0,8),(15,7),(15,8),(7,15),(8,15),(2,2),(13,2),(2,13),(13,13)): a.px(x,y,m[3] if x+y<15 else m[1])
    for y in range(16):
        for x in range(16):
            d=math.hypot(x+.5-8,y+.5-8); t=(x+y-15)/10
            if d<7: a.px(x,y,m[0])
            if d<6.3: a.px(x,y,m[4] if t<-.55 else m[3] if t<-.1 else m[2] if t<.4 else m[1])
            if d<4.9: a.px(x,y,c('12060a'))
            if d<4.1:
                k=math.hypot(x+.5-6.9,y+.5-6.7)/1.5; g=[c('ffd2b8'),c('ff6a4a'),c('d3202a'),c('8a0f22'),c('4c0818')]; a.px(x,y,g[min(4,int(k))])
    for y in range(5,11): a.px(8,y,c('12060a') if 5<y<10 else c('5a0a18'))          # the slit
    for y in(7,8): a.px(7,y,c('2a060e'))
    for x,y in((7,1),(1,7),(14,8),(8,14)): a.px(x,y,c('b48cff')); 
    for x,y in((8,1),(1,8),(14,7),(7,14)): a.px(x,y,c('5a35b0'))
    return a
DAGGER="""
.............oo.
............oWHo
...........oWHMo
..........oWHMo.
.........oWrMo..
........oWHrMo..
.......oWrMMo...
......oWHrMo....
.b...oWHMMo.....
bGb.oWHMMo......
.bGboHMMo.......
..bGGoMo........
..ogbGGbb.......
.odgo.bGGb......
oGdo...bb.......
.oo............."""
def dagger():
    """A wavy blade with marks of blood on it, bronze on both sides of the grip, and a grip wrapped in red."""
    a=Art(16,16); s=METAL['iron']
    look={'o':c('120d10'),'W':c('e8ecf2'),'H':c('b4bbc6'),'M':c('6d7482'),'r':c('a81e22'),'b':BRONZE[1],'G':BRONZE[3],'g':c('7a1a17'),'d':c('4a0f0e')}
    for y,row in enumerate(DAGGER.strip('\n').split('\n')):
        for x,ch in enumerate(row):
            if ch!='.': a.px(x,y,look[ch])
    a.px(1,14,BRONZE[4]); return a
ITEMS={'soul':soul,'dark_core':dark_core,'ritual_dagger':dagger}
def export(root):
    for name,paint in ITEMS.items():
        os.makedirs(root+'textures/item',exist_ok=True); paint().image().save(root+f'textures/item/{name}.png')
        with text_file(root+f'models/item/{name}.json') as f:
            json.dump({'parent':'minecraft:item/'+('handheld' if name=='ritual_dagger' else 'generated'),'textures':{'layer0':'quinta:item/'+name}},f,indent=1); f.write('\n')
if __name__=='__main__':
    from folders import save_preview
    k=16; im=Image.new('RGB',(3*(16*k+16)+3*60,16*k+16),(110,110,116))
    for i,p in enumerate(ITEMS.values()):
        s=p().image(); b=s.resize((16*k,16*k),0); im.paste(b,(i*(16*k+16)+8,8),b); b=s.resize((48,48),0)
        im.paste((60,60,66),(3*(16*k+16)+i*60-4,60,3*(16*k+16)+i*60+52,120)); im.paste(b,(3*(16*k+16)+i*60,66),b)
    save_preview(im,'dark')
