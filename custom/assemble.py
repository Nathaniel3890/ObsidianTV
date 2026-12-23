from pathlib import Path as P
import shutil,re
from config import VERSION,PROJECT,REPO
root=P("build")
pkg='io/github/sabopura/violatv/'
ext=root/'extension'/pkg
patch=root/'classes'/pkg
# Register the opt-in beta alongside the existing stable targets in Android's DEX.
shutil.copy(root/'new'/pkg/'BetaTarget.smali',patch)
core=patch/'CoreKt.smali'
text=core.read_text()
cast='    check-cast v8, Ljava/util/List;'
assert text.count(cast)==1
core.write_text(text.replace(cast,cast+'\n\n    invoke-static {v8}, L'+pkg+'BetaTarget;->add(Ljava/util/List;)V'))
for cat,name in [('ads','Profiles'),('playback','RefreshButton'),('danmaku','RefreshLayout')]:
    dest=patch if cat=='danmaku' else ext
    shutil.copy(root/'new'/pkg/cat/(name+'.smali'),dest/cat)
for top in [ext,patch]:
    for f in top.rglob('*.smali'):
        t=f.read_text()
        def renamed(m):
            s=m[0]
            if 'https://' in s or 'Lio/github/' in s or 'ViolaTVKt' in s:return s
            return s.replace('ViolaTV','ObsidianTV').replace('tv.twitch.android.app.violatv','tv.twitch.android.app.obsidiantv')
        updated=re.sub(r'^    const-string(?:/jumbo)? .*$',renamed,t,flags=re.M)
        if updated!=t:f.write_text(updated)
for name in ['SeparateAppKt','AppNameKt']:
    f=patch/'install'/(name+'.smali')
    s=f.read_text()
    needle='->getDefaultOn()Z\n\n    move-result v2'
    assert s.count(needle)==1
    f.write_text(s.replace(needle,needle+'\n\n    const/4 v2, 0x1'))
f=patch/'danmaku/DanmakuButtonPatchKt.smali'
s=f.read_text()
at='    invoke-static {v4}, L'+pkg+'danmaku/DanmakuButtonPatchKt;->placeDanmakuButton('
assert s.count(at)==1
f.write_text(s.replace(at,'    invoke-static {v4}, L'+pkg+'danmaku/RefreshLayout;->insert(Lorg/w3c/dom/Document;)V\n\n'+at))
f=ext/'ads/StitchedAds.smali'
s=f.read_text()
a=s.index('    .line 74\n    const-string v8, "picture-by-picture"')
b=s.index('    move-result-object v0',a)
s=s[:a]+'    invoke-static {}, L'+pkg+'ads/Profiles;->order()[Ljava/lang/String;\n\n'+s[b:]
for orig,new in [('platformFor','platform'),('playerTypeOf','player')]:
    a=s.index('\n',s.index('.method public static '+orig+'(Ljava/lang/String;)Ljava/lang/String;'))
    b=s.index('.end method',a)
    s=s[:a]+f"""
    .registers 2
    invoke-static {{p0}}, L{pkg}ads/Profiles;->{new}(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v0
    return-object v0
"""+s[b:]
f.write_text(s)
s=(ext/'core/Features.smali').read_text()
for k,i in [('RELOAD',92),('CHANNEL_MEMORY',112),('STREAM_RHYTHM',123)]:
    assert 'PLAYBACK_'+k+':I = '+hex(i)+'\n' in s
# Local fork has no release feed. Never offer upstream releases as ObsidianTV updates.
for item in ['core/Features','core/Report','ui/SettingsActivity','core/Update']:
    f=ext/(item+'.smali')
    s=f.read_text().replace('1.5.3',VERSION)
    if item=='core/Update':
        a=s.index('\n',s.index('.method public static check(Landroid/content/Context;)V'))
        b=s.index('.end method',a)
        s=s[:a]+'\n    .registers 1\n    return-void\n'+s[b:]
    f.write_text(s)
