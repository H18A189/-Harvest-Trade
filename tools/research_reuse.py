"""Official Modrinth metadata shortlist, not a compatibility/install validator.

Cached responses live outside Git. A missing result is NOT proof no Forge file
exists on CurseForge. Reuse earlier checked candidates instead of querying again.
"""
import argparse, concurrent.futures, hashlib, json, re, time, urllib.parse, urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
GROUPS = {
 'agriculture': ['Serene Seasons','SeasonHUD','Croptopia X Serene Seasons','Root & Ripe','FertileSoil','Enhanced Agriculture','Fertilizer Natural Upkeep',"Farmer's Tales",'Seed Seasons',"DragN's Crop Overhaul",'Farming Plus','Damp Soil','Quality Food','Ecliptic Seasons'],
 'livestock': ["DragN's Livestock Overhaul",'Genetic Animals','JJ: Farms and Agriculture'],
 'villages': ['Better Villages',"ChoiceTheorem's Overhauled Village",'Towns and Towers',"Countered's Settlement Roads",'Vaskars Roads','Data Driven Villagers','Pueblo Vivo','Townstead','Village Diplomacy'],
 'contracts': ['Bountiful',"Farmer's Delight: Contracts & Feasts",'Village Contracts','MCA: Quests','ContractsQuest','FTB Quests','Miso Jobs & Careers',"Pufferfish's Skills","Project MMO: Farmer's Delight Compat"],
 'currency': ["Lightman's Currency",'Omni: Currency','Living Market','Q Shop'],
 'logistics': ['Create: Mobile Packages','Create: Transit','Create Railways Navigator','Create Advanced Schedules','Storage Drawers','Storage Delight','AstikorCarts Redux'],
 'cooking': ['Kaleidoscope Cookery','Kaleidoscope: Immersive Eating','Hands-On Delight','Cinematic Interactions',"Farmer's Delight: Meal Mastery"],
 'exploration': ['LootJS','Lootr','Antique Atlas','Antique Atlas 4','Here Be Doodles'],
 'fantasy': ["Dwarf's Tyranny","Goblin's Tyranny"],
 'client': ['Weather Glass','Overtone','AmbientSounds','Sound Physics Remastered','Falling Leaves','Embeddium','ModernFix','FerriteCore','ImmediatelyFast','Entity Culling','spark','Oculus','Complementary Reimagined'],
}
ALIASES = {
 'better villages': ['better village'], 'pueblo vivo':['pueblo_vivo'],
 "choicetheorem's overhauled village": ["choicetheorem's overhauled villages"],
 'seasonhud':['season hud'], 'antique atlas':['antique atlas 8'],
 'lightmans currency':["lightman's currency"],
 'create railways navigator':['create: railways navigator'],
 "pufferfish's skills":['pufferfishs skills'], 'ftb quests':['ftb quests (forge)'],
 'storage drawers':['storage drawers (unofficial forge port)'],
 'entity culling':['entityculling'], 'jj farms and agriculture':['jj farms & agriculture'],
 'lootjs':['LootJS: KubeJS Addon'], 'complementary reimagined':['Complementary Shaders - Reimagined'],
}
def norm(s): return re.sub(r'[^a-z0-9]', '', s.lower())
def main():
 p=argparse.ArgumentParser();p.add_argument('--cache',type=Path,required=True);a=p.parse_args();a.cache.mkdir(parents=True,exist_ok=True)
 def get(path):
  url='https://api.modrinth.com/v2/'+path; target=a.cache/(hashlib.sha256(url.encode()).hexdigest()+'.json')
  if target.exists():return json.loads(target.read_text('utf-8'))
  for attempt in range(3):
   try:
    req=urllib.request.Request(url,headers={'User-Agent':'HarvestTrade-reuse-audit/1.0 (metadata only)'})
    with urllib.request.urlopen(req,timeout=35) as f:data=json.load(f)
    target.write_text(json.dumps(data,ensure_ascii=False),'utf-8');return data
   except Exception:
    if attempt==2:raise
    time.sleep(2+attempt)
 previous=json.loads((ROOT/'docs/data/mod-candidates-20261204.json').read_text('utf-8'))['candidates']
 old={norm(v['query']):v for v in previous}
 def research(pair):
  group,name=pair; row={'query':name,'group':group,'runtimeTested':False,'installed':False,'modId':None,'apiStatus':'requires_review','configurationStatus':'requires_review','datapackStatus':'requires_review','saveRisk':'requires_review'}
  if norm(name) in old:
   row.update({'evidence':'previous official metadata, same date; see mod-candidates-20261204.json','previousRecord':old[norm(name)]['query'],'status':'reused_prior_research'});return row
  try:
   hits=get('search?'+urllib.parse.urlencode({'query':name,'limit':5}))['hits']
   allowed={norm(name)}|{norm(v) for v in ALIASES.get(name.lower(),[])}
   hit=next((v for v in hits if norm(v['title']) in allowed),None)
   if not hit:
    row.update(status='identity_requires_review',searchMatches=[{'title':h['title'],'projectId':h['project_id'],'url':'https://modrinth.com/project/'+h['slug']} for h in hits[:3]]);return row
   project=get('project/'+hit['project_id']);versions=get('project/'+project['id']+'/version?'+urllib.parse.urlencode({'loaders':json.dumps(['forge']),'game_versions':json.dumps(['1.20.1'])}))
   # Shaders use Iris/Oculus, not a Forge mod. Do not select as a mod dependency.
   row.update(projectId=project['id'],title=project['title'],projectUrl='https://modrinth.com/project/'+project['slug'],sourceUrl=project['source_url'],license=project['license'],clientSide=project['client_side'],serverSide=project['server_side'],projectType=project['project_type'],declaredLoaders=project['loaders'],declaredGameVersions=project['game_versions'],description=project['description'],forge1201FileCount=len(versions),status='published_forge1201_metadata' if versions else 'no_matching_file_on_modrinth',evidence='official project and strict Forge+1.20.1 version API')
   if versions:
    v=sorted(versions,key=lambda v:v['date_published'],reverse=True)[0]; deps=[]
    for d in v['dependencies']:
     d=dict(d)
     if d.get('project_id'):
      dep=get('project/'+d['project_id']);d.update(projectTitle=dep['title'],projectUrl='https://modrinth.com/project/'+dep['slug'])
     deps.append(d)
    row['selected']={k:v[k] for k in ['id','version_number','version_type','date_published','game_versions','loaders','files']};row['selected']['dependencies']=deps;row['downloadPage']='https://modrinth.com/project/'+project['slug']+'/version/'+v['id']
  except Exception as e:row.update(status='query_error',error=type(e).__name__+': '+str(e))
  return row
 pairs=[(g,n) for g,ns in GROUPS.items() for n in ns]
 with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:rows=list(pool.map(research,pairs))
 out=ROOT/'docs/data/reuse-candidates-20261204.json';out.write_text(json.dumps({'schema':1,'checkedDate':'2026-12-04','scope':'metadata shortlist; matching author file is not runtime compatibility; Modrinth absence is not global absence','candidates':rows},ensure_ascii=False,indent=2)+'\n','utf-8')
 from collections import Counter
 print(json.dumps({'candidates':len(rows),'statuses':Counter(r['status'] for r in rows)},ensure_ascii=False))
if __name__=='__main__':main()
