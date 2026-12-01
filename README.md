# ZeroSynk

Sync clipboard, files, notifications, media, and **the phone's sound** between a Windows PC and an Android phone over your local network. No cloud involved: the phone is the client (WebSocket/HTTP), the PC runs the server on port **8765**. Dark Apple-style UI, fully localized in Russian.

## Features

### PC → Phone
- **Clipboard** — text copied on the PC instantly appears on the phone
- **Files** — send via the file explorer context menu "Send to ZeroSynk" (or the tray), with a confirmation window; works even when the app is closed
- **Media player** — a notification on the phone mirrors what the PC plays: cover art, progress bar with time (`m:ss / m:ss`), ⏮ ⏸ ⏭, ±10 s seek; it never buzzes (silent + 2 s throttle)

### Phone → PC
- **Clipboard** — text from the phone lands in the Windows clipboard
- **Files and photos** — share from any app; multi-select from the gallery is supported (sent as a single batch so auto-cleanup never deletes neighboring files)
- **Notifications** — phone notifications are mirrored to the PC with inline replies (RemoteInput)
- **Sound → PC** — the phone's music, video and app sounds play on the PC's speakers/headphones instead of the phone's (Android 10+; one system consent dialog per enable, then the projection is held by a foreground service). PCM16 mono @ 48 kHz over binary WebSocket frames; the phone can mute its own output while streaming (own toggle, on by default)
- **Media** — control the PC's playback from the phone (play/pause, next/prev, ±10 s seek)
- **Reverse media control** — the phone's own player shows up as a card on the PC's home screen ("Playing on phone": cover, progress, seek, ±10 s, volume, stop, open track folder) and is controllable from there; needs notification access (same permission as mirroring)

### Common
- **Apple-style settings** on both platforms — a home list of labelled categories (icon + label → chevron) opens a sub-screen with the toggles themselves (Подключение, Управление буфером, Файлы, Уведомления, Медиа, Звук на ПК, Система, Оформление, О приложении)
- **Pairing via QR / PIN** — one-click setup, token stored locally
- **Custom dark tray** — OwnerDraw menu matching the app theme
- **Floating pill-dock** navigation on Android
- **Clipboard and notification history** on a dedicated Android tab
- **Home-screen widget and Quick Settings tile** for sending the current clipboard to the PC
- **Opt-in screenshot sync** — after Android's screen-capture consent, one screenshot is sent every 10 minutes while the capture service is running (off by default)
- **Shared locations and contacts** — geo links open in maps on the PC; vCards arrive as `.vcf` files
- **Phone battery status** on the PC and a live diagnostics view
- **Material You** colors on Android 12+ and a one-time feature tour after pairing
- **Auto-cleanup of old files** — keeps the recent send batches (toggle + "Keep batches" 0/1/2/3/5) and deletes **only files received from the phone** — your own files in the save folder are never touched
- **Custom save folder (Android)** — pick any folder (SD card, DCIM, Telegram…) for files sent from the PC via the SAF folder picker; default is still Download/ZeroSynk
- **Stop/start sync** from either side — the PC pushes `status started/stopped`, so the phone never gets stuck on "not connected"
- **Pop-ups independent of the tray** — hiding the tray icon no longer kills notifications: they fall back to toast windows ("Pop-up notifications" setting)
- **Offline file delivery** — offers made while the phone is away are re-sent on its next `hello` (kept up to 24 h)
- Transfer history; port/address/theme in settings

## Project layout

```
pc/ZeroSynk/        WPF app (.NET 8, Kestrel, WebSocket)
pc/ZeroSynk.ShellExtension/ Windows 11 Explorer COM command
android/              Android client (Kotlin, Jetpack Compose, minSdk 26)
tools/phone-sim.mjs   Protocol E2E tests (18 checks)
```

## Building

### PC (Windows, .NET SDK 8 required)
```powershell
dotnet publish "pc\ZeroSynk\ZeroSynk.csproj" -c Release -r win-x64 `
  --self-contained false -p:PublishSingleFile=true -o publish-fd
