package io.github.sabopura.violatv.ads;
import static io.github.sabopura.violatv.ads.StitchedAds.*;
import static io.github.sabopura.violatv.ads.Test.require;
import io.github.sabopura.violatv.core.Trace;
import java.util.concurrent.atomic.AtomicBoolean;

public final class RecoveryTest {
    static String variant(int h,String label,String codec){
        return "#EXT-X-STREAM-INF:BANDWIDTH=2000000,RESOLUTION=1920x"+h+",VIDEO=\""+label+"\",CODECS=\""+codec+"\"\nhttps://example.invalid/"+label+".m3u8\n";
    }
    static String part(int n,String title){
        return "#EXTM3U\n#EXT-X-TWITCH-LIVE-SEQUENCE:"+n+"\n#EXTINF:2,"+title+"\nsegment.ts\n";
    }
    public static void main(String[] args)throws Exception{
        master="#EXTM3U\n"+variant(1080,"chunked","avc1")+variant(160,"low","avc1")+variant(360,"wrong","hvc1");
        Stream s=new Stream();
        Rendition r=new Rendition();r.stream=s;
        r.first=90;
        r.served=99;
        media=part(100,"live");
        Ready start=Continuity.open(s,r,"site-android",clock+5000,new AtomicBoolean());
        require(start!=null && start.variant.height==1080);
        activateBackup(s,r,start);
        lastWinnerType="site-android";
        r.served=100;
        clock+=1405;
        media=part(101,"ad");low=part(101,"live");
        require(!Playlist.read(media).cleanReload(r.first));
        Ready replacement=Continuity.lost(s,r,start.backup,start.variant,clock+5000);
        require(replacement!=null && replacement.variant.height==160 && lowCalls==1);
        require(s.backup.master.like(r.variant).height==160 && s.warming.contains(start.backup));
        require(Continuity.open(s,r,"site-android",clock+5000,new AtomicBoolean()).variant.height==160);
        low=part(101,"ad");
        require(Continuity.lost(s,r,start.backup,start.variant,clock+5000)==null);
        require(s.warming.size()==1 && s.warming.contains(start.backup));
        low=part(100,"live");
        require(Continuity.bridge(start.backup,r,start.variant,clock+5000)==null);
        int calls=lowCalls;
        require(Continuity.bridge(start.backup,r,start.variant,clock+30)==null && lowCalls==calls);
        require(Continuity.bridge(new Backup("proxy",start.backup.master),r,start.variant,clock+5000)==null && lowCalls==calls);
        master+=variant(360,"low","avc1");
        require(Continuity.lower(Master.read(master),start.variant).height==360);
        fail="access";
        Continuity.open(s,r,"site-android",clock+5000,new AtomicBoolean());
        String notes=Trace.logged.toString();
        require(notes.contains("R2") && notes.contains("R5") && notes.contains("bridge selected 160p"));
        require(!notes.contains("https")&&!notes.contains("sensitive")&&!notes.contains("sample&v"));
        System.out.println("PASS: simulated 1080p loss after 1405 ms, clean 160p recovery, pin and recheck, startup rescue, stale/ad rejection, deadline, proxy isolation, log privacy.");
    }
}
