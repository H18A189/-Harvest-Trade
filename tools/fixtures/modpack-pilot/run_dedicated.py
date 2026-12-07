"""One disposable dedicated arm; run only during an agreed exclusive window."""
import argparse,json,re,subprocess,time
from pathlib import Path
import psutil

def main():
    p=argparse.ArgumentParser();p.add_argument('--root',type=Path,required=True)
    p.add_argument('--arm',choices=['baseline','optimized'],required=True)
    p.add_argument('--steady-seconds',type=int,default=90);a=p.parse_args()
    root=a.root.resolve();base=root/'work/modpack-pilot-20261204';game=base/a.arm/'server'
    assert not (game/'pilot-world').exists(),'A fresh world is required'
    java=root/'work/jdk/jdk-17.0.21.1+2/bin/java.exe'
    evidence=base/'evidence';evidence.mkdir(exist_ok=True)
    libraries=root/'work/ency13-server/libraries'
    # Absolute @argfile still contains relative library paths, so link the library tree.
    if not (game/'libraries').exists():
        subprocess.run(['cmd','/c','mklink','/J',str(game/'libraries'),str(libraries)],check=True,capture_output=True)
    command=[str(java),'-Xms256M','-Xmx2G','@libraries/net/minecraftforge/forge/1.20.1-47.4.28/win_args.txt','nogui']
    peers=[p.info['name'] for p in psutil.process_iter(['name']) if (p.info['name'] or '').lower() in ['java.exe','javaw.exe']]
    environment={'logicalCpuCount':psutil.cpu_count(),'physicalMemoryBytes':psutil.virtual_memory().total,'otherJavaProcessCountBeforeLaunch':len(peers)}
    log=evidence/(a.arm+'-server.log');start=time.monotonic();ready=None;samples=[];commands=[];heap_text=''
    with log.open('w',encoding='utf-8') as output:
        process=subprocess.Popen(command,cwd=game,stdin=subprocess.PIPE,stdout=output,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
        def send(command):
            process.stdin.write((command+'\n').encode());process.stdin.flush();commands.append(command)
        try:
            proc=psutil.Process(process.pid)
            while process.poll() is None and time.monotonic()-start<300:
                elapsed=time.monotonic()-start
                samples.append({'seconds':round(elapsed,2),'rssBytes':proc.memory_info().rss})
                text=log.read_text('utf-8',errors='replace')
                if ready is None and 'Done (' in text:
                    ready=elapsed
                    send('gamerule doDaylightCycle false');send('gamerule doWeatherCycle false');send('time set noon');send('weather clear')
                    send('spark tps')
                if ready is not None and elapsed-ready>=a.steady_seconds:
                    send('spark tps');send('forge tps')
                    heap=subprocess.run([str(java.with_name('jcmd.exe')),str(process.pid),'GC.heap_info'],capture_output=True,text=True,timeout=20)
                    heap_text=heap.stdout+heap.stderr
                    (evidence/(a.arm+'-heap.txt')).write_text(heap_text)
                    time.sleep(2);send('stop');process.wait(45);break
                time.sleep(1)
        finally:
            if process.poll() is None:
                send('stop')
                try:process.wait(45)
                except subprocess.TimeoutExpired:process.terminate();process.wait(20)
    text=log.read_text('utf-8',errors='replace')
    steady=[s['rssBytes'] for s in samples if ready is not None and s['seconds']>=ready+30]
    heap_match=re.search(r'total (\d+)K, used (\d+)K',heap_text)
    lines=text.splitlines();metric_lines=[]
    for i,line in enumerate(lines):
        if any(token in line.lower() for token in ['tps from','tick duration','mean tick','tick time']):
            metric_lines.extend(lines[i:i+4])
    metric_lines=list(dict.fromkeys(re.sub(r'\x1b\[[0-9;]*m','',line) for line in metric_lines))
    report={'arm':a.arm,'environment':environment,'workload':'new flat seed 20261204, view/simulation distance 2, no players, 90 seconds idle after Done',
        'sparkInBothArms':True,'startupSeconds':round(ready,3) if ready is not None else None,
        'steadySecondsRequested':a.steady_seconds,'exitCode':process.returncode,
        'rssPeakBytes':max((s['rssBytes'] for s in samples),default=None),
        'rssSteadyMeanBytes':round(sum(steady)/len(steady)) if steady else None,
        'heapCommittedKiB':int(heap_match[1]) if heap_match else None,'heapUsedKiB':int(heap_match[2]) if heap_match else None,
        'consoleMetrics':metric_lines,
        'commands':commands,'fps':None,'fpsReason':'dedicated server; no rendered client',
        'limits':['one sequential trial per arm','warm OS/library caches','idle server only; no survival/player/machine workload','no claim of gameplay performance or final compatibility']}
    (evidence/(a.arm+'-result.json')).write_text(json.dumps(report,indent=2)+'\n')
    print(json.dumps(report),flush=True)

if __name__=='__main__':main()
