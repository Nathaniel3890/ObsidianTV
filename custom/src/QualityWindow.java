package io.github.sabopura.violatv.ads;

import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import android.graphics.SurfaceTexture;
import android.net.Uri;
import android.view.*;
import android.widget.FrameLayout;
import com.amazonaws.ivs.player.MediaPlayer;
import com.amazonaws.ivs.player.Player;
import io.github.sabopura.violatv.core.Settings;
import io.github.sabopura.violatv.playback.RefreshFocus;
import static io.github.sabopura.violatv.ads.StitchedAds.*;

/**
 * This part runs on the UI thread. Keep the main IVS session and its original mute
 * handling intact. A separate IVS decoder can show a verified feed on top of the
 * countdown if the primary session is still playing a buffered ad. No other UI.
 */
public final class QualityWindow implements Runnable,TextureView.SurfaceTextureListener,View.OnAttachStateChangeListener {
    static final class Binding {
        final WeakReference<Object> wrapper;
        final boolean muted;
        long next;
        int attempts;
        Binding(Object player,boolean wasMuted){wrapper=new WeakReference<>(player);muted=wasMuted;}
    }
    static final WeakHashMap<Object,Binding> breaks=new WeakHashMap<>();
    static QualityWindow current;
    final View root;
    final FrameLayout parent;
    final Binding binding;
    final QualityGate gate;
    final Player main;
    FrameLayout black;
    View cover;
    TextureView viewport;
    Surface surface;
    Player backup;
    long painted;
    boolean showing,closed;
    static void log(String s){QualityRoute.note("backup player · "+s);}
    static boolean allowed(){return Settings.checked(31) && Settings.working(8) && on() && StreamAds.on();}
    public static void begin(Object wrapper,boolean wasMuted){
        try{
            Object media=StreamAds.media(wrapper);
            if(media==null || !allowed())return;
            Binding old=breaks.get(media);
            if(old==null || old.wrapper.get()!=wrapper)breaks.put(media,new Binding(wrapper,wasMuted));
        }catch(RuntimeException|LinkageError ignored){}
    }
    public static void end(Object wrapper){
        try{
            Object media=StreamAds.media(wrapper);
            Binding b=breaks.get(media);
            if(b!=null && b.wrapper.get()==wrapper)breaks.remove(media);
            if(current!=null && current.binding.wrapper.get()==wrapper)current.close("primary resumed or reloaded");
        }catch(RuntimeException|LinkageError ignored){
            if(current!=null)current.close("player changed");
        }
    }
    public static void remove(View view){
        if(current!=null && current.root==view)current.close("notice removed");
    }
    // No fallback from a guessed channel. Require the exact current media object,
    // visible theatre, attached notice and a fresh channel-to-video table.
    static Stream associated(Object media){
        QualityRoute.Screen screen=QualityRoute.screen;
        if(screen==null || !screen.valid(now()) || screen.media.get()!=media)return null;
        QualityRoute.Table t=screen.table;
        if(t!=null)return t.stream;
        String login=Support.channelOfPlayer(media);
        if(!screen.channel.equalsIgnoreCase(login))return null;
        String path=Support.pathOf(media);
        if(path==null || path.startsWith("#EXTM3U"))return null;
        Rendition direct=QualityRoute.find(path);
        if(direct!=null && screen.channel.equalsIgnoreCase(direct.stream.channel))return direct.stream;
        Stream found=QualityRoute.current(screen.channel);
        return found!=null && path.equals(found.opened)?found:null;
    }
    // A notice can be attached before the cue or before the visible player is
    // linked. Try again from the ordinary countdown refresh, never from the network.
    public static void notice(View view,FrameLayout panel){
        try{
            if(view==null || panel==null || !allowed() || !view.isShown() ||
                    view.getWindowVisibility()!=View.VISIBLE || panel.getWindowToken()==null ||
                    !panel.isShown() || !panel.isHardwareAccelerated() ||
                    panel.getHeight()<80 || panel.getWidth()<120 || !StreamAds.covering())return;
            Object media=RefreshFocus.owner(view);
            Binding b=breaks.get(media);
            if(!(media instanceof Player) || b==null || b.wrapper.get()==null || !((Player)media).isMuted())return;
            Stream s=associated(media);
            if(s==null)return;
            if(current!=null){
                if(current.root==view && current.main==media && current.gate.owner==s && current.binding==b)return;
                current.close("different player");
            }
            if(b.attempts>=3 || b.next>now())return;
            QualityGate.Option option=QualityGate.pick(s);
            if(option==null)return;
            b.attempts++;b.next=now()+7500;
            current=new QualityWindow(view,panel,b,(Player)media,new QualityGate(s,option));
            current.open();
        }catch(RuntimeException|LinkageError failure){
            if(current!=null && current.root==view)current.close("surface unavailable");
        }
    }
    QualityWindow(View view,FrameLayout panel,Binding binding,Player main,QualityGate gate){
        this.root=view;this.parent=panel;this.binding=binding;this.main=main;this.gate=gate;
    }
    void open(){
        QualityGate.running=gate;
        black=new FrameLayout(parent.getContext());
        black.setBackgroundColor(0xff000000);
        // Leave the TextureView drawable, behind an opaque shield and the card,
        // until the clean playlist and a real first frame have both arrived.
        black.setClickable(true);
        viewport=new TextureView(parent.getContext());
        viewport.setOpaque(false);
        viewport.setSurfaceTextureListener(this);
        int w=parent.getWidth(),h=parent.getHeight();
        Master.Variant track=gate.option.track;
        double aspect=track.width>0?(double)track.width/track.height:(double)w/h;
        int vw=Math.max(1,Math.min(w,(int)Math.round(h*aspect)));
        int vh=Math.max(1,Math.min(h,(int)Math.round(w/aspect)));
        black.addView(viewport,new FrameLayout.LayoutParams(vw,vh,Gravity.CENTER));
        parent.addOnAttachStateChangeListener(this);
        parent.addView(black,0,new FrameLayout.LayoutParams(-1,-1));
        cover=new View(parent.getContext());
        cover.setBackgroundColor(0xff101013);
        parent.addView(cover,1,new FrameLayout.LayoutParams(-1,-1));
        log("preparing "+Quality.format(track));
        if(!parent.postDelayed(this,160))close("detached");
    }
    public void onSurfaceTextureAvailable(SurfaceTexture surfaceTexture,int w,int h){
        if(current!=this || closed || backup!=null)return;
        try{
            if(!gate.option.allowed() || gate.denied || !main.isMuted() || associated(main)!=gate.owner){
                close("player no longer eligible");return;
            }
            surface=new Surface(surfaceTexture);
            backup=new MediaPlayer.Builder(parent.getContext().getApplicationContext()).build();
            if(backup==main){backup=null;close("unavailable");return;}
            backup.setMuted(true);
            backup.setVolume(0f);
            backup.setSurface(surface);
            backup.load(Uri.parse(gate.option.track.url));
            backup.play();
        }catch(RuntimeException|LinkageError failure){close("decoder unavailable");}
    }
    public void onSurfaceTextureUpdated(SurfaceTexture texture){
        if(!closed)painted=now();
    }
    public boolean onSurfaceTextureDestroyed(SurfaceTexture texture){close("surface lost");return true;}
    public void onSurfaceTextureSizeChanged(SurfaceTexture texture,int w,int h){}
    public void onViewDetachedFromWindow(View view){close("detached");}
    public void onViewAttachedToWindow(View view){}
    public void run(){
        if(current!=this || closed)return;
        try{
            long t=now();
            if(gate.denied || QualityGate.running!=gate || !gate.option.allowed() ||
               !parent.isShown() || parent.getWindowToken()==null || parent.getWindowVisibility()!=View.VISIBLE ||
               RefreshFocus.owner(root)!=main || associated(main)!=gate.owner || !StreamAds.covering() ||
               breaks.get(main)!=binding || binding.wrapper.get()==null || !main.isMuted() ||
               Support.watches(gate.owner.channel) || main.getState()!=Player.State.PLAYING){
                close(gate.denied?"playlist refused":"player no longer eligible");return;
            }
            boolean ok=gate.allowPicture(true,backup!=null && backup.getState()==Player.State.PLAYING,painted>0 && t-painted<1300,t);
            if(ok && !showing){
                showing=true;
                black.bringToFront();
                parent.removeView(cover);
                cover=null;
                if(!binding.muted){
                    backup.setVolume(main.getVolume());
                    backup.setMuted(false);
                }
                log("video rendered · "+Quality.format(gate.option.track)+(binding.muted?" · muted":""));
            }else if(!ok && (showing || t-gate.created>6500)){
                close(showing?"playback stalled":"no verified frame");return;
            }
            if(!parent.postDelayed(this,180))close("detached");
        }catch(RuntimeException|LinkageError failure){close("player unavailable");}
    }
    void close(String why){
        if(closed)return;
        closed=true;
        gate.denied=true;
        if(current==this)current=null;
        if(QualityGate.running==gate)QualityGate.running=null;
        try{parent.removeCallbacks(this);parent.removeOnAttachStateChangeListener(this);}catch(RuntimeException ignored){}
        try{if(backup!=null)backup.setMuted(true);}catch(RuntimeException|LinkageError ignored){}
        try{if(backup!=null)backup.release();}catch(RuntimeException|LinkageError ignored){}
        try{if(viewport!=null)viewport.setSurfaceTextureListener(null);}catch(RuntimeException ignored){}
        try{if(surface!=null)surface.release();}catch(RuntimeException ignored){}
        try{if(cover!=null && cover.getParent()==parent)parent.removeView(cover);}catch(RuntimeException ignored){}
        try{if(black!=null && black.getParent()==parent)parent.removeView(black);}catch(RuntimeException ignored){}
        log(why);
    }
}
