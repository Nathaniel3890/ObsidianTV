package com.amazonaws.ivs.player;
// Only compiled for type checking. The host supplies these interfaces.
public interface Player {
    public enum State {PLAYING,BUFFERING,READY,ENDED,IDLE}
    void setMuted(boolean value);
    boolean isMuted();
    void setVolume(float v);
    float getVolume();
    void setSurface(android.view.Surface surface);
    void load(android.net.Uri path);
    void play();
    void release();
    State getState();
}
