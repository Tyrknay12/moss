# Moss

English · [Русский](README.ru.md)

A small, fast Android music client for your own **Navidrome** server (Subsonic / OpenSubsonic).

<p align="center">
  <img src="docs/screenshots/connect.png" width="240" alt="Connection screen">
  <img src="docs/screenshots/lyrics.png" width="240" alt="Synced lyrics">
</p>

- Browse artists, albums, playlists and favourites; debounced search.
- Background playback with a media notification, queue, shuffle/repeat and sleep timer.
- Streaming cache and resumable offline downloads with a download manager.
- Synced lyrics from your server.
- Dark, light or system theme; Russian and English UI.
- Sideload-friendly in-app updates from a JSON feed.

## Build

```bash
./gradlew :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-universal-debug.apk`


## Connect

Enter your Navidrome URL and sign in with a password or an API key. Plain `http://` is accepted only for private/LAN addresses.

Update feed: `https://raw.githubusercontent.com/Tyrknay12/moss/main/update.json`

## License

GPL-3.0-or-later. See [LICENSE](LICENSE).

## Project status

This is a personal project made for my own use. I will rarely respond to issues or pull requests, but feel free to fork it if you want more.
