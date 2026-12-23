package android.os;
public class Bundle {
    java.util.Map<String,String> values=new java.util.HashMap<>();
    public String getString(String key){return values.get(key);}
    public void putString(String key,String value){values.put(key,value);}
}
