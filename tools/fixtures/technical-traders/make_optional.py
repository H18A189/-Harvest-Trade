from pathlib import Path
import shutil,subprocess
import argparse
p=argparse.ArgumentParser();p.add_argument('--root',type=Path,required=True);p.add_argument('--workspace',type=Path,required=True);a=p.parse_args();w=a.workspace.resolve();r=a.root.resolve();s=w/'optional-server';(s/'mods').mkdir(parents=True,exist_ok=True)
exclude={'create_better_villagers-1.3.2.jar','underground_village-1.5.5.jar','cloth-config-11.1.136-forge.jar'}
for jar in (w/'server/mods').glob('*.jar'):
 if jar.name not in exclude:shutil.copy2(jar,s/'mods'/jar.name)
(s/'eula.txt').write_text('eula=true\n');(s/'server.properties').write_text((w/'server/server.properties').read_text('utf-8').replace('HTTechnicalNew','HTTechnicalOptional'),'utf-8')
if not (s/'libraries').exists():subprocess.run(['cmd','/c','mklink','/J',str(s/'libraries'),str(r/'work/ency13-server/libraries')],check=True,stdout=subprocess.DEVNULL)
