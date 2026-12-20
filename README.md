# Sony Bravia Remote

A Wi-Fi remote control for the **Sony Bravia KDL-49WD753 (2016)**, built with Kotlin, Jetpack Compose and Material 3.
It talks to the TV directly over the local network. No infrared, extra hardware, or internet is needed.

> **Status:** the code is complete, but it has **not yet been compiled or tested against a real TV**.
> The "verified" table below is intentionally empty until that has happened. Nothing is listed as working
> just because Sony documents it.

## Install

1. Download the `SonyBraviaRemote-debug-apk` artifact from the latest successful run under the repository's **Actions** tab, and unzip it.
2. On the phone, allow installing from your browser or file manager, then open `app-debug.apk`.
3. Minimum Android version: 8.0 (API 26).

## TV setup (one time)

On the TV: **Settings > Network > Home network setup**

1. **IP control > Authentication**: choose *Normal and Pre-Shared Key*.
2. **IP control > Pre-Shared Key**: set a key (for example `0000`).
3. Turn **Remote Start** on (lets the app wake the TV from standby).

Menu names vary slightly by firmware.

## Connecting

Open the **TV** tab. Either press **Search** (SSDP discovery) or type the TV's IP address, enter the same
Pre-Shared Key, and press **Save and connect**. The TV is remembered and reconnected automatically.
**Test connection** re-reads everything and reports what it found.

The phone and TV must be on the same Wi-Fi network. The app asks for no runtime permissions; it only uses
network access (plus the Wi-Fi multicast lock for discovery).

## How it decides what works (capability detection)

Nothing is assumed. After connecting, the app asks the TV for:

| Question | Sony call | Result |
| --- | --- | --- |
| Is it reachable / what model? | `getInterfaceInformation` (no auth) | model name, status dot |
| Awake or standby? | `getPowerStatus` | status, power logic |
| Which remote keys exist? | `getRemoteControllerInfo` | a button is **enabled only if the TV lists its code** |
| Can apps be launched? | `getApplicationList` (`/sony/appControl`) | app tiles and Apps tab |
| MAC address (for Wake-on-LAN) | `getSystemInformation` | remembered |

* If the TV supplies its key list, any key missing from it is dimmed and tapping it explains why.
* If the TV supplies **no** key list, Sony's documented standard codes are used and labelled **unverified**.
* If the TV has no app-control API, the app tiles say so honestly (Netflix may still work through the TV's own Netflix key if it lists one).
* Keys sent are IRCC-IP (`POST /sony/IRCC`, SOAP `X_SendIRCC`, header `X-Auth-PSK`).

## Features

* Power (on/off), volume +/- (hold to repeat), mute, channel +/-, number pad 0-9
* Large circular navigation pad with OK, plus Back/Return, Home, Menu, Exit
* Input, Info, Guide, Settings, Subtitle, Audio; Play, Pause, Stop, Rewind, Fast-forward, Previous, Next
* App shortcuts (YouTube, Netflix, Prime Video, Disney+) and an Apps tab listing the TV's own apps, where supported
* Four themes (Dark, Light, Minimal, Futuristic), custom accent colour, rounded or square buttons, three background styles,
  adjustable button size and spacing, optional haptics
* Hide sections or single buttons, reorder sections, save named layouts, restore the default layout
* Settings are stored locally with DataStore

Notes: Sony has a single *Return* key, so "Back" and "Return" are the same button. A **Settings** key has no known
standard code, so it is only enabled if the TV lists one.

## Verified on the KDL-49WD753

_Nothing verified yet._ After installing, press **Test connection** and try each key; results will be recorded here.

| Command | Status |
| --- | --- |
| (none tested yet) | - |

## Limitations to expect

* The 2016 firmware needs the Pre-Shared Key set up; without it every command is rejected.
* App launching depends on the TV exposing `/sony/appControl`; many non-Android 2016 models do not.
* Powering on from fully off depends on Remote Start and Wake-on-LAN, and only works after the app has learned the TV's MAC address from one earlier connection.
* The TV's IP can change; give it a fixed (reserved) address in your router.
* App tiles use text labels rather than brand logos.

## Build

GitHub Actions (`.github/workflows/build.yml`) runs unit tests and `assembleDebug` and uploads the APK.
Locally: open the folder in Android Studio, or run `gradle testDebugUnitTest assembleDebug` (Gradle 8.9, JDK 17).

## Project layout

```
app/src/main/java/com/bravia/remote/
  model/   keys, capability resolution, appearance + layout models
  net/     BraviaClient (IRCC + JSON API), SSDP discovery, Wake-on-LAN
  data/    DataStore preferences
  ui/      theme, components, screens
  RemoteViewModel.kt   connection state, capability detection, commands
```
