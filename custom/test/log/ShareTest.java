package io.github.sabopura.violatv.ui;
import android.app.*;
import android.net.Uri;
import android.content.Intent;
import java.io.*;
import java.nio.file.*;
import java.util.zip.*;

public class ShareTest {
    static void ok(boolean yes){if(!yes)throw new AssertionError();}
    static byte[] entry(String path,String text)throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        try(ZipOutputStream z=new ZipOutputStream(b)){
            z.putNextEntry(new ZipEntry(path));z.write(text.getBytes("UTF-8"));
        }
        return b.toByteArray();
    }
    public static void main(String[] args)throws Exception{
        String v=Files.readString(Path.of("VERSION")).trim();
        byte[] current=Files.readAllBytes(Path.of(args.length>0?args[0]:"ObsidianTV-"+v+".mpp"));
        ok(LogShare.matching(new ByteArrayInputStream(current)));
        for(byte[] b:new byte[][]{new byte[0],"ObsidianTV report".getBytes(),
                entry("Settings.java",""),entry("META-INF/MANIFEST.MF","\r\nName: ObsidianTV\r\nVersion: 0.1.1\r\nPatcher-Version: 2.5.0\r\n"),
                entry("META-INF/MANIFEST.MF","\r\nName: Another\r\nVersion: "+v+"\r\nPatcher-Version: 2.5.0\r\n"),
                entry("META-INF/MANIFEST.MF","x".repeat(1025))}){
            ok(!LogShare.matching(new ByteArrayInputStream(b)));
        }
        Activity a=new Activity();LogShare s=new LogShare(a,false,1);
        s.onClick(null);ok(AlertDialog.Builder.current.options.length==2);
        s.onClick(null,1);
        ok(a.last.text.contains("https://morphe.software/add-source?github=Nathaniel3890/ObsidianTV&name=ObsidianTV&app=tv.twitch.android.app"));
        ok(a.last.text.contains("32.6.0_BETA (13206001)") && a.last.text.contains("32.5.0 (3205006)"));
        ok(a.last.file==null && a.last.clip==null && a.last.flags==0 && a.last.text.contains("/tree/v"+v));
        s.onClick(null,0);ok(a.last.action.equals("android.intent.action.OPEN_DOCUMENT"));
        a.resolver.input=current;
        Uri file=new Uri();
        ok(!LogShare.result(a,3,file));ok(LogShare.result(a,a.code,null));
        file.scheme="file";
        ok(LogShare.result(a,a.code,file) && a.last.action.endsWith("OPEN_DOCUMENT"));
        file.scheme="content";a.last=null;ok(LogShare.result(a,a.code,file));
        for(int i=0;i<300 && a.last==null;i++)Thread.sleep(5);
        Intent out=a.last;
        ok(out!=null && out.file==file && out.flags==1 && out.clip.uri==file && out.text.contains("Local") && !out.text.contains("report"));
        System.out.println("PASS: sharing a matching .mpp or link, read-only single file, cancellation, no logs, other versions rejected.");
        String h="ObsidianTV report\nLog:\nDetailed log:\n";
        String d="2026-12-31 09:10:11.000 ";
        String trace=h+d+"ads.cover countdown attached\n"+d+"detailed log on continuously until stopped\n"+
            d+"ads.stitched route stream#1 1080p 60 fps · numbered live · poll 2\n"+
            d+"ads.stitched route stream#1 audio · ad segments · poll 1\n"+
            d+"ads.stitched fallback stream#1 standby waiting through ads · mobile_feed 1/3\n"+
            d+"ads.stitched fallback stream#1 standby still in ads · rotating\n"+
            d+"ads.stitched fallback stream#1 standby ready mobile_feed\n"+
            d+"ads.stitched route stream#1 480p 30 fps · ad segments · poll 4\n"+
            d+"ads.stitched route stream#1 480p 30 fps · ad cue only · poll 5\n";
        String summary=LogSummary.summary(trace);
        ok(summary.contains("attached: 0") && summary.contains("standby checks with ads: 2") &&
           summary.contains("1080p60: 1") && summary.contains("with ad segments: 1 · cue only: 1"));
        String more=trace+d+"ads.cover countdown attached\n"+d+"ads.stitched route backup player · video rendered · 1080p 60 fps\n";
        summary=LogSummary.summary(more);
        ok(summary.contains("attached: 1 · removed: 0") && summary.contains("render events: 1"));
        ok(LogSummary.withSummary(more).endsWith(more.substring(more.indexOf("Log:"))));
        ok(LogSummary.withSummary(h).equals(h));
        ok(LogSummary.summary(more+d+"detailed log duration changed · recording 30 min from now\n").contains("attached: 0"));
        System.out.println("PASS: latest recording summary separates live video, standby, cues, countdowns and render events. Restarts preserve the selected interval.");
    }
}
