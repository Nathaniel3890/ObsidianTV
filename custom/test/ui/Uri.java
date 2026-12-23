package android.net;
public class Uri {
    public final String url;private Uri(String url){this.url=url;}
    public static Uri parse(String url){return new Uri(url);}
}
