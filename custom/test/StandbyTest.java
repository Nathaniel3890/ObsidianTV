package io.github.sabopura.violatv.ads;

import static io.github.sabopura.violatv.ads.StitchedAds.*;
import static io.github.sabopura.violatv.ads.Test.require;
import static io.github.sabopura.violatv.ads.RecoveryTest.part;
import io.github.sabopura.violatv.core.Trace;
import java.util.concurrent.*;

public final class StandbyTest {
    static void play(Rendition r,int n){
        QualityStandby.live(r,Playlist.read(part(n,"live")));
        r.served=n;
    }
    static Rendition stage()throws Exception{
        Rendition r=ReserveTest.init();Stream s=r.stream;
        STREAMS.put("test",s);master=QualityTest.H+QualityTest.L;media=part(111,"live");
        int count=standbyTokens.get();
        for(int i=101;i<=110;i++){play(r,i);clock+=2000;}
        require(standbyTokens.get()==count && s.standby.task==null);
        play(r,111);
        s.standby.task.get(1500,TimeUnit.MILLISECONDS);
        clock+=2000;play(r,112);
        require(s.standby.feed!=null && s.standby.feed.type.equals("mobile_feed"));
        require(s.backup==null && standbyTokens.get()==count+1 && s.standby.task==null);
        return r;
    }
    public static void main(String[] args)throws Exception{
        try{run();}finally{POOL.shutdownNow();}
    }
    static void run()throws Exception{
        Rendition r=stage();Stream s=r.stream;
        Backup old=new Backup("site-ps4",Master.read(master));
        s.backup=old;
        require(QualityReserve.take(r)==null && s.standby.feed!=null);
        clock+=5945;r.served=115;media=part(116,"live");
        Ready ready=Continuity.lost(s,r,old,old.master.like(r.variant),clock+4500);
        require(ready!=null && s.backup==ready.backup && ready.backup.type.equals("mobile_feed"));
        require(ready.playlist.last()==116 && ready.variant.height==1080 && ready.variant.fps>59);
        require(s.standby==null && s.warming.contains(old) && lowCalls==0);
        System.out.println("PASS: previously selected 1080p60 feed lost 5.945 s into a simulated break. Prepared direct session re-checked at sequence 116 before a lower track.");
        r=stage();media=part(113,"ad");require(QualityReserve.take(r)==null);
        r=stage();media=part(112,"live");require(QualityReserve.take(r)==null);
        r=stage();media=part(113,"live").replace("TWITCH-LIVE","MEDIA");require(QualityReserve.take(r)==null);
        r=stage();media=part(113,"live");clock+=49000;require(QualityReserve.take(r)==null);
        r=stage();media=part(113,"live");Support.excepted=true;require(QualityReserve.take(r)==null);Support.excepted=false;
        r=stage();media=part(113,"live");STREAMS.put("test",new Stream());require(QualityReserve.take(r)==null);
        r=stage();media=part(113,"live");PlaylistProxy.active=true;require(QualityReserve.take(r)==null);PlaylistProxy.active=false;
        r=stage();media=part(113,"live");ready=QualityReserve.take(r);require(ready!=null && ready.playlist.last()==113);
        r=stage();s=r.stream;int tokens=standbyTokens.get();media=part(126,"live");
        for(int i=113;i<=126;i++){clock+=2000;play(r,i);}
        s.standby.task.get(1500,TimeUnit.MILLISECONDS);
        play(r,127);require(s.standby.feed!=null && tokens==standbyTokens.get());
        clock+=15000;play(r,128);
        require(s.standby.feed==null && s.standby.task==null);
        s.opened="proxy";play(r,129);require(s.standby==null);
        s.opened=s.master;r.variant=Master.read(QualityTest.L).like(r.variant);play(r,130);
        require(s.standby==null && !Trace.logged.toString().contains("https://"));
        System.out.println("PASS: standby rejects ads, old and unnumbered video, expired or replaced players, supported channels and disabled paths. No extra tokens on refresh.");
    }
}
