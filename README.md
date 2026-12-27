# Coda-Plus for Android

参考 Coda-Plus `dev` 分支（macOS / iOS SwiftUI 客户端）移植的安卓客户端。
目标机型：三星 S23 Ultra（arm64、One UI、1440×3088）。

> 好的音乐，没有“围墙”

## 下载

最新 APK 发布：[GitHub Releases](https://github.com/Kleindonzz/Coda-Plus-Android/releases)

## 当前状态

原生 Kotlin + Jetpack Compose（Material 3）+ Media3，单 Activity：

- **播放内核**：Media3 ExoPlayer + MediaSessionService，系统通知栏/锁屏显示封面、歌名、歌手，上一首/播放暂停/下一首可控；随机、循环（关/全部/单曲）、进度拖动。
- **首页**：歌单卡片、最近播放。
- **探索**：搜索（标题/歌手/专辑），搜索框获焦显示搜索历史（最多 20 条、去重、可清除/单删，与 iOS 版一致），热搜词，搜索结果点播、加入待播清单。
- **资料库**：歌单、我喜欢的音乐、最近播放、本地音乐（MediaStore，需授权）。
- **待播清单**：历史 / 正在播放 / 即将播放三段，点按跳播，即将播放可移除。
- **播放器**：全屏播放页、迷你播放栏、喜欢收藏。
- 演示曲库为 SoundHelix 示例音频；插件源（网易云 / Apple / QQ）接入时替换 `data/Catalog.kt` 数据源即可，UI 与播放层不用改。

## 尚未移植

- 插件源 / 平台账号与取流、歌词、下载缓存、音质切换、相似推荐续播、同步、小组件。

## 工程

- `applicationId`: `com.kleindonzz.codaplus`，minSdk 26 / targetSdk 35 / compileSdk 35，JDK 17。
- AGP 8.7.3，Kotlin 2.0.21，Compose BOM 2024.12.01，Media3 1.5.1，Gradle 8.9。
- Release 开启 R8 混淆与资源收缩。

## 构建

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

APK 输出：`app/build/outputs/apk/debug/app-debug.apk`

## 感谢上游

感谢上游项目 [Coda](https://github.com/Wow-CaiCai/Coda) 与 [Coda-Plus](https://github.com/Kleindonzz/Coda-Plus)（macOS / iOS SwiftUI 客户端）提供的设计与功能参考，本安卓版在此基础上移植开发。

## 许可证

Coda-Plus 上游为 AGPL-3.0；本仓库发布前请同步附带 `LICENSE` 并确认衍生作品义务。
