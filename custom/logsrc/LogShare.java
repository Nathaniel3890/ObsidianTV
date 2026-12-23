package io.github.sabopura.violatv.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.Toast;
import java.io.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** The user picks either a source link or a single, matching patch file.
 * No app storage listing, telemetry, device data or diagnostic attachments. */
public final class LogShare implements View.OnClickListener,DialogInterface.OnClickListener {
    private static final int REQUEST=0x5442;
    private final Activity host;
    private final boolean ja;
    private final int theme;
    public LogShare(Activity a,boolean japanese,int dialogTheme){host=a;ja=japanese;theme=dialogTheme;}
    public String title(){return ja?"ObsidianTV を共有":"Share ObsidianTV";}
    public String subtitle(){return ja?"Morphe のリンクまたは .mpp ファイル":"Send the Morphe link or choose your saved .mpp file.";}
    public void onClick(View v){
        if(host.isFinishing())return;
        String[] options=ja?new String[]{"保存した .mpp を選ぶ","Morphe リンクを共有"}:
            new String[]{"Choose saved .mpp file","Share Morphe link"};
        new AlertDialog.Builder(host,theme).setTitle(title()+" · "+LogRelease.VERSION)
            .setItems(options,this).setNegativeButton(android.R.string.cancel,null).show();
    }
    public void onClick(DialogInterface dlg,int index){
        if(host.isFinishing())return;
        try{
            if(index==0){
                Intent pick=new Intent("android.intent.action.OPEN_DOCUMENT").addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                host.startActivityForResult(pick,REQUEST);
            }else if(index==1){
                send(host,null);
            }
        }catch(RuntimeException bad){fail(host);}
    }
    static String text(boolean link){
        return "ObsidianTV "+LogRelease.VERSION+" for Twitch 32.6.0_BETA (13206001) or 32.5.0 (3205006)\n"+
            (link?"Add the patch source in Morphe Manager\n"+LogRelease.ADD+"\n":
            "Save the .mpp file, then open Morphe Manager → Sources → + → Local and select it.\n")+
            "Enable Experimental app versions for the beta. Patch an original Twitch bundle with the default ObsidianTV groups.\n"+
            "Source and license\n"+LogRelease.SOURCE;
    }
    static void send(Activity a,Uri file){
        Intent out=new Intent(Intent.ACTION_SEND).setType(file==null?"text/plain":"application/octet-stream");
        out.putExtra(Intent.EXTRA_TEXT,text(file==null));
        if(file!=null){
            out.putExtra(Intent.EXTRA_STREAM,file);
            out.setClipData(ClipData.newRawUri("ObsidianTV",file));
            out.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        }
        a.startActivity(Intent.createChooser(out,"ObsidianTV"));
    }
    /** File-type guard against accidentally selecting a log, APK, source zip or other version.
     * Morphe Manager performs the actual signature verification at import. */
    static boolean matching(InputStream input)throws IOException{
        if(input==null)return false;
        try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(input))){
            ZipEntry e=zip.getNextEntry();
            if(e==null || !"META-INF/MANIFEST.MF".equals(e.getName()))return false;
            byte[] buf=new byte[1024];
            int count=0,n;
            while(count<buf.length && (n=zip.read(buf,count,buf.length-count))>0)count+=n;
            String m=new String(buf,0,count,"UTF-8");
            return count<buf.length && m.contains("\r\nName: ObsidianTV\r\n") &&
                m.contains("\r\nVersion: "+LogRelease.VERSION+"\r\n") && m.contains("\r\nPatcher-Version: ");
        }
    }
    static void fail(Activity a){
        Toast.makeText(a,"Select ObsidianTV-"+LogRelease.VERSION+".mpp or share the Morphe link.",Toast.LENGTH_LONG).show();
    }
    public static boolean result(final Activity a,int request,final Uri uri){
        if(request!=REQUEST)return false;
        if(uri==null || a.isFinishing())return true;
        if(!"content".equals(uri.getScheme())){fail(a);return true;}
        new Thread(new Runnable(){public void run(){
            boolean valid=false;
            try{valid=matching(a.getContentResolver().openInputStream(uri));}catch(IOException|RuntimeException ignored){}
            final boolean ok=valid;
            a.runOnUiThread(new Runnable(){public void run(){
                if(a.isFinishing() || a.isChangingConfigurations())return;
                try{if(ok){send(a,uri);return;}}catch(RuntimeException ignored){}
                fail(a);
            }});
        }},"ObsidianTV file check").start();
        return true;
    }
}
