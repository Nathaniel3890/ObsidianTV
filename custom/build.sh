#!/usr/bin/env bash
set -euo pipefail
export PYTHONDONTWRITEBYTECODE=1
sha256sum -c custom/toolchecks.txt
echo 'dcd30667ce7541a9cc6032242cf4a4b1e84740a4854a62485dfe3298b92e5311  base.mpp' | sha256sum -c -
echo '7d6a28a58bd772f80646f6c4aa3bf5fae7836ded0702705750a5bd5d6144b583  desktop.jar' | sha256sum -c -
if [ -d build ]; then mv build "build-previous-$(date +%s%N)"; fi
mkdir -p build/{bin,tmp,jvm}
java -jar lib/ecj.jar -proc:none -source 1.8 -target 1.8 -classpath lib/android.jar:lib/asm.jar -d build/bin custom/{src,stubs}/*.java obs/extensions/extension/src/main/java/io/github/sabopura/violatv/ads/Playlist.java
java -jar lib/ecj.jar -proc:none -warn:-deprecation -source 1.8 -target 1.8 -classpath desktop.jar -d build/bin custom/patch/*.java
python3 custom/make_trace.py
mkdir -p build/logs
java -jar lib/ecj.jar -proc:none -source 1.8 -target 1.8 -classpath lib/android.jar -d build/logs custom/logsrc/*.java custom/logstubs/*.java build/Trace.java build/LogRelease.java
java -cp lib/r8.jar com.android.tools.r8.D8 --min-api 26 --output build/tmp $(find build/bin -name 'Refresh*.class' -o -name BetaTarget.class -o -name LiveOpeningPatch.class -o -name Profiles.class -o -name Continuity.class -o -name 'Master*.class' -o -name 'Quality*.class') $(find build/logs -name 'Trace*.class' -o -name 'LogWindow*.class' -o -name 'LogPicker*.class' -o -name 'LogExport*.class' -o -name 'LogSummary*.class' -o -name 'LogShare*.class' -o -name 'LogRelease*.class')
unzip -p base.mpp extensions/extension.mpe > build/extension.dex
unzip -p base.mpp classes.dex > build/classes.dex
pkg=io/github/sabopura/violatv
unzip -oq base.mpp $pkg/CoreKt.class $pkg/install/{AppNameKt,SeparateAppKt}.class $pkg/registry/{Registry,Presets,Group}.class $pkg/danmaku/DanmakuButtonPatchKt.class $pkg/ads/AdsKt.class -d build/jvm
java -cp build/bin:lib/asm.jar Modify $(find build/jvm -name '*.class')
disassemble(){ java -cp 'lib/*' org.jf.baksmali.Main d -a 26 "$1" -o "$2"; }
disassemble build/tmp/classes.dex build/new
disassemble build/classes.dex build/classes
disassemble build/extension.dex build/extension
python3 custom/assemble.py
java -cp 'lib/*' org.jf.smali.Main a -j 1 -a 26 build/classes -o build/patch.dex
java -cp 'lib/*' org.jf.smali.Main a -j 1 -a 26 build/extension -o build/player.dex
python3 custom/package.py
