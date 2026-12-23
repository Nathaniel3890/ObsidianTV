package io.github.sabopura.violatv.ads;

import static io.github.sabopura.violatv.ads.StitchedAds.*;
import java.util.HashMap;
import java.util.Map;

/** Keep video recovery alive while IVS polls the separate audio rendition.
 * Never copy the audio cooldown, a failed audio lookup, or an audio session
 * into the state used by live video. */
public final class QualityTracks {
    private QualityTracks(){}
    static boolean audio(Master.Variant v){return v.height==0 && "audio_only".equals(v.video);}
    public static Rendition create(Stream video,Master.Variant variant){
        if(!audio(variant))return new Rendition(video,variant);
        // Do not put this private track in STREAMS. Controls still address the video player.
        Stream own=new Stream(video.channel,video.master,video.opened);
        return new Rendition(own,variant);
    }
    static void miss(Stream s,Rendition r,String key){
        if(!audio(r.variant))return;
        synchronized(s){
            if(s.audioMiss==null)s.audioMiss=new HashMap<String,Long>();
            s.audioMiss.put(key,now()+45000);
        }
    }
    static boolean recentMiss(Stream s,String key){
        synchronized(s){
            Map<String,Long> misses=s.audioMiss;
            if(misses==null)return false;
            Long t=misses.get(key);
            return t!=null && t>now();
        }
    }
}
