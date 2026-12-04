"""Adapt the existing offline QA launcher into each isolated smoke profile."""
import argparse
from pathlib import Path

p=argparse.ArgumentParser();p.add_argument('--root',type=Path,required=True);a=p.parse_args()
root=a.root.resolve();base=root/'work/modpack-pilot-20261204'
source=(root/'work/reuse-first-20261204/numfree-network/launch_client.py').read_text('utf-8')
for arm in ['baseline','optimized']:
    text=source.replace("root / ('work/reuse-first-20261204/numfree-network/client-' + sys.argv[2])", "root / ('work/modpack-pilot-20261204/' + sys.argv[2] + '/client')")
    text=text.replace("'-Dhtqa.root='+str(root/'work/reuse-first-20261204/numfree-network'), ", '')
    text=text.replace('127.0.0.1:25591','127.0.0.1:25596').replace('timeout=900','timeout=240')
    # Existing QA helper is not installed; no automatic mutations or inventory grants.
    (base/arm/'launch_client.py').write_text(text,'utf-8')
print('Prepared two client launchers; no game launched')
