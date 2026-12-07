"""Build a separate diagnostic helper and NEW isolated profiles; never edit original JAR/worlds."""
from pathlib import Path
import argparse,hashlib,json,os,shutil,subprocess,zipfile
p=argparse.ArgumentParser();p.add_argument('--root',type=Path,required=True);p.add_argument('--workspace',type=Path,required=True);a=p.parse_args()
r=a.root.resolve();w=a.workspace.resolve();repo=r/'outputs/HarvestTrade';fixtures=Path(__file__).resolve().parent
if w.exists():raise SystemExit('Choose a new workspace: existing results/worlds must be preserved')
w.mkdir(parents=True);project=w/'project';project.mkdir()
for name in ['build.gradle','settings.gradle','gradle.properties','gradlew','gradlew.bat']:shutil.copy2(repo/name,project/name)
for name in ['src','gradle']:shutil.copytree(repo/name,project/name)
target=project/'src/main/java/harvesttrade/loottest';target.mkdir(parents=True)
for source in fixtures.glob('*.java'):shutil.copy2(source,target/source.name)
env=os.environ.copy();env['JAVA_HOME']=str(r/'work/jdk/jdk-17.0.21.1+2');env['GRADLE_USER_HOME']=str(r/'work/gradle-home')
with (w/'diagnostic-build.log').open('w',encoding='utf-8') as log:subprocess.run([str(project/'gradlew.bat'),'jar','reobfJar','--offline','--console=plain'],cwd=project,env=env,stdout=log,stderr=subprocess.STDOUT,check=True)
version=next(line.split('=',1)[1] for line in (repo/'gradle.properties').read_text('utf-8').splitlines() if line.startswith('mod_version='))
clean=repo/f'build/libs/harvesttrade-{version}.jar';combined=project/f'build/libs/harvesttrade-{version}.jar';helper=w/'loot-test-probe.jar'
with zipfile.ZipFile(clean) as jar:assert not any(n.startswith('harvesttrade/loottest/') for n in jar.namelist())
with zipfile.ZipFile(combined) as source,zipfile.ZipFile(helper,'w',zipfile.ZIP_DEFLATED) as out:
 for name in source.namelist():
  if name.startswith('harvesttrade/loottest/') and name.endswith('.class'):out.writestr(name,source.read(name))
 out.writestr('META-INF/mods.toml','modLoader="javafml"\nloaderVersion="[47,)"\nlicense="All Rights Reserved"\n[[mods]]\nmodId="harvesttrade_loot_test"\nversion="1"\ndisplayName="Isolated loot test"\n')
 out.writestr('pack.mcmeta',json.dumps({'pack':{'pack_format':15,'description':'Isolated loot test'}}))
mods=json.loads((repo/'docs/data/planned-core-no-numismatics.json').read_text('utf-8'))['mods'];assert len(mods)==26
for profile in ['server','client-a','client-b']:
 directory=w/profile;(directory/'mods').mkdir(parents=True)
 for row in mods:
  source=repo/'reference_mods'/row['file'];assert hashlib.sha256(source.read_bytes()).hexdigest()==row['sha256'];shutil.copy2(source,directory/'mods'/source.name)
 shutil.copy2(clean,directory/'mods'/clean.name);shutil.copy2(helper,directory/'mods'/helper.name)
 if profile.startswith('client'):(directory/'options.txt').write_text('lang:ru_ru\nguiScale:2\nrenderDistance:2\nsimulationDistance:2\nmaxFps:60\npauseOnLostFocus:false\n',encoding='utf-8')
server=w/'server';(server/'eula.txt').write_text('eula=true\n')
(server/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=25594\nonline-mode=false\nlevel-name=HTLootNew\nlevel-seed=20261204\nlevel-type=minecraft:flat\ngenerate-structures=false\nview-distance=2\nsimulation-distance=2\nspawn-protection=0\nmax-tick-time=120000\n')
# Existing installed Forge libraries are read-only shared; no game world is shared.
libraries=r/'work/ency13-server/libraries';assert (libraries/'net/minecraftforge/forge/1.20.1-47.4.28/win_args.txt').exists()
subprocess.run(['cmd','/c','mklink','/J',str(server/'libraries'),str(libraries)],check=True,stdout=subprocess.DEVNULL)
print(json.dumps({'workspace':str(w),'version':version,'thirdPartyJars':26,'cleanJarSha256':hashlib.sha256(clean.read_bytes()).hexdigest(),'helperSeparate':True}))
