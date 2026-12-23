package io.github.sabopura.violatv.ads;
import static io.github.sabopura.violatv.ads.StitchedAds.*;
import static io.github.sabopura.violatv.ads.Test.require;
import io.github.sabopura.violatv.core.Settings;
import io.github.sabopura.violatv.core.Trace;
import java.util.*;

public class OpeningTest {
    public static void main(String[] args){
        String c="Sample_Login",normal="mobile_player",discovery="mobile_feed";
        require(QualityOpening.direct(c,normal).equals(discovery));
        require(QualityOpening.live(c,"autoplay").equals(discovery));
        require(QualityOpening.preload(c,normal).equals(discovery));
        require(QualityOpening.direct(c,discovery).equals(discovery));
        for(String key:new String[]{"clips","android_pip","background_audio","picture-by-picture","other","prime_video_on_twitch_mobile"})
            require(QualityOpening.live(c,key).equals(key));
        for(String name:new String[]{"a.b","",null,"a/b"})require(QualityOpening.direct(name,normal).equals(normal));
        System.out.println("PASS: normal stream, async stream and preload switch to mobile_feed. Existing feed, special players and invalid names untouched.");
        Settings.direct=false;require(QualityOpening.live(c,normal).equals(normal));Settings.direct=true;
        Support.excepted=true;require(QualityOpening.direct(c,normal).equals(normal));Support.excepted=false;
        enabled=false;require(QualityOpening.preload(c,normal).equals(normal));enabled=true;
        Settings.nativeEnabled=false;require(QualityOpening.direct(c,normal).equals(normal));Settings.nativeEnabled=true;
        PlaylistProxy.active=true;Settings.server="custom";
        require(QualityOpening.direct(c,normal).equals(normal));
        Settings.server="public_ads_only";require(QualityOpening.live(c,normal).equals(discovery));
        require(!Trace.logged.toString().contains(c) && standbyTokens.get()==0);
        String[] prior=new String[30];prior[29]="earlier";
        String[] next=QualityOpening.keys(prior);
        require(next.length==32 && "earlier".equals(next[29]) && next[30].equals("ads.stitched.discovery"));
        require(QualityOpening.defaults(new boolean[30])[30] && QualityOpening.defaults(new boolean[30])[31]);
        require(QualityOpening.groups(new int[30])[31]==54);
        System.out.println("PASS: opt-out, allowlisted channels, paused stream feature, custom mode and Android-player switch. Both new settings appended and no extra opening request.");
        // Reproduce the December 21 report: all 7 HD profiles unavailable for a
        // fresh check. The other 8 were each retried five times within a minute.
        Stream s=new Stream();
        Rendition r=new Rendition();r.stream=s;
        for(String key:QualityRetry.ORDER)s.refused.add(key);
        List<String> remaining=Continuity.candidates(s,0,6);
        require(remaining.size()==8 && remaining.get(0).equals("autoplay"));
        Set<String> hd=new HashSet<>();
        int count=0;
        for(int i=0;i<5;i++){
            List<String> fresh=QualityRetry.plan(s,r,remaining);
            if(i==0)require(fresh.get(0).equals(discovery));
            require(new HashSet<>(fresh).size()==3);
            count+=fresh.size();
            hd.addAll(fresh.subList(0,2));
            clock+=11500;
        }
        require(count==15 && hd.equals(new HashSet<>(Arrays.asList(QualityRetry.ORDER))));
        QualityRetry.clear(s);s.refused.clear();
        List<String> all=Continuity.candidates(s,0,6);
        require(QualityRetry.plan(s,r,all)==all);
        r.variant=new Master.Variant("","audio_only",0,0,"");
        clock+=11500;require(QualityRetry.plan(s,r,remaining)==remaining);
        System.out.println("PASS: five modeled all-HD-held retry rounds use 15 fresh profiles including all 7 HD profiles, versus 40 from the same lower-priority set. Initial search and audio state preserved.");
    }
}
