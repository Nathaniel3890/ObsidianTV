set -eu
mkdir -p build/log-check
java -jar lib/ecj.jar -proc:none -source 17 -target 17 -encoding UTF-8 -classpath build/logs -d build/log-check custom/test/log/*.java
java -cp build/log-check:build/logs io.github.sabopura.violatv.core.ClockTest
java -cp build/log-check:build/logs io.github.sabopura.violatv.ui.PickerTest "$@"
java -cp build/log-check:build/logs io.github.sabopura.violatv.ui.ShareTest
