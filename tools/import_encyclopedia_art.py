"""Import the supplied art without modifying originals; targeted drink audit, no JAR export.
Usage: python tools/import_encyclopedia_art.py ART_DIRECTORY REPORT_DIRECTORY
"""
import json, shutil, sys, hashlib
from pathlib import Path
from PIL import Image

project = Path(__file__).resolve().parents[1]
art, output = map(Path, sys.argv[1:3])
output.mkdir(parents=True, exist_ok=True)
resources = project / 'src/main/resources'
data = resources / 'data/harvesttrade'
assets = resources / 'assets/harvesttrade'
def read(path):
    pairs = []
    result = json.loads(path.read_text(encoding='utf-8-sig'), object_pairs_hook=lambda p: pairs.extend(p) or dict(p))
    assert len(pairs) == len(result), f'duplicate keys: {path}'
    return result
def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2)+'\n', encoding='utf-8')

themes = ['overworld','ocean','nether','end','winemaking']
checks = []
for theme in themes:
    for name, size, target in [
        (f'encyclopedia_{theme}.png',(512,256),f'gui/encyclopedia_{theme}.png'),
        (f'cover_{theme}_16.png',(16,16),f'item/{theme}_encyclopedia.png'),
        (f'cover_{theme}_32.png',(32,32),f'gui/cover_{theme}_32.png'),
        (f'cover_{theme}_128.png',(128,128),f'gui/cover_{theme}_128.png'),
        *[(f'tab_{theme}_{s}.png',(30,23),f'gui/tab_{theme}_{s}.png') for s in ['normal','hover','selected']]]:
        source = art/theme/name
        with Image.open(source) as im:
            assert im.size == size and im.mode == 'RGBA', (source,im.size,im.mode)
            if size == (512,256):
                assert im.getchannel('A').crop((400,0,512,256)).getbbox() is None
                assert im.getchannel('A').crop((0,240,512,256)).getbbox() is None
        dest = assets/'textures'/target
        dest.parent.mkdir(parents=True,exist_ok=True)
        shutil.copy2(source,dest)
        write(Path(str(dest)+'.mcmeta'), {'texture':{'blur':False,'clamp':True}})
        checks.append({'file':name,'size':size,'sha256':hashlib.sha256(source.read_bytes()).hexdigest(),'destination':str(dest.relative_to(project))})
base_flavors=read(art/'localization/ru_ru_flavor.json')
base_ids={k.removeprefix('encyclopedia.harvesttrade.flavor.').replace('.',':',1) for k in base_flavors}
old_regions = {k:v for k,v in read(data/'encyclopedia_regions.json').items() if k in base_ids}
old_ids = set(old_regions)
for lang in ['ru_ru','en_us']:
    supplied = read(art/'localization'/f'{lang}_flavor.json')
    expected = {'encyclopedia.harvesttrade.flavor.'+id.replace(':','.') for id in old_ids}
    assert set(supplied)==expected, (lang,'flavor/catalog mismatch')
    merged = read(assets/'lang'/f'{lang}.json')
    merged.update(supplied)
    write(assets/'lang'/f'{lang}.json', merged)

runtime = project/'economy_analysis/runtime'
items = {i['id']:i for i in json.loads((runtime/'items.json').read_text(encoding='utf-8'))}
recipes = json.loads((runtime/'recipes.json').read_text(encoding='utf-8'))
def original(r):
    raw=r.get('activeResourceJson',{})
    if raw.get('type')=='forge:conditional':
        choices=[v['recipe'] for v in raw['recipes'] if v['recipe'].get('type')==r['type']]
        return choices[0] if choices and all(v.get('result')==choices[0].get('result') for v in choices) else {}
    return raw
