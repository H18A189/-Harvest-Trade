"""Run only the prepared isolated profile; no simultaneous performance measurements."""
from pathlib import Path
import argparse,json,subprocess,sys,time
p=argparse.ArgumentParser();p.add_argument('--root',type=Path,required=True);p.add_argument('--workspace',type=Path,required=True);p.add_argument('--transfer',action='store_true');a=p.parse_args()
r=a.root.resolve();w=a.workspace.resolve();java=r/'work/jdk/jdk-17.0.21.1+2/bin/java.exe';launcher=Path(__file__).with_name('launch_client.py')
failure=w/('loot-transfer-failure.json' if a.transfer else 'loot-failure.json')
if failure.exists():raise SystemExit('Preserve and inspect previous failure before a deliberate retry: '+str(failure))
if not a.transfer and (w/'loot-containers.json').exists():raise SystemExit('Main matrix already produced results; choose a fresh workspace, do not overwrite')
outcomes=[]
for epoch in ['transfer'] if a.transfer else [1,2]:
 roles=['a','b'] if a.transfer else ['a'];logs=[];children=[];launched=False;server=None
 def log(name):
  f=(w/name).open('w',encoding='utf-8');logs.append(f);return f
 for who in roles:
  for name in ['stop.txt','eat.txt','drop.txt']:(w/('client-'+who)/name).unlink(missing_ok=True)
 args=[str(java),'-Xms256M','-Xmx2G','-Dhtloot.root='+str(w)]
 if epoch==2:args+=['-Dhtloot.restart=true']
 if a.transfer:args+=['-Dhtloot.transfer=true']
 args+=['@libraries/net/minecraftforge/forge/1.20.1-47.4.28/win_args.txt','nogui']
 try:
  server=subprocess.Popen(args,cwd=w/'server',stdout=log(f'server-{epoch}.log'),stderr=subprocess.STDOUT,stdin=subprocess.PIPE,creationflags=subprocess.CREATE_NO_WINDOW);start=time.monotonic()
  while time.monotonic()-start<480:
   text=(w/f'server-{epoch}.log').read_text('utf-8',errors='replace')
   if 'Done (' in text and not launched:
    for who in roles:
     children.append(subprocess.Popen([sys.executable,str(launcher),str(r),who,str(w)],stdout=log(f'client-{who}-{epoch}.log'),stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW));time.sleep(4)
    launched=True
   if server.poll() is not None or (w/'stop-server.txt').exists():break
   time.sleep(2)
  if server.poll() is None:server.stdin.write(b'stop\n');server.stdin.flush();server.wait(45)
  for who in roles:(w/('client-'+who)/'stop.txt').write_text('stop')
  for child in children:
   try:child.wait(50)
   except subprocess.TimeoutExpired:child.terminate();child.wait(10)
  result={'epoch':epoch,'serverExit':server.poll(),'clients':len(children),'clientExit':[c.poll() for c in children],'failure':failure.exists()};outcomes.append(result);print(json.dumps(result),flush=True)
  if server.returncode!=0 or failure.exists() or len(children)!=len(roles) or any(c.returncode!=0 for c in children):raise RuntimeError('Diagnostic run failed; inspect local logs and case results')
 finally:
  if server and server.poll() is None:server.terminate();server.wait(15)
  for child in children:
   if child.poll() is None:child.terminate();child.wait(15)
  for f in logs:f.close()
names=['loot-transfer.json','loot-resource-reload.json'] if a.transfer else ['loot-containers.json','loot-security.json','loot-consumption.json','loot-chunk-reload.json','loot-restart.json']
assert all(json.loads((w/name).read_text('utf-8'))['status']=='PASS' for name in names)
(w/('transfer-processes.json' if a.transfer else 'main-processes.json')).write_text(json.dumps(outcomes,indent=2),'utf-8')
