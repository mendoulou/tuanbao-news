# 团宝看新闻

一个只播放央视《新闻联播》的 Android 应用，给家里的小朋友每天看新闻、了解时事。

- 只有《新闻联播》：没有频道列表、没有其他节目、没有广告、没有账号。
- 每天 19:00 看直播（只在《新闻联播》播出时段开放）。
- 最近 30 天回看。
- 回看支持 1.0x / 1.5x / 2.0x 倍速（播放器右下角切换，会记住选择）；直播固定 1.0x。
- 手机和平板都支持；平板使用左右分栏。
- 内容来自央视网（CCTV）官方公开接口。

## 安装

APK 路径：

```
app/build/outputs/apk/debug/app-debug.apk
```


安装到手机/平板：

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

应用名称：**团宝看新闻**  
包名：`com.tuanbao.news`

## 构建

本机已经准备好 JDK 和 Gradle（放在 `tools/` 下，不提交）：

需要 JDK 17+ 和 Android SDK（API 36）。用 Android Studio 打开项目，或直接使用 Gradle wrapper：

```bash
# 确保 local.properties 或 ANDROID_HOME 指向 Android SDK
./gradlew :app:assembleDebug
```

APK 输出：`app/build/outputs/apk/debug/app-debug.apk`。

## 播放来源

- 节目单 / 30 天目录：央视栏目接口 `api.cntv.cn/NewVideo/getVideoListByColumn`
- 当天《新闻联播》时间：央视 EPG 接口 `api.cntv.cn/epg/epginfo`
- 30 天回看：央视 VOD 接口 `vdn.apps.cntv.cn/api/getHttpVideoInfo.do?pid=<guid>`，
  播放其 `hls_url`（默认、最稳定）
- 时移兜底：CCTV-1 时移 HLS，`.../index.m3u8?b=200-2100&begintimeabs=<节目开始毫秒>`
  （只在当天节目已播出、但还没进入 VOD 目录时使用）
- 直播：CCTV-1 公共 HLS 主播放列表

回看默认走央视 VOD（标清，约 270p），在手机和平板上都能稳定播放。只有节目刚刚播完、
VOD 尚未发布时，才临时使用时移流（高清兜底）。直播只在《新闻联播》播出时段开放；
节目播完会自动停止，不会继续播放 CCTV-1 的其他节目。

## 说明

- 只播放《新闻联播》；直播入口只在节目播出时间显示。
- 回看默认是央视 VOD 的标清画质；时移高清仅作为刚播完时的兜底。
- 倍速只作用于回看；直播和时移兜底保持 1.0x，避免追帧卡顿。
- 没有下载功能；没有通知提醒（可以后续加）。
- 这是家庭自用的小应用，不包含任何第三方广告或统计。
- Android 模拟器的软件 H.264 解码器在部分时移流上可能出现绿色花屏；真机一般使用硬件解码，
  且默认 VOD 路径已验证正常。
- 央视接口或 CDN 地址以后可能变化；如果失效，需要更新 `CctvRepository` 中的来源。

## 贡献者

1. **mendoulou** — 项目发起、需求与真机测试
2. **Claude Code** — 代码实现协助
