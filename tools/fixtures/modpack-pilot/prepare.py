"""Prepare disposable profiles. Never modifies source JARs or existing worlds."""
import argparse, hashlib, json, re, shutil, urllib.request, zipfile
from pathlib import Path

def digest(path, algorithm='sha256'):
    return hashlib.new(algorithm, path.read_bytes()).hexdigest()

def main():
    p = argparse.ArgumentParser()
    p.add_argument('--root', type=Path, required=True)
    a = p.parse_args()
    repo = Path(__file__).resolve().parents[3]
    root = a.root.resolve()
    out = root/'work/modpack-pilot-20261204'
    out.mkdir(exist_ok=True)
    candidates = json.loads((repo/'docs/data/reuse-candidates-20261204.json').read_text('utf-8'))['candidates']
    source = root/'work/reuse-first-20261204/numfree-network/server'
    base = json.loads((repo/'docs/data/planned-core-no-numismatics.json').read_text('utf-8'))['mods']
    cache = out/'downloads'; cache.mkdir(exist_ok=True)
    extra = []
    for query in ['ModernFix', 'FerriteCore', 'Embeddium', 'spark']:
        candidate = next(x for x in candidates if x['query']==query)
        version = candidate['selected']; file = next(x for x in version['files'] if x['primary'])
        target = cache/file['filename']
        existing = root/'work/reuse-first-20261204/candidate-files'/file['filename']
        if not target.exists():
            if existing.exists(): shutil.copy2(existing, target)
            else:
                req = urllib.request.Request(file['url'], headers={'User-Agent':'HarvestTrade-local-profile/1'})
                with urllib.request.urlopen(req, timeout=60) as response: target.write_bytes(response.read())
        for alg, expected in file['hashes'].items():
            assert digest(target,alg)==expected, file['filename']+' checksum '+alg
        with zipfile.ZipFile(target) as jar: metadata=jar.read('META-INF/mods.toml').decode()
        extra.append({'query':query,'file':target.name,'version':version['version_number'],
                      'datePublished':version['date_published'],'url':file['url'],
                      'sha256':digest(target),'officialHashes':file['hashes'],
                      'side':'client' if query=='Embeddium' else 'both',
                      'dependenciesToml':[re.sub(r'\s*#.*','',line).strip() for section in re.split(r'(?=\[\[dependencies\.)',metadata)[1:] for line in section.splitlines() if line.strip() and not line.lstrip().startswith('#')]})
    profiles={}
    for name in ['baseline','optimized']:
        profiles[name]={}
        for side in ['server','client']:
            game=out/name/side; (game/'mods').mkdir(parents=True,exist_ok=True)
            assert not list((game/'mods').glob('*.jar')), 'Refusing to overwrite an existing profile'
            for entry in base:
                src=source/'mods'/entry['file']
                assert digest(src)==entry['sha256'],entry['file']
                shutil.copy2(src, game/'mods'/src.name)
            ht=root/'outputs/harvesttrade-0.2.13.1-alpha.jar'
            shutil.copy2(ht,game/'mods'/ht.name)
            for item in extra:
                if item['query']=='spark' or (name=='optimized' and (side=='client' or item['side']=='both')):
                    shutil.copy2(cache/item['file'],game/'mods'/item['file'])
            if side=='server':
                # Junction points to immutable shared Forge libraries; profiles own all writable data.
                (game/'eula.txt').write_text('eula=true\n')
                properties='server-ip=127.0.0.1\nserver-port=25596\nonline-mode=false\nlevel-name=pilot-world\nlevel-seed=20261204\nlevel-type=minecraft:flat\ngenerate-structures=false\nview-distance=2\nsimulation-distance=2\nmax-players=2\nspawn-protection=0\nmax-tick-time=180000\n'
                (game/'server.properties').write_text(properties)
            else:
                (game/'options.txt').write_text('renderDistance:2\nsimulationDistance:2\nmaxFps:60\nenableVsync:false\n')
            profiles[name][side]={'files':[{'file':f.name,'sha256':digest(f)} for f in sorted((game/'mods').glob('*.jar'))]}
    manifest={'schema':1,'date':'2026-12-04','status':'experimental_not_final_modpack',
              'platform':{'minecraft':'1.20.1','forge':'47.4.28','java':17,'ht':'0.2.13.1-alpha'},
              'baselineThirdPartyCount':len(base),'sparkInBothArms':True,'optimization':extra,'profiles':profiles}
    (repo/'docs/data/modpack-pilot-manifest-20261204.json').write_text(json.dumps(manifest,indent=2)+'\n')
    print(json.dumps({'prepared':True,'baselineThirdPartyCount':len(base),'profiles':{n:{s:len(v['files']) for s,v in sides.items()} for n,sides in profiles.items()}}))

if __name__=='__main__':main()
