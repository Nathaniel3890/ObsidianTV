package io.github.sabopura.violatv.ads;
import io.github.sabopura.violatv.danmaku.RefreshLayout;
import java.io.*;
import java.util.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import org.xml.sax.InputSource;
public class Test {
    static void require(boolean b){if(!b)throw new AssertionError();}
    static Document parse(String xml)throws Exception{
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
    }
    public static void main(String[] args)throws Exception{
        String tag="io.github.sabopura.violatv.playback.RefreshButton";
        Document d=parse("<Row xmlns:android='a' xmlns:t='t'><Prev android:id='@id/prev' t:layout_constraintEnd_toStartOf='@id/settings_button'/><Gear android:id='@+id/settings_button' android:layout_height='48dp' t:layout_constraintTop_toTopOf='parent' t:layout_constraintStart_toEndOf='@id/prev'/></Row>");
        RefreshLayout.insert(d);
        RefreshLayout.insert(d);
        require(d.getElementsByTagName(tag).getLength()==1);
        Element b=(Element)d.getElementsByTagName(tag).item(0);
        require(b.getAttribute("android:layout_height").equals("48dp"));
        require(b.getAttribute("t:layout_constraintEnd_toStartOf").equals("@id/settings_button"));
        require(b.getAttribute("t:layout_constraintStart_toEndOf").equals("@id/prev"));
        require(((Element)b.getPreviousSibling()).getAttribute("t:layout_constraintEnd_toStartOf").equals("@id/obsidian_full_refresh"));
        require(((Element)b.getNextSibling()).getAttribute("t:layout_constraintStart_toEndOf").equals("@id/obsidian_full_refresh"));
        Document missing=parse("<Row/>");
        RefreshLayout.insert(missing);
        require(missing.getElementsByTagName(tag).getLength()==0);
        Set<String> pairs=new LinkedHashSet<>();
        for(String key:Profiles.order())require(pairs.add(Profiles.platform(key)+"/"+Profiles.player(key)));
        require(pairs.size()==15&&pairs.contains("android/site")&&pairs.contains("web/site")&&pairs.contains("android/picture-by-picture"));
        for(Map<String,Object> m:Arrays.asList(StitchedAds.STREAMS,StitchedAds.PLAYER_AD_EPOCH,StitchedAds.AVOIDED_ON)){
            m.put("a",true);m.put("b",true);
        }
        Profiles.forget(null);Profiles.forget("");
        require(StitchedAds.STREAMS.size()==2);
        Profiles.forget("a");
        for(Map<String,Object> m:Arrays.asList(StitchedAds.STREAMS,StitchedAds.PLAYER_AD_EPOCH,StitchedAds.AVOIDED_ON))
            require(!m.containsKey("a")&&m.containsKey("b"));
        System.out.println("PASS: layout chain, duplicate/missing gear safety, 15 unique profile pairs, channel-local reset.");
        if(args.length>0){
            Class<?> k=Class.forName("io.github.sabopura.violatv.danmaku.DanmakuButtonPatchKt");
            require((Boolean)k.getMethod("placeDanmakuButton",Document.class).invoke(null,d));
            require(b.getAttribute("t:layout_constraintEnd_toStartOf").equals("@id/violatv_danmaku_button"));
            System.out.println("PASS: existing Danmaku placement after adding refresh.");
        }
    }
}
