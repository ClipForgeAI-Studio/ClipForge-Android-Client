"""Executed inside the edition's repository; the old signing secrets stay there."""
import argparse, hashlib, json, os, re, subprocess, tempfile
from pathlib import Path

def run(*args,capture=False):
    return subprocess.run(list(map(str,args)),check=True,text=True,stdout=subprocess.PIPE if capture else None).stdout
def ver(v):
    if not re.fullmatch(r'v?\d+\.\d+(?:\.\d+)?',v):raise ValueError('Non-semantic published version: '+v)
    t=tuple(map(int,v.lstrip('v').split('.')));return t+(0,)*(3-len(t))
def apk_info(path,package,client):
    bin=Path(os.environ['ANDROID_HOME'])/'build-tools/35.0.0'
    cert=run(bin/'apksigner','verify','--verbose','--print-certs',path,capture=True)
    hashes=re.findall(r'certificate SHA-256 digest: ([0-9a-fA-F]+)',cert)
    if not hashes:raise ValueError('No signing certificate')
    badging=run(bin/'aapt','dump','badging',path,capture=True)
    m=re.search(r"^package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'",badging,re.M)
    if not m or m[1]!=package:raise ValueError('Unexpected APK package')
    if client and 'application-debuggable' in badging:raise ValueError('CLIENT is debuggable')
    return sorted(h.lower() for h in hashes),int(m[2]),m[3]
def main():
    p=argparse.ArgumentParser();p.add_argument('--package',required=True);p.add_argument('--edition',choices=['OWNER','CLIENT'],required=True);p.add_argument('--version',required=True);p.add_argument('--code',required=True,type=int);p.add_argument('--commit',required=True);a=p.parse_args()
    repo=os.environ['GITHUB_REPOSITORY'];tag='v'+a.version
    v=ver(a.version);client=a.edition=='CLIENT'
    expected_repo='aleksejmitelev1488-ops/ClipForge-Android'+('-Client' if client else '')
    if repo.lower()!=expected_repo.lower() or a.commit!=os.environ['GITHUB_SHA']:raise ValueError('Wrong repo or commit')
    current=Path('ClipForge.apk');signers,code,name=apk_info(current,a.package,client)
    if code!=a.code or name!=a.version:raise ValueError('Incorrect APK version')
    releases=json.loads(run('gh','release','list','--repo',repo,'--limit','100','--json','tagName,isDraft,isPrerelease,isLatest',capture=True))
    live=[r for r in releases if not r['isDraft'] and not r['isPrerelease']]
    existing=next((r for r in releases if r['tagName']==tag),None)
    if live:
        latest=next((r for r in live if r.get('isLatest')),live[0])
        if ver(latest['tagName'])>v:raise ValueError('Downgrade refused')
        with tempfile.TemporaryDirectory() as tmp:
            run('gh','release','download',latest['tagName'],'--repo',repo,'--pattern','ClipForge.apk','--dir',tmp)
            previous=Path(tmp)/'ClipForge.apk'
            old_signers,old_code,old_name=apk_info(previous,a.package,False)
            if signers!=old_signers:raise ValueError('Signing certificate differs from the published APK. Use the original JKS, do not uninstall.')
            if latest['tagName']==tag:
                if old_code!=code or old_name!=name:raise ValueError('Published release version conflict')
                meta=json.loads(run('gh','release','view',tag,'--repo',repo,'--json','body,assets',capture=True))
                if 'Source: '+a.commit not in (meta.get('body') or ''):
                    raise ValueError('Published tag already exists, but cannot prove identical source')
                if not {'ClipForge.apk','ClipForge.apk.sha256'} <= {f['name'] for f in meta['assets']}:raise ValueError('Published tag missing required assets')
                print('Already published with the same version, signing key and source');return
            if code<=old_code:raise ValueError('versionCode must increase')
    elif a.edition=='OWNER':
        raise ValueError('Cannot verify previous OWNER APK; do not risk breaking installed updates.')
    side=Path('ClipForge.apk.sha256');side.write_text(hashlib.sha256(current.read_bytes()).hexdigest()+'  ClipForge.apk\n','ascii')
    if existing:
        if not existing['isDraft']:raise ValueError('Tag already published')
        # No replacing uploaded draft assets. An interrupted draft must be reviewed.
        raise ValueError('Draft already exists. Review/delete only that unpublished draft, then rerun.')
    run('gh','release','create',tag,current,side,'--repo',repo,'--target',a.commit,'--title','ClipForge '+a.edition+' '+a.version,'--notes','Source: '+a.commit,'--latest')
if __name__=='__main__':main()
