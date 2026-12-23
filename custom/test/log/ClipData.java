package android.content;
import android.net.Uri;
public class ClipData {
    public Uri uri;
    public static ClipData newRawUri(CharSequence name,Uri u){ClipData c=new ClipData();c.uri=u;return c;}
}
