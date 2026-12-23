<p align="center"><img src="patches-bundle.png" width="86" alt="ObsidianTV"></p>

# ObsidianTV

A signed, independent patch for the Twitch Android app. Keep Twitch’s native layout, refresh a stream without resetting chat, and try alternative live playlists during ad breaks.

**2.1.0** · Stable **32.5.0 (3205006)** · Experimental **32.6.0_BETA (13206001)** · Android ARM64

[**Add ObsidianTV to Morphe**](https://morphe.software/add-source?github=Nathaniel3890/ObsidianTV&name=ObsidianTV&app=tv.twitch.android.app) · [Get the .mpp](https://github.com/Nathaniel3890/ObsidianTV/releases/latest) · [Release history](CHANGELOG.md)

## Install on Android

1. Install [Morphe Manager](https://morphe.software/). Tap **Add ObsidianTV to Morphe** above and confirm the source. If your browser stays open, go to **Sources → + → Remote** and enter `github.com/Nathaniel3890/ObsidianTV`.
2. Select an original Twitch **32.5.0 (3205006)** APKM for stable playback. For [32.6.0_BETA (13206001)](https://www.apkmirror.com/apk/twitch-interactive-inc/twitch/twitch-live-streaming-32-6-0_beta-release/twitch-live-streaming-32-6-0_beta-8-android-apk-download/), turn on **Pre-release patches** if shown, then **Experimental app versions** on the ObsidianTV source card and choose the ARM64 bundle. Supply your own unmodified bundle. Enable one Twitch patch source at a time.
3. Keep the default ObsidianTV groups selected. **Separate app** and **App name and icon** let ObsidianTV install alongside Twitch. **Danmaku chat** supplies the layout for refresh. Flying chat can stay off.
4. Patch and install. Check **Settings → ObsidianTV → About this patch** for the version. If Android offers to replace Twitch or ViolaTV, stop and check the selected groups.

**Before trying the beta** · The beta has a higher Android version code. Switching back to stable may require reinstalling ObsidianTV and losing local data. Both versions passed offline patch and rebuild checks. Playback on a phone remains unverified.

**Installing from a file** · Save the .mpp to Downloads. In Morphe, choose **Sources → + → Local** and select the file directly. Leave the .mpp intact. The source ZIP is for developers.

**Updating** · Remote sources let Morphe fetch new patch bundles. For a local source, tap **Update** on its card and pick the new .mpp. In either case, repatch the original Twitch bundle with your existing Morphe app-signing key to update your installation. Keep the existing installation and its data if signing fails. To migrate from a local source, disable it before using the remote source.

**Bundle key fingerprint** · `654c 791a de90 2602`. Check this on first import. The patch signing key belongs to this project. Your Android app signing key stays in your own Morphe installation.

## While watching

- Tap the circular arrow to refresh the stream. During a covered break the first tap retries playback. A second tap about two to five seconds later requests a full reload and may trigger another ad. Hold to inspect the selected playlist.
- The player favors matching resolution and frame rate. It can use lower quality or show a muted countdown when live video is unavailable. A second player can increase data and battery use. See [playback and privacy](GUIDE.md).
- To share, open **About this patch → Connections and log → Share ObsidianTV**. Select your saved .mpp or the Morphe link. Review the destination in Android’s share sheet. If sending the file, include the [corresponding source](https://github.com/Nathaniel3890/ObsidianTV/tree/v2.1.0) as well.
- Public backups are optional. A public proxy can see your IP address, channel and request times. Keep the feature off to avoid those requests.

## Diagnostics

Open **Connections and log** to choose a recording duration and turn recording on. Save a log to see countdowns, live video playlist samples, background checks and backup render events separately. The newest recording is summarized first. A standby ad can occur while the visible stream keeps playing.

[Report a problem](https://github.com/Nathaniel3890/ObsidianTV/issues/new/choose) with the version, approximate time and what you saw. Review excerpts first. Keep account details, links, authentication information, signed media URLs and full logs private.

## Project

[Build and verify](BUILD.md) · [Source and credits](CREDITS.md) · [License](LICENSE) · [Notices](NOTICE)

Based on [ViolaTV 1.5.3 by sabopura](https://github.com/sabopura/violatv-morphe-patches). Independently maintained. Twitch and Morphe have no role in publishing or endorsing this project. This repository contains patch code. Obtain Twitch separately.
