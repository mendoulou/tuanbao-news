# 团宝看新闻 — App Schema (v0.3, implemented)

A small, locked-down Android app for **one programme only**: CCTV-1《新闻联播》.
Made for the user's nephew to follow current politics. No channel surfing,
no other shows, no accounts, no ads.

Working name: **团宝看新闻** · package `com.tuanbao.news`.

---

## 1. Scope (v1, agreed)

- Only《新闻联播》 (daily 19:00 Asia/Shanghai, CCTV-1).
- **Live** playback only while the programme is on air; the app stops the live
  stream at the EPG end time so it cannot continue into the next CCTV-1 programme.
- **Replay** for the **last 30 days**.
  - Default: CCTV official per-episode VOD (most compatible; ~270p).
  - Fallback: CCTV-1 timeshift stream, only when an episode has aired but is
    not yet in the VOD list.
- **No downloads.**
- Phone and tablet, portrait/landscape, simplified Chinese UI, large touch targets.
- No channel list, search, browser, external links, other programmes, analytics or ads.

---

## 2. Screens

### Phone
- Top bar: 新闻联播 · 每天 19:00 · CCTV-1, refresh, about.
- Hero card for the selected date: date/weekday, state (`直播中` / `今晚 19:00` / `回看`),
  big play button.
- `最近 30 天` list below: one row per day, with weekday, duration, and state.
- Tapping a date selects it and scrolls back to the hero.
- Player: fullscreen, play/pause, seek for VOD, programme-end state.

### Tablet (≥840dp)
- Two-pane: 30-day list on the left, large hero + info card on the right.
- Playback opens the fullscreen player (same player component).

### Player
- Black fullscreen with ExoPlayer.
- Status: 直播 / 高清回看 / 标清回看.
- Replay speed: **1.0x / 1.5x / 2.0x**, selected from the bottom-right menu;
  the choice is persisted. Live and timeshift fallback stay at 1.0x.
- Live and timeshift stop at the episode end; VOD ends naturally.
- Errors: retry, friendly message, return.
- No other CCTV-1 content is reachable.

---

## 3. Data sources (validated)

### 30-day episode list
```
GET https://api.cntv.cn/NewVideo/getVideoListByColumn
    ?id=TOPC1451528971114112&n=40&sort=desc&p=<1|2>&mode=0&serviceId=tvcctv
```
JSON `data.list[]`, each with `title`, `guid`, `time`, `length`, `image`, `url`, `brief`.
- Fetch pages 1–2 (~80 entries, ~45 days).
- Group by date; prefer the `19:00` entry, fall back to `21:00`, then any entry.
- Keep the latest 30 dates.

### Today's exact broadcast time
```
GET https://api.cntv.cn/epg/epginfo?serviceId=shiyi&d=YYYYMMDD&c=cctv1
```
JSON `cctv1.program[]`; pick `showTime == "19:00"` and title contains `新闻联播`.
`st` / `et` are epoch seconds. Used to:
- add today's row before the column API publishes it;
- decide live/upcoming/replay;
- build the timeshift URL and the live stop time.

### Live / timeshift (CCTV-1)
```
https://ldncctvwbcdbyte.volcfcdn.com/ldncctvwbcd/cdrmldcctv1_1/index.m3u8?b=200-2100
```
Backup:
```
https://ldncctvwbcdbd.a.bdydns.com/ldncctvwbcd/cdrmldcctv1_1/index.m3u8?b=200-2100
```
Timeshift for an episode (fallback only when no VOD guid exists):
```
<live url>&begintimeabs=<startEpochMs>
```
Retention verified: 6 days back works; exactly 7×24h back returns 404.
The API's timeshift window is treated as "last 7 days".

### Per-episode VOD (8–30 days)
```
GET https://vdn.apps.cntv.cn/api/getHttpVideoInfo.do?pid=<guid>
```
- `hls_url` → standard HLS VOD (`.../<guid>/main.m3u8?maxbr=2048`), ~270p.
- If `hls_url` is missing, fall back to `video.chapters[].url` and play the MP4
  chapters as a concatenated playlist.
- No login, no signature, no DRM key.

---

## 4. Playback rules

1. Home fetches the 30-day column list (2 pages) + today's EPG; merges them.
2. `EpisodeState`:
   - `LIVE`: date = today and now ∈ [epgStart, epgEnd].
   - `UPCOMING`: date = today and now < epgStart.
   - `REPLAY`: otherwise.
3. Play:
   - Live (only during the window): live URL; stop at `epgEnd` using wall-clock.
   - Replay:
     - Prefer the official VOD `guid` (starts at a keyframe, stable on all devices).
     - If VOD is unavailable and EPG start is within 7×24h → timeshift URL.
     - Timeshift stops when the player position reaches the episode duration.
   - The player caps video at 1024×576 to stay friendly to low-end decoders.
   - VOD playback uses the saved speed (1.0x/1.5x/2.0x). Live and timeshift
     are forced to 1.0x; the speed control is hidden for them.
4. A live-ended screen offers only "返回列表"; it never restarts live after the
   programme window. Replay is available from the list.
5. Error handling: primary/backup CDN; timeshift→VOD fallback; retry UI.

---

## 5. Data model

```kotlin
data class Episode(
    val date: LocalDate,
    val title: String,          // 新闻联播
    val guid: String?,          // CCTV VOD id
    val durationSec: Int,
    val epgStartMs: Long?,      // known for today / on demand
    val epgEndMs: Long?,
)

enum class EpisodeState { LIVE, UPCOMING, REPLAY }

sealed interface PlaybackSource {
    data class Live(val urls: List<String>)
    data class Timeshift(val urls: List<String>, val startMs: Long, val endMs: Long)
    data class Vod(val urls: List<String>)
    data class Chapters(val urls: List<String>)
    data class Failed(val message: String)
}
```

Local cache: last column-list JSON in `filesDir/cctv-cache/archive.json`; EPG cached in memory.
No Room, no analytics, no account data.

---

## 6. Tech stack / build

- Kotlin, Jetpack Compose, Material 3, Media3 ExoPlayer (HLS), OkHttp,
  kotlinx.serialization, java.time with core-library desugaring.
- minSdk 24, compile/target SDK 36, build-tools 36.1.0.
- Single APK; debug-signed for family sideloading.
- Build:
  ```bash
  ./gradlew :app:assembleDebug
  ```
- Output: `app/build/outputs/apk/debug/app-debug.apk`.
- Project structure:
  ```
  app/src/main/java/com/tuanbao/news/
    MainActivity.kt
    data/{Models,EpisodeMapper,CctvRepository}.kt
    player/NewsPlayerSession.kt
    ui/{TuanbaoApp,HomeScreen,PlayerScreen,HomeViewModel}.kt
    ui/theme/Theme.kt
    util/TimeUtils.kt
  ```

---

## 7. Known limitations / next steps

- Replay VOD is ~270p. The timeshift HD fallback can garble on software
  decoders (e.g. the Android emulator); the default VOD path was verified clear.
- CCTV CDN/API endpoints may change; the sources are isolated in `CctvRepository`.
- No daily 19:00 reminder yet (optional next step).
- No offline download (explicitly out of scope).
- Debug APK for personal use; a release keystore is only needed for distribution.
