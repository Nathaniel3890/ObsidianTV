package android.view;
import android.graphics.SurfaceTexture;
public class TextureView extends View {
    public TextureView(android.content.Context c){}
    public interface SurfaceTextureListener {
        void onSurfaceTextureAvailable(SurfaceTexture s,int w,int h);
        boolean onSurfaceTextureDestroyed(SurfaceTexture s);
        void onSurfaceTextureUpdated(SurfaceTexture s);
        void onSurfaceTextureSizeChanged(SurfaceTexture s,int w,int h);
    }
    public void setOpaque(boolean opaque){}
    public void setSurfaceTextureListener(SurfaceTextureListener l){}
}
