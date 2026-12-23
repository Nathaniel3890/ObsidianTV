package io.github.sabopura.violatv.core;
// Mock settings only, never merged.
public final class Settings {
    public static volatile String server = "luminous_asia";
    public static boolean direct=true,rescue=true,nativeEnabled=true;
    public static boolean checked(int i){if(i==30)return direct;if(i==31)return rescue;throw new AssertionError();}
    public static boolean working(int i){if(i!=8)throw new AssertionError();return nativeEnabled;}
    public static String choice(int i){if(i!=30)throw new AssertionError();return server;}
}
