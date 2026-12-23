package io.github.sabopura.violatv.ads;

import io.github.sabopura.violatv.core.Settings;
import io.github.sabopura.violatv.core.Trace;
import java.util.Arrays;

/** Three pre-existing live request builders all pass a channel login and the
 * unmodified Twitch player enum. Nothing else in the query is touched. */
public final class QualityOpening {
    private QualityOpening(){}
    public static String direct(String login,Object type){return choose(login,type,"stream");}
    public static String live(String login,Object type){return choose(login,type,"live");}
    public static String preload(String login,Object type){return choose(login,type,"preload");}
    static String choose(String login,Object type,String route){
        String original=type.toString();
        try{
            if(!Settings.checked(30) || !StitchedAds.on() || !Settings.working(8) ||
                    login==null || !login.matches("[A-Za-z0-9_]{1,64}") ||
                    !QualityRoute.supportedMode() || Support.watches(login))return original;
            if(!"mobile_player".equals(original) && !"preview_theatre_mode".equals(original) &&
                    !"autoplay".equals(original) && !"mobile_feed".equals(original))return original;
            if(Trace.on())Trace.note(54,"opening "+route+" · "+original+
                    ("mobile_feed".equals(original)?" unchanged":" to mobile_feed"));
            return "mobile_feed";
        }catch(RuntimeException|LinkageError unavailable){return original;}
    }
    public static String[] keys(String[] base){
        return append(base,"ads.stitched.discovery","ads.stitched.backup_player");
    }
    public static String[] english(String[] base){
        return append(base,"Open live streams with the Discovery Feed profile","Play a clean backup over the countdown (uses extra data)");
    }
    public static String[] japanese(String[] base){
        return append(base,"発見フィードの設定でライブ配信を開く","広告中は予備プレーヤーで配信を再生する（通信量が増えます）");
    }
    private static String[] append(String[] src,String x,String y){
        String[] result=Arrays.copyOf(src,src.length+2);
        result[src.length]=x; result[src.length+1]=y;
        return result;
    }
    public static int[] groups(int[] src){
        int[] result=Arrays.copyOf(src,src.length+2);
        result[src.length]=54; result[src.length+1]=54;
        return result;
    }
    public static boolean[] defaults(boolean[] src){
        boolean[] result=Arrays.copyOf(src,src.length+2);
        result[src.length]=true;result[src.length+1]=true;
        return result;
    }
}
