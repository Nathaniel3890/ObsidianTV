"""Check the menu in assembled or re-disassembled Android bytecode."""
import re

def check_about(ui, features):
    def method(signature):
        heading = '.method private ' + signature + '\n'
        assert ui.count(heading) == 1, signature
        return ui.split(heading, 1)[1].split('.end method', 1)[0]

    def ordered(body,*items):
        pos=0
        for text in items:
            pos=body.index(text,pos)+len(text)

    assert 'GROUP_CORE:I = 0x0' in features and '"About this patch"' in features
    helper='obsidianConnectionsAndLog(Landroid/widget/LinearLayout;)V'
    show=method('showGroup(I)V')
    log=method(helper)
    assert ui.count('->'+helper)==1 and ui.count('"Connections and log"')==1
    assert show.count('->'+helper)==1 and '"Connections and log"' not in show
    assert 'move/from16 v1, p1' in show and 'move-object/from16 v0, p0' in show
    prefix=show.split('->'+helper)[0]
    assert prefix.count('->addView(')==1 and '->sectionHeader(' not in prefix
    ordered(show,'->focusFeature:I','->bar(','->addView(','->'+helper,'->presetRow(','->featureRow(',
            '"Set when patching"','"Your settings"','"This session"')
    # The only call is immediately after the title. Nonzero group IDs skip it.
    assert re.search(r'if-nez v1, (:\w+)\s+invoke-direct \{v0, v5\}, L[^;]+;->'+re.escape(helper)+
                     r'\s+\1\s+const/4 v3, 0x0',show)
    print('PASS: About this patch adds Connections and log immediately below the title, once, before all settings. Other pages skip it.')
    assert log.count('->addView(')==10 and log.count('->actionRow(')==7
    assert log.count('->traceRow(')==1 and log.count('->divider(')==1
    ordered(log.replace("\\'", "'"),'"Connections and log"','->sectionHeader(','->addView(',
            '"Where ObsidianTV connects"','->addView(',"ObsidianTV's log",'->addView(',
            'LogPicker;->title()', 'LogPicker;->summary()', '->actionRow(', '->addView(',
            '"Save the detailed log"','Trace;->empty()','0x8','->setVisibility(',
            '->traceRow(', 'invoke-virtual {p1, v2}', '->addView(', 'invoke-virtual {p1, v1}', '->addView(',
            '"Report a problem"','->addView(','LogShare;->title()', 'LogShare;->subtitle()', '->actionRow(', '->addView(','"Restart the app"','->restart:','->addView(','->divider(','->addView(')
    trace=method('traceRow(Landroid/view/View;)Landroid/view/View;')
    assert '"Record a detailed log"' in trace and 'LogPicker;->bind(' in trace
    assert all(x in ui for x in ['Trace;->start(', 'Trace;->stop(', 'Trace;->detail(', 'Trace;->started('])
    print('PASS: all six original controls retained with Recording duration above the switch, conditional Save and sharing before Restart.')

def check_logging(ui, trace, window, picker, counter, export):
    for label in ['30 minutes','1 hour','3 hours','6 hours','Continuous']:
        assert '"'+label+'"' in window,label
    for phrase in ['LogWindow;->load(', 'LogWindow;->left(', 'LogWindow;->start(', 'obsidian_trace_minutes','trace_until','elapsedRealtime()', 'yyyy-MM-dd HH:mm:ss.SSS','0x400000','0x200000']:
        assert phrase in trace,phrase
    assert 'For 30 minutes,' not in ui and 'it stops after 30 minutes' not in ui
    assert '->setSingleChoiceItems(' in picker and 'Trace;->select(' in picker and '->obsidianDurationChanged()' in picker
    assert 'Trace;->nextUpdate()' in counter and '->removeCallbacks(' in counter and '->postDelayed(' in counter
    print('PASS: five recording durations, persisted deadline, elapsed-time guard, live settings display and bounded storage in DEX.')
    assert 'violatv-log-' not in ui and ui.count('Report;->saved(')==1
    assert ui.index('Report;->saved(')<ui.index('LogExport;->launch(')
    for fn in ['launch','write','restore','saveState','result','clear']:
        assert ui.count('LogExport;->'+fn+'(')==1,fn
    for phrase in ['ObsidianTV-log_', '_to_', '.txt','android.intent.extra.TITLE','android.intent.action.CREATE_DOCUMENT','->name(', '->openOutputStream(', '->delete()']:
        assert phrase in export,phrase
    print('PASS: timestamped filename, frozen text, Android document picker, recreation, cancellation and cleanup connected in DEX.')

    assert 'LogSummary;->withSummary(' in export
    assert 'LogShare;->result(' in ui and 'Report;->issue(' not in ui
    assert 'https://github.com/Nathaniel3890/ObsidianTV/issues/new' in ui
    print('PASS: summary attached to saved log, share handler and empty ObsidianTV issue link verified.')