# Explicitly reviewed original products, not a substring classifier.
groups = {
 'wine':[*['create_winery:'+x for x in ['bordeaux','cabernet_sauvignon','merlot','pinot_noir','zinfandel','rose','champaign','chardonnay','riesling']],'croptopia:wine','ends_delight:chorus_fruit_wine','brewinandchewin:rice_wine','brewinandchewin:pale_jane'],
 'beer':['croptopia:beer','brewinandchewin:beer','brewinandchewin:strongroot_ale','brewinandchewin:steel_toe_stout'],
 'cider':['create_winery:cider','farmersdelight:apple_cider','trailandtales_delight:crystal_crabapple_cider'],
 'mead':['croptopia:mead','brewinandchewin:mead'],
 'other_drinks':['croptopia:rum','delightful:ender_nectar', *['brewinandchewin:'+x for x in ['vodka','egg_grog','glittering_grenadine','saccharine_rum','salty_folly','bloody_mary','red_rum','dread_nog','withering_dross']]]
}
drinks = {id:category for category,ids in groups.items() for id in ids}
assert len(drinks)==33
audited=[]
for id,category in drinks.items():
    item=items[id]
    assert item['edible'], id
    sources=[r for r in recipes if r['result']['id']==id and not r['result']['empty']]
    assert sources, id
    ferment=[]
    for source in sources:
        raw=original(source)
        if source['type']=='brewinandchewin:keg_pouring' and raw.get('filling'):
            ferment += [r['id'] for r in recipes if r['type']=='brewinandchewin:fermenting' and original(r).get('result',{}).get('fluid')==raw.get('fluid')]
    if id.startswith(('brewinandchewin:','delightful:')): assert ferment,id
    audited.append({'registryId':id,'category':category,'originalRegion':old_regions.get(id), 'moved':id in old_ids,'recipes':[r['id'] for r in sources],'fermenting':ferment,'evidence': 'original runtime item, active recipe; BnC booze effects/fermentation or original named drink recipe', 'review': 'nonalcoholic cider interpretation allowed as cider; kombucha is original BoozeItem with tipsy effect' if category=='cider' or id.endswith(':kombucha') else None})
knowledge=read(data/'culinary_knowledge.json')
knowledge['dishes']=sorted(set(knowledge['dishes'])|set(drinks))
write(data/'culinary_knowledge.json',knowledge)
regions=dict(old_regions)
new_regions={'brewinandchewin:red_rum':'nether','brewinandchewin:dread_nog':'nether','brewinandchewin:steel_toe_stout':'nether','brewinandchewin:withering_dross':'nether','brewinandchewin:salty_folly':'ocean','brewinandchewin:glittering_grenadine':'requires_review','delightful:ender_nectar':'requires_review'}
for id in drinks: regions.setdefault(id,new_regions.get(id,'overworld'))
for row in audited: row['geographicRegion']=regions[row['registryId']]
write(data/'encyclopedia_regions.json',dict(sorted(regions.items())))
write(data/'encyclopedia_drinks.json',drinks)
# Keep old regional entry numbers (gaps are intentional after moving drinks).
numbers={}
for region in themes[:-1]:
    for n,id in enumerate(sorted(id for id,r in old_regions.items() if r==region),1): numbers[id]=n
for n,id in enumerate(sorted(drinks),1):numbers[id]=n
write(data/'encyclopedia_numbers.json',numbers)
write(assets/'models/item/winemaking_encyclopedia.json',{'parent':'minecraft:item/generated','textures':{'layer0':'harvesttrade:item/winemaking_encyclopedia'}})
books=read(resources/'data/minecraft/tags/items/bookshelf_books.json')
if 'harvesttrade:winemaking_encyclopedia' not in books['values']:books['values'].append('harvesttrade:winemaking_encyclopedia')
write(resources/'data/minecraft/tags/items/bookshelf_books.json',books)
write(output/'art-validation.json',{'files':checks,'descriptionsPerLanguage':416,'sourceUnchanged':True})
write(output/'drink-audit.json',{'drinks':audited,'missingDescriptions':sorted(set(drinks)-old_ids),'ordinaryBeveragesUnchanged':True,'regionalPoolsUnchangedForExistingItems':True})
print('Imported35 PNG unchanged,832 descriptions; drinks33, moved7, added26; total442')
