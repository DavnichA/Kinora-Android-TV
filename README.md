<p align="center"><img src="app/src/main/res/drawable-nodpi/logo.png" width="112" alt="Kinora"></p>
<h1 align="center">Kinora for Android TV</h1>

The TV edition of [Kinora](https://github.com/DavnichA/Kinora), written in Kotlin and controlled entirely with the remote.
Android TV / Google TV 6.0 or newer.

- **Sources**: USB drives and the device's storage, shared folders of computers and NAS (SMB 2/3), media servers (DLNA).
- **HDR10, HDR10+, HLG, Dolby Vision**: the video goes straight to the TV's hardware decoder (Media3 / ExoPlayer),
  so HDR works wherever the device and the TV support the format.
- **Sound and subtitles**: track selection that is kept for the next episodes; subtitle files next to the video are found
  by name, also in old national encodings; DTS, TrueHD and others are decoded by FFmpeg if the device cannot.
- Queues the rest of the folder, continues where you stopped, speed, picture size, video information.
- 10 interface languages.

## Remote

| Button | While watching |
|---|---|
| OK | Pause / play, shows the controls |
| ◀ ▶ | Back / forward 10 s; hold to go faster |
| ▲ ▼ | Show the controls |
| Back | Close a panel, hide the controls, return to the folder |
| Play, Pause, Stop, ⏪ ⏩ ⏮ ⏭ | As labelled |
| Subtitles, Audio, Info, Menu | Open the matching panel, if the remote has these buttons |

## Download

The APK is attached to each [GitHub Release](../../releases/latest). To install it, switch on
*Developer options → USB / network debugging* on the TV, then `adb connect <address of the TV>` and
`adb install -r Kinora-x.y.z-android-tv.apk`. On the first start press **Allow access to files** to see USB drives.

Each release is signed with a temporary key for now, so uninstall the previous version before installing a new one.

## Build

JDK 21 and the Android SDK (platform 36) are needed; `local.properties` has to contain `sdk.dir=<path of the SDK>`.

```bash
./gradlew assembleRelease
```

The result is `app/build/outputs/apk/release/app-release.apk`, signed with the local debug key: fine for installing by
hand, not for a store. To install, switch on *Developer options → USB / network debugging* on the TV, then:

```bash
adb connect <address of the TV>
```

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

## Limits

- Plays the containers that Media3 supports: MKV, MP4, MOV, WebM, AVI, TS, MPEG, FLV, 3GP. No WMV, RealMedia or ISO.
- ASS subtitles are shown with simplified styling.
- Windows computers do not announce themselves: add them with **Add network folder** by address.

## License

Kinora's own code: MIT © 2026 DavnichA. The packaged app includes
[Jellyfin's FFmpeg decoders](https://github.com/jellyfin/jellyfin-androidx-media) (GPL-3.0) and jcifs-ng (LGPL-2.1),
so redistributing the APK has to follow those licences.
