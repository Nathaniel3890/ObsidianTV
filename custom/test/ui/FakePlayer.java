package com.amazonaws.ivs.player;
public class FakePlayer implements MediaPlayer {
    public State state=State.PLAYING;
    public boolean muted=true,released;
    public float level=0.65f;
    public String address;
    public State getState(){return state;}
    public boolean isMuted(){return muted;}
    public void setMuted(boolean m){muted=m;}
    public float getVolume(){return level;}
    public void setVolume(float f){level=f;}
    public void setSurface(android.view.Surface s){}
    public void load(android.net.Uri uri){address=uri.url;}
    public void play(){state=State.PLAYING;}
    public void release(){released=true;}
}
