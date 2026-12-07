"""Prepare a NEW isolated server. No source JAR/world is edited. Libraries are read-only shared."""
from pathlib import Path
import argparse,json,shutil,zipfile,hashlib

p=argparse.ArgumentParser();p.add_argument('repository',type=Path);p.add_argument('installation',type=Path);p.add_argument('destination',type=Path);p.add_argument('--jar',type=Path,required=True);a=p.parse_args()
repo=a.repository.resolve();src=a.installation.resolve();dst=a.destination.resolve();dst.mkdir(parents=True,exist_ok=True)
server=dst/'server';server.mkdir(exist_ok=True)
mods=server/'mods';mods.mkdir(exist_ok=True)
for jar in (src/'mods').glob('*.jar'):
    if jar.name=='HarvestTrade-current.jar' or 'probe' in jar.name.lower() or 'helper' in jar.name.lower():continue
    shutil.copy2(jar,mods/jar.name)
shutil.copy2(a.jar,mods/'HarvestTrade-current.jar')
helper=mods/'p6-physical-probe.jar'
with zipfile.ZipFile(a.jar) as source,zipfile.ZipFile(helper,'w',zipfile.ZIP_DEFLATED) as out:
    for name in source.namelist():
        if name.startswith('harvesttrade/p6physical/') and name.endswith('.class'):out.writestr(name,source.read(name))
    out.writestr('META-INF/mods.toml','modLoader="javafml"\nloaderVersion="[47,)"\nlicense="All Rights Reserved"\n[[mods]]\nmodId="harvesttrade_p6_physical"\nversion="1"\ndisplayName="Isolated physical P6 probe"\n')
    out.writestr('pack.mcmeta',json.dumps({'pack':{'pack_format':15,'description':'Isolated P6 probe'}}))
# The build containing the extra source is diagnostic only; remove fixture classes from the HT copy.
temp=mods/'HarvestTrade-clean.tmp'
with zipfile.ZipFile(mods/'HarvestTrade-current.jar') as source,zipfile.ZipFile(temp,'w',zipfile.ZIP_DEFLATED) as out:
    for name in source.namelist():
        if not name.startswith('harvesttrade/p6physical/'):out.writestr(name,source.read(name))
temp.replace(mods/'HarvestTrade-current.jar')
(server/'eula.txt').write_text('eula=true\n')
(server/'server.properties').write_text('server-port=25595\nonline-mode=false\nlevel-name=P6PhysicalNew\nlevel-type=minecraft:flat\ngenerate-structures=false\nview-distance=3\nsimulation-distance=3\nspawn-protection=0\nmax-tick-time=120000\n')
# A profile-specific restriction proves actual fluid-output filtering without guessing dish-fluid IDs.
config={'schema':1,'enabled':True,'items':{'farmersdelight:egg_sandwich':'AUTOMATABLE_FOOD','farmersdelight:mixed_salad':'MANUAL_FOOD','farmersdelight:chicken_sandwich':'MANUAL_FOOD','farmersdelight:beef_stew':'MANUAL_FOOD'},'restrictedIntermediates':['create_central_kitchen:incomplete_chicken_sandwich'],'restrictedFluids':['minecraft:lava'],'preserveRecipeIds':[],'disableRecipeIds':[]}
(server/'config').mkdir(exist_ok=True);(server/'config/harvesttrade-production.json').write_text(json.dumps(config,indent=2))
# Forge loads built-in datapacks from the fixture mod, before ordinary recipe/tag reload hooks.
def recipe(name,data):return ('data/p6physical/recipes/'+name+'.json',json.dumps(data))
def mixing(item,outputs):return {'type':'create:mixing','ingredients':[{'item':item},{'fluid':'minecraft:water','amount':100}],'results':outputs,'processingTime':20}
with zipfile.ZipFile(helper,'a',zipfile.ZIP_DEFLATED) as out:
    tagmix=mixing('minecraft:stone',[{'item':'farmersdelight:egg_sandwich'}]);tagmix['ingredients'][0]={'tag':'p6physical:probe_material'}
    recipes=[recipe('tag_fluid_allowed',tagmix),recipe('chance_forbidden',mixing('minecraft:clay_ball',[{'item':'farmersdelight:egg_sandwich'},{'item':'farmersdelight:beef_stew','chance':0.001}])),recipe('fluid_forbidden',mixing('minecraft:snowball',[{'fluid':'minecraft:lava','amount':100}])),recipe('crafter_four_control',{'type':'minecraft:crafting_shapeless','ingredients':[{'item':item} for item in ['minecraft:granite','minecraft:diorite','minecraft:dirt','minecraft:cobblestone']],'result':{'item':'farmersdelight:egg_sandwich'}})]
    for name,input_item,outputs in [('cut_allowed','minecraft:paper',[{'item':'farmersdelight:egg_sandwich'}]),('cut_forbidden','minecraft:book',[{'item':'farmersdelight:egg_sandwich'},{'item':'farmersdelight:beef_stew','chance':0.001}])]:
        recipes.append(recipe(name,{'type':'farmersdelight:cutting','ingredients':[{'item':input_item}],'tool':{'tag':'forge:tools/knives'},'result':outputs}))
    for name,body in recipes:out.writestr(name,body)
    out.writestr(*recipe('fluid_allowed',mixing('minecraft:gravel',[{'fluid':'minecraft:water','amount':50}])))
    out.writestr('data/p6physical/tags/items/probe_material.json',json.dumps({'replace':False,'values':['minecraft:granite','minecraft:diorite']}))
third_party=[{'file':jar.name,'sha256':hashlib.sha256(jar.read_bytes()).hexdigest(),'matchesSource':jar.read_bytes()==(src/'mods'/jar.name).read_bytes()} for jar in mods.glob('*.jar') if jar.name not in ['HarvestTrade-current.jar',helper.name]]
assert len(third_party)==26 and all(j['matchesSource'] for j in third_party)
manifest={'thirdPartyJars':len(third_party),'thirdParty':third_party,'port':25595,'newWorld':'P6PhysicalNew','diagnosticJarSha256':hashlib.sha256(helper.read_bytes()).hexdigest(),'htRuntimeJarSha256':hashlib.sha256((mods/'HarvestTrade-current.jar').read_bytes()).hexdigest()}
(dst/'manifest.json').write_text(json.dumps(manifest,indent=2));print(json.dumps(manifest))
