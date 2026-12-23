package io.github.sabopura.violatv.ads;
import java.util.*;
import static io.github.sabopura.violatv.ads.StitchedAds.*;
import static io.github.sabopura.violatv.ads.Test.require;
import java.util.concurrent.atomic.AtomicBoolean;
public class PlaybackTest {
    static void code(String c){
        if(!Continuity.status().startsWith(c))throw new AssertionError(c+" got "+Continuity.status());
    }
    public static void main(String[] args)throws Exception{
        Stream s=new Stream();
        Rendition r=new Rendition();
        AtomicBoolean won=new AtomicBoolean();
        List<String> a=Continuity.candidates(s,0,6);
        require(a.get(0).equals("site-ps4") && a.indexOf("mobile_feed")<a.indexOf("autoplay")&&new HashSet<>(a).equals(new HashSet<>(Arrays.asList(Profiles.order()))));
        require(Continuity.candidates(s,6,15).isEmpty());
        PlaylistProxy.active=true;
        require(Continuity.candidates(s,0,6).size()==6&&Continuity.candidates(s,6,15).size()==9);
        PlaylistProxy.active=false;
        enabled=false;code("R0");enabled=true;code("R1");
        master="#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=500000,RESOLUTION=640x360,VIDEO=\"360p\"\nhttps://example.invalid/media.m3u8\n";
        int n=2;
        for(String f:new String[]{"access","master","media"}){
            fail=f;clock+=16000;
            require(Continuity.open(s,r,"autoplay",clock+5000,won)==null);
            code("R"+n++); require(!Continuity.status().contains("sensitive"));
        }
        clock+=16000;fail="";
        media="#EXTM3U\n#EXTINF:2,advertisement\nad.ts\n";
        require(Continuity.open(s,r,"frontpage",clock+5000,won)==null);
        code("R5");
        require(!Continuity.candidates(s,0,6).contains("frontpage") && !won.get());
        media="#EXTM3U\n#EXT-X-TWITCH-LIVE-SEQUENCE:100\n#EXTINF:2,live\nlive.ts\n";
        require(Continuity.open(s,r,"autoplay",clock+5000,won)!=null);
        require(request.contains("platform=android&")&&request.contains("sample%26v"));
        require(!won.get());won.set(true);
        require(Continuity.open(s,r,"site",clock+5000,won)==null);
        Continuity.served();code("R7");
        clock+=16000;won.set(false);
        r.first=100;r.served=100;
        media="#EXTM3U\n#EXT-X-TWITCH-LIVE-SEQUENCE:100\n#EXTINF:2,ad\nad.ts\n#EXTINF:2,live\nlive.ts\n";
        require(Continuity.open(s,r,"site",clock+5000,won)!=null);
        require(request.contains("platform=web&"));
        won.set(false);media+="#EXT-X-ENDLIST\n";
        require(Continuity.open(s,r,"site-ios",clock+5000,won)==null);
        code("R5");
        clock+=16000;
        media="#EXTM3U\n#EXT-X-TWITCH-LIVE-SEQUENCE:25\n#EXTINF:2,live\nstale.ts\n";
        require(Continuity.open(s,r,"embed",clock+5000,won)==null);code("R6");
        require(Continuity.open(s,r,"embed",clock,won)==null);
        System.out.println("PASS: startup and mid-roll fixtures, mixed/proxy orders, request platform, cancellation, deadline, expired and failed feeds, R0-R7.");
    }
}
