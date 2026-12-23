package io.github.sabopura.violatv.ads;
import io.github.sabopura.violatv.core.Settings;
import io.github.sabopura.violatv.core.Trace;
import static io.github.sabopura.violatv.ads.QualityPublic.*;
import static io.github.sabopura.violatv.ads.PublicTest.*;
import static io.github.sabopura.violatv.ads.StitchedAds.*;
import static io.github.sabopura.violatv.ads.Test.require;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.*;

public final class HandoffTest {
    static class Replay implements Fetch {
        final Set<Integer> calls=Collections.synchronizedSet(new HashSet<Integer>());
        public String get(String url,long until)throws IOException{
            if(url.contains(THOST))return RecoveryTest.part(101,url.endsWith("clean")?"live":"ad");
            for(int i=0;i<HOSTS.length;i++){
                if(!url.equals(endpoint(i,"test")))continue;
                calls.add(i+1);
                if(i==1)throw new SocketTimeoutException();
                if(i==0 || i==2)return QualityTest.H.replace("example.invalid",THOST).trim()+(i==2?"?clean":"")+"\n";
            }
            throw new Status(503);
        }
    }
    static Rendition registered(){
        Rendition r=init();STREAMS.put("test",r.stream);
        return r;
    }
    public static void main(String[] args)throws Exception{
        try{run();}finally{POOL.shutdownNow();}
    }
    static void run(){
        Settings.server=OPTION;PlaylistProxy.active=true;
        Replay net=new Replay();
        Rendition a=registered();
        require(search(a,ADS,net)==null && net.calls.equals(new HashSet<>(Arrays.asList(1,2))));
        require(a.stream.rotation.held.size()==1);
        Rendition b=registered();
        clock+=900;
        require(search(b,ADS,net)==null && net.calls.size()==2 && b.stream.rotation.held.isEmpty());
        clock+=11400;
        Ready ready=search(b,ADS,net);
        require(net.calls.contains(3) && ready!=null && ready.backup.key.equals("public:2"));
        require(ready.variant.height==1080 && ready.variant.fps>59 && b.stream.backup==ready.backup && a.stream.backup==null);
        require(Trace.logged.toString().contains("public list resumes at #3"));
        require(!Trace.logged.toString().contains("https://") && !Trace.logged.toString().contains("secret"));
        System.out.println("PASS: simulated ad-bearing #1 and timeout #2 followed by same-channel reload. Next pair recovers 1080p60 from mock #3 with no URL, result or session handoff.");
        Rendition other=init();other.stream.channel="other";
        STREAMS.put("other",other.stream);
        require(begin(other.stream).offset==0);
        clear(a.stream);clear(b.stream);
        require(begin(registered().stream).offset==0);
        a=registered();
        Mock all=new Mock();
        search(a,ADS,all);
        clock+=NEXT;
        b=registered();
        all=new Mock();
        for(int i=0;i<22;i++){search(b,ADS,all);clock+=NEXT;}
        require(all.count==13 && all.hosts.size()==13 && b.stream.rotation.offset==2);
        clock+=HANDOFF;
        require(begin(registered().stream).offset==0);
        System.out.println("PASS: expiry, clean reset, channel isolation, next-batch spacing, list wraparound and 13 different hosts per rotation.");
    }
}