shutil.copy(root/'new'/pkg/'ads/Continuity.smali',ext/'ads')
f=ext/'ads/StitchedAds.smali'
s=f.read_text()
owner='L'+pkg+'ads/Continuity;'
for old,new,count in [('openDirect','open',6),('orderedTypes','candidates',3)]:
    start=s.index('.method public static '+old+'(')
    a=s.index('\n',start)
    sig=s[s.index('(',start):a]
    b=s.index('.end method',a)
    s=s[:a]+f"""
    .registers {count+1}
    invoke-static/range {{p0 .. p{count-1}}}, {owner}->{new}{sig}
    move-result-object v0
    return-object v0
"""+s[b:]
assert s.count('const-wide/16 v10, 0x15e')==1
s=s.replace('const-wide/16 v10, 0x15e','const-wide/16 v10, 0x50')
at='.method public static avoided(Ljava/lang/String;J)V\n    .registers 6'
assert at in s
s=s.replace(at,at+'\n    invoke-static {}, '+owner+'->served()V')
f.write_text(s)
f=ext/'ads/StreamAds.smali'
s=f.read_text()
s,n=re.subn(r'    const-string v2, "(?:The stream returns automatically when the ad ends\.|Turn on .*?to reduce blackouts and keep watching\.)"', '    invoke-static {}, '+owner+'->status()Ljava/lang/String;\n    move-result-object v2',s)
assert n==2,n
f.write_text(s)
# At the failed reload, v0=stream, v1=rendition, v2=backup, v5=selected and v10/v11=deadline.
# Place arguments in a contiguous range of now-unused registers for the six-word call.
f=ext/'ads/StitchedAds.smali'
s=f.read_text()
needle='    :cond_af\n    if-eqz v3, :cond_d0\n\n    .line 522'
assert s.count(needle)==1
desc='L'+pkg+'ads/StitchedAds$'
hook='''    :cond_af
    if-eqz v3, :cond_d0

    move-object v7, v1
    move-object v8, v2
    move-object v9, v5
    move-object v6, v0
    invoke-static/range {v6 .. v11}, '''+owner+'->lost('+desc+'Stream;'+desc+'Rendition;'+desc+'Backup;L'+pkg+'ads/Master$Variant;J)'+desc+'''Ready;
    move-result-object v6
    if-eqz v6, :obs_continue
    return-object v6
    :obs_continue
    const/4 v6, 0x0

    .line 522'''
s=s.replace(needle,hook)
f.write_text(s)
assert 'ADS_STITCHED:I = 0x36' in (ext/'core/Features.smali').read_text()
# Replace the master parser and direct coordinator. The original player still owns the timeline.
for pattern in ['Master*.smali','Quality*.smali']:
    for src in (root/'new'/pkg/'ads').glob(pattern):
        shutil.copy(src,ext/'ads')
q='L'+pkg+'ads/Quality;'
f=ext/'ads/StitchedAds$Stream.smali'
s=f.read_text()
assert '# instance fields' in s
f.write_text(s.replace('# instance fields','# instance fields\n.field quality:L'+pkg+'ads/Quality$Search;'))
f=ext/'ads/StitchedAds.smali'
s=f.read_text()
start=s.index('.method private static tryDirectTypes(')
a=s.index('\n',start)
sig=s[s.index('(',start):a]
b=s.index('.end method',a)
s=s[:a]+f"""
    .registers 7
    invoke-static/range {{p0 .. p5}}, {q}->choose{sig}
    move-result-object v0
    return-object v0
"""+s[b:]
r=desc+'Rendition;'
ready=desc+'Ready;'
needle=f'->cleanSession({r}){ready}\n\n    move-result-object v3'
assert s.count(needle)==1
s=s.replace(needle,needle+f'\n    invoke-static {{p0, v3}}, {q}->follow({r}{ready}){ready}\n    move-result-object v3')
needle='    :cond_14c\n    if-nez v0, :cond_18e'
assert s.count(needle)==1
s=s.replace(needle,f'    :cond_14c\n    invoke-static {{p0}}, {q}->end({r})V\n    if-nez v0, :cond_18e')
f.write_text(s)
# Extra state follows the channel's actual stream object, never a global active player.
f=ext/'ads/StitchedAds$Stream.smali'
s=f.read_text()
f.write_text(s.replace('# instance fields','# instance fields\n.field reserve:L'+pkg+'ads/QualityReserve;\n.field breakTrace:I'))
f=ext/'ads/StitchedAds.smali'
s=f.read_text()
n=f'    invoke-static {{p0}}, L{pkg}ads/StitchedAds;->cleanSession({r}){ready}\n\n    move-result-object v3'
assert s.count(n)==1
s=s.replace(n, f'''    invoke-static {{p0}}, L{pkg}ads/QualityReserve;->take({r}){ready}
    move-result-object v3
    if-nez v3, :obs_result
'''+n+'\n    :obs_result')
f.write_text(s)
# As in XtraPlus's anonymous Android backup path, leave out the process-wide
# device identifier on secondary requests. Never change the main player.
f=ext/'ads/StitchedAds.smali'
s=f.read_text()
start=s.index('    if-eqz p5, :cond_97\n\n    .line 945')
stop=s.index('    .line 946\n    :cond_97',start)
assert s[start:stop].count('X-Device-Id')==1 and 'DEVICE_ID' in s[start:stop]
f.write_text(s[:start]+s[stop:])
# 0.1.11. Append an explicit non-default server choice. Preserve all earlier IDs and selections.
pub='L'+pkg+'ads/QualityPublic;'
standby='L'+pkg+'ads/QualityStandby;'
playlist='L'+pkg+'ads/Playlist;'
f=ext/'core/Features.smali'
s=f.read_text()
assert 'CHOICE_ADS_PLAYLIST_PROXY_SERVER:I = 0x1e' in s and 'ADS_PLAYLIST_PROXY:I = 0x68' in s
for field,fn in [('CHOICE_VALUES','keys'),('CHOICE_LABELS_EN','english'),('CHOICE_LABELS_JA','japanese')]:
    store=f'    sput-object v0, L{pkg}core/Features;->{field}:[[Ljava/lang/String;'
    assert s.count(store)==1
    s=s.replace(store,f'    invoke-static {{v0}}, {pub}->{fn}([[Ljava/lang/String;)V\n'+store)
