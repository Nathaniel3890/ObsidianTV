package io.github.sabopura.violatv.ads;

import java.net.*;
import java.util.concurrent.*;
import java.io.IOException;
import io.github.sabopura.violatv.core.*;
import static io.github.sabopura.violatv.ads.StitchedAds.*;
import static io.github.sabopura.violatv.ads.QualityPublic.*;
import static io.github.sabopura.violatv.ads.PublicTest.*;
import static io.github.sabopura.violatv.ads.Test.require;
import static io.github.sabopura.violatv.ads.RecoveryTest.part;

public final class DeferredTest {
    static class Slow implements Fetch {
        CountDownLatch wait=new CountDownLatch(1);
        volatile int count;
        public String get(String u,long until)throws IOException{
            if(u.contains(THOST))return part(104,"live");
            if(u.contains(HOSTS[1]))throw new Status(503);
            count++;
            try{if(!wait.await(4500,TimeUnit.MILLISECONDS))throw new SocketTimeoutException();}
            catch(InterruptedException interrupted){Thread.currentThread().interrupt();throw new SocketTimeoutException();}
            return QualityTest.H.replace("example.invalid",THOST);
        }
    }
    static void finish(Batch batch)throws Exception{
        for(Future<Ready> f:batch.jobs)f.get(1,TimeUnit.SECONDS);
        // Future.get can return just before ExecutorCompletionService enqueues the
        // completed task. Occupy all workers of the fixed test pool once, so that
        // their completion callbacks have run before simulating the next poll.
        int workers=POOL.getCorePoolSize();
        CyclicBarrier done=new CyclicBarrier(workers+1);
        for(int i=0;i<workers;i++)POOL.submit(()->done.await(2,TimeUnit.SECONDS));
        done.await(2,TimeUnit.SECONDS);
    }
    static class Recovering implements Fetch {
        int media;
        public String get(String url,long deadline)throws IOException{
            if(url.contains(THOST)){media++;return part(101,media==1?"ad":"live");}
            if(url.contains(HOSTS[0]))return QualityTest.H.replace("example.invalid",THOST);
            throw new UnknownHostException("private mock url");
        }
    }
    public static void main(String[] args)throws Exception{try{run();}finally{POOL.shutdownNow();}}
    static void run()throws Exception{
        Settings.server=OPTION;
        PlaylistProxy.active=true;
        Rendition r=init();Slow slow=new Slow();
        require(search(r,ADS,slow)==null);
        Batch batch=r.stream.rotation.batch;require(batch!=null && !batch.stopped);
        clock+=2400;
        slow.wait.countDown();finish(batch);
        r.served=102;
        Ready result=search(r,Playlist.read(part(103,"ad")),slow);
        require(result!=null && result.playlist.last()==104 && slow.count==1 && result.variant.fps>59);
        require(r.stream.rotation.batch==null && Trace.logged.toString().contains("background"));
        System.out.println("PASS: 1080p60 result arrives after 2400 simulated ms. Late playlist is revalidated against the next position without another public lookup.");
        r=init();slow=new Slow();
        require(search(r,ADS,slow)==null);batch=r.stream.rotation.batch;
        clock+=3200;slow.wait.countDown();finish(batch);
        r.served=104;
        require(search(r,Playlist.read(part(105,"ad")),slow)==null && r.stream.backup==null);
        require(r.stream.rotation.held.size()==1);
        r=init();slow=new Slow();require(search(r,ADS,slow)==null);
        batch=r.stream.rotation.batch;
        PlaylistProxy.active=false;prepare(r.stream);slow.wait.countDown();
        require(batch.stopped && r.stream.rotation==null && r.stream.backup==null);
        PlaylistProxy.active=true;
        System.out.println("PASS: expired video position and proxy opt-out cannot promote a pending result.");
        r=init();Recovering recovery=new Recovering();
        require(search(r,ADS,recovery)==null);clock+=NEXT;
        require(search(r,ADS,recovery)==null);clock+=NEXT;
        result=search(r,ADS,recovery);
        require(result!=null && result.backup.key.equals("public:0") && recovery.media==2);
        String txt=Trace.logged.toString();
        require(txt.contains("master HTTP 503") && txt.contains("master DNS failure") && !txt.contains("private mock"));
        require(why(new SocketTimeoutException()).equals("timeout"));
        require(why(new javax.net.ssl.SSLException("private")).equals("TLS failure"));
        require(why(new ConnectException()).equals("connect failure"));
        require(remaining(clock+BUDGET)==4500 && remaining(clock+480)==480 && remaining(clock-100)==0 && QualityPublic.class.getDeclaredField("FAST").getLong(null)==1450);
        System.out.println("PASS: 4.5 s read allowance for public replies within the existing batch deadline. Initial wait unchanged and expired requests rejected.");
        require(why(new Status(302)).equals("HTTP 302"));
        System.out.println("PASS: previously ad-bearing Twitch media recovered in place. HTTP, DNS, timeout, TLS and connect diagnostics omit private data.");
    }
}
