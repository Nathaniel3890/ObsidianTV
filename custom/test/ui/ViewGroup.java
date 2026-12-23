package android.view;
import java.util.*;
public class ViewGroup extends View implements ViewParent {
    public final List<View> kids=new ArrayList<>();
    public static class LayoutParams { public LayoutParams(int w,int h){} }
    public void addView(View v,LayoutParams p){addView(v,kids.size(),p);}
    public void addView(View v,int i,LayoutParams p){kids.add(i,v);v.parent=this;}
    public void removeView(View v){kids.remove(v);v.parent=null;}
}
