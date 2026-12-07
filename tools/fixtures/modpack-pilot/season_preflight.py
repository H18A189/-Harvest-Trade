"""Inspect factual IDs; optional local-only datapack conversion without changing JARs."""
import argparse,hashlib,json,zipfile
from pathlib import Path

def main():
    p=argparse.ArgumentParser();p.add_argument('--root',type=Path,required=True);a=p.parse_args()
    repo=Path(__file__).resolve().parents[3];root=a.root.resolve()
    source=root/'work/reuse-first-20261204/candidate-files/croptopia_serene_seasons-1.0.0-1.20.1-forge.jar'
    crop=root/'work/reuse-first-20261204/numfree-network/server/mods/Croptopia-1.20.1-FORGE-4.0.1.jar'
    seasons=root/'work/reuse-first-20261204/candidate-files/SereneSeasons-forge-1.20.1-9.1.0.3.jar'
    exported=json.loads((root/'outputs/HarvestTrade/economy_analysis/runtime/items.json').read_text('utf-8'))
    items={x['id'] for x in exported}
    with zipfile.ZipFile(crop) as c:
        blocks={'croptopia:'+Path(n).stem for n in c.namelist() if n.startswith('assets/croptopia/blockstates/') and n.endswith('.json')}
        manifest=c.read('META-INF/MANIFEST.MF').decode()
    results=[]
    local=root/'work/modpack-pilot-20261204/season-datapack-uninstalled'
    with zipfile.ZipFile(source) as jar,zipfile.ZipFile(seasons) as ss:
        for n in jar.namelist():
            if '/tags/' not in n or not n.endswith('.json'):continue
            data=json.loads(jar.read(n));kind=n.split('/')[3];ids=data['values']
            valid=items if kind=='items' else blocks
            missing=[v for v in ids if v not in valid]
            results.append({'tag':n,'count':len(ids),'missingIds':missing,'tagExistsInSeasonsJar':n in ss.namelist(),
                'validation':'historical runtime item registry' if kind=='items' else 'blockstate asset names, not fresh runtime registry'})
            # Local proposal uses optional entries to avoid bad references breaking a reload.
            # Keep uninstalled until season engine/dependency and growth behavior are tested.
            target=local/n;target.parent.mkdir(parents=True,exist_ok=True)
            target.write_text(json.dumps({'replace':False,'values':[{'id':v,'required':False} for v in ids]},indent=2)+'\n')
    (local/'pack.mcmeta').write_text(json.dumps({'pack':{'pack_format':15,'description':'Local uninstalled seasonal tag experiment'}})+'\n')
    report={'date':'2026-12-04','status':'static_preflight_only_datapack_uninstalled','sourceSha256':hashlib.sha256(source.read_bytes()).hexdigest(),
        'sereneSeasons':'9.1.0.3','requiredDependency':'glitchcore >=0.0.1.1; absent in baseline; season runtime not launched',
        'compatJarBlocker':'Croptopia >=2.2.0 required, baseline runtime has 0.0NONE; no JAR metadata patched',
        'croptopiaImplementationVersionLines':[x for x in manifest.splitlines() if 'Version' in x],
        'configKeysVerifiedByJavap':['general.seasonal_crops','general.crop_tooltips','general.out_of_season_crop_behavior','general.underground_fertility_level'],
        'tags':results,'limitations':['blocks checked by asset names only','historical item export, not fresh registry dump','local datapack not committed or installed','growth, tooltip, greenhouse and orchard behavior untested','GlitchCore official file not yet selected; no forced season launch']}
    (repo/'docs/data/modpack-pilot-season-preflight-20261204.json').write_text(json.dumps(report,indent=2)+'\n')
    print(json.dumps({'tags':len(results),'missing':sum(len(x['missingIds']) for x in results),'status':report['status']}))

if __name__=='__main__':main()
