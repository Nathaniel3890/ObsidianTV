package io.github.sabopura.violatv.ads;

import static io.github.sabopura.violatv.ads.StitchedAds.*;
import io.github.sabopura.violatv.core.Settings;
import java.net.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;

/** Only entered from the detected-ad branch, after direct replacement has failed.
 * Public hosts receive a channel name, never the viewer's original HLS URL. */
public final class QualityPublic {
    static final String OPTION="public_ads_only";
    static final int SERVER=30, GROUP=104;
    // Public playlist endpoints listed in XtraPlus 1.4.26-tv. No remote configuration.
    // First eight are additional to the five original presets.
    static final String[] HOSTS={
        "eu2.luminous.dev","lb-eu2.cdn-perfprod.com",
        "twitch-al.nadeko.net","lb-eu3.cdn-perfprod.com",
        "eu3.luminous.dev","lb-eu4.cdn-perfprod.com",
        "lb-sa.cdn-perfprod.com","lb-eu5.cdn-perfprod.com",
        "eu.luminous.dev","lb-eu.cdn-perfprod.com",
        "lb-na.cdn-perfprod.com","as.luminous.dev","lb-as.cdn-perfprod.com"
    };
    static final int EXTRA=8;
    static final long BUDGET=5200, NEXT=4500, FAST=1450, MAX_AGE=3500;
    static void add(String[][] rows,String text){
        String[] row=rows[SERVER];
        String[] bigger=Arrays.copyOf(row,row.length+1);
        bigger[row.length]=text;
        rows[SERVER]=bigger;
    }
    // Invoked while the registry is being built. No Settings calls here.
    public static void keys(String[][] rows){add(rows,OPTION);}
    public static void english(String[][] rows){add(rows,"Public backups · ads only");}
    public static void japanese(String[][] rows){add(rows,"公開の予備プロキシ（広告中のみ）");}
    public static int[] groups(int[] src){
        int[] a=Arrays.copyOf(src,src.length+EXTRA);
        Arrays.fill(a,src.length,a.length,GROUP);
        return a;
    }
    public static String[] hosts(String[] src){
        String[] a=Arrays.copyOf(src,src.length+EXTRA);
        System.arraycopy(HOSTS,0,a,src.length,EXTRA);
        return a;
    }
    public static String[] englishInfo(String[] src){return info(src,"Public backups only. A proxy can see your IP and channel during an ad break.");}
    public static String[] japaneseInfo(String[] src){return info(src,"公開の予備プロキシ選択時のみ。広告中にIPアドレスとチャンネル名が相手に伝わります。");}
    static String[] info(String[] src,String text){
        String[] a=Arrays.copyOf(src,src.length+EXTRA);
        Arrays.fill(a,src.length,a.length,text);
        return a;
    }
    public static boolean picked(){return OPTION.equals(Settings.choice(SERVER));}
    static boolean allowed(Stream s){
        return !Thread.currentThread().isInterrupted() && QualityRoute.permitted(s) && picked() && PlaylistProxy.on() && on()
                && s.channel!=null && s.channel.matches("[a-zA-Z0-9_]{1,64}") && !Support.watches(s.channel);
    }
    // A new master may immediately follow a failed pair. Only the list
    // position and pace can follow it. Never hand off URLs, jobs or results.
    static final long HANDOFF=30000;
    static final class Position {
        final int index;
        final long when;
        Position(int index,long when){this.index=index;this.when=when;}
    }
    static final WeakHashMap<Stream,Position> positions=new WeakHashMap<>();
    static Rotation begin(Stream s){
        Rotation state=new Rotation();
        if(QualityRoute.current(s.channel.toLowerCase(Locale.ROOT))!=s)return state;
        long t=now(), latest=t-HANDOFF;
        synchronized(positions){
            for(Map.Entry<Stream,Position> e:positions.entrySet()){
                Stream before=e.getKey();
                Position p=e.getValue();
                if(before==null || before==s || p.when<=latest || !s.channel.equalsIgnoreCase(before.channel))continue;
                state.offset=p.index;state.earliest=p.when+NEXT;
                latest=p.when;
            }
        }
        if(state.offset>0)Continuity.trace(QualityReserve.tag(s),"public list resumes at #"+(state.offset+1));
        return state;
    }
    static void save(Stream s,Rotation state){
        if(QualityRoute.current(s.channel.toLowerCase(Locale.ROOT))!=s)return;
        synchronized(s){
            if(s.rotation!=state || state.closed || !allowed(s))return;
            synchronized(positions){
                positions.put(s,new Position(state.index(),now()));
            }
        }
    }
    static final class Rotation {
        int next,offset;
        int index(){return (offset+next)%HOSTS.length;}
        long earliest;
        boolean busy;
        volatile boolean closed;
        volatile Batch batch;
        // Only Twitch-hosted media URLs are retained. No more public requests for that host.
        final ArrayList<Watch> held=new ArrayList<>();
        int lastRevisit=-1;
        synchronized void offer(Watch w){
            if(closed || w==null || w.expires<=now() || w.checks>=5 || held.size()>=2)return;
            for(Watch other:held)if(other.index==w.index)return;
            held.add(w);
        }
        synchronized Watch revisit(){
            if(next<HOSTS.length && (next==lastRevisit || next<4 || (next-lastRevisit<4 && lastRevisit>=0)))return null;
            while(!held.isEmpty()){
                Watch w=held.remove(0);
                if(w.expires>now() && w.checks<5){
                    lastRevisit=next;w.checks++;return w;
                }
            }
            return null;
        }
        void cancel(){
            Batch b=batch;
            if(b!=null)b.stop();
            batch=null;
        }
    }
    static final class Watch {
        final int index;
        final Backup source;
        final long expires=now()+90000;
        int checks;
        Watch(int i,Backup source){index=i;this.source=source;}
    }
    static final class Batch {
        final long until=now()+BUDGET;
        final ExecutorCompletionService<Ready> queue=new ExecutorCompletionService<>(POOL);
        final List<Future<Ready>> jobs=new CopyOnWriteArrayList<>();
        int consumed;
        volatile boolean stopped;
        boolean start(Probe task){
            if(stopped)return false;
            try{
                Future<Ready> f=queue.submit(task);
                jobs.add(f);
                if(stopped)f.cancel(true);
                return true;
            }catch(RejectedExecutionException busy){return false;}
        }
        void stop(){
            stopped=true;
            for(Future<Ready> job:jobs)job.cancel(true);
        }
    }
    static void clear(Stream s){
        synchronized(s){
            if(s.rotation!=null){s.rotation.closed=true;s.rotation.cancel();}
            s.rotation=null;
            synchronized(positions){positions.remove(s);}
        }
    }
    // Do not reuse a cached public session under a different proxy selection or vice versa.
    static void prepare(Stream s){
        boolean pool=picked(), enabled=PlaylistProxy.on();
        if(!pool || !enabled)clear(s);
        Backup b=s.backup;
        if(b!=null && "proxy".equals(b.type) && (!enabled || pool!=b.key.startsWith("public:")))s.backup=null;
        if(pool || !enabled)synchronized(s.warming){
            for(int i=s.warming.size()-1;i>=0;i--)if("proxy".equals(s.warming.get(i).type))s.warming.remove(i);
        }
    }
    static boolean twitch(String raw){
        try{
            URI uri=new URI(raw);
            if(!"https".equals(uri.getScheme()) || uri.getHost()==null || uri.getRawUserInfo()!=null
                    || uri.getPort()!=-1 || uri.getRawFragment()!=null)return false;
            String host=uri.getHost().toLowerCase(Locale.ROOT);
            return host.equals("playlist.ttvnw.net") || host.endsWith(".playlist.ttvnw.net");
        }catch(Exception invalid){return false;}
    }
    static String endpoint(int n,String channel){
        if(!channel.matches("[a-zA-Z0-9_]{1,64}"))throw new IllegalArgumentException();
        return "https://"+HOSTS[n]+"/live/"+channel.toLowerCase(Locale.ROOT)+"?allow_source=true&allow_audio_only=true&fast_bread=true&include_unavailable=true";
    }
    interface Fetch {String get(String url,long deadline)throws IOException;}
    static final class Status extends IOException {
        private static final long serialVersionUID=1L;
        final int code;
        Status(int code){this.code=code;}
    }
    // Allow slow public masters to finish in the background. Do not extend
    // the player wait (FAST or 350 ms), batch deadline or number of servers.
    static int remaining(long until){return (int)Math.max(0,Math.min(4500,until-now()));}
    static final class Https implements Fetch {
        public String get(String url,long until)throws IOException{
            int left=remaining(until);
            if(left<=0 || Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            HttpURLConnection c=(HttpURLConnection)URI.create(url).toURL().openConnection();
            try{
                c.setInstanceFollowRedirects(false);
                c.setUseCaches(false);
                c.setConnectTimeout(Math.min(3000,left));
                c.setReadTimeout(left);
                c.setRequestProperty("Accept","application/vnd.apple.mpegurl, application/x-mpegURL, */*");
                int code=c.getResponseCode();
                if(code!=200)throw new Status(code);
                try(InputStream in=c.getInputStream()){
                    return new String(all(in,1048576,until),StandardCharsets.UTF_8);
                }
            }finally{c.disconnect();}
        }
    }
    static boolean usable(Playlist p,Rendition r){
        if(p==null || p.ended || p.segments.isEmpty() || !p.cleanAfter(r.first,r.served)
                || p.last()<=r.served)return false;
        return QualityCue.latestLive(p);
    }
    static String why(Exception e){
        if(e instanceof Status)return "HTTP "+((Status)e).code;
        if(e instanceof UnknownHostException)return "DNS failure";
        if(e instanceof javax.net.ssl.SSLException)return "TLS failure";
        if(e instanceof InterruptedIOException)return "timeout";
        if(e instanceof ConnectException)return "connect failure";
        if(e instanceof IOException)return "I/O failure";
        return "invalid response";
    }
    static final class Probe implements Callable<Ready> {
        final Rendition r;
        final Rotation state;
        final int index;
        final Batch batch;
        final Fetch fetch;
        final Watch previous;
        Probe(Rendition r,Rotation state,int i,Batch b,Fetch f,Watch previous){
            this.r=r;this.state=state;index=i;batch=b;fetch=f;this.previous=previous;
        }
        boolean valid(){return !batch.stopped && !state.closed && now()<batch.until && allowed(r.stream);}
        public Ready call(){
            if(!valid())return null;
            String outcome="deadline", stage="master";
            long began=now();
            Watch watch=previous;
            try{
                if(watch==null){
                    String body=fetch.get(endpoint(index,r.stream.channel),batch.until);
                    if(!valid())return null;
                    Master m=Master.read(body);
                    if(m.variants.isEmpty()){outcome="empty or invalid master";return null;}
                    for(int i=m.variants.size()-1;i>=0;i--)if(!twitch(m.variants.get(i).url))m.variants.remove(i);
                    if(m.variants.isEmpty()){outcome="untrusted media host";return null;}
                    watch=new Watch(index,new Backup("proxy","public:"+index,m));
                }
                Master.Variant v=watch.source.master.like(r.variant);
                if(v==null || v.height<=0 || !twitch(v.url)){outcome="no compatible video";return null;}
                if(!valid())return null;
                stage="media";
                Playlist p=Playlist.read(fetch.get(v.url,batch.until));
                if(!valid())return null;
                if(!usable(p,r)){
                    if(!p.hasAd())QualityGate.offer(r,v,p,true);
                    outcome=p.hasAd()?"ads":"no advancing video";
                    if(!p.ended && !p.segments.isEmpty())state.offer(watch);
                    return null;
                }
                outcome="ready "+Quality.format(v);
                return new Ready(watch.source,v,p);
            }catch(Exception failure){
                outcome=why(failure);
                if(watch!=null && valid() && failure instanceof InterruptedIOException)state.offer(watch);
                return null;
            }finally{
                if(!state.closed && !batch.stopped && !Thread.currentThread().isInterrupted())
                    Continuity.trace(QualityReserve.tag(r.stream),(previous==null?"public #":"media recheck #")+
                            (index+1)+" "+stage+" "+outcome+" · "+(now()-began)+" ms");
            }
        }
    }
    public static Ready after(Rendition r,Playlist own,Ready direct){
        if(direct!=null){
            synchronized(r.stream){
                if(r.stream.rotation!=null)r.stream.rotation.cancel();
            }
            return direct;
        }
        if(!picked())return null;
        return search(r,own,new Https());
    }
    // A batch is never consumed by two simultaneous HLS loads. Do not hold
    // the stream lock through network operations or the short first wait.
    static Ready search(Rendition r,Playlist own,Fetch fetch){
        Stream s=r.stream;
        if(own==null || own.ended || !own.adAfter(r.served) || r.variant.height<=0 || s.backup!=null || !allowed(s))return null;
        Rotation state;
        synchronized(s){
            if(s.rotation==null)s.rotation=begin(s);
            state=s.rotation;
            if(state.closed || state.busy)return null;
            state.busy=true;
        }
        try{
            Batch b=state.batch;
            if(b!=null && (b.stopped || now()>=b.until+MAX_AGE)){
                state.cancel();b=null;
            }
            if(b!=null){
                Ready late=collect(r,own,state,b,0);
                if(late!=null || state.batch!=null)return late;
            }
            if(state.closed || now()<state.earliest || s.backup!=null || !allowed(s))return null;
            Watch revisit=state.revisit();
            if(revisit==null && state.next>=HOSTS.length)return null;
            b=new Batch();
            state.batch=b;
            if(state.closed){state.cancel();return null;}
            if(revisit!=null && !b.start(new Probe(r,state,revisit.index,b,fetch,revisit)))state.offer(revisit);
            while(state.next<HOSTS.length && b.jobs.size()<2){
                if(!b.start(new Probe(r,state,state.index(),b,fetch,null)))break;
                state.next++;
            }
            if(b.jobs.isEmpty()){state.cancel();return null;}
            state.earliest=now()+NEXT;
            save(s,state);
            return collect(r,own,state,b,state.next<=2?FAST:350);
        }finally{
            synchronized(s){state.busy=false;}
        }
    }
    static Ready collect(Rendition r,Playlist own,Rotation state,Batch b,long wait){
        Stream s=r.stream;
        long until=Math.min(now()+wait,b.until);
        Ready best=null;
        try{
            while(!state.closed && !b.stopped && b.consumed<b.jobs.size()){
                long left=until-now();
                Future<Ready> job=left>0?b.queue.poll(left,TimeUnit.MILLISECONDS):b.queue.poll();
                if(job==null)break;
                b.consumed++;
                Ready x;
                try{x=job.get();}catch(ExecutionException|CancellationException failed){continue;}
                if(x==null || x.backup.master.like(r.variant)!=x.variant)continue;
                if(!usable(x.playlist,r)){
                    // A once-clean response may be behind the current playhead by the next poll.
                    for(int i=0;i<HOSTS.length;i++)if(x.backup.key.equals("public:"+i)){
                        state.offer(new Watch(i,x.backup));break;
                    }
                    continue;
                }
                if(best==null || Master.better(r.variant,x.variant,best.variant))best=x;
                if(Quality.complete(r.variant,best.variant))break;
                until=Math.min(until,now()+240);
            }
        }catch(InterruptedException stopNow){
            Thread.currentThread().interrupt();
            state.cancel();return null;
        }
        // Leave unfinished lookups alive for later polls, never restart a public request.
        if(best==null){
            if(b.consumed==b.jobs.size() || now()>=b.until){
                if(!b.stopped && !state.closed && b.consumed<b.jobs.size())
                    Continuity.trace(QualityReserve.tag(s),"public batch deadline");
                state.cancel();
            }
            return null;
        }
        if(state.closed || b.stopped || !allowed(s))return null;
        synchronized(s){
            if(s.rotation!=state || state.batch!=b || s.backup!=null || !own.adAfter(r.served) ||
                    !usable(best.playlist,r))return null;
            state.cancel();
            Continuity.trace(QualityReserve.tag(s),"public selected "+Quality.format(best.variant)+(wait==0?" · background":""));
            return activateBackup(s,r,best);
        }
    }
}
