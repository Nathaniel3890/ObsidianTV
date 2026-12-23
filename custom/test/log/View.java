package android.view;
public class View {
    public interface OnClickListener{void onClick(View v);}
    public interface OnAttachStateChangeListener{void onViewAttachedToWindow(View v);void onViewDetachedFromWindow(View v);}
    public OnClickListener click;public OnAttachStateChangeListener attach;
    public Runnable next;public long delay;
    public void setOnClickListener(OnClickListener listener){click=listener;}
    public void addOnAttachStateChangeListener(OnAttachStateChangeListener listener){attach=listener;}
    public boolean postDelayed(Runnable r,long d){next=r;delay=d;return true;}
    public boolean removeCallbacks(Runnable r){if(next==r)next=null;return true;}
}
