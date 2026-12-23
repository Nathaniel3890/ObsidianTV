"""Build the logging class from the pinned upstream source with the chosen schedule."""
from pathlib import Path
src=Path('obs/extensions/extension/src/main/java/io/github/sabopura/violatv/core/Trace.java').read_text()
a=src.index('/**')
b=src.index('    static final String UNTIL')
src=src[:a]+'''/** Local, bounded, opt-in detailed diagnostic log. */
public final class Trace {
    private static volatile LogWindow window=LogWindow.off(30);
    private static final String LENGTH="obsidian_trace_minutes";
'''+src[b:]
src=src.replace('    private static volatile long until;\n','')
src=src.replace('MOST = 512 * 1024;', 'MOST = 4 * 1024 * 1024;')
src=src.replace('new SimpleDateFormat("MM-dd HH:mm:ss.SSS"', 'new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS"')
src=src.replace('return TIME.format(new Date())', 'TIME.setTimeZone(java.util.TimeZone.getDefault());\n        return TIME.format(new Date())')
src=src.replace('"ViolaTV log"','"ObsidianTV log"')
a=src.index('    /**\n     * Whether the log is on now')
b=src.index('    /** Notes [message]',a)
src=src[:a]+Path('custom/logsrc/recording.inc').read_text()+src[b:]
assert 'SPAN' not in src and 'static volatile boolean active;' in src
Path('build/Trace.java').write_text(src)
from config import PROJECT,VERSION,ADD
Path('build/LogRelease.java').write_text(f"""package io.github.sabopura.violatv.ui;
final class LogRelease {{
    static final String VERSION="{VERSION}";
    static final String ADD="{ADD}";
    static final String SOURCE="{PROJECT}/tree/v{VERSION}";
}}
""")