for field,fn in [('FEATURE','groups'),('HOST','hosts'),('PURPOSE_EN','englishInfo'),('PURPOSE_JA','japaneseInfo')]:
    typ='[I' if field=='FEATURE' else '[Ljava/lang/String;'
    store=f'    sput-object v0, L{pkg}core/Features;->DESTINATION_{field}:{typ}'
    assert s.count(store)==1
    s=s.replace(store,f'    invoke-static {{v0}}, {pub}->{fn}({typ}){typ}\n    move-result-object v0\n'+store)
en='Public backups · ads only tries up to 13 public servers from Luminous, PerfProd and Nadeko, two at a time, when direct feeds fail during an ad break. These servers can see your IP address and channel name. This option requires Avoid ads in the stream and the Android player. It always opens streams directly, even if Every stream open is selected. Other presets follow the timing you choose. For a custom HTTPS URL use {channel} for the channel name. Using {url} shares your full playback URL and token.'
ja='公開の予備プロキシは、広告中に直接接続できない場合のみ最大13台のサーバーを2台ずつ試します。IPアドレスとチャンネル名が相手に伝わります。Androidプレーヤーとストリーム内広告回避を有効にしてください。配信開始時には使いません。'
s,n=re.subn(r'    const-string v105, "Fetches live streams[^\n]+',lambda m:'    const-string v105, "'+en+'"',s)
assert n==1
s,n=re.subn(r'    const-string v105, "[^\n]*Luminous[^\n]*PerfProd[^\n]*"',lambda m:'    const-string v105, "'+ja+'"' if '\\u' in m[0] else m[0],s)
assert n>=1
f.write_text(s)
f=ext/'ads/PlaylistProxy.smali'
s=f.read_text()
# Neither a proxy-at-open nor a custom-server lookup is ever appropriate for this option.
for name,sig,num,ret in [('atOpen','Z',2,'return'),('address','Ljava/lang/String;',7,'return-object')]:
    needle=f'.method public static {name}(){sig}\n    .registers {num}'
    assert s.count(needle)==1
    s=s.replace(needle,needle+f'''
    invoke-static {{}}, {pub}->picked()Z
    move-result v0
    if-eqz v0, :obs_existing
    const/4 v0, 0x0
    {ret} v0
    :obs_existing''')
f.write_text(s)
f=ext/'ads/StitchedAds$Stream.smali'
s=f.read_text()
f.write_text(s.replace('# instance fields',f'# instance fields\n.field rotation:L{pkg}ads/QualityPublic$Rotation;\n.field standby:{standby}'))
f=ext/'ads/StitchedAds.smali'
s=f.read_text()
needle='    :obs_result'
assert s.count(needle)==1
s=s.replace(needle,needle+f'\n    invoke-static {{p0, p1, v3}}, {pub}->after({r}{playlist}{ready}){ready}\n    move-result-object v3')
needle=f'    invoke-static {{p0}}, {q}->end({r})V\n    if-nez v0, :cond_18e'
assert s.count(needle)==1
s=s.replace(needle,needle+f'\n    invoke-static {{p0, p1}}, {standby}->live({r}{playlist})V')
# A direct search miss is no longer necessarily the final outcome.
s=s.replace('no session without ads could be opened, so the ads play','no clean playlist from the initial search')
f.write_text(s)
# Record actual countdown layout changes independently of the audio/playlist events.
assert 'ADS_COVER:I = 0x38' in (ext/'core/Features.smali').read_text()
f=ext/'ads/StreamAds.smali'
s=f.read_text()
i=s.index('.method public static cover(Landroid/view/View;Ljava/lang/String;)V')
j=s.index('.end method',i)
body=s[i:j]
for call,hook in [(f'->buildNotice(Landroid/view/ViewGroup;L{pkg}ads/StreamAds$Cover;)V','attached'),
                    ('Landroid/view/ViewGroup;->removeView(Landroid/view/View;)V','detached')]:
    assert body.count(call)==1
    body=body.replace(call,call+f'\n    invoke-static {{}}, {q}->{hook}()V')
f.write_text(s[:i]+body+s[j:])
# 0.1.11. Track isolation at the one point where IVS media URLs are registered.
f=ext/'ads/StitchedAds$Stream.smali'
s=f.read_text()
assert '# instance fields' in s
f.write_text(s.replace('# instance fields','# instance fields\n.field audioMiss:Ljava/util/Map;'))
f=ext/'ads/StitchedAds.smali'
s=f.read_text()
pair=desc+'Stream;L'+pkg+'ads/Master$Variant;'
needle=f'''    new-instance v4, {r}

    invoke-direct {{v4, v2, v0}}, {r}-><init>({pair})V'''
