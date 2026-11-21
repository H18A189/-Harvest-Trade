"""Check the staged tree and all reachable source-history blobs before publication."""
from pathlib import Path
import re,subprocess,json,sys
root=Path(__file__).resolve().parents[1]
def git(*args):return subprocess.check_output(['git','-C',str(root),*args])
patterns={
 'personal_absolute_path':re.compile(rb'(?i)(?:[a-z]:[\\/](?:users|home)[\\/]|/(?:Users|home)/)'),
 'github_token':re.compile(rb'(?:gh[pousr]_[A-Za-z0-9_]{20,}|github_pat_[A-Za-z0-9_]{20,})'),
 'private_key':re.compile(rb'-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----'),
}
issues=[];checked=0
entries=git('ls-files','-s','-z').split(b'\0')
blobs={}
for entry in filter(None,entries):
 info,path=entry.split(b'\t',1);name=path.decode('utf8');oid=info.split()[1].decode()
 if (name.endswith('.jar') and name!='gradle/wrapper/gradle-wrapper.jar') or name.startswith(('run/','reference_mods/','build/','logs/')) or name.endswith(('.log','.zip','.dat','.pem','.key')):issues.append({'path':name,'problem':'excluded artifact staged'})
 if not name.endswith(('.png','.jar')):blobs[oid]=name
for line in git('rev-list','--objects','--all').decode('utf8').splitlines():
 oid,sep,name=line.partition(' ')
 if sep and Path(name).suffix.lower() in {'.java','.json','.md','.ps1','.py','.gradle','.properties','.toml','.txt'}:blobs.setdefault(oid,'history:'+name)
proc=subprocess.Popen(['git','-C',str(root),'cat-file','--batch'],stdin=subprocess.PIPE,stdout=subprocess.PIPE)
for oid,name in blobs.items():
 proc.stdin.write((oid+'\n').encode());proc.stdin.flush();header=proc.stdout.readline().split()
 if len(header)!=3:continue
 size=int(header[2]);data=proc.stdout.read(size);proc.stdout.read(1)
 if header[1]!=b'blob':continue
 checked+=1
 for label,pattern in patterns.items():
  if pattern.search(data):issues.append({'path':name,'problem':label})
proc.stdin.close();proc.wait()
print(json.dumps({'checkedTextBlobs':checked,'issues':issues},ensure_ascii=False,indent=2))
sys.exit(bool(issues))
