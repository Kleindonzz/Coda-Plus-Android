# Changelog

Coda-Plus for Android 的移植功能与修复记录。按日期新加一节，不修改旧日期的内容；条目写成单行。每次功能添加或 bug 修复后同步更新本文件。

## 0.1.0-dev - 2026-12-28

### 新增

- 新增 GitHub Actions 手动编译发布 workflow（`.github/workflows/build.yml`）：手动触发编译 debug APK，上传 Actions artifact 并发布 Release，产物可直接安装到三星 S23 Ultra。

### 改进

- Actions 编译不依赖 Gradle Wrapper jar，改用 setup-gradle 直接安装 Gradle 8.9，绕开仓库无法推送二进制 wrapper 的限制。
- Actions 编译前删除误提交的 `local.properties` 本地 SDK 路径，避免覆盖 runner 的 `ANDROID_HOME` 导致编译失败。

### 底座切换（2026-12-28）

- 切换底座：以 FeoEarth/CodaAndroid 0.1.8-beta.4（build 21，AGPL-3.0-or-later）为底座改造，保留 LICENSE/NOTICE/ThirdPartyNotices 与全部署名，README 写明来源、感谢上游与源码提供要求；旧 SoundHelix 演示骨架弃用。
- 应用名改为 Coda-Plus，包名改为 `com.kleindonzz.codaplus`（versionCode 22），与上游发行版并存、数据独立；APK 发布命名 `Coda-Plus-for-Android.apk`。
- 播放页与迷你栏（长按）菜单新增「前往来源歌单」（复制链接上方带分隔）与「从当前歌单删除」（下载下方，仅自建可编辑歌单显示，推荐/收藏歌单不显示）；来源解析含旧队列推断与最近播放兜底（与 iOS 一致）。
- 新增搜索历史：最多 20 条、大小写不敏感去重、最新在前、可单删/清空，探索页空搜索时以 chips 展示（与 iOS 一致）。
- 新增内置插件源种子：首次使用种入锅小洋插件源，删除后不复活（与 iOS 一致），需手动刷新订阅拉取列表。
- 修复音质切换改变期望音质的问题：播放页切换音质只影响当前歌曲，期望音质仅在设置中修改（与 iOS 一致）。
- 探索页与搜索结果页滑动时立即关闭键盘；待播队列行支持长按打开操作菜单。
- 新增 PARITY.md 功能对齐清单，记录底座已有功能与 Coda-Plus 定制缺口。
- S23 Ultra 规格模拟器（1440×3088/500dpi，TCG）冒烟：安装启动、免责声明/欢迎页、Home/Explore/Library 主导航、设置与插件页均正常渲染，内置插件源种子可见（锅小洋的coda插件源），logcat 无 FATAL；无插件/账号时在线播放未验，TCG 首启有 ANR 弹窗（点 Wait 后恢复）。
- 本地工具链升级 JDK 21 / SDK 36 / NDK 27.2 / Gradle 8.13，离线依赖镜像构建；`assembleDebug` 成功（APK 31MB），单元测试 2216 个全过（51 跳过）。
- 修复 Actions 编译失败：setup-android 默认安装已不存在的 `tools` 包导致 SDK 步骤退出，改为显式指定 packages（platform-tools/android-36/build-tools/NDK/CMake）。
- 包名改为 `com.kleindonzz.codaplus.android`（versionCode 23）：真机安装 build 5 失败（与旧骨架同包名、CI debug 签名不同导致签名冲突），换全新包名后与上游原版 `app.coda.android` 及旧骨架均可并存、不覆盖原版。

- 新增相似推荐续播：队列最后一首播放时自动追加与当前歌曲相似的推荐（最多 20 首、去重），设置 → 播放可开关（默认开）；电台/场景推荐流、循环播放、离线队列和无网络时不触发，与 iOS 一致，待真机验证。
- 滑动关闭键盘推广到其余搜索面：云盘、下载、收藏到歌单、收藏的专辑/歌手、本地音乐、歌词手动匹配、日志搜索、歌单迁移各列表滑动时立即关闭键盘，待真机验证。
- 队列改为历史/正在播放/即将播放三段单列表：跨歌单播放历史带来源歌单（最多存 500、显示 100），打开直接定位正在播放且切歌不自动滚动；点历史切回其来源歌单播放，上一首可跨歌单回溯历史；队列锁定持久化，重进播放页仍停队列、点队列图标回封面，待真机验证。
- versionCode 升至 24；本地全量单测 2244 个全过（51 跳过），assembleDebug 成功；本轮模拟器冒烟因 TCG 软件模拟开机超时（两套 AVD 均未完成 boot）未验到界面，待真机验证。
- 冒烟复测（同日）：补 TCG 环境变量后 s23aosp 两次开机成功（约 283 秒），build7 同代码 APK 安装成功（versionCode 24，双包并存），首轮 Home 界面层级正常渲染（Home/Explore/Library/迷你栏，logcat 无 FATAL）；但 TCG 性能不足致应用与系统反复 ANR，队列页/长按菜单/设置开关未能点通验证，截图为黑屏（swiftshader），待真机验证；替代证据：队列历史/来源歌单/相似续播/队列拖拽 Compose 定向单测 32 个全过。

- 新增底栏样式三选一（设置 → 通用 → 底栏样式，持久化、实时生效，默认原始版本）：原始版本保持现有胶囊迷你栏+页签栏；滚动收缩在内容下滑时收成小圆圈（当前页图标，点按展开）+迷你播放器，上滑/切页展开；Safari 风格为左圆形推荐按钮、右圆形音乐库按钮、中间播放胶囊（封面+歌名+歌手+播放/暂停，点按进播放页、上划进探索、左右滑切歌）。概念参考 CodaTweak 三种底栏风格，独立实现未复制其代码，待真机验证。
- 新增自定义背景（设置 → 通用）：选图、开关、透明度与模糊滑杆（模糊需 Android 12+），图片存应用私有目录，页面背景半透明透出，待真机验证。
- 新增自动播放三档（关闭/首次进入/每次打开，默认关闭）：首次进入为冷启动第一次到前台时续播上次歌曲，每次打开为每次回前台续播，待真机验证。
- 新增底栏歌词开关：开启后迷你播放器/Safari 胶囊第二行显示当前歌词行（无歌词时显示歌手），待真机验证。
- 新增探索按钮搜索开关：开启后点探索页签直接聚焦搜索框，待真机验证。
- 小组件新增「当前歌词」内容档（标准/大尺寸，配置页可选）：显示当前歌词行，由底栏歌词计算发布、应用存活期间更新；小组件原有 Liquid Glass/极简/封面取色/黑胶唱片样式、透明度与内容档位保持不变，待真机验证。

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

- 修复「允许与其他应用同时播放」开关打不开：此前仅靠播放服务回写偏好，服务未连接时点按无反应；改为先本地更新开关与偏好，再通知播放服务，待真机验证。