assert s.count(needle)==1
s=s.replace(needle,f'''    invoke-static {{v2, v0}}, L{pkg}ads/QualityTracks;->create({pair}){r}
    move-result-object v4''')
f.write_text(s)
# 0.1.11. Retry live playback markers only on clean video. Cover removal is
# separately linked to the on-screen player's live-source callback.
shutil.copy(root/'new'/pkg/'playback/RefreshFocus.smali',ext/'playback')
f=ext/'ads/StitchedAds$Rendition.smali'
s=f.read_text()
cue='L'+pkg+'ads/QualityCue;'
s=s.replace('# instance fields','# instance fields\n.field cue:'+cue)
needle='    .line 273\n    :goto_1c\n'
assert s.count(needle)==1
s=s.replace(needle,needle+f'    invoke-static {{v1, v2, v7}}, {cue}->update({r}{playlist}Z)V\n')
f.write_text(s)
overlay='L'+pkg+'ads/QualityOverlay;'
f=ext/'ads/StreamAds.smali'
s=f.read_text()
needle='.method public static cover(Landroid/view/View;Ljava/lang/String;)V\n    .registers 8'
assert s.count(needle)==1
s=s.replace(needle,needle+f'''
    invoke-static {{p0, p1}}, {overlay}->filter(Landroid/view/View;Ljava/lang/String;)Ljava/lang/String;
    move-result-object p1''')
