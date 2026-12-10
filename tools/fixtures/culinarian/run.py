from pathlib import Path
import subprocess,sys,time,json
import argparse
p=argparse.ArgumentParser();p.add_argument('--root',type=Path,required=True);p.add_argument('--workspace',type=Path,required=True);p.add_argument('--modes',nargs='+',choices=['main','restart','final'],default=['main','restart','final']);a=p.parse_args();w=a.workspace.resolve();r=a.root.resolve();java=r/'work/jdk/jdk-17.0.21.1+2/bin/java.exe';results=[]
assert not (w/'culinarian-failure.json').exists(),'preserve previous failure before retry'
for mode in a.modes:
 if mode=='final':
  f=w/'server/config/harvesttrade-food-trading.json'
  if f.exists():
   backup=f.with_name('harvesttrade-food-trading.before-final.json')
   if backup.exists():raise SystemExit('Final configuration backup already exists; preserve prior results')
   f.rename(backup)
 logs=[];children=[];launched=False;directory=w/('optional-server' if mode=='optional' else 'server')
 def log(name):
  f=(w/name).open('w',encoding='utf-8');logs.append(f);return f
 for who in ['a','b']:
  for name in ['stop.txt','action.json','ready.json','go.json','sent.json','portrait.txt']:(w/('client-'+who)/name).unlink(missing_ok=True)
 args=[str(java),'-Xms256M','-Xmx2G','-Dfml.readTimeout=120','-Dhtfood.root='+str(w)]
 if mode!='main':args+=['-Dhtfood.'+mode+'=true']
 if mode=='main' and (w/'resume-cycle.txt').exists():args+=['-Dhtfood.resumeCycle=true']
 args+=['@libraries/net/minecraftforge/forge/1.20.1-47.4.28/win_args.txt','nogui']
 server=subprocess.Popen(args,cwd=directory,stdin=subprocess.PIPE,stdout=log('server-'+mode+'.log'),stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW);start=time.monotonic()
 try:
  while time.monotonic()-start<1200:
   text=(w/('server-'+mode+'.log')).read_text('utf-8',errors='replace')
   if 'Done (' in text and not launched and mode!='optional':
    for who in ['a','b']:children.append(subprocess.Popen([sys.executable,str(w/'launch_client.py'),str(r),who,str(w)],stdout=log('client-'+who+'-'+mode+'.log'),stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW));time.sleep(20)
    launched=True
   if server.poll() is not None or (w/'stop-server.txt').exists():break
   time.sleep(2)
  if server.poll() is None:server.stdin.write(b'stop\n');server.stdin.flush();server.wait(45)
  for who in ['a','b']:(w/('client-'+who)/'stop.txt').write_text('stop')
  for c in children:
   try:c.wait(50)
   except subprocess.TimeoutExpired:c.terminate();c.wait(10)
  row={'mode':mode,'serverExit':server.poll(),'clientExit':[c.poll() for c in children],'failure':(w/'culinarian-failure.json').exists()};results.append(row);print(json.dumps(row),flush=True);(w/'process-outcomes.json').write_text(json.dumps(results,indent=2))
  if row['serverExit']!=0 or row['failure'] or any(code!=0 for code in row['clientExit']):raise RuntimeError('diagnostic failure')
  result=json.loads((w/('culinarian-complete.json' if mode=='main' else 'culinarian-'+mode+'.json')).read_text('utf-8'));assert result['status']=='PASS'
 finally:
  if server.poll() is None:server.terminate();server.wait(15)
  for c in children:
   if c.poll() is None:c.terminate();c.wait(15)
  for f in logs:f.close()
