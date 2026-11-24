from pathlib import Path
import json,collections
P=Path(__file__).resolve().parents[1];D=P/'economy_analysis';O=P/'build/knowledge-catalog';O.mkdir(parents=True,exist_ok=True)
foods=json.loads((D/'normalized/food_catalog.json').read_text(encoding='utf8'));items={x['id']:x for x in json.loads((D/'runtime/items.json').read_text(encoding='utf8'))};recipes=json.loads((D/'runtime/recipes.json').read_text(encoding='utf8'))
byOutput=collections.defaultdict(list)
for r in recipes:byOutput[r.get('result',{}).get('id')].append(r)
tabs=collections.Counter(e.get('recipeBookTab') for f in foods if f.get('foodStatus')=='recipe_book_evidence' for e in f.get('evidence',[]) if isinstance(e,dict));print('Author recipe-book evidence:',dict(tabs))
excluded=set(['minecraft:bread','minecraft:honey_bottle','minecraft:apple','minecraft:golden_apple','minecraft:enchanted_golden_apple','minecraft:chorus_fruit','minecraft:dried_kelp','farmersdelight:fried_egg','farmersdelight:milk_bottle','farmersdelight:hot_cocoa','farmersdelight:melon_popsicle','farmersdelight:beef_patty','farmersdelight:chicken_cuts','farmersdelight:cooked_chicken_cuts','farmersdelight:cod_slice','farmersdelight:cooked_cod_slice','farmersdelight:salmon_slice','farmersdelight:cooked_salmon_slice','farmersdelight:bacon','farmersdelight:cooked_bacon','farmersdelight:minced_beef','farmersdelight:mutton_chops','farmersdelight:cooked_mutton_chops','farmersdelight:ham','farmersdelight:smoked_ham','farmersdelight:wheat_dough','farmersdelight:raw_pasta'])
# Explicit prepared desserts/vanilla stews; food properties + active recipes are still verified at runtime.
included=set('minecraft:'+x for x in ['cookie','pumpkin_pie','mushroom_stew','rabbit_stew','beetroot_soup','suspicious_stew'])
included.update('farmersdelight:'+x for x in ['egg_sandwich','mixed_salad','chicken_sandwich','beef_stew','apple_pie_slice','chocolate_pie_slice','sweet_berry_cheesecake_slice','melon_popsicle','hot_cocoa'])
included.update('farmersdelight:'+x for x in ['fruit_salad','barbecue_stick','hamburger','bacon_sandwich','mutton_wrap','dumplings','stuffed_potato','cabbage_rolls','bacon_and_eggs','steak_and_potatoes','roasted_mutton_chops','grilled_salmon','roast_chicken','stuffed_pumpkin','honey_glazed_ham'])
excluded-=included
excluded.update('croptopia:'+x for x in ['flour','dough','pasta','noodles','salt','butter','cheese','tofu','whipping_cream','olive_oil','cooking_oil','soy_sauce','molasses','raisins','beef_jerky_ingredient'])
excluded.update('culturaldelights:'+x for x in ['corn_dough','corn_cob','cucumber','avocado','eggplant','dried_squid','raw_calamari','cooked_calamari','popcorn_kernels'])
tags=json.loads((D/'runtime/tags.json').read_text(encoding='utf8'))['items']
# Author-defined raw/cooking-input tags exclude intermediate materials, independent of display names.
rawTags=('forge:crops','forge:fruits','forge:vegetables','forge:raw_meat','forge:raw_fishes','forge:cooked_meat','forge:cooked_fishes','forge:flour','forge:dough','forge:pasta','forge:cheese','forge:bread','forge:rice')
for tag,members in tags.items():
    if any(tag==base or tag.startswith(base+'/') for base in rawTags):excluded.update(members)
excluded-=included
approved=[];review=[]
for f in foods:
    id=f['registryId'];runtime=items.get(id);ways=byOutput.get(id,[])
    if id in excluded or not runtime or not runtime.get('edible') or not ways:review.append({'id':id,'reason':'explicit ingredient exclusion, absent runtime food properties, or no exported active source'});continue
    author=f.get('foodStatus')=='recipe_book_evidence' and any(e.get('recipeBookTab') in ['meals','drinks'] for e in f.get('evidence',[]) if isinstance(e,dict))
    ready=f.get('category') in ['Простые готовые блюда','Сложные готовые блюда','Праздничные блюда','Напитки']
    combined=any(len({json.dumps(i.get('ingredientJson'),sort_keys=True) for i in r.get('runtimeIngredientSlots',[]) if i.get('ingredientJson')})>=2 for r in ways)
    if id in included or author or (ready and combined):
        approved.append({'id':id,'evidence':'explicit prepared-food entry' if id in included else 'author meals/drinks recipe-book category' if author else 'existing prepared-food category plus distinct original ingredients','sourceRecipes':[r['id'] for r in ways]})
    else:review.append({'id':id,'reason':'requires explicit prepared-food review; no final-dish evidence'})
