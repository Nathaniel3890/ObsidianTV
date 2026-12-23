package io.github.sabopura.violatv.ads;
/** Anonymous alternates only. First six are the full-picture group used by the upstream scheduler. */
public final class Profiles {
    public static String[] order(){
        return new String[]{"site-android","mobile_feed","frontpage","site","site-ios","site-ps5",
            "autoplay","pbp-android","channel_home_live","mobile_web","picture-by-picture","embed","popout","thunderdome","site-ps4"};
    }
    public static String platform(String type){
        if("site-ios".equals(type))return "ios";
        if("site-ps4".equals(type))return "ps4";
        if("site-ps5".equals(type))return "ps5";
        if("mobile_feed".equals(type)||"autoplay".equals(type)||"site-android".equals(type)||"pbp-android".equals(type))return "android";
        return "web";
    }
    public static String player(String type){
        if("pbp-android".equals(type))return "picture-by-picture";
        if("site-android".equals(type)||"site-ios".equals(type)||"site-ps5".equals(type)||"site-ps4".equals(type))return "site";
        return type;
    }
    public static void forget(String channel){
        if(channel==null||channel.isEmpty())return;
        QualityRoute.forget(channel);
        StitchedAds.STREAMS.remove(channel);
        StitchedAds.AVOIDED_ON.remove(channel);
        StitchedAds.PLAYER_AD_EPOCH.remove(channel);
    }
}
