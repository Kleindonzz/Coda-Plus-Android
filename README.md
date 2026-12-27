# Coda-Plus for Android

参考 Coda-Plus `dev` 分支（macOS / iOS SwiftUI 客户端）移植的安卓客户端骨架。
目标仓库名建议：`Coda-Plus-Android`（或 `Coda-Plus for Android`）。

> 好的音乐，没有“围墙”

## 当前状态（骨架）

- Kotlin + Jetpack Compose（Material 3），单 Activity。
- 底部导航：首页 / 探索 / 资料库，对应 Swift 版 `Home` / `Explore` / `Library`。
- 迷你播放栏 + 全屏播放器占位页（播放/暂停、上一首/下一首、进度条 UI）。
- 探索页搜索框占位；搜索历史（最多 20 条）待接数据源。
- 数据模型占位：`Track` / `Playlist`（`data/Models.kt`）。

## 尚未移植

- 播放内核（计划 Media3 / ExoPlayer + MediaSession + 通知栏控制）。
- 插件源 / 平台账号（网易云、Apple Music、QQ 音乐等）与取流。
- 歌词（逐字歌词、桌面歌词对应安卓悬浮窗需另行评估）。
- 下载、缓存、音质切换、待播清单/历史、相似推荐续播。
- 液态玻璃等 Apple 平台专属视觉（安卓用 Material 3 表达，不照搬）。
- 同步、小组件（App Widget）、Cover Flow。

## 工程

- `applicationId`: `com.kleindonzz.codaplus`
- minSdk 26 / targetSdk 35 / compileSdk 35，JDK 17。
- AGP 8.7.3，Kotlin 2.0.21，Compose BOM 2024.12.01，Gradle 8.9。

## 构建

需要 Android Studio 或本地 Android SDK + JDK 17：

```bash
# 首次生成 Gradle Wrapper（本骨架未附 wrapper jar）
gradle wrapper --gradle-version 8.9
./gradlew :app:assembleDebug
```

APK 输出：`app/build/outputs/apk/debug/app-debug.apk`

## 许可证

Coda-Plus 上游为 AGPL-3.0；本仓库发布前请同步附带 `LICENSE` 并确认衍生作品义务。
