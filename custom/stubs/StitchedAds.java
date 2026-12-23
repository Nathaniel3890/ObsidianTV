package io.github.sabopura.violatv.ads;
import java.util.*;
import java.util.concurrent.*;
import java.io.IOException;
// Compile-time bindings and deterministic offline transport. Excluded from the APK.
class PlaylistProxy { static boolean active=false; static boolean on(){return active;} }
class StreamAds {
    static boolean busy,enabled=true;
    static int restores;
    static boolean on(){return enabled;}
    static boolean covering(){return busy;}
    static Object media(Object player){return player;}
    static void cover(android.view.View root,String countdown){if(countdown!=null)throw new AssertionError();restores++;QualityOverlay.filter(root,countdown);}
}
class Support {static String path,login; static String pathOf(Object media){return path;} static boolean excepted; static boolean watches(String channel){return excepted;} static String channelOfPlayer(Object media){return login;}}
class StitchedAds {
    static final Map<String,Object> STREAMS=new HashMap<>(), AVOIDED_ON=new HashMap<>(), PLAYER_AD_EPOCH=new HashMap<>();
    static final Map<String,Rendition> RENDITIONS=new HashMap<>();
    static int epoch;
    static int playerAdEpoch(String channel){return epoch;}
    static boolean enabled=true;
    static boolean on(){return enabled;}
    static long clock=1000000;
    static boolean realtime;
    static long now(){return realtime?System.nanoTime()/1000000L:clock;}
    static final ThreadPoolExecutor POOL=(ThreadPoolExecutor)Executors.newFixedThreadPool(4);
    static Map<String,String> masters=new ConcurrentHashMap<>();
    static Map<String,Integer> delays=new ConcurrentHashMap<>();
    static volatile String lastWinnerType;
    static volatile long lastWinnerAt;
    static class Stream {
        Stream(){}
        Stream(String channel,String master,String opened){this.channel=channel;this.master=master;this.opened=opened;}
        Map<String,Long> audioMiss;
        volatile long restUntil;int breakTrace; QualityStandby standby; QualityPublic.Rotation rotation; QualityReserve reserve; Quality.Search quality; String channel="test",master="original",opened="original"; Backup backup; List<Backup> warming=new ArrayList<>(); Set<String> refused=new HashSet<>(); }
    static class Rendition {
        QualityGate gate;
        boolean renumbered, adServed, inBreak;
        volatile QualityEdge edge;
        QualityCue cue;
        final TreeSet<Long> liveCues=new TreeSet<>();
        Rendition(){}
        Rendition(Stream stream,Master.Variant variant){this.stream=stream;this.variant=variant;}
        Stream stream; long first=-1, served=-1; Master.Variant variant=new Master.Variant("", "chunked",1080,5000000,"avc1"); }
    static class Ready {Backup backup; Master.Variant variant; Playlist playlist; Ready(Backup b,Master.Variant v, Playlist p){backup=b;variant=v;playlist=p;} }
    static class Backup {String type,key; Master master; Backup(String type,String key, Master master){this(type,master);this.key=key;} Backup(String type, Master master){this.key=type;this.type=type;this.master=master;}}
    static void rememberWarming(Stream s,Backup b){if(s.warming.size()<3)s.warming.add(b);}
    static Ready activateBackup(Stream s,Rendition r,Ready b){s.backup=b.backup;return b;}
    static byte[] all(java.io.InputStream i,int m,long u)throws IOException{throw new IOException("network disabled in tests");}
    static String text(byte[] b)throws IOException{
        if(b.length>1 && b[0]==31 && b[1]==(byte)139)throw new IOException();
        return new String(b,java.nio.charset.StandardCharsets.UTF_8);
    }
    static byte[] bytes(String str,byte[] like)throws IOException{
        return str.getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }
    static String mockOutput;
    static Playlist received;
    static String served(Rendition r,Playlist p){received=p;return mockOutput;}
    static int lowCalls;
    static java.util.concurrent.atomic.AtomicInteger standbyTokens=new java.util.concurrent.atomic.AtomicInteger();
    static String low;
    static String master, media, fail="", request;
    static String[] token(String c,String t,long until)throws IOException{
        standbyTokens.incrementAndGet();
        if(fail.equals("access"))throw new IOException("sensitive mock URL");
        return new String[]{"sample&v", "test"};
    }
    static String fetchText(String u,String post,int size,long until,String type)throws IOException{
        boolean first=u.contains("usher.ttvnw.net");
        if(first){
            request=u;
            Integer d=delays.get(type);
            if(d!=null)try{Thread.sleep(d);}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IOException();}
            if(masters.containsKey(type))return masters.get(type);
        }
        if(fail.equals(first?"master":"media"))throw new IOException("sensitive mock URL");
        if(u.endsWith("/low.m3u8")){lowCalls++;return low;}
        return first?master:media;
    }
}
