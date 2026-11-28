# TBStudy

一个给家里小朋友看新闻的 Android 应用：**看《新闻联播》**、**听中国之声**、**读中国新闻网**。

- **看**：CCTV-1《新闻联播》直播与最近 30 天回看；播放器下方是央视官方节目简介，按官方分段标注时间，点标题跳到对应片段。
- **听**：中国之声 24 小时新闻广播 + FM105.5 陕西青少广播，纯音频直播；没有进度条、没有倍速；锁屏或切到后台后可以继续播放。
- **读**：中国新闻网「时政」RSS，标题 + 摘要 + 正文；正文在应用内阅读，不再跳到外部浏览器；不做 AI 改写。
- 手机和平板都支持；底部三个页面：新闻联播 / 时事新闻 / 广播。平板使用左右分栏阅读页。
- 没有广告、没有账号、没有下载。

- 应用名称：**TBStudy**
- 包名：`com.tuanbao.news`
- 版本：`0.2.6`

## 安装

APK 路径：

```
app/build/outputs/apk/debug/app-debug.apk
```

安装到手机/平板：

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## 构建

本机已经准备好 JDK 和 Gradle（放在 `tools/` 下，不提交）。

需要 JDK 17+ 和 Android SDK（API 36）。用 Android Studio 打开项目，或直接使用 Gradle wrapper：

```bash
# 确保 local.properties 或 ANDROID_HOME 指向 Android SDK
./gradlew :app:assembleDebug
```

APK 输出：`app/build/outputs/apk/debug/app-debug.apk`。

## 内容来源

- **视频 / 官方文字**：央视网
  - 30 天目录：`api.cntv.cn/NewVideo/getVideoListByColumn`
  - 当天节目时间：`api.cntv.cn/epg/epginfo`
  - 回看视频：`vdn.apps.cntv.cn/api/getHttpVideoInfo.do?pid=<guid>`
  - 官方分段标题 / 时间：同一 VDN 接口的 `segments[]`
  - 时移兜底：CCTV-1 时移 HLS（仅用于刚播完、VOD 尚未发布的节目）
- **广播**：央广网中国之声 / 陕西青少广播 FM105.5
  - 中国之声直播：`https://ngcdn001.cnr.cn/live/zgzs/index.m3u8`（开放 HLS，AAC）
  - 中国之声节目表：`https://www.cnr.cn/jmb/erji/zgzs.html`
  - FM105.5：通过 `https://radio5.cn/api/play/play/2568?type=post` 获取当前的云听 HLS 地址
    （请求需要 `Referer: https://radio5.cn/play/radio/sxtvs-myfm`，地址带临时签名）
- **文字**：中国新闻网官方 RSS
  - 时政：`https://www.chinanews.com.cn/rss/china.xml`

## 说明

- 回看默认走央视 VOD（标清，约 270p），在手机和平板上都能稳定播放；只有节目刚刚播完、
  VOD 尚未发布时才临时使用时移流。
- 直播只在《新闻联播》播出时段开放；节目播完会自动停止，不会继续播放 CCTV-1 的其他节目。
- 回看支持 1.0x / 1.5x / 2.0x 倍速（播放器右下角切换，会记住选择）；直播和时移保持 1.0x。
- 官方分段时间来自央视 VDN。刚播完的当天节目，分段信息可能比视频晚一点生成；
  在分段出现前，文字仍然可读，只是不能点时间跳转。
- 广播页同时显示两个台：中国之声和 FM105.5。手机上下两半、平板左右两半；只有直播、不支持回听；一次只播放一个台。
- 广播使用前台媒体服务，锁屏或切到其他应用后会继续播放；通知栏和锁屏可以暂停/继续。Android 13+ 首次进入广播页会请求通知权限。
- 中国新闻网正文在应用内直接显示，保留来源署名和正文说明；仅用于家庭阅读，不对外转载。
  对犯罪、事故等不适合小朋友的条目做了简单过滤。
- 央视、央广、中新网的接口或 CDN 地址以后可能变化；如果失效，需要更新对应的 Repository。
- 没有下载功能；没有通知提醒（可以后续加）。
- 这是家庭自用的小应用，不包含任何第三方广告或统计。

## 贡献者

1. **mendoulou** — 项目发起、需求与真机测试
2. **Claude Code** — 代码实现协助
