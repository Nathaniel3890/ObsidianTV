package io.github.sabopura.violatv.ads;
import android.view.*;
import android.widget.FrameLayout;
import android.graphics.SurfaceTexture;
import com.amazonaws.ivs.player.FakePlayer;
import io.github.sabopura.violatv.playback.*;
import io.github.sabopura.violatv.core.Settings;
import static io.github.sabopura.violatv.ads.StitchedAds.*;
import static io.github.sabopura.violatv.ads.Test.require;
import static io.github.sabopura.violatv.ads.QualityWindow.*;
import static io.github.sabopura.violatv.ads.GateTest.*;
public final class WindowTest {
    static final FakePlayer main=new FakePlayer();
    static final View root=new View();
    static final FrameLayout panel=new FrameLayout(root.getContext());
    static final SurfaceTexture surface=new SurfaceTexture();
    static Rendition r;
    static void setup(){
        RouteTest.clear();Support.path=RouteTest.LIST;
        FocusHarness.show(main,new ViewGroup(),root);
        FocusHarness.configure(true,RouteTest.LOGIN);
        RefreshFocus.check(main);clock+=2000;RefreshFocus.check(main);
        panel.token=FocusHarness.same;
        r=QualityRoute.find(RouteTest.VIDEO);
        require(r!=null);StreamAds.busy=true;
        QualityGate.offer(r,variant,Playlist.read(live),false);
    }
    static FakePlayer start(boolean muted){
        setup();begin(main,muted);notice(root,panel);
        require(current!=null && current.cover!=null && current.cover.getParent()==panel);
        current.onSurfaceTextureAvailable(surface,1080,600);
        FakePlayer backup=(FakePlayer)current.backup;
        require(backup.isMuted() && backup.getVolume()==0 && backup.address.equals(url));
        current.onSurfaceTextureUpdated(surface);current.run();
        require(!current.showing && backup.isMuted());
        require(QualityEdge.played(QualityRoute.request(url),live).equals(live));
        current.run();require(current.showing && current.cover==null && backup.isMuted()==muted);
        require(panel.kids.get(panel.kids.size()-1)==current.black);
        if(!muted)require(backup.getVolume()==main.getVolume());
        return backup;
    }
    public static void main(String[] args){
        setup();notice(root,panel);require(current==null);
        begin(main,false);Settings.rescue=false;notice(root,panel);require(current==null);
        Settings.rescue=true;main.muted=false;notice(root,panel);require(current==null);main.muted=true;end(main);
        FakePlayer first=start(false);
        end(new FakePlayer());require(!first.released);
        QualityWindow before=current;
        end(main);require(first.released && first.muted && current==null && panel.kids.isEmpty() && before.surface.released && QualityGate.running==null);
        before.run();require(current==null);
        System.out.println("PASS: simulated covered break. No offer without a matching muted player, no reveal before a validated IVS request plus frame, matching volume, exact end and cleanup.");
        FakePlayer second=start(true);
        require(QualityEdge.played(QualityRoute.request(url),live.replace(",live",",ad")).equals(QualityGate.STOP));
        current.run();require(second.released && current==null && panel.kids.isEmpty());end(main);
        FakePlayer third=start(false);
        FocusHarness.show(new FakePlayer(),new ViewGroup(),root);current.run();require(third.released && third.muted && current==null);end(main);
        FakePlayer fourth=start(false);current.onViewDetachedFromWindow(panel);require(fourth.released && current==null);end(main);
        FakePlayer fifth=start(false);clock+=1800;current.run();require(fifth.released && current==null);end(main);
        require(main.isMuted() && !main.released && main.getVolume()==0.65f);
        System.out.println("PASS: user mute preserved, subsequent backup ad rejected, switch, detach and frozen video release only the secondary decoder. No change to main volume or controls.");
    }
}
