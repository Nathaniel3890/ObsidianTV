"""Check one of the two validated ARM64 hosts against a local unsigned test application.
Usage from source root: python3 custom/phone_check.py original.apkm test.apk test.json
No application or host code is included with the source."""
from pathlib import Path as P
from zipfile import ZipFile
from tempfile import TemporaryDirectory
from io import BytesIO
import subprocess, json, sys, re
base='io/github/sabopura/violatv/'
def decode(z,number,folder,types):
    path=folder.with_suffix('.dex')
    path.write_bytes(z.read('classes'+(str(number) if number>1 else '')+'.dex'))
    subprocess.run(['java','-cp','lib/*','org.jf.baksmali.Main','d','-a','35','--classes',
             ','.join('L'+k+';' for k in types),str(path),'-o',str(folder)],check=True)
    return {k:(folder/(k+'.smali')).read_text() for k in types}
def clean(body):
    return [s.strip() for s in body.splitlines() if s.strip() and not s.strip().startswith('.line ')]
original,patch,meta=sys.argv[1:]
record=json.loads(P(meta).read_text())
assert record['success'] and not record['failedPatches']
assert record['packageName']=='tv.twitch.android.app' and len(set(record['appliedPatches']))==12
version=record['packageVersion']
code,direct,live,preload,enum,portal,query={
    '32.5.0':('3205006','nx3','n3o','rb0','e180','sp30','q310'),
    '32.6.0_BETA':('13206001','ay3','q5o','zb0','r680','cl30','m010')
}[version]
assert all(item['success'] for item in record['stepResults'])
assert 'Block ads' in record['appliedPatches'] and 'ObsidianTV' in record['appliedPatches']
print('PASS: Twitch %s ARM64 test package rebuilt with %d groups, zero failed.'%(version,len(record['appliedPatches'])))
with TemporaryDirectory() as tmp,ZipFile(original) as apkm,ZipFile(patch) as patched:
    info=json.loads(apkm.read('info.json'))
    assert info['pname']==record['packageName'] and str(info['versioncode'])==code and info['release_version']==version
    dex=patched.read('classes7.dex')
    ledger=json.loads(dex[dex.index(b'{"twitch":"'):].split(b'\x00',1)[0])
    assert ledger['twitch']==version and not ledger['skipped'] and len(ledger['applied'])==126
    assert all(ledger['applied'][k] for k in ('ads.stitched','ads.cover','ads.client_video'))
    print('PASS: build %s, 126 features applied, no skipped features.'%code)
    root=P(tmp)
    assert patched.testzip() is None
    assert any(n.startswith('lib/arm64-v8a/') for n in patched.namelist())
    with ZipFile(BytesIO(apkm.read('base.apk'))) as original:
        ivs='com/amazonaws/ivs/player/'
        apis=decode(original,1,root/'interfaces',[ivs+k for k in ['Player','Player$State','MediaPlayer','MediaPlayer$Builder']])
        source=decode(original,2,root/'base2',[preload,live,enum,portal])
        source.update(decode(original,6,root/'base6',[direct,query]))
    assert '"mobile_feed"' in source[enum] and '"mobile_player"' in source[enum]
    assert 'streamPlaybackAccessToken(' in source[portal] and 'streamPlaybackAccessToken(' in source[query]
    calls=decode(patched,7,root/'target',[direct,live,preload,'com/amazonaws/ivs/net/ByteBufferConsumer',base+'ads/StreamAds',base+'ads/StitchedAds'])
    ext=decode(patched,8,root/'ext',[base+n for n in ['ads/QualityOpening','ads/QualityWindow','ads/QualityGate','ads/QualityRetry','playback/RefreshButton','core/Features','ui/SettingsActivity','core/LogWindow','core/Trace','ui/LogPicker','ui/LogPicker$Counter','ui/LogExport','ui/LogSummary','ui/LogShare','ui/LogShare$1','ui/LogShare$1$1']])
    from about_check import check_about,check_logging
    check_about(ext[base+'ui/SettingsActivity'],ext[base+'core/Features'])
    check_logging(*[ext[base+k] for k in ['ui/SettingsActivity','core/Trace','core/LogWindow','ui/LogPicker','ui/LogPicker$Counter','ui/LogExport']])
    share=ext[base+'ui/LogShare']
    assert 'Share ObsidianTV' in share and 'OPEN_DOCUMENT' in share and 'add-source?github=Nathaniel3890/ObsidianTV' in share
    assert '->setClipData(' in share and '->addFlags(' in share and 'android.intent.extra.STREAM' in share
    assert 'Playback summary' in ext[base+'ui/LogSummary']
    assert 'standby checks with ads' in ext[base+'ui/LogSummary']
    assert P('VERSION').read_text().strip() in ext[base+'core/Features']
    print('PASS: release identity, single-file share, Morphe link and playback summary found in the patched host.')
    for name,player,channel,route in [(direct,'v1','v5','direct'),(preload,'v0','p1','preload'),(live,'p2','p1','live')]:
        before=clean(source[name]);after=clean(calls[name])
        assert len(before)==len(after)
        diff=[(a,b) for a,b in zip(before,after) if a!=b]
        desc=route+'(Ljava/lang/String;Ljava/lang/Object;)Ljava/lang/String;'
        assert diff==[('invoke-virtual {'+player+'}, L'+enum+';->toString()Ljava/lang/String;',
                       'invoke-static {'+channel+', '+player+'}, L'+base+'ads/QualityOpening;->'+desc)],diff
        assert ('.method public static '+desc) in ext[base+'ads/QualityOpening']
    print('PASS: each of the three native request builders has one changed instruction. Parameter registers match. Companion VOD method preserved.')
    win=ext[base+'ads/QualityWindow']
    found=set()
    for ref,sig in re.findall(r'(?:invoke-|sget)[^\n]*?, L(com/amazonaws/ivs/player/[\w$]+);->(\S+)',win):
        assert any(l.startswith(('.field public ','.method public ')) and l.endswith(' '+sig) for l in apis[ref].splitlines()),(ref,sig)
        found.add((ref,sig))
    assert len(found)>=11
    print('PASS: %d direct IVS references checked against the supplied Twitch player classes.'%len(found))
    assert 'StitchedAds;->consume(' in calls['com/amazonaws/ivs/net/ByteBufferConsumer']
    assert 'QualityGate;->guard(' in calls[base+'ads/StitchedAds']
    assert calls[base+'ads/StreamAds'].count('QualityWindow;->')==4
    assert 'QualityRefresh;->tap(' in ext[base+'playback/RefreshButton']
    assert ext[base+'core/Features'].count('QualityOpening;->')==5
    print('PASS: backup filter, attach / detach hooks, refresh button and both new settings found in the rebuilt package.')
print('An unsigned test rebuild does not test Android installation or live streaming.')