end=f'    invoke-static {{p0}}, L{pkg}ads/StreamAds;->end(Ljava/lang/Object;)V'
needle='    .line 308\n'+end
assert s.count(needle)==1
assert '    .line 308\n    new-instance p1, L'+pkg+'ads/StreamAds$$ExternalSyntheticLambda6;' in s
s=s.replace(needle,'    .line 308\n    invoke-static {}, '+overlay+'->announced()V\n'+end+'\n    invoke-static {p0}, '+overlay+'->live(Ljava/lang/Object;)V')
needle='    .line 332\n'+end
assert s.count(needle)==1
s=s.replace(needle,needle+'\n    invoke-static {}, '+overlay+'->loading()V')
needle=f'    invoke-static {{p0, p1, p2}}, L{pkg}ads/StreamAds;->begin(Ljava/lang/Object;J)V'
assert s.count(needle)==1
s=s.replace(needle,'    invoke-static {}, '+overlay+'->reset()V\n'+needle)
f.write_text(s)
# 0.1.11. Run the early-notice guard between the original decoder and encoder.
# It delegates to served exactly once and preserves null for byte-for-byte passthrough.
f=ext/'ads/StitchedAds$Rendition.smali'
s=f.read_text()
assert s.count('# instance fields')==1
f.write_text(s.replace('# instance fields','# instance fields\n.field volatile edge:L'+pkg+'ads/QualityEdge;'))
f=ext/'ads/StitchedAds.smali'
s=f.read_text()
start=s.index('.method public static played(')
stop=s.index('.end method',start)
part=s[start:stop]
i=part.index('    invoke-static {v0}, L'+pkg+'ads/Playlist;->read(')
j=part.index('    move-result-object p0',i)
assert part[i:j].count('->served(')==1 and part[i:j].count('invoke-static')==2
part=part[:i]+f'    invoke-static {{p0, v0}}, L{pkg}ads/QualityEdge;->played({r}Ljava/lang/String;)Ljava/lang/String;\n\n'+part[j:]
f.write_text(s[:start]+part+s[stop:])
# 0.1.11. Route exact native master entries before the suffix check, including
# inline playlists. The original URL is still passed through unmodified.
route='L'+pkg+'ads/QualityRoute;'
f=ext/'ads/StitchedAds.smali'
s=f.read_text()
i=s.index('.method public static consume(')
j=s.index('.end method',i)
body=s[i:j]
a=body.index('    .line 345\n')
b=body.index('    .line 347\n',a)
assert body[a:b].count('RENDITIONS')==1 and ':cond_1c' in body[a:b]
body=body[:a]+f'''    .line 345
    invoke-static {{v3}}, {route}->request(Ljava/lang/String;){r}
    move-result-object v5
    if-nez v5, :obs_rendition
    const-string v6, ".m3u8"
    invoke-virtual {{v4, v6}}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z
    move-result v6
    if-eqz v6, :cond_6d
    :obs_rendition
'''+body[b:]
s=s[:i]+body+s[j:]
i=s.index('.method public static opened(')
j=s.index('.end method',i)
body=s[i:j]
needle=f'    iget-object p0, p0, L{pkg}ads/Master;->variants:Ljava/util/List;'
assert body.count(needle)==1 and 'invoke-static {v2, v0}, L'+pkg+'ads/QualityTracks;->create' in body
body=body.replace(needle,f'    invoke-static {{v2, p0}}, {route}->master({desc}Stream;L{pkg}ads/Master;)V\n'+needle)
f.write_text(s[:i]+body+s[j:])
f=ext/'ads/Support.smali'
s=f.read_text()
i=s.index('.method public static channelOfRendition(')
j=s.index('.end method',i)
body=s[i:j]
a=body.index('    sget-object v0,')
b=body.index('    if-nez p0,',a)
assert 'RENDITIONS' in body[a:b] and 'Map;->get' in body[a:b]
body=body[:a]+f'    invoke-static {{p0}}, {route}->find(Ljava/lang/String;){r}\n    move-result-object p0\n'+body[b:]
f.write_text(s[:i]+body+s[j:])
f=ext/'ads/StreamAds.smali'
s=f.read_text()
needle='    invoke-static {}, '+overlay+'->reset()V'
assert s.count(needle)==1
s=s.replace(needle,needle+f'\n    invoke-static {{p0}}, {route}->covered(Ljava/lang/Object;)V')
f.write_text(s)
f=ext/'playback/OnScreen.smali'
s=f.read_text()
i=s.index('.method public static tick()V')
j=s.index('.end method',i)
body=s[i:j]
needle='    .line 62\n'
assert body.count(needle)==1 and 'move-result-object v0' in body[:body.index(needle)]
assert 'ADS_SUPPORT_CHANNELS:I = 0x69' in (ext/'core/Features.smali').read_text()
body=body.replace(needle,'    invoke-static {v0}, L'+pkg+'playback/RefreshFocus;->check(Ljava/lang/Object;)V\n'+needle)
f.write_text(s[:i]+body+s[j:])
f=ext/'ads/StreamAds.smali'
s=f.read_text()
needle='    invoke-static {}, '+overlay+'->loading()V'
assert s.count(needle)==1
f.write_text(s.replace(needle,needle+f'\n    invoke-static {{p0}}, {route}->loading(Ljava/lang/Object;)V'))
# Start the stability check as soon as the presenter is actually on screen.
f=ext/'playback/OnScreen.smali'
s=f.read_text()
needle='    sput-object v1, L'+pkg+'playback/OnScreen;->view:Ljava/lang/ref/WeakReference;'
assert s.count(needle)==1 and 'invoke-direct {v1, p1}, Ljava/lang/ref/WeakReference;-><init>(Ljava/lang/Object;)V' in s[:s.index(needle)]
f.write_text(s.replace(needle,needle+'\n    invoke-static {p1}, L'+pkg+'playback/RefreshFocus;->check(Ljava/lang/Object;)V'))
# The Android and desktop patchers use the same method and register checks.
shutil.copy(root/'new'/pkg/'ads/LiveOpeningPatch.smali',patch/'ads')
f=patch/'ads/AdsKt.smali'
s=f.read_text()
ctx='Lapp/morphe/patcher/patch/BytecodePatchContext;'
a=s.index('.method private static final adsPatch$lambda$0$0('+ctx+')Lkotlin/Unit;')
b=s.index('.end method',a)
body=s[a:b]
needle='    sget-object p0, Lkotlin/Unit;->INSTANCE:Lkotlin/Unit;'
assert body.count(needle)==1
f.write_text(s[:a]+body.replace(needle,'    invoke-static {p0}, L'+pkg+'ads/LiveOpeningPatch;->apply('+ctx+')V\n'+needle)+s[b:])
# Append independent checkboxes beneath the built-in stitched live video setting.
# The original arrays are constructed at their original size, then extended.
f=ext/'core/Features.smali'
s=f.read_text()
assert s.count(' CHECK_COUNT:I = 0x1e')==1
s=s.replace(' CHECK_COUNT:I = 0x1e',' CHECK_COUNT:I = 0x20')
for field,reg,typ,fn in [('KEYS','v0','[Ljava/lang/String;','keys'),('FEATURE','v1','[I','groups'),('TITLE_EN','v1','[Ljava/lang/String;','english'),('TITLE_JA','v1','[Ljava/lang/String;','japanese'),('DEFAULT','v0','[Z','defaults')]:
    needle=f'    sput-object {reg}, L{pkg}core/Features;->CHECK_{field}:{typ}'
    assert s.count(needle)==1
    s=s.replace(needle,f'    invoke-static {{{reg}}}, L{pkg}ads/QualityOpening;->{fn}({typ}){typ}\n    move-result-object {reg}\n'+needle)
f.write_text(s)
# Only loop bounds for the checks array, including backup/restore and reporting.
for owner,method in [('core/Settings','readChecks'),('core/Backup','export'),('core/Backup','restore'),('core/Presets','apply'),('core/Report','text'),('ui/SettingsActivity','featureRow'),('ui/SettingsActivity','searchable')]:
    f=ext/(owner+'.smali')
    s=f.read_text()
    a=next(x.start() for x in re.finditer(r'(?m)^\.method [^\n]* '+method+r'\(',s) if '->CHECK_' in s[x.start():s.index('.end method',x.start())])
    b=s.index('.end method',a)
    body=s[a:b]
    assert '->CHECK_' in body and body.count(', 0x1e\n')==1,(owner,method)
    f.write_text(s[:a]+body.replace(', 0x1e\n',', 0x20\n')+s[b:])

