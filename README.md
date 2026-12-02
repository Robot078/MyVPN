This is a Kotlin Multiplatform project targeting Android, Desktop (JVM).

* [/shared](./shared/src) is for code that will be shared across your Compose Multiplatform applications.
  It contains several subfolders:
  - [commonMain](./shared/src/commonMain/kotlin) is for code that’s common for all targets.
  - Other folders are for Kotlin code that will be compiled for only the platform indicated in the folder name.
    For example, if you want to use Apple’s CoreCrypto for the iOS part of your Kotlin app,
    the [iosMain](./shared/src/iosMain/kotlin) folder would be the right place for such calls.
    Similarly, if you want to edit the Desktop (JVM) specific part, the [jvmMain](./shared/src/jvmMain/kotlin)
    folder is the appropriate location.

### Running the apps

Use the run configurations provided by the run widget in your IDE's toolbar. You can also use these commands and options:

- Android app: `./gradlew :androidApp:assembleDebug`
- Desktop app:
  - Hot reload: `./gradlew :desktopApp:hotRun --auto`
  - Standard run: `./gradlew :desktopApp:run`

---

Learn more about [Kotlin Multiplatform](https://www.jetbrains.com.cn/en-us/help/kotlin-multiplatform-dev/get-started.html)…
---

## YCR VPN · 开发状态（2026-12-01）

KMP + Compose Multiplatform（Android / Windows Desktop），始终暗色终端风格。

### 已实现

- **共享层**：Clash YAML 解析（Kaml）、订阅拉取（Ktor）、Android 风格日志（console + 文件）、分组/节点模型。
- **设置存储**：Android 使用 Preferences DataStore；不再迁移/删除旧的 `state.json`（开发阶段旧文件直接忽略）；Desktop 使用 `state.json`（okio）。
- **UI**：启动、首页、分组节点、节点详情、订阅、导入订阅、更新周期、删除确认、日志、设置、关于、分应用代理；手机竖屏 / 横屏 / 桌面宽窄窗响应式布局。首页使用 Network Stats（会话流量/实时速率/延迟/流量柱状图）替代 Live Trace，活跃连接数可点击查看连接明细（目标/规则/上下行），控制台入口只保留在设置页（桌面 Sidebar 仍有 Logs）。
- **Android**：单 Activity + Compose Navigation；`VpnService` 把 tun fd 交给 mihomo 内核（官方源码 `cmfa` 构建，自带 TUN 栈与 DNS 劫持，不再需要 tun2socks）；全局 TUN、分应用允许/绕过名单、前台服务通知（含断开/打开动作）；已在 Pixel 9 真机验证建立隧道并访问外网。
- **Desktop**：mihomo sidecar 内核（Clash API 控制）；Windows 系统代理按 Clash Verge 的 sysproxy 方式实现（`INTERNET_PER_CONN_OPTION_LISTW` + WinINet 刷新通知；退出/崩溃后恢复原始代理）；macOS 仅启动内核、不托管系统代理；窗口图标、日志目录。
- **测速方式**：设置中可选 TCP 握手或 Clash API delay；未连接/失败时自动回退 TCP。
- **分应用代理**：展示系统真实应用图标，可切换显示系统应用；右上角「保存」保存并退出，已连接时自动重建隧道（使用独立 dup 的 TUN fd，避免 fdsan 崩溃）。
- **可读性**：提高全局小字号与次级文字对比度（Faint 3.1:1 → 6.3:1，Dim 7.1:1 → 9.3:1），并相应放大标题、行高、按钮/列表字号。
- **日志**：级别支持 DEBUG / INFO / WARN / ERROR / SILENT；SILENT 不产生任何新的 App 日志，并在下次连接时把 mihomo core 的 log-level 设为 silent。
- **关于**：移除了开源许可入口与检查更新；About 弹窗只显示版本/引擎/构建信息。
- **内嵌数据**：`geoip.metadb` 随包分发，避免首次启动依赖外网下载。

### 图标

- 唯一真源：`design/icon/app-icon.svg`（Google Material Symbol **Private Connectivity**，深色网格底 + 信号绿 + 青色 glitch 偏移 + 四角括号），改完运行 `python3 design/icon/gen-icons.py` 重新生成双端资源。
- Android 自适应图标：`ic_launcher_background.xml` / `ic_launcher_fg.xml`（由 SVG 生成），另用于深色启动屏。
- Desktop：窗口图标为同一份 `ycr_app_icon.xml`；打包图标为 `desktopApp/icons/app-icon.{png,icns,ico}`。

### 运行

- Desktop：`./gradlew :desktopApp:run`
- Android：`./gradlew :androidApp:assembleDebug`，APK 位于 `androidApp/build/outputs/apk/debug/`。

### 目录与日志

- Desktop 数据：`~/.ycrvpn`；日志：运行目录 `logs/ycrvpn.log`；内核工作目录：`~/.ycrvpn/core`。
- Android 数据：应用私有 `files/`；日志：`Android/data/ycr.myvpn/files/logs/ycrvpn.log`。
- 订阅原文与内核配置均只保存在本地，不写入源码或日志。

### 已知限制 / 后续

1. Windows 系统代理已按 Clash Verge 的 sysproxy-rs 方式实现（`INTERNET_PER_CONN_OPTION_LISTW`、LAN + RAS 枚举、`PROXY_SETTINGS_CHANGED` / `REFRESH`），但仍需 Windows 实机验证。
2. 桌面系统代理会在 `~/.ycrvpn/core/proxy-backup.properties` 保存原始状态，正常退出或下次启动时恢复；进程被强杀后由下次启动恢复。
3. 分应用「仅代理选中」在未选择任何应用时按全局 TUN 运行（Android VpnService 空允许列表语义），UI 已标注。
4. 若通过通知断开 VPN，App 界面状态需要重新观察服务状态（尚未接入 StateFlow）。
5. 桌面分发包的 .ico/.icns 图标与安装包尚未配置（窗口图标已使用 Private Connectivity 图标）。
6. **16 KB 对齐**：现有 mihomo/graphics-path 二进制均不完全满足 16 KB `PT_GNU_RELRO` 要求；没有现成对齐版本，需重新构建。详细审计与方案见 [docs/16kb-alignment.md](./docs/16kb-alignment.md)。Pixel 9 / Android 16 调试包会显示一次兼容性提示（不影响当前功能）。
7. 自动更新校验 15 分钟一次；自动连接开关已有状态但尚未接入启动流程。

### 第三方组件

见 [NOTICE.md](./NOTICE.md)：mihomo（GPL-3.0，桌面为官方发布二进制，Android 为官方源码 `cmfa` 构建）、GeoLite2 数据、Material Symbols（Apache-2.0）。
