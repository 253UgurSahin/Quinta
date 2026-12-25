"""Builds the two places where the dead sleep, block by block, and tells the game where to put them.

    python scripts/haunted.py        draws them, without the game"""
import gzip, os, random, struct
from folders import RESOURCES
MC,Q='minecraft:','quinta:'
# ---- the file format of Minecraft's structures ----
def nbt(root):
    out=bytearray()
    text=lambda s: struct.pack('>H',len(s.encode()))+s.encode()
    def kind(v): return 3 if isinstance(v,int) else 8 if isinstance(v,str) else 9 if isinstance(v,list) else 10
    def body(v):
        nonlocal out
        if isinstance(v,int): out+=struct.pack('>i',v)
        elif isinstance(v,str): out+=text(v)
        elif isinstance(v,list):
            out+=struct.pack('>bi',kind(v[0]) if v else 0,len(v))
            for i in v: body(i)
        else:
            for k,i in v.items(): out+=bytes([kind(i)])+text(k); body(i)
            out+=b'\0'
    out+=b'\x0a\0\0'; body(root)
    return gzip.compress(bytes(out),mtime=0)
DIRS={'north':(0,-1),'east':(1,0),'south':(0,1),'west':(-1,0)}
THIN=('iron_bars','_pane','_fence')
class Place:
    """A box full of blocks. What nobody sets stays as the world made it."""
    def __init__(s,seed): s.b={}; s.r=random.Random(seed)
    def put(s,x,y,z,block,data=None,**p):
        """A block's name, or a list to pick from. The state is given by name, such as facing='north'."""
        if isinstance(block,(list,tuple)): block=s.r.choice(block)
        if ':' not in block: block=MC+block
        s.b[x,y,z]=(block,tuple(sorted((k,str(v).lower()) for k,v in p.items())),data)
    def fill(s,x0,y0,z0,x1,y1,z1,block,**p):
        for y in range(y0,y1+1):
            for z in range(z0,z1+1):
                for x in range(x0,x1+1): s.put(x,y,z,block,**p)
    def name(s,x,y,z): return s.b.get((x,y,z),('',))[0].split(':')[-1]
    def solid(s,x,y,z):
        n=s.name(x,y,z); return bool(n) and not any(n.endswith(t) for t in('air','carpet','candle','candles','candelabra','lantern','chain','cobweb','skull','stairs','slab','chest','coffin','circle','wall','bars','pane','fence','rug'))
    def connect(s):
        """Bars, panes and walls hold on to what is next to them. The game does not do that for a building."""
        for (x,y,z),(block,p,data) in list(s.b.items()):
            n=block.split(':')[-1]; wall=n.endswith('_wall')
            if not wall and not any(n.endswith(t) for t in THIN): continue
            p=dict(p)
            for d,(dx,dz) in DIRS.items():
                other=s.name(x+dx,y,z+dz); on=s.solid(x+dx,y,z+dz) or (other.endswith('_wall') if wall else any(other.endswith(t) for t in THIN))
                p[d]=('low' if on else 'none') if wall else str(on).lower()
            if wall: p['up']='true'
            s.b[x,y,z]=(block,tuple(sorted(p.items())),data)
    def save(s):
        s.connect(); low=[min(k[i] for k in s.b) for i in range(3)]; assert low==[0,0,0],low
        size=[max(k[i] for k in s.b)+1 for i in range(3)]; assert max(size)<=48,size
        palette={}; blocks=[]
        for pos in sorted(s.b,key=lambda k:(k[1],k[2],k[0])):
            block,p,data=s.b[pos]; i=palette.setdefault((block,p),len(palette))
            blocks.append({'state':i,'pos':list(pos),**({'nbt':data} if data else {})})
        return nbt({'DataVersion':3465,'size':size,'palette':[{'Name':n,**({'Properties':dict(p)} if p else {})} for n,p in palette],'blocks':blocks,'entities':[]})
    def chest(s,x,y,z,facing,loot): s.put(x,y,z,'chest',{'id':MC+'chest','LootTable':Q+'chests/'+loot},facing=facing)
    def coffin(s,x,y,z,sleeper):
        """Its front looks to the south, and the rest of it is behind that."""
        for main,dz in((True,0),(False,-1)): s.put(x,y,z+dz,Q+'ancient_coffin',facing='south',main=main,open=False,sleeper=sleeper)