f=ext/'ads/StitchedAds$Rendition.smali'
s=f.read_text()
f.write_text(s.replace('# instance fields','# instance fields\n.field gate:L'+pkg+'ads/QualityGate;'))
window='L'+pkg+'ads/QualityWindow;'
f=ext/'ads/StreamAds.smali'
s=f.read_text()
needle='    invoke-direct {v3, v1, v2}, L'+pkg+'ads/StreamAds$Break;-><init>(ZLjava/lang/Runnable;)V'
assert s.count(needle)==1
s=s.replace(needle,needle+f'\n    invoke-static {{p0, v1}}, {window}->begin(Ljava/lang/Object;Z)V')
needle='.method public static end(Ljava/lang/Object;)V\n    .registers 5\n'
assert s.count(needle)==1
s=s.replace(needle,needle+f'    invoke-static {{p0}}, {window}->end(Ljava/lang/Object;)V\n')
needle='.method public static updateNotice(Landroid/view/View;L'+pkg+'ads/StreamAds$Cover;Ljava/lang/String;)V\n    .registers 7\n'
assert s.count(needle)==1
s=s.replace(needle,needle+f'    iget-object v0, p1, L{pkg}ads/StreamAds$Cover;->notice:Landroid/widget/FrameLayout;\n    invoke-static {{p0, v0}}, {window}->notice(Landroid/view/View;Landroid/widget/FrameLayout;)V\n')
needle='    invoke-static {p0, p1}, '+overlay+'->filter(Landroid/view/View;Ljava/lang/String;)Ljava/lang/String;\n    move-result-object p1'
assert s.count(needle)==1
s=s.replace(needle,needle+f'\n    if-nez p1, :obs_cover_active\n    invoke-static {{p0}}, {window}->remove(Landroid/view/View;)V\n    :obs_cover_active')
f.write_text(s)
f=ext/'ads/StitchedAds.smali'
s=f.read_text()
needle='.method public static played('+r+'[B)[B\n    .registers 3'
assert s.count(needle)==1
i=s.index('    .line 411\n',s.index(needle))
f.write_text(s[:i]+f'''    invoke-static {{p0, p1}}, L{pkg}ads/QualityGate;->guard({r}[B)[B
    move-result-object v0
    if-eqz v0, :obs_normal_playback
    return-object v0
    :obs_normal_playback
'''+s[i:])

# 0.1.12. Lift the complete Connections and log section out of showGroup.
# Reuse the original listeners, strings, toggle and conditional save visibility.
# The runtime check is on GROUP_CORE, never on a translated title.
f=ext/'ui/SettingsActivity.smali'
s=f.read_text()
assert '.field public static final GROUP_CORE:I = 0x0\n' in (ext/'core/Features.smali').read_text()
a=s.index('.method private showGroup(I)V\n')
b=s.index('.end method',a)
group=s[a:b]
assert group.count('    .line 430\n')==group.count('    .line 431\n')==group.count('    .line 445\n')==1
start=group.index('    .line 430\n')
heading=group.index('    .line 431\n')
end=group.index('    .line 445\n')
divider=group[start:heading]
section=group[heading:end]
assert '->divider()' in divider and '->addView(' in divider
assert section.count('->addView(')==7 and section.count('->sectionHeader(')==1
assert all(x in section for x in ('"Connections and log"','->traceRow(','"Save the detailed log"','"Report a problem"','->restart:'))
assert set(re.findall(r'\b[vp]\d+\b',section+divider))=={'v0','v1','v2','v3','v5'}
assert 'move-object/from16 v0, p0' in group and 'move/from16 v1, p1' in group
assert 'if-eqz v1, :cond_cf' in group[:start]
# v0 is this, v5 is the page. Only the new helper owns the scratch registers.
content=re.sub(r'\bv0\b','p0',section+divider)
content=re.sub(r'\bv5\b','p1',content)
method='obsidianConnectionsAndLog(Landroid/widget/LinearLayout;)V'
helper='.method private '+method+'\n    .locals 4\n\n'+content+'    return-void\n.end method\n\n'
anchor='    :cond_3d\n    const/4 v3, 0x0\n'
assert group.count(anchor)==1
before=group[:group.index(anchor)]
assert before.count('->addView(')==1 and '->bar(' in before and '->presetRow(' not in before
insert='    :cond_3d\n    if-nez v1, :obs_after_log\n    invoke-direct {v0, v5}, L'+pkg+'ui/SettingsActivity;->'+method+'\n    :obs_after_log\n    const/4 v3, 0x0\n'
group=(group[:start]+group[end:]).replace(anchor,insert)
f.write_text(s[:a]+helper+group+s[b:])

# 2.0.0. Replace the timer and its generated delegates as one unit. Keep
# compiler-only Android and app bindings outside the extension.
for old in (ext/'core').glob('Trace*.smali'):
    assert old.name=='Trace.smali' or old.name.startswith('Trace$$ExternalSyntheticLambda')
    old.unlink()
