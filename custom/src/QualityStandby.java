package io.github.sabopura.violatv.ads;

import static io.github.sabopura.violatv.ads.StitchedAds.*;
import java.util.Locale;
import java.util.concurrent.*;

/** One anonymous Twitch session prepared before a mid-roll. Only player playlist
 * requests drive this. No timers, public proxies, video segments or account data. */
public final class QualityStandby {
    static final long START=20000, REFRESH=30000, MAX_AGE=48000, GAP=12000;
    long lastTick, next, sampled, previous=-1;
    static final String[] TYPES={"mobile_feed","site-ps4","frontpage","embed"};
    static final int MAX_AD_SAMPLES=3;
    int attempt, adSamples;
    Backup feed;
    Future<Backup> task;
    Check check;
    static boolean permitted(Stream s){
        return !Thread.currentThread().isInterrupted() && on() &&
                (!PlaylistProxy.on() || QualityPublic.picked()) &&
                s.channel!=null && s.channel.matches("[a-zA-Z0-9_]{1,64}") &&
                s.master!=null && s.master.equals(s.opened) && !Support.watches(s.channel) &&
                QualityRoute.current(s.channel.toLowerCase(Locale.ROOT))==s;
    }
    static final class Check implements Callable<Backup> {
        final String key;
        final Backup current;
        final Rendition r;
        final long until=now()+2300;
        boolean waiting;
        String reason="unavailable";
        Check(Rendition r,Backup b,String key){this.r=r;this.current=b;this.key=key;}
        boolean valid(){return now()<until && permitted(r.stream);}
        public Backup call() throws Exception{
            if(!valid())return null;
            Backup b=current;
            if(b==null){
                reason="session unavailable";
                String[] pair=token(r.stream.channel,key,until);
                if(!valid())return null;
                reason="master unavailable";
                Master master=Master.read(fetchText(Continuity.url(r.stream.channel,key,pair),null,1048576,until,key));
                b=new Backup(key,master);
            }
            reason="no matching HD track";
            Master.Variant v=b.master.like(r.variant);
            if(!valid() || !matches(r,v))return null;
            reason="media unavailable";
            Playlist p=Playlist.read(fetchText(v.url,null,1048576,until,key));
            if(!valid() || p.ended || p.segments.isEmpty())return null;
            // A new session can still be in its own preroll. Retain only the
            // master for another check, never the media window or its numbering.
            Playlist.Segment last=p.segments.get(p.segments.size()-1);
            if(p.hasAd() && (last.ad() || !last.numbered)){
                waiting=true;
                return b;
            }
            reason="unusable timeline";
            if(!QualityCue.latestLive(p) ||
                    !p.cleanReload(r.first) || Math.abs(p.last()-r.served)>8)return null;
            return b;
        }
    }
    static boolean matches(Rendition r,Master.Variant v){
        return v!=null && v.height>=720 && Quality.complete(r.variant,v) && v.url.startsWith("https://");
    }
    void stop(){
        if(task!=null)task.cancel(true);
        task=null;
        check=null;
    }
    void collect(Stream s){
        if(task==null || !task.isDone())return;
        Backup result=null;
        try{result=task.get();}
        catch(InterruptedException stop){Thread.currentThread().interrupt();}
        catch(ExecutionException|CancellationException ignored){}
        task=null;
        if(result!=null && check.waiting){
            if(++adSamples>=MAX_AD_SAMPLES){
                Continuity.trace(QualityReserve.tag(s),"standby still in ads · rotating");
                result=null;
                adSamples=0;
            }else{
                Continuity.trace(QualityReserve.tag(s),"standby waiting through ads · "+result.type+" "+adSamples+"/"+MAX_AD_SAMPLES);
                sampled=now();
            }
        }else if(result!=null){
            if(feed==null || adSamples>0)Continuity.trace(QualityReserve.tag(s),"standby ready "+result.type);
            sampled=now();
            adSamples=0;
        }else{
            adSamples=0;
            Continuity.trace(QualityReserve.tag(s),"standby skipped · "+(check==null?"unavailable":check.reason));
        }
        feed=result;
        check=null;
    }
    static void clear(Stream s){
        if(s.standby!=null)s.standby.stop();
        s.standby=null;
    }
    /** Only called from the main-stream path, before its own served position advances. */
    public static void live(Rendition r,Playlist p){
        Stream s=r.stream;
        if(r.variant.height<=0)return;
        QualityPublic.clear(s);
        synchronized(s){
            long t=now();
            if(r.variant.height<720 || p.ended || p.hasAd() || p.segments.isEmpty() ||
                    !p.segments.get(p.segments.size()-1).numbered || !permitted(s)){
                clear(s);return;
            }
            if(s.standby!=null && t-s.standby.lastTick>GAP)clear(s);
            if(s.standby==null){
                s.standby=new QualityStandby();
                s.standby.lastTick=t;
                s.standby.next=t+START;
            }
            QualityStandby q=s.standby;
            q.collect(s);
            if(p.last()<=q.previous || p.last()<=r.served)return;
            q.previous=p.last();
            q.lastTick=t;
            if(t<q.next || q.task!=null || Thread.currentThread().isInterrupted())return;
            q.next=t+REFRESH;
            String key=q.feed!=null?q.feed.type:TYPES[q.attempt++%TYPES.length];
            Backup active=s.backup;
            if(active!=null && key.equals(active.type)){
                do{key=TYPES[q.attempt++%TYPES.length];}while(key.equals(active.type));
                q.feed=null;q.adSamples=0;
            }
            q.check=new Check(r,q.feed,key);
            try{q.task=POOL.submit(q.check);}
            catch(RejectedExecutionException busy){q.check=null;return;}
            if(q.feed==null)Continuity.trace(QualityReserve.tag(s),"preparing standby "+key);
        }
    }
    // Re-fetch before use. Never send the pre-break window to the player.
    static Ready use(Rendition r,long deadline){
        Stream s=r.stream;
        Backup b;
        synchronized(s){
            QualityStandby q=s.standby;
            if(q==null || r.variant.height<=0)return null;
            if(now()-q.lastTick>MAX_AGE || !permitted(s)){clear(s);return null;}
            q.collect(s);
            b=q.feed;
            clear(s);
            if(b==null || now()-q.sampled>MAX_AGE || (s.backup!=null && s.backup.type.equals(b.type)))return null;
        }
        long until=Math.min(deadline,now()+750);
        Master.Variant v=b.master.like(r.variant);
        if(!matches(r,v) || until-now()<100)return null;
        try{
            Playlist p=Playlist.read(fetchText(v.url,null,1048576,until,b.type));
            if(now()<until && permitted(s) && QualityPublic.usable(p,r) && p.last()-r.served<=10
                    && QualityCue.latestLive(p)){
                Continuity.trace(QualityReserve.tag(s),"standby selected "+b.type+" "+Quality.format(v));
                return new Ready(b,v,p);
            }
            Continuity.trace(QualityReserve.tag(s),p.hasAd()?"standby carried ads":"standby stale or mismatched");
        }catch(Exception unavailable){Continuity.trace(QualityReserve.tag(s),"standby unavailable");}
        return null;
    }
}
