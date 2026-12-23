package io.github.sabopura.violatv.ads;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static io.github.sabopura.violatv.ads.StitchedAds.*;

/** Per-stream second chances for previously acquired direct playlists. No account
 * tokens or new masters here. Never hold a network lock or wait on unfinished work. */
public final class QualityReserve {
    static final String[] PREFERRED={"frontpage","site-ps4","mobile_feed","site-android","site","site-ios","site-ps5"};
    static final int CAP=6;
    static final long LIFE=60000, TICK=2200, BUDGET=1600;
    static final AtomicInteger ids=new AtomicInteger();
    static final class Slot {
        final Backup feed;
        final long expires;
        Slot(Backup b){feed=b;expires=now()+LIFE;}
    }
    static final class Check implements Callable<Ready> {
        final Slot slot;
        final Master.Variant v;
        final long until;
        Future<Ready> task;
        Check(Slot x,Master.Variant v){slot=x;this.v=v;until=Math.min(x.expires,now()+BUDGET);}
        public Ready call() throws Exception {
            if(now()>=until || Thread.currentThread().isInterrupted())return null;
            Playlist p=Playlist.read(fetchText(v.url,null,1048576,until,slot.feed.type));
            if(now()>=until || Thread.currentThread().isInterrupted())return null;
            return new Ready(slot.feed,v,p);
        }
    }
    final List<Slot> slots=new ArrayList<>();
    final List<Check> running=new ArrayList<>();
    long next;
    int polls;
    static String tag(Stream s){
        synchronized(s){
            if(s.breakTrace==0)s.breakTrace=ids.incrementAndGet();
            return "stream#"+s.breakTrace;
        }
    }
    static void keep(Stream s, Backup b){
        if(!Arrays.asList(PREFERRED).contains(b.type))return;
        synchronized(s.warming){
            for(Backup old:s.warming)if(old.key.equals(b.key))return;
        }
        synchronized(s){
            if(s.backup!=null)return;
            if(s.reserve==null)s.reserve=new QualityReserve();
            QualityReserve q=s.reserve;
            q.prune();
            for(Slot x:q.slots)if(x.feed.key.equals(b.key))return;
            if(q.slots.size()<CAP)q.slots.add(new Slot(b));
        }
    }
    void prune(){
        for(int i=slots.size()-1;i>=0;i--)if(slots.get(i).expires<=now())slots.remove(i);
    }
    static boolean held(Stream s,String type){
        synchronized(s){
            if(s.reserve==null)return false;
            s.reserve.prune();
            for(Slot x:s.reserve.slots)if(x.feed.type.equals(type))return true;
            return false;
        }
    }
    static void clear(Stream s){
        synchronized(s){
            QualityReserve q=s.reserve;
            if(q!=null){
                for(Check x:q.running)x.task.cancel(true);
                s.reserve=null;
            }
        }
    }
    // Only schedule if the primary selector returned empty. When the next
    // player poll arrives, check completed work before a new round of requests.
    static void schedule(Rendition r){
        Stream s=r.stream;
        synchronized(s){
            QualityReserve q=s.reserve;
            if(q==null || s.backup!=null || now()<q.next || Thread.currentThread().isInterrupted())return;
            q.prune();
            if(q.slots.isEmpty())return;
            q.next=now()+TICK;
            int n=q.slots.size();
            for(int i=0;i<n && q.running.size()<2;i++){
                Slot x=q.slots.remove(0);
                q.slots.add(x);
                boolean busy=false;
                for(Check c:q.running)if(c.slot==x)busy=true;
                if(busy)continue;
                Master.Variant v=x.feed.master.like(r.variant);
                if(v==null || !v.url.startsWith("https://") || v.height<=0)continue;
                Check job=new Check(x,v);
                try {
                    job.task=POOL.submit(job);
                    q.running.add(job);
                }catch(RejectedExecutionException saturated){break;}
            }
            if(++q.polls==1 || q.polls%5==0)
                Continuity.trace(tag(s),"waiting · retained "+q.slots.size()+" extra feeds · check "+q.polls);
        }
    }
    public static Ready take(Rendition r){
        Stream s=r.stream;
        QualityPublic.prepare(s);
        if(s.backup==null){
            Ready standby=QualityStandby.use(r,now()+750);
            if(standby!=null)return activateBackup(s,r,standby);
        }
        synchronized(s){
            QualityReserve q=s.reserve;
            if(q==null || s.backup!=null || Thread.currentThread().isInterrupted())return null;
            Ready best=null;
            for(int i=q.running.size()-1;i>=0;i--){
                Check c=q.running.get(i);
                if(now()>=c.slot.expires || now()>=c.until+2000){
                    c.task.cancel(true);
                    q.running.remove(i); continue;
                }
                if(!c.task.isDone())continue;
                q.running.remove(i);
                Ready x;
                try { x=c.task.get(); }
                catch(InterruptedException stop){Thread.currentThread().interrupt();return null;}
                catch(ExecutionException|CancellationException err){q.slots.remove(c.slot);continue;}
                if(x==null || x.backup.master.like(r.variant)!=x.variant || !x.playlist.cleanAfter(r.first,r.served)
                        || x.playlist.last()<=r.served)continue;
                if(best==null || Master.better(r.variant,x.variant,best.variant))best=x;
            }
            if(best==null || Thread.currentThread().isInterrupted())return null;
            clear(s);
            Continuity.trace(tag(s),"recovered on retained "+best.backup.type+" "+Quality.format(best.variant));
            return activateBackup(s,r,best);
        }
    }
}
