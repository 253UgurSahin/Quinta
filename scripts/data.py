"""The recipes, goals, loot tables, tags, texts and values of the mod. make_resources.py writes them to files."""
import json,os,re
from folders import RESOURCES
FILES={}
def w(path,content): FILES[path]=content
MC,Q='minecraft:','quinta:'
# the values of Minecraft's own things come from the file itself: change them there
values={}
for k,v in json.load(open(RESOURCES+'data/quinta/quinta_values/default.json',encoding='utf-8'))['values'].items():
    if k.startswith(Q): continue
    if k.endswith('_ore') or k.startswith('#forge:ores/'): continue     # Fortune would make them pay out double
    values[k]=v
# coins are worth a round number, a little less than what goes into them
COINS={'copper':100,'iron':1000,'golden':10000}
for k,v in COINS.items(): values[Q+k+'_quint_coin']=v
w('data/quinta/quinta_values/default',{'values':values})

# ---- recipes, each with the advancement that puts it in the recipe book ----
def ing(x): return {'tag':x[1:]} if x.startswith('#') else {'item':x}
def unlock(name,has):
    w(f'data/quinta/advancements/recipes/{name}',{'parent':'minecraft:recipes/root','criteria':{'has_item':{'trigger':'minecraft:inventory_changed','conditions':{'items':[{'items':[has]}]}},'has_recipe':{'trigger':'minecraft:recipe_unlocked','conditions':{'recipe':Q+name}}},'requirements':[['has_item','has_recipe']],'rewards':{'recipes':[Q+name]}})
def shaped(name,pattern,has,category='misc',**key):
    w(f'data/quinta/recipes/{name}',{'type':'minecraft:crafting_shaped','category':category,'pattern':pattern,'key':{k:ing(v) for k,v in key.items()},'result':{'item':Q+name}}); unlock(name,has)
CORE,INGOT,DARK,SOUL=Q+'quint_core',Q+'quintium_ingot',Q+'dark_core',Q+'soul'
# the guide: cheap, and in the recipe book from the first moment, like the crafting table
w('data/quinta/recipes/book_of_quint',{'type':'minecraft:crafting_shapeless','category':'misc','ingredients':[{'item':MC+i} for i in ('book','copper_ingot','lapis_lazuli')],'result':{'item':Q+'book_of_quint'}})
w('data/quinta/advancements/recipes/book_of_quint',{'parent':'minecraft:recipes/root','criteria':{'unlock_right_away':{'trigger':'minecraft:tick'},'has_recipe':{'trigger':'minecraft:recipe_unlocked','conditions':{'recipe':Q+'book_of_quint'}}},'requirements':[['unlock_right_away','has_recipe']],'rewards':{'recipes':[Q+'book_of_quint']}})
shaped('quint_core',['RQR','QDQ','RQR'],INGOT,R=MC+'redstone',Q=INGOT,D=MC+'diamond'); FILES['data/quinta/recipes/quint_core']['result']['count']=2
shaped('shifting_stone',['SSQ','SKD','QDD'],CORE,S=MC+'stone',Q=INGOT,K=CORE,D=MC+'deepslate')
for metal in ('copper','iron','golden','diamond','emerald'):
    shaped(f'{metal}_pouch',['SBS','LKL','LBL'],CORE,S=MC+'string',B=f"{MC}{metal.replace('golden','gold')}_block",L=MC+'leather',K=CORE)
for metal in ('copper','iron','golden','diamond','emerald'):
    shaped(f'{metal}_chest',['PBP','CKC','PBP'],CORE,P='#minecraft:planks',B=f"{MC}{metal.replace('golden','gold')}_block",C=MC+'chest',K=CORE)
shaped('exchange_table',['SKS','PTP','PPP'],CORE,S=MC+'smooth_stone',K=CORE,P='#minecraft:planks',T=MC+'crafting_table')
shaped('portable_exchange_table',['QEQ','KTK','QEQ'],Q+'exchange_table',Q=Q+'quintium_block',E=MC+'emerald_block',K=CORE,T=Q+'exchange_table')
# the machines need a Dark Core, which takes a ritual
shaped('condenser',['IHI','SDS','ICI'],DARK,I=MC+'iron_ingot',H=MC+'hopper',S=MC+'smooth_stone',D=DARK,C=MC+'chest')
shaped('collector',['GGG','CDC','CFC'],DARK,G=MC+'glass',C=MC+'copper_ingot',D=DARK,F=MC+'furnace')
for level,metal in ((2,'iron'),(3,'gold'),(4,'diamond'),(5,'emerald')):
    before=Q+('collector' if level==2 else f'collector_{level-1}')
    loose=metal if level>3 else metal+'_ingot'
    shaped(f'collector_{level}',['MDM','KLK','MBM'] if level<4 else ['MBM','DLD','MKM'],before,M=MC+loose,B=f'{MC}{metal}_block',D=DARK,K=CORE,L=before)
# Quintium: the fifth essence, out of five vanilla ores
w('data/quinta/recipes/quintium_ingot',{'type':'minecraft:crafting_shapeless','category':'misc','ingredients':[{'item':MC+i} for i in ('copper_ingot','iron_ingot','gold_ingot','redstone','lapis_lazuli')],'result':{'item':INGOT,'count':2}}); unlock('quintium_ingot',MC+'gold_ingot')
shaped('quintium_block',['QQQ','QQQ','QQQ'],INGOT,'building',Q=INGOT)
def shapeless(name,parts,has,count=1,category='misc'):
    w(f'data/quinta/recipes/{name}',{'type':'minecraft:crafting_shapeless','category':category,'ingredients':[ing(i) for i in parts],'result':{'item':Q+name,**({'count':count} if count>1 else {})}}); unlock(name,has)
def many(name,count,pattern,has,**key):
    shaped(name,pattern,has,'building',**key); FILES[f'data/quinta/recipes/{name}']['result']['count']=count
# what burns Quint
shaped('alchemists_furnace',['BDB','QFQ','BBB'],DARK,B=MC+'bricks',D=DARK,Q=INGOT,F=MC+'furnace')
shaped('ward_candle',['QDQ','BCR','QSQ'],DARK,Q=INGOT,C=MC+'candle',D=DARK,B=MC+'bone',R=MC+'rotten_flesh',S=MC+'spider_eye')
shaped('harvest_candle',['QDQ','WCP','QBQ'],DARK,Q=INGOT,C=MC+'candle',D=DARK,W=MC+'wheat',P=MC+'potato',B=MC+'beetroot')
# black magic
shaped('ritual_dagger',['Q','Q','B'],INGOT,'equipment',Q=INGOT,B=MC+'bone')
shaped('mending_charm',[' S ','DKD',' A '],CORE,'equipment',S=MC+'string',D=MC+'diamond',K=CORE,A=MC+'anvil')
# what helps the collectors: a sign of the sun, of the moon and of what can go far
for lens,middle in(('sun','gold_block'),('moon','amethyst_block'),('far','ender_pearl')): shaped(lens+'_lens',['GQG','QXQ','GQG'],Q+'collector',G=MC+'glass',Q=INGOT,X=MC+middle)
shaped('quint_vessel',['GKG','G G','QDQ'],DARK,G=MC+'glass',K=CORE,Q=Q+'quintium_block',D=DARK)
shaped('soul_collector',['BDB','BSB','PPP'],DARK,B=MC+'iron_bars',D=DARK,S=SOUL,P=MC+'polished_deepslate')
# games of chance
shaped('roulette_table',['RKB','GGG','P P'],CORE,'building',R=MC+'red_wool',K=CORE,B=MC+'black_wool',G=Q+'gilded_planks',P='#minecraft:planks')
shaped('one_armed_skeleton',['GCG','BKL','GSG'],SOUL,'building',G=Q+'gilded_planks',C=Q+'skull_candle',B=MC+'bone_block',K=CORE,L=MC+'lever',S=SOUL)
# trade between players
shapeless('copper_quint_coin',[MC+'copper_ingot',MC+'iron_nugget'],INGOT)
shapeless('iron_quint_coin',[MC+'iron_ingot']*3+[MC+'gold_nugget'],INGOT)
shapeless('golden_quint_coin',[MC+'gold_ingot']*4+[INGOT],INGOT)
shaped('market_stall',['RWR','CBQ','PPP'],INGOT,'building',R=MC+'red_wool',W=MC+'white_wool',C=MC+'candle',B=MC+'chest',Q=INGOT,P='#minecraft:planks')
# decoration
many('gilded_planks',8,['PPP','PNP','PPP'],MC+'gold_nugget',P=MC+'dark_oak_planks',N=MC+'gold_nugget')
many('gilded_stairs',4,['P  ','PP ','PPP'],Q+'gilded_planks',P=Q+'gilded_planks')
many('gilded_slab',6,['PPP'],Q+'gilded_planks',P=Q+'gilded_planks')
many('parchment_block',4,['PPP','PLP','PPP'],MC+'paper',P=MC+'paper',L=MC+'leather')
many('red_damask',8,['WWW','WNW','WWW'],MC+'red_wool',W=MC+'red_wool',N=MC+'gold_nugget')
shapeless('dripping_candles',[MC+'candle']*2+[MC+'iron_nugget'],MC+'candle',category='building')
shapeless('skull_candle',[MC+'candle',MC+'bone_block'],MC+'candle',category='building')
shaped('candelabra',['CCC','BBB',' B '],MC+'candle','building',C=MC+'candle',B=MC+'copper_ingot')
shapeless('smoking_bottle',[MC+'glass_bottle',MC+'green_dye',MC+'gunpowder'],MC+'glass_bottle',category='building')
shapeless('magic_circle',[MC+'red_dye',MC+'ink_sac',MC+'bone_meal'],MC+'ink_sac',category='building')
w('data/quinta/recipes/quintium_ingot_from_block',{'type':'minecraft:crafting_shapeless','category':'misc','ingredients':[{'item':Q+'quintium_block'}],'result':{'item':INGOT,'count':9}}); unlock('quintium_ingot_from_block',Q+'quintium_block')

