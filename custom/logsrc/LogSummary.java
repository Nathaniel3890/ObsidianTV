package io.github.sabopura.violatv.ui;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Read only exact player events. Playlist polls do not prove what appeared on screen. */
final class LogSummary {
    private static final String MARK="\nDetailed log:\n";
    private static final Pattern LINE=Pattern.compile(
        "(?m)^((?:[0-9]{4}-)?[0-9]{2}-[0-9]{2} [0-9]{2}:[0-9]{2}:[0-9]{2})[.][0-9]{3} ([^\r\n]*)");
    private static final Pattern VIDEO=Pattern.compile(
        "ads[.]stitched route stream#[0-9]+ ([0-9]+p [0-9]+(?:[.][0-9]+)? fps) · (numbered live|ad segments|ad cue only) · poll [0-9]+");
    private static final Pattern STANDBY=Pattern.compile(
        "ads[.]stitched fallback stream#[0-9]+ standby (?:waiting through ads · [^\r\n]*|still in ads · rotating)");
    private String from,to,lastCover,lastVideo;
    private int live,ad,cue,attach,remove,render,standby,hd;
    private boolean recording;
    private void event(String stamp,String body){
        if(from==null)from=stamp;
        to=stamp;
        if(body.equals("ads.cover countdown attached")){attach++;lastCover=stamp;}
        else if(body.equals("ads.cover countdown removed"))remove++;
        else if(body.startsWith("ads.stitched route backup player · video rendered · "))render++;
        else if(body.startsWith("ads.stitched fallback ") && STANDBY.matcher(body).matches())standby++;
        else if(body.startsWith("ads.stitched route stream#")){
            Matcher v=VIDEO.matcher(body);
            if(!v.matches())return;
            if(v.group(2).equals("numbered live")){
                live++;
                lastVideo=v.group(1);
                if("1080p 60 fps".equals(lastVideo))hd++;
            }else if(v.group(2).equals("ad segments"))ad++;
            else cue++;
        }
    }
    static String summary(String report){
        int at=report.indexOf(MARK);
        if(at<0)return "";
        Matcher lines=LINE.matcher(report).region(at+MARK.length(),report.length());
        LogSummary s=new LogSummary();
        while(lines.find()){
            String body=lines.group(2);
            if(body.startsWith("detailed log on ") || body.startsWith("detailed log duration changed · recording ")){
                s=new LogSummary();
                s.recording=true;
            }
            s.event(lines.group(1),body);
        }
        if(s.from==null)return "";
        return "Playback summary · "+(s.recording?"latest recording":"retained entries")+"\n"+
            s.from+" to "+s.to+" (local time)\n"+
            "Countdowns attached: "+s.attach+" · removed: "+s.remove+(s.lastCover==null?"":" · last attached "+s.lastCover)+"\n"+
            "Backup video render events: "+s.render+"\n"+
            "Live video playlist samples: "+s.live+" · 1080p60: "+s.hd+(s.lastVideo==null?"":" · last "+s.lastVideo)+"\n"+
            "Video playlist samples with ad segments: "+s.ad+" · cue only: "+s.cue+"\n"+
            "Background standby checks with ads: "+s.standby+"\n"+
            "Counts are recorded events. Standby checks run separately from the visible stream.\n"+
            "A clean playlist or zero countdowns cannot confirm uninterrupted viewing.\n\n";
    }
    static String withSummary(String report){
        String summary=summary(report);
        if(summary.isEmpty())return report;
        int at=report.indexOf("\nLog:\n");
        if(at<0)at=report.indexOf(MARK);
        return report.substring(0,at+1)+"\n"+summary+report.substring(at+1);
    }
}
