package io.github.sabopura.violatv.ads;

import java.util.*;
import static io.github.sabopura.violatv.ads.StitchedAds.*;
import io.github.sabopura.violatv.core.Settings;

/** A separate IVS player may use a verified clean, direct Twitch rendition
 * while the main player is draining an ad. It has its own media sequence.
 * Never offer the main player's URL, an arbitrary proxy URL or an audio track.
 * The IVS consumer must see the backup playlist before the surface is revealed.
 */
final class QualityGate {
    static final long OFFER_MS=5200, LIVENESS=6000;
    static final String STOP="#EXTM3U\n#EXT-X-TARGETDURATION:2\n#EXT-X-ENDLIST\n";
    static final class Option {
        final Master.Variant track;
        final boolean external;
        final long at=now();
        Option(Master.Variant track,boolean external){this.track=track;this.external=external;}
        boolean allowed(){
            return Settings.checked(31) && Settings.working(8) && on() && StreamAds.on() &&
                QualityRoute.supportedMode() && (!external || (PlaylistProxy.on() && QualityPublic.picked()));
        }
    }
    static final WeakHashMap<Stream,Option> offers=new WeakHashMap<>();
    static volatile QualityGate running;
    final Stream owner;
    final Option option;
    final Rendition monitor;
    final long created=now();
    volatile long checked, advanced;
    long last=-1;
    volatile boolean denied;
    QualityGate(Stream s,Option choice){
        owner=s;option=choice;
        monitor=new Rendition(new Stream(s.channel,"",""),choice.track);
        monitor.gate=this;
        monitor.renumbered=true;
    }
    static boolean clean(Playlist p){
        if(!QualityCue.latestLive(p) || p.hasAd() || p.segments.size()<2 || p.segments.size()>100)return false;
        long prev=-1;
        for(Playlist.Segment part:p.segments){
            if(!QualityCue.verified(part) || QualityCue.gap(p,part) || part.sequence<0 ||
                    (prev>=0 && part.sequence!=prev+1))return false;
            prev=part.sequence;
        }
        return true;
    }
    /** Candidates below the current sequence can only enter the independent
     * player with a valid recent live timestamp. No renumbering of those feeds. */
    static void offer(Rendition r,Master.Variant v,Playlist p,boolean external){
        try{
            if(!Settings.checked(31) || r.variant.height<=0 || v==null || v.height<144 ||
                    v.height>r.variant.height || v.url.equals(r.variant.url) ||
                    !QualityRoute.nativePlaylist(v.url) || RENDITIONS.containsKey(v.url) ||
                    !clean(p) || Support.watches(r.stream.channel))return;
            Option choice=new Option(v,external);
            if(!choice.allowed())return;
            if(p.last()<=r.served){
                String when=QualityCue.timestamp(p,p.segments.size()-1);
                long diff=System.currentTimeMillis()-QualityEdge.time(when);
                if(diff< -3000 || diff>16000)return;
            }
            synchronized(offers){
                Option old=offers.get(r.stream);
                if(old!=null && now()-old.at<2200 && old.allowed() &&
                    Master.better(r.variant,old.track,v))return;
                offers.put(r.stream,choice);
            }
        }catch(RuntimeException|LinkageError ignored){}
    }
    static void clear(Stream s){synchronized(offers){offers.remove(s);}}
    static Option pick(Stream s){
        synchronized(offers){
            Option choice=offers.get(s);
            if(choice==null || now()-choice.at>OFFER_MS || !choice.allowed() || Support.watches(s.channel) ||
                    RENDITIONS.containsKey(choice.track.url))return null;
            return choice;
        }
    }
    static Rendition route(String url){
        QualityGate g=running;
        if(g==null || url==null)return null;
        String key=g.option.track.url;
        return key.equals(url) || (url.contains("_HLS_") && key.equals(QualityRoute.base(url))) ? g.monitor:null;
    }
    boolean fresh(long t){
        return !denied && checked>0 && t-checked<=LIVENESS && advanced>0 && t-advanced<=LIVENESS;
    }
    boolean allowPicture(boolean primaryMuted,boolean playing,boolean painted,long t){
        return primaryMuted && playing && painted && fresh(t) && option.allowed();
    }
    // Secondary IVS media never passes through the primary search coordinator.
    // Refuse stale, unknown, mixed and ad-bearing playlists, and remove speculative
    // hints so IVS cannot queue an unchecked prefetch past the last complete segment.
    // IVS normally receives unchanged bytes if the main playlist decoder fails.
    // An unreadable secondary body must instead close this one backup decoder.
    public static byte[] guard(Rendition r,byte[] data){
        if(r.gate==null)return null;
        try{return bytes(r.gate.inspect(text(data)),data);}
        catch(Exception|LinkageError failure){
            r.gate.reject();
            return STOP.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        }
    }
    synchronized String inspect(String raw){
        try{
            if(running!=this || denied || !option.allowed() || Support.watches(owner.channel) ||
                    raw==null || raw.length()>262144 || !raw.startsWith("#EXTM3U") ||
                    raw.contains("#EXT-X-STREAM-INF:") || raw.contains("twitch-stitched-ad") ||
                    raw.contains("twitch-ad-quartile") || raw.contains("#EXT-X-PLAYLIST-TYPE:VOD"))return reject();
            Playlist p=Playlist.read(raw);
            if(!clean(p) || p.last()<last)return reject();
            StringBuilder out=new StringBuilder(raw.length());
            for(String line:raw.split("\r?\n")){
                if(line.startsWith(QualityEdge.PREFETCH) || line.startsWith("#EXT-X-PRELOAD-HINT:") ||
                        line.startsWith("#EXT-X-PART:") || line.startsWith("#EXT-X-RENDITION-REPORT:"))continue;
                if(QualityEdge.nonLive(line))return reject();
                out.append(line).append('\n');
            }
            long t=now();
            if(p.last()>last){advanced=t; last=p.last();}
            if(t-advanced>LIVENESS)return reject();
            checked=t;
            return out.toString();
        }catch(RuntimeException|LinkageError failure){return reject();}
    }
    String reject(){denied=true;return STOP;}
}
