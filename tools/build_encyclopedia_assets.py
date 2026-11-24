from pathlib import Path
import json,collections,zipfile,random
from PIL import Image,ImageDraw
P=Path(__file__).resolve().parents[1];R=P.parents[1];O=P/'build/encyclopedia-assets';O.mkdir(parents=True,exist_ok=True);D=P/'economy_analysis/runtime'
items={x['id']:x for x in json.loads((D/'items.json').read_text(encoding='utf8'))};rs=json.loads((D/'recipes.json').read_text(encoding='utf8'));tags=json.loads((D/'tags.json').read_text(encoding='utf8'))['items'];ids=json.loads((P/'src/main/resources/data/harvesttrade/culinary_knowledge.json').read_text())['dishes'];by=collections.defaultdict(list)
for r in rs:by[r.get('result',{}).get('id')].append(r)
roots={ 'ocean':set('minecraft:'+x for x in ['cod','salmon','tropical_fish','pufferfish','kelp','dried_kelp','ink_sac','glow_ink_sac','nautilus_shell','turtle_egg']), 'nether':set('minecraft:'+x for x in ['crimson_fungus','warped_fungus','nether_wart','ghast_tear','blaze_powder','magma_cream','crimson_roots','warped_roots']), 'end':{'minecraft:chorus_fruit','minecraft:popped_chorus_fruit','minecraft:chorus_flower','minecraft:dragon_breath','minecraft:dragon_egg'}}
for k,v in tags.items():
 if any(k==x or k.startswith(x+'/') for x in ['forge:raw_fishes','forge:cooked_fishes','crabbersdelight:raw_seafood','forge:crabs','forge:raw_shrimp','forge:raw_squid','forge:cooked_squid']):roots['ocean'].update(v)
# Explicit checked dimensional source materials, not blanket namespace assignments.
for region,values in {'nether':['mynethersdelight:hoglin_loin','mynethersdelight:hoglin_sausage','mynethersdelight:minced_strider','mynethersdelight:strider_slice','mynethersdelight:hoglin_ear','mynethersdelight:powdery_flour','mynethersdelight:powdery_wood','mynethersdelight:ghasta','mynethersdelight:strider_egg'], 'ocean':['crabbersdelight:clam','crabbersdelight:crab','crabbersdelight:shrimp','crabbersdelight:clawster','croptopia:clam','croptopia:crab','croptopia:shrimp','croptopia:lobster','croptopia:tuna','croptopia:anchovy','culturaldelights:raw_calamari']}.items():roots[region].update(x for x in values if x in items)
# Trace supported ingredient paths; Create cycles are bounded and never define regions by mod name.
from functools import lru_cache
@lru_cache(maxsize=None)
def regional_paths(id,depth=0):
 direct={k for k,v in roots.items() if id in v}
 if direct or depth>4:return direct
 paths=[]
 for r in by.get(id,[]):
  if r['type'] not in ['minecraft:crafting','minecraft:crafting_shaped','minecraft:crafting_shapeless','farmersdelight:cooking','farmersdelight:cutting','minecraft:smelting','minecraft:smoking','minecraft:campfire_cooking','brewinandchewin:fermenting']:continue
  required=set()
  for g in r.get('runtimeIngredientSlots',[]):
   options=[regional_paths(a['id'],depth+1) for a in g.get('alternatives',[])]
   if options:required.update(set.intersection(*options))
  paths.append(required)
 return set.intersection(*paths) if paths else set()
roots['nether'].add('mynethersdelight:hot_cream') # Original magma cream/lava input; cone packing cycles do not change its regional origin.
roots['end'].add('fruitsdelight:chorus_jelly') # Verified cooking/chorus_jelly consumes two real chorus fruits; packing/unpacking cycles are not a new origin.
regions={};evidence=[];review=[];catalog=[];langs={'ru_ru':{},'en_us':{}}
# Existing normalized names have replacement characters; recover only language resources, not registries/recipes.
for jar in (R/'manual-testing/HarvestTrade-0.2.12-alpha/game/mods').glob('*.jar'):
 if jar.name.startswith('HarvestTrade'):continue
 with zipfile.ZipFile(jar) as z:
  for f in z.namelist():
   if '/lang/' in f and any(f.endswith('/'+l+'.json') for l in langs):
    try:langs[f.rsplit('/',1)[1][:-5]].update(json.loads(z.read(f).decode('utf-8-sig')))
    except (ValueError,UnicodeError):pass
overrides={r['registryId']:r['region'] for r in json.loads((P/'docs/data/encyclopedia-audit.json').read_text(encoding='utf8')).get('additions',[])} if (P/'docs/data/encyclopedia-audit.json').exists() else {}
for id in ids:
 m=regional_paths(id);votes={k:([k+' ingredient required across alternatives'] if k in m else []) for k in roots};matched=[k for k in ['end','nether','ocean'] if votes[k]];region=matched[0] if matched else 'overworld';region=overrides.get(id,region);regions[id]=region
 reason={'id':id,'region':region,'ingredientEvidence':votes,'status':'explicit_ingredient_trace' if matched else 'ordinary_prepared_food_default'}
 if id in overrides:reason['status']='reviewed_original_recipe_override';reason['audit']='docs/data/encyclopedia-audit.json'
 if len(matched)>1:reason['status']='requires_review_cross_region';review.append(reason)
 if not any(r['type'] in ['minecraft:crafting','minecraft:crafting_shaped','minecraft:crafting_shapeless','farmersdelight:cooking','farmersdelight:cutting'] for r in by[id]):review.append({'id':id,'reason':'no supported manual variant in previous export; verify dimensional origin if unusual'})
 evidence.append(reason);it=items[id];key=it['descriptionId'];catalog.append({'registryId':id,'nameRu':langs['ru_ru'].get(key),'nameEn':langs['en_us'].get(key,it['displayName']),'region':region,'descriptionKey':'encyclopedia.harvesttrade.flavor.'+id.replace(':','.'),'descriptionStatus':'individual_examples_or_neutral_placeholder','methods':[{'id':r['id'],'type':r['type'],'ingredients':[{'ingredient':g.get('ingredientJson'),'alternatives':g.get('alternatives',[])} for g in r.get('runtimeIngredientSlots',[])],'output':r['result'],'conditions':r.get('activeResourceJson',{})} for r in by[id]],'features':{'edible':True,'maxStackSize':it['maxStackSize'],'craftingRemainder':it.get('craftingRemainder')}})
