package io.github.sabopura.violatv.playback;
import android.view.*;
import android.os.IBinder;
public final class FocusHarness {
    public static void configure(boolean bound,String login){PlayerEvents.bound=bound;StreamRhythm.login=login;}
    public static final IBinder same=new IBinder(){};
    public static final IBinder wrong=new IBinder(){};
    public static void show(Object media,ViewGroup theatre,View root){
        OnScreen.player=media;
        OnScreen.shown=new View();
        OnScreen.shown.token=same;
        OnScreen.rooms.put(OnScreen.shown,theatre);
        OnScreen.rooms.put(root,theatre);
        root.token=same;
    }
    public static void preview(View other){
        other.token=same;
        OnScreen.rooms.put(other,new ViewGroup());
    }
}
