# Release history

## 2.1.0 · December 23, 2026

Adds optional support for Twitch **32.6.0_BETA (13206001)** on Android ARM64. Twitch **32.5.0 (3205006)** remains the recommended stable target.

- In Morphe Manager, update the ObsidianTV source. For a remote source, turn on **Pre-release patches** if shown, then **Experimental app versions**. For local import, turn on **Experimental app versions**.
- Use an original Twitch APKM. Keep the default patch groups and your current Morphe app signing key.
- Restores the three live video request hooks for the new Twitch build. The refresh controls, playback settings and log recorder carry over.

The beta has a higher Android version code. Returning to stable may require reinstalling the patched app and losing local data. Live playback, uninterrupted ad breaks and video quality remain unverified on a phone.

## 2.0.0 · December 23, 2026

First independent signed beta for Twitch 32.5.0 on Android.

- Share the saved patch or a Morphe source link from **About this patch → Connections and log → Share ObsidianTV**.
- Review the latest recording at the top of a saved log. The summary counts video playlist samples, backup checks, countdowns and backup render events separately.
- Open a blank issue in the ObsidianTV project. Review the report before sending it separately.
- Verify releases with the ObsidianTV signing key. Morphe Manager handles patch source updates.

Playback and refresh behavior carry over from the 0.1.13 test build. Stream interruptions and quality changes remain possible.
