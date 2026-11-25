"""Compact a targeted in-game encyclopedia snapshot. No registry/JAR extraction.
Usage: python tools/compact_encyclopedia_catalog.py SNAPSHOT PREVIOUS_CATALOG OUTPUT_DIR
"""
import json,sys
from pathlib import Path
from collections import Counter
root=Path(__file__).resolve().parents[1]
snapshot,previous,out=map(Path,sys.argv[1:4]);out.mkdir(parents=True,exist_ok=True)
def read(p):return json.loads(p.read_text(encoding='utf-8-sig'))
def write(name,data): (out/name).write_text(json.dumps(data,ensure_ascii=False,separators=(',',':'))+'\n',encoding='utf-8')
live=read(snapshot);prior={e['registryId']:e for e in read(previous)['entries']}
runtime=root/'economy_analysis/runtime'
registered={i['id']:i for i in read(runtime/'items.json')}
original={r['id']:r for r in read(runtime/'recipes.json')}
langs={'ru_ru':{},'en_us':{}}
for f in (root/'economy_analysis/raw').glob('*.json'):
    raw=read(f)
    for lang in langs:langs[lang].update(raw.get('localizations',{}).get(lang,{}))
own={lang:read(root/'src/main/resources/assets/harvesttrade/lang'/f'{lang}.json') for lang in langs}
groups={};group_ids={};recipes={};entries=[];missing=[]
for row in live:
    id=row['registryId'];key='encyclopedia.harvesttrade.flavor.'+id.replace(':','.')
    base=prior.get(id,{});meta=registered[id]
    entry={'registryId':id,'nameRu':langs['ru_ru'].get(row['descriptionId'],base.get('nameRu')),'nameEn':langs['en_us'].get(row['descriptionId'],base.get('nameEn',row['nameEn'])),'region':row['region'],'volume':row['volume'],'number':row['number'],'descriptionKey':key,'descriptionStatus':'supplied' if key in own['ru_ru'] and key in own['en_us'] else 'missing','recipeIds':[],'facts':base.get('facts',{'food':meta.get('food'),'maxStackSize':meta['maxStackSize'],'craftingRemainder':meta.get('craftingRemainder'),'propertiesScope':'original registered properties; use-context remainders require review'})}
    if entry['descriptionStatus']=='missing':missing.append({'registryId':id,'key':key,'nameRu':entry['nameRu'],'nameEn':entry['nameEn']})
    for method in row['methods']:
        recipe_id=method['recipeId'];entry['recipeIds'].append(recipe_id)
        recipe=dict(method['view']);inputs=[]
        for group in recipe.pop('inputs'):
            group=dict(group);group['alternativesStatus']='sample_only' if len(group['alternatives'])<group['totalAlternatives'] else 'all_resolved'
            signature=json.dumps(group,sort_keys=True);gid=group_ids.get(signature)
            if gid is None:gid='g'+str(len(groups));groups[gid]=group;group_ids[signature]=gid
            inputs.append(gid)
        recipe.update({'type':method['recipeType'],'serializer':original.get(recipe_id,{}).get('serializer'),'inputs':inputs})
        if recipe['status']!='supported':recipe['originalResourceJson']=original.get(recipe_id,{}).get('activeResourceJson');recipe['note']='requires_review: preserved source, no invented slot/fluid scheme'
        recipes[recipe_id]=recipe
    entries.append(entry)
assert len(entries)==len({r['registryId'] for r in entries})
assert set(prior).issubset({r['registryId'] for r in entries})
assert sum(e['descriptionStatus']=='supplied' for e in entries)==416
supported=sum(any(recipes[r]['status']=='supported' for r in e['recipeIds']) for e in entries)
result={'schema':4,'version':'0.2.13.1-alpha','source':'targeted live original RecipeManager snapshot; includes original source recipes, execution policy P6 is independent','count':len(entries),'volumes':dict(Counter(e['volume'] for e in entries)),'geographicRegions':dict(Counter(e['region'] for e in entries)),'supportedEntries':supported,'structure':'entries refer to shared recipeIds; recipes.inputs reference ingredientGroups; group alternatives are choices, not simultaneous ingredients; fluid amount is mB; temperature is the original device level, not degrees','entries':entries,'recipes':recipes,'ingredientGroups':groups}
write('encyclopedia_catalog.json',result);write('missing-descriptions.json',missing)
write('catalog-statistics.json',{'entries':len(entries),'volumes':result['volumes'],'supportedEntries':supported,'uniqueRecipes':len(recipes),'recipeStatus':dict(Counter(r['status'] for r in recipes.values())),'missingDescriptions':len(missing)})
print('Catalog',len(entries),'entries;',result['volumes'],'supported',supported,'missing text',len(missing))
