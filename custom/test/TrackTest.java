package io.github.sabopura.violatv.ads;
import static io.github.sabopura.violatv.ads.StitchedAds.*;
import static io.github.sabopura.violatv.ads.Test.require;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.*;
public final class TrackTest {
    public static void main(String[] args){
        String a="#EXT-X-STREAM-INF:BANDWIDTH=95000,CODECS=\"mp4a.40.2\"\nhttps://example.invalid/a.m3u8\n";
        Master.Variant audio=new Master.Variant("","audio_only",0,96000,"");
        Master merged=Master.read(QualityTest.H+a);
        Master.Variant explicit=merged.like(audio);
        require(explicit!=null && explicit.url.endsWith("a.m3u8") && explicit.height==0);
        require(Master.read(a.replace("mp4a.40.2","avc1.123456,mp4a.40.2")).like(audio)==null);
        require(Master.read(a.replace("BANDWIDTH","RESOLUTION=1920x1080,BANDWIDTH")).like(audio)==null);
        Stream s=new Stream();
        Rendition v=QualityTracks.create(s,merged.variants.get(0));
        Rendition a1=QualityTracks.create(s,audio);
        require(a1.stream!=s && v.stream==s && s.channel.equals(a1.stream.channel));
        s.backup=new Backup("site-ps4",merged);
        s.reserve=new QualityReserve();
        s.rotation=new QualityPublic.Rotation();
        s.standby=new QualityStandby();
        s.restUntil=clock+8000;
        s.warming.add(s.backup);
        s.quality=new Quality.Search();
        master=QualityTest.H;
        int initial=standbyTokens.get();
        for(int i=0;i<11;i++){
            List<String> keys=Continuity.candidates(a1.stream,0,6);
            for(String k:keys)require(Continuity.open(a1.stream,a1,k,clock+5000,new AtomicBoolean())==null);
            require(Continuity.candidates(a1.stream,0,6).isEmpty());
            require(Continuity.candidates(v.stream,0,6).size()==15);
            Quality.follow(a1,null);clock+=11500;
        }
        int actual=standbyTokens.get()-initial;
        require(actual==45);
        Quality.end(a1);
        require(Continuity.candidates(a1.stream,0,6).size()==15);
        require(s.quality!=null && s.backup!=null && s.reserve!=null && s.standby!=null && s.rotation!=null);
        require(s.warming.size()==1 && s.restUntil!=0);
        require(QualityTracks.create(s,merged.variants.get(0)).stream==s);
        System.out.println("PASS: separate audio and video state, standalone AAC with no VIDEO label, mixed-codec exclusions. Video stays eligible during 11 missing-audio rounds (45 simulated opens, previously 165).");
    }
}
