package io.github.sabopura.violatv.ads;
import static io.github.sabopura.violatv.ads.StitchedAds.*;
import static io.github.sabopura.violatv.ads.Test.require;
import static io.github.sabopura.violatv.ads.StandbyTest.play;
import static io.github.sabopura.violatv.ads.RecoveryTest.part;
import io.github.sabopura.violatv.core.Trace;
import java.util.concurrent.TimeUnit;

public final class PendingTest {
    static final String PREROLL=part(1,"ad").replace("TWITCH-LIVE","MEDIA");
    static Rendition stage(String video)throws Exception{
        Rendition r=ReserveTest.init();
        STREAMS.put("test",r.stream);master=QualityTest.H;media=video;
        for(int i=101;i<=111;i++){play(r,i);clock+=2000;}
        r.stream.standby.task.get(1,TimeUnit.SECONDS);
        play(r,112);
        return r;
    }
    static void step(Rendition r,int n,String reply)throws Exception{
        media=reply;
        for(int i=n-13;i<=n;i++){clock+=2000;play(r,i);}
        r.stream.standby.task.get(1,TimeUnit.SECONDS);
        clock+=2000;play(r,n+1);
    }
    public static void main(String[] args)throws Exception{
        try{run();}finally{POOL.shutdownNow();}
    }
    static void run()throws Exception{
        Rendition r=stage(PREROLL);
        QualityStandby q=r.stream.standby;
        require(q.feed!=null && q.adSamples==1 && r.stream.backup==null);
        int previous=standbyTokens.get();
        Backup saved=q.feed;
        step(r,126,part(125,"ad")+"#EXTINF:2,live\nnext.ts\n");
        require(q.feed==saved && q.adSamples==0 && standbyTokens.get()==previous);
        media=part(128,"live");
        Ready recovered=QualityReserve.take(r);
        require(recovered!=null && recovered.backup==saved && recovered.variant.height==1080 && recovered.variant.fps>59);
        require(recovered.playlist.last()==128 && !recovered.playlist.hasAd());
        System.out.println("PASS: preroll on standby, same master rechecked after 30 seconds and revalidated at break. Only current 1080p60 media is selected.");
        r=stage(PREROLL);
        require(QualityReserve.take(r)==null && r.stream.backup==null);
        r=stage(PREROLL);media=part(113,"live");
        require(QualityReserve.take(r)!=null);
        r=stage(PREROLL);media=part(113,"");
        require(QualityReserve.take(r)==null);
        r=stage(PREROLL);media=part(113,"live").replace("#EXTINF","#EXT-X-GAP\n#EXTINF");
        require(QualityReserve.take(r)==null);
        r=stage(PREROLL);media=part(113,"live");Support.excepted=true;
        require(QualityReserve.take(r)==null);Support.excepted=false;
        r=stage(PREROLL);q=r.stream.standby;
        step(r,126,PREROLL);require(q.adSamples==2 && q.feed!=null);
        step(r,141,PREROLL);require(q.feed==null && q.adSamples==0);
        step(r,156,part(156,"live"));
        require(q.feed!=null && q.feed.type.equals("site-ps4"));
        require(Trace.logged.toString().contains("standby waiting through ads") && !Trace.logged.toString().contains("https://"));
        System.out.println("PASS: early recovery on the break itself. Reject still-ad, unknown, gapped and excluded media. Rotate after three ad samples without opening a new master each poll.");
    }
}
