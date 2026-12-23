package android.app;
import android.content.*;
public class Activity extends Context {
  public volatile Intent last;
  public boolean finishing;
  public int code;
  public boolean isFinishing(){return finishing;}
  public boolean isChangingConfigurations(){return false;}
  public void startActivityForResult(Intent picker,int request){code=request;last=picker;}
  public void startActivity(Intent send){last=send;}
  public void runOnUiThread(Runnable r){r.run();}
}
