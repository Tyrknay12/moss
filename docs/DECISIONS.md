# Decisions

One line per ambiguous decision: what was chosen and why. Newest at the bottom.

- App name **Moss** (`dev.tyrknay.moss`) — short, Latin, not an existing music player; evokes a quiet, growing library.
- Native **Kotlin + Jetpack Compose + Material 3** only — required, no WebView or cross-platform runtime.
- `minSdk 28`, `compileSdk`/`targetSdk 36` (Android 16) — covers Android 9+ while targeting the current platform.
- Modules `:app`, `:core:{model,network,data,playback,ui}`, `:feature:{auth,library,player,settings}` — enough separation for layers without a module per screen.
- Toolchain pinned to Gradle 8.14.3, AGP 8.13.2, Kotlin 2.2.20, KSP 2.2.20-2.0.4, JDK 17 — latest stable combination available and mutually compatible.
- Compose BOM 2025.12.01, Media3 1.8.0, Room 2.7.2, Hilt 2.57.1, OkHttp 4.12.0, Coil 2.7.0, Paging 3.3.6, WorkManager 2.10.5 — stable releases resolved from Google Maven/Maven Central.
- Subsonic auth uses per-request salt and `t = md5(password + salt)`; API key auth is used only when the server advertises `apiKeyAuthentication`.
- Credentials are AES-GCM encrypted with an Android Keystore key and stored as ciphertext in DataStore; nothing secret is logged.
- Cleartext HTTP: Android network security config cannot express private IP ranges, so the platform allows cleartext and the app enforces "private/LAN only" in `PrivateAddressGuard` before any request. Documented in the XML itself.
- Play queue is persisted on the server with `savePlayQueue` (5 s debounce) and restored on service start when the player is empty.
- Streaming cache is Media3 `SimpleCache` with an LRU evictor (2 GB default). Cache limit changes apply after restart because the evictor cannot be resized while open.
- Explicit downloads live in app-specific storage, are tracked in Room and are never evicted by the stream cache.
- Downloads run as one unique WorkManager job per song, resumable via HTTP Range, written to `.part` and renamed after size verification.
- WorkManager executor is capped at 3 threads to match the requested download parallelism.
- Lyrics come only from Navidrome: `getLyricsBySongId` when the `songLyrics` extension is declared, then `getLyrics`, then LRC parsing of whatever the server returns.
- Lyrics sync uses binary search over sorted line timestamps; user offset is global and stored in settings.
- UI language is switched by providing a localized `Context` to Compose (`LocalContext`), so both `ru` and `en` switch instantly without recreating the activity.
- Cover art always goes through Coil with a requested server-side size; the notification uses a custom `BitmapLoader` on the same authenticated OkHttp client.
- Album/song lists use Paging 3 where the API is offset-based (`getAlbumList2`, `search3`); playlists and artists load whole because the API returns them whole.
- The "Songs" library tab uses `search3` with an empty query because Subsonic has no "all songs" endpoint; servers that do not support it get an empty state instead of a fake list.
- Dynamic color is opt-in (Android 12+) and off by default to preserve the Moss palette.
- Tests: JVM unit tests for LRC parsing, lyrics sync, auth token, DTO mapping and the API against MockWebServer with Navidrome JSON fixtures.
- Typography uses the bundled Manrope variable font (OFL) with weight variation settings instead of a system-only font, to match the requested design language.
- Screenshot regressions are caught with golden PNGs rendered through Robolectric native graphics and a plain bitmap diff (no Paparazzi/Roborazzi plugin), keeping the toolchain minimal.
- A live Navidrome integration test is opt-in through `MOSS_IT_SERVER` so normal `./gradlew test` stays hermetic, while the real server can be verified on demand.
- The test library embeds cover art and an LRC sidecar for "Fern" so cover art and synchronized lyrics can be exercised end to end.
- Macrobenchmarks live in a separate `:benchmark` module (com.android.test); they compile here but need a connected device to run, so no benchmark numbers are claimed.
- The update feed URL is user-configured instead of hardcoded, because the app is sideloaded and has no store or fixed distribution host.
- Updates are never installed silently: Moss downloads to cache, optionally verifies SHA-256, and delegates installation to the system package installer through a FileProvider.
- The download manager lives in Library → Downloaded rather than in Settings, so progress and offline files are managed where the music is.
- Connectivity is observed through the default network callback and only drives a non-blocking banner; playback and cached browsing keep working offline.