DARK=['deepslate_bricks']*7+['cracked_deepslate_bricks']*2+['cobbled_deepslate']
MOSS=['stone_bricks']*5+['mossy_stone_bricks']*4+['cracked_stone_bricks']*2
TILES=['deepslate_tiles']*6+['cracked_deepslate_tiles']*2+['polished_deepslate']
BLACK=['polished_blackstone_bricks']*8+['cracked_polished_blackstone_bricks']*2
BLOOD=['red_nether_bricks']
DEEP=12       # how far the hall of the crypt is below its little house
def crypt():
    """A small house of old stones among the trees, with a stairway to a hall that is much bigger."""
    p=Place(7); put,fill=p.put,p.fill
    # ---- the hall ----
    fill(0,0,0,18,7,16,DARK); fill(1,1,1,17,6,15,'air'); fill(1,0,1,17,0,15,TILES); fill(8,0,6,10,0,15,['polished_deepslate']*3+['soul_soil'])
    for x in(5,13):
        for z in(4,8,12):
            put(x,1,z,'chiseled_deepslate'); fill(x,2,z,x,5,z,DARK); put(x,6,z,'chiseled_deepslate')
            for d,(dx,dz) in DIRS.items(): put(x+dx,6,z+dz,'deepslate_brick_stairs',facing={'north':'south','south':'north','east':'west','west':'east'}[d],half='top')
    for x,turn in((1,'east'),(17,'west')):
        inner=x+DIRS[turn][0]
        for z in(3,6,10,13): put(x,1,z,'polished_deepslate'); put(x,2,z,Q+'skull_candle',facing=turn,lit=z!=10)
        for z in(4,8,12):
            # somebody lies here under a slab
            put(x,1,z,'chiseled_deepslate'); put(inner,1,z,'polished_deepslate_slab',type='bottom'); put(x,2,z,'skeleton_skull',rotation=4 if x==1 else 12)
    for x,y,z in((1,6,1),(2,6,1),(1,5,1),(17,6,1),(17,6,2),(1,6,15),(17,6,15),(16,6,15),(17,5,15),(6,5,12),(12,5,4),(1,6,7)): put(x,y,z,'cobweb')
    fill(5,1,1,13,1,5,TILES); fill(6,1,1,12,1,4,'polished_deepslate')
    for x in range(5,14): put(x,1,6,'deepslate_tile_stairs',facing='north')
    for x in(5,13): fill(x,1,4,x,5,4,DARK)
    p.coffin(9,2,4,'gravekeeper')
    for x in(7,11): put(x,2,4,Q+'candelabra',facing='south',lit=True); put(x,2,1,'bone_block',axis='y'); put(x,3,1,Q+'skull_candle',facing='south',lit=True)
    p.chest(6,2,2,'south','forgotten_crypt'); p.chest(12,2,2,'south','forgotten_crypt')
    for y in(2,3,4): put(9,y,1,'chiseled_deepslate'); put(8,y,1,'deepslate_brick_wall'); put(10,y,1,'deepslate_brick_wall')
    put(9,5,1,'skeleton_skull',rotation=8)
    put(9,1,10,Q+'magic_circle')
    for x,z in((3,6),(15,6),(3,11),(15,11),(9,8),(9,13)): put(x,6,z,'chain',axis='y'); put(x,5,z,'soul_lantern',hanging=True)
    for x,z in((3,14),(15,13),(2,9),(16,5)): put(x,1,z,'bone_block',axis='x' if z%2 else 'z')
    # ---- the stairway: around a pillar, flat in the corners ----
    fill(7,0,17,11,DEEP,21,DARK); fill(8,1,18,10,DEEP,20,'air'); fill(9,1,19,9,DEEP,19,'polished_deepslate')
    sides=[((10,19),(10,20),'south'),((9,20),(8,20),'west'),((8,19),(8,18),'north'),((9,18),(10,18),'east')]
    for h in range(1,DEEP+1): (x,z),(X,Z),facing=sides[(h-1)%4]; put(x,h,z,'deepslate_brick_stairs',facing=facing); put(X,h,Z,TILES)
    fill(9,1,16,9,3,17,'air')
    for x in(8,10): put(x,2,15,'deepslate_brick_wall'); put(x,1,15,'polished_deepslate'); put(x,3,15,'soul_lantern',hanging=False)
    # ---- the house ----
    f=DEEP
    for y in range(f-4,f+1):
        for z in range(15,24):
            for x in range(5,14):
                if not(7<=x<=11 and 17<=z<=21): put(x,y,z,MOSS)
    for x,z in((10,19),(10,20)): put(x,f,z,TILES)
    fill(5,f+1,15,13,f+4,23,MOSS); fill(6,f+1,16,12,f+7,22,'air')
    for x in(5,13):
        for z in(15,23): fill(x,f+1,z,x,f+4,z,'polished_andesite')
        for z in(18,20): put(x,f+2,z,'iron_bars'); put(x,f+3,z,'iron_bars')
    for i in range(5):
        y=f+4+i
        for z in range(14,25): put(4+i,y,z,'stone_brick_stairs' if (z+i)%4 else 'mossy_stone_brick_stairs',facing='east'); put(14-i,y,z,'mossy_stone_brick_stairs' if (z+i)%5==0 else 'stone_brick_stairs',facing='west')
        if i:
            for z in(15,23): fill(5+i,y,z,13-i,y,z,MOSS)
    for z in range(14,25): put(9,f+9,z,'stone_brick_slab',type='bottom')
    for z in range(16,23): put(9,f+8,z,'stone_bricks')
    for z in(15,23): put(9,f+8,z,'chiseled_stone_bricks')
    put(9,f+6,23,'chiseled_stone_bricks'); put(9,f+6,24,'skeleton_wall_skull',facing='south')
    fill(8,f+1,23,10,f+3,23,'air'); put(8,f+3,23,'stone_brick_stairs',facing='west',half='top'); put(10,f+3,23,'stone_brick_stairs',facing='east',half='top')
    fill(6,f+1,24,12,f+3,26,'air'); fill(7,f,24,11,f,26,['cobbled_deepslate','gravel','mossy_cobblestone','coarse_dirt'])
    for x in(7,11): put(x,f+1,24,'cobblestone_wall' if x==7 else 'mossy_cobblestone_wall'); put(x,f+2,24,'soul_lantern',hanging=False)
    put(9,f+1,19,Q+'skull_candle',facing='south',lit=True)
    for x,z in((8,17),(9,17),(10,17),(11,18),(11,19),(11,20),(7,18),(7,19)): put(x,f+1,z,'iron_bars')
    put(6,f+1,16,Q+'dripping_candles',facing='south',lit=True); put(12,f+1,16,Q+'dripping_candles',facing='south',lit=True)
    for x,y,z in((6,f+4,16),(12,f+4,22),(12,f+3,16)): put(x,y,z,'cobweb')
    for x in(6,12): put(x,f+1,21,'polished_andesite'); put(x,f+2,21,'skeleton_skull',rotation=4 if x==6 else 12)
    return p
