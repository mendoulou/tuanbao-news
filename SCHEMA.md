# TBStudy — App Schema (v0.4, implemented)

A small Android app for a child to follow current affairs through three official
sources:

- **看** — CCTV《新闻联播》video, live and 30-day replay, with the official
  programme brief and jumpable segment timestamps.
- **听** — 中国之声 (CNR) and 陕西青少广播 FM105.5 live radio.
- **读** — 中国新闻网 (China News Service) 时政 feed, with the full article read inside the app.

No channel surfing, no accounts, no ads, no downloads.

Working name: **TBStudy** · package `com.tuanbao.news` · version `0.2.6`.

---

## 1. Scope

-《新闻联播》remains the primary content: live only during the broadcast window,
  replay for the last 30 days.
- The 广播 tab shows two stations at once: 中国之声 and FM105.5 陕西青少广播.
  Phone splits the tab into top/bottom halves; tablet splits it into left/right
  halves. Only one station plays at a time. No station tabs.
- Radio keeps playing when the tab is left, the app is backgrounded, or the
  screen is locked, via a foreground MediaSessionService.
- The 时事新闻 tab shows official RSS headlines and summaries, and opens the
  full article inside the app. Source attribution is always kept.
- Phone and tablet, portrait/landscape, simplified Chinese UI, large touch targets.
- No downloads, accounts, analytics, ads, or third-party content.

---

## 2. Screens

### Main navigation
- Bottom bar: **新闻联播 / 时事新闻 / 广播**.
- The selected tab is kept while the app is running; Android back returns to
  the 新闻联播 tab first.

### 新闻联播 tab
- Top bar: date + time (Beijing), refresh, about.
-《新闻联播》hero: date/weekday, state (直播中 / 今晚 19:00 / 回看), play button,
  “本期看点 N 条”.
- 最近 30 天 list.
- Tablet: two columns — hero + 本期看点 preview on the left, 30-day list on the right.
- Tapping a date selects it; tapping the hero opens the full-screen player.

### 时事新闻 tab
- Phone: China News 时政 feed with title, summary, source/time; tapping opens the full article in-app.
- Tablet: list on the left, selected summary + source information + related
  headlines on the right.
- No back arrow; the bottom bar switches tabs.

### 广播 tab
- Dark split screen: phone top half = 中国之声, bottom half = FM105.5;
  tablet left half = 中国之声, right half = FM105.5.
- Both station panels are always visible; tapping one switches playback and
  stops the other. No station tabs or selector chips.
- No seek bar, no speed, no replay. Leaving the tab does not stop playback.
- Notification and lock-screen controls provide play/pause.
- The bottom bar switches to its dark variant.

### Video player
- Phone: video on top, official 本期看点 sheet below.
- Tablet: video left, text panel right.
- Official brief items show VDN segment timestamps when available; tapping a
  timestamp seeks to that part.
- Replay speed 1.0x / 1.5x / 2.0x, persisted. Live/timeshift stay at 1.0x.
- Live stops at EPG end. The bottom bar is hidden while the player is open.

---

## 3. Data sources (validated)

### CCTV《新闻联播》
- 30-day list:
  `https://api.cntv.cn/NewVideo/getVideoListByColumn?id=TOPC1451528971114112&n=40&sort=desc&p=<1|2>&mode=0&serviceId=tvcctv`
  - `brief` → official “本期节目主要内容” text.
- Today's EPG: `https://api.cntv.cn/epg/epginfo?serviceId=shiyi&d=YYYYMMDD&c=cctv1`
- VOD + segments: `https://vdn.apps.cntv.cn/api/getHttpVideoInfo.do?pid=<guid>`
  - `hls_url` (default), `video.chapters[]` (fallback), `segments[]` (timestamps).
- Live: CCTV-1 HLS master URLs; timeshift fallback appends
  `&begintimeabs=<programStartEpochMs>`.
- Video capped at 1024×576 / 1.4 Mbps for low-end devices.

### 中国之声 / FM105.5
- 中国之声 stream: `https://ngcdn001.cnr.cn/live/zgzs/index.m3u8`
  - Open HLS, AAC-LC 48 kHz stereo, ~192 kbps; no key/referer required.
