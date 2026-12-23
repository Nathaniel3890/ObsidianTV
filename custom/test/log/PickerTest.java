package io.github.sabopura.violatv.ui;
import android.app.*;
import android.net.Uri;
import android.os.*;
import android.widget.TextView;
import android.view.View;
import io.github.sabopura.violatv.core.Trace;
import java.io.*;
import java.nio.file.*;
import java.util.*;
public final class PickerTest {
    static void require(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        SettingsActivity a=new SettingsActivity();
        Trace.attach(a);
        LogPicker p=new LogPicker(a,false,1);
        View row=new View();
        p.onClick(row);
        AlertDialog.Builder dlg=AlertDialog.Builder.current;
        require(dlg.selected==0 && dlg.options.length==5 && dlg.options[3].equals("6 hours"));
        AlertDialog window=new AlertDialog();
        dlg.click.onClick(window,3);
        require(!Trace.on() && window.dismissed && a.refresh==1 && p.summary().equals("6 hours"));
        Toggle toggle=new Toggle();
        TextView label=new TextView();
        LogPicker.bind(row,v->{if(Trace.on())Trace.stop(a);else Trace.start(a);},toggle,label,false);
        row.attach.onViewAttachedToWindow(row);
        require(!toggle.on && row.next==null);
        row.click.onClick(row);require(toggle.on && row.next!=null && label.text.contains("6 hr"));
        SystemClock.tick+=360*60000L;row.next.run();
        require(!Trace.on() && !toggle.on && row.next==null);
        row.click.onClick(row);row.attach.onViewDetachedFromWindow(row);
        require(row.next==null && Trace.on());
        Trace.stop(a);
        System.out.println("PASS: simulated picker, duration selection while off, record switch, remaining label, visible expiry and detach.");
        Date now=new Date();
        String head="ObsidianTV report\nLog:\n12-10 13:00:00 started\nDetailed log:\n";
        String first="2026-12-31 23:59:59.077 started\n";
        String second="2027-01-01 01:01:03.091 detailed log off\n    at test.stack()\n";
        String full=head+first+second;
        String expected="ObsidianTV-log_2026-12-31_23-59-59_to_2027-01-01_01-01-03.txt";
        require(LogExport.name(full,now).equals(expected));
        require(LogExport.name(head+first,now).equals("ObsidianTV-log_2026-12-31_23-59-59_to_2026-12-31_23-59-59.txt"));
        require(LogExport.name(head+first.substring(5)+second,now).equals("ObsidianTV-log_12-31_23-59-59_to_2027-01-01_01-01-03.txt"));
        require(LogExport.name(head,now).matches("ObsidianTV-log_[0-9_-]+[.]txt"));
        if(args.length>0){
            String old=Files.readString(Path.of(args[0]));
            System.out.println("Existing format preview "+LogExport.name(old,now));
            System.out.print(LogSummary.summary(old));
        }
        System.out.println("PASS: first and last detailed entries only, single entry, year boundary, older dates, stack lines and empty log.");
        Path dir=Files.createTempDirectory("obs-export");
        a.folder=dir.toFile();
        Uri uri=new Uri();
        try{
            LogExport.launch(a,full,false);
            require(a.last.name.equals(expected) && a.folder.list().length==1);
            Bundle state=new Bundle();LogExport.saveState(a,state);
            Activity recreated=new Activity();recreated.folder=a.folder;
            LogExport.restore(recreated,state);
            require(LogExport.write(recreated,uri) && recreated.resolver.out.toString("UTF-8").equals(LogSummary.withSummary(full)));
            require(a.folder.list().length==0 && !LogExport.write(recreated,uri));
            LogExport.launch(a,full,false);LogExport.result(a,3,null);require(a.folder.list().length==0);
            LogExport.launch(a,full,false);a.resolver.fail=true;require(!LogExport.write(a,uri) && a.folder.list().length==0);
            LogExport.launch(a,full,false);LogExport.clear(a);require(a.folder.list().length==0);
            System.out.println("PASS: export snapshot matches filename through picker recreation. Temporary files removed on success, cancellation, write failure or log clearing.");
        }finally{
            for(File f:a.folder.listFiles())f.delete();Files.deleteIfExists(dir);
        }
    }
}
