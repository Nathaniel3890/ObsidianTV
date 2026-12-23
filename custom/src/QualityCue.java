package io.github.sabopura.violatv.ads;

import static io.github.sabopura.violatv.ads.StitchedAds.*;
import java.time.Instant;
import java.time.OffsetDateTime;

/** Retry a return-to-live marker on a few *new* video segments if the
 * same ad cue is still pending. Never manipulate a view from this path. */
public final class QualityCue {
    int epoch, count;
    long last=-1;
    boolean missing;
    static boolean verified(Playlist.Segment seg){
        return seg.numbered && ("live".equals(seg.title) || seg.title.startsWith("live-")) && !seg.ad();
    }
    static boolean gap(Playlist p,Playlist.Segment seg){
        // Before the first EXTINF or PROGRAM-DATE-TIME the inherited reader
        // keeps an EXT-X-GAP in the header instead of the segment's lines.
        return seg.lines.contains("#EXT-X-GAP") || (p.segments.get(0)==seg && p.head.contains("#EXT-X-GAP"));
    }
    static boolean latestLive(Playlist p){
        if(p==null || p.ended || p.segments.isEmpty())return false;
        Playlist.Segment last=p.segments.get(p.segments.size()-1);
        return verified(last) && !gap(p,last);
    }
    static long duration(Playlist.Segment seg){
        for(String line:seg.lines)if(line.startsWith("#EXTINF:")){
            int end=line.indexOf(',');
            if(end<9)return -1;
            double secs=Double.parseDouble(line.substring(8,end));
            return secs>0 && secs<=12?Math.round(secs*1000000000.0):-1;
        }
        return -1;
    }
    // If only the start of a run carries a clock, HLS segment times can be
    // calculated from it. Never carry a clock across an ad, gap or discontinuity.
    static String timestamp(Playlist p,int at){
        Playlist.Segment target=p.segments.get(at);
        String own=Playlist.programDateTime(target);
        if(own!=null && !own.isEmpty())return own;
        long nanos=0;
        for(int i=at-1;i>=0 && at-i<=16;i--){
            Playlist.Segment seg=p.segments.get(i),next=p.segments.get(i+1);
            if(!verified(seg) || !verified(next) || seg.sequence+1!=next.sequence ||
                    Playlist.hasDiscontinuity(next) || gap(p,next) || gap(p,seg))return null;
            long ns=duration(seg);
            if(ns<=0)return null;
            nanos+=ns;
            String before=Playlist.programDateTime(seg);
            if(before!=null && !before.isEmpty()){
                Instant t=OffsetDateTime.parse(before).toInstant().plusNanos(nanos);
                return t.toString();
            }
        }
        return null;
    }
    // Called under the existing rendition lock. The original HLS writer
    // emits the player marker for any sequence in liveCues.
    public static void update(Rendition r,Playlist p,boolean clean){
        try{
            if(!clean || r.variant.height<=0 || p.ended){r.cue=null;return;}
            int epoch=playerAdEpoch(r.stream.channel);
            if(epoch<=0 && !r.adServed){r.cue=null;return;}
            if(!on() || p.last()<=r.served || !p.cleanAfter(r.first,r.served))return;
            QualityCue q=r.cue;
            if(q==null || q.epoch!=epoch){r.cue=q=new QualityCue();q.epoch=epoch;}
            if(q.count>=3)return;
            long floor=Math.max(Math.max(r.first,r.served+1),p.lastAd()+1);
            for(int i=0;i<p.segments.size();i++){
                Playlist.Segment seg=p.segments.get(i);
                if(seg.sequence<floor || seg.sequence<=q.last || !verified(seg) || gap(p,seg))continue;
                if(!Playlist.hasLiveSourceCue(seg)){
                    String stamp=timestamp(p,i);
                    if(stamp==null){
                        if(!q.missing)Continuity.trace(QualityReserve.tag(r.stream),"live marker waiting for video timestamp");
                        q.missing=true;continue;
                    }
                    if(Playlist.programDateTime(seg)==null)
                        seg.lines.add(0,"#EXT-X-PROGRAM-DATE-TIME:"+stamp);
                    r.liveCues.add(seg.sequence);
                }
                q.last=seg.sequence;
                Continuity.trace(QualityReserve.tag(r.stream),"live marker queued "+(++q.count)+"/3");
                return;
            }
        }catch(RuntimeException|LinkageError unavailable){
            // Invalid metadata must never break the original playlist.
        }
    }
}
