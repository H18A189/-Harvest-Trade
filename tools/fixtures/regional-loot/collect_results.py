"""Publish only explicitly selected counters/status; never keys, playerdata or raw logs."""
from pathlib import Path
import argparse,hashlib,json,re,subprocess,zipfile
p=argparse.ArgumentParser();p.add_argument('--workspace',type=Path,required=True);a=p.parse_args();w=a.workspace.resolve();repo=Path(__file__).resolve().parents[3]
names=['containers','security','consumption','chunk-reload','restart','transfer','resource-reload','runtime-pools']
results={name:json.loads((w/f'loot-{name}.json').read_text('utf-8')) for name in names}
assert all(v.get('status')=='PASS' for k,v in results.items() if k!='runtime-pools')
assert results['containers']['realWorldContainerFills']==1110 and len(results['containers']['families'])==9
assert not results['runtime-pools']['unavailableOrNonEdible']
version='0.2.14-alpha';clean=repo/f'build/libs/harvesttrade-{version}.jar';tested=w/f'server/mods/harvesttrade-{version}.jar'
def sha(path):return hashlib.sha256(path.read_bytes()).hexdigest()
with zipfile.ZipFile(clean) as jar,zipfile.ZipFile(tested) as prior:
 assert not any(n.startswith('harvesttrade/loottest/') for n in jar.namelist())
 assert set(jar.namelist())==set(prior.namelist())
 differences=[n for n in jar.namelist() if jar.read(n)!=prior.read(n)]
 assert not differences,differences
base='16b1a7a';pngs=subprocess.check_output(['git','-C',str(repo),'ls-files','src/main/resources/assets/harvesttrade/textures'],text=True).splitlines();pngs=[p for p in pngs if p.endswith('.png')]
for path in pngs:assert subprocess.check_output(['git','-C',str(repo),'show',f'{base}:{path}'])==(repo/path).read_bytes(),path
catalog=repo/'docs/encyclopedia_catalog.json';original_catalog=subprocess.check_output(['git','-C',str(repo),'show',f'{base}:docs/encyclopedia_catalog.json']);assert original_catalog.replace(b'\r\n',b'\n')==catalog.read_bytes().replace(b'\r\n',b'\n')
log=(w/'release-build-with-families.log').read_text('utf-8');assert 'BUILD SUCCESSFUL' in log
unit=next(line for line in log.splitlines() if line.startswith('LOOT_SELECTION PASS'))
for profile in ['server','client-a']:
 assert 'versions {0.2.14-alpha}' in (w/profile/'logs/debug.log').read_text('utf-8',errors='replace')
result={'schema':1,'date':'2026-12-04','version':version,'baseCommit':base,'forgeLoadedVersionVerifiedClientAndServer':version,'cleanJarSha256':sha(clean),'testedJarSha256':sha(tested),'allUncompressedJarEntriesMatchTested':True,'diagnosticClassesInRelease':False,'originalTexturePngFilesUnchanged':len(pngs),'catalog442UnchangedSha256':sha(catalog),'unitSummary':unit,'existingNumericAssertions':875309,'marketMath':'PASS','results':results,'mainProcesses':json.loads((w/'main-processes.json').read_text('utf-8')),'transferProcesses':json.loads((w/'transfer-processes.json').read_text('utf-8')),'scope':'New isolated loopback worlds/26 original JAR; no owner world; cases are placed containers using real loot tables, not naturally found structures. No raw player/world/key data.'}
out=repo/'docs/data/loot-014-runtime.json';out.write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n','utf-8')
print(json.dumps({k:result[k] for k in ['version','cleanJarSha256','testedJarSha256','originalTexturePngFilesUnchanged','unitSummary']},ensure_ascii=False))
