package io.github.sabopura.violatv;
import app.morphe.patcher.patch.AppTarget;
import java.util.List;

/** Extend the fresh mutable target list before the patcher reads it. */
public final class BetaTarget {
    public static void add(List<AppTarget> targets) {
        targets.add(0, new AppTarget("32.6.0_BETA", null, true, null,
            "Tested on ARM64 build 13206001. Select 32.5.0 for stable Twitch."));
    }
}
