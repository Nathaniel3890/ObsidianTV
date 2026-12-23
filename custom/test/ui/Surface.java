package android.view;
public class Surface {
    public boolean released;
    public Surface(android.graphics.SurfaceTexture t){}
    public void release(){released=true;}
}
