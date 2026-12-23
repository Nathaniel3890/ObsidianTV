package io.github.sabopura.violatv.playback;
import android.view.*;
class OnScreen {
    static Object player;static View shown;
    static java.util.WeakHashMap<View,ViewGroup> rooms=new java.util.WeakHashMap<>();
    static Object media(Object presenter){return presenter;}
    static Object presenter(){return player;}
    static View view(){return shown;}
    static ViewGroup theatre(View v){return rooms.get(v);}
}
class PlayerEvents {static boolean bound; static boolean applied(int i){return bound;}}
class Reload {static boolean on(){return false;} static boolean live(Object p){return false;} static void reload(Object p,View v){}}
class ChannelMemory {static Object streamOf(Object p){return p;} static String streamChannel(Object p){return StreamRhythm.login;} static String channelOf(Object p){return StreamRhythm.login;}}
class StreamRhythm {static String login;static String channelOf(Object p){return login;}}
class Tools {static boolean available(String tool){return false;} static View control(String name){return null;}}
