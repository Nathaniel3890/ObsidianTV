package io.github.sabopura.violatv.ads;
import static io.github.sabopura.violatv.ads.StitchedAds.*;
import static io.github.sabopura.violatv.ads.Test.require;
import java.util.*;
public final class CueTest {
    static String line(String title){return "#EXTINF:2.000,"+title+"\nv.ts\n";}
    static final String stamp="#EXT-X-PROGRAM-DATE-TIME:2026-12-20T00:10:50.000Z\n";
    static Playlist sample(int n,String more){return Playlist.read("#EXTM3U\n#EXT-X-MEDIA-SEQUENCE:97\n#EXT-X-TWITCH-LIVE-SEQUENCE:"+n+"\n"+more);}
    public static void main(String[] args){
        Rendition r=ReserveTest.init();epoch=11;
        Playlist p=sample(99,stamp+line("live")+line("live")+line("live"));
        QualityCue.update(r,p,true);
        require(r.liveCues.size()==1 && r.liveCues.contains(101L));
        String emitted=p.serve(99,new TreeSet<Long>(),r.liveCues,true,true);
        require(emitted.contains("source-live-101") && emitted.contains("00:10:54Z") && emitted.contains("X-TV-TWITCH-STREAM-SOURCE=\"live\""));
        QualityCue.update(r,p,true);require(r.cue.count==1);
        for(int seq=102;seq<=105;seq++){
            r.served=seq-1;
            QualityCue.update(r,sample(seq,stamp+line("live")),true);
        }
        require(r.liveCues.size()==3 && r.liveCues.contains(103L) && !r.liveCues.contains(104L));
        epoch=0;QualityCue.update(r,sample(106,stamp+line("live")),true);require(r.cue==null && r.liveCues.size()==3);
        epoch=12;QualityCue.update(r,sample(106,stamp+line("live")),true);require(r.liveCues.contains(106L));
        System.out.println("PASS: anchored HLS timestamps, at most three live markers on advancing numbered video, no duplicate marker on re-poll, stop on player confirmation and reset on new ad.");
        r=ReserveTest.init();
        for(String mid:new String[]{"#EXT-X-DISCONTINUITY\n","#EXT-X-GAP\n"}){
            QualityCue.update(r,sample(100,stamp+line("live")+mid+line("live")),true);
        }
        QualityCue.update(r,sample(100,stamp+line("ad")+line("live")),true);
        QualityCue.update(r,sample(101,stamp+line("ad")),true);
        QualityCue.update(r,sample(101,stamp+line("live")+"#EXT-X-ENDLIST\n"),true);
        QualityCue.update(r,sample(101,line("live")),true);
        QualityCue.update(r,sample(101,stamp+line("live")),false);
        QualityCue.update(r,sample(101,stamp+"#EXT-X-GAP\n"+line("live")),true);
        QualityCue.update(r,sample(100,stamp+line("live")),true);
        QualityCue.update(r,Playlist.read("#EXTM3U\n#EXT-X-MEDIA-SEQUENCE:101\n"+stamp+line("live")),true);
        require(r.liveCues.isEmpty());
        r.variant=new Master.Variant("","audio_only",0,0,"");
        QualityCue.update(r,sample(101,stamp+line("live")),true);require(r.liveCues.isEmpty());
        System.out.println("PASS: no added live marker on ads, audio, unnumbered, stale, ended or undated video. Clock inference stops at gaps, ads and discontinuities.");
    }
}
