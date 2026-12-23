package io.github.sabopura.violatv.core;

/** Selected length and one immutable running interval. The wall deadline
 * survives a restart. An elapsed deadline also bounds in-process clock changes.
 * A zero deadline always means stopped, even with Continuous selected. */
final class LogWindow {
    static final int[] LENGTHS={30,60,180,360,0};
    static final long MIN=60000L;
    static final long FOREVER=Long.MAX_VALUE;
    private static final String[] EN={"30 minutes","1 hour","3 hours","6 hours","Continuous"};
    private static final String[] JA={"30 分","1 時間","3 時間","6 時間","連続"};
    final int minutes;
    final long until,elapsedUntil;
    private LogWindow(int minutes,long until,long elapsedUntil){
        this.minutes=minutes;this.until=until;this.elapsedUntil=elapsedUntil;
    }
    static int index(int length){
        for(int i=0;i<LENGTHS.length;i++)if(length==LENGTHS[i])return i;
        return -1;
    }
    static String label(int minutes,boolean ja){
        return (ja?JA:EN)[Math.max(0,index(minutes))];
    }
    static String[] labels(boolean ja){
        String[] options=(ja?JA:EN).clone();
        options[4]+=ja?"（手動で停止）":" (until turned off)";
        return options;
    }
    static LogWindow off(int minutes){
        return new LogWindow(index(minutes)<0?30:minutes,0,0);
    }
    static LogWindow start(int minutes,long now,long elapsed){
        if(index(minutes)<0)return off(30);
        if(minutes==0)return new LogWindow(0,FOREVER,FOREVER);
        long span=minutes*MIN;
        return new LogWindow(minutes,now+span,elapsed+span);
    }
    static LogWindow load(int minutes,long until,long now,long elapsed){
        if(index(minutes)<0)return off(30);
        if(until==0)return off(minutes);
        if(minutes==0)return until==FOREVER?start(0,now,elapsed):off(30);
        long span=minutes*MIN;
        if(until<=now || until-now>span+MIN)return off(minutes);
        return new LogWindow(minutes,until,elapsed+Math.min(span,until-now));
    }
    long left(long now,long elapsed){
        if(until==0)return 0;
        if(minutes==0)return FOREVER;
        long wall=until-now;
        if(wall<=0 || wall>minutes*MIN+MIN || elapsed>=elapsedUntil)return 0;
        return Math.min(wall,elapsedUntil-elapsed);
    }
    static String time(int wholeMinutes,boolean ja){
        int h=wholeMinutes/60,m=wholeMinutes%60;
        if(h==0)return m+(ja?" 分":" min");
        return h+(ja?" 時間":" hr")+(m==0?"":" "+m+(ja?" 分":" min"));
    }
}
