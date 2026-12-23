package io.github.sabopura.violatv.ads;
import android.view.*;
import io.github.sabopura.violatv.playback.FocusHarness;
import io.github.sabopura.violatv.playback.RefreshFocus;
import static io.github.sabopura.violatv.ads.StitchedAds.*;
import static io.github.sabopura.violatv.ads.Test.require;
public class ScreenTest {
    public static void main(String[] args){
        RouteTest.clear();
        Object first=new Object(),second=new Object();
        Support.path=RouteTest.LIST;
        FocusHarness.show(first,new ViewGroup(),new View());
        FocusHarness.configure(true,RouteTest.LOGIN);
        RefreshFocus.check(first);
        require(QualityRoute.request(RouteTest.VIDEO)==null);
        clock+=2000;
        RefreshFocus.check(first);
        require(QualityRoute.request(RouteTest.VIDEO)!=null);
        FocusHarness.show(second,new ViewGroup(),new View());
        RefreshFocus.check(first);
        require(QualityRoute.request(RouteTest.VIDEO)==null);
        RefreshFocus.check(second);
        FocusHarness.configure(true,null);
        clock+=2000;RefreshFocus.check(second);
        require(QualityRoute.request(RouteTest.VIDEO)==null);
        FocusHarness.configure(false,RouteTest.LOGIN);
        RefreshFocus.check(second);
        clock+=2000;RefreshFocus.check(second);
        require(QualityRoute.request(RouteTest.VIDEO)==null);
        System.out.println("PASS: on-screen bridge observes a stable live channel, rejects previous presenters, unavailable bridges and missing channel models.");
    }
}
