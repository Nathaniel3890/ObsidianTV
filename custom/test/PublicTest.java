package io.github.sabopura.violatv.ads;
import java.util.*;
import java.io.IOException;
import io.github.sabopura.violatv.core.Trace;
import io.github.sabopura.violatv.core.Settings;
import static io.github.sabopura.violatv.ads.StitchedAds.*;
import static io.github.sabopura.violatv.ads.QualityPublic.*;
import static io.github.sabopura.violatv.ads.Test.require;
import static io.github.sabopura.violatv.ads.RecoveryTest.part;

public final class PublicTest {
    static final String THOST="video-weaver.fake01.playlist.ttvnw.net";
    static final Playlist ADS=Playlist.read(part(101,"ad"));
    static final Playlist LIVE=Playlist.read(part(101,"live"));
    static class Mock implements Fetch {
        final Set<String> hosts=Collections.synchronizedSet(new HashSet<String>());
        int count,mediaCount;
        volatile String reply="ad";
        public String get(String url,long until)throws IOException{
            if(url.startsWith("https://"+THOST+"/")){
                synchronized(this){mediaCount++;}
                if(reply.equals("both") && url.endsWith("1080p60.m3u8"))
                    try{Thread.sleep(60);}catch(InterruptedException e){throw new IOException();}
                if(reply.equals("stale"))return part(100,"live");
                if(reply.equals("ended"))return part(101,"live")+"#EXT-X-ENDLIST\n";
                if(reply.equals("unnumbered"))return part(101,"live").replace("TWITCH-LIVE","MEDIA");
                return part(101,reply.equals("ad")?"ad":"live");
            }
            synchronized(this){count++;}
            boolean seen=false;
            for(int i=0;i<HOSTS.length;i++)if(url.equals(endpoint(i,"test"))){seen=true;hosts.add(HOSTS[i]);}
            if(!seen || url.contains("secret") || url.contains("token="))throw new AssertionError(url);
            if(reply.equals("drop")){PlaylistProxy.active=false;return "";}
            if(reply.equals("offline"))throw new IOException("mock secret server error");
            if(reply.equals("unsafe"))return QualityTest.H;
            String m=reply.equals("both") && url.contains(HOSTS[0])?QualityTest.L:QualityTest.H;
            return m.replace("example.invalid",THOST);
        }
    }
    static Rendition init(){
        Rendition r=ReserveTest.init();r.stream.master="https://example.invalid?token=secret";
        return r;
    }
    public static void main(String[] args)throws Exception{
        try{run();}finally{POOL.shutdownNow();}
    }
    static void run(){
        String[][] rows=new String[31][];
        rows[30]=new String[]{"one","custom"};
        keys(rows);require(rows[30][1].equals("custom") && rows[30][2].equals(OPTION));
        english(rows);japanese(rows);
        require(rows[30][3].equals("Public backups · ads only") && rows[30].length==5);
        require(groups(new int[7]).length==hosts(new String[7]).length && groups(new int[7])[14]==104);
        require(englishInfo(new String[7]).length==japaneseInfo(new String[7]).length);
        require(new HashSet<>(Arrays.asList(HOSTS)).size()==13);
        require(twitch("https://"+THOST+"/index.m3u8?abc=ok"));
        for(String url:new String[]{"http://"+THOST+"/x","https://"+THOST+".example.com/x",
                "https://evilplaylist.ttvnw.net/foo","https://a@"+THOST+"/foo","https://"+THOST+":9443/f",
                "https://127.0.0.1/test","foo","https://example.com/?x="+THOST})require(!twitch(url));
        Mock net=new Mock();Rendition r=init();
        Settings.server=OPTION;PlaylistProxy.active=false;
        require(search(r,ADS,net)==null);PlaylistProxy.active=true;
        for(String key:new String[]{"custom","luminous_asia","perfprod_north_america",""}){
            Settings.server=key;require(search(r,ADS,net)==null);
        }
        Settings.server=OPTION;Support.excepted=true;
        require(search(r,ADS,net)==null);Support.excepted=false;
        enabled=false;require(search(r,ADS,net)==null);enabled=true;
        require(search(r,LIVE,net)==null);
        require(search(r,Playlist.read(part(80,"ad")),net)==null);
        require(search(r,Playlist.read(part(101,"ad")+"#EXT-X-ENDLIST\n"),net)==null);
        r.stream.channel="test?token=secret";require(search(r,ADS,net)==null);
        r=init();r.variant=new Master.Variant("","audio_only",0,0,"");require(search(r,ADS,net)==null);
        r=init();
        Ready direct=new Ready(new Backup("site",Master.read(QualityTest.H)),r.variant,LIVE);
        require(after(r,ADS,direct)==direct && net.count==0 && r.stream.rotation==null);
        require(Continuity.candidates(r.stream,0,6).size()==15 && Continuity.candidates(r.stream,6,15).isEmpty());
        System.out.println("PASS: explicit opt-in, existing server choices, live, direct success, disabled, supported, ended, old ad, audio and invalid channels avoid the public pool.");
        for(int i=0;i<22;i++){
            int prev=net.count;
            require(search(r,ADS,net)==null);
            int first=net.count,mediaFirst=net.mediaCount;
            require(first-prev<=2 && first==net.hosts.size());
            require(search(r,ADS,net)==null);
            require(net.count==first && net.mediaCount==mediaFirst);
            clock+=NEXT;
        }
        require(net.hosts.size()==13 && net.mediaCount==23 && search(r,ADS,net)==null && net.count==13);
        require(r.stream.rotation.held.isEmpty());
        QualityStandby.live(r,LIVE);
        require(r.stream.rotation==null);
        for(String reason:new String[]{"offline","unsafe","ended","unnumbered","stale","drop"}){
            net=new Mock();net.reply=reason;r=init();require(search(r,ADS,net)==null && r.stream.backup==null);
            if(reason.equals("unsafe")||reason.equals("offline")||reason.equals("drop"))require(net.mediaCount==0);
        }
        require(!PlaylistProxy.active);
        System.out.println("PASS: two servers per batch, cooldown, 13-host cap and reset. Reject redirects by configuration, unexpected media domains, stale, ad-bearing, ended and unnumbered playlists.");
        PlaylistProxy.active=true;
        r=init();net=new Mock();net.reply="both";
        Ready ok=search(r,ADS,net);
        require(ok!=null && ok.variant.height==1080 && ok.variant.fps>59 && ok.backup.type.equals("proxy"));
        require(ok.backup==r.stream.backup && ok.playlist.last()==101 && ok.backup.key.startsWith("public:"));
        require(Quality.follow(r,ok)==ok);
        require(Trace.logged.toString().contains("public selected 1080p 60 fps"));
        require(!Trace.logged.toString().contains("https://") && !Trace.logged.toString().contains("secret"));
        Settings.server="custom";prepare(r.stream);require(r.stream.backup==null);
        Settings.server=OPTION;r.stream.backup=new Backup("proxy","proxy:custom",Master.read(QualityTest.H));
        r.stream.warming.add(r.stream.backup);prepare(r.stream);require(r.stream.backup==null && r.stream.warming.isEmpty());
        r.stream.backup=ok.backup;PlaylistProxy.active=false;prepare(r.stream);require(r.stream.backup==null);
        System.out.println("PASS: simulated public 1080p60 wins over earlier 360p. No primary URL or account data in requests or trace. Leaving public mode drops its cached feed.");
    }
}
