package io.github.sabopura.violatv.ads;

import android.view.View;
import io.github.sabopura.violatv.playback.RefreshFocus;
import io.github.sabopura.violatv.core.Trace;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.WeakHashMap;

/** These hooks run on the UI thread. New ads invalidate late screen updates.
 * A selected playlist or a timer cannot release the overlay through this path. */
public final class QualityOverlay {
    private static final WeakHashMap<View,WeakReference<Object>> covered=new WeakHashMap<>();
    private static final WeakHashMap<View,WeakReference<Object>> released=new WeakHashMap<>();
    private static long expiry;
    private static void note(String message){if(Trace.on())Trace.note(56,message);}
    public static void reset(){released.clear();expiry=0;}
    public static void loading(){reset();covered.clear();}
    public static String filter(View root,String countdown){
        if(root==null)return countdown;
        try{
            if(countdown==null){
                covered.remove(root);released.remove(root);return null;
            }
            Object media=RefreshFocus.owner(root);
            WeakReference<Object> last=released.get(root);
            if(last!=null && media!=null && media==last.get() && StitchedAds.now()<expiry &&
                    !StreamAds.covering() && StitchedAds.on() && StreamAds.on())return null;
            released.remove(root);
            if(media==null)covered.remove(root);
            else{
                WeakReference<Object> old=covered.get(root);
                if(old==null || old.get()!=media)covered.put(root,new WeakReference<>(media));
            }
        }catch(RuntimeException|LinkageError unavailable){covered.remove(root);}
        return countdown;
    }
    // Called only by the player's twitch-stream-source=live callback,
    // after StreamAds.end has restored the saved mute state for this player.
    public static void live(Object player){
        try{
            if(!StitchedAds.on() || !StreamAds.on())return;
            Object media=StreamAds.media(player);
            if(media==null || StreamAds.covering())return;
            for(View root:new ArrayList<View>(covered.keySet())){
                WeakReference<Object> previous=covered.get(root);
                if(root==null || previous==null || previous.get()!=media || RefreshFocus.owner(root)!=media)continue;
                // Use the original restoration path for the shield, notice, and child views.
                StreamAds.cover(root,null);
                covered.remove(root);
                released.put(root,new WeakReference<>(media));
                expiry=StitchedAds.now()+8000;
                note("player confirmed live · cleared matching countdown");
            }
        }catch(RuntimeException|LinkageError unavailable){
            note("live cue · cover left to normal player controls");
        }
    }
    public static void announced(){
        if(StreamAds.covering())note("live cue received during covered playback");
    }
}
