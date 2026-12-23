"""Keep entry times and order stable for comparisons before signing."""
import zipfile
from pathlib import Path as P
from config import VERSION,FILE
manifest=f"""Manifest-Version: 1.0
Name: ObsidianTV
Description: Twitch live refresh, stream fallbacks and playback reports
Version: {VERSION}
Author: ObsidianTV (based on ViolaTV by sabopura)
License: GPLv3
Patcher-Version: 2.5.0

""".replace('\n','\r\n').encode()
with zipfile.ZipFile('base.mpp') as base,zipfile.ZipFile(FILE,'w') as z:
    def write(n,data):
        if n in z.NameToInfo:raise ValueError(n)
        entry=zipfile.ZipInfo(n,(2026,12,23,12,0,0))
        entry.compress_type=zipfile.ZIP_DEFLATED
        entry.external_attr=(0o40755<<16|16) if n.endswith('/') else (0o100644<<16)
        z.writestr(entry,data)
    write('META-INF/MANIFEST.MF',manifest)
    for n in base.namelist():
        if n in ('META-INF/MANIFEST.MF','META-INF/LICENSE','META-INF/NOTICE'):continue
        data=base.read(n)
        if n.endswith(("violatv_launcher_foreground.xml","violatv_launcher_monochrome.xml")):data=(P("custom/icons")/n.split("_")[-1]).read_bytes()
        elif n=='classes.dex':data=P('build/patch.dex').read_bytes()
        elif n=='extensions/extension.mpe':data=P('build/player.dex').read_bytes()
        elif n.endswith('.class') and (P('build/jvm')/n).is_file():data=(P('build/jvm')/n).read_bytes()
        write(n,data)
    for cls in ('BetaTarget','danmaku/RefreshLayout','ads/LiveOpeningPatch'):
        n='io/github/sabopura/violatv/'+cls+'.class'
        write(n,(P('build/bin')/n).read_bytes())
    for n in ['LICENSE','NOTICE']:write('META-INF/'+n, P('obs',n).read_bytes())
