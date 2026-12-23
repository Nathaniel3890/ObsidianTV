package io.github.sabopura.violatv.playback;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.*;
import android.widget.Toast;
import io.github.sabopura.violatv.ads.Profiles;
import io.github.sabopura.violatv.ads.QualityRefresh;
import java.lang.ref.WeakReference;

public final class RefreshButton extends View implements ViewTreeObserver.OnPreDrawListener, View.OnClickListener, View.OnLongClickListener {
    // Bound to v1.5.3 generated Features, checked at assembly time.
    private static final int MEMORY=112, RHYTHM=123;
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arc=new RectF(-8,-8,8,8);
    private View gear;
    private long last=-2000, nextCheck;
    private boolean eligible;
    private WeakReference<Object> retryPlayer;
    private String retryChannel;
    private long retryAt;
    public RefreshButton(Context c,AttributeSet attrs){
        super(c,attrs);
        setContentDescription("Full refresh live stream");
        setFocusable(true);
        setOnClickListener(this);
        setOnLongClickListener(this);
        ink.setColor(Color.WHITE);
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeCap(Paint.Cap.ROUND);
        ink.setStrokeWidth(2.1f);
        ink.setShadowLayer(2,0,1,0x88000000);
    }
    protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        int id=getResources().getIdentifier("settings_button","id",getContext().getPackageName());
        if(id!=0 && getParent() instanceof View)gear=((View)getParent()).findViewById(id);
        nextCheck=0;
        eligible=false;
        getViewTreeObserver().addOnPreDrawListener(this);
    }
    protected void onDetachedFromWindow(){
        ViewTreeObserver o=getViewTreeObserver();
        if(o.isAlive())o.removeOnPreDrawListener(this);
        retryPlayer=null;retryChannel=null;
        gear=null;
        super.onDetachedFromWindow();
    }
    private boolean current(){
        return gear!=null && Tools.available("reload") && Tools.control("settings_button")==gear;
    }
    public boolean onPreDraw(){
        boolean visible=gear!=null && gear.getVisibility()==VISIBLE;
        if(visible){
            long now=SystemClock.uptimeMillis();
            if(now>=nextCheck){
                nextCheck=now+300;
                try{eligible=current();}catch(RuntimeException|LinkageError e){eligible=false;}
            }
            if(getAlpha()!=gear.getAlpha())setAlpha(gear.getAlpha());
        }else nextCheck=0;
        int want=visible && eligible ? VISIBLE : GONE;
        if(getVisibility()!=want)setVisibility(want);
        return true;
    }
    private String channelFor(Object presenter){
        String channel=null;
        try{
            if(PlayerEvents.applied(MEMORY))channel=ChannelMemory.channelOf(presenter);
            if(channel==null && PlayerEvents.applied(RHYTHM))channel=StreamRhythm.channelOf(presenter);
            if(channel==null)channel=QualityRefresh.channel(OnScreen.media(presenter));
        }catch(RuntimeException|LinkageError ignored){}
        return channel;
    }
    public boolean onLongClick(View unused){
        try{
            if(!current())return true;
            Object player=OnScreen.presenter();
            String channel=channelFor(player);
            String text=io.github.sabopura.violatv.ads.Quality.status(channel);
            Toast.makeText(getContext(),text,Toast.LENGTH_LONG).show();
        }catch(RuntimeException|LinkageError ignored){}
        return true;
    }
    public void onClick(View unused){
        long now=SystemClock.uptimeMillis();
        if(now-last<2000)return;
        try{
            if(!current())return;
            Object player=OnScreen.presenter();
            View shown=OnScreen.view();
            if(player==null || shown==null)return;
            String channel=channelFor(player);
            boolean same=retryPlayer!=null && retryPlayer.get()==player &&
                (channel==null?retryChannel==null:channel.equals(retryChannel));
            int action=QualityRefresh.tap(QualityRefresh.covered(),same,now-retryAt);
            if(action==QualityRefresh.WAIT)return;
            if(action==QualityRefresh.RETRY){
                retryAt=now;
                retryPlayer=new WeakReference<>(player);
                retryChannel=channel;
                boolean requested=QualityRefresh.request(channel);
                Toast.makeText(getContext(),(requested?"Retry queued. ":"Stream kept open. ")+
                    "Tap again within 6s to reload. Ads may restart.",Toast.LENGTH_LONG).show();
                return;
            }
            retryPlayer=null;
            retryChannel=null;
            last=now;
            Profiles.forget(channel);
            animate().rotationBy(360).setDuration(450).start();
            Reload.reload(player,shown);
        }catch(RuntimeException|LinkageError e){
            Toast.makeText(getContext(),"Could not refresh. Reopen the channel.",Toast.LENGTH_SHORT).show();
        }
    }
    protected void onDraw(Canvas c){
        super.onDraw(c);
        c.save();
        c.translate(getWidth()/2f,getHeight()/2f);
        float size=Math.min(getResources().getDisplayMetrics().density,Math.min(getWidth(),getHeight())/25f);
        c.scale(size,size);
        ink.setColor(isPressed()||isFocused()?0xffbe9aff:Color.WHITE);
        c.drawArc(arc,20,295,false,ink);
        c.drawLine(5.7f,-5.7f,5.7f,-11f,ink);
        c.drawLine(5.7f,-5.7f,0.4f,-5.7f,ink);
        c.restore();
    }
}
