"""Derive Manager's release information and directory listing from the verified artifact."""
from pathlib import Path as P
import sys,json,re,hashlib,datetime,subprocess,zipfile
sys.path.insert(0,str(P(__file__).resolve().parent.parent/'custom'))
from config import FILE,PROJECT,VERSION,ADD
def data(path,value):
    P(path).write_text(json.dumps(value,ensure_ascii=False,indent=2)+'\n',encoding='utf8')
asset=P('dist')/FILE
pub=subprocess.check_output(['bash','publish/bundle','verify',str(asset),'morphe-signing.pub'],text=True).strip()
with zipfile.ZipFile(asset) as z:
    assert z.testzip() is None
    manifest=z.read('META-INF/MANIFEST.MF').decode().splitlines()
    assert f'Version: {VERSION}' in manifest and 'Name: ObsidianTV' in manifest
    assert ADD.encode() in z.read('extensions/extension.mpe')
    assert z.read('META-INF/LICENSE')==P("LICENSE").read_bytes()
    assert z.read('META-INF/NOTICE')==P("NOTICE").read_bytes()
p=P('obs/patches-list.json').read_text()
patches=json.loads(p.replace('ViolaTV','ObsidianTV').replace('tv.twitch.android.app.violatv','tv.twitch.android.app.obsidiantv'))['patches']
report=P('report.txt').read_text()
names=re.findall(r'^Name: (.+)$',report,re.M)
assert len(names)==len(patches)==12 and set(names)==set(p['name'] for p in patches)
for p in patches:
    part=report.split('Name: '+p['name']+'\n')[1].split('Index:')[0]
    p['default']='Enabled: true' in part
    p['description']=part.split('Description: ')[1].split('\n')[0]
    for option in p['options']:
        value=str(option['default']).lower() if isinstance(option['default'],bool) else option['default']
        assert 'Default: '+value+'\n' in part
    for c in p['compatiblePackages']:
        c['targets'].insert(0, dict(c['targets'][0],version="32.6.0_BETA",isExperimental=True,
            description="Tested on ARM64 build 13206001. Select 32.5.0 for stable Twitch."))
    assert all(t['version'] in part for c in p['compatiblePackages'] for t in c['targets'])
data('patches-list.json',{'version':VERSION,'patches':patches})
notes=P('CHANGELOG.md').read_text().split('## ')[1].split('\n',1)[1].strip()
timestamp=datetime.datetime.now(datetime.timezone.utc).isoformat(timespec='seconds').replace('+00:00','Z')
meta=P('patches-bundle.json')
if meta.exists():
    old=json.loads(meta.read_text())
    if old['version']==VERSION:timestamp=old['created_at']
data(meta,{'created_at':timestamp,'description':notes,'download_url':f'{PROJECT}/releases/download/v{VERSION}/{FILE}','version':VERSION,'public_key':pub})
P('SHA256SUMS').write_text(hashlib.sha256(asset.read_bytes()).hexdigest()+'  '+FILE+'\n')
P('dist/notes.md').write_text(notes+'\n\n[Add to Morphe]('+ADD+') · [Instructions and source]('+PROJECT+'/tree/v'+VERSION+')\n\nDownload the .mpp for local import. The source archive is for inspection or rebuilding.\n')
print('PASS: published metadata targets the signed ObsidianTV asset. All 12 patches and option defaults match Morphe.')
