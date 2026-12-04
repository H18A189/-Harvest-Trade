"""Prepare reviewable loot data from the existing runtime-backed encyclopedia export.
No datapack, loot modifier, game config or prices are written. No JAR is modified.
"""
from pathlib import Path
import argparse,collections,hashlib,json,random,zipfile
ROOT=Path(__file__).resolve().parents[1]
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def prepare(vanilla_jar=None):
 source=ROOT/'docs/encyclopedia_catalog.json';cat=json.loads(source.read_text(encoding='utf-8'))
 pools={k:[] for k in ['overworld','ocean','nether','end','underground']};excluded=[]
 for e in cat['entries']:
  reasons=[];recipes=[r for r in e['recipeIds'] if cat['recipes'][r]['status']=='supported']
  if not recipes:reasons.append('no_supported_recipe')
  if e['region'] not in pools or e['region']=='underground':reasons.append('geography_requires_review')
  if not e.get('facts',{}).get('food'):reasons.append('missing_registered_food_evidence')
  if reasons:excluded.append(dict(registryId=e['registryId'],reasons=reasons));continue
  pools[e['region']].append(dict(registryId=e['registryId'],nameRu=e['nameRu'],nameEn=e['nameEn'],
    supportedRecipeIds=recipes,maxStackSize=e['facts']['maxStackSize'],
    registryEvidence='0.2.13.1 runtime catalog; original 27-file profile manifest',volume=e['volume']))
 for p in pools.values():p.sort(key=lambda e:e['registryId'])
 rules=[
 ('village',65,1,3,dict(overworld=100)),('dungeon',85,2,4,dict(overworld=100)),
 ('mineshaft',90,2,4,dict(underground=80,overworld=20)),('shipwreck',90,2,4,dict(ocean=85,overworld=15)),
 ('underwater_ruins',85,1,3,dict(ocean=85,overworld=15)),('buried_treasure',100,3,5,dict(ocean=85,overworld=15)),
 ('nether_fortress',90,2,4,dict(nether=100)),('bastion',100,3,5,dict(nether=100)),('end_city',100,3,5,dict(end=100))]
 targets=dict(village=[],dungeon=['simple_dungeon'],mineshaft=['abandoned_mineshaft'],
 shipwreck=['shipwreck_supply','shipwreck_map','shipwreck_treasure'],underwater_ruins=['underwater_ruin_small','underwater_ruin_big'],
 buried_treasure=['buried_treasure'],nether_fortress=['nether_bridge'],
 bastion=['bastion_bridge','bastion_hoglin_stable','bastion_other','bastion_treasure'],end_city=['end_city_treasure'])
 if vanilla_jar:
  with zipfile.ZipFile(vanilla_jar) as z:
   names=set(z.namelist());targets['village']=[n.removeprefix('data/minecraft/loot_tables/chests/').removesuffix('.json') for n in sorted(names) if n.startswith('data/minecraft/loot_tables/chests/village/') and n.endswith('.json')]
   assert targets['village']
   for ids in targets.values():
    for name in ids:assert 'data/minecraft/loot_tables/chests/'+name+'.json' in names,name
  vanilla_evidence=dict(sha256=sha(vanilla_jar),scope='targeted loot table paths only; no full registry export')
 else:raise ValueError('Provide the existing vanilla 1.20.1 server-extra JAR to verify table IDs')
 tables=[]
 for name,chance,low,high,weights in rules:
  tables.append(dict(id=name,chancePercent=chance,distinctDishes=dict(min=low,max=high),
    itemsPerDish=dict(min=1,max=2),poolWeights=weights,
    lootTableIds=['minecraft:chests/'+x for x in targets[name]],requiresReview=[p for p in weights if not pools[p]]))
 result=dict(schema=1,status='design_only_NOT_a_datapack',activationEnabled=False,
  gameVersion=cat['version'],catalogSha256=sha(source),profileManifestSha256=sha(ROOT/'docs/data/modpack-manifest.json'),
  vanillaEvidence=vanilla_evidence,pools=pools,structures=tables,excluded=excluded,
  unresolved=[dict(id='underground',reason='catalog confirms four geographic regions only; no verified subterranean ingredient/source mapping. Do not infer solely from mod namespace or item name. Do not silently replace the approved 80/20 split.')])
 return result
def sample(data,kind,rng):
 rule=next(x for x in data['structures'] if x['id']==kind)
 if rule['requiresReview']:raise ValueError('Unresolved required pool')
 if rng.randrange(100)>=rule['chancePercent']:return []
 available={p:list(data['pools'][p]) for p in rule['poolWeights']};out=[]
 for _ in range(rng.randint(rule['distinctDishes']['min'],rule['distinctDishes']['max'])):
  choices=[p for p in available if available[p]];assert choices
  pool=rng.choices(choices,[rule['poolWeights'][p] for p in choices])[0]
  e=available[pool].pop(rng.randrange(len(available[pool])));quantity=rng.randint(1,2)
  limit=e['maxStackSize'];assert limit>=1
  stacks=[];left=quantity
  while left:take=min(left,limit);stacks.append(take);left-=take
  out.append(dict(registryId=e['registryId'],count=quantity,stacks=stacks))
 return out
def verify(d):
 assert sum(len(v) for v in d['pools'].values())+len(d['excluded'])==442
 ids=[e['registryId'] for p in d['pools'].values() for e in p];assert len(ids)==len(set(ids))
 rng=random.Random(20261204);stats={};assertions=0
 for rule in d['structures']:
  if rule['requiresReview']:
   try:sample(d,rule['id'],rng)
   except ValueError:stats[rule['id']]={'status':'blocked_by_missing_underground_evidence'};assertions+=1;continue
   raise AssertionError('missing pool accepted')
  hits=0
  for _ in range(10000):
   items=sample(d,rule['id'],rng);assertions+=1
   if not items:continue
   hits+=1;assert len({i['registryId'] for i in items})==len(items)
   assert rule['distinctDishes']['min']<=len(items)<=rule['distinctDishes']['max']
   assert all(1<=i['count']<=2 and sum(i['stacks'])==i['count'] for i in items)
  assert abs(hits-rule['chancePercent']*100)<=300
  stats[rule['id']]={'simulatedRolls':10000,'nonemptyRolls':hits,'status':'data_simulation_pass_not_game_test'}
 return dict(assertions=assertions,structures=stats,poolSizes={p:len(v) for p,v in d['pools'].items()},excluded=len(d['excluded']))
if __name__=='__main__':
 p=argparse.ArgumentParser();p.add_argument('--vanilla-jar',type=Path,required=True);a=p.parse_args()
 d=prepare(a.vanilla_jar);results=verify(d);folder=ROOT/'docs/data/loot-draft';folder.mkdir(parents=True,exist_ok=True)
 (folder/'regional-pools.json').write_text(json.dumps(d,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
 (folder/'validation.json').write_text(json.dumps(results,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
 print(json.dumps(results,ensure_ascii=False,indent=2))

