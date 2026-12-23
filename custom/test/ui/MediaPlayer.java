package com.amazonaws.ivs.player;
public interface MediaPlayer extends Player {
    class Builder {
        public Builder(android.content.Context c){}
        public MediaPlayer build(){return new FakePlayer();}
    }
}