for sub,stem in [('core','Trace'),('core','LogWindow'),('ui','LogPicker'),('ui','LogExport'),('ui','LogShare'),('ui','LogSummary'),('ui','LogRelease')]:
    files=list((root/'new'/pkg/sub).glob(stem+'*.smali'))
    assert any(x.name==stem+'.smali' for x in files)
    for src in files:shutil.copy(src,ext/sub)
trace='L'+pkg+'core/Trace;'
activity='L'+pkg+'ui/SettingsActivity;'
picker='L'+pkg+'ui/LogPicker;'
export='L'+pkg+'ui/LogExport;'
f=ext/'ui/SettingsActivity.smali'
s=f.read_text()

def edit_method(head,op):
    global s
    key='.method '+head
    assert s.count(key)==1,head
    a=s.index('\n',s.index(key))+1
    b=s.index('.end method',a)
    new=op(s[a:b])
    assert new!=s[a:b] and new.endswith('\n'),head
    s=s[:a]+new+s[b:]

def splice(body,first,stop,insert):
    assert body.count(first)==1,first
    a=body.index(first)
    b=body.index(stop,a)
    return body[:a]+insert+body[b:]

# Insert a standard action row above the original record switch and Save row.
a=s.index('    .line 435\n',s.index('.method private obsidianConnectionsAndLog('))
s=s[:a]+f'''    new-instance v0, {picker}
    iget-boolean v1, p0, {activity}->japanese:Z
    invoke-direct {{p0}}, {activity}->dialogTheme()I
    move-result v2
    invoke-direct {{v0, p0, v1, v2}}, {picker}-><init>({activity}ZI)V
    invoke-virtual {{v0}}, {picker}->title()Ljava/lang/String;
    move-result-object v1
    invoke-virtual {{v0}}, {picker}->summary()Ljava/lang/String;
    move-result-object v2
    invoke-direct {{p0, v1, v2, v0}}, {activity}->actionRow(Ljava/lang/String;Ljava/lang/String;Landroid/view/View$OnClickListener;)Landroid/view/View;
    move-result-object v0
    invoke-virtual {{p1, v0}}, Landroid/view/ViewGroup;->addView(Landroid/view/View;)V

'''+s[a:]
s+=f'''
.method public obsidianDurationChanged()V
    .locals 1
    const/4 v0, 0x0
    invoke-direct {{p0, v0}}, {activity}->showGroup(I)V
    invoke-direct {{p0}}, {activity}->restartBand()V
    return-void
.end method
'''
edit_method('private traceDetail()Ljava/lang/String;',lambda b:f'''    .locals 1
    iget-boolean v0, p0, {activity}->japanese:Z
    invoke-static {{v0}}, {trace}->detail(Z)Ljava/lang/String;
    move-result-object v0
    return-object v0
''')
edit_method('private synthetic lambda$traceRow$60(',lambda b:splice(b,'    .line 1537\n    const-string p2,','    goto :goto_31',f'''    iget-boolean p2, p0, {activity}->japanese:Z
    invoke-static {{p2}}, {trace}->started(Z)Ljava/lang/String;
    move-result-object p2
'''))
edit_method('private traceRow(Landroid/view/View;)Landroid/view/View;',lambda b:b.replace(
    '    invoke-virtual {v2, v3}, Landroid/view/View;->setOnClickListener(Landroid/view/View$OnClickListener;)V',
    f'''    iget-boolean p1, p0, {activity}->japanese:Z
    invoke-static {{v2, v3, v0, v1, p1}}, {picker}->bind(Landroid/view/View;Landroid/view/View$OnClickListener;L{pkg}ui/Toggle;Landroid/widget/TextView;Z)V'''))
# Wait for queued edits but avoid loading a multi-megabyte file to show a menu.
for reg in ('v1','v2'):
    orig=f'''    invoke-static {{}}, {trace}->lines()Ljava/util/List;

    move-result-object {reg}

    invoke-interface {{{reg}}}, Ljava/util/List;->isEmpty()Z'''
    assert s.count(orig)==1
    s=s.replace(orig,f'    invoke-static {{}}, {trace}->empty()Z')

