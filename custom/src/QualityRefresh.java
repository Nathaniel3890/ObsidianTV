package io.github.sabopura.violatv.ads;

import static io.github.sabopura.violatv.ads.StitchedAds.*;
import java.util.Locale;
import java.util.WeakHashMap;

/** Protect a live session from unintentional restarts during a covered break. */
public final class QualityRefresh {
    private QualityRefresh(){}
    public static final int FULL=0, RETRY=1, WAIT=2;
    static final class State {
        long hdAt=-1, lowAt=-1, lastDemand=-1;
    }
    // Never retain an abandoned player or playlist. Main and preview players can overlap.
    private static final WeakHashMap<Stream,State> states=new WeakHashMap<>();
    static State state(Stream s){
        State v=states.get(s);
        if(v==null){v=new State();states.put(s,v);}
        return v;
    }
    static synchronized void seen(Rendition r){
        if(r.variant.height>=720)state(r.stream).hdAt=now();
    }
    static synchronized void ended(Rendition r){
        State v=states.get(r.stream);
        if(v!=null && r.variant.height>=720)v.hdAt=-1;
    }
    // Only throttle repeated *new* low-resolution searches in a second session
    // for the same channel. Existing playback and retained checks keep working.
    static synchronized boolean defer(Stream s,Rendition r){
        if(r.variant.height<=0 || r.variant.height>480 || s.channel==null || s.channel.isEmpty())return false;
        long t=now();
        State own=state(s);
        boolean overlap=false;
        for(java.util.Map.Entry<Stream,State> item:states.entrySet()){
            Stream other=item.getKey();
            long hd=item.getValue().hdAt;
            if(other!=null && other!=s && hd>=0 && t-hd<6500 && s.channel.equalsIgnoreCase(other.channel)){
                overlap=true;break;
            }
        }
        if(!overlap || own.lowAt<0 || t-own.lowAt>=30000){
            own.lowAt=t;
            return false;
        }
        return true;
    }
    public static boolean covered(){
        return StreamAds.covering();
    }
    public static String channel(Object media){
        return Support.channelOfPlayer(media);
    }
    // Normal tap reloads outside a break. Inside a break only a deliberate
    // second tap on the same presenter can request a fresh playback session.
    public static int tap(boolean covered,boolean samePlayer,long elapsed){
        if(!covered)return FULL;
        if(!samePlayer || elapsed<0 || elapsed>6000)return RETRY;
        return elapsed<700?WAIT:FULL;
    }
    public static boolean request(String channel){
        if(channel==null || channel.isEmpty() || !on())return false;
        Stream s=QualityRoute.current(channel.toLowerCase(Locale.ROOT));
        if(s==null)return false;
        synchronized(QualityRefresh.class){
            long t=now();
            // A later preview can own the channel map while the main HD player
            // still polls. Prefer the most recently active HD session for this channel.
            long newest=t-6500;
            for(java.util.Map.Entry<Stream,State> item:states.entrySet()){
                Stream candidate=item.getKey();
                long hdAt=item.getValue().hdAt;
                if(candidate!=null && hdAt>=0 && hdAt>newest && channel.equalsIgnoreCase(candidate.channel)){
                    newest=hdAt;
                    s=candidate;
                }
            }
            State state=state(s);
            if(state.lastDemand>=0 && t-state.lastDemand<8000)return false;
            state.lastDemand=t;
            state.lowAt=-1;
        }
        // restUntil=1 enters the normal expired-rest branch. The player
        // rebuilds refused keys from warm candidates on its next poll.
        synchronized(s){
            s.restUntil=1;
            if(s.reserve!=null)s.reserve.next=0;
            if(s.quality!=null)s.quality.next=0;
        }
        Continuity.trace(QualityReserve.tag(s),"requested in-place retry");
        return true;
    }
}
