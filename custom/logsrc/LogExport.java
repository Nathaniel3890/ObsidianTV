package io.github.sabopura.violatv.ui;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.regex.*;

/** Freeze the report before opening the system picker. Hold only a private
 * temporary file's basename across rotation or Android process recreation. */
public final class LogExport {
    private LogExport(){}
    static final int REQUEST=3;
    private static final String KEY="obsidian.pending.trace.v1";
    private static final String PREFIX="obsidian-trace-";
    private static final String MARK="\nDetailed log:\n";
    private static final Pattern DATE=Pattern.compile("(?m)^((?:[0-9]{4}-)?[0-9]{2}-[0-9]{2}) ([0-9]{2}:[0-9]{2}:[0-9]{2})\\.[0-9]{3} ");
    private static final WeakHashMap<Activity,String> pending=new WeakHashMap<>();

    static String name(String report,Date now){
        int at=report.indexOf(MARK);
        String first=null,last=null;
        if(at>=0){
            Matcher m=DATE.matcher(report).region(at+MARK.length(),report.length());
            while(m.find()){
                last=m.group(1)+"_"+m.group(2).replace(':','-');
                if(first==null)first=last;
            }
        }
        // Older entries did not record a year. Keep exactly the date they supplied.
        String range=first==null?new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss",Locale.ROOT).format(now):first+"_to_"+last;
        return "ObsidianTV-log_"+range+".txt";
    }
    private static boolean valid(String n){
        return n!=null && n.startsWith(PREFIX) && n.endsWith(".tmp") && n.matches("obsidian-trace-[a-zA-Z0-9_-]+[.]tmp");
    }
    private static File file(Activity a,String n){
        File dir=a.getCacheDir();
        return dir!=null && valid(n)?new File(dir,n):null;
    }
    private static void discard(Activity a){
        File f=file(a,pending.remove(a));
        if(f!=null)f.delete();
    }
    private static void cleanup(Activity a,boolean all){
        File dir=a.getCacheDir();
        if(dir==null)return;
        String[] names=dir.list();
        if(names==null)return;
        for(String n:names)if(valid(n)){
            File f=new File(dir,n);
            if(all || (System.currentTimeMillis()-f.lastModified()>86400000L && !pending.containsValue(n)))f.delete();
        }
    }
    public static void clear(Activity a){pending.clear();cleanup(a,true);}
    public static void saveState(Activity a,Bundle state){
        String n=pending.get(a);
        if(valid(n))state.putString(KEY,n);
    }
    public static void restore(Activity a,Bundle state){
        String n=state==null?null:state.getString(KEY);
        if(valid(n))pending.put(a,n);
    }
    public static void launch(Activity host,String report,boolean ja){
        try{
            discard(host);
            cleanup(host,false);
            File dir=host.getCacheDir();
            if(dir==null)throw new IOException();
            File tmp=File.createTempFile(PREFIX,".tmp",dir);
            pending.put(host,tmp.getName());
            try(FileOutputStream out=new FileOutputStream(tmp)){
                out.write(LogSummary.withSummary(report).getBytes(StandardCharsets.UTF_8));
            }
            Intent picker=new Intent("android.intent.action.CREATE_DOCUMENT").addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("text/plain").putExtra(Intent.EXTRA_TITLE,name(report,new Date()));
            host.startActivityForResult(picker,REQUEST);
        }catch(IOException | RuntimeException failed){
            discard(host);
            Toast.makeText(host,ja?"記録を保存できませんでした。":"Couldn’t prepare the log. Please try again.",Toast.LENGTH_SHORT).show();
        }
    }
    public static void result(Activity a,int request,Uri uri){
        if(request==REQUEST && uri==null)discard(a);
    }
    public static boolean write(Activity host,Uri target){
        File tmp=file(host,pending.remove(host));
        if(tmp==null)return false;
        try(FileInputStream in=new FileInputStream(tmp);
            OutputStream out=host.getContentResolver().openOutputStream(target,"wt")){
            if(out==null)return false;
            byte[] buf=new byte[16384];
            for(int n;(n=in.read(buf))!=-1;)out.write(buf,0,n);
            return true;
        }catch(IOException | RuntimeException failed){return false;}
        finally{tmp.delete();}
    }
}
