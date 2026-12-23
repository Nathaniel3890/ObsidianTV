package io.github.sabopura.violatv.ads;

import java.util.*;
import io.github.sabopura.violatv.core.Trace;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static io.github.sabopura.violatv.ads.StitchedAds.*;

/** ObsidianTV 0.1.11. Select a verified playlist without replacing the Twitch player. */
public final class Quality {
    private static final long GRACE=300, INTERVAL=4500, PROBE=2600;
    static final class Search {
        Future<Ready> task;
        Backup source;
        Rendition target;
        long next, expires;
        int index;
        String info;
        long at;
        void stop(){
            if(task!=null)task.cancel(true);
            task=null; source=null; target=null;
        }
    }
    static final class Attempt implements Callable<Ready> {
        final Stream s;
        final Rendition r;
        final String key;
        final long until;
        final AtomicBoolean closed;
        final boolean background;
        Attempt(Stream s,Rendition r,String key,long until,AtomicBoolean closed,boolean background){
            this.s=s; this.r=r; this.key=key; this.until=until;
            this.closed=closed; this.background=background;
        }
        public Ready call(){
            return Continuity.probe(s,r,key,until,closed,background);
        }
    }
    static String format(Master.Variant v){
        String size=v.height>0?v.height+"p":"audio_only".equals(v.video)?"audio":"unknown";
        return size+(v.fps>0?" "+Math.round(v.fps)+" fps":"");
    }
    static boolean complete(Master.Variant target,Master.Variant v){
        if(target.height==0)return true;
        if(v.height!=target.height)return false;
        if(target.width>0 && v.width>0 && v.width<target.width)return false;
        return target.fps>0 ? v.fps+0.5f>=target.fps : v.fps>=59;
    }
    static boolean improves(Master.Variant target,Master.Variant v,Master.Variant current){
        return Master.eligible(target,v) && v.height<=target.height &&
            (v.height>current.height || (v.height==current.height &&
              (v.width<=0 || v.width>=current.width) && (v.fps+0.5f>=current.fps) &&
              (v.fps>current.fps+0.5f || (current.width>0 && v.width>current.width))));
    }

    /** Only the coordinator commits the result. A preview can no longer close the race. */
    public static Ready choose(Stream s,Rendition r,List<String> types,long until,boolean[] skipped){
        if(types.isEmpty())return null;
        if((!PlaylistProxy.on() || QualityPublic.picked()) && QualityRefresh.defer(s,r)){
            Continuity.trace(QualityReserve.tag(s),"duplicate low-resolution search deferred");
            return null;
        }
        types=QualityRetry.plan(s,r,types);
        AtomicBoolean closed=new AtomicBoolean();
        ExecutorCompletionService<Ready> completions=new ExecutorCompletionService<>(POOL);
        List<Future<Ready>> jobs=new ArrayList<>();
        Ready best=null;
        int next=0, running=0;
        long stop=until, hedge=0;
        try {
            while(running>0 || next<types.size()){
                long t=now();
                if(t>=stop || Thread.currentThread().isInterrupted())break;
                while(next<types.size() && running<4 && t>=hedge){
                    Attempt job=new Attempt(s,r,types.get(next),until,closed,false);
                    try {
                        jobs.add(completions.submit(job));
                        running++;
                        if(next++==0 && types.size()>1)hedge=t+80;
                    } catch(RejectedExecutionException busy){
                        if(running>0){hedge=stop;break;}
                        if(best!=null)break;
                        Ready inline=job.call();
                        next++;
                        if(inline!=null)best=inline;
                        break;
                    }
                }
                if(running==0){if(best!=null)break;continue;}
                long wake=running<4 && next<types.size()?Math.min(hedge,stop):stop;
                Future<Ready> done=completions.poll(Math.max(0,wake-now()),TimeUnit.MILLISECONDS);
                if(done==null)continue;
                running--; hedge=0;
                Ready result;
                try {result=done.get();}
                catch(ExecutionException failed){
                    if(failed.getCause() instanceof Error)throw (Error)failed.getCause();
                    continue;
                }
                if(result==null)continue;
                if(best==null)stop=Math.min(until,now()+GRACE);
                if(best==null || Master.better(r.variant,result.variant,best.variant))best=result;
                if(complete(r.variant,best.variant))break;
            }
        } catch(InterruptedException cancelled){
            Thread.currentThread().interrupt();
        } finally {
            synchronized(closed){closed.set(true);}
            for(Future<Ready> job:jobs)job.cancel(true);
        }
        if(Thread.currentThread().isInterrupted() || (best==null && now()>=until)){
            skipped[0]=true;
            return null;
        }
        if(best==null)return null;
        return activateBackup(s,r,best);
    }

