<p align="center">
  <img src="docs/readme/obsidian.svg" width="100%" alt="ObsidianTV">
</p>

<p align="center">
  <strong>Ad blocking, custom chat and live captions in the Twitch app you know.</strong><br>
  ObsidianTV is a signed Morphe patch for Android. Keep the native layout and install it alongside Twitch.
</p>

<p align="center">
  <a href="https://morphe.software/add-source?github=Nathaniel3890/ObsidianTV&amp;name=ObsidianTV&amp;app=tv.twitch.android.app"><img src="docs/readme/add.svg" width="149" alt="Add ObsidianTV to Morphe"></a>
  <a href="https://github.com/Nathaniel3890/ObsidianTV/releases/download/v2.1.0/ObsidianTV-2.1.0.mpp"><img src="docs/readme/download.svg" width="156" alt="Download ObsidianTV 2.1.0 .mpp"></a>
</p>

<p align="center">
  <a href="#install-on-android"><strong>Install</strong></a> &nbsp; · &nbsp;
  <a href="https://github.com/Nathaniel3890/ObsidianTV/releases/latest">Releases</a> &nbsp; · &nbsp;
  <a href="GUIDE.md">Playback &amp; privacy</a>
</p>

## Highlights

<img src="docs/readme/live.svg" width="24" align="center" alt=""> &nbsp; **Ad blocking for live streams**<br>
Block banners and video ad requests. During pre-rolls and mid-rolls, ObsidianTV looks for the same stream at your current quality, including **1080p60** when available. If no clean feed matches, you may see a lower resolution or a muted countdown.

<img src="docs/readme/chat.svg" width="24" align="center" alt=""> &nbsp; **7TV, BTTV and FFZ emotes**<br>
Use animated emotes from 7TV, BetterTTV and FrankerFaceZ in live chat and replays. Save favorites, autocomplete emotes and catch up on messages from before you joined.

<img src="docs/readme/captions.svg" width="24" align="center" alt=""> &nbsp; **Live captions and translation**<br>
Download the speech model once to caption streams on your phone. Missed a line? Tap **Transcribe last 30s** in the player menu. You can also translate captions and chat.

<img src="docs/readme/player.svg" width="24" align="center" alt=""> &nbsp; **Custom playback controls**<br>
Set different video quality for Wi-Fi and mobile data. Listen in the background, save volume per channel and play at up to 2× speed until you catch up to live.

<img src="docs/readme/following.svg" width="24" align="center" alt=""> &nbsp; **A cleaner Following tab**<br>
Put favorite live channels at the top of Following. Choose your opening tab, hide Stories and subscription offers, filter recommendations and switch to a true black theme for OLED screens.

<img src="docs/readme/rewards.svg" width="24" align="center" alt=""> &nbsp; **Auto-claim points and Drops**<br>
Collect bonus channel points and claim eligible Twitch Drops automatically while you watch. Each campaign’s viewing requirements still apply.

## Install on Android

