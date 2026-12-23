package android.content;
public interface SharedPreferences {
  long getLong(String key,long def);
  int getInt(String key,int def);
  Editor edit();
  interface Editor {
    Editor putInt(String key,int value); Editor putLong(String key,long value);
    Editor remove(String key); void apply();
  }
}
