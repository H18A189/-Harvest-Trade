import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import urllib.request
import zipfile
from pathlib import Path


def main(root):
    root = Path(root).resolve()
    workspace = Path(sys.argv[3]).resolve()
    runtime = workspace / ('client-' + sys.argv[2])
    installed = root / 'outputs/HarvestTrade/economy_analysis/runtime/test_environment'
    game = runtime
    (game / 'versions/1.20.1').mkdir(parents=True,exist_ok=True)
    cache = root / 'work/gradle-home/caches'
    java = root / 'work/jdk/jdk-17.0.21.1+2/bin/java.exe'
    base = json.loads((cache / 'forge_gradle/minecraft_repo/versions/1.20.1/version.json').read_text('utf-8'))
    forge = json.loads((installed / 'versions/1.20.1-forge-47.4.28/1.20.1-forge-47.4.28.json').read_text('utf-8'))
    assert forge['id'] == '1.20.1-forge-47.4.28'
    (game / 'versions/1.20.1/1.20.1.json').write_text(json.dumps(base, indent=2), 'utf-8')
    native_dir = game / 'natives'
    native_dir.mkdir(exist_ok=True)
    libraries = installed / 'libraries'
    vanilla_libs = Path(os.environ['APPDATA']) / '.minecraft/libraries'
    cache_jars = {}
    for item in (cache / 'modules-2/files-2.1').rglob('*.jar'):
        cache_jars.setdefault(item.name, item)

    def allowed(rules):
        if not rules: return True
        allow = False
        for rule in rules:
            condition = rule.get('os', {})
            match = condition.get('name', 'windows') == 'windows'
            if 'arch' in condition: match = match and bool(re.fullmatch(condition['arch'], 'amd64'))
            if rule.get('features'): match = False
            if match: allow = rule.get('action') == 'allow'
        return allow

    downloads = []
    def artifact(info):
        path = libraries / info['path']
        if not path.exists():
            path.parent.mkdir(parents=True, exist_ok=True)
            old = vanilla_libs / info['path']
            if old.exists(): shutil.copy2(old, path)
            elif path.name in cache_jars: shutil.copy2(cache_jars[path.name], path)
            elif info.get('url'):
                request = urllib.request.Request(info['url'], headers={'User-Agent': 'Mozilla/5.0'})
                with urllib.request.urlopen(request, timeout=60) as response: path.write_bytes(response.read())
                downloads.append(info['url'])
            else: raise FileNotFoundError(str(path))
        if info.get('sha1') and hashlib.sha1(path.read_bytes()).hexdigest() != info['sha1']:
            raise RuntimeError('Library checksum mismatch: ' + str(path))
        return path

    # Forge entries take precedence over the corresponding vanilla library.
    combined = {}
    for lib in base['libraries'] + forge['libraries']:
        name = lib['name'].split(':')
        combined[tuple(name[:2] + name[3:])] = lib
    classpath = []
    for lib in combined.values():
        if not allowed(lib.get('rules')): continue
        info = lib.get('downloads', {})
        if info.get('artifact'): classpath.append(str(artifact(info['artifact'])))
        classifier = lib.get('natives', {}).get('windows')
        if classifier:
            classifier = classifier.replace('${arch}', '64')
            path = artifact(info['classifiers'][classifier])
            with zipfile.ZipFile(path) as archive:
                for entry in archive.infolist():
                    if entry.filename.lower().endswith('.dll'):
                        (native_dir / Path(entry.filename).name).write_bytes(archive.read(entry))
    classpath.append(str(installed / 'versions/1.20.1/1.20.1.jar'))
    props = {
        'natives_directory': str(native_dir), 'launcher_name': 'RuntimeCatalogProbe', 'launcher_version': '1',
        'classpath': os.pathsep.join(classpath), 'classpath_separator': os.pathsep,
        'library_directory': str(libraries), 'version_name': forge['id'],
        'auth_player_name': 'HTQA_'+sys.argv[2].upper(), 'game_directory': str(game),
        'assets_root': str(cache / 'forge_gradle/assets'), 'assets_index_name': base['assetIndex']['id'],
        'auth_uuid': '03d05c0b4d4f486a9abcb16e1a870b1a', 'auth_access_token': '0',
        'clientid': '0', 'auth_xuid': '0', 'user_type': 'legacy', 'version_type': 'release',
        'user_properties': '{}', 'version_type': 'release'
    }
    def expand(text):
        return re.sub(r'\$\{([^}]+)\}', lambda m: props.get(m[1], m[0]), text)
    def arguments(entries):
        result = []
        for entry in entries:
            if isinstance(entry, dict):
                if not allowed(entry.get('rules')): continue
                entry = entry['value']
            for value in entry if isinstance(entry, list) else [entry]: result.append(expand(value))
        return result
    argv = [str(java), '-Dhtloot.root='+str(workspace), '-Xmx2G', '-Xms512M', '-Dcatalogprobe.output=' + str(runtime)]
    argv += arguments(base['arguments']['jvm'] + forge['arguments']['jvm'])
    argv = [arg + ',1.20.1.jar' if arg.startswith('-DignoreList=') else arg for arg in argv]
    argv += [forge['mainClass']]
    argv += arguments(base['arguments']['game'] + forge['arguments']['game'])
    argv += ['--quickPlayMultiplayer','127.0.0.1:25594']
    if any('${' in arg for arg in argv): raise RuntimeError('Unresolved launch placeholder')
    manifest_path = runtime / 'session_manifest.json'
    previous = json.loads(manifest_path.read_text('utf-8')) if manifest_path.exists() else {}
    attempts = previous.get('launchCount', 0)
    previous_world = game / 'saves/catalog-diagnostics'
    if previous_world.exists():
        previous_world.rename(game / ('saves/catalog-diagnostics-attempt-' + str(attempts)))
    if (runtime / 'launch-console.log').exists():
        shutil.copy2(runtime / 'launch-console.log', runtime / ('bootstrap-attempt-' + str(attempts) + '.log'))
    if (runtime / 'errors.json').exists():
        shutil.copy2(runtime / 'errors.json', runtime / ('exporter-attempt-' + str(attempts) + '-errors.json'))
    manifest = {'status': 'launching', 'minecraft': '1.20.1', 'forge': '47.4.28', 'java': '17',
                'launchCount': attempts + 1, 'gameDir': str(game), 'mainClass': forge['mainClass'],
                'modFiles': {item.name: hashlib.sha256(item.read_bytes()).hexdigest() for item in (game / 'mods').glob('*.jar')},
                'downloadedLibraryUrls': downloads}
    manifest_path.write_text(json.dumps(manifest, indent=2), 'utf-8')
    print('Launching isolated Forge 47.4.28 with', len(manifest['modFiles']), 'mod files', flush=True)
    with (runtime / 'launch-console.log').open('w', encoding='utf-8') as log:
        process = subprocess.Popen(argv, cwd=game, stdout=log, stderr=subprocess.STDOUT)
        try: code = process.wait(timeout=900)
        except subprocess.TimeoutExpired:
            process.terminate()
            code = process.wait(timeout=30)
            manifest['timeout'] = True
    manifest['exitCode'] = code
    manifest['status'] = 'exited; use server qa-results for assertions'
    manifest_path.write_text(json.dumps(manifest, indent=2), 'utf-8')
    print(json.dumps({'status': manifest['status'], 'exitCode': code, 'log': str(runtime / 'launch-console.log')}))


if __name__ == '__main__': main(sys.argv[1])
