package io.github.sabopura.violatv.ads;

import java.lang.ref.WeakReference;
import java.net.URI;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import io.github.sabopura.violatv.core.Trace;
import static io.github.sabopura.violatv.ads.StitchedAds.*;

/** Connect IVS reloads to their own rendition. The native player can also
 * receive a master as text, so its HTTP master callback may never have run.
 * No I/O, credential forwarding, player replacement or UI action here. */
public final class QualityRoute {
    private QualityRoute(){}
    static final long TTL=6500, STABLE=1000;
    static final int LIMIT=131072, MAX_TRACKS=32;
    static final String INLINE="#EXTM3U";
    static final class Screen {
        final WeakReference<Object> presenter,media;
        final String channel, path;
        final long first;
        volatile long last;
        volatile Table table;
        boolean checked;
        Screen(Object owner,Object player,String login,String raw,long time){
            presenter=new WeakReference<>(owner); media=new WeakReference<>(player);
            channel=login;path=raw;first=last=time;
        }
        boolean valid(long t){
            return t>=last && t-last<TTL && presenter.get()!=null && media.get()!=null;
        }
    }
    static final class Table {
        final Stream stream;
        final Map<String,Rendition> tracks=new HashMap<>();
        Table(Stream s){stream=s;}
    }
    static volatile Screen screen;
    static volatile long lastMiss,lastAlias;
    static boolean supportedMode(){return !PlaylistProxy.on() || QualityPublic.picked();}
    static void note(String event){if(Trace.on())Trace.note(54,"route "+event);}
    static Table active(){
        Screen state=screen;
        return state!=null && state.valid(now())?state.table:null;
    }
    static Stream current(String login){
        Table table=active();
        if(table!=null && table.stream.channel.equalsIgnoreCase(login))return table.stream;
        return (Stream)STREAMS.get(login);
    }
    static boolean permitted(Stream s){
        // Only synthetic inline streams have an empty master identifier.
        if(!"".equals(s.master))return true;
        Table table=active();
        return table!=null && table.stream==s && supportedMode();
    }
    // Only for media already requested by the native player. This does not
    // expand the public-proxy allowlist or add a host to the network client.
    static boolean nativePlaylist(String raw){
        if(raw==null || raw.length()>16384)return false;
        try{
            URI u=URI.create(raw);
            if(!"https".equals(u.getScheme()) || u.getHost()==null || u.getPort()!=-1 ||
                    u.getRawFragment()!=null || u.getRawUserInfo()!=null ||
                    !u.getRawPath().startsWith("/v1/playlist/") || u.getRawPath().length()<="/v1/playlist/".length())return false;
            String host=u.getHost().toLowerCase(Locale.ROOT);
            return host.endsWith(".hls.ttvnw.net") || host.endsWith(".playlist.ttvnw.net") || host.equals("playlist.ttvnw.net");
        }catch(IllegalArgumentException invalid){return false;}
    }
    static String kind(String path){
        if(path==null || path.isEmpty())return "no player path";
        if(path.startsWith(INLINE))return "inline list";
        if(path.startsWith("https://usher.ttvnw.net/"))return "master URL";
        if(nativePlaylist(path))return "media URL";
        return "other player path";
    }
    public static void reset(){screen=null;}
    public static void loading(Object wrapper){
        try{
            Screen s=screen;
            if(s!=null && s.media.get()==StreamAds.media(wrapper))reset();
        }catch(RuntimeException|LinkageError ignored){reset();}
    }
    public static void forget(String channel){
        Screen s=screen;
        if(s!=null && s.channel.equalsIgnoreCase(channel))reset();
    }
    // Called on the UI thread from the existing two-second player tick.
    public static void inspect(Object owner,Object player,String login){
        try{
            if(owner==null || player==null || login==null || !on() ||
                    !login.matches("[A-Za-z0-9_]{1,64}") || Support.watches(login) || !supportedMode()){
                reset();return;
            }
            String path=Support.pathOf(player);
            if(path==null || path.length()>LIMIT){reset();return;}
            String label=kind(path);
            if(!path.startsWith(INLINE))path=label;
            String key=login.toLowerCase(Locale.ROOT);
            long t=now();
            Screen s=screen;
            if(s==null || !s.valid(t) || owner!=s.presenter.get() || player!=s.media.get() ||
                    !key.equals(s.channel) || !path.equals(s.path)){
                screen=new Screen(owner,player,key,path,t);
                if(s==null || s.media.get()!=player || !key.equals(s.channel) || !label.equals(s.path.startsWith(INLINE)?"inline list":s.path))
                    note("on-screen live player · "+label);
                return;
            }
            s.last=t;
            if(s.checked || t-s.first<STABLE || !path.startsWith(INLINE))return;
            s.checked=true;
            Table mapped=inline(key,path);
            if(mapped==null){note("inline list unmatched or ambiguous");return;}
            if(screen!=s)return;
            s.table=mapped;
            note(QualityReserve.tag(mapped.stream)+" inline tracks linked "+mapped.tracks.size());
        }catch(RuntimeException|LinkageError ignored){reset();}
    }
    // Inline state is separate from the normal player registry and expires
    // with the screen. Never guess from the last channel or another preview.
    static Table inline(String key,String raw){
        if(!raw.startsWith(INLINE) || !raw.contains("#EXT-X-STREAM-INF:") ||
                raw.contains("#EXT-X-ENDLIST") || raw.contains("#EXT-X-PLAYLIST-TYPE:VOD") ||
                raw.contains("#EXTINF:") || raw.length()>LIMIT)return null;
        Master m=Master.read(raw);
        if(m.variants.isEmpty() || m.variants.size()>MAX_TRACKS)return null;
        Stream owner=null;
        int video=0;
        for(Master.Variant v:m.variants){
            if(!nativePlaylist(v.url))return null;
            if(v.height<=0 && !QualityTracks.audio(v))return null;
            Rendition prior=RENDITIONS.get(v.url);
            if(prior!=null && !key.equalsIgnoreCase(prior.stream.channel))return null;
            if(v.height>0){
                video++;
                if(prior!=null){
                    if(prior.variant.height!=v.height || (owner!=null && prior.stream!=owner))return null;
                    owner=prior.stream;
                }
            }
        }
        if(video==0)return null;
        if(owner==null)owner=new Stream(key,"","");
        Table table=new Table(owner);
        for(Master.Variant v:m.variants){
            Rendition prior=RENDITIONS.get(v.url);
            if(prior!=null && (!key.equalsIgnoreCase(prior.stream.channel) ||
                    (v.height>0 && prior.stream!=owner) || prior.variant.height!=v.height))return null;
            if(table.tracks.put(v.url,prior!=null?prior:QualityTracks.create(owner,v))!=null)return null;
        }
        return table;
    }
    static Rendition exact(String url){
        Rendition match=RENDITIONS.get(url);
        if(match!=null)return match;
        Table t=active();
        if(t==null)return null;
        match=t.tracks.get(url);
        if(match==null || !on() || !supportedMode() || Support.watches(match.stream.channel))return null;
        return match;
    }
    // Match only optional HLS delivery directives. Preserve the path, host,
    // and every other query byte. Never change the actual outgoing request.
    static String base(String url){
        int q=url.indexOf('?');
        if(q<0 || url.indexOf("_HLS_",q)<0 || !nativePlaylist(url))return null;
        boolean stripped=false, kept=false;
        StringBuilder out=new StringBuilder(url.substring(0,q));
        for(String pair:url.substring(q+1).split("&",-1)){
            if(pair.matches("_HLS_(?:msn|part)=[0-9]{1,20}") ||
                    pair.equals("_HLS_skip=YES") || pair.equals("_HLS_skip=v2")){
                stripped=true;continue;
            }
            if(pair.isEmpty() || pair.startsWith("_HLS_"))return null;
            out.append(kept?'&':'?').append(pair);kept=true;
        }
        return stripped?out.toString():null;
    }
    public static Rendition find(String url){
        if(url==null)return null;
        Rendition found=RENDITIONS.get(url);
        if(found!=null)return found;
        try{
            if(screen!=null && (found=exact(url))!=null)return found;
            String key=base(url);
            if(key!=null && (found=exact(key))!=null){
                if(Trace.on() && now()-lastAlias>30000){
                    lastAlias=now();
                    note(QualityReserve.tag(found.stream)+" matched HLS reload parameters");
                }
                return found;
            }
        }catch(RuntimeException|LinkageError ignored){}
        return null;
    }
    public static Rendition request(String url){
        Rendition gated=QualityGate.route(url);
        if(gated!=null)return gated;
        Rendition r=find(url);
        try{
            if(r==null && url!=null && url.contains(".m3u8") && Trace.on() &&
                    now()-lastMiss>=30000 && nativePlaylist(url)){
                lastMiss=now();
                note("unlinked Twitch media request · no verified track");
            }
        }catch(RuntimeException|LinkageError ignored){}
        return r;
    }
    public static void master(Stream s,Master m){
        try{
            if(!Trace.on())return;
            int video=0,audio=0;
            for(Master.Variant v:m.variants){
                if(v.height>0)video++;
                else if(QualityTracks.audio(v))audio++;
            }
            note(QualityReserve.tag(s)+" master parsed · video "+video+" · audio "+audio);
        }catch(RuntimeException|LinkageError ignored){}
    }
    static final class Stats {
        long last,report;
        int height,requests;
        String status;
    }
    static final WeakHashMap<Stream,Stats> stats=new WeakHashMap<>();
    static void received(Rendition r,Playlist p,String raw){
        try{
            if(!Trace.on())return;
            String msg=null;
            long t=now();
            String shape=p.segments.isEmpty()?"empty":p.hasAd()?"ad segments":
                    raw.contains("CLASS=\"twitch-stitched-ad\"")?"ad cue only":
                    QualityCue.latestLive(p)?"numbered live":"other media";
            synchronized(stats){
                Stats a=stats.get(r.stream);
                if(a==null)stats.put(r.stream,a=new Stats());
                a.requests++;
                if(a.requests==1 || a.height!=r.variant.height || !shape.equals(a.status) || t-a.report>=60000){
                    msg=Quality.format(r.variant)+" · "+shape+" · poll "+a.requests;
                    a.report=t;
                }
                a.height=r.variant.height;a.status=shape;a.last=t;
            }
            if(msg!=null)note(QualityReserve.tag(r.stream)+" "+msg);
        }catch(RuntimeException|LinkageError ignored){}
    }
    public static void covered(Object wrapper){
        try{
            if(!Trace.on())return;
            Object media=StreamAds.media(wrapper);
            if(media==null){note("break · no player binding");return;}
            Screen s=screen;
            boolean same=s!=null && s.valid(now()) && s.media.get()==media;
            String path=Support.pathOf(media);
            String login=Support.channelOfPlayer(media);
            if(login==null && same)login=s.channel;
            Stream linked=login==null?null:current(login.toLowerCase(Locale.ROOT));
            String detail="no matching video session";
            if(linked!=null){
                detail="no recent video playlist";
                synchronized(stats){
                    Stats a=stats.get(linked);
                    if(a!=null)detail="last poll "+Math.max(0,now()-a.last)+" ms ago · "+a.status;
                }
                detail=QualityReserve.tag(linked)+" "+detail;
            }
            note("break · "+kind(path)+(same?" · on screen":" · screen unconfirmed")+" · "+detail);
        }catch(RuntimeException|LinkageError ignored){note("break · path unavailable");}
    }
}
