package io.github.sabopura.violatv.ads;
import java.util.Arrays;
import static io.github.sabopura.violatv.ads.StitchedAds.*;
import static io.github.sabopura.violatv.ads.Test.require;
import static io.github.sabopura.violatv.ads.QualityGate.*;
import io.github.sabopura.violatv.core.Settings;
import io.github.sabopura.violatv.core.Trace;
import java.time.Instant;

public final class GateTest {
    static final String url=RouteTest.PREFIX+"other.m3u8?session=secret";
    static final Master.Variant variant=new Master.Variant(url,"chunked",1080,6000000,"avc1",1920,60);
    static final String live="#EXTM3U\n#EXT-X-MEDIA-SEQUENCE:30\n#EXT-X-TWITCH-LIVE-SEQUENCE:104\n#EXTINF:2,live\nfirst.ts\n#EXTINF:2,live\nsecond.ts\n";
    static QualityGate attach(Stream s){
        Option b=pick(s);require(b!=null && b.track==variant);
        return running=new QualityGate(s,b);
    }
    public static void main(String[] args){
        Rendition r=ReserveTest.init();
        Stream s=r.stream;
        Playlist p=Playlist.read(live);
        offer(r,variant,p,false);
        QualityGate q=attach(s);
        require(QualityRoute.request(url)==q.monitor && QualityRoute.request(url+"&_HLS_msn=36")==q.monitor);
        require(QualityRoute.request(url+"extra")==null);
        require(!q.allowPicture(true,true,true,clock));
        String raw=live+"#EXT-X-TWITCH-PREFETCH:https://example.invalid/ad.ts\n";
        require(live.equals(QualityEdge.played(q.monitor,raw)));
        require(received==null && standbyTokens.get()==0);
        require(!q.allowPicture(true,true,false,clock) && !q.allowPicture(false,true,true,clock) &&
                !q.allowPicture(true,false,true,clock) && q.allowPicture(true,true,true,clock));
        clock+=6500;
        require(!q.fresh(clock) && pick(s)==null);
        require(q.inspect(raw).equals(STOP));
        System.out.println("PASS: separate IVS route validates a fresh 1080p60 playlist, strips speculative media and requires a rendered frame, active player and muted primary. Stalled feed expires.");
        offer(r,variant,p,false);
        for(String bad:new String[]{live.replace(",live",",ad"),live.replace("first.ts","#EXT-X-GAP\nfirst.ts"),
               live.replace("104","11"),live+"#EXT-X-ENDLIST\n",live.replace("TWITCH-LIVE-SEQUENCE","NO-ANCHOR"),
               live+"#EXT-X-DATERANGE:CLASS=\"twitch-stitched-ad\"\n",live+"#EXT-X-PLAYLIST-TYPE:VOD\n","text"}){
            q=attach(s);require(q.inspect(live).equals(live));
            require(QualityEdge.played(q.monitor,bad).equals(STOP) && q.denied && !q.fresh(clock));
            require(q.inspect(live).equals(STOP));
        }
        System.out.println("PASS: ad, ambiguous cue, stale, ended, unknown, gapped and VOD responses stop the secondary decoder without launching a recursive search.");
        q=attach(s);
        require(guard(r,new byte[]{1})==null);
        require(Arrays.equals(guard(q.monitor,live.getBytes()),live.getBytes()));
        require(Arrays.equals(guard(q.monitor,new byte[]{31,(byte)139,1}),STOP.getBytes()) && q.denied);
        System.out.println("PASS: malformed backup body fails closed. Ordinary Twitch responses stay on the original code path.");
        clear(s);
        offer(r,new Master.Variant(url.replace(".ttvnw.net",".ttvnw.net.other"),"",1080,1,""),p,false);
        require(pick(s)==null);
        r.served=200;offer(r,variant,p,false);require(pick(s)==null);
        Playlist recent=Playlist.read(live.replace("second.ts","#EXT-X-PROGRAM-DATE-TIME:"+Instant.now()+"\nsecond.ts"));
        offer(r,variant,recent,false);require(pick(s)!=null);
        clear(s);r.served=100;
        PlaylistProxy.active=false;offer(r,variant,p,true);require(pick(s)==null);
        Settings.server=QualityPublic.OPTION;PlaylistProxy.active=true;
        offer(r,variant,p,true);q=attach(s);require(q.inspect(live).equals(live));
        PlaylistProxy.active=false;
        require(pick(s)==null && !q.allowPicture(true,true,true,clock));
        offer(r,variant,p,false);q=attach(s);
        Settings.rescue=false;require(pick(s)==null && q.inspect(live).equals(STOP));
        Settings.rescue=true;Support.excepted=true;require(pick(s)==null);
        require(!Trace.logged.toString().contains("secret"));
        System.out.println("PASS: secondary checks reject mismatched hosts, inactive public mode, expired offers and excluded channels. A separate timeline requires a recent live timestamp.");
    }
}