.\publish-fd\ZeroSynk.exe
```

### Android
```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-17.0.20.101-hotspot"
cd android
.\gradlew assembleRelease --no-daemon
# APK: android\app\build\outputs\apk\release\app-release.apk
# Copy versioned release APK beside the previous releases:
Copy-Item app\build\outputs\apk\release\app-release.apk ..\ZeroSynk-1.8.0.apk
```

Release signing reads `android/keystore.properties` + `android/keystore/` (deliberately not in git). Without them the build falls back to the debug signature.

### Windows installer release assets
```powershell
# First publish the current Windows app to publish-fd (this is the build used for the portable ZIP).
dotnet publish "pc\ZeroSynk\ZeroSynk.csproj" -c Release -r win-x64 `
  --self-contained false -p:PublishSingleFile=true -o publish-fd

# Then package that exact ZeroSynk.exe into the portable ZIP and build the setup program.
.\tools\build-installer.ps1
```
Upload `release-assets\ZeroSynk-Setup.exe` and `release-assets\ZeroSynk-Windows-x64.zip` to each GitHub Release. The setup fetches that ZIP from the latest published release, verifies GitHub's SHA-256 digest when available, installs it per-user, and creates a Start menu shortcut. It installs the .NET 8 Desktop Runtime once if it is missing. The ZIP is also the portable version: extract it and run `ZeroSynk.exe`; portable users need the .NET 8 Desktop Runtime. The ZIP contains the latest app executable built in `publish-fd`, where the app's startup behavior is already configured. Users do not need to download the ZIP separately when using the installer. Upload the Android APK separately as `ZeroSynk-<version>.apk`.

### Tests
```powershell
# start ZeroSynk.exe first, then:
node tools\phone-sim.mjs 127.0.0.1 8765
```
Expected result: `18 passed, 0 failed`.

## Protocol (v1, camelCase JSON)

| Endpoint | Purpose |
|---|---|
| `WS /ws?token=…` | Duplex channel: clipboard, status, media, notifications |
| `POST /api/pair {pin}` | Pairing, issues a token |
| `POST /api/upload?token=…&name=…&batch=…` | File upload (`batch` = send-batch identifier) |
| `GET /api/file/{id}?token=…` | Download a file from the PC |
| `GET /api/ping` | Availability check |

`batch` groups a multi-file send: auto-cleanup triggers only when a **new** batch arrives and never touches files of the current one.

`hello` (phone → PC) and `welcome` (PC → phone) carry `proto` — the wire-protocol version; a mismatch is logged and shown as a warning on both sides. Pending file offers are re-sent on every `hello` and expire after 24 h; the staged copy is deleted only once the download response fully completed.

Media messages are bidirectional: `media` carries `state`, `title`, `artist`, `app`, `position`/`duration` (seconds) and `cover` (base64 album art, sent only on track change — the server re-attaches the cached cover for clients joining mid-track); the phone tags its own now-playing with `origin: "phone"`. `mediaControl` carries `action` (`play`/`pause`/`toggle`/`next`/`prev`/`stop`/`seek`/`seekBack`/`seekFwd`/`volUp`/`volDown`/`openFolder`) plus `position` for absolute seeks, in both directions.

Audio streaming (phone → PC) rides the same socket as **binary frames**: the phone first sends `audioCfg` with `sampleRate` (the PCM16 mono format it will use), then raw PCM16 chunks as WebSocket binary messages; the PC branches on `WebSocketMessageType.Binary` and feeds a `BufferedWaveProvider` (late chunks are dropped so playback never drifts). The PC answers with `audioState` (`state: "play" | "stop"`) after `welcome` and whenever the "звук телефона на ПК" setting changes — that message is what tells the phone whether to capture and self-mute.

## Known limitations

- PC → phone notification mirroring needs a one-time Windows permission ("Разрешить доступ" in Настройки → Уведомления); without it the toggle turns itself back off
- Sound → PC needs Android 10+ and Android's screen-capture-style consent dialog every time it is re-enabled; the phone's self-mute may be ignored by some OEM skins
- No "favorite/like" in the media player: Windows SMTC exposes no such API
- Reverse media control (phone → PC card) relies on notification access; players that don't publish a MediaSession won't show up
- Windows 11 Explorer integration uses a per-user COM IExplorerCommand handler for the modern context menu; the classic menu entry remains available too
- Local network only; no internet required

## Versions

| Version | Highlights |
|---|---|
| 1.8.0 | Phone sound → PC (MediaProjection capture, PCM16 over WS), working notifications both ways with surfaced permissions, Apple-style settings categories on Android and PC |
| 1.7.0 | Password fields hidden as dots with an eye toggle on phone and PC |
| 1.6.0 | Android history, widget, Quick Settings tile, screenshot sync, English locale, APK updater; Windows 11 modern context menu |
| 1.5.0 | Rounded QR-code corners in the Windows app |
| 1.4.0 | Explorer context menu, dark tray, pill-dock, multi-photo send, auto-cleanup |
| 1.3.0 | Notifications phone → PC, stop/start sync |
| 1.2.0 | Media player, history |
| 1.0.0 | Clipboard, files, QR/PIN pairing |
