package io.github.sabopura.violatv.ads;

import java.net.URLEncoder;
import java.io.IOException;
import io.github.sabopura.violatv.core.Trace;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static io.github.sabopura.violatv.ads.StitchedAds.*;

/** ObsidianTV 0.1.11. Bounded requests on the original player's timeline. */
public final class Continuity {
    private static final String[] MIXED={"site-ps4","site-android","mobile_feed","frontpage",
            "site","site-ios","site-ps5","autoplay","pbp-android","embed","channel_home_live","mobile_web",
            "picture-by-picture","popout","thunderdome"};
    // Aggregate only. No channel names, request parameters or exception text.
    private static int access, masterErrors, mediaErrors, blocked, stale, empty;
    private static long eventAt, playingAt;
    private static synchronized void event(int kind){
        long t=now();
        if(t-eventAt>15000)access=masterErrors=mediaErrors=blocked=stale=empty=0;
        eventAt=t;
        switch(kind){
            case 0: break;
            case 1: access++; break;
            case 2: masterErrors++; break;
            case 3: mediaErrors++; break;
            case 4: blocked++; break;
            case 5: stale++; break;
            case 6: empty++; break;
        }
    }
    public static synchronized void served(){ playingAt=now(); }
    public static synchronized String status(){
        if(!on())return "R0 · Stream replacement is off or unavailable";
        long t=now();
        if(playingAt>0 && t-playingAt<4500)return "R7 · Backup playlist supplied to player";
        if(eventAt==0||t-eventAt>15000)return "R1 · No recent direct backup attempt";
        if(blocked>0)return "R5 · Recent backups also carried ads";
        if(stale>0)return "R6 · Backup video is behind or ended";
        if(empty>0)return "R4 · No matching video quality";
        if(mediaErrors>0)return "R4 · Video playlist unavailable";
        if(masterErrors>0)return "R3 · Stream quality list unavailable";
        if(access>0)return "R2 · Playback request failed";
        return "Checking live video";
    }
    public static List<String> candidates(Stream s,int from,int to){
        boolean mixed=!PlaylistProxy.on() || QualityPublic.picked();
        List<String> out=new ArrayList<>();
        if(mixed && from!=0)return out;
        String[] keys=mixed?MIXED:Profiles.order();
        String preferred=lastWinnerType;
        boolean recent=preferred!=null && now()-lastWinnerAt<900000;
        for(int i=from;i<(mixed?keys.length:to);i++){
            String key=keys[i];
            if(s.refused.contains(key)||QualityReserve.held(s,key)||QualityTracks.recentMiss(s,key))continue;
            if(recent && key.equals(preferred))out.add(0,key);else out.add(key);
        }
        return out;
    }
    static String url(String channel,String profile,String[] session)throws IOException {
        if(channel==null||!channel.matches("[A-Za-z0-9_]+"))throw new IOException("Invalid live channel");
        return "https://usher.ttvnw.net/api/v2/channel/hls/"+channel+".m3u8?allow_source=true&allow_audio_only=true"
            +"&fast_bread=true&include_unavailable=true&multigroup_video=false&playlist_include_framerate=true"
            +"&platform="+Profiles.platform(profile)+"&play_session_id="+UUID.randomUUID().toString().replace("-","")
            +"&sig="+URLEncoder.encode(session[1],"UTF-8")+"&token="+URLEncoder.encode(session[0],"UTF-8");
    }
    private static boolean cancel(AtomicBoolean won,long until){
        return won.get() || Thread.currentThread().isInterrupted() || now()>=until;
    }
    // Only internal profile names, numeric heights and fixed messages are logged.
    static void trace(String key,String text){
        if(Trace.on())Trace.note(54,"fallback "+key+" "+text);
    }
    static Master.Variant lower(Master source,Master.Variant selected){
        if(selected==null || selected.height<=160)return null;
        Master.Variant pick=null;
        for(Master.Variant v:source.variants){
            if(v.height<144 || v.height>=selected.height || !Master.eligible(selected,v)
                    || !v.url.startsWith("https://")
                    || v.url.equals(selected.url))continue;
            if(Master.better(selected,v,pick))pick=v;
        }
        return pick;
    }
    static Ready bridge(Backup active,Rendition r,Master.Variant selected,long until){
        if("proxy".equals(active.type)||Thread.currentThread().isInterrupted())return null;
        long stop=Math.min(until,now()+650);
        if(stop-now()<120)return null;
        Master.Variant alt=lower(active.master,selected);
        // Try HD first, then a smaller bridge if the HD playlist itself carries ads.
        // Both requests share one deadline and only the verified variant is pinned.
        for(int i=0;i<2 && alt!=null && stop-now()>=120;i++){
            try{
                if(Thread.currentThread().isInterrupted())return null;
                Playlist p=Playlist.read(fetchText(alt.url,null,1048576,stop,active.type));
                if(Thread.currentThread().isInterrupted() || now()>=stop)return null;
                if(p.cleanAfter(r.first,r.served) && p.last()>r.served){
                    Master pinned=Master.read("");
                    pinned.variants.add(alt);
                    trace(active.type,"bridge selected "+alt.height+"p");
                    return new Ready(new Backup(active.type,pinned),alt,p);
                }
                trace(active.type,alt.height+"p "+(p.hasAd()?"R5 ads":"R6 no new live segment"));
            }catch(Exception unavailable){
                trace(active.type,"R4 bridge unavailable");
            }
            if(alt.height<=480)break;
            Master.Variant smaller=null;
            for(Master.Variant v:active.master.variants){
                if(v.height<144 || v.height>480 || !Master.eligible(selected,v)
                        || !v.url.startsWith("https://") || v.url.equals(selected.url) || v.url.equals(alt.url))continue;
                if(smaller==null || Math.abs(v.height-360)<Math.abs(smaller.height-360))smaller=v;
            }
            alt=smaller;
        }
        return null;
    }
    // Called on the player thread only after an active playlist fails its clean-reload check.
    public static Ready lost(Stream s,Rendition r,Backup active,Master.Variant selected,long until){
        if("proxy".equals(active.type)||Thread.currentThread().isInterrupted())return null;
        if(active.type.equals(lastWinnerType))lastWinnerType=null;
        Ready found=QualityStandby.use(r,until);
        if(found==null)found=bridge(active,r,selected,until);
        if(found!=null){
            Ready next=activateBackup(s,r,found);
            // Higher quality can take over once its own ad window ends.
            rememberWarming(s,active);
            return next;
        }
        // Give a previously useful session one of the three existing slots. No new session here.
        synchronized(s.warming){
            for(int i=s.warming.size()-1;i>=0;i--){
                Backup old=s.warming.get(i);
                if(old.key.equals(active.key))s.warming.remove(i);
            }
            if(s.warming.size()>=3){
                int i=s.warming.size()-1;
                if(!"proxy".equals(s.warming.get(i).type))s.warming.remove(i);
            }
            rememberWarming(s,active);
        }
        trace(active.type,"recheck previous feed during break");
        return null;
    }
    public static Ready open(Stream s,Rendition r,String key,long until,AtomicBoolean won){
        return probe(s,r,key,until,won,false);
    }
    static Ready probe(Stream s,Rendition r,String key,long until,AtomicBoolean won,boolean background){
        if(cancel(won,until))return null;
        if(!background)event(0);
        int stage=1;
        try{
            String[] session=token(s.channel,key,until);
            if(cancel(won,until))return null;
            stage=2;
            Master master=Master.read(fetchText(url(s.channel,key,session),null,1048576,until,key));
            Master.Variant v=master.like(r.variant);
            if(cancel(won,until))return null;
            if(v==null){if(!background){event(6);QualityTracks.miss(s,r,key);}trace(key,"R4 no quality · target "+Quality.format(r.variant)+" · variants "+master.variants.size()+" · "+QualityReserve.tag(s));return null;}
            stage=3;
            Playlist p=Playlist.read(fetchText(v.url,null,1048576,until,key));
            // One extra quality check only for the direct profile observed working on this device.
            boolean usable=p.cleanAfter(r.first,r.served) && p.last()>r.served;
            if(!background && !usable && !cancel(won,until) && !p.hasAd())QualityGate.offer(r,v,p,false);
            Ready fallback=null;
            if(!background && !usable && "site-android".equals(key) && !cancel(won,until))
                fallback=bridge(new Backup(key,master),r,v,until);
            synchronized(won){
                if(cancel(won,until))return null;
                if(fallback!=null){
                    rememberWarming(s,new Backup(key,master));
                    return fallback;
                }
                if(!usable){
                    trace(key,(QualityTracks.audio(r.variant)?"audio":v.height+"p")+" "+(p.hasAd()?"R5 ads":"R6 no new live segment")+" · "+QualityReserve.tag(s));
                    if(background)return null;
                    event(p.hasAd()?4:5);
                    s.refused.add(key);
                    Backup hold=new Backup(key,master);
                    rememberWarming(s,hold);
                    if(p.hasAd() && !p.ended && v.height>0)QualityReserve.keep(s,hold);
                    return null;
                }
                trace(key,"ready "+Quality.format(v));
                Ready result=new Ready(new Backup(key,master),v,p);
                return result;
            }
        }catch(Exception failure){
            if(!won.get()&&!Thread.currentThread().isInterrupted()){
                if(!background)event(stage);
                trace(key,"R"+(stage+1)+(failure instanceof java.io.InterruptedIOException?" timeout":" request failed"));
            }
            return null;
        }
    }
}
