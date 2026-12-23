from pathlib import Path
from zipfile import ZipFile
from config import VERSION,FILE,REPO
import re, xml.etree.ElementTree as ET
base="io/github/sabopura/violatv/"
where=Path('build/extension')
with ZipFile(FILE) as z:
    assert not z.comment and z.testzip() is None
    assert z.read('classes.dex')==Path('build/patch.dex').read_bytes()
    assert z.read('extensions/extension.mpe')==Path('build/player.dex').read_bytes()
    for x in z.namelist():
        if x.endswith('.xml'):ET.fromstring(z.read(x))
    for file in ['RefreshButton','Profiles']:
        assert ('/'+file+';').encode() in z.read('extensions/extension.mpe')
    assert b'RefreshLayout' in z.read('classes.dex')
for path in (where/base/'playback/RefreshButton.smali',where/base/'ads/Profiles.smali',where/base/'ads/Continuity.smali'):
    for ref,sig in re.findall(r'invoke-static[^\n]*?, L(io/github/sabopura/violatv/[\w/]+);->(\S+)',path.read_text()):
        text=(where/(ref+'.smali')).read_text()
        assert any(line.startswith('.method ') and ' static ' in line and (' private ' not in line or path==where/(ref+'.smali')) and line.endswith(' '+sig) for line in text.splitlines()),sig
assert 'RefreshLayout;->insert' in (Path('build/classes')/base/'danmaku/DanmakuButtonPatchKt.smali').read_text()
assert 'Profiles;->order' in (where/base/'ads/StitchedAds.smali').read_text()
report=Path('report.txt').read_text()
for name in ['Block ads','Playback','ObsidianTV','Separate app','App name and icon','Danmaku chat']:
    assert 'Enabled: true' in report.split('Name: '+name+'\n')[1].split('Compatible packages:')[0]
print('PASS: assembled components, vector XML, extension calls, enabled patch groups')
helper=(where/base/'ads/Continuity.smali').read_text()
for name in ['StitchedAds','StreamAds']:
    caller=(where/base/('ads/'+name+'.smali')).read_text()
    for sig in re.findall('Continuity;->(\\S+)',caller):
        assert any(l.startswith('.method public static ') and l.endswith(' '+sig) for l in helper.splitlines()),sig
for ref,field in re.findall(r'(?:sget|iget)[^\n]*?, L(io/github/sabopura/violatv/[\w/\$]+);->(\S+)',helper):
    text=(where/(ref+'.smali')).read_text()
    assert any(l.startswith('.field ') and (' '+field) in l for l in text.splitlines()),field
print("PASS: replacement method and field bindings")
# Verify all extension field and method signatures used by the new code against the merged DEX.
from functools import lru_cache
@lru_cache(None)
def defs(owner):
    lines=(where/(owner+'.smali')).read_text().splitlines()
    if owner==base+"playback/RefreshButton":
        import subprocess
        output=subprocess.check_output(["java","-cp","build/tests:lib/asm.jar:lib/android.jar","ViewMethods"],text=True)
        lines.extend(output.splitlines())
    return lines
for path in list((where/base/'ads').glob('Quality*.smali'))+list((where/base/'ads').glob('Master*.smali'))+[
    where/base/'ads/Continuity.smali',where/base/'playback/RefreshButton.smali']:
    for ref,sig in re.findall(r'(?:invoke-|iget|iput|sget|sput)[^\n]*?, L(io/github/sabopura/violatv/[\w/$]+);->(\S+)',path.read_text()):
        kind='.method ' if '(' in sig else '.field '
        assert any(l.startswith(kind) and l.split(' = ')[0].endswith(' '+sig) for l in defs(ref)), (path,ref,sig)
calls=(where/base/'ads/StitchedAds.smali').read_text()
for method in ['choose','follow','end']:
    assert calls.count('Quality;->'+method+'(')==1
for sig in re.findall('Quality;->(\\S+)',calls):
    assert any(l.startswith('.method public static ') and l.endswith(' '+sig) for l in defs(base+'ads/Quality')),sig
assert '->setOnLongClickListener' in (where/base/'playback/RefreshButton.smali').read_text()
stable_report=Path('build/stable-report.txt').read_text()
assert '32.6.0_BETA' not in stable_report
for listing in (report,stable_report):
    assert listing.count('32.5.0')==listing.count('32.4.0')==12
