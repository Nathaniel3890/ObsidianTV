package io.github.sabopura.violatv.ads;
import java.util.*;
import java.util.concurrent.*;
import static io.github.sabopura.violatv.ads.StitchedAds.*;
import static io.github.sabopura.violatv.ads.Test.require;

public final class QualityTest {
    static String line(String name,int width,int height,int bw,String fps,String codec){
        return "#EXT-X-STREAM-INF:BANDWIDTH="+bw+",RESOLUTION="+width+"x"+height+",VIDEO=\""+name+"\",CODECS=\""+codec+"\""+
            (fps==null?"":",FRAME-RATE="+fps)+"\nhttps://example.invalid/"+name+".m3u8\n";
    }
    static String H=line("1080p60",1920,1080,6000000,"59.94","avc1");
    static String M=line("1080p30",1920,1080,6300000,"30","avc1");
    static String L=line("chunked",640,360,500000,"30","avc1");
    static String B=line("720p60",1280,720,3500000,null,"avc1");
    static Ready race(Rendition r,int ms,String...types){
        return Quality.choose(r.stream,r,Arrays.asList(types),now()+ms,new boolean[1]);
    }
    public static void main(String[] args)throws Exception{
        try{run();}finally{POOL.shutdownNow();}
    }
    static void run()throws Exception{
        Stream s=new Stream(); Rendition r=new Rendition(); r.stream=s;
        STREAMS.put("test",s);
        Master.Variant t=r.variant;
        require(Master.read(L+H).like(t).height==1080);
        require(Master.read(M+H).like(t).fps>59);
        require(Master.read(H+M).like(t).fps>59);
        require(Master.read(H+M).like(Master.read(M).like(t)).fps==30);
        require(Master.read(B+H).like(Master.read(B).like(t)).height==720);
        require(Master.read(B).like(t).fps==60);
        String wrong=line("chunked",1920,1080,9000000,"60","hvc1");
        String portrait=line("chunked",608,1080,8000000,"60","avc1");
        String audio="#EXT-X-STREAM-INF:BANDWIDTH=120000,VIDEO=\"audio_only\"\nhttps://example.invalid/audio.m3u8\n";
        require(Master.read(wrong+portrait+audio+B).like(t).height==720);
        require(Master.read(wrong+portrait+audio).like(t)==null);
        require(Master.read(audio+B).like(new Master.Variant("","audio_only",0,0,"")).height==0);
        require(Continuity.lower(Master.read(B+L),t).height==720);
        System.out.println("PASS: 1080p over misleading chunked label, 59.94 over higher-bitrate 30, 30 fps and 720p targets, audio, portrait, codec exclusions.");
        Master ladder=Master.read(H+B+line("low",640,360,600000,"30","avc1"));
        Backup b=new Backup("site-android",ladder);
        media=RecoveryTest.part(111,"live");low=RecoveryTest.part(111,"live");
        require(Continuity.bridge(b,r,ladder.like(t),now()+650).variant.height==720 && lowCalls==0);
        media=RecoveryTest.part(111,"ad");
        require(Continuity.bridge(b,r,ladder.like(t),now()+650).variant.height==360 && lowCalls==1);
        low=media;require(Continuity.bridge(b,r,ladder.like(t),now()+650)==null);
        System.out.println("PASS: HD bridge first, 360p after rejected 720p, no bridge when both carry ads.");
        realtime=true; media=RecoveryTest.part(111,"live");
        r.variant=Master.read(H).like(t); r.first=90;r.served=110;
        masters.put("autoplay",L); masters.put("mobile_feed",H);masters.put("site",M);
        masters.put("site-android",H);masters.put("frontpage",B);
        delays.put("mobile_feed",95);
        Ready full=race(r,1200,"autoplay","mobile_feed");
        require(full!=null && full.variant.height==1080 && full.variant.fps>59);
        require(race(r,1200,"site","mobile_feed").variant.fps>59);
        delays.put("mobile_feed",1050);
        long t0=now();
        Ready bridge=race(r,2000,"autoplay","mobile_feed");
        long spent=now()-t0;
        require(bridge.variant.height==360 && spent>=250 && spent<850);
        System.out.println("PASS: 95 ms HD arrival wins over 360p and 30 fps. Slow HD preserves 360p after "+spent+" ms.");
        require(race(r,130,"autoplay","mobile_feed","frontpage").variant.height==720);
        require(race(r,0,"autoplay")==null);
        Thread.currentThread().interrupt();
        require(race(r,1200,"mobile_feed")==null && Thread.interrupted());
        require(race(r,1200,"mobile_feed","site-android").variant.height==1080);
        delays.put("site-android",160);
        s.backup=bridge.backup;
        require(Quality.follow(r,bridge)==bridge);
        Future<Ready> job=s.quality.task;
        require(!job.isDone() && Quality.follow(r,bridge)==bridge && job==s.quality.task);
        require(Quality.status("TEST").contains("360p") && !Quality.status("other").contains("360p"));
        job.get(1400,TimeUnit.MILLISECONDS);
        Ready up=Quality.follow(r,bridge);
        require(up.variant.height==1080 && up.variant.fps>59 && s.backup==up.backup);
        require(Quality.status("test").contains("site-android 1080p 60 fps"));
        require(s.quality.task==null);
        Quality.end(r);require(s.quality==null && !Quality.status("test").contains("fps"));
        System.out.println("PASS: deadline, interruption, nonblocking upgrade to 1080p60, per-channel playlist display, cleanup.");
        s.backup=bridge.backup;
        Quality.follow(r,bridge);
        s.quality.task.get(1400,TimeUnit.MILLISECONDS);
        r.served=111;
        require(Quality.follow(r,bridge)==bridge);
        Quality.end(r);
        r.served=110;
        media=RecoveryTest.part(111,"ad");
        Quality.follow(r,bridge);
        require(s.quality.task.get(1400,TimeUnit.MILLISECONDS)==null && Quality.follow(r,bridge)==bridge);
        require(s.refused.isEmpty() && s.warming.isEmpty());
        Quality.end(r);
        media=RecoveryTest.part(111,"live");
        Quality.follow(r,bridge);
        Future<Ready> running=s.quality.task;
        Quality.end(r);
        require(running.isCancelled() && s.quality==null);
        Ready proxy=new Ready(new Backup("proxy",bridge.backup.master),bridge.variant,bridge.playlist);
        s.backup=proxy.backup;
        require(Quality.follow(r,proxy)==proxy && s.quality.task==null);
        System.out.println("PASS: stale and ad-bearing upgrade rejection, cancellation at break end, proxy isolation.");
    }
}
