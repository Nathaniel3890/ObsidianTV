package android.content;
import java.io.*;
public class ContentResolver {
    public ByteArrayOutputStream out=new ByteArrayOutputStream();
    public boolean fail;
    public byte[] input;public InputStream openInputStream(android.net.Uri uri){return new ByteArrayInputStream(input);}
    public OutputStream openOutputStream(android.net.Uri uri,String mode)throws IOException{
        if(fail)throw new IOException();
        if(!"wt".equals(mode))throw new AssertionError();
        out.reset();return out;
    }
}
