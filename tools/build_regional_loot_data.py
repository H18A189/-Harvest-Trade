"""Build runtime loot rules from the retained catalog and targeted source evidence.
No registry export, original JAR mutation or encyclopedia classification changes.
"""
import argparse,hashlib,json,zipfile
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
def main():
 parser=argparse.ArgumentParser();parser.add_argument('--miners-jar',type=Path,required=True);args=parser.parse_args()
 source=ROOT/'docs/encyclopedia_catalog.json';cat=json.loads(source.read_text('utf-8'));draft=json.loads((ROOT/'docs/data/loot-draft/regional-pools.json').read_text('utf-8'))
 themes={
  'miners_delight:bat_rolls':('minersdelight:cooking/bat_rolls','miners_delight:bat_wing','bat knife-loot source'),
  'miners_delight:bat_soup':('minersdelight:cooking/bat_soup','miners_delight:bat_wing','bat knife-loot source'),
  'miners_delight:cave_soup':('minersdelight:cooking/cave_soup','miners_delight:cave_carrot','underground feature height <=48, air on base_stone_overworld'),
  'miners_delight:insect_stew':('minersdelight:cooking/insect_stew','miners_delight:arthropod','cave spider knife-loot source')}
 pools={};excluded=[]
 for region,foods in draft['pools'].items():
  pools[region]=[]
  for food in foods:
   usable=[rid for rid in food['supportedRecipeIds'] if not any('minecraft:barrier' in cat['ingredientGroups'][g]['alternatives'] for g in cat['recipes'][rid]['inputs'])]
   if usable:pools[region].append(food['registryId'])
   else:excluded.append(food['registryId'])
 with zipfile.ZipFile(args.miners_jar) as jar:
  feature=json.loads(jar.read('data/miners_delight/worldgen/placed_feature/patch_cave_carrots.json'));assert feature['placement'][2]['height']['max_inclusive']['absolute']==48
  config=json.loads(jar.read('data/miners_delight/worldgen/configured_feature/patch_cave_carrots.json'));assert config['config']['feature']['feature']['config']['to_place']['state']['Name']=='miners_delight:wild_cave_carrots'
  spider=json.loads(jar.read('data/miners_delight/loot_modifiers/scavenging_cave_spider.json'));assert spider['item']=='miners_delight:arthropod' and spider['conditions'][1]['predicate']['type']=='minecraft:cave_spider'
  bat=json.loads(jar.read('data/miners_delight/loot_modifiers/scavenging_bat_wing.json'));assert bat['item']=='miners_delight:bat_wing' and bat['conditions'][1]['predicate']['type']=='minecraft:bat'
 evidence=[]
 for id,(rid,ingredient,proof) in themes.items():
  assert id in pools['overworld'];r=cat['recipes'][rid];assert r['status']=='supported';assert any(ingredient in cat['ingredientGroups'][g]['alternatives'] for g in r['inputs']);evidence.append(dict(registryId=id,recipeId=rid,ingredient=ingredient,source=proof))
 pools['underground']=sorted(themes)
 structures=[{k:rule[k] for k in ['id','chancePercent','distinctDishes','poolWeights','lootTableIds']} for rule in draft['structures']]
 out=ROOT/'src/main/resources/data/harvesttrade/harvesttrade_loot/regions.json';out.parent.mkdir(parents=True,exist_ok=True);out.write_text(json.dumps(dict(schema=1,enabled=True,pools=pools,structures=structures),ensure_ascii=False,indent=2)+'\n','utf-8')
 facts=dict(sourceCatalogSha256=hashlib.sha256(source.read_bytes()).hexdigest(),minersJarSha256=hashlib.sha256(args.miners_jar.read_bytes()).hexdigest(),underground=evidence,excludedBarrierOnlyRecipes=excluded,poolSizes={k:len(v) for k,v in pools.items()},excludedThemeCandidates={'miners_delight:glow_ink_pasta':'Existing geography ocean retained; not silently moved to ordinary mineshaft branch','miners_delight:pasta_with_veggieballs':'Alternative vegan_patty source not proved here','miners_delight:takoyaki':'Tentacle alternatives are not exclusively subterranean'},note='Underground is an ingredient/source theme, not a fifth encyclopedia geography. Mineshaft ordinary branch excludes themed subset. No catalog changes.')
 (ROOT/'docs/data/loot-implementation-evidence.json').write_text(json.dumps(facts,ensure_ascii=False,indent=2)+'\n','utf-8');print(json.dumps(facts['poolSizes']))
if __name__=='__main__':main()