(P/'src/main/resources/data/harvesttrade/encyclopedia_regions.json').write_text(json.dumps(regions,ensure_ascii=False,indent=2),encoding='utf8');(O/'encyclopedia_catalog.json').write_text(json.dumps(catalog,ensure_ascii=False,indent=2),encoding='utf8');(O/'regions.json').write_text(json.dumps({'counts':dict(collections.Counter(regions.values())),'entries':evidence,'requires_review':review},ensure_ascii=False,indent=2),encoding='utf8')
print('Regions',dict(collections.Counter(regions.values())),'review',len(review))
# Pixel assets: directly authored pixels; no concept-art raster used.
pal={'overworld':('#315e38','#75945a','#eadab2','#b58c41'), 'ocean':('#235c71','#58b5b7','#d3ebdf','#9cb7be'), 'nether':('#6d2830','#ae4939','#efd0b2','#815b4c'), 'end':('#50305e','#8c5c9c','#e2d6ec','#8b849b')}
assets=P/'src/main/resources/assets/harvesttrade';tex=assets/'textures/item';tex.mkdir(parents=True,exist_ok=True)
for region,(dark,light,paper,gold) in pal.items():
 im=Image.new('RGBA',(16,16));dr=ImageDraw.Draw(im);dr.rectangle((2,2,13,13),fill='#30251f');dr.rectangle((3,1,12,12),fill=gold);dr.rectangle((4,2,12,11),fill=dark);dr.line((3,12,12,12),fill='#ead5a5');dr.line((3,13,12,13),fill='#b59969');dr.line((2,2,2,11),fill=light);dr.point((12,2),fill='#f0cf87');dr.point((12,11),fill='#f0cf87');dr.rectangle((10,13,11,15),fill=light)
 if region=='overworld':
  dr.line((7,4,7,10),fill='#e7bc5c');
  for y in [4,6,8]:dr.point((6,y),fill='#ffd67b');dr.point((8,y+1),fill='#c99638')
 elif region=='ocean':
  dr.polygon([(5,7),(6,5),(8,4),(10,6),(10,8),(8,9),(6,9)],fill='#f1ddb1');dr.line((8,5,8,8),fill='#b6906a');dr.point((6,7),fill='#c8ad85');dr.point((9,7),fill='#fff5d1')
 elif region=='nether':
  dr.polygon([(6,9),(5,7),(7,5),(8,3),(10,7),(9,10)],fill='#efa64b');dr.polygon([(7,9),(7,7),(8,6),(9,9)],fill='#ffe2a0')
 else:
  dr.polygon([(5,7),(7,5),(9,5),(11,7),(9,9),(7,9)],fill='#b2d1a0');dr.rectangle((7,6,9,8),fill='#376f65');dr.point((8,7),fill='#192833');dr.point((7,6),fill='#d6f1ca')
 im.save(tex/(region+'_encyclopedia.png'));(assets/'models/item').mkdir(parents=True,exist_ok=True);(assets/'models/item'/(region+'_encyclopedia.json')).write_text(json.dumps({'parent':'minecraft:item/generated','textures':{'layer0':'harvesttrade:item/'+region+'_encyclopedia'}}))
 im=Image.new('RGBA',(512,256));dr=ImageDraw.Draw(im);dr.rectangle((2,2,397,237),fill='#332821');dr.rectangle((5,5,394,234),fill=gold);dr.rectangle((9,8,195,231),fill=paper);dr.rectangle((204,8,390,231),fill=paper);dr.rectangle((196,8,203,231),fill=dark)
 rng=random.Random(13)
 for i in range(900):
  x=rng.randrange(12,389);y=rng.randrange(10,230)
  if not 194<=x<=205:dr.point((x,y),fill=paper+'e0')
 for x in [15,382]:
  for y in [15,224]:dr.line((x,y,x+(8 if x==15 else -8),y),fill=gold);dr.line((x,y,x,y+(8 if y==15 else -8)),fill=gold)
 for y in [35,79,123,167,211]:dr.rectangle((194,y,205,y+2),fill=gold)
 # Botanical/wave/flame/chorus motifs at the outer lower corners, away from text.
 for x in [18,370]:
  dr.line((x,216,x+9,204),fill=light,width=1)
  for i in range(3):dr.rectangle((x+i*3,213-i*3,x+i*3+2,214-i*3),fill=gold)
 im.save(assets/'textures/gui'/('encyclopedia_'+region+'.png'))
 for target in [tex/(region+'_encyclopedia.png'),assets/'textures/gui'/('encyclopedia_'+region+'.png')]:Path(str(target)+'.mcmeta').write_text('{"texture":{"blur":false,"clamp":true}}')
# Item sprite sheet preview (design preview, not a screenshot).
out=Image.new('RGBA',(64,16))
for i,region in enumerate(pal):out.paste(Image.open(tex/(region+'_encyclopedia.png')),(i*16,0))
out.resize((512,128),Image.Resampling.NEAREST).save(O/'covers-preview.png')
