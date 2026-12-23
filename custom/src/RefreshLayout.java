package io.github.sabopura.violatv.danmaku;
import org.w3c.dom.*;
import java.util.ArrayList;

/** Add a separate control to the same native row as Twitch settings. Danmaku is inserted afterward. */
public final class RefreshLayout {
    private static final String ID = "obsidian_full_refresh";
    private static final String CLASS = "io.github.sabopura.violatv.playback.RefreshButton";
    private static Attr constraint(Element e,String suffix) {
        NamedNodeMap a=e.getAttributes();
        for(int i=0;i<a.getLength();i++){
            Attr attr=(Attr)a.item(i);
            if(attr.getName().endsWith(":layout_constraint"+suffix)) return attr;
        }
        return null;
    }
    private static boolean id(String value,String name){
        return value.equals("@id/"+name)||value.equals("@+id/"+name);
    }
    public static void insert(Document doc){
        NodeList list=doc.getElementsByTagName("*");
        Element gear=null;
        String prefix="app:";
        ArrayList<Element> nodes=new ArrayList<>();
        for(int i=0;i<list.getLength();i++){
            Element e=(Element)list.item(i);
            nodes.add(e);
            String name=e.getAttribute("android:id");
            if(id(name,ID))return;
            if(id(name,"settings_button")){
                if(gear!=null)return;
                gear=e;
            }
            Attr top=constraint(e,"Top_toTopOf");
            if(top!=null)prefix=top.getName().split(":")[0]+":";
        }
        if(gear==null)return;
        Element b=doc.createElement(CLASS);
        b.setAttribute("android:id","@+id/"+ID);
        b.setAttribute("android:visibility","gone");
        b.setAttribute("android:layout_width","44dp");
        b.setAttribute("android:layout_height",gear.getAttribute("android:layout_height"));
        for(String side:new String[]{"Top_toTopOf","Top_toBottomOf","Bottom_toBottomOf","Bottom_toTopOf","Start_toEndOf"}){
            Attr a=constraint(gear,side);
            if(a!=null){
                b.setAttribute(a.getName(),a.getValue());
                if(side.equals("Start_toEndOf"))a.setValue("@id/"+ID);
            }
        }
        for(Element e:nodes){
            if(e==gear || !gear.getParentNode().equals(e.getParentNode()))continue;
            Attr a=constraint(e,"End_toStartOf");
            if(a!=null&&id(a.getValue(),"settings_button"))a.setValue("@id/"+ID);
        }
        b.setAttribute(prefix+"layout_constraintEnd_toStartOf","@id/settings_button");
        gear.getParentNode().insertBefore(b,gear);
    }
}