assert report.count('32.6.0_BETA')==12
assert (Path('build/classes')/base/'CoreKt.smali').read_text().count('BetaTarget;->add(')==1
with ZipFile(FILE) as z:
    for n in ('classes.dex',base+'BetaTarget.class'):
        assert b'32.6.0_BETA' in z.read(n)
    for n in ('classes.dex',base+'ads/LiveOpeningPatch.class'):
        for owner in (b'Lay3;',b'Lzb0;',b'Lq5o;',b'Lnx3;',b'Lrb0;',b'Ln3o;'):
            assert owner in z.read(n)
print('PASS: beta opt-in across all 12 groups, stable targets retained, both hook maps in Android and desktop.')
with ZipFile(FILE) as z:
    assert ('Version: '+VERSION) in z.read('META-INF/MANIFEST.MF').decode()
    assert VERSION.encode() in z.read('extensions/extension.mpe')
print("PASS: "+VERSION+" version, quality coordinator, reload and exit hooks, diagnostic long press, merged class bindings.")
assert calls.count('QualityReserve;->take(')==1
assert calls.index('QualityReserve;->take(')<calls.index('->cleanSession(')
assert 'if-nez v3, :obs_result' in calls
for sig in re.findall('QualityReserve;->(\\S+)',calls):
    assert any(l.startswith('.method public static ') and l.endswith(' '+sig) for l in defs(base+'ads/QualityReserve')),sig
print("PASS: recovery hook precedes normal replacement, result routed to original playback pipeline.")
assert 'X-Device-Id' not in calls
button=(where/base/'playback/RefreshButton.smali').read_text()
assert button.index('QualityRefresh;->tap')<button.index('Profiles;->forget')<button.index('Reload;->reload')
assert 'QualityRefresh;->request' in button
assert 'backup attempts' not in helper and 'Recent backups also carried ads' in helper
print('PASS: experimental anonymous Android backup header change, guarded refresh and status bindings.')
features=(where/base/'core/Features.smali').read_text()
proxy=(where/base/'ads/PlaylistProxy.smali').read_text()
cover=(where/base/'ads/StreamAds.smali').read_text()
pool=(where/base/'ads/QualityPublic.smali').read_text()
for txt in (features,proxy,cover,calls):
    for owner,sig in re.findall(r'invoke-static [^\n]*?, L'+base+r'ads/(Quality(?:Public|Standby)?);->(\S+)',txt):
        assert any(l.startswith('.method public static ') and l.endswith(' '+sig) for l in defs(base+'ads/'+owner)),sig
assert calls.index('->cleanSession(')<calls.index('QualityPublic;->after(')<calls.index('Quality;->follow(')
assert calls.count('QualityStandby;->live(')==1
assert features.count('QualityPublic;->')==7 and 'public_ads_only' not in features
assert 'public_ads_only' in pool and 'Public backups' in pool
for name in ['atOpen()Z','address()Ljava/lang/String;']:
    body=proxy.split('.method public static '+name,1)[1].split('.end method',1)[0]
    assert body.index('QualityPublic;->picked()Z')<body.index('Settings;->choice(I)')
assert 'setInstanceFollowRedirects(Z)V' in '\n'.join(defs(base+'ads/QualityPublic$Https'))
assert cover.count('Quality;->attached()V')==cover.count('Quality;->detached()V')==1
print('PASS: public setting and destinations, forced direct open, separate custom route, ad-only fallback ordering and countdown view hooks.')
# 0.1.11. Check the installed track registration and the queued lookup and recheck calls.
registration=calls.split('.method public static opened(',1)[1].split('.end method',1)[0]
assert registration.count('QualityTracks;->create(')==1
sig=re.search(r'QualityTracks;->(\S+)',registration).group(1)
assert any(l.startswith('.method public static ') and l.endswith(' '+sig) for l in defs(base+'ads/QualityTracks'))
assert 'QualityTracks;->miss(' in helper and 'QualityTracks;->recentMiss(' in helper
assert 'QualityPublic$Batch;->start(' in pool and 'QualityPublic$Rotation;->revisit(' in pool
assert 'QualityPublic;->why(' in '\n'.join(defs(base+'ads/QualityPublic$Probe'))
assert 'setInstanceFollowRedirects(Z)V' in '\n'.join(defs(base+'ads/QualityPublic$Https'))
print('PASS: audio isolation factory, separate negative cache, background public lookup, media recheck and failure classification are in the assembled extension.')
# 0.1.11. Verify the sender and receiver independently. Neither backup
# selection, a timeout nor the audio-only track should call the receiver.
rendition='\n'.join(defs(base+'ads/StitchedAds$Rendition'))
assert rendition.count('QualityCue;->update(')==1
assert rendition.index('QualityCue;->update(')<rendition.index('Playlist;->serve(')
assert cover.count('QualityOverlay;->live(')==1
handler=next(body for body in cover.split('.end method') if 'QualityOverlay;->live(' in body)
assert handler.index('.line 308')<handler.index('QualityOverlay;->announced(')<handler.index('StreamAds;->end(')<handler.index('QualityOverlay;->live(')
assert 'QualityOverlay;->live(' not in calls+rendition+pool
assert cover.count('QualityOverlay;->reset(')==1 and cover.count('QualityOverlay;->loading(')==1
assert 'QualityOverlay;->filter(' in cover
for code in [cover,rendition,'\n'.join(defs(base+'playback/RefreshFocus'))]:
    for ref,sig in re.findall(r'invoke-static [^\n]*?, L(io/github/sabopura/violatv/(?:ads/Quality(?:Overlay|Cue)|playback/OnScreen));->(\S+)',code):
        assert any(l.startswith('.method ') and ' static ' in l and ' private ' not in l and l.endswith(' '+sig) for l in defs(ref)),sig
