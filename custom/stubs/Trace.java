package io.github.sabopura.violatv.core;
public final class Trace {
    public static final StringBuilder logged=new StringBuilder();
    public static boolean on(){return true;}
    public static synchronized void note(int id,String line){logged.append(line).append('\n');}
}
