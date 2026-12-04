"""Python 3.11+: targeted official-file inspection, no installation or registry export."""
import argparse, concurrent.futures, hashlib, json, re, tomllib, urllib.request, zipfile
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
NAMES=['Serene Seasons','SeasonHUD','Bountiful',"Lightman's Currency",'Pueblo Vivo',"DragN's Livestock Overhaul",'Genetic Animals',"ChoiceTheorem's Overhauled Village",'ModernFix','Embeddium']
def main():
 p=argparse.ArgumentParser();p.add_argument('--cache',type=Path,required=True);a=p.parse_args();a.cache.mkdir(parents=True,exist_ok=True)
 data=json.loads((ROOT/'docs/data/reuse-candidates-20261204.json').read_text('utf-8'))
 def fetch(row):
  f=next((x for x in row['selected']['files'] if x.get('primary')),row['selected']['files'][0]);target=a.cache/f['filename']
  if not target.exists():
   req=urllib.request.Request(f['url'],headers={'User-Agent':'HarvestTrade-audit/1'})
   with urllib.request.urlopen(req,timeout=25) as r:target.write_bytes(r.read())
  raw=target.read_bytes();assert hashlib.sha512(raw).hexdigest()==f['hashes']['sha512'],'Official SHA512 mismatch'
  with zipfile.ZipFile(target) as z:
   toml=tomllib.loads(z.read('META-INF/mods.toml').decode('utf-8'));names=z.namelist()
   return {'query':row['query'],'file':f['filename'],'url':f['url'],'sha256':hashlib.sha256(raw).hexdigest(),'modIds':[x['modId'] for x in toml.get('mods',[])],'licenseDeclared':toml.get('license'),'dependenciesToml':toml.get('dependencies',{}),'modLoader':toml.get('modLoader'),'loaderVersion':toml.get('loaderVersion'),'configClassCandidates':[n for n in names if re.search(r'(config|api)/[^/]+\.class$',n,re.I)][:60],'dataNamespaces':sorted({n.split('/')[1] for n in names if n.startswith('data/') and len(n.split('/'))>2}),'apiSemantics':'requires_review: class names and TOML alone do not prove compatibility','installed':False}
 rows=[r for r in data['candidates'] if r['query'] in NAMES]
 def safe(row):
  try:return fetch(row)
  except Exception as ex:return {'query':row['query'],'status':'requires_review','errorType':type(ex).__name__,'installed':False}
 with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:out=list(pool.map(safe,rows))
 (ROOT/'docs/data/reuse-file-inspection-20261204.json').write_text(json.dumps({'scope':'targeted official JAR metadata; no installation or full catalog export','files':out},ensure_ascii=False,indent=2)+'\n','utf-8')
 for row in out:print(row['query'],row.get('modIds'),row.get('dependenciesToml'),row.get('errorType'))
if __name__=='__main__':main()
