# 🎵 CiveMusic

> 自用的音乐播放器 —— 原生 Android，零第三方依赖，搜索来自自建的 Meting 服务。

**299 KB** · **Android 8.0+** · **零第三方依赖** · **全矢量图标**

---

## ✨ 功能

- 🔍 **搜索**：经 Termux 上的 Meting 服务（网易云公开接口），一次 100 首
- 🎧 **播放**：直链优先、歌词滚动/点击跳段/当前行绿色高亮
- ❤️ **收藏**：爱心单击收藏，长按收藏到歌单
- 📚 **歌单**：自定义名称/简介，多歌单管理
- 💾 **离线**：下载到 `Music/CiveMusic/`，下次播放自动优先本地文件
- 🔔 **通知栏**：收起态（封面/歌名/上一首/播放/下一首）、展开态大卡片（爱心/词/歌词/进度）
- 🌗 **主题**：浅色 / 深色 / 跟随系统
- 🔄 **热更新**：主题色、文案、关于页由服务器 `/app/config.json` 下发
- 📦 **应用内更新**：`/app/version.json` 检测 → 下载 → 安装
- 🎼 **播放模式**：列表循环 / 单曲循环 / 随机

## 🏗️ 技术栈

| 层 | 实现 |
| --- | --- |
| UI | Android 原生 View（Java） |
| 数据 | SQLite（原生 API） |
| 网络 | HttpURLConnection + org.json |
| 播放 | MediaPlayer + MediaSession |
| 通知 | RemoteViews 自定义通知 |
| 图标 | VectorDrawable（无 PNG） |

## 📦 构建

### GitHub Actions（推荐）
推送即自动出 debug APK（`.github/workflows/build-apk.yml`），在 Actions 页面下载 artifact。

### 本地
```bash
gradle :app:assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

## 🖥️ 服务端

CiveMusic 依赖一个 Meting 服务（默认 `https://music.loufung.cn`）：
- `api.php?types=search|url|lyric|pic`（Meting 接口）
- `/app/config.json`（热更新配置）
- `/app/version.json`（版本信息）

## 📄 License

MIT