def chapel():
    """Black stone, red glass and a great many candles. The Countess lies in front of the altar."""
    p=Place(3); put,fill=p.put,p.fill
    fill(1,0,1,13,0,23,BLACK)
    for x in range(2,13):
        for z in range(2,23): put(x,0,z,'polished_blackstone' if (x+z)%2 else 'red_nether_bricks')
    fill(1,1,1,13,7,23,BLACK); fill(2,1,2,12,14,22,'air')
    for x,out in((1,0),(13,14)):
        for z in(4,8,12,16,20):
            fill(out,0,z,out,5,z,BLACK); put(out,6,z,'polished_blackstone_brick_stairs',facing='east' if out==0 else 'west'); fill(x,1,z,x,7,z,'polished_basalt',axis='y')
        for z in(6,10,14,18): fill(x,2,z,x,5,z,'red_stained_glass_pane'); put(x,1,z,'chiseled_polished_blackstone'); put(x,6,z,'chiseled_polished_blackstone')
        for z in range(2,23): put(x,7,z,'red_nether_bricks')
    # both ends go up to the point of the roof
    for i in range(7):
        y=8+i
        for z in(1,23): fill(1+i,y,z,13-i,y,z,BLACK)
        for z in range(0,25): put(i,y,z,'deepslate_tile_stairs',facing='east'); put(14-i,y,z,'deepslate_tile_stairs',facing='west')
    for z in range(0,25): put(7,15,z,'deepslate_tile_slab',type='bottom')
    for z in range(1,24): put(7,14,z,'deepslate_tiles')
    for z in(8,16):
        for i in range(1,6): put(1+i,7+i,z,'dark_oak_planks'); put(13-i,7+i,z,'dark_oak_planks')
        fill(6,12,z,8,13,z,'dark_oak_planks')
        for y in(9,10,11): put(7,y,z,'chain',axis='y')
        put(7,8,z,'dark_oak_planks')
        for dx,dz in DIRS.values(): put(7+dx,8,z+dz,'dark_oak_fence'); put(7+dx,7,z+dz,'lantern',hanging=True)
    # the front: a door like a mouth, with a round window above it
    fill(6,1,23,8,3,23,'air'); put(7,4,23,'air'); put(6,4,23,'polished_blackstone_brick_stairs',facing='west',half='top'); put(8,4,23,'polished_blackstone_brick_stairs',facing='east',half='top')
    for y in range(1,5): put(5,y,23,'red_nether_bricks'); put(9,y,23,'red_nether_bricks')
    fill(6,5,23,8,5,23,'red_nether_bricks')
    for z in(23,1):
        for dx in range(-2,3):
            for dy in range(-2,3):
                if abs(dx)+abs(dy)<4: put(7+dx,9+dy,z,'red_stained_glass_pane' if abs(dx)+abs(dy)<3 and (dx or dy) else 'chiseled_polished_blackstone' if not dx and not dy else 'red_nether_bricks')
    for x in(4,10): fill(x,2,1,x,5,1,'red_stained_glass_pane')
    for x in(1,13):
        for z in(1,23):
            fill(x,0,z,x,11,z,'polished_basalt',axis='y'); put(x,12,z,'chiseled_polished_blackstone'); put(x,13,z,'polished_blackstone_brick_wall'); put(x,14,z,'soul_lantern',hanging=False)
    fill(5,0,24,9,0,25,BLACK); fill(4,1,25,10,4,25,'air'); fill(4,1,24,10,4,24,'air')
    for x in(4,10): put(x,0,24,BLACK); put(x,1,24,'polished_blackstone_brick_wall'); put(x,2,24,Q+'skull_candle',facing='south',lit=True)
    # inside
    fill(7,1,8,7,1,22,'red_carpet')
    for x in(6,8): fill(x,1,8,x,1,21,'black_carpet')
    for z in(15,17,19): 
        for x in(3,4,5,9,10,11):
            if (x,z) not in((4,17),(11,19),(9,15)): put(x,1,z,'dark_oak_stairs',facing='south')
    fill(2,1,2,12,1,6,Q+'gilded_planks'); fill(6,1,2,8,1,6,Q+'red_damask')
    for x in range(2,13): put(x,1,7,Q+'gilded_stairs',facing='north')
    p.coffin(7,2,5,'countess')
    for x in(5,9): put(x,2,5,Q+'candelabra',facing='south',lit=True); put(x,2,3,Q+'candelabra',facing='south',lit=True)
    for x in(3,11): p.chest(x,2,2,'south','blood_chapel'); put(x,2,5,'chiseled_polished_blackstone'); put(x,3,5,Q+'dripping_candles',facing='south',lit=True)
    fill(6,2,2,8,2,2,'polished_blackstone'); put(6,3,2,Q+'skull_candle',facing='south',lit=True); put(8,3,2,Q+'skull_candle',facing='south',lit=True); put(7,3,2,'wither_skeleton_skull',rotation=8)
    for x in(6,7,8): fill(x,3 if x!=7 else 4,1,x,5,1,Q+'red_damask')
    for x in(2,12):
        for z in(12,16,20): put(x,1,z,'chiseled_polished_blackstone'); put(x,2,z,Q+'skull_candle',facing='east' if x==2 else 'west',lit=z!=16)
    for x,y,z in((2,7,2),(12,7,2),(12,6,2),(2,7,22),(12,7,22),(11,7,22),(3,8,14),(10,9,20),(2,7,9),(4,9,3)): put(x,y,z,'cobweb')
    return p