overlay='\n'.join(defs(base+'ads/QualityOverlay'))
assert '->setMuted(' not in overlay and 'RefreshFocus;->owner(' in overlay
print('PASS: live-only UI callback ordering, reset hooks, player and view bridge bindings, separate marker path, no forced audio change.')
edge='\n'.join(defs(base+'ads/QualityEdge'))
decoder=calls.split('.method public static played(',1)[1].split('.end method',1)[0]
assert decoder.index('->text(')<decoder.index('QualityEdge;->played(')<decoder.index('->bytes(')
assert decoder.count('QualityEdge;->played(')==1 and not '->served(' in decoder
assert edge.count('StitchedAds;->served(')==1 and 'StitchedAds;->played(' not in edge
assert '->setMuted(' not in edge and '->cover(' not in edge
assert 'QualityEdge;->backup(' in '\n'.join(defs(base+'ads/Quality'))
assert 'QualityPublic;->begin(' in pool and 'QualityPublic;->save(' in pool
assert 'QualityCue;->latestLive(' in '\n'.join(defs(base+'ads/QualityStandby'))
for ref,sig in re.findall(r'invoke-static [^\n]*?, L(io/github/sabopura/violatv/ads/QualityEdge);->(\S+)',decoder):
    assert any(l.startswith('.method public static ') and l.endswith(' '+sig) for l in defs(ref)),sig
print("PASS: early cue filter wraps a single call to the original selector, retains byte codec and bypass path, has no direct UI action. Standby and position hooks present.")
# 0.1.11. Check integrations where compiler-only stubs meet runtime classes.
support='\n'.join(defs(base+'ads/Support'))
screen='\n'.join(defs(base+'playback/OnScreen'))
focus='\n'.join(defs(base+'playback/RefreshFocus'))
route='\n'.join(defs(base+'ads/QualityRoute'))
consumer=calls.split('.method public static consume(',1)[1].split('.end method',1)[0]
assert consumer.count('QualityRoute;->request(')==1
assert consumer.index('QualityRoute;->request(')<consumer.index('".m3u8"')<consumer.index('->played(')
assert registration.count('QualityRoute;->master(')==1
assert support.count('QualityRoute;->find(')==1 and edge.count('QualityRoute;->received(')==1
assert screen.count('RefreshFocus;->check(')==2
assert cover.count('QualityRoute;->loading(')==cover.count('QualityRoute;->covered(')==1
assert '->inspect(' in focus and '->streamOf(' in focus and '->streamChannel(' in focus
assert '->pathOf(' in route and '->RENDITIONS:' in route
assert '->setMuted(' not in route and '->openConnection(' not in route and '->fetchText(' not in route
for code in [screen,focus,cover,consumer,registration,support,edge]:
    for ref,sig in re.findall(r'invoke-static [^\n]*?, L(io/github/sabopura/violatv/(?:ads/QualityRoute|playback/(?:RefreshFocus|ChannelMemory|StreamRhythm|OnScreen|PlayerEvents)));->(\S+)',code):
        assert any(l.startswith('.method ') and ' static ' in l and ' private ' not in l and l.endswith(' '+sig) for l in defs(ref)),(ref,sig)
