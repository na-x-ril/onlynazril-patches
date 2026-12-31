# 👋🧩 Onlynazril Patches

> Development resumed for the Morphe runtime. The last stable release is still
> v1.8.0 under Releases. Reseam development continues in
> [naxril-patches](https://github.com/na-x-ril/naxril-patches).

Personal patch collection for apps I use: labels on names, and the details apps leave out.

## ❓ About

Patches are built on the [Morphe patches template](https://github.com/MorpheApp/morphe-patches-template)
and follow the [Morphe patcher](https://github.com/MorpheApp/morphe-patcher). The bundle currently
targets TikTok, where it shows the account handle, the region and the post time next to names on
the feed (including a video shared into a chat) and in comments; filters ads and out-of-range videos
out of the feed; saves a share sheet's media without the watermark; sets a profile background where
the rollout has not reached; draws the app's text in a font file you import; asks for a display
refresh rate from Tweaks; and can hide the image-search entry TikTok shows while a video is paused.
Holding the Home tab in the bottom bar opens Tweaks, where every one of those is switched on or
off. More apps are planned.

> The AMOLED theme patch is experimental and on by default. It rewrites resource colours and
> code-held constants to black, can leave some screens uneven or affect the light theme, and is
> undone only by repatching. See [docs/amoled.md](docs/amoled.md).

### How to use these patches

[Add to Morphe Manager](https://morphe.software/add-source?github=na-x-ril/onlynazril-patches)

## 🩹 Patches list

<!-- PATCHES_START EXPANDED -->
> **[v1.9.0-dev.7](https://github.com/na-x-ril/onlynazril-patches/releases/tag/v1.9.0-dev.7)**&nbsp;&nbsp;•&nbsp;&nbsp;`dev`&nbsp;&nbsp;•&nbsp;&nbsp;28 patches total
<details open>
<summary>📦 TikTok&nbsp;&nbsp;•&nbsp;&nbsp;28 patches</summary>
<br>

**🎯 Supported versions:**

| 48.4.2 |
| :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description |
|----------|----------------|
| [AMOLED theme](#amoled-theme) | Full AMOLED: every dark resource colour and code-held constant becomes black, alpha kept, with guarded runtime hooks for Lynx/Spark and WebView pages. Borders and controls lose their separation too; repatch to undo. |
| [Always auto-translate comments](#always-auto-translate-comments) | Translates comments as they load with TikTok's own translator. On by default; the switch is in Tweaks. |
| [Always show seekbar](#always-show-seekbar) | Shows the seekbar on every video, not only long ones. On by default; the switch is in Tweaks. |
| [App refresh rate](#app-refresh-rate) | Sets the app's preferred display refresh rate. In Tweaks: Default (system), 60 fps, 90 fps or 120 fps. On by default; Default leaves the rate to Android. |
| [Copy comments without username](#copy-comments-without-username) | Leaves the username out of a copied comment: the clipboard gets the comment's own text. On by default; the switch is in Tweaks. |
| [Custom font](#custom-font) | Answers every resolver TikTok gets one of its own faces from - the native factory, the Compose loader, the asset loader Lynx reads and the WebView interceptor hybrid pages are fed through - so an imported font file replaces TikTok's own text on every surface. The switch and the picker are in Tweaks; off by default, and inert until a font is imported. |
| [Daily streak alarm](#daily-streak-alarm) | Registers the receiver that fires the daily streak send at the picked time even with TikTok closed, and re-arms it after a reboot. Off by default in Tweaks. |
| [Daily streak auto-send](#daily-streak-auto-send) | Auto-sends the picked text and/or favorite sticker to your selected streak chats at the HH:MM:SS time set in Tweaks, including with TikTok closed. Shows one extra day on the local streak count after it fires. Off by default. |
| [Debuggable app](#debuggable-app) | Marks TikTok debuggable so ADB run-as can read its private files for on-device debugging. Off by default; do not ship a daily-driver build with this on. |
| [Download](#download) | Opens the app's own download for every share sheet and saves the file without the watermark, taking the highest quality variant. Each part has a switch in Tweaks; the feature is off by default. |
| [Feature flags](#feature-flags) | Override TikTok's AB flags from the Tweaks screen and list every flag the app reads. On by default; a flag without an override keeps the app's own value. |
| [Feed filter](#feed-filter) | Removes ads, promotional-music posts, survey cards, LIVE items, drama videos, TikTok Shop posts, and videos outside a view- or like-count range from the feed. Each part has a switch in Tweaks; ads and TikTok Shop posts are on by default, survey, LIVE and drama are off. |
| [Fix login](#fix-login) | Makes signing in with Google and Facebook work in the patched app. |
| [Guard TTM feature writes](#guard-ttm-feature-writes) | Stops TikTok force-closing when its TTM feature pipeline sends a null string to the native feature container. On by default. |
| [Handle, time & region](#handle-time-region) | Shows the @handle, the region and the post time on feed videos, comments and the reposts sheet, including comment polls and a video shared into a chat. Each surface and each part has a switch in Tweaks. |
| [Hide CAPTCHA popups](#hide-captcha-popups) | Skips the risk-control puzzle TikTok shows while browsing, and lets the app carry on. Account verification (login, SMS or two-factor) is never hidden. On by default; the switch is in Tweaks. |
| [Hide feed search suggestion](#hide-feed-search-suggestion) | Adds a switch to hide the search suggestion bar TikTok adds under a video in the feed. On by default; turn it off to show it again. |
| [Keep screen on](#keep-screen-on) | Keeps the display awake while TikTok is open, so a video does not dim the screen. Off returns the system screen timeout. On by default; the switch is in Tweaks. |
| [Keep the refresh rate](#keep-the-refresh-rate) | Stops TikTok from lowering the screen's refresh rate. The fixed app rate wins while set. Off by default; the switch is in Tweaks. |
| [More tweaks](#more-tweaks) | Adds extra tweaks backed by TikTok's feature flags: avatar alignment on the left, a shorter video-opening transition, the smoother search transition, faster startup/splash, comment media, 3x playback, creator HD upload and an optional Lite mode startup boost. |
| [Pause image search](#pause-image-search) | Adds a switch to disable the image-search entries TikTok shows while a video is paused, including the pause-panel row and the visual search pill. On by default; turn it off to show them again. |
| [Profile background](#profile-background) | Answers the AB gate that carries the profile background, so a static image or a video can be set on accounts the rollout has not reached. The switch is in Tweaks; the feature is off by default. |
| [Remove contacts access popup](#remove-contacts-access-popup) | Stops the contacts access and Facebook friends/email prompts. On by default; the switch is in Tweaks. |
| [Resume playback](#resume-playback) | Continues a video from the position TikTok stored. The first and last seconds, set in Tweaks, are skipped. |
| [Skip passkey](#skip-passkey) | Skips TikTok's passkey login option and passkey setup popup. |
| [Speed up only](#speed-up-only) | Holding the like or comment button only speeds the video up. It no longer likes, opens the comment sheet, reposts or opens reactions; a tap still does. On by default; the switch is in Tweaks. |
| [Tweaks screen](#tweaks-screen) | Hosts the Tweaks screen, where every other patch in this bundle is switched on or off: the @handle stamp and its surfaces, the region, the post time, the comment copy, the captcha, the feed filter, the download, the profile background and the custom font. Hold the Home tab in the bottom bar to open it. |
| [Zoom out video](#zoom-out-video) | Fits each video and photo post inside the player instead of center-cropping it, using TikTok's own layout adaptation, so pinch zoom resets back to the fitted frame. Tweaks can shrink that fitted frame further and anchor it at the top, center, or bottom (top by default). On by default. |

</details>

<!-- PATCHES_END -->

### 🛠️ Building locally

- Run `./gradlew buildAndroid`
- The built patches .mpp file is found in `patches/build/libs/patches-*.mpp`
- Patch the mpp file using [Morphe-Desktop](https://github.com/MorpheApp/morphe-desktop)
  like any other patch bundle.

See the [Morphe documentation](https://github.com/MorpheApp/morphe-documentation) for more information.

## 📜 License

Onlynazril Patches are licensed under the [GNU General Public License v3.0](LICENSE).

Files under `patches/src/main/kotlin/app/morphe/` are derived from other GPLv3 projects and keep
their own headers; the additional terms are in [NOTICE](NOTICE).
