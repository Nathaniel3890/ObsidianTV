package io.github.sabopura.violatv.core;
import android.content.Context;
import android.os.SystemClock;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.lang.reflect.Field;
public final class ClockTest {
    static void require(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        long t=1789999999999L,up=15000;
        for(int m:new int[]{30,60,180,360}){
            long span=m*60000L;
            LogWindow w=LogWindow.start(m,t,up);
            require(w.left(t,up)==span && w.left(t+span-1,up+span-1)==1);
            require(w.left(t+span,up+span)==0 && w.left(t+100,up+span)==0);
            require(w.left(t-60001,up+1)==0);
            LogWindow resumed=LogWindow.load(m,w.until,t+12345,300);
            require(resumed.left(t+12345,300)==span-12345);
            require(LogWindow.load(m,w.until,t+span,0).until==0);
        }
        require(LogWindow.load(30,Long.MAX_VALUE,t,up).until==0);
        require(LogWindow.load(0,0,t,up).left(t,up)==0);
        require(LogWindow.load(400,Long.MAX_VALUE,t,up).until==0);
        System.out.println("PASS: all four deadlines, last millisecond, sleep, clock rollback, process recreation and invalid deadlines.");
        Context c=new Context();
        Path temp=Files.createTempDirectory("obs-duration-test");
        File log=temp.resolve("log.txt").toFile();
        Field f=Trace.class.getDeclaredField("file");f.setAccessible(true);f.set(null,log);
        try{
            Trace.attach(c);
            require(!Trace.on() && Trace.empty() && Trace.selection()==0);
            require(Trace.labels(false).length==5 && Trace.labels(true).length==5);
            require(!Trace.select(c,5) && !Trace.select(c,-1));
            for(int i=0;i<4;i++){
                Trace.select(c,i);
                int m=LogWindow.LENGTHS[i];
                require(!Trace.on() && Trace.selection()==i);
                Trace.start(c);
                require(Trace.on() && Trace.minutesLeft()==m);
                require(Trace.started(false).contains(Trace.selected(false)));
                long deadline=(Long)c.data.get("trace_until");
                Trace.attach(c);
                require(Trace.minutesLeft()==m && c.data.get("trace_until").equals(deadline));
                SystemClock.tick+=m*60000L+1;
                require(!Trace.on() && Trace.minutesLeft()==0 && !c.data.containsKey("trace_until"));
                Trace.attach(c);require(!Trace.on() && Trace.selection()==i);
            }
            System.out.println("PASS: real recording methods with fake Android storage, persisted choice, timed sessions expire, restart never resets an active deadline.");
            Trace.select(c,4);require(!Trace.on());
            Trace.start(c);SystemClock.tick+=8640000000L;
            require(Trace.minutesLeft()==-1 && Trace.on() && Trace.nextUpdate()==0);
            Trace.attach(c);require(Trace.on() && Trace.selection()==4 && Trace.detail(false).contains("continuously"));
            Trace.stop(c);Trace.attach(c);require(!Trace.on() && Trace.selection()==4);
            Trace.start(c);
            require(Trace.select(c,2) && Trace.minutesLeft()==180);
            long deadline=(Long)c.data.get("trace_until");
            require(!Trace.select(c,2) && c.data.get("trace_until").equals(deadline));
            require(Trace.select(c,4) && Trace.on() && Trace.minutesLeft()==-1);
            Trace.stop(c);
            String text=String.join("\n",Trace.lines());
            require(text.contains("detailed log on for 6 hours") && text.contains("continuously until stopped") &&
                 text.contains("duration changed") && text.contains("detailed log off") && text.matches("(?s)^[0-9]{4}-[0-9]{2}-[0-9]{2} .*"));
            System.out.println("PASS: continuous across simulated 100 days and app restart, explicit stop, active duration changes, existing entries retained, timestamps include year.");
            c.data.clear();c.data.put("trace_until",System.currentTimeMillis()+300000L);
            Trace.attach(c);require(Trace.minutesLeft()==5 && Trace.selection()==0);
            c.data.put("obsidian_trace_minutes","wrong type");Trace.attach(c);
            require(!Trace.on() && Trace.selection()==0);
            Trace.clear();require(Trace.empty());
            System.out.println("PASS: an old 30-minute session keeps its remaining time. Corrupt preferences turn recording off. Clear removes detailed entries.");
            byte[] block=new byte[1024];Arrays.fill(block,(byte)'x');block[1023]='\n';
            try(FileOutputStream out=new FileOutputStream(log)){for(int i=0;i<4096;i++)out.write(block);}
            Trace.append(log,"saved end");
            require(log.length()<=2097152 && log.length()>2095000);
            require(Trace.lines().get(Trace.lines().size()-1).equals("saved end"));
            System.out.println("PASS: the 4 MiB limit rotates to the newest 2 MiB on a line boundary.");
        }finally{log.delete();Files.deleteIfExists(temp);}
    }
}
