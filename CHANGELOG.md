# Changelog

Coda-Plus for Android 的移植功能与修复记录。按日期新加一节，不修改旧日期的内容；条目写成单行。每次功能添加或 bug 修复后同步更新本文件。

## 0.1.0-dev - 2026-12-28

### 新增

- 新增 GitHub Actions 手动编译发布 workflow（`.github/workflows/build.yml`）：手动触发编译 debug APK，上传 Actions artifact 并发布 Release，产物可直接安装到三星 S23 Ultra。

### 改进

- Actions 编译不依赖 Gradle Wrapper jar，改用 setup-gradle 直接安装 Gradle 8.9，绕开仓库无法推送二进制 wrapper 的限制。
- Actions 编译前删除误提交的 `local.properties` 本地 SDK 路径，避免覆盖 runner 的 `ANDROID_HOME` 导致编译失败。

## 0.1.0-dev - 2026-12-27

### 新增

- 新建 Coda-Plus-Android 仓库，参考 Coda-Plus dev 分支移植安卓客户端，目标机型三星 S23 Ultra（arm64、One UI、1440×3088）。
- 安卓工程骨架：原生 Kotlin + Jetpack Compose（Material 3）+ Media3，单 Activity，applicationId `com.kleindonzz.codaplus`，minSdk 26 / targetSdk 35，AGP 8.7.3、Kotlin 2.0.21、Compose BOM 2024.12.01、Gradle 8.9、JDK 17。
- 底部导航首页、探索、资料库三页，对应 Swift 版 Home、Explore、Library。
- 播放内核：Media3 ExoPlayer + MediaSessionService，系统通知栏与锁屏显示封面、歌名、歌手，支持上一首、播放暂停、下一首、随机、循环三档与进度拖动。
- 首页歌单卡片与最近播放。
- 探索搜索：按标题、歌手、专辑搜索，搜索框获焦显示搜索历史（最多 20 条、大小写不敏感去重、最新在前、可清除全部或删除单条，与 iOS 版一致），含热搜词，搜索结果可点播或加入待播清单。
- 资料库：歌单、我喜欢的音乐、最近播放（持久化）、本地音乐（MediaStore 读取并申请权限）。
- 待播清单：历史、正在播放、即将播放三段连续列表，点按跳播，即将播放可移除。
- 全屏播放器与迷你播放栏，支持喜欢收藏。
- 演示数据源为 SoundHelix 示例曲库，插件源（网易云、Apple、QQ）接入时替换 `data/Catalog.kt` 数据源即可，UI 与播放层不用改。
- 单元测试覆盖搜索历史、待播清单三段与搜索逻辑（5 个测试）。

### 改进

- 按安卓原生高效代码重构：搜索预计算小写索引、切歌时才写最近播放、暂停时不轮询进度、LazyColumn 使用稳定 key。
- Release 开启 R8 混淆与资源收缩。
- 本地编译通过 `:app:assembleDebug`（APK 约 20MB）与 `:app:testDebugUnitTest`，Gradle Wrapper 已生成。
- 按三星 S23 Ultra 规格（1440×3088、500dpi）搭建模拟器冒烟测试：APK 安装成功，首页歌单卡片与底部导航正确渲染，无应用自身崩溃日志；模拟器为软件模拟（无 KVM），探索与播放点按未能在模拟器内走完，待真机验证播放与通知栏。

### 修复

- 修复 Media3 通知 API 用法错误：`DefaultMediaNotification` 改为 `DefaultMediaNotificationProvider.Builder`。
- 修复 AGP 默认 build-tools 34 与 SDK 不匹配的问题，改为 build-tools 35.0.0。
- 修复 Gradle 守护进程与测试进程 IPv6 通信失败的问题，启用 `preferIPv4Stack`。
- 修复本地环境拦截 Gradle 守护进程 TCP 导致依赖无法下载的问题，改用本地 Maven 镜像离线编译。
- 修复模拟器 Google APIs 镜像首启被 system watchdog 杀进程的问题，换 AOSP 镜像后启动成功完成冒烟测试。
