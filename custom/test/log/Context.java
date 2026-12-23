package android.content;
import java.io.*;import java.util.*;
public class Context {
  public File folder;
  public Map<String,Object> data=new HashMap<>();
  public ContentResolver resolver=new ContentResolver();
  public SharedPreferences getSharedPreferences(String file,int mode){
    if(!file.equals("violatv_journal") || mode!=0)throw new AssertionError();
    return new Prefs();
  }
  private class Prefs implements SharedPreferences,SharedPreferences.Editor {
    public int getInt(String k,int v){return data.containsKey(k)?(Integer)data.get(k):v;}
    public long getLong(String k,long v){return data.containsKey(k)?(Long)data.get(k):v;}
    public Editor edit(){return this;}
    public Editor putInt(String k,int v){data.put(k,v);return this;}
    public Editor putLong(String k,long v){data.put(k,v);return this;}
    public Editor remove(String k){data.remove(k);return this;}
    public void apply(){}
  }
  public String getPackageName(){return "test.app";}
  public File getFilesDir(){return folder;}
  public File getCacheDir(){return folder;}
  public ContentResolver getContentResolver(){return resolver;}
  public android.content.res.Resources getResources(){return new android.content.res.Resources();}
  public android.content.pm.PackageManager getPackageManager(){throw new IllegalArgumentException();}
}