# ---- blocks: loot, tags, models ----
collectors=['collector']+[f'collector_{i}' for i in range(2,6)]
chests=[m+'_chest' for m in ('copper','iron','golden','diamond','emerald')]
ornaments=['dripping_candles','skull_candle','candelabra','smoking_bottle','magic_circle']
simple=['quintium_block','exchange_table','condenser','alchemists_furnace','ward_candle','harvest_candle','gilded_planks','gilded_stairs','parchment_block','red_damask','quint_vessel','soul_collector']+ornaments+collectors+chests
def drops(block,entry,*conditions):
    w(f'data/quinta/loot_tables/blocks/{block}',{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':Q+block,**entry}],'conditions':[*conditions,{'condition':'minecraft:survives_explosion'}]}]})
state=lambda block,**p:{'condition':'minecraft:block_state_property','block':Q+block,'properties':p}
for b in simple: drops(b,{})
drops('market_stall',{},state('market_stall',half='lower'))
for b in ('roulette_table','one_armed_skeleton'): drops(b,{},state(b,main='true'))
drops('gilded_slab',{'functions':[{'function':'minecraft:set_count','count':2,'conditions':[state('gilded_slab',type='double')]}]})
def tag(path,*vals): w('data/'+path,{'values':list(vals)})
qs=lambda l:[Q+x for x in l]
tag('minecraft/tags/blocks/mineable/pickaxe',*qs(['quintium_block','condenser','alchemists_furnace','skull_candle','candelabra','soul_collector','ancient_coffin']+collectors))
tag('minecraft/tags/blocks/mineable/axe',*qs(['exchange_table','market_stall','roulette_table','one_armed_skeleton','gilded_planks','gilded_stairs','gilded_slab']+chests))
for kind in ('blocks','items'): tag(f'minecraft/tags/{kind}/stairs',Q+'gilded_stairs'); tag(f'minecraft/tags/{kind}/slabs',Q+'gilded_slab')
for kind in ('blocks','items'): tag(f'forge/tags/{kind}/chests',*qs(chests))
tag('minecraft/tags/blocks/wool',Q+'red_damask')      # quick to cut with shears, and it muffles sounds
for boss in ('dragon','wither'): tag(f'minecraft/tags/blocks/{boss}_immune',*qs(['market_stall','ancient_coffin']))
tag('forge/tags/entity_types/bosses',*qs(['gravekeeper','blood_countess']))
tag('quinta/tags/blocks/helped_by_harvest_candle','#minecraft:crops',MC+'cocoa',MC+'sweet_berry_bush')
tag('minecraft/tags/blocks/needs_iron_tool',*qs(['quintium_block']))
tag('quinta/tags/blocks/filled_by_condenser','#forge:chests','#forge:barrels','#minecraft:shulker_boxes')
for kind in ('blocks','items'):
    tag(f'forge/tags/{kind}/storage_blocks/quintium',Q+'quintium_block'); tag(f'forge/tags/{kind}/storage_blocks','#forge:storage_blocks/quintium')
tag('minecraft/tags/items/bookshelf_books',Q+'book_of_quint')
tag('minecraft/tags/items/swords',*qs(['ritual_dagger','reapers_scythe']))
tag('quinta/tags/blocks/ritual_candles','#minecraft:candles','#minecraft:candle_cakes',*qs(['dripping_candles','skull_candle','candelabra','ward_candle','harvest_candle']))
tag('forge/tags/items/ingots/quintium',INGOT); tag('forge/tags/items/ingots','#forge:ingots/quintium')

# ---- the dead: where they sleep, and what they leave ----
import haunted
FILES.update(haunted.files())
def rolls(low,high=None): return low if high is None else {'type':'minecraft:uniform','min':low,'max':high}
def loot(item,low=1,high=None,weight=None,*functions):
    count=[] if (low,high)==(1,None) else [{'function':'minecraft:set_count','count':rolls(low,high)}]
    return {'type':'minecraft:item','name':item,**({'weight':weight} if weight else {}),**({'functions':[*count,*functions]} if count or functions else {})}
def pool(entries,times=1,*conditions): return {'rolls':times,'entries':entries,**({'conditions':list(conditions)} if conditions else {})}
reaper={'function':'minecraft:set_enchantments','enchantments':{Q+'soul_reaper':1}}
more={'function':'minecraft:looting_enchant','count':rolls(0,2)}; chance=lambda k:{'condition':'minecraft:random_chance','chance':k}
def dies(name,*pools): w(f'data/quinta/loot_tables/entities/{name}',{'type':'minecraft:entity','pools':list(pools)})
dies('gravekeeper',pool([loot(Q+'reapers_scythe')]),pool([loot(SOUL,8,12,None,more)]),pool([loot(MC+'bone',4,9)]),pool([loot(MC+'book',1,None,None,reaper)],1,chance(.5)))
dies('blood_countess',pool([loot(Q+'blood_chalice')]),pool([loot(SOUL,8,12,None,more)]),pool([loot(MC+'redstone',6,12)]),pool([loot(MC+'book',1,None,None,reaper)],1,chance(.5)))
dies('nosferatu',pool([loot(MC+'bone',0,2,None,more)]),pool([loot(MC+'redstone',0,2,None,more)]),pool([loot(SOUL)],1,{'condition':'minecraft:killed_by_player'},chance(.25)))
def treasure(name,*own):
    w(f'data/quinta/loot_tables/chests/{name}',{'type':'minecraft:chest','pools':[
        pool([loot(INGOT,2,6,8),loot(SOUL,1,3,8),loot(Q+'copper_quint_coin',3,9,8),loot(Q+'iron_quint_coin',1,3,4),loot(MC+'gold_ingot',2,6,6),loot(MC+'experience_bottle',2,5,5),loot(MC+'name_tag',1,None,2),
              loot(MC+'saddle',1,None,2),loot(MC+'book',1,None,1,reaper),*own],rolls(4,6)),
        pool([loot(MC+'bone',1,4,5),loot(MC+'cobweb',1,3,3),loot(MC+'candle',1,4,4),loot(Q+'dripping_candles',1,2,3),loot(Q+'skull_candle',1,None,3)],rolls(2,4))]})
treasure('forgotten_crypt',loot(MC+'iron_ingot',2,6,6),loot(MC+'coal',3,8,5),loot(MC+'soul_lantern',1,3,4),loot(MC+'diamond',1,2,2))
treasure('blood_chapel',loot(MC+'glass_bottle',2,5,4),loot(MC+'redstone',4,10,5),loot(MC+'golden_apple',1,None,2),loot(Q+'candelabra',1,None,3),loot(MC+'ender_pearl',1,2,3))

# ---- goals: advancements of the game itself, on a tab of their own ----
GOALS={}
has=lambda *items: {'trigger':'minecraft:inventory_changed','conditions':{'items':[{'items':[Q+i for i in items]}]}}
def feat(what,item=None,at_least=None):
    asks={}
    if item: asks['item']={'items':[item]}
    if at_least is not None: asks['at_least']=at_least
    return {'trigger':Q+what,**({'conditions':asks} if asks else {})}
def placed(block,side,other):
    """Placing one of these blocks, with one of the others above (1) or below it (-1)."""
    at=lambda blocks,**where: {'condition':'minecraft:location_check',**where,'predicate':{'block':{'blocks':blocks}}}
    return {'trigger':'minecraft:placed_block','conditions':{'location':[at(block),at(other,offsetY=side)]}}
def goal(name,parent,icon,title,text,frame='task',either=False,**criteria):
    display={'icon':{'item':icon},'title':{'translate':f'advancements.quinta.{name}.title'},'description':{'translate':f'advancements.quinta.{name}.description'},'frame':frame}
    if parent is None: display.update(background=Q+'textures/gui/goals.png',show_toast=False,announce_to_chat=False)
    o={'display':display,'criteria':criteria}
    if parent: o={'parent':Q+'goals/'+parent,**o}
    if either: o['requirements']=[list(criteria)]
    if frame=='challenge': o['rewards']={'experience':100}
    w(f'data/quinta/advancements/goals/{name}',o)
    GOALS[f'advancements.quinta.{name}.title']=title; GOALS[f'advancements.quinta.{name}.description']=text
metals=('copper','iron','golden','diamond','emerald')
goal('root',None,Q+'quintium_block','Quinta','Turn what you have into what you need',start={'trigger':'minecraft:tick'})
goal('forbidden_reading','root',Q+'book_of_quint','Forbidden Reading','Make a Book of Quint. It explains everything',book=has('book_of_quint'))
goal('fifth_element','root',INGOT,'The Fifth Element','Make Quintium out of five things from the mine',ingot=has('quintium_ingot'))
goal('heart_of_magic','fifth_element',CORE,'The Heart of Magic','Make a Quint Core. Much of what comes next takes one',core=has('quint_core'))
# trading
goal('everything_has_a_price','heart_of_magic',Q+'exchange_table','Everything Has a Price','Make an Exchange Table and sell something',sold=feat('sell'))
goal('fair_trade','everything_has_a_price',MC+'emerald','Fair Trade','Buy something with your Quint',bought=feat('buy'))
goal('quintillionaire','fair_trade',MC+'gold_ingot','Quintillionaire','Save up 1,000,000 Quint','goal',quint=feat('own_quint',at_least=1000000))
goal('richer_than_the_king','quintillionaire',MC+'golden_helmet','Richer than the King','Save up 100,000,000 Quint','challenge',quint=feat('own_quint',at_least=100000000))
goal('wandering_trader','fair_trade',Q+'portable_exchange_table','Wandering Trader','Make a Portable Exchange Table. Now you can trade anywhere','goal',table=has('portable_exchange_table'))
goal('general_store','everything_has_a_price',MC+'barrel','General Store','Sell 100 different items','goal',items=feat('know_items',at_least=100))
goal('everything_must_go','general_store',MC+'bookshelf','Everything Must Go','Sell 500 different items','challenge',items=feat('know_items',at_least=500))
goal('cold_hard_quint','everything_has_a_price',Q+'copper_quint_coin','Cold, Hard Quint','Make a Quint Coin, so you can hold your Quint',coin=has(*(c+'_quint_coin' for c in COINS)))
goal('dragon_hoard','cold_hard_quint',Q+'golden_quint_coin',"The Dragon's Hoard",'Hold a full stack of Golden Quint Coins','challenge',
    coins={'trigger':'minecraft:inventory_changed','conditions':{'items':[{'items':[Q+'golden_quint_coin'],'count':{'min':64}}]}})
goal('open_for_business','everything_has_a_price',Q+'market_stall','Open for Business','Offer something for sale in a Market Stall',offer=feat('offer'))
# games of chance
goal('try_your_luck','heart_of_magic',Q+'roulette_table','Try Your Luck','Play for Quint at a Roulette Table or with a One-Armed Skeleton',played=feat('gamble',at_least=0))
goal('on_the_nose','try_your_luck',MC+'gold_nugget','On the Nose','Win with a bet on a single number at a Roulette Table','goal',won=feat('gamble',Q+'roulette_table',36))
goal('the_skeleton_smiles','try_your_luck',Q+'one_armed_skeleton','The Skeleton Smiles','Get 20 times your bet or more out of a One-Armed Skeleton','goal',won=feat('gamble',Q+'one_armed_skeleton',20))
# black magic
goal('soul_collector','fifth_element',SOUL,'You Reap What You Sow','Kill a monster with a Ritual Dagger and take its Soul',soul=has('soul'))
goal('heart_of_darkness','soul_collector',DARK,'Heart of Darkness','Make a Dark Core in a ritual at a Magic Circle. The machines need one',core=has('dark_core'))
goal('skeleton_crew','heart_of_darkness',MC+'skeleton_skull','Skeleton Crew','Let a Servant of Bone rise',called=feat('ritual',MC+'iron_sword'))
goal('cheating_death','skeleton_crew',MC+'totem_of_undying','Cheating Death','Make a Pact with Death','goal',signed=feat('ritual',MC+'paper'))
goal('the_dark_arts','heart_of_darkness',Q+'magic_circle','The Dark Arts','Do five different rituals','goal',rituals=feat('ritual',at_least=5))
goal('master_of_the_dark_arts','the_dark_arts',MC+'wither_skeleton_skull','Master of the Dark Arts','Do all twelve rituals','challenge',rituals=feat('ritual',at_least=12))
goal('red_sky_at_night','the_dark_arts',MC+'red_dye','Red Sky at Night','Call a Blood Moon, and get two Souls from every monster','goal',called=feat('ritual',MC+'red_dye'))
goal('night_of_the_living','red_sky_at_night',MC+'clock','Night of the Living','Kill 20 monsters under a Blood Moon and live until the morning','challenge',survived=feat('survive',at_least=20))
goal('grim_reaper','soul_collector',MC+'enchanted_book','Grim Reaper','Put Soul Reaper on a weapon of your own','goal',
    weapon={'trigger':'minecraft:inventory_changed','conditions':{'items':[{'enchantments':[{'enchantment':Q+'soul_reaper','levels':{'min':1}}]}]}})
kill=lambda who:{'trigger':'minecraft:player_killed_entity','conditions':{'entity':{'type':Q+who}}}
goal('rest_in_peace','soul_collector',Q+'reapers_scythe','Rest in Peace','Find a crypt, open the coffin and beat the Gravekeeper','challenge',beaten=kill('gravekeeper'))
goal('the_last_drop','rest_in_peace',Q+'blood_chalice','The Last Drop','Find a chapel, open the coffin and beat the Blood Countess','challenge',beaten=kill('blood_countess'))
goal('midnight_market','fair_trade',MC+'soul_lantern','Midnight Market','Buy something from the Night Trader','goal',deal=feat('deal'))
# light
goal('catch_the_sun','heart_of_darkness',Q+'collector','Catch the Sun','Make a Light Collector',collector=has(*collectors))
goal('night_shift','catch_the_sun',MC+'jack_o_lantern','Night Shift',"Sneak and put a Jack o'Lantern on a Light Collector, so it works at night too",either=True,
    lantern=placed([MC+'jack_o_lantern'],-1,qs(collectors)),collector=placed(qs(collectors),1,[MC+'jack_o_lantern']))
goal('enlightened','night_shift',Q+'collector_5','Enlightened','Make a Light Collector V','goal',collector=has('collector_5'))
goal('the_great_work','enlightened',MC+'diamond_block','The Great Work','Let four Light Collectors V feed one Condenser','challenge',collectors=feat('feed_condenser',Q+'collector_5',4))
goal('through_the_looking_glass','catch_the_sun',Q+'moon_lens','Through the Looking Glass','Put a lens in a Light Collector',fitted=feat('fit_lens'))
goal('for_a_rainy_day','catch_the_sun',Q+'quint_vessel','For a Rainy Day','Make a Quint Vessel, to keep what nobody needs yet',vessel=has('quint_vessel'))
goal('ghost_in_the_cage','heart_of_darkness',Q+'soul_collector','Ghost in the Cage','Be there when a Soul Collector catches a Soul',caught=feat('catch_soul'))
goal('out_of_thin_air','heart_of_darkness',Q+'condenser','Out of Thin Air','Make a Condenser and let it make something',made=feat('condense'))
goal('hands_off','out_of_thin_air',MC+'chest','Hands Off','Let a Condenser fill a chest by itself',filled=feat('fill_chest'))
goal('diamonds_from_daylight','hands_off',MC+'diamond','Diamonds from Daylight','Let a Condenser make a diamond','goal',diamond=feat('condense',MC+'diamond'))
# the other two things to make with a core
goal('bag_of_tricks','heart_of_magic',Q+'copper_pouch','Bag of Tricks','Make a pouch',pouch=has(*(m+'_pouch' for m in metals)))
goal('mixed_bag','bag_of_tricks',Q+'emerald_pouch','Mixed Bag','Make all five pouches','goal',**{m:has(m+'_pouch') for m in metals})
goal('under_lock_and_key','heart_of_magic',Q+'iron_chest','Under Lock and Key','Lock a chest of your own, so that nobody else gets in',locked=feat('lock_chest'))
goal('treasure_chamber','under_lock_and_key',Q+'emerald_chest','Treasure Chamber','Make all five chests','goal',**{m:has(m+'_chest') for m in metals})
goal('shapeshifter','heart_of_magic',Q+'shifting_stone','Shapeshifter','Change a block with the Shifting Stone',changed=feat('shift_blocks'))
goal('sweeping_change','shapeshifter',MC+'brush','Sweeping Change','Change 25 blocks at once with the Shifting Stone',changed=feat('shift_blocks',at_least=25))

goal('good_as_new','heart_of_magic',Q+'mending_charm','Good as New','Let a Mending Charm repair something completely',mended=feat('mend'))
# fire
goal('playing_with_fire','heart_of_darkness',Q+'alchemists_furnace','Playing with Fire',"Smelt something in an Alchemist's Furnace",smelted=feat('smelt'))
goal('sleep_tight','heart_of_darkness',Q+'ward_candle','Sleep Tight','Light a Ward Candle, so that no monsters appear around it',lit=feat('light_candle',Q+'ward_candle'))
goal('green_light','sleep_tight',Q+'harvest_candle','Green Light','Let a Harvest Candle help a crop to grow',grown=feat('grow_crop'))
goal('dark_and_cozy','forbidden_reading',Q+'skull_candle','Dark and Cozy','Make all ten decorations','goal',**{d:has(d) for d in
    ('gilded_planks','gilded_stairs','gilded_slab','parchment_block','red_damask','dripping_candles','skull_candle','candelabra','smoking_bottle','magic_circle')})

# title, what it does (four lines at most), and what you hear when it is done
RITUALS={f'ritual.quinta.{k}{e}':t for k,v in {
'dark_core':('Dark Core','Binds Souls to a Quint Core. Most machines need the Dark Core that comes out.','The Dark Core is ready'),
'soul_reaper':('Soul Reaper','Makes a book. Put it on a weapon with an anvil, and it takes Souls like the dagger does.','The book is written'),
'servant':('Servant of Bone','A skeleton rises and serves you. It fights at your side, and bones make it well.','Your servant has risen'),
'pale_horse':('Pale Horse','A horse of bones, tame and with a saddle on. It even walks under water.','The pale horse has come'),
'return':('Back from Death','Brings back the last animal of yours that died, as healthy as it ever was.','Welcome back'),
'vampire':('The Vampire','For 20 minutes you are fast, see in the dark and drink blood. But the sun burns you.','You thirst for blood'),
'evil_eye':('Evil Eye','For 10 minutes you see all monsters around you, even through walls.','Nothing hides from you now'),
'whispers':('Whispers','The dead tell where others sleep. You get a map to a crypt or a chapel.','The dead have spoken'),
'pact':('Pact with Death','When you die the next time, you keep your things and experience. Once.','Death has signed'),
'racing_sun':('Racing Sun','The sun races across the sky: from day to night, or from night to day.','The sun obeys you'),
'storm':('Call the Storm','Brings rain, thunder and lightning. If it rains already, the sky clears up.','The sky obeys you'),
'blood_moon':('Blood Moon','A red night with many more monsters, and two Souls in each. Nobody can sleep.','The next night will be red')}.items() for e,t in zip(('','.text','.done'),v)}
RITUALS['ritual.quinta.return.text.pet']='Brings back the last animal of yours that died: %s.'

L={
'itemGroup.quinta':'Quinta',
'block.quinta.quintium_block':'Block of Quintium',
'item.quinta.book_of_quint':'Book of Quint',
'item.quinta.quintium_ingot':'Quintium Ingot',
'item.quinta.quint_core':'Quint Core',
'item.quinta.soul':'Soul',
'item.quinta.dark_core':'Dark Core',
'item.quinta.ritual_dagger':'Ritual Dagger',
'item.quinta.reapers_scythe':"Reaper's Scythe",
'item.quinta.blood_chalice':'Blood Chalice',
'item.quinta.map_of_the_dead':'Map of the Dead',
**{f'item.quinta.{m.lower()}_lens':m+' Lens' for m in ('Sun','Moon','Far')},
'block.quinta.quint_vessel':'Quint Vessel',
'block.quinta.soul_collector':'Soul Collector',
'block.quinta.ancient_coffin':'Ancient Coffin',
'enchantment.quinta.soul_reaper':'Soul Reaper',
'enchantment.quinta.soul_reaper.desc':'Monsters that you kill with it leave their Soul behind.',
'entity.quinta.night_trader':'Night Trader',
'entity.quinta.nosferatu':'Nosferatu',
'entity.quinta.gravekeeper':'Gravekeeper',
'entity.quinta.blood_countess':'Blood Countess',
'entity.quinta.servant_of_bone':'Servant of Bone',
'effect.quinta.vampire':'Vampire',
'effect.quinta.evil_eye':'Evil Eye',
'item.quinta.shifting_stone':'Shifting Stone',
'item.quinta.portable_exchange_table':'Portable Exchange Table',
**{f'item.quinta.{m.lower()}_pouch':m+' Pouch' for m in ('Copper','Iron','Golden','Diamond','Emerald')},
**{f'block.quinta.{m.lower()}_chest':m+' Chest' for m in ('Copper','Iron','Golden','Diamond','Emerald')},
'block.quinta.exchange_table':'Exchange Table',
'block.quinta.condenser':'Condenser',
**{f'block.quinta.{b}':f'Light Collector {n}' for b,n in zip(collectors,'I II III IV V'.split())},
'block.quinta.alchemists_furnace':"Alchemist's Furnace",
'block.quinta.ward_candle':'Ward Candle',
'block.quinta.harvest_candle':'Harvest Candle',
'item.quinta.mending_charm':'Mending Charm',
**{f'item.quinta.{m.lower()}_quint_coin':m+' Quint Coin' for m in ('Copper','Iron','Golden')},
'block.quinta.market_stall':'Market Stall',
'block.quinta.roulette_table':'Roulette Table',
'block.quinta.one_armed_skeleton':'One-Armed Skeleton',
**{f'block.quinta.{b}':b.replace('_',' ').title() for b in ['gilded_planks','gilded_stairs','gilded_slab','parchment_block','red_damask']+ornaments},
'gui.quinta.search':'Search...',
'gui.quinta.turn_page':'Turn page',
'gui.quinta.sell':'Sell',
'gui.quinta.sell.tip':'Put items here to turn them into Quint. After that you can always buy them back.',
'gui.quinta.balance':'Balance',
'gui.quinta.amount':'%s Quint',
'gui.quinta.forget':'Forget',
'gui.quinta.forget.tip':'Click here with an item to remove it from the circle. You keep the item.',
'gui.quinta.filter.tip':'Click here with an item to only see things worth that much or less. Click with an empty hand to see everything.',
'gui.quinta.take':'Click: 1   Shift-click: a stack',
'gui.quinta.too_expensive':'Not enough Quint',
'gui.quinta.empty':'Sell an item',
'gui.quinta.no_match':'Nothing found',
'gui.quinta.in':'In',
'gui.quinta.out':'Out',
'gui.quinta.progress':'%s / %s Quint',
'gui.quinta.choose_target':'Choose what to make',
'gui.quinta.target':'Click here with the item you want to make. You keep the item.',
'gui.quinta.needs_quint':'Needs Quint',
'gui.quinta.furnace.pour':'Click: add Quint for %s items',
'gui.quinta.furnace.empty':'Right-click: take it back',
'gui.quinta.stall.price':'Price: %s Quint each',
'gui.quinta.stall.not_for_sale':'Not for sale',
'gui.quinta.stall.change':'Click to change it. With 0 it is not for sale.',
'gui.quinta.stall.write':'Price',
'gui.quinta.stall.earned':'Earned',
'gui.quinta.stall.earned.tip':'What others paid since your last visit. It is in your balance already.',
'gui.quinta.stall.owner':'This stall belongs to %s',
'gui.quinta.furnace.click':'Click to fill',
'gui.quinta.fed':'Light Collectors that bring Quint here: %s',
'gui.quinta.not_fed':'No Light Collector within %s blocks. Put one there, and Quint comes by itself.',
'gui.quinta.income':'Your Light Collectors around you: %s. Their Quint goes to your balance while you are here.',
'gui.quinta.no_income':'No Light Collector of yours within %s blocks. Put one there, and its Quint goes to your balance when you open this.',
'gui.quinta.per_second':'%s per second',
'gui.quinta.help.book':'Click to read more',
'gui.quinta.help.collector':'Catches light and turns it into Quint. Everything that runs on Quint within %s blocks takes what it needs by itself. The rest stays here for you.',
'gui.quinta.help.exchange_table':'Put things in the left circle to sell them. Everything you have sold once is for sale in the wheel, as often as you like.',
'gui.quinta.help.condenser':'Click the middle circle with the item you want. It is made out of Quint: from Light Collectors within %s blocks, or from things you put in on the left.',
'gui.quinta.help.alchemists_furnace':'Put things to smelt on the left. The fire burns Quint. Light Collectors within %s blocks bring it by themselves, or click the glass tube to use your own.',
'gui.quinta.help.market_stall':'Put in what you want to sell and click the tag below it to change the price. Others buy it here with their Quint.',
'gui.quinta.help.night_trader':'Sells things from far away for Quint. The Night Trader is gone at sunrise, and will not stay with somebody who fights.',
'gui.quinta.help.pouch':'Extra room for your things. All your pouches of this kind open the same space, and you keep it when you die.',
'gui.quinta.help.chest':'Lots of room for your things. Every chest has its own things in it. Condensers and furnaces next to it fill it by themselves. Click the lock to keep others out, or the button beside it to sort everything.',
'gui.quinta.chest.sort':'Sort',
'gui.quinta.chest.sort.tip':'Puts things of the same kind together, and makes full stacks of them.',
'gui.quinta.chest.open':'Everybody can open this chest',
'gui.quinta.chest.locked':'Only you can open this chest',
'gui.quinta.chest.lock':'Click to lock it. Then nobody else can open or break it, and hoppers cannot take things out.',
'gui.quinta.chest.unlock':'Click to unlock it.',
'gui.quinta.chest.owner':'It belongs to %s',
'message.quinta.chest.locked':'This chest is locked. It belongs to %s.',
'gui.quinta.collector.basin':'What the blocks around it do not need stays here, until you take it.',
'gui.quinta.collector.full':'It is full',
'gui.quinta.collector.full.tip':'There is no room for more. Take it out, or put something next to it that uses Quint.',
'gui.quinta.collector.light':'Light: %s of 15',
'gui.quinta.collector.take':'Take it',
'gui.quinta.collector.take.tip':'Adds this Quint to your balance. Sneak and right-click the collector to do it even faster.',
'gui.quinta.collector.balance':'Your balance: %s Quint',
'gui.quinta.collector.near.title':'Shares its Quint with',
'gui.quinta.collector.near':'%s within %s blocks',
'gui.quinta.collector.not_near':'None within %s blocks',
'gui.quinta.collector.feeds':'Takes the Quint it needs by itself.',
'gui.quinta.collector.pays':'Open it, and this Quint goes to your balance by itself.',
'gui.quinta.collector.no_lens':'No lens',
'gui.quinta.collector.no_lens.tip':'Use a Sun, Moon or Far Lens on the collector to put it in here.',
'gui.quinta.collector.lens.tip':'Use the same lens on the collector to take it out.',
'gui.quinta.weather.moonlight':'The moon shines',
'gui.quinta.weather.moonlight.tip':'The Moon Lens makes twice as much as the sun would, and four times as much under a Blood Moon.',
'gui.quinta.weather.moon_day':'It waits for the moon',
'gui.quinta.weather.moon_day.tip':'By day the Moon Lens lets through only half of the light.',
'gui.quinta.weather.sun':'Full sunlight',
'gui.quinta.weather.sun.tip':'It cannot go any faster.',
'gui.quinta.weather.rain':'It is raining',
'gui.quinta.weather.rain.tip':'Clouds take away some of the light. Lamps next to it help.',
'gui.quinta.weather.low':'The sun is low',
'gui.quinta.weather.low.tip':'It goes fastest in the middle of the day.',
'gui.quinta.weather.night':'It is night',
'gui.quinta.weather.night.tip':"The moon gives only a little light. With a Jack o'Lantern on top it works at full speed, day and night.",
'gui.quinta.weather.shade':'Not enough light',
'gui.quinta.weather.shade.tip':"Something is in the way of the sun. Put it under the open sky, or put a Jack o'Lantern on top.",
'gui.quinta.weather.lamps':'Light of lamps',
'gui.quinta.weather.lamps.tip':'Lamps work day and night. The closer they are, the more light it gets.',
'gui.quinta.weather.covered':'It is covered',
'gui.quinta.weather.covered.tip':'The block on top keeps out all light. Take it away, or put something there that gives light itself.',
**RITUALS,
'gui.quinta.help.roulette_table':'Choose a coin and click on the cloth to bet it on where the ball is going to fall. Right-click takes it back. Then let the ball roll. This is only about Quint, and in the long run you lose a little.',
'gui.quinta.help.one_armed_skeleton':'Choose a coin and pull the arm. The list on the left shows what two or three of the same picture bring in. This is only about Quint, and in the long run you lose a little.',
'gui.quinta.game.coin':'Click to play with this coin',
'gui.quinta.game.win':'You get %s Quint',
'gui.quinta.game.lose':'Nothing this time',
'gui.quinta.game.balance':'Your Quint: %s',
'gui.quinta.game.highest':'The highest bet here is %s Quint.',
'gui.quinta.game.too_poor':'You do not have enough Quint.',
'gui.quinta.game.busy':'Wait until it is over.',
'gui.quinta.roulette.clear':'Take back all your coins',
'gui.quinta.roulette.waiting':'Your coins are on the table. The ball rolls as soon as everybody is ready.',
'gui.quinta.roulette.waiting.short':'Your bets are in',
'gui.quinta.roulette.no_bets':'Put some coins on the cloth first.',
'gui.quinta.roulette.spin':'Spin',
'gui.quinta.roulette.spin.tip':'Bet %s Quint and let the ball roll. The space bar does the same.',
'gui.quinta.roulette.from_to':'%s to %s',
'gui.quinta.roulette.column':'The numbers next to it',
'gui.quinta.roulette.even':'Even','gui.quinta.roulette.odd':'Odd',
'gui.quinta.roulette.even.numbers':'Even numbers','gui.quinta.roulette.odd.numbers':'Odd numbers',
'gui.quinta.roulette.red.numbers':'Red numbers','gui.quinta.roulette.black.numbers':'Black numbers',
'gui.quinta.roulette.number.red':'%s Red','gui.quinta.roulette.number.black':'%s Black',
'gui.quinta.roulette.pays':'You get %s times your bet if it wins',
'gui.quinta.roulette.bet':'Your bet: %s Quint',
'gui.quinta.roulette.put':'Click: add %s',
'gui.quinta.roulette.take':'Right-click: take it back',
'gui.quinta.roulette.rolling':'The ball is rolling',
'gui.quinta.roulette.place':'Place your bets',
'gui.quinta.roulette.last_call':'Last call: %s',
'gui.quinta.roulette.total':'On the table: %s',
'gui.quinta.skeleton.pictures':'%s, %s, %s',
**{f'gui.quinta.skeleton.{k}':v for k,v in {'bone':'Bone','candle':'Candle','bat':'Bat','eye':'Evil Eye','moon':'Blood Moon','core':'Quint Core'}.items()},
'gui.quinta.skeleton.two':'Two of them: %s Quint',
'gui.quinta.skeleton.three':'Three of them: %s Quint',
'gui.quinta.skeleton.pull':'Pull the arm',
'gui.quinta.skeleton.pull.tip':'Bet %s Quint. The space bar does the same.',
'gui.quinta.skeleton.turning':'The reels are turning',
'gui.quinta.skeleton.start':'Choose a coin and pull the arm',
'message.quinta.game.off':'Games of chance are switched off in this world',
'gui.quinta.help.ritual':'Choose a ritual on the left. It takes the five things on the star, Souls, Quint and some of your blood. Candles have to burn around the circle.',
'gui.quinta.ritual.begin':'Begin',
'gui.quinta.ritual.begin.tip':'It takes eight seconds. Stay close, and do not let a candle go out. If it fails you get back everything but your blood.',
'gui.quinta.ritual.souls':'%s Souls',
'gui.quinta.ritual.souls.tip':'You have %s. Monsters leave them behind when you kill them with a Ritual Dagger.',
'gui.quinta.ritual.quint.tip':'You have %s.',
'gui.quinta.ritual.candles':'%s burning candles',
'gui.quinta.ritual.candles.tip':'There are %s now. Light candles within four blocks of the circle. Several candles on one block count as one.',
'gui.quinta.ritual.blood':'%s hearts of your own blood',
'gui.quinta.ritual.blood.tip':'You need more than that, or it would kill you.',
'gui.quinta.ritual.offering':'The ritual takes one.',
'gui.quinta.ritual.no_offering':'You do not have this yet.',
'gui.quinta.ritual.missing.offering':'You do not have all five offerings.',
'gui.quinta.ritual.missing.souls':'You do not have enough Souls.',
'gui.quinta.ritual.missing.quint':'You do not have enough Quint.',
'gui.quinta.ritual.missing.candles':'Not enough candles burn around the circle. Light %s more.',
'gui.quinta.ritual.missing.blood':'You do not have enough blood. Eat something and wait until you are better.',
'message.quinta.ritual.too_far':'The ritual failed: you were too far away',
'message.quinta.ritual.candle':'The ritual failed: a candle went out',
'message.quinta.ritual.no_quint':'The ritual failed: you do not have enough Quint any more',
'message.quinta.ritual.problem.off':'This ritual is switched off in this world.',
'message.quinta.ritual.problem.no_pet':'None of your animals has died.',
'message.quinta.ritual.problem.pact_already':'You have a pact with death already.',
'message.quinta.ritual.problem.no_sky':'This only works in the Overworld.',
'message.quinta.ritual.problem.moon_already':'The next night is going to be red already.',
'message.quinta.ritual.problem.no_places':'There are no crypts or chapels in this world.',
'message.quinta.whispers.silent':'The dead are silent. There is nothing left to find around here.',
'message.quinta.chalice.empty':'It takes a Soul to fill the chalice',
'message.quinta.coffin.empty':'The coffin is empty, until a Blood Moon fills it again',
'message.quinta.coffin.peaceful':'You hear somebody breathe in there. In this peaceful world they stay asleep.',
'message.quinta.lens.out':'You take out the lens',
'message.quinta.vessel':'%s of %s Quint. Sneak and right-click to take it.',
'message.quinta.soul_collector.waits':'It waits for a monster to die within %s blocks',
'message.quinta.soul_collector.no_quint':'It needs Quint. A Light Collector or a Quint Vessel nearby can bring it.',
'message.quinta.trader.comes':'You hear a bell. Somebody walks around with a lantern',
'message.quinta.trader.gone':'The Night Trader does not like that',
'message.quinta.red_moon.omen':'The moon looks strange tonight...',
'message.quinta.red_moon.midnight':'Midnight. Something hunts you',
'message.quinta.red_moon.survived':'You lived through the Blood Moon. Monsters killed: %s, reward: %s Quint.',
'message.quinta.red_moon.rises':'The Blood Moon rises',
'message.quinta.red_moon.sets':'The Blood Moon is gone',
'message.quinta.red_moon.awake':'You cannot sleep under a Blood Moon',
'message.quinta.pact.kept':'Death kept its word. You have all your things back.',
'message.quinta.feeds':'Things within %s blocks that take Quint from it: %s',
'message.quinta.feeds_nothing':'Nothing within %s blocks uses Quint yet. Right-click it to take the Quint yourself.',
'message.quinta.fed':'Light Collectors within %s blocks that bring Quint here: %s',
'message.quinta.not_fed':'No Light Collector within %s blocks yet. You can also use your own Quint.',
'message.quinta.collected':'+%s Quint (balance: %s)',
'message.quinta.collecting':'Still empty. Now making %s Quint per second.',
'message.quinta.no_light':'No light on top, so no Quint.',
'message.quinta.area':'Area: %s x %s',
'message.quinta.too_poor':'Not enough Quint: %s per block.',
'message.quinta.balance':'%s now has %s Quint',
'message.quinta.candle.added':'-%s Quint. It can burn for %s minutes.',
'message.quinta.candle.minutes':'It can burn for %s minutes.',
'message.quinta.candle.full':'Full. It can burn for %s minutes.',
'message.quinta.candle.free':'Lit',
'message.quinta.candle.no_quint':'Not enough Quint to burn. A Light Collector nearby can feed it too.',
'message.quinta.candle.out':'Out. You got %s Quint back.',
'message.quinta.candle.dark':'Out',
'message.quinta.charm.awake':'The charm is awake',
'message.quinta.charm.asleep':'The charm is asleep',
'message.quinta.stall.sold':'%s bought %s x %s for %s Quint',
'tooltip.quinta.value':'Value: %s Quint',
'tooltip.quinta.stack_value':'Whole stack: %s Quint',
'tooltip.quinta.collector':'Up to %s Quint per second in full light',
'tooltip.quinta.condenser':'Puts finished items in a chest next to it',
'tooltip.quinta.alchemists_furnace':'Smelts with Quint instead of coal',
'tooltip.quinta.ward_candle':'No monsters appear around it while it burns',
'tooltip.quinta.harvest_candle':'Crops around it grow faster while it burns',
'tooltip.quinta.soul':'Monsters leave it behind when you kill them with a Ritual Dagger',
'tooltip.quinta.dark_core':'Made in a ritual at a Magic Circle',
'tooltip.quinta.ritual_dagger':'Monsters killed with it leave their Soul behind',
'tooltip.quinta.reapers_scythe':'Slow and wide. Takes the Souls of all it kills',
'tooltip.quinta.blood_chalice':'Drink a Soul from it to get four hearts back',
'tooltip.quinta.sun_lens':'Twice as much Quint in full sunlight',
'tooltip.quinta.moon_lens':'Works at night: twice as much as in the sun',
'tooltip.quinta.far_lens':'The collector reaches twice as far',
'tooltip.quinta.lens':'Use it on a Light Collector to put it in',
'tooltip.quinta.quint_vessel':'Keeps the Quint that nobody needs yet',
'tooltip.quinta.soul_collector':'Catches some of the Souls of monsters that die nearby',
'tooltip.quinta.magic_circle':'Use it to do a ritual. Candles have to burn around it',
'tooltip.quinta.mending_charm':'Slowly repairs what you carry',
'tooltip.quinta.mending_charm.awake':'Awake. Use it to put it to sleep',
'tooltip.quinta.mending_charm.asleep':'Asleep. Use it to wake it up',
'tooltip.quinta.coin':'Use it to add it to your Quint',
'tooltip.quinta.coin.stack':'Sneak to add the whole stack',
'tooltip.quinta.roulette_table':'Bet Quint on where the ball falls',
'tooltip.quinta.one_armed_skeleton':'Bet Quint and pull its arm',
'tooltip.quinta.market_stall':'Sells your things to other players',
'tooltip.quinta.pouch.slots':'%s slots',
'tooltip.quinta.pouch.shared':'Shared by all your pouches of this kind',
'tooltip.quinta.pouch.safe':'You keep what is inside when you die',
'tooltip.quinta.chest.lock':'You can lock it, so nobody else gets in',
'tooltip.quinta.stone.use':'Use on a block to change it',
'tooltip.quinta.stone.sneak':'Sneak to go back one step',
'tooltip.quinta.stone.air':'Use in the air to resize (now %s x %s)',
'tooltip.quinta.book':'Read how everything in Quinta works',
'tooltip.quinta.portable_table':'Buy and sell anywhere',
**{'guide.quinta.'+k:v for k,v in {
'look_up':'Click to look it up',
'no_recipe':'You cannot craft this in this world.',
'book':'Book of Quint',
'motto':'Turn what you have into what you need.',
'goals':'See your goals',
'goals.key':'Or press %s at any time',
'contents':'Contents',
'quint':'Quint',
'quint.value':'Almost every item is worth Quint. Point at an item to see how much.',
'quint.use':'Sell what you have too much of, and buy what you need.',
'first_steps':'First Steps',
'first_steps.quintium':'Make Quintium, the green metal.',
'first_steps.table':'Build an Exchange Table to trade.',
'first_steps.souls':'Take Souls with a Ritual Dagger.',
'first_steps.dark_core':'Make a Dark Core in a ritual.',
'first_steps.collector':'Make Quint with Light Collectors.',
'quintium':'Quintium',
'quintium.text':'Put the five things in the grid in any order. Nine ingots make a block.',
'quint_core':'Quint Core',
'quint_core.text':'The heart of all magic here. These need one:',
'exchange_table':'Exchange Table',
'exchange_table.text':'Turns items into Quint and back. Every table opens your own wheel.',
'portable_exchange_table.text':'Buy and sell anywhere. Use it to open your wheel.',
'trade':'Buy and Sell',
'trade.sell.lead':'Sell:','trade.sell':'put items in the left circle. The table remembers them.',
'trade.buy.lead':'Buy:','trade.buy':'click an item in the wheel, or shift-click for a stack.',
'trade.filter.lead':'Filter:','trade.filter':'click the middle with an item to hide what is worth more.',
'trade.forget.lead':'Forget:','trade.forget':'click the red cross with an item to take it off the wheel.',
'quint_coins':'Quint Coins',
'quint_coins.text':'Quint that you can hold in your hand. This one is worth %s.',
'paying':'Paying with Coins',
'paying.take.lead':'Take:','paying.take':'use a coin once. From then on you can buy them in the wheel.',
'paying.give.lead':'Give:','paying.give':'hand them to a friend or put them in a chest, like any other item.',
'paying.add.lead':'Keep:','paying.add':'use a coin to add it to your Quint. Sneak to add the whole stack.',
'market_stall':'Market Stall',
'market_stall.text':'Other players buy your things here with their Quint, even when you are away.',
'market_stall.shown':'Some of it lies on the counter.',
'keeping_shop':'Keeping Shop',
'keeping_shop.sell.lead':'Sell:','keeping_shop.sell':'put in what you want to sell.',
'keeping_shop.price.lead':'Price:','keeping_shop.price':'click the tag below it to change the price. With 0 it is not for sale.',
'keeping_shop.earn.lead':'Earn:','keeping_shop.earn':'you get your Quint when you open the stall.',
'keeping_shop.safe.lead':'Safe:','keeping_shop.safe':'nobody else can empty it or take it down.',
'black_magic':'Black Magic',
'black_magic.text':'Monsters that you kill with a Ritual Dagger leave their Soul behind. Every ritual takes some.',
'souls':'Souls',
'souls.take.lead':'Take:','souls.take':'kill a monster with the dagger in your hand. Other weapons need Soul Reaper.',
'souls.more.lead':'More:','souls.more':'strong monsters have two. Looting and a Blood Moon help too.',
'magic_circle':'Magic Circle',
'magic_circle.text':'Put it on the floor and right-click it to choose a ritual.',
'magic_circle.water':'Water washes it away.',
'doing':'Doing a Ritual',
'doing.candles.lead':'Candles:','doing.candles':'light them within four blocks of the circle.',
'doing.offerings.lead':'Offerings:','doing.offerings':'carry the five things with you. It takes one of each.',
'doing.stay.lead':'Stay:','doing.stay':'it takes eight seconds. Do not walk away.',
'doing.fail.lead':'Failed:','doing.fail':'you get back everything but your blood.',
'rituals':'Twelve Rituals',
'what_it_takes':'What It Takes',
'ritual.candles':'%s candles','ritual.hearts':'%s hearts',
'dark_core':'Dark Core',
'dark_core.text':'A Quint Core with Souls bound to it. These need one:',
'servant':'Servant of Bone',
'servant.fight.lead':'Fights:','servant.fight':'what you attack, and what attacks you.',
'servant.sit.lead':'Sits:','servant.sit':'when you right-click it, until you do it again.',
'servant.arm.lead':'Wears:','servant.arm':'the weapon and armor you give it. Sneak with an empty hand to take all of it back.',
'servant.heal.lead':'Heals:','servant.heal':'when you give it a bone.',
'the_dead':'The Dead',
'the_dead.where.lead':'Where:','the_dead.where':'crypts and chapels stand in forests, plains and swamps.',
'the_dead.map.lead':'Map:','the_dead.map':'Whispers, a ritual, leads you there. The Night Trader sells one too.',
'the_dead.coffin.lead':'Coffin:','the_dead.coffin':'open it only when you are ready to fight.',
'the_dead.again.lead':'Again:','the_dead.again':'a Blood Moon fills the coffins again.',
'soul_reapers':'Soul Reapers',
'soul_reapers.book.lead':'Book:','soul_reapers.book':'a ritual makes a book. Put it on a sword, axe, bow, crossbow or trident with an anvil.',
'soul_reapers.levels.lead':'Levels:','soul_reapers.levels':'I takes half of the Souls, II takes all, and III often finds one more.',
'soul_reapers.bows.lead':'More:','soul_reapers.bows':'two of the same level make the next one.',
'gravekeeper':'Gravekeeper',
'gravekeeper.fight.lead':'Fight:','gravekeeper.fight':'stay out of the ring of fire, and break the line of his chain.',
'gravekeeper.scythe.lead':'Scythe:','gravekeeper.scythe':'hits wide and takes all Souls.',
'countess':'Blood Countess',
'countess.fight.lead':'Fight:','countess.fight':'every bite makes her well. Look behind you, and leave the pools of blood.',
'countess.chalice.lead':'Chalice:','countess.chalice':'turns a Soul into four hearts.',
'blood_moon':'Blood Moon',
'blood_moon.when.lead':'When:','blood_moon.when':'after the ritual, or now and then at full moon.',
'blood_moon.monsters.lead':'Monsters:','blood_moon.monsters':'more and stronger, with two Souls each.',
'blood_moon.midnight.lead':'Midnight:','blood_moon.midnight':'Nosferatu come for you. They climb walls.',
'blood_moon.morning.lead':'Morning:','blood_moon.morning':'live until then, and every kill pays Quint.',
'night_trader':'Night Trader',
'night_trader.when.lead':'When:','night_trader.when':'some nights you hear a bell. Look for a blue lantern.',
'night_trader.sells.lead':'Sells:','night_trader.sells':'maps, Souls, and things from far away.',
'night_trader.manners.lead':'Manners:','night_trader.manners':'one blow, and you will not see them again that night.',
'lenses':'Lenses',
'sun_lens.text':'Twice as much Quint in full sunlight.',
'moon_lens.text':'Works at night, twice as fast as in the sun. By day only half.',
'far_lens.text':'The collector reaches twice as far.',
'lenses.use':'Use it on a collector.',
'keeping':'Keeping It',
'quint_vessel.text':'Keeps up to %s Quint, and shares it around itself at night or further away.',
'soul_collector.text':'Catches 1 in 4 Souls of what dies within %s blocks, for %s Quint each.',
'light_collectors':'Light Collectors',
'taking':'Taking Quint',
'taking.look.lead':'Look:','taking.look':'right-click a collector to see how much light and Quint it has.',
'taking.take.lead':'Take:','taking.take':'click the button there. Or sneak and right-click the collector.',
'taking.others.lead':'Others:','taking.others':'can take it too, so put it where only you can come.',
'together':'Working Together',
'together.takes':'These take the Quint they need from collectors within %s blocks:',
'together.pays':'Open one of these, and the Quint of your collectors around it is yours:',
'games':'Games of Luck',
'roulette_table.text':'Bet Quint on where the ball falls. Friends can play along.',
'one_armed_skeleton.text':'Bet Quint, pull its arm and see where the three reels stop.',
'playing':'Playing',
'playing.roulette.lead':'Roulette:','playing.roulette':'a number pays 36 times your bet, a dozen or a column 3 times, the rest 2 times.',
'playing.skeleton.lead':'Skeleton:','playing.skeleton':'its menu shows what two or three of the same picture pay.',
'playing.luck.lead':'Luck:','playing.luck':'in the long run you lose about 3 of 100 Quint at the table, and 6 at the skeleton.',
'light_collectors.text':'Makes Quint out of light. Right-click to see how it is doing.',
'light':'Catching Light',
'light.rates':'Quint per second',
'light.sun':'Sun','light.rain':'Rain','light.night':'Night',
'light.lantern':"Sneak to put a Jack o'Lantern on top for full speed, even at night or in a cave.",
'light.full':'It is full after 20 minutes of sun.',
'condenser':'Condenser',
'condenser.text':'Keeps making the item you choose out of Quint.',
'condenser.hoppers':'Hoppers can fill and empty it too.',
'condensing':'Condensing',
'condensing.choose.lead':'Choose:','condensing.choose':'click the circle with the item you want. You keep it.',
'condensing.feed.lead':'Feed:','condensing.feed':'Light Collectors nearby bring Quint. You can also put in things you have too much of.',
'condensing.chest.lead':'Chest:','condensing.chest':'finished items go into a chest, barrel or shulker box on any side. No hopper needed.',
'small_setup':'Small Setup',
'small_setup.text':'A collector, a Condenser and a chest, side by side.',
'big_setup':'Big Setup',
'big_setup.text':'Four at level V make a diamond every %s seconds.',
'alchemists_furnace':'Burning Quint',
'alchemists_furnace.text':"An Alchemist's Furnace smelts with Quint instead of coal.",
'alchemists_furnace.speed':'It takes %s Quint and %s seconds for each item.',
'feeding':'Feeding the Fire',
'feeding.tube.lead':'Quint:','feeding.tube':'click the glass tube to add some. Right-click to take it back.',
'feeding.collector.lead':'Collector:','feeding.collector':'put one nearby, and the fire keeps going by itself.',
'feeding.chest.lead':'Chest:','feeding.chest':'what is ready goes into a chest or barrel next to it.',
'feeding.hopper.lead':'Hoppers:','feeding.hopper':'they can fill and empty it too.',
'magic_candles':'Magic Candles',
'ward_candle.text':'No monsters appear within %s blocks. Burns %s Quint an hour.',
'harvest_candle.text':'Crops within %s blocks grow faster. Each time costs %s Quint.',
'burning':'How They Burn',
'burning.light.lead':'Light:','burning.light':'right-click it. Every time adds Quint for one hour, up to ten.',
'burning.out.lead':'Put out:','burning.out':'sneak and right-click. You get back what is left.',
'burning.feed.lead':'Feed:','burning.feed':'a Light Collector nearby keeps it burning.',
'burning.spawners.lead':'Spawners:','burning.spawners':'a Ward Candle does not stop those.',
'pouches':'Pouches',
'pouches.text':'Takes extra items along. Use it to open it.',
'pocket':'Inside a Pouch',
'pocket.slots':'%s: %s slots',
'pocket.shared':'Two of one kind open the same space.',
'pocket.safe':'You keep what is inside when you die.',
'pocket.nested':'A pouch does not fit in a pouch.',
'chests':'Chests',
'chests.text':'Lots of room in a block.',
'chests.sort':'The button beside the lock sorts everything.',
'lock':'Lock and Key',
'lock.turn.lead':'Lock:','lock.turn':'click the padlock. Then nobody else can open or break it.',
'lock.hoppers.lead':'Hoppers:','lock.hoppers':'can fill a locked chest, but not empty it.',
'shifting_stone':'Shifting Stone',
'shifting_stone.text':'Changes a block into the next one like it.',
'shifting_stone.price':'If that one is worth more, you pay the difference.',
'shifting':'Shifting Blocks',
'shifting.use':'Use it on a block to change it. Sneak to go one step back.',
'shifting.size':'Use it in the air to change 1, 9 or 25 blocks at once.',
'mending_charm':'Mending Charm',
'mending_charm.text':'Slowly repairs the tools and armor you carry.',
'mending_charm.price':'It works from anywhere in your inventory.',
'mending':'Mending',
'mending.cost.lead':'Price:','mending.cost':'to repair half of a tool takes half of its value in Quint.',
'mending.hands.lead':'Hands:','mending.hands':'it leaves alone what you are holding.',
'mending.sleep.lead':'Sleep:','mending.sleep':'use the charm to put it to sleep. Use it again to wake it up.',
'decoration':'Decoration',
'decoration.text':'Dark wood, paper and cloth, for a room like an old library.',
'candles':'Candles and More',
'candles.text':'Click a candle to light it or put it out.',
}.items()},
**GOALS,
}
w('assets/quinta/lang/en_us',L)
def missing_texts(java):
    """Every text that the code asks for must exist."""
    src=''.join(open(os.path.join(r,n),encoding='utf-8').read() for r,_,fs in os.walk(java) for n in fs)
    used=set(re.findall(r'"((?:gui|guide|message|tooltip|itemGroup|block|item)\.quinta[\w.]*)"',src)); used={k for k in used if not k.endswith('.')}|{f'gui.quinta.weather.{w}{t}' for w in 'sun rain low night shade lamps covered moonlight moon_day'.split() for t in('','.tip')}|{'ritual.quinta.'+r.lower()+e for r in re.findall(r'^    ([A-Z_]+)\(\d+, [\d_]+, \d, \d',src,re.M) for e in('','.text','.done')}|{'message.quinta.ritual.problem.'+p.strip().lower() for p in re.search(r'        NONE, ([A-Z_, ]+);',src).group(1).split(',')}|{'tooltip.quinta.'+n for n in re.findall(r'"(\w+)",\s*\(\) -> new TaleItem',src)}|{'gui.quinta.help.'+h for h in re.findall(r'addHelp\([^"]*"(\w+)"',src)}
    return sorted(used-set(L))
