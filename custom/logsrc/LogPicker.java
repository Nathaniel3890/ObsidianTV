package io.github.sabopura.violatv.ui;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.view.View;
import android.widget.TextView;
import io.github.sabopura.violatv.core.Trace;

/** Uses the theme of the existing settings dialogs. A preference is not consent to start. */
public final class LogPicker implements View.OnClickListener, DialogInterface.OnClickListener {
    private final SettingsActivity host;
    private final boolean ja;
    private final int theme;
    public LogPicker(SettingsActivity host, boolean ja, int theme){
        this.host=host;this.ja=ja;this.theme=theme;
    }
    public String title(){return ja?"記録時間":"Recording duration";}
    public String summary(){return Trace.selected(ja);}
    public void onClick(View view){
        if(host.isFinishing())return;
        String heading=Trace.on()?(ja?"変更すると今から計測します":"A new duration starts now"):title();
        new AlertDialog.Builder(host,theme).setTitle(heading)
            .setSingleChoiceItems(Trace.labels(ja),Trace.selection(),this)
            .setNegativeButton(android.R.string.cancel,null).show();
    }
    public void onClick(DialogInterface dialog,int option){
        dialog.dismiss();
        if(!host.isFinishing() && Trace.select(host,option))host.obsidianDurationChanged();
    }
    public static void bind(View row,View.OnClickListener original,Toggle toggle,TextView label,boolean ja){
        Counter watcher=new Counter(row,original,toggle,label,ja);
        row.setOnClickListener(watcher);
        row.addOnAttachStateChangeListener(watcher);
    }
    /** The original switch still controls recording. Refresh at minute boundaries
     * only while its view is attached. No background alarm or wake lock. */
    static final class Counter implements View.OnClickListener,View.OnAttachStateChangeListener,Runnable{
        final View row;final View.OnClickListener original;final Toggle toggle;
        final TextView label;final boolean ja;
        boolean attached;
        Counter(View r,View.OnClickListener listener,Toggle t,TextView l,boolean language){
            row=r;original=listener;toggle=t;label=l;ja=language;
        }
        public void onViewAttachedToWindow(View view){attached=true;run();}
        public void onViewDetachedFromWindow(View view){attached=false;row.removeCallbacks(this);}
        public void onClick(View view){original.onClick(view);run();}
        public void run(){
            row.removeCallbacks(this);
            if(!attached)return;
            long delay=Trace.nextUpdate();
            toggle.set(Trace.on(),true);
            label.setText(Trace.detail(ja));
            if(delay>0)row.postDelayed(this,delay+30L);
        }
    }
}