print("PASS: assembled registration, native attach and tick, media lookup, playback, cue and load hooks. No fetch or mute calls in the new mapper.")
# Check the desktop JVM and Android DEX integrations, and added setting array sizes.
android=(Path('build/classes')/base/'ads/AdsKt.smali').read_text()
assert android.count('LiveOpeningPatch;->apply(')==1
with ZipFile(FILE) as z:
    assert b'LiveOpeningPatch' in z.read(base+'ads/AdsKt.class')
    assert b'QualityOpening' in z.read(base+'ads/LiveOpeningPatch.class')
    assert b'LiveOpeningPatch' in z.read('classes.dex')
    assert b'LiveOpeningPatch' not in z.read('extensions/extension.mpe')
assert features.count('QualityOpening;->')==5
assert 'CHECK_COUNT:I = 0x20' in features
assert 'CHOICE_ADS_PLAYLIST_PROXY_SERVER:I = 0x1e' in features
for file in ['core/Settings','core/Backup','core/Presets','core/Report','ui/SettingsActivity']:
    for block in '\n'.join(defs(base+file)).split('.end method'):
        if '->CHECK_' in block:assert ', 0x1e\n' not in block
print('PASS: Android and desktop bundle include live opening patch, independent settings, old proxy IDs and import/export checks.')
gate='\n'.join(defs(base+'ads/QualityGate'))
win='\n'.join(defs(base+'ads/QualityWindow'))
assert calls.count('QualityGate;->guard(')==1 and route.count('QualityGate;->route(')==1
assert '->setMuted(' not in gate and '->load(' not in gate
for name in ['begin','end','notice','remove']:
    assert cover.count('QualityWindow;->'+name+'(')==1
assert '->setSurface(' in win and '->release()V' in win and '->allowPicture(' in win
assert '->getWindowToken(' in win
assert '->guard(' in decoder
assert 'QualityRetry;->plan(' in '\n'.join(defs(base+'ads/Quality'))
print('PASS: secondary request filter, overlay lifecycle, first frame check and bounded retry scheduler merged in generated player DEX.')
from about_check import check_about
check_about((where/base/'ui/SettingsActivity.smali').read_text(),features)
from about_check import check_logging
check_logging(*[(where/base/(k+'.smali')).read_text() for k in ['ui/SettingsActivity','core/Trace','core/LogWindow','ui/LogPicker','ui/LogPicker$Counter','ui/LogExport']])
# Verify the replacement's links in both directions, including references
# from existing app hooks compiled against the previous Trace class.
@lru_cache(None)
def signatures(owner):
    text=(where/(owner+'.smali')).read_text()
    if owner==base+'ui/SettingsActivity':
        import subprocess
        assert '.super Landroid/app/Activity;' in text
        text+='\n'+subprocess.check_output(['java','-cp','build/tests:lib/asm.jar:lib/android.jar','ViewMethods','android.app.Activity'],text=True)
    return {x.split(' = ')[0].split()[-1] for x in text.splitlines() if x.startswith(('.field ','.method '))}
linked=set()
for f in (where/base).rglob('*.smali'):
    for owner,sig in re.findall(r'(?:invoke-|iget|iput|sput|sget)[^\n]*?, L(io/github/sabopura/violatv/[\w/$]+);->(\S+)',f.read_text()):
        if not (owner.startswith(base+'core/Trace') or owner.startswith(base+'ui/Log') or f.stem.startswith(('Trace','LogPicker','LogExport','LogWindow'))):continue
        assert sig in signatures(owner),(f.name,owner,sig)
        linked.add((owner,sig))
assert len(linked)>40
print('PASS: %d logging fields and method references verified against the merged extension.'%len(linked))
with ZipFile(FILE) as z:
    player=z.read('extensions/extension.mpe')
    assert z.namelist()[0]=='META-INF/MANIFEST.MF'
    assert b'github.com/sabopura/violatv-morphe-patches' not in player
    assert ('https://github.com/'+REPO+'/issues/new').encode() in player
    assert ('https://morphe.software/add-source?github='+REPO).encode() in player
    assert ('https://github.com/'+REPO+'/tree/v'+VERSION).encode() in player
    assert b'Playback summary' in player and b'Share ObsidianTV' in player
    assert z.read('META-INF/LICENSE')==Path('LICENSE').read_bytes()
    assert z.read('META-INF/NOTICE')==Path('NOTICE').read_bytes()
print('PASS: correct release, source, add link, clean issue destination, license and notices in the patch.')
