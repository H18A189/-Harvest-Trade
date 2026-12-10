from pathlib import Path
import json,shutil,subprocess,os,zipfile,hashlib
import argparse
p=argparse.ArgumentParser();p.add_argument('--root',type=Path,required=True);p.add_argument('--workspace',type=Path,required=True);p.add_argument('--additions',type=Path);a=p.parse_args();w=a.workspace.resolve();r=a.root.resolve();repo=r/'outputs/HarvestTrade';project=w/'project'
if (w/'server').exists():raise SystemExit('Choose a fresh workspace; existing worlds/results are preserved')
w.mkdir(parents=True,exist_ok=True)
source=a.additions or r/'work/beta-traders-20261207'
for row in json.loads((repo/'docs/data/technical-traders-mods.json').read_text('utf-8'))['newThirdPartyFiles']:
 f=source/row['file'];assert hashlib.sha512(f.read_bytes()).hexdigest()==row['sha512'];shutil.copy2(f,w/f.name)
project.mkdir(exist_ok=True)
for n in ['build.gradle','settings.gradle','gradle.properties','gradlew','gradlew.bat']:shutil.copy2(repo/n,project/n)
for n in ['src','gradle']:shutil.copytree(repo/n,project/n,dirs_exist_ok=True)
dest=project/'src/main/java/harvesttrade/foodtest';dest.mkdir(parents=True,exist_ok=True)
for f in (repo/'tools/fixtures/culinarian').glob('*.java'):shutil.copy2(f,dest/f.name)
env=os.environ.copy();env['JAVA_HOME']=str(r/'work/jdk/jdk-17.0.21.1+2');env['GRADLE_USER_HOME']=str(r/'work/gradle-home')
with (w/'diagnostic-build.log').open('w',encoding='utf-8') as log:subprocess.run([str(project/'gradlew.bat'),'jar','reobfJar','-Dorg.gradle.jvmargs=-Xmx3G -Dfile.encoding=UTF-8 -Dsun.net.client.defaultReadTimeout=15000 -Dsun.net.client.defaultConnectTimeout=15000','--offline','--console=plain'],cwd=project,env=env,stdout=log,stderr=subprocess.STDOUT,check=True)
clean=repo/'build/libs/harvesttrade-0.2.16-alpha.jar';combined=project/'build/libs/harvesttrade-0.2.16-alpha.jar';helper=w/'culinarian-test-probe.jar'
with zipfile.ZipFile(combined) as source,zipfile.ZipFile(helper,'w',zipfile.ZIP_DEFLATED) as out:
 for n in source.namelist():
  if n.startswith('harvesttrade/foodtest/') and n.endswith('.class'):out.writestr(n,source.read(n))
 out.writestr('META-INF/mods.toml','modLoader="javafml"\nloaderVersion="[47,)"\nlicense="All Rights Reserved"\n[[mods]]\nmodId="harvesttrade_food_test"\nversion="1"\ndisplayName="Isolated Culinarian probe"\n')
 out.writestr('pack.mcmeta',json.dumps({'pack':{'pack_format':15,'description':'Isolated test'}}))
mods=json.loads((repo/'docs/data/planned-core-no-numismatics.json').read_text('utf-8'))['mods']
added=[w/'create_better_villagers-1.3.2.jar',w/'underground_village-1.5.5.jar',w/'cloth-config-11.1.136-forge.jar']
for profile in ['server','client-a','client-b']:
 m=w/profile/'mods';m.mkdir(parents=True,exist_ok=True)
 for row in mods:
  f=repo/'reference_mods'/row['file'];assert hashlib.sha256(f.read_bytes()).hexdigest()==row['sha256'];shutil.copy2(f,m/f.name)
 for f in [clean,helper,*added]:shutil.copy2(f,m/f.name)
 if profile.startswith('client') and not (w/profile/'options.txt').exists():(w/profile/'options.txt').write_text('lang:ru_ru\nguiScale:2\nrenderDistance:2\nsimulationDistance:2\nmaxFps:60\npauseOnLostFocus:false\n','utf-8')
server=w/'server';(server/'eula.txt').write_text('eula=true\n')
if not (server/'server.properties').exists():(server/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=25592\nonline-mode=false\nlevel-name=HTCulinarian20261210\nlevel-seed=20261207\nlevel-type=minecraft:flat\ngenerate-structures=false\nview-distance=3\nsimulation-distance=3\nspawn-protection=0\nmax-tick-time=120000\n')
if not (server/'libraries').exists():subprocess.run(['cmd','/c','mklink','/J',str(server/'libraries'),str(r/'work/ency13-server/libraries')],check=True,stdout=subprocess.DEVNULL)
s=(repo/'tools/fixtures/regional-loot/launch_client.py').read_text('utf-8').replace('-Dhtloot.root=','-Dhtfood.root=').replace('127.0.0.1:25594','127.0.0.1:25592').replace("'-Xmx2G', '-Xms512M'", "'-Xmx2G', '-Xms512M', '-Dfml.readTimeout=120'");(w/'launch_client.py').write_text(s,'utf-8')
for profile in ['server','client-a','client-b']:
 c=w/profile/'config';c.mkdir(exist_ok=True);# New public default is exercised on first server startup.
 if profile.startswith('client'):
  o=w/profile/'options.txt';text=o.read_text('utf-8');text='\n'.join(line for line in text.splitlines() if not line.startswith('tutorialStep:'))+'\ntutorialStep:none\n';o.write_text(text,'utf-8')
print('prepared separate Culinarian helper and29-mod profiles')
