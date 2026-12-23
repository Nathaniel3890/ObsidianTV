package io.github.sabopura.violatv.ads;
import static io.github.sabopura.violatv.ads.StitchedAds.*;
import static io.github.sabopura.violatv.ads.Test.require;
import io.github.sabopura.violatv.core.Trace;
import java.util.concurrent.*;

public final class ReserveTest {
    static Rendition init(){
        Rendition r=new Rendition();r.stream=new Stream();
        r.first=97;r.served=100;
        r.variant=Master.read(QualityTest.H).like(r.variant);
        return r;
    }
    static void waitForTasks(Stream s)throws Exception{
        for(QualityReserve.Check c:s.reserve.running)c.task.get(1500,TimeUnit.MILLISECONDS);
    }
    public static void main(String[] args)throws Exception{
        try{run();}finally{POOL.shutdownNow();}
    }
    static void run()throws Exception{
        Rendition r=init();Stream s=r.stream;master=QualityTest.H;
        media=RecoveryTest.part(101,"ad");
        String[] keys={"site-android","site-ps4","mobile_feed","frontpage"};
        for(String key:keys){
            require(Continuity.open(s,r,key,now()+5000,new java.util.concurrent.atomic.AtomicBoolean())==null);
        }
        require(s.warming.size()==3 && s.reserve.slots.size()==1 && QualityReserve.held(s,"frontpage"));
        s.refused.clear();
        require(!Continuity.candidates(s,0,6).contains("frontpage"));
        require(Quality.follow(r,null)==null && s.reserve.running.size()==1);
        waitForTasks(s);
        require(QualityReserve.take(r)==null && s.backup==null);
        Quality.follow(r,null);require(s.reserve.running.isEmpty());
        clock+=2200;
        media=RecoveryTest.part(100,"live");
        Quality.follow(r,null);waitForTasks(s);
        require(QualityReserve.take(r)==null);
        media=RecoveryTest.part(101,"live");clock+=2200;
        Quality.follow(r,null);waitForTasks(s);
        Ready picked=QualityReserve.take(r);
        require(picked!=null && picked.variant.height==1080 && picked.variant.fps>59 && picked.backup.type.equals("frontpage"));
        require(Quality.follow(r,picked)==picked && s.reserve==null && s.backup==picked.backup);
        require(Trace.logged.toString().contains("recovered on retained frontpage 1080p 60 fps"));
        require(!Trace.logged.toString().contains("https://"));
        Quality.end(r);require(s.reserve==null && s.quality==null);
        System.out.println("PASS: three primary warm slots full, retained fourth 1080p60 feed recovered after ad and stale responses, no new session during retry.");
        r=init();s=r.stream;
        for(String key:QualityReserve.PREFERRED)QualityReserve.keep(s,new Backup(key,Master.read(master)));
        require(s.reserve.slots.size()==6);
        Quality.follow(r,null);require(s.reserve.running.size()==2);
        waitForTasks(s);clock+=3900;
        require(QualityReserve.take(r)==null && s.backup==null);
        Quality.follow(r,null);waitForTasks(s);
        r.variant=new Master.Variant("","audio_only",0,0,"");
        require(QualityReserve.take(r)==null);
        clock+=60000;
        require(!QualityReserve.held(s,"frontpage"));
        Quality.end(r);
        r=init();s=r.stream;
        QualityReserve.keep(s,new Backup("proxy",Master.read(master)));
        require(s.reserve==null);
        QualityReserve.keep(s,new Backup("site-ps4",Master.read(master)));
        Quality.follow(r,null);
        require(QualityReserve.take(init())==null);
        Quality.end(r);require(s.reserve==null && QualityReserve.take(r)==null);
        System.out.println("PASS: six-entry limit, two checks at once, expiry, changed track, separate streams, proxy exclusion, exit cleanup.");
    }
}