Install [Morphe Manager](https://morphe.software/) and download an original Twitch APKM for **ARM64** separately.

| Twitch | Build | Support |
| --- | --- | --- |
| [32.5.0](https://www.apkmirror.com/apk/twitch-interactive-inc/twitch/twitch-live-streaming-32-5-0-release/) | `3205006` | **Recommended** |
| [32.6.0_BETA](https://www.apkmirror.com/apk/twitch-interactive-inc/twitch/twitch-live-streaming-32-6-0_beta-release/twitch-live-streaming-32-6-0_beta-8-android-apk-download/) | `13206001` | Experimental |

1. **Add the source.** Tap **Add to Morphe** above. If your browser stays open, go to **Sources → + → Remote** and enter `github.com/Nathaniel3890/ObsidianTV`. On first import, check that the signing fingerprint matches `654c 791a de90 2602`.
2. **Select Twitch.** Choose your unmodified APKM and enable only one Twitch patch source. For the beta, enable **Pre-release patches** if shown, then **Experimental app versions** on the ObsidianTV source card.
3. **Patch and install.** Keep the default groups, including **Separate app** and **App name and icon**. If Android asks to replace Twitch or ViolaTV, stop and check those selections.
4. **Make it yours.** Open **Settings → ObsidianTV**. You can change most features here without patching again.

> **Using the file instead?** Save the `.mpp` to Downloads. In Morphe, choose **Sources → + → Local** and select it directly. Leave it intact. The source ZIP is for developers.

**Before trying the beta** · Switching back to stable may require uninstalling the beta and losing local data. ObsidianTV 2.1.0 applied all **126 features** to both builds in offline rebuild tests. Live playback on a phone remains unverified.

## Pick a preset

Start with one tap in **Settings → ObsidianTV**, then fine-tune individual options.

- **Quiet watching** hides promotions, chat banners, Stories and celebration pop-ups.
- **Enjoy chat** adds recent messages, community emotes, badges and highlighted mentions.
- **Save data and battery** starts at 480p on mobile data, limits autoplay and switches to audio when you put your phone face down.

## More features and help

<details>
<summary><strong>Player controls, clips and replays</strong></summary>

- Swipe to adjust brightness and volume, set a sleep timer with a fade-out or switch to audio when your connection gets weak.
- Jump between chapters, skip muted sections of recorded streams and save clips.
- Tap the circular arrow to refresh without resetting chat. During a covered break, tap once to retry and again 2–5 seconds later for a full reload. A reload can trigger another ad. Keep the **Danmaku chat** patch group selected for the button layout, even if you turn flying chat off.

</details>

<details>
<summary><strong>Chat overlays, alerts and privacy</strong></summary>

- Let chat scroll across the video, pin the streamer’s messages, mute words or search chat.
- Set channel alerts by game or stream title and get a morning digest.
- Reduce analytics and strip tracking parameters from shared links. On-device transcription keeps audio on your phone. Optional cloud speech and translation services receive the audio or text they process.

</details>

<details>
<summary><strong>How ad breaks and optional proxies work</strong></summary>

You can allow ads on channels you want to support. For other channels, ObsidianTV tries direct feeds first. A second player can replace the countdown once it renders a checked backup feed. Running two players can use extra data and battery.

**Public backups · ads only** is off by default. If you opt in, public servers can see your IP address, channel and request time when direct options fail during an ad. This mode sends no Twitch account credentials. [See setup and privacy details](GUIDE.md#optional-public-servers).

</details>

<details>
<summary><strong>Update or share ObsidianTV</strong></summary>

Update the remote source in Morphe. For a local source, choose **Update** on its card and pick the new `.mpp`. Disable the local source before switching to remote. Repatch an original Twitch APKM with your existing Morphe app-signing key. If signing fails, keep your current installation and data.

To share, open **Settings → ObsidianTV → About this patch → Connections and log → Share ObsidianTV**. Send the Morphe link or your saved `.mpp` with its [matching source code](https://github.com/Nathaniel3890/ObsidianTV/tree/v2.1.0). Sharing leaves out your logs.

</details>

<details>
<summary><strong>Record a log or report a problem</strong></summary>

Open **About this patch → Connections and log**. Choose 30 minutes, 1 hour, 3 hours, 6 hours or continuous recording, then enable **Record a detailed log**. Saved logs include the time range in the filename and summarize the latest recording first. [Learn how to interpret playback events](GUIDE.md#reading-the-summary).

[Report a problem](https://github.com/Nathaniel3890/ObsidianTV/issues/new/choose) with your versions, approximate time and what you saw. Keep full logs, account details, channel names, tokens and playback URLs private.

</details>

---

<p align="center">
  <a href="CHANGELOG.md">Release history</a> ·
  <a href="BUILD.md">Build and verify</a> ·
  <a href="CREDITS.md">Credits</a> ·
  <a href="LICENSE">License</a> ·
  <a href="NOTICE">Notices</a>
</p>

Based on [ViolaTV 1.5.3 by sabopura](https://github.com/sabopura/violatv-morphe-patches). ObsidianTV is independently maintained and has no affiliation with or endorsement from Twitch or Morphe.
