package android.app;
import android.content.*;
public class AlertDialog implements DialogInterface {
 public boolean dismissed;
 public void dismiss(){dismissed=true;}
 public static class Builder{
   public static Builder current;public int selected;public CharSequence[] options;
   public DialogInterface.OnClickListener click;
   public Builder(Context c,int theme){current=this;}
   public Builder setTitle(CharSequence s){return this;}
   public Builder setItems(CharSequence[] labels,DialogInterface.OnClickListener l){options=labels;click=l;return this;}
   public Builder setNegativeButton(int id,DialogInterface.OnClickListener l){return this;}
   public Builder setSingleChoiceItems(CharSequence[] labels,int pos,DialogInterface.OnClickListener l){
     selected=pos;options=labels;click=l;return this;
   }
   public AlertDialog show(){return new AlertDialog();}
 }
}