- FM105.5 陕西青少广播: resolve `https://radio5.cn/api/play/play/2568?type=post`
  with `Referer: https://radio5.cn/play/radio/sxtvs-myfm`; the JSON
  `stream_url` is a signed 云听 HLS URL.
  - Fallback: `https://s.123tv.cn/b/cnr.php?id=sxqs` redirect.
- 中国之声 schedule page: `https://www.cnr.cn/jmb/erji/zgzs.html`
- Live only; no public replay endpoint was found.

### 中国新闻网
- RSS: `https://www.chinanews.com.cn/rss/china.xml`
  - 30 items, `title`, `link`, `description`, `pubDate`.
- Article pages are fetched in-app and the `div.left_zw` paragraphs are shown
  with source attribution, using Jsoup. No external browser jump.
- The RSS summary is used while the full article is loading or if parsing fails.
- A simple child-safety filter removes crime/accident/disaster items before
  display. The filter only decides visibility; it never rewrites official text.

---

## 4. Playback / loading rules

1. Home loads CCTV archive + EPG and China News RSS in parallel.
2. Episode states: `LIVE` (today, inside EPG window), `UPCOMING` (today, before
   start), `REPLAY` otherwise.
3. Replay prefers the official VOD guid; timeshift is only a fallback for a very
   recently aired episode not yet in VOD.
4. Official brief is parsed into numbered items, including 联播快讯 sub-items.
   VDN segment titles are matched to brief items; when counts match, order is the
   fallback. Items without a segment remain readable but not jumpable.
5. Radio starts with 中国之声 when the 广播 tab opens; tapping the other half
   switches stations. Leaving the tab stops playback; no background service in
   v0.2.4.
6. China News is cached in `filesDir/chinanews-cache.json`; CCTV archive in
   `filesDir/cctv-cache/archive.json`.

---

## 5. Data model (main types)

```kotlin
data class Episode(
    val date: LocalDate,
    val title: String,
    val guid: String?,
    val durationSec: Int,
    val epgStartMs: Long?,
    val epgEndMs: Long?,
    val imageUrl: String?,
    val brief: String?,
)

data class BriefItem(val number: Int, val title: String, val subItems: List<String>)
data class BriefEntry(val item: BriefItem, val segment: MediaSegment?)
data class MediaSegment(val title: String, val startMs: Long, val endMs: Long)

data class NewsItem(
    val title: String,
    val link: String,
    val summary: String,
    val publishedAtMs: Long,
)
```

---

## 6. Tech stack / structure

- Kotlin, Jetpack Compose, Material 3, Media3 ExoPlayer (HLS + AAC), OkHttp,
  kotlinx.serialization, java.time with core-library desugaring.
- minSdk 24, compile/target SDK 36, build-tools 36.1.0.
- Build: `./gradlew :app:assembleDebug`
- Output: `app/build/outputs/apk/debug/app-debug.apk`
- Main structure:
  ```
  app/src/main/java/com/tuanbao/news/
    MainActivity.kt
    data/{Models,EpisodeMapper,BriefParser,CctvRepository,ChinaNewsRepository,RadioStation,RadioRepository}.kt
    player/{NewsPlayerSession,RadioPlaybackService,RadioController}.kt
    ui/{TuanbaoApp,HomeScreen,PlayerScreen,RadioScreen,NewsScreen,HomeViewModel}.kt
    ui/theme/Theme.kt
    util/TimeUtils.kt
  ```

---

## 7. Known limitations / next steps

- Replay VOD is ~270p; the HD timeshift fallback can garble on software decoders.
- Segment timestamps may lag behind a just-published VOD episode; text still shows.
- 中国之声 is live only; no public replay endpoint.
- China News RSS is a rolling 30-item feed, not a 30-day archive; full article text is loaded on demand.
- Radio background playback requires notification permission on Android 13+;
  if denied, playback continues but the notification may be hidden.
- No radio replay / time-shift; both stations are live only.
- CCTV/CNR/China News endpoints may change; each source is isolated in its repository.
- No downloads (explicitly out of scope); debug APK for family sideloading.
