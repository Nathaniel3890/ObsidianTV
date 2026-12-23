package io.github.sabopura.violatv.ads;
import android.view.*;
import io.github.sabopura.violatv.playback.FocusHarness;
import static io.github.sabopura.violatv.ads.Test.require;
import static io.github.sabopura.violatv.ads.QualityOverlay.*;
import static io.github.sabopura.violatv.ads.StitchedAds.*;
public class OverlayTest {
    public static void main(String[] args){
        View root=new View(),preview=new View();
        Object media=new Object(),other=new Object();
        ViewGroup theatre=new ViewGroup();
        String ad="2:52";
        FocusHarness.show(media,theatre,root);FocusHarness.preview(preview);
        require(filter(root,ad)==ad && filter(preview,ad)==ad);
        live(other);require(StreamAds.restores==0);
        StreamAds.busy=true;live(media);require(StreamAds.restores==0);
        StreamAds.busy=false;
        root.token=FocusHarness.wrong;live(media);require(StreamAds.restores==0);
        root.token=null;live(media);require(StreamAds.restores==0);
        FocusHarness.show(other,theatre,root);
        live(media);live(other);require(StreamAds.restores==0);
        FocusHarness.show(media,theatre,root);
        require(filter(root,ad)==ad);
        live(media);require(StreamAds.restores==1 && filter(root,ad)==null && filter(preview,ad)==ad);
        live(media);require(StreamAds.restores==1);
        System.out.println("PASS: live callback clears only its own covered player. Detached, other-window, re-bound, other-player and preview events do not clear it.");
        reset();require(filter(root,ad)==ad);
        live(media);require(StreamAds.restores==2 && filter(root,ad)==null);
        clock+=8001;require(filter(root,ad)==ad);
        live(media);require(StreamAds.restores==3 && filter(root,ad)==null);
        loading();require(filter(root,ad)==ad);
        filter(root,null);live(media);require(StreamAds.restores==3);
        require(filter(root,ad)==ad);enabled=false;live(media);require(StreamAds.restores==3);
        enabled=true;StreamAds.enabled=false;live(media);require(StreamAds.restores==3);
        System.out.println("PASS: stale same-view refresh suppressed briefly. A new ad, normal dismissal, load or disabled feature takes precedence. No force-unmute call.");
    }
}