PLACES={'forgotten_crypt':crypt,'blood_chapel':chapel}
def export(root):
    folder=os.path.join(root,'..','..','data','quinta','structures'); os.makedirs(folder,exist_ok=True)
    for name,build in PLACES.items():
        with open(os.path.join(folder,name+'.nbt'),'wb') as f: f.write(build().save())
def files():
    """What the game has to know about them. data.py adds these to its files."""
    out={}
    for name,down,ground in(('forgotten_crypt',DEEP,'none'),('blood_chapel',0,'beard_thin')):
        out[f'data/quinta/worldgen/structure/{name}']={'type':'quinta:haunted_place','biomes':'#quinta:has_structure/'+name,'step':'surface_structures','spawn_overrides':{},'terrain_adaptation':ground,
            'start_pool':Q+name,'start_height':-down,'steepest':5 if ground=='none' else 8}
        out[f'data/quinta/worldgen/template_pool/{name}']={'fallback':'minecraft:empty','elements':[{'weight':1,'element':{'element_type':'minecraft:single_pool_element','location':Q+name,'projection':'rigid','processors':'minecraft:empty'}}]}
    out['data/quinta/worldgen/structure_set/haunted']={'structures':[{'structure':Q+n,'weight':1} for n in PLACES],'placement':{'type':'minecraft:random_spread','spacing':24,'separation':10,'salt':253156}}
    out['data/quinta/tags/worldgen/structure/haunted']={'values':[Q+n for n in PLACES]}
    land=['#minecraft:is_forest','#minecraft:is_taiga','#minecraft:is_savanna',*(MC+b for b in('plains','sunflower_plains','snowy_plains','meadow','cherry_grove','swamp'))]
    for name in PLACES: out[f'data/quinta/tags/worldgen/biome/has_structure/{name}']={'values':land}
    return out