for id in included:
    if id not in {a['id'] for a in approved} and id in items and items[id].get('edible') and byOutput.get(id):approved.append({'id':id,'evidence':'explicit prepared-food entry','sourceRecipes':[r['id'] for r in byOutput[id]]})
# The old normalized catalog omitted several mod namespaces. Use their already exported runtime classes
# and original compound recipes, not registry-name keyword guesses, to recover unambiguous prepared foods.
materialExtras={'minecraft:wheat','minecraft:sugar','minecraft:egg','minecraft:cocoa_beans','minecraft:milk_bucket','minecraft:water_bucket','minecraft:honey_bottle','croptopia:flour','croptopia:dough','croptopia:cheese','croptopia:salt','croptopia:butter','croptopia:olive_oil','croptopia:soy_sauce'}
for id,it in items.items():
    if id.split(':')[0] not in ['croptopia','fruitsdelight','culturaldelights'] or not it.get('edible') or id in excluded or not byOutput.get(id) or id in {a['id'] for a in approved}:continue
    cls=it['class']
    if cls in ['com.epherical.croptopia.items.CropItem','dev.xkmc.fruitsdelight.content.block.BushFruitItem','dev.xkmc.fruitsdelight.content.item.DurianFleshItem','com.epherical.croptopia.items.ReferenceItem','com.epherical.croptopia.items.GlintReferenceItem','com.epherical.croptopia.items.GlintReferenceInfiniteItem']:continue
    authorClass=cls in ['com.epherical.croptopia.items.Soup','com.epherical.croptopia.items.Drink','net.minecraft.world.item.BowlFoodItem','vectorwing.farmersdelight.common.item.KelpRollItem']
    compound=False
    for r in byOutput[id]:
        groups=set()
        for slot in r.get('runtimeIngredientSlots',[]):
            if any(a['id'] in materialExtras or items.get(a['id'],{}).get('edible') for a in slot.get('alternatives',[])):groups.add(json.dumps(slot.get('ingredientJson'),sort_keys=True))
        if len(groups)>=2:compound=True
    if authorClass or compound:approved.append({'id':id,'evidence':'runtime prepared soup/drink/meal class' if authorClass else 'runtime non-crop food with distinct original food-material ingredients and explicit ingredient exclusions','sourceRecipes':[r['id'] for r in byOutput[id]]})
review=[x for x in review if x['id'] not in {a['id'] for a in approved}]
# Confirmed omissions use this same knowledge catalog, never a second progress registry.
auditFile=P/'docs/data/encyclopedia-audit.json'
if auditFile.exists():
    for row in json.loads(auditFile.read_text(encoding='utf8')).get('additions',[]):
        id=row['registryId']
        if id in items and items[id].get('edible') and byOutput.get(id) and id not in {a['id'] for a in approved}:
            approved.append({'id':id,'evidence':'reviewed original prepared-recipe omission; see docs/data/encyclopedia-audit.json','sourceRecipes':row['evidenceRecipeIds']})
review=[x for x in review if x['id'] not in {a['id'] for a in approved}]
target=P/'src/main/resources/data/harvesttrade/culinary_knowledge.json';target.parent.mkdir(parents=True,exist_ok=True);target.write_text(json.dumps({'schema':1,'dishes':sorted(x['id'] for x in approved),'excludedIngredients':sorted(excluded)},ensure_ascii=False,indent=2),encoding='utf8')
(O/'catalog-evidence.json').write_text(json.dumps({'source':'existing normalized and runtime exports; no new full export','candidates':approved,'requires_review':review},ensure_ascii=False,indent=2),encoding='utf8')
print('Prepared-food candidates:',len(approved),'; explicit unresolved/excluded:',len(review));print('Namespaces:',dict(collections.Counter(x['id'].split(':')[0] for x in approved)))
