# Lira Widget

> [!IMPORTANT]
> **AI-assisted project.** Lira Widget was created with AI assistance using
> **OpenCode (DeepSeek V4.1 Flash)** under the direction of
> [@ADH787](https://github.com/ADH787). The maintainer specified requirements,
> tested builds and approved the design. AI-generated code may contain mistakes;
> review it before relying on it. See [AI_DISCLOSURE.md](AI_DISCLOSURE.md).
> This project is not affiliated with or endorsed by SP-Today.

> [!WARNING]
> **Not financial advice. Use at your own risk.** Exchange rates can be delayed,
> incomplete, or incorrect. To the maximum extent permitted by law, the developer
> is not responsible for any financial losses or other damages caused by using the
> app, relying on its data, or relying on third-party services. Read the full
> [disclaimer](DISCLAIMER.md) before use.

A widget-only Android app for the USD ⇄ Syrian lira rate, powered by
[sp-today.com](https://sp-today.com). There is intentionally no home-screen
launcher activity; the app lives in the launcher's widget picker and its
settings screen.

## Screenshots

| Detailed widget | Minimal widgets |
| --- | --- |
| ![Detailed widget](docs/widget-transparent.png) | ![Minimal and strip](docs/widgets.png) |

The settings screen:

![Settings](docs/settings.png)

## What it does

- Shows the live USD rate from SP-Today with a large, Material You–style card.
- Two layouts: **Detailed** and **Minimal**. Minimal keeps only the rate,
  the unit, and a small `USD / SYP` label above the rate.
- A separate **Lira rate strip** widget entry targets a wide, 4 × 1 shape.
- Automatic fallback to the minimal layout when the detailed widget is made
  wide and short.
- Buy, sell, or mid-market headline rate.
- New Syrian lira or old Syrian lira (`1 new = 100 old`).
- USD → SYP or SYP → USD.
- City selection from the cities returned by the API.
- Refresh every 15 minutes, 30 minutes, hourly, every 3 hours, every 6 hours,
  or manually.
- System, dark, light, and transparent themes.
- Lavender, gold, or sky accent.
- Optional 24-hour change, reverse conversion, and buy/sell cards.
- The main widget is resizable both ways down to **2 × 2**. The separate
  strip is horizontally resizable down to **3 × 1** and stays one row tall.
  The layout adapts its content as the widget size changes.
- English and Arabic (including RTL layout).
- The minimal layout keeps the USD/SYP identifier visible just above the rate,
  so the giant number still has context.
- In the detailed layout, tap the refresh icon to sync; tap the gear or the
  card to change settings. In the minimal layout, tap anywhere on the card to
  open settings; rates update in the background.

The main widget targets 4 × 2 and can be resized down to 2 × 2 or up to
larger sizes. It switches to the minimal layout automatically at small or
very wide/short sizes. The separate strip targets a wide 4 × 1 and can be
resized horizontally down to 3 × 1 (it stays one row tall). Long-press a
placed widget and drag its handles to resize. The transparent theme shows
the wallpaper through the card.

## Build

Requirements: JDK 17+, Android SDK (compile SDK 37 installed), and Gradle
wrapper (already included).

1. Create `local.properties` in the project root:

   ```properties
   sdk.dir=/path/to/Android/Sdk
   SPTODAY_API_KEY=your_sp_today_api_key
   ```

   `SPTODAY_API_KEY` can instead be set as an environment variable of the same
   name. The key is generated into `BuildConfig`.

2. Build:

   ```bash
   ./gradlew assembleDebug
   # or
   ./gradlew assembleRelease
   ```

3. Install:

   ```bash
   adb install -r app/build/outputs/apk/release/app-release.apk
   ```

4. On the phone, add the widget from the launcher's widget picker (search for
   **Lira Widget**). Open its settings, choose options, and save.

The release build is signed with the local debug keystore so it can be
sideloaded. Replace the signing config before publishing to a store.

## Download

The signed APK is attached to the [latest release](https://github.com/ADH787/lira-widget/releases/latest).
It is debug-signed and intended for sideloading.

> [!WARNING]
> The published APK contains a compiled SP-Today API key, and anyone who
> downloads the APK can extract it. If that key is private, build the app
> yourself with your own key instead of using the prebuilt APK.

## API

The app calls:

```text
GET https://api-v2.sp-today.com/api/v1/currencies?unit=new
X-API-Key: <SPTODAY_API_KEY>
```

The endpoint returns the new-lira feed. Old-lira values are derived from the
new-lira values (`× 100`).

### Quota fallback

SP-Today's free API key plan is limited to **100 requests per month**. If the
keyed endpoint fails, returns HTTP 429 / `QUOTA_EXCEEDED`, or its response cannot
be parsed, the app automatically falls back to SP-Today's public live snapshot:

```text
GET https://sse.sp-today.com/snapshot
```

That snapshot is keyless and carries old-lira values, which the app normalizes
to new lira (`÷ 100`) before caching. The widget therefore keeps syncing when
the API quota is exhausted. If both sources fail, the widget keeps its cached
rate and shows an offline/cached state. The snapshot is an undocumented public
endpoint used by the SP-Today website and may change without notice.

The API key is embedded in the APK by design (there is no login server). Anyone
with the APK can extract it. The published release APK in this repository
contains a compiled key; build from source with your own key for private use or
a proxy/per-user key design for wider distribution.

## Refresh behavior

Polling is scheduled with the platform `JobScheduler`, not an exact alarm, so
Android can delay background refresh to save battery. Tapping refresh runs an
immediate one-off job; if the network is unavailable, the widget keeps the
cached rate and shows a cached/offline state. The scheduler is persisted across
reboots and rescheduled on boot.

## Project layout

```text
app/src/main/java/com/ahmad/lirawidget/
  data/      API client, cached market data, per-widget config
  ui/        widget settings activity and palette
  util/      formatting helpers
  widget/    AppWidgetProvider, JobService, scheduler, RemoteViews renderer
app/src/main/res/
  layout/    widget and settings layouts
  xml/       AppWidgetProviderInfo (base and API 31+)
  values*/   English/Arabic resources
```

## Notes

- Data and rates belong to SP-Today.
- The app does no analytics and has no trackers. It only sends the API request
  needed to refresh rates.
- Tested on Android 13 via Waydroid and built against SDK 37.
