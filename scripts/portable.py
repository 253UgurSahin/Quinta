"""Paints the Portable Exchange Table: the menu in miniature, in the red of the altar cloth, with the candles and the skull of the real table."""
import json
from grim import *
from blocks import METAL,PLANK
from folders import text_file
ICON="""
..f.............
.oFo.....oooo...
.o1o.f..o1122o..
.o1ooFo.oe1e2o..
.o2oo1o.o1223o..
oooooooooooooooo
oBWWWWWsWWWWWWBo
oWPPPPPvPPkkPPwo
oWRRkkpvPkppkpwo
oWRrpppvkpLgpkwo
oWpkkkpvkpgdpkwo
oWpppppvpkppkpwo
oWqkkqqvqqkkqqwo
oBwwwwwswwwwwwbo
.oooooooooooooo.
................"""
def icon():
    a=Art(16,16); G=METAL['gold']
    look={'o':c('140b06'),'W':c('9c3a2a'),'w':c('6e2018'),'v':PLANK[0],'s':c('4a1510'),'B':G[3],'b':G[1],'P':c('ecd9a8'),'p':c('d8be86'),'q':c('b8985d'),'k':c('5a3d22'),
        'R':c('a83227'),'r':c('7c1712'),'L':c('f3ffd0'),'g':c('c4f766'),'d':c('4f9a1f'),'f':c('ffd34d'),'F':c('ff8a1e'),'1':c('f6eccc'),'2':c('dccfa6'),'3':c('a8946a'),'e':c('1b110a')}
    for y,row in enumerate(ICON.strip('\n').split('\n')):
        assert len(row)==16
        for x,ch in enumerate(row):
            if ch!='.': a.px(x,y,look[ch])
    return a
def export(root):
    icon().image().save(root+'textures/item/portable_exchange_table.png')
    # held upright in front of the player, instead of like a sword
    show=lambda turn,move,size: {'rotation':turn,'translation':move,'scale':[size]*3}
    model={'parent':'minecraft:item/generated','textures':{'layer0':'quinta:item/portable_exchange_table'},
        'display':{'firstperson_righthand':show([8,-22,0],[-.5,3.8,0],.42),'thirdperson_righthand':show([75,0,0],[0,3,3],.55)}}
    with text_file(root+'models/item/portable_exchange_table.json') as f: json.dump(model,f,indent=1); f.write('\n')
