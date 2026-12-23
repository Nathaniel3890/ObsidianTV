package io.github.sabopura.violatv.ads;

import static io.github.sabopura.violatv.ads.StitchedAds.*;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Look ahead only when the completed video is still live. An early cue
 * belongs to its own playlist, never to a different rendition or a backup. */
public final class QualityEdge {
    static final String PREFETCH="#EXT-X-TWITCH-PREFETCH:";
    static final Pattern START=Pattern.compile("(?:^|,)START-DATE=\"([^\"]+)\"");
    static final long LIFETIME=16000;
    final long last, start, expiry;
    final String cue, source;
    boolean reported;
    QualityEdge(long last,long start,String cue,String source){
        this.last=last;this.start=start;this.cue=cue;this.source=source;
        expiry=now()+LIFETIME;
    }
    static long time(String stamp){
        if(stamp==null || stamp.length()>64)return -1;
        try{return OffsetDateTime.parse(stamp).toInstant().toEpochMilli();}
        catch(RuntimeException invalid){return -1;}
    }
    static long start(String line){
        Matcher found=START.matcher(line);
        return found.find()?time(found.group(1)):-1;
    }
    static boolean commercial(String line){
        if(!line.startsWith(PREFETCH))return false;
        try{
            String path=URI.create(line.substring(PREFETCH.length()).trim()).getPath();
            if(path==null)return false;
            path=path.toLowerCase(Locale.ROOT);
            return path.contains("/stitched/") || path.contains("/stitched-ad/") ||
                    path.contains("/ad/") || path.contains("/ads/") || path.contains("/adsegment/");
        }catch(RuntimeException invalid){return false;}
    }
    static boolean nonLive(String line){
        return line.startsWith("#EXT-X-DATERANGE:") && line.contains("CLASS=\"twitch-stream-source\"")
                && line.contains("X-TV-TWITCH-STREAM-SOURCE=\"")
                && !line.contains("X-TV-TWITCH-STREAM-SOURCE=\"live\"");
    }
    static String restore(Rendition r,Playlist p,String raw,QualityEdge saved){
        if(raw.contains("CLASS=\"twitch-stitched-ad\""))return null;
        int pos=0;
        for(Playlist.Segment part:p.segments){
            pos=raw.indexOf("\n#EXTINF:",pos);
            if(pos<0)return null;
            pos++;
            if(!part.ad() || !part.numbered || part.sequence<=saved.last)continue;
            if(part.sequence>saved.last+7)return null;
            long when=time(Playlist.programDateTime(part));
            if(when>=0 ? Math.abs(when-saved.start)>500 : part.sequence!=saved.last+1)return null;
            // Preserve native cue handling if the primary ad must be served.
            // A replacement, when available, still gets its own clean playlist.
            String extra=saved.cue+"\n";
            if(saved.source!=null && !raw.contains(saved.source))extra+=saved.source+"\n";
            if(!saved.reported)Continuity.trace(QualityReserve.tag(r.stream),"restored pending cue for matching primary ad");
            saved.reported=true;
            return raw.substring(0,pos)+extra+raw.substring(pos);
        }
        return null;
    }
    // Null means no edit. Leave unknown, unnumbered, gapped and mixed media
    // to the original path. Never hide a current ad by deleting its metadata.
    static String filter(Rendition r,Playlist p,String raw){
        synchronized(r){
            if(r.variant.height<=0 || p.ended || p.segments.isEmpty() || !on() ||
                    r.stream.channel==null || Support.watches(r.stream.channel)){
                r.edge=null;return null;
            }
            QualityEdge saved=r.edge;
            if(saved!=null && (now()>=saved.expiry || p.last()>saved.last+8 || p.last()<saved.last)){
                r.edge=null;saved=null;
            }
            if(p.hasAd()){
                if(saved==null)return null;
                return restore(r,p,raw,saved);
            }
            boolean flagged=false;
            for(String line:p.tail)if(commercial(line)){flagged=true;break;}
            boolean scheduled=raw.contains("CLASS=\"twitch-stitched-ad\"");
            if(!flagged && !scheduled)return null;
            for(Playlist.Segment part:p.segments)
                if(!QualityCue.verified(part) || QualityCue.gap(p,part))return null;
            String cue=null,source=null;
            String[] lines=raw.split("\r?\n");
            long at=-1;
            if(scheduled){
                int n=p.segments.size()-1;
                long stamp=time(QualityCue.timestamp(p,n));
                long duration=QualityCue.duration(p.segments.get(n));
                if(stamp<0 || duration<=0)return null;
                long end=stamp+duration/1000000;
                for(String line:lines)if(Playlist.isStitchedAdCue(line)){
                    long t=start(line);
                    if(t<end || t>end+12000 || cue!=null || line.length()>16384)return null;
                    at=t;cue=line;
                }
                if(cue==null)return null;
                for(String line:lines)if(nonLive(line) && start(line)==at && line.length()<=4096)source=line;
                if(saved==null || saved.start!=at){
                    r.edge=new QualityEdge(p.last(),at,cue,source);
                    Continuity.trace(QualityReserve.tag(r.stream),"deferred future ad cue while video is live");
                }
            }
            StringBuilder out=new StringBuilder(raw.length());
            for(String line:lines){
                if(line.startsWith(PREFETCH) || line.equals(cue) || line.equals(source))continue;
                if(cue!=null && line.startsWith("#EXT-X-DATERANGE:") &&
                        line.contains("CLASS=\"twitch-ad-quartile\"") && start(line)==at)continue;
                out.append(line).append('\n');
            }
            if(flagged && cue==null)Continuity.trace(QualityReserve.tag(r.stream),"skipped ad prefetch on live video");
            return out.toString();
        }
    }
    public static String played(Rendition r,String raw){
        if(r.gate!=null)return r.gate.inspect(raw);
        Playlist p=Playlist.read(raw);
        QualityRoute.received(r,p,raw);
        String edited=null;
        try{
            if(r.edge!=null || raw.contains(PREFETCH) || raw.contains("CLASS=\"twitch-stitched-ad\""))
                edited=filter(r,p,raw);
            if(edited!=null)p=Playlist.read(edited);
        }catch(RuntimeException|LinkageError invalid){edited=null;r.edge=null;}
        boolean previously=r.adServed;
        String out=StitchedAds.served(r,p);
        if(!previously && r.adServed && p.hasAd() && r.variant.height>0)
            Continuity.trace(QualityReserve.tag(r.stream),"primary ad window reached fallback · "+Quality.format(r.variant));
        return out==null?edited:out;
    }
    // The player can fetch a PREFETCH URL before its segment title exists.
    // Only completed entries should be scheduled during a video swap.
    static void backup(Rendition r,Playlist p){
        if(r.variant.height<=0 || p==null || p.ended)return;
        int count=0;
        for(int i=p.tail.size()-1;i>=0;i--)if(p.tail.get(i).startsWith(PREFETCH)){
            p.tail.remove(i);count++;
        }
        if(count>0 && !r.inBreak)Continuity.trace(QualityReserve.tag(r.stream),"backup prefetch held until segment check");
    }
}
