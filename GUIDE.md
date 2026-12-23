# Playback and privacy

## Record a detailed log

Open **Settings → ObsidianTV → About this patch → Connections and log**. The section is still at the top of the page.

1. Tap **Recording duration**. Choose **30 minutes** (default), **1 hour**, **3 hours**, **6 hours** or **Continuous**.
2. Turn on **Record a detailed log**. The app remembers your choice. Selecting a duration while recording is off leaves it off.
3. Tap **Save the detailed log** when you want a copy. Android lets you choose the destination and edit the suggested name. Saving leaves the current recording setting alone.

Continuous stays enabled until you switch it off, including after the app reopens. Events are recorded only while the app is running. Timed recordings keep their original end time across restarts. Changing to a different duration during recording starts that interval immediately and keeps earlier entries. Selecting the same duration leaves the current timer alone.

## Reading the summary

Saved logs summarize the latest recording or the retained portion when the start marker has rolled off. The file name covers all retained detail, including earlier sessions. Each entry counts an event. Several events can describe one break. Live samples are playlist observations. A background standby check may include ads while the main picture stays clear. Only a backup render event confirms a surface update on the second player. The log cannot establish what a viewer saw for the whole recording.

## Export names and retention

A log that spans midnight can have this name.

`ObsidianTV-log_2026-12-22_23-45-08_to_2026-12-23_00-15-03.txt`

The name uses the first and last retained **detailed** entries in local 24-hour time, to the second. The app startup history in the report header is separate. The last event can occur before a timer ends. Older entries from 0.1.12 and earlier only contain the month and day, so the filename leaves out the year for those entries. If neither timestamp can be read, the filename uses the export time.

When you tap Save, the app prepares one snapshot in private cache. Events that arrive while you choose a folder stay in the working log for your next export. The snapshot is deleted after the picker returns, on cancellation or when logs are cleared. If Android discards the cache while the picker is open, save again.

Sessions accumulate across restarts and exports. The working file rolls over above 4 MiB and keeps about the newest 2 MiB so storage stays bounded. For a separate file covering only a new session, first save any history you want to keep. Then switch recording off, open **ObsidianTV’s log → Clear the log**, and start a new recording. Clearing erases both app history and detailed entries from the app. It leaves previously exported files in place.

Update checks are managed through Morphe Manager. The Share action uses a selected .mpp or a link. It does not include a log. Review any report before sending it separately.

## Existing playback options

Under **Avoid ads in the stream**, the following two options default to on. They operate with the proxy switch off or with **Public backups · ads only** selected. Existing individual presets and custom proxy routes keep their prior behavior.

- **Open live streams with the Discovery Feed profile** requests live playback using the mobile feed profile for eligible opens and preloads. It keeps the usual Twitch interface, account and quality controls. It leaves recorded videos and channels excluded by your support settings alone.
- **Play a clean backup over the countdown (uses extra data)** lets a second player show live video if the main player is still playing a muted ad. The backup must match the active stream session, pass playlist checks and render a frame before the cover is replaced. The player preserves your prior mute choice. It closes on a stall, ad marker, channel change or main player recovery. Two players can increase battery use and data consumption. Turn this option off to avoid that extra playback.

The app prioritizes matching video quality and frame rate. A lower quality feed may be used if the preferred one is unavailable. An audio-only request cannot supply the backup picture. The countdown can still appear while the app looks for live video, if every alternative contains ads, or if the second player cannot start.

## Optional public servers

If you already use **Public backups · ads only**, leave that setting in place. No new public server is enabled by installing this release. To use direct requests alone, turn off **Get live streams through an ad-free proxy (advanced)** and reopen the channel.

To opt in, close the stream, turn on that proxy switch, select **When to use the proxy → Only during ads**, then choose **Proxy → Public backups · ads only** below Custom URL. Open the stream again. No manual URL is needed.

Normal playback opens directly. During a detected ad the app can try up to 13 public servers after direct candidates fail. Each server contacted can see your IP address, requested channel and request timing. The public fallback sends no Twitch account credentials or original playback URL. It checks for an HTTPS Twitch playlist address and rejects redirects. Server availability, trustworthiness and returned content cannot be guaranteed.

## Controls and troubleshooting

Tap a live video to show the circular refresh button. During ordinary playback, one tap reloads the same stream without resetting chat. During a covered break, one tap requests an in-place retry. A deliberate second tap about two to five seconds later requests a full refresh and can start another ad. Hold the button to inspect the target and selected playlist.

To check playback, turn on **About this patch → Connections and log → Record a detailed log** before opening a fresh live channel. Try both the start and a later break. Select 1080p60 if that stream offers it. In your report look for these lines.

- `ads.stitched opening` followed by `to mobile_feed` or `mobile_feed unchanged` identifies an eligible opening request.
- `fresh video retry` identifies a new search round. A selected backup alone does not confirm that a frame appeared.
- `ads.stitched route backup player · video rendered` means that the separate player received a checked playlist and a surface update. The resolution and frame rate are advertised playlist values. This message is only expected when the separate player is used.
- `playlist refused`, `no verified frame` or `playback stalled` explains why the backup closed. Include the time and what you saw when reporting problems. Remove URLs, credentials, account and channel details before sharing logs.

The codes below summarize recent activity and can include other player sessions.

| Code | Observed state |
| --- | --- |
| R0 | Replacement off or unavailable |
| R1 | No recent direct attempt recorded, including during a retry pause |
| R2 | Playback access request failed |
| R3 | Master playlist request or parsing failed |
| R4 | Quality match or media playlist failed |
| R5 | One or more backups also contained ads and were rejected |
| R6 | Backup playlist unusable, stale, empty or ended |
| R7 | Backup playlist selected recently. Actual rendering still needs confirmation |

To isolate a regression, switch off either playback checkbox and reopen the stream. To roll back the patch on stable Twitch, repatch a fresh original 32.5.0 bundle with the previous .mpp and the same signing key. The beta uses a higher Android version code. Returning from the beta to stable may require uninstalling the beta and losing its local data.

