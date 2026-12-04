"""Disposable localhost client/dedicated compatibility smoke; no inventory helper."""
import argparse,json,subprocess,sys,time
from pathlib import Path
import psutil

def main():
    p=argparse.ArgumentParser();p.add_argument('--root',type=Path,required=True)
    p.add_argument('--arm',choices=['baseline','optimized'],required=True);a=p.parse_args()
    root=a.root.resolve();base=root/'work/modpack-pilot-20261204';game=base/a.arm/'server'
    evidence=base/'evidence';stop=base/a.arm/'stop-client-smoke.txt';stop.unlink(missing_ok=True)
    java=root/'work/jdk/jdk-17.0.21.1+2/bin/java.exe'
    server_log=evidence/(a.arm+'-smoke-server.log');client_log=evidence/(a.arm+'-smoke-launcher.log')
    started=time.monotonic();client=None;ready=False
    with server_log.open('w',encoding='utf-8') as sl,client_log.open('w',encoding='utf-8') as cl:
        server=subprocess.Popen([str(java),'-Xms256M','-Xmx2G','@libraries/net/minecraftforge/forge/1.20.1-47.4.28/win_args.txt','nogui'],cwd=game,stdin=subprocess.PIPE,stdout=sl,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
        try:
            while time.monotonic()-started<240 and server.poll() is None:
                text=server_log.read_text('utf-8',errors='replace')
                if 'Done (' in text and client is None:
                    client=subprocess.Popen([sys.executable,str(base/a.arm/'launch_client.py'),str(root),a.arm],stdout=cl,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
                    print('CLIENT_LAUNCH '+a.arm,flush=True)
                if 'logged in with entity id' in text and not ready:
                    ready=True;print('PLAYER_IN_WORLD '+a.arm,flush=True)
                if stop.exists() or (client is not None and client.poll() is not None):break
                time.sleep(1)
        finally:
            # Graceful GUI close is preferable; timeout cleanup is confined to this process tree.
            if client is not None and client.poll() is None:
                descendants=psutil.Process(client.pid).children(recursive=True)
                for child in descendants:
                    try:child.terminate()
                    except psutil.NoSuchProcess:pass
                client.terminate();client.wait(20)
            if server.poll() is None:
                server.stdin.write(b'stop\n');server.stdin.flush()
                try:server.wait(45)
                except subprocess.TimeoutExpired:server.terminate();server.wait(20)
    client_text=(base/a.arm/'client/launch-console.log').read_text('utf-8',errors='replace') if (base/a.arm/'client/launch-console.log').exists() else ''
    report={'arm':a.arm,'playerJoinedDedicated':ready,'serverExitCode':server.returncode,
        'guiObserved':False,'fps':None,'fpsReason':'set only from an observed GUI; smoke is not a controlled FPS benchmark',
        'clientRendererLines':[line for line in client_text.splitlines() if any(token in line for token in ['OpenGL Vendor','OpenGL Renderer','OpenGL Version','Backend library','Embeddium'])][:25],
        'limits':['one local offline QA identity','same disposable world from dedicated idle trial','no survival loop, trade, multiplayer or recipe regression','GUI/exit observations recorded separately']}
    (evidence/(a.arm+'-client-smoke.json')).write_text(json.dumps(report,indent=2)+'\n')
    print(json.dumps(report),flush=True)

if __name__=='__main__':main()
