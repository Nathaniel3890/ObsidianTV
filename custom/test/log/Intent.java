package android.content;
public class Intent {
  public String name,action,text,type;public Object file;public int flags;public ClipData clip;
  public Intent(String action){this.action=action;}
  public Intent addCategory(String cat){return this;}
  public Intent setType(String t){type=t;return this;}
  public Intent putExtra(String key,String value){
    if(key.equals("android.intent.extra.TITLE"))name=value;
    else if(key.equals("android.intent.extra.TEXT"))text=value;
    else throw new AssertionError();
    return this;
  }
  public Intent putExtra(String key,android.os.Parcelable stream){file=stream;return this;}
  public Intent addFlags(int mask){flags|=mask;return this;}
  public void setClipData(ClipData data){clip=data;}
  public static Intent createChooser(Intent send,CharSequence title){return send;}
}