if __name__=='__main__':
    # every block becomes a cube in the average colour of its texture
    import numpy as np
    from PIL import Image,ImageDraw
    from folders import minecraft,save_preview
    known={}
    def colour(block):
        if block not in known:
            ns,n=block.split(':'); im=None
            if ns=='quinta':
                f=RESOURCES+f'assets/quinta/textures/block/{n}.png'; im=Image.open(f).convert('RGBA') if os.path.exists(f) else None
                if 'coffin' in n: known[block]=(200,40,60); return known[block]
            else:
                for t in(n,n.replace('_stairs','s').replace('_slab','s').replace('_wall','s').replace('_bricks','_bricks'),n.replace('_stairs','').replace('_slab','').replace('_wall',''),n+'_side',n.replace('carpet','wool'),n.replace('_pane',''),n.replace('dark_oak_stairs','dark_oak_planks').replace('dark_oak_fence','dark_oak_planks')):
                    im=minecraft('block/'+t)
                    if im: break
            if im: a=np.asarray(im).reshape(-1,4); a=a[a[:,3]>80]; known[block]=tuple(int(v) for v in a[:,:3].mean(0))
            else: known[block]=(210,200,160)
        return known[block]
    small=('candle','candles','candelabra','lantern','chain','cobweb','skull','carpet','bars','fence','wall','pane')
    def draw(p,keep,s=7):
        cells={k:v for k,v in p.b.items() if not v[0].endswith(':air') and keep(*k)}
        P=lambda x,y,z:((x-z)*s+430,(x+z)*s*.5-y*s*1.15+260); im=Image.new('RGB',(720,560),(96,110,130)); d=ImageDraw.Draw(im)
        for x,y,z in sorted(cells,key=lambda k:(k[0]+k[2]+k[1],k[1])):
            col=np.array(colour(cells[x,y,z][0]))*1.25+12; h=.5 if cells[x,y,z][0].endswith(('slab','carpet')) else 1; shade=lambda k:tuple(int(min(255,v*k)) for v in col)
            i=.3 if cells[x,y,z][0].endswith(small) and 'carpet' not in cells[x,y,z][0] else 0; a,b=x+i,x+1-i; q,r=z+i,z+1-i; t=y+h
            d.polygon([P(a,t,q),P(b,t,q),P(b,t,r),P(a,t,r)],fill=shade(1)); d.polygon([P(a,t,r),P(b,t,r),P(b,y,r),P(a,y,r)],fill=shade(.8)); d.polygon([P(b,t,q),P(b,t,r),P(b,y,r),P(b,y,q)],fill=shade(.6))
        return im
    a,b=crypt(),chapel(); a.save(); b.save()
    views=[draw(a,lambda x,y,z:True),draw(a,lambda x,y,z:not(y<8 and (x>17 or z>15) and z<17) and not y==7),draw(a,lambda x,y,z:x<10 and z>13),draw(b,lambda x,y,z:True),draw(b,lambda x,y,z:x<13 and y<7 and z<23),draw(b,lambda x,y,z:x<8)]
    big=Image.new('RGB',(2160,1120))
    for i,v in enumerate(views): big.paste(v,(i%3*720,i//3*560))
    save_preview(big,'haunted')
