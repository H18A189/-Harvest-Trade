"""Run prepared isolated dedicated server; report actual result, not exit code alone."""
from pathlib import Path
import argparse,subprocess,time,json
p=argparse.ArgumentParser();p.add_argument('destination',type=Path);p.add_argument('java',type=Path);p.add_argument('--attempt',default='1');p.add_argument('--supplement',action='store_true');a=p.parse_args();dst=a.destination.resolve()
previous=dst/'p6-physical-results.json'
if previous.exists():previous.replace(dst/('previous-before-attempt-'+a.attempt+'-results.json'))
with (dst/('server-attempt-'+a.attempt+'.log')).open('w',encoding='utf-8') as log:
    process=subprocess.Popen([str(a.java.resolve()),'-Xms256M','-Xmx2G','-Dhtp6.root='+str(dst),'-Dhtp6.supplement='+str(a.supplement).lower(),'@libraries/net/minecraftforge/forge/1.20.1-47.4.28/win_args.txt','nogui'],cwd=dst/'server',stdout=log,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,creationflags=subprocess.CREATE_NO_WINDOW)
    (dst/'owned-process.json').write_text(json.dumps({'pid':process.pid,'attempt':a.attempt}))
    start=time.monotonic()
    while process.poll() is None and time.monotonic()-start<550:time.sleep(2)
    if process.poll() is None:
        process.stdin.write(b'stop\n');process.stdin.flush()
        try:process.wait(45)
        except subprocess.TimeoutExpired:process.terminate();process.wait(15)
    result=json.loads((dst/'p6-physical-results.json').read_text()) if (dst/'p6-physical-results.json').exists() else None
    print(json.dumps({'exitCode':process.returncode,'seconds':round(time.monotonic()-start),'result':result},ensure_ascii=False),flush=True)
    raise SystemExit(0 if process.returncode==0 and result and result.get('status','').startswith('PASS') else 1)
