package io.github.sabopura.violatv.ads;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A stream's master playlist from Twitch (HLS): its renditions, each a media playlist's address. */
final class Master {
    private static final Pattern VIDEO = Pattern.compile("VIDEO=\"([^\"]*)\"");
    private static final Pattern WIDTH = Pattern.compile("RESOLUTION=(\\d+)x");
    private static final Pattern RATE = Pattern.compile("FRAME-RATE=([0-9]+(?:\\.[0-9]+)?)");
    private static final Pattern LABEL_RATE = Pattern.compile("^[0-9]+p([0-9]{2,3})$");
    private static final Pattern RESOLUTION = Pattern.compile("RESOLUTION=\\d+x(\\d+)");
    private static final Pattern BANDWIDTH = Pattern.compile("(?:[:,])BANDWIDTH=(\\d+)");
    private static final Pattern CODECS = Pattern.compile("CODECS=\"([^\"]*)\"");

    /** A rendition: its media playlist, its name across sessions (such as "chunked" or "720p60"), its height, bit rate and video codec family. */
    static final class Variant {
        final String url;
        final String video;
        final int height;
        final int width;
        final float fps;
        final long bandwidth;
        final String codec;

        Variant(String url, String video, int height, long bandwidth, String codec) {
            this(url, video, height, bandwidth, codec, 0, 0);
        }

        Variant(String url, String video, int height, long bandwidth, String codec, int width, float fps) {
            this.width = width;
            this.fps = fps > 0 && fps <= 240 ? fps : 0;
            this.url = url;
            this.video = video;
            this.height = height;
            this.bandwidth = bandwidth;
            this.codec = codec == null ? "" : codec;
        }
    }

    final List<Variant> variants = new ArrayList<>();

    private Master() {
    }

    static Master read(String text) {
        Master master = new Master();
        String info = null;
        for (String line : text.split("\r?\n")) {
            if (line.startsWith("#EXT-X-STREAM-INF:")) {
                info = line;
            } else if (info != null && !line.isEmpty() && !line.startsWith("#")) {
                String rate = group(RATE, info, group(LABEL_RATE, group(VIDEO, info, ""), "0"));
                String label=group(VIDEO,info,"");
                String codecs=group(CODECS,info,"").trim().toLowerCase(Locale.ROOT);
                int height=Integer.parseInt(group(RESOLUTION,info,"0"));
                // Standalone AAC manifests sometimes omit the VIDEO group label.
                // A mixed A/V codec list or a resolution must never qualify.
                if(height==0 && !WIDTH.matcher(info).find() && (label.isEmpty() || label.equals("audio")) &&
                        codecs.matches("mp4a[.][0-9a-f]+[.][0-9]+"))label="audio_only";
                master.variants.add(new Variant(line.trim(), label, height,
                        Long.parseLong(group(BANDWIDTH, info, "0")), videoCodec(group(CODECS, info, "")),
                        Integer.parseInt(group(WIDTH, info, "0")), Float.parseFloat(rate)));
                info = null;
            }
        }
        return master;
    }

    /** Normalized video codec family ("avc1", "hevc", "av01", or "") from a CODECS attribute list. */
    static String videoCodec(String codecs) {
        for (String raw : codecs.split(",")) {
            String token = raw.trim().toLowerCase(Locale.ROOT);
            if (token.startsWith("avc1") || token.startsWith("avc3")) return "avc1";
            if (token.startsWith("hvc1") || token.startsWith("hev1")) return "hevc";
            if (token.startsWith("av01")) return "av01";
        }
        return "";
    }

    static boolean sameCodec(String a, String b) {
        return a.isEmpty() || b.isEmpty() || a.equals(b);
    }

    private static String group(Pattern pattern, String text, String otherwise) {
        Matcher found = pattern.matcher(text);
        return found.find() ? found.group(1) : otherwise;
    }


    // ObsidianTV 0.1.3. HLS group names such as "chunked" are local to a playlist.
    static boolean eligible(Variant wanted, Variant next) {
        if (!sameCodec(wanted.codec, next.codec)) return false;
        if (wanted.height == 0 && "audio_only".equals(wanted.video))
            return "audio_only".equals(next.video);
        if (next.height == 0 || "audio_only".equals(next.video)) return false;
        if (next.width > 0 && wanted.height > 0) {
            boolean portrait = wanted.width > 0 && wanted.height > wanted.width;
            if ((next.height > next.width) != portrait) return false;
        }
        return true;
    }

    static boolean better(Variant target, Variant v, Variant best) {
        if (best == null) return true;
        if (v.height != best.height) {
            if (target.height == 0) return v.height > best.height;
            if (v.height > target.height) return v.height < best.height;
            return best.height > target.height || v.height > best.height;
        }
        if (target.width > 0 && v.width != best.width) {
            int delta = Math.abs(v.width-target.width), other = Math.abs(best.width-target.width);
            if (delta != other) return delta < other;
        }
        if (v.fps != best.fps) {
            if (target.fps > 0) {
                float diff = Math.abs(v.fps-target.fps), prev = Math.abs(best.fps-target.fps);
                if (v.fps == 0 || best.fps == 0) return v.fps > best.fps;
                if (diff != prev) return diff < prev;
            }
            return v.fps > best.fps;
        }
        if (v.codec.isEmpty() != best.codec.isEmpty()) return !v.codec.isEmpty();
        if (v.bandwidth != best.bandwidth) return v.bandwidth > best.bandwidth;
        return target.video.equals(v.video) && !target.video.equals(best.video);
    }

    Variant like(Variant wanted) {
        Variant best = null;
        for (Variant v : variants) {
            if (eligible(wanted, v) && better(wanted, v, best)) best = v;
        }
        return best;
    }
}
