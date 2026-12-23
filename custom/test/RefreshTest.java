package io.github.sabopura.violatv.ads;
import static io.github.sabopura.violatv.ads.StitchedAds.*;
import static io.github.sabopura.violatv.ads.Test.require;
import static io.github.sabopura.violatv.ads.QualityRefresh.*;
public class RefreshTest {
    public static void main(String[] args){
        require(tap(false,false,0)==FULL);
        require(tap(true,false,0)==RETRY);
        require(tap(true,true,450)==WAIT);
        require(tap(true,true,1100)==FULL);
        require(tap(true,false,1100)==RETRY);
        require(tap(true,true,6001)==RETRY);
        Rendition hd=ReserveTest.init(),sd=ReserveTest.init(),other=ReserveTest.init();
        sd.variant=Master.read(QualityTest.L).like(sd.variant);other.variant=sd.variant;
        other.stream.channel="other";
        STREAMS.put("test",sd.stream);
        seen(hd);
        require(!defer(sd.stream,sd));
        require(defer(sd.stream,sd));
        require(!defer(other.stream,other)&&!defer(other.stream,other));
        require(!defer(hd.stream,hd));
        require(!request(null)&&!request("missing"));
        hd.stream.restUntil=clock+10000;
        sd.stream.restUntil=clock+10000;
        hd.stream.reserve=new QualityReserve();
        hd.stream.reserve.next=clock+2200;
        hd.stream.quality=new Quality.Search();
        hd.stream.quality.next=clock+4500;
        Backup b=new Backup("site-ps4",Master.read(QualityTest.H));
        hd.stream.warming.add(b);
        require(request("TEST"));
        require(hd.stream.restUntil==1 && sd.stream.restUntil==clock+10000);
        require(hd.stream.reserve.next==0 && hd.stream.quality.next==0);
        require(hd.stream.warming.get(0)==b && STREAMS.get("test")==sd.stream);
        require(!request("test"));
        clock+=6600;
        require(!defer(sd.stream,sd));
        seen(hd);
        require(defer(sd.stream,sd));
        ended(hd);
        require(!defer(sd.stream,sd));
        System.out.println("PASS: guarded refresh, second-tap timing, in-place retry preserves warmed feeds, HD priority, overlapping low-res suppression, channel isolation and expiry.");
    }
}
