package io.github.sabopura.violatv.playback;
import android.view.View;
import android.view.ViewGroup;
import io.github.sabopura.violatv.ads.QualityRoute;

/** Match the specific ad view to the theatre and IVS instance currently on screen. */
public final class RefreshFocus {
    private RefreshFocus(){}
    /** This is the visible live presenter, never the channel of a previous
     * request. Both bridge calls use the typed live stream model. */
    public static void check(Object presenter){
        try{
            if(presenter==null || presenter!=OnScreen.presenter() ||
                    !PlayerEvents.applied(54) || !PlayerEvents.applied(105)){
                QualityRoute.reset();return;
            }
            String login=null;
            if(PlayerEvents.applied(123))login=StreamRhythm.channelOf(presenter);
            if(login==null && PlayerEvents.applied(112)){
                Object live=ChannelMemory.streamOf(presenter);
                if(live!=null)login=ChannelMemory.streamChannel(live);
            }
            QualityRoute.inspect(presenter,OnScreen.media(presenter),login);
        }catch(RuntimeException|LinkageError failed){QualityRoute.reset();}
    }
    public static Object owner(View bar){
        if(bar==null || bar.getWindowToken()==null)return null;
        Object presenter=OnScreen.presenter();
        View shown=OnScreen.view();
        if(presenter==null || shown==null || shown.getWindowToken()!=bar.getWindowToken())return null;
        ViewGroup theatre=OnScreen.theatre(shown);
        if(theatre==null || theatre!=OnScreen.theatre(bar))return null;
        return OnScreen.media(presenter);
    }
}