# Prepare Report.saved once, before Android asks for the file name. The
# returned URI receives this same report even when recording continues.
edit_method('private synthetic lambda$showGroup$15(Landroid/view/View;)V',lambda b:f'''    .locals 4
    invoke-virtual {{p0}}, Landroid/content/Context;->getPackageName()Ljava/lang/String;
    move-result-object v0
    invoke-static {{p0}}, L{pkg}core/Report;->device(Landroid/content/Context;)Ljava/lang/String;
    move-result-object v1
    iget-object v2, p0, {activity}->patched:L{pkg}core/Patched;
    invoke-static {{}}, L{pkg}core/Journal;->lines()Ljava/util/List;
    move-result-object v3
    invoke-static {{v0, v1, v2, v3}}, L{pkg}core/Report;->saved(Ljava/lang/String;Ljava/lang/String;L{pkg}core/Patched;Ljava/util/List;)Ljava/lang/String;
    move-result-object v0
    iget-boolean v1, p0, {activity}->japanese:Z
    invoke-static {{p0, v0, v1}}, {export}->launch(Landroid/app/Activity;Ljava/lang/String;Z)V
    return-void
''')
edit_method('private moved(ILandroid/net/Uri;)V',lambda b:splice(b,'    .line 588\n','    if-eqz p1, :cond_26',f'''    invoke-static {{p0, p2}}, {export}->write(Landroid/app/Activity;Landroid/net/Uri;)Z
    move-result p1
''').replace('Saved. Attach it to your report on GitHub.','Detailed log saved.'))
for method,fn in [('onCreate','restore'),('onSaveInstanceState','saveState')]:
    orig='    invoke-super {p0, p1}, Landroid/app/Activity;->'+method+'(Landroid/os/Bundle;)V'
    assert s.count(orig)==1
    s=s.replace(orig,orig+f'\n    invoke-static {{p0, p1}}, {export}->'+fn+'(Landroid/app/Activity;Landroid/os/Bundle;)V')
edit_method('public onActivityResult(IILandroid/content/Intent;)V',lambda b:b.replace(
    '    :goto_e\n',f'    :goto_e\n    invoke-static {{p0, p1, p2}}, {export}->result(Landroid/app/Activity;ILandroid/net/Uri;)V\n'))
edit_method('private clearLog()V',lambda b:b.replace('    .line 527\n',f'    invoke-static {{p0}}, {export}->clear(Landroid/app/Activity;)V\n'))
assert 'violatv-log-' not in s and 'it stops after 30 minutes' not in s and 'For 30 minutes,' not in s
f.write_text(s)

# 2.0. Keep issue reports local until the viewer explicitly shares them.
# No report contents or device details in a URL. Manager owns update checks.
s=f.read_text()
share='L'+pkg+'ui/LogShare;'
insert=s.index('    .line 443\n',s.index('.method private obsidianConnectionsAndLog('))
s=s[:insert]+f"""    new-instance v3, {share}
    iget-boolean v1, p0, {activity}->japanese:Z
    invoke-direct {{p0}}, {activity}->dialogTheme()I
    move-result v2
    invoke-direct {{v3, p0, v1, v2}}, {share}-><init>(Landroid/app/Activity;ZI)V
    invoke-virtual {{v3}}, {share}->title()Ljava/lang/String;
    move-result-object v1
    invoke-virtual {{v3}}, {share}->subtitle()Ljava/lang/String;
    move-result-object v2
    invoke-direct {{p0, v1, v2, v3}}, {activity}->actionRow(Ljava/lang/String;Ljava/lang/String;Landroid/view/View$OnClickListener;)Landroid/view/View;
    move-result-object v1
    invoke-virtual {{p1, v1}}, Landroid/view/ViewGroup;->addView(Landroid/view/View;)V

"""+s[insert:]
entry='    :goto_e\n    invoke-static {p0, p1, p2}, '+export+'->result'
assert s.count(entry)==1
s=s.replace(entry,'    :goto_e\n'+f"""    invoke-static {{p0, p1, p2}}, {share}->result(Landroid/app/Activity;ILandroid/net/Uri;)Z
    move-result v0
    if-eqz v0, :obs_other_result
    return-void
    :obs_other_result
    invoke-static {{p0, p1, p2}}, """+export+'->result')
def plain_issue(body):
    a=body.index('    invoke-virtual {p0}, Landroid/content/Context;->getPackageName()',body.index('    move-result-object v2\n',body.index('Report;->text(')))
    b=body.index('    new-instance v0, Landroid/app/AlertDialog$Builder;',a)
    body=body[:a]+'    const-string p1, "'+PROJECT+'/issues/new"\n\n'+body[b:]
    body=re.sub(r'    const-string v5, "Sends the versions, your settings[^\n]*', '    const-string v5, "GitHub opens an empty issue. Copy or share your report separately after reviewing it. Remove private details before posting."',body)
    body=re.sub(r'    const-string v4, "[^\n]*GitHub[^\n]*"', '    const-string v4, "GitHub で空の報告画面を開きます。内容を確認してから共有してください。"',body)
    return body.replace('Send another way','Share report')
edit_method('private report(I)V',plain_issue)
s=s.replace('Saves it as a file, to attach to a problem report.','Includes a playback summary for your latest recording.')
f.write_text(s)
for item in ['core/Report','ui/SettingsActivity','core/Update']:
    target=ext/(item+'.smali')
    txt=target.read_text().replace('sabopura/violatv-morphe-patches',REPO).replace('issues/new?template=bug_report.yml&title=','issues/new?title=').replace('issues/new?template=bug_report.yml','issues/new')
    if item=='core/Update':
        start=txt.index('\n',txt.index('.method public static newer(Landroid/content/Context;)Ljava/lang/String;'))
        end=txt.index('.end method',start)
        txt=txt[:start]+'\n    .registers 1\n    const/4 p0, 0x0\n    return-object p0\n'+txt[end:]
    target.write_text(txt)