    /** One opportunistic check per stream at a time. Never wait on an unfinished
     * task during a live reload. Only the player thread may promote the result. */
    public static Ready follow(Rendition r,Ready current){
        QualityRefresh.seen(r);
        Stream s=r.stream;
        synchronized(s){
            if(current==null){
                if(s.quality!=null)s.quality.stop();
                s.quality=null;
                QualityReserve.schedule(r);
                return null;
            }
            QualityReserve.clear(s);
            if(s.backup!=current.backup){
                QualityEdge.backup(r,current.playlist);
                return current;
            }
            if(s.quality==null)s.quality=new Search();
            Search q=s.quality;
            if(q.task!=null && (q.source!=current.backup || q.target!=r || now()>=q.expires))q.stop();
            if(!"proxy".equals(current.backup.type) && r.variant.height>0 &&
                    !complete(r.variant,current.variant) && !Thread.currentThread().isInterrupted()){
                if(q.task!=null && q.task.isDone()){
                    Ready better=null;
                    try {better=q.task.get();}
                    catch(InterruptedException cancelled){Thread.currentThread().interrupt();}
                    catch(ExecutionException|CancellationException ignored){}
                    q.stop();
                    if(better!=null && improves(r.variant,better.variant,current.variant) &&
                            better.playlist.cleanAfter(r.first,r.served) &&
                            better.playlist.last()>r.served && better.playlist.last()>=current.playlist.last()){
                        current=activateBackup(s,r,better);
                    }
                }
                if(q.task==null && now()>=q.next && !complete(r.variant,current.variant)
                        && !Thread.currentThread().isInterrupted()){
                    String[] order=Profiles.order();
                    String type=order[q.index++ % 6];
                    if(type.equals(current.backup.type))type=order[q.index++ % 6];
                    q.next=now()+INTERVAL;
                    q.expires=now()+PROBE+1500;
                    q.source=current.backup;
                    q.target=r;
                    try {
                        q.task=POOL.submit(new Attempt(s,r,type,now()+PROBE,new AtomicBoolean(),true));
                    }catch(RejectedExecutionException busy){q.stop();}
                }
            }else q.stop();
            QualityGate.offer(r,current.variant,current.playlist,"proxy".equals(current.backup.type));
            QualityEdge.backup(r,current.playlist);
            String info="Target "+format(r.variant)+" · "+current.backup.type+" "+format(current.variant);
            if(!info.equals(q.info))Continuity.trace("selected",info+" · "+QualityReserve.tag(s));
            q.info=info;
            q.at=now();
            return current;
        }
    }
    public static void end(Rendition r){
        QualityRefresh.ended(r);
        QualityRetry.clear(r.stream);
        QualityGate.clear(r.stream);
        Stream s=r.stream;
        synchronized(s){
            s.audioMiss=null;
            if(s.quality!=null || s.reserve!=null)Continuity.trace(QualityReserve.tag(s),"replacement path ended");
            QualityReserve.clear(s);
            if(s.quality!=null)s.quality.stop();
            s.quality=null;
        }
    }
    // View attachment is a different event from muting or selecting a playlist.
    public static void attached(){if(Trace.on())Trace.note(56,"countdown attached");}
    public static void detached(){if(Trace.on())Trace.note(56,"countdown removed");}
    public static String status(String channel){
        if(channel!=null){
            Stream s=QualityRoute.current(channel.toLowerCase(Locale.ROOT));
            if(s!=null)synchronized(s){
                Search q=s.quality;
                if(q!=null && now()-q.at<10000 && q.info!=null)return "Playlist · "+q.info;
            }
        }
        return "No recent backup quality for this stream";
    }
}
