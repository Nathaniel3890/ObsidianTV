package io.github.sabopura.violatv.ads;
import io.github.sabopura.violatv.core.Settings;
import io.github.sabopura.violatv.core.Trace;
import static io.github.sabopura.violatv.ads.Test.require;
import static io.github.sabopura.violatv.ads.StitchedAds.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.Locale;

public final class RouteTest {
    static final String LOGIN="test_login";
    static final String PREFIX="https://test01.playlist.ttvnw.net/v1/playlist/";
    static final String VIDEO=PREFIX+"video.m3u8?opaque=private&part=abc";
    static final String AUDIO=PREFIX+"audio.m3u8";
    static final String LIST="#EXTM3U\n"+QualityTest.H.replace("https://example.invalid/1080p60.m3u8",VIDEO)
             +"#EXT-X-STREAM-INF:BANDWIDTH=96000,VIDEO=\"audio_only\",CODECS=\"mp4a.40.2\"\n"+AUDIO+"\n";
    static final Object a=new Object(), b=new Object(), mediaA=new Object(), mediaB=new Object();
    static void check(Object owner,Object media,String channel){
        QualityRoute.inspect(owner,media,channel);
    }
    static void link(String list){
        Support.path=list;
        check(a,mediaA,LOGIN); clock+=2000; check(a,mediaA,LOGIN);
    }
    static void clear(){
        QualityRoute.reset(); RENDITIONS.clear(); STREAMS.clear();
        Support.excepted=false; enabled=true; PlaylistProxy.active=false; Support.login=null;
        Settings.server=QualityPublic.OPTION;
    }
    static String alias(String target){return target+"&_HLS_msn=201&_HLS_part=1&_HLS_skip=YES";}
    public static void main(String[] args)throws Exception{
        try{run();}finally{POOL.shutdownNow();}
    }
    static void run()throws Exception{
        clear();
        Support.path=LIST;
        check(a,mediaA,LOGIN);
        require(QualityRoute.request(VIDEO)==null);
        check(a,mediaA,LOGIN);require(QualityRoute.find(VIDEO)==null);
        clock+=2000;check(a,mediaA,LOGIN.toUpperCase(Locale.ROOT));
        Rendition v=QualityRoute.request(VIDEO), audio=QualityRoute.request(AUDIO);
        require(v!=null && audio!=null && v.stream!=audio.stream && QualityTracks.audio(audio.variant));
        require(v.variant.height==1080 && v.variant.fps>59 && v.stream.channel.equals(LOGIN));
        require(RENDITIONS.isEmpty() && STREAMS.isEmpty() && QualityRoute.current(LOGIN)==v.stream);
        require(QualityStandby.permitted(v.stream) && QualityRefresh.request(LOGIN));
        require(QualityRoute.request(alias(VIDEO))==v && QualityRoute.request(VIDEO)==v);
        require(QualityRoute.request(alias(VIDEO).replace("private","other"))==null);
        require(QualityRoute.request(alias(VIDEO)+"&unknown=x")==null);
        require(QualityRoute.request(alias(VIDEO).replace("msn=201","msn=bad"))==null);
        require(QualityRoute.request(alias(VIDEO).replace("test01","test02"))==null);
        require(QualityRoute.request(VIDEO+"&_HLS_skip=NO")==null);
        require(QualityRoute.request(VIDEO.replace("video.m3u8","video"))==null);
        require(standbyTokens.get()==0);
        System.out.println("PASS: two stable visible-player observations link a previously unseen inline master without network requests. Audio isolated and HD controls retained. Only known HLS delivery directives can differ.");
        String ads=RecoveryTest.part(108,"Amazon|1");
        QualityEdge.played(v,ads);
        require(received.adAfter(107));
        master=QualityTest.H;media=RecoveryTest.part(108,"live");v.first=97;v.served=107;
        Ready ok=Continuity.open(v.stream,v,"site-ps4",clock+2000,new AtomicBoolean());
        require(ok!=null && ok.variant.height==1080 && ok.variant.fps>59);
        activateBackup(v.stream,v,ok);require(Quality.follow(v,ok)==ok);
        require(Quality.status(LOGIN).contains("1080p"));
        QualityRoute.covered(mediaA);
        String record=Trace.logged.toString();
        require(record.contains("inline tracks linked 2") && record.contains("ad segments") &&
                record.contains("break · inline list · on screen") && record.contains("last poll"));
        require(!record.contains(LOGIN) && !record.contains("private") && !record.contains("https://") &&
                !record.contains("test01") && !record.contains("_HLS_"));
        System.out.println("PASS: linked ad-bearing media handed to the selector, simulated 1080p60 direct candidate ready. Break and poll diagnostics omit channel, URL and query data.");
        PlaylistProxy.active=true;
        require(QualityPublic.allowed(v.stream));
        QualityRoute.loading(mediaB);require(QualityRoute.find(VIDEO)==v);
        QualityRoute.loading(mediaA);require(QualityRoute.find(VIDEO)==null && !QualityPublic.allowed(v.stream));
        link(LIST);
        check(b,mediaB,"other");require(QualityRoute.find(VIDEO)==null);
        link(LIST);Support.excepted=true;require(QualityRoute.find(VIDEO)==null);
        Support.excepted=false;enabled=false;require(QualityRoute.find(VIDEO)==null);
        enabled=true;Settings.server="custom";require(QualityRoute.find(VIDEO)==null);
        Settings.server=QualityPublic.OPTION;link(LIST);require(QualityRoute.find(VIDEO)!=null);
        clock+=QualityRoute.TTL;
        require(QualityRoute.find(VIDEO)==null && QualityRoute.current(LOGIN)==null);
        link(LIST);Profiles.forget(LOGIN);require(QualityRoute.find(VIDEO)==null);
        link(LIST);check(null,null,null);require(QualityRoute.find(VIDEO)==null);
        System.out.println("PASS: unrelated loads do not erase the active mapping. Load of this player, stream switch, supported channel, disabled replacement, custom proxy, expiry, full refresh and detach prevent stale lookups.");
        clear();
        for(String bad:new String[]{LIST.replace("https://","http://"),LIST.replace("test01.","user@test01."),
                LIST.replace(".net/",".net.attacker.invalid/"),LIST.replace(".net/",".net:443/"),
                LIST.replace("/playlist/","/segment/"),LIST.replace("audio.m3u8","audio.m3u8#frag"),
                LIST+"#EXT-X-ENDLIST\n",LIST+"#EXT-X-PLAYLIST-TYPE:VOD\n",LIST+LIST,ads}){
            QualityRoute.reset();link(bad);require(QualityRoute.active()==null);
        }
        link(LIST.replace("test01.playlist","video-weaver.ab1.hls").replace("video.m3u8","opaque"));
        String alternate=VIDEO.replace("test01.playlist","video-weaver.ab1.hls").replace("video.m3u8","opaque");
        require(QualityRoute.request(alternate)!=null && !QualityPublic.twitch(alternate));
        System.out.println("PASS: reject unsafe hosts and schemes, non-playlists, duplicates and VOD. Support a listed extensionless native HLS track without widening public proxy trust.");
        clear();
        Rendition existing=ReserveTest.init(); existing.stream.channel="different";
        RENDITIONS.put(VIDEO,existing);link(LIST);
        require(QualityRoute.find(VIDEO)==existing && QualityRoute.find(AUDIO)==null && QualityRoute.active()==null);
        existing.stream.channel=LOGIN;
        QualityRoute.reset();link(LIST);
        require(QualityRoute.find(VIDEO)==existing && QualityRoute.active().stream==existing.stream);
        QualityRoute.master(existing.stream,Master.read(LIST));
        QualityRoute.reset();require(QualityRoute.request(alias(VIDEO))==existing);
        require(QualityRoute.find(AUDIO)==null);
        System.out.println("PASS: original exact bindings have priority, conflicting channels never join, and missing tracks can use the same confirmed master.");
    }
}
