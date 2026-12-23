package android.view;
import android.os.IBinder;
import android.content.Context;
public class View {
    public IBinder token;
    public boolean shown=true;
    public int width=1080,height=600;
    public ViewGroup parent;
    public View(){}
    public View(Context c){}
    public interface OnAttachStateChangeListener{
       void onViewAttachedToWindow(View v);
       void onViewDetachedFromWindow(View v);
    }
    public IBinder getWindowToken(){return token;}
    public int getWindowVisibility(){return 0;}
    public boolean isHardwareAccelerated(){return true;}
    public boolean isShown(){return shown;}
    public int getWidth(){return width;}
    public int getHeight(){return height;}
    public Context getContext(){return new Context();}
    public void addOnAttachStateChangeListener(OnAttachStateChangeListener l){}
    public void removeOnAttachStateChangeListener(OnAttachStateChangeListener l){}
    public boolean postDelayed(Runnable r,long time){return true;}
    public boolean removeCallbacks(Runnable r){return true;}
    public void setClickable(boolean clickable){}
    public void setBackgroundColor(int color){}
    public ViewParent getParent(){return parent;}
    public void bringToFront(){parent.kids.remove(this);parent.kids.add(this);}
}
