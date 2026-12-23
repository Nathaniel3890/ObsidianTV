set -eu
export PYTHONDONTWRITEBYTECODE=1
file="ObsidianTV-$(cat VERSION).mpp"
java -jar lib/ecj.jar -proc:none -source 1.8 -target 1.8 -classpath build/bin:lib/asm.jar -d build/tests custom/test/*.java
java -cp "$file":build/tests:build/bin:desktop.jar io.github.sabopura.violatv.ads.Test desktop
java -cp build/tests:build/bin io.github.sabopura.violatv.ads.PlaybackTest
java -cp build/tests:build/bin io.github.sabopura.violatv.ads.RecoveryTest
java -cp build/tests:build/bin io.github.sabopura.violatv.ads.QualityTest
java -cp build/tests:build/bin io.github.sabopura.violatv.ads.ReserveTest
java -cp build/tests:build/bin io.github.sabopura.violatv.ads.RefreshTest
java -cp build/tests:build/bin io.github.sabopura.violatv.ads.StandbyTest
java -cp build/tests:build/bin io.github.sabopura.violatv.ads.PublicTest
java -cp build/tests:build/bin io.github.sabopura.violatv.ads.TrackTest
java -cp build/tests:build/bin io.github.sabopura.violatv.ads.DeferredTest
java -cp build/tests:build/bin io.github.sabopura.violatv.ads.CueTest
java -cp build/tests:build/bin io.github.sabopura.violatv.ads.PendingTest
java -cp build/tests:build/bin io.github.sabopura.violatv.ads.HandoffTest
java -cp build/tests:build/bin io.github.sabopura.violatv.ads.EdgeTest
java -cp build/tests:build/bin io.github.sabopura.violatv.ads.RouteTest
java -cp build/tests:build/bin io.github.sabopura.violatv.ads.OpeningTest
java -cp build/tests:build/bin io.github.sabopura.violatv.ads.GateTest
java -jar lib/ecj.jar -proc:none -source 1.8 -target 1.8 -classpath build/tests:build/bin -d build/mock-ui custom/test/ui/*.java
java -cp build/mock-ui:build/tests:build/bin io.github.sabopura.violatv.ads.OverlayTest
java -cp build/mock-ui:build/tests:build/bin io.github.sabopura.violatv.ads.ScreenTest
java -cp build/mock-ui:build/tests:build/bin io.github.sabopura.violatv.ads.WindowTest
python3 -I obs/gates/namespace.py "$file"
java -jar desktop.jar list-patches --patches "$file" -opv >build/stable-report.txt
java -jar desktop.jar list-patches --patches "$file" -opvx >report.txt
grep -E 'Name: ObsidianTV|Default: .*bsidian' report.txt
python3 custom/check.py
bash custom/logtests.sh
