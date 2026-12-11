# 🎵 CiveMusic

> 一款自给自足的 Android 音乐播放器 —— 原生开发、零第三方依赖，搜索来自自建的 Meting 服务。

**~300 KB** · **Android 8.0+** · **零第三方库** · **全矢量图标** · **MIT**

## 这是什么

CiveMusic 是一个「自己动手」的音乐播放器：搜索、播放、歌词、收藏、歌单、离线缓存，全部在手机本地完成。数据源是跑在 Termux 上的**自建 Meting 服务**（Cloudflare Tunnel 暴露）。

干净、轻量、完全可控——没有广告、没有推荐流、没有后台常驻，整个 App 不到 1MB。

## 能做什么

- 🔍 **搜索**：网易云公开接口，一次最多 100 首
- 🎧 **播放**：直链优先秒开，MediaPlayer 流式播放
- 📜 **歌词**：LRC 滚动、点击跳转、当前行高亮
- ❤️ **收藏**：爱心单击收藏，长按收藏到歌单
- 📚 **歌单**：自定义名称/简介，多歌单管理
- 💾 **离线**：下载到 `Music/CiveMusic/`，播放优先用本地文件
- 🔔 **通知栏**：收起（封面/歌名/上一首/播放/下一首）、展开大卡片（歌词/进度/收藏/词）
- 🌗 **主题**：浅色 / 深色 / 跟随系统
- 🎼 **播放模式**：列表循环 / 单曲循环 / 随机
- 🔄 **热更新**：主题色、文案由服务器 `/app/config.json` 下发
- 📦 **应用内更新**：`/app/version.json` 检测 → 下载 → 安装
- 🎙️ **系统集成**：MediaSession（耳机/蓝牙按键）

## 技术栈

Android 原生（Java）· SQLite · MediaPlayer · MediaSession · RemoteViews · 零第三方依赖

## 下载

[Releases](../../releases) 页面下载最新的 `app-debug.apk` 安装。

## 构建

- **GitHub Actions**（推荐）：推 `main` 自动出 APK；推 `v*` tag 自动创建 Release 并上传 APK
- **本地**：`gradle :app:assembleDebug`

## License

MIT · Made by LouFung
