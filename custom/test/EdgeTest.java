package io.github.sabopura.violatv.ads;
import static io.github.sabopura.violatv.ads.StitchedAds.*;
import static io.github.sabopura.violatv.ads.Test.require;
import static io.github.sabopura.violatv.ads.QualityEdge.*;
import io.github.sabopura.violatv.core.Trace;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class EdgeTest {
    static final String stamp="2026-12-20T00:10:52.000Z";
    static final String HEAD="#EXTM3U\n#EXT-X-MEDIA-SEQUENCE:29\n#EXT-X-TWITCH-LIVE-SEQUENCE:101\n";
    static final String LIVE=CueTest.stamp+CueTest.line("live");
    static final String CUE="#EXT-X-DATERANGE:ID=\"stitched-ad-01\",CLASS=\"twitch-stitched-ad\",START-DATE=\""+stamp+"\",DURATION=30\n";
    static final String SOURCE="#EXT-X-DATERANGE:ID=\"source-01\",CLASS=\"twitch-stream-source\",START-DATE=\""+stamp+"\",X-TV-TWITCH-STREAM-SOURCE=\"Amazon|1\"\n";
    static final String HINT=PREFETCH+"https://video.example.invalid/segment/2?data=private\n";
    static final String WARNING=HEAD+CUE+SOURCE+LIVE+HINT;
    static final String AD="#EXT-X-PROGRAM-DATE-TIME:"+stamp+"\n"+CueTest.line("Amazon|1");
    public static void main(String[] args)throws Exception{
        Rendition r=ReserveTest.init();
        require(played(r,WARNING).equals(HEAD+LIVE));
        require(r.edge!=null && received.last()==101 && received.segments.size()==1);
        require(played(r,WARNING).equals(HEAD+LIVE));
        String follow=played(r,HEAD+LIVE+AD);
        require(follow.contains(CUE) && follow.contains(SOURCE) && received.adAfter(101));
        require(!Playlist.hasStitchedAdCue(received.segments.get(0)) && Playlist.hasStitchedAdCue(received.segments.get(1)));
        require(received.serve(102,new TreeSet<Long>(),new TreeSet<Long>(),false,false).contains(CUE));
        require(played(r,HEAD+LIVE+AD).equals(follow));
        require(played(r,HEAD+CUE+SOURCE+LIVE+AD)==null && received.adAfter(101));
        require(played(r,HEAD+LIVE+AD.replace("52.000","59.000"))==null);
        require(played(ReserveTest.init(),HEAD+LIVE+AD)==null);
        mockOutput="other-session-output";
        require(played(r,HEAD+LIVE+AD).equals(mockOutput));
        mockOutput=null;
        clock+=LIFETIME;
        require(played(r,HEAD+LIVE+AD)==null && r.edge==null);
        System.out.println("PASS: future notice held on verified live video, matching primary cue restored on repeated ad polls, native cue and replacement take precedence. Stale or unrelated cues stay isolated.");
        require(played(r,WARNING.replace("52.000","51.000"))==null);
        require(played(r,WARNING.replace("52.000","invalid"))==null);
        require(played(r,WARNING.replace(CueTest.stamp,""))==null);
        require(played(r,WARNING.replace("#EXTINF","#EXT-X-GAP\n#EXTINF"))==null);
        require(played(r,WARNING.replace("TWITCH-LIVE","MEDIA"))==null);
        require(played(r,WARNING+"#EXT-X-ENDLIST\n")==null);
        require(played(r,WARNING.replace(",live",",Amazon|1"))==null);
        require(played(r,HEAD+LIVE+HINT)==null);
        require(played(r,HEAD+LIVE+HINT.replace("private","/ads/"))==null);
        require(played(r,HEAD+LIVE+HINT.replace("segment/","stitched/")).equals(HEAD+LIVE));
        enabled=false;require(played(r,WARNING)==null);enabled=true;
        Support.excepted=true;require(played(r,WARNING)==null);Support.excepted=false;
        r.variant=new Master.Variant("","audio_only",0,0,"");
        require(played(r,WARNING)==null && r.edge==null);
        System.out.println("PASS: ordinary prefetch, current ads, untimed or incomplete video, audio, opt-out and supported channels keep original behavior. Recognize an ad in a prefetch path only.");
        r=ReserveTest.init();
        Playlist p=Playlist.read(HEAD+LIVE+HINT+"#COMMENT\n");
        Backup b=new Backup("site-ps4",Master.read(QualityTest.H));
        Ready chosen=new Ready(b,r.variant,p);r.stream.backup=b;
        Quality.follow(r,chosen);
        String served=p.serve(101,new TreeSet<Long>(),r.liveCues,true,true);
        require(!served.contains(PREFETCH) && served.contains(LIVE) && served.contains("#COMMENT"));
        require(!Trace.logged.toString().contains("private") && !Trace.logged.toString().contains("https://"));
        System.out.println("PASS: replacement excludes unclassified Twitch prefetch while keeping the published segment, timeline and unrelated tags. No URL or query in diagnostics.");
        int count=0, ads=0;
        Path dir=Paths.get("obs/extensions/extension/src/test/resources/stitched/preroll");
        for(String label:new String[]{"site","feed"}){
            r=ReserveTest.init();
            for(int i=0;i<30;i++){
                String file=String.format(Locale.ROOT,"%03d-%s.m3u8",i,label);
                String raw=new String(Files.readAllBytes(dir.resolve(file)),StandardCharsets.UTF_8);
                require(played(r,raw)==null);
                if(received.hasAd())ads++;
                count++;
            }
        }
        require(count==60 && ads>0 && ads<60);
        System.out.println("PASS: all 60 archived upstream playlist snapshots pass unedited to the original selector. This includes "+ads+" snapshots with ad segments.");
    }
}
