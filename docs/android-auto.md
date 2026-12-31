# Android Auto User Guide

Senjya's music library can be browsed and played from **Android Auto**
(phone projection to a supported car head unit) — Downloads, Favorites,
Playlists and Recent, plus voice search ("Play *song* on Senjya").
Video and books are not available in the car by design: Android Auto's
media apps are audio while driving, and Senjya books are text.

Android Automotive OS (cars with a built-in Android infotainment
system where apps install on the car itself) is **not** supported.

## Before you drive

1. **Set up Senjya on the phone first.** Android Auto cannot sign you
   in. Open Senjya on the phone, enter your server address (accepting
   cleartext HTTP only if your server is on your own network), and
   sign in. The car session reuses that server and session.
2. **Make Senjya appear in the car.** Senjya is distributed via
   GitHub Releases (direct sideload), not the Play Store, so Android Auto hides it
   until you enable its developer option (Google's officially
   supported path for sideloaded media apps):
   - Phone: **Settings → Apps → Android Auto → Advanced → Additional
     settings in the app** (on Android 9 or lower, open the Android
     Auto app itself).
   - Scroll to **About**, tap **Version** repeatedly (about 10 times)
     until developer mode is enabled, then open the overflow menu →
     **Developer settings** → enable **Unknown sources**.
   - Connect the phone to the car (USB or wireless Android Auto).
     Senjya appears among the car's media apps. Your phone must run
     **Android 9 (API 28) or higher** for Android Auto at all.
   - Android Auto updates can reset developer mode or the **Unknown
     sources** toggle. If Senjya worked before and vanished, re-check
     that toggle first. Recent Android Auto versions (17.8–18.0) have
     also been observed to list sideloaded media apps inconsistently:
     the app disappears in some sessions and returns after a reconnect.
     Make sure the installed APK is the phone app (`com.senjya.android`),
     not Senjya TV.
3. **Keep the phone connected and powered.** Playback runs on the
   phone (streaming from your server, or from downloads); the car is
   the display and controls. Normal Android Auto rules apply.

## The server must be reachable from the car

This is the part that surprises self-hosters: in the car, your phone
is usually **not** on your home network, so a LAN-only server address
such as `http://192.168.1.50:8009` will not answer. The car will show
"Senjya is unavailable" in that case — the app is working, the server
just can't be reached.

For streamed playback away from home, use one of:

- **VPN:** an always-on WireGuard/Tailscale VPN on the phone that can
  reach your Senjya server, then keep using the LAN address (or set
  the Senjya server address to the VPN-side address in the phone app).
- **Remote HTTPS access:** a reverse proxy / tunnel exposing your
  Senjya server over HTTPS, and set that HTTPS address as the server
  in the phone app. (This is also the better setup for any phone use
  away from home.)

**Offline alternative:** download albums/tracks in the phone app
first (Downloads). The car's **Downloads** tab plays them with no
network at all, and Android Auto prefers a completed download over
streaming whenever the track exists locally.

## What's in the car

- **Downloads** — completed music downloads on the phone.
- **Favorites** — your favorite albums and tracks.
- **Playlists** — your Senjya playlists (music tracks).
- **Library** — browse **Recent** (most-played tracks and recently added
  albums), **Albums**, **Artists**, **Songs**, and **Genres**.
- **Voice / search** — "Play *X* on Senjya" and in-car search cover
  the full library, including albums not listed above.
- Tapping an album or playlist plays it in order; shuffle/repeat and
  next/previous work from the car, and progress still syncs to the
  server (including scrobbling) exactly as from the phone app.

## Troubleshooting

| Symptom | Likely cause |
| --- | --- |
| Senjya doesn't appear in the car's media apps | "Unknown sources" not enabled or reset after an Android Auto update, phone below Android 9, `app-tv` (Senjya TV, `com.senjya.android.tv`) installed instead of the phone app (`com.senjya.android`), app hidden in Android Auto's **Customize launcher**, app disabled or put to sleep by battery settings, or the phone app was never opened/signed in. Force-stop and reopen both Android Auto and Senjya, then reconnect. Sideloaded media apps can also vanish for a session on Android Auto 17.8–18.0; reconnecting restores them. |
| Car shows "Senjya is unavailable…" | No server configured, signed out, or the server is unreachable from the car's network (see above). Open Senjya on the phone and check the server connection. |
| Lists are empty but sign-in works at home | The server address is LAN-only and unreachable in the car. Use VPN/HTTPS remote access, or play from Downloads. |
| Playback stalls away from home | Same reachability issue mid-stream (e.g. VPN dropped). Downloads are immune. |
| No artwork in the car | Artwork comes from your server; if the server is unreachable artwork is skipped (audio still plays once streaming works). Downloads keep their downloaded artwork. |

## Limitations

- Music only, and only while the phone is connected to the car with
  Android Auto active.
- Only the phone app (`com.senjya.android`) declares Android Auto
  support. Senjya TV (`com.senjya.android.tv`) intentionally has no
  `com.google.android.gms.car.application` declaration and will never
  appear in the car, even when installed on a phone.
- No Android Automotive OS support, and no Google Play listing (so
  the "Unknown sources" step above is required today).
- Browse lists are intentionally short in the car (driver safety);
  use voice search for deep catalogue access.
- Multi-item **Play all** / **Shuffle all** queue requests are capped
  at 50 tracks (artists, genres, all albums, all playlists, and recent).
