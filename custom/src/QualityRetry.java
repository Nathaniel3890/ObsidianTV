package io.github.sabopura.violatv.ads;

import java.util.*;
import static io.github.sabopura.violatv.ads.StitchedAds.*;

/** A warm session with an ad does not exclude fresh HD sessions for the
 * entire break. Retained playlists continue to be checked independently.
 * One new bounded batch per existing retry interval, no background timer. */
final class QualityRetry {
    static final String[] ORDER={"mobile_feed","site-ps4","site-android","frontpage","site","site-ios","site-ps5"};
    static final WeakHashMap<Stream,QualityRetry> active=new WeakHashMap<>();
    private int hi, low;
    private long started;
    private static final long RETRY=9800;
    static void clear(Stream s){synchronized(active){active.remove(s);}}
    static List<String> plan(Stream s,Rendition r,List<String> candidates){
        if(r.variant.height<=0 || !QualityRoute.supportedMode() || candidates.isEmpty() ||
                !on() || Support.watches(s.channel))return candidates;
        boolean full=false;
        for(String p:ORDER)if(candidates.contains(p)){full=true;break;}
        boolean held=false;
        if(!full){
            // A preloaded player may already have opened every full-quality profile.
            for(String p:ORDER)if(QualityReserve.held(s,p) || s.refused.contains(p)){held=true;break;}
        }
        long t=now();
        List<String> result=new ArrayList<>();
        synchronized(active){
            QualityRetry state=active.get(s);
            if(state==null || t-state.started>45000){
                state=new QualityRetry();
                active.put(s,state);
                if(!held){
                    state.started=t;
                    return candidates;
                }
            } else if(t-state.started<RETRY){
                // An interrupted first round can still have untried profiles.
                return candidates;
            }
            state.started=t;
            for(int i=0;i<2;i++)result.add(ORDER[state.hi++%ORDER.length]);
            for(int i=0;i<candidates.size();i++){
                String key=candidates.get(state.low++%candidates.size());
                if(!result.contains(key)){result.add(key);break;}
            }
        }
        Continuity.trace(QualityReserve.tag(s),"fresh video retry · "+result.get(0)+" + "+result.get(1)+" · "+result.size()+" profiles");
        return result;
    }
}
