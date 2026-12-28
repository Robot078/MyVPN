# YCR VPN

基于 Kotlin Multiplatform + Compose Multiplatform 的 Clash / mihomo 客户端，覆盖 **Android** 与 **Desktop（Windows / macOS）**，采用暗色终端风格 UI。

订阅与节点配置只保存在本地，不写入源码或日志。

## 截图

| 首页 · 未连接 | 首页 · 已连接 |
| :-: | :-: |
| ![首页 · 未连接](docs/screenshots/home-disconnected.png) | ![首页 · 已连接](docs/screenshots/home-connected.png) |
| **节点** | **设置** |
| ![节点](docs/screenshots/nodes.png) | ![设置](docs/screenshots/settings.png) |

## 功能

- **订阅管理**：拉取 Clash YAML 订阅（Ktor），解析分组与节点（Kaml）；可为订阅设置更新周期；展示流量信息与最近更新状态。
- **首页**：连接 / 断开、实时流量（下载 / 上传速率、累计、最近 60 秒曲线）、当前节点、分流模式（规则 / 全局）、延迟；可查看活跃连接明细（目标 / 规则 / 上下行）。
- **节点**：分组 Tab、搜索、两列网格布局；手动选择成员；测速支持 TCP 握手与 Clash API delay 两种方式，失败时自动回退。
- **DNS 覆写**：默认关闭，完全跟随订阅自带的 DNS；开启后以自定义配置整体覆盖订阅的 `dns` 段（fake-ip、nameserver / fallback、nameserver-policy、hosts 等），每项都有中文说明。
- **分应用代理（Android）**：展示系统应用图标，支持允许 / 绕过名单；已连接时保存会自动重建隧道。
- **协议**：由 mihomo 内核提供，支持 Shadowsocks、SSR、VMess、VLESS、Trojan、AnyTLS、Hysteria、Hysteria2、TUIC、Snell、WireGuard 等。
- **Android**：单 Activity + Compose Navigation；`VpnService` 把 TUN fd 交给 mihomo 内核（官方源码以 `cmfa` build tags 构建，自带 TUN 栈与 DNS 劫持，无需 tun2socks）；全局 TUN；前台服务通知（含断开 / 打开动作）。
- **Desktop**：mihomo sidecar 内核（通过 Clash API 控制）；Windows 系统代理按 Clash Verge 的 sysproxy 方式实现，macOS 通过 `networksetup` 设置系统代理；退出 / 崩溃后恢复原始代理；窗口与打包图标。
- **内嵌数据**：`geoip.metadb` 随包分发，避免首次启动依赖外网下载。

布局均为响应式：手机竖屏 / 横屏 / 桌面宽窄窗。

## 项目结构

```text
androidApp/   Android 应用（VpnService、mihomo 内核集成）
desktopApp/   Desktop 应用（窗口、mihomo sidecar、系统代理）
shared/       KMP 共享层
  commonMain/ 核心模型、Clash 配置解析、订阅拉取、DNS 覆写、Compose UI
  androidMain/ Android 端平台实现
  jvmMain/     Desktop 端平台实现
design/       图标源文件（SVG + 生成脚本）与 UI 稿
docs/         文档与截图
```

## 运行

需要 JDK 17+ 与 Android SDK（仅 Android 目标需要）。首次运行会由 Gradle Wrapper 自动下载 Gradle。

- Android：

  ```bash
  ./gradlew :androidApp:assembleDebug
  ```

  APK 输出在 `androidApp/build/outputs/apk/debug/`。当前仅打包 `arm64-v8a`。

- Desktop：

  ```bash
  ./gradlew :desktopApp:run
  ```

  打包安装包：`./gradlew :desktopApp:packageDistributionForCurrentOS`。

### 图标

图标唯一真源为 `design/icon/app-icon.svg`（Google Material Symbol **Private Connectivity**）。修改后运行：

```bash
python3 design/icon/gen-icons.py
```

会重新生成 Android 自适应图标、共享层的 `ycr_app_icon.xml` 以及 Desktop 的 `app-icon.{png,icns,ico}`。

## 数据与日志位置

- **Android**：数据位于应用私有目录 `files/`；日志位于 `Android/data/ycr.myvpn/files/logs/ycrvpn.log`。
- **Desktop**：数据位于 `~/.ycrvpn`；内核工作目录 `~/.ycrvpn/core`；日志位于运行目录 `logs/ycrvpn.log`。

## 已知限制

1. Windows 系统代理已按 Clash Verge 的 sysproxy 方式实现（`INTERNET_PER_CONN_OPTION_LISTW` + WinINet 刷新通知），仍需 Windows 实机进一步验证。
2. 桌面系统代理会在 `~/.ycrvpn/core/proxy-backup.properties` 保存原始状态，正常退出或下次启动时恢复；进程被强杀后由下次启动恢复。
3. 分应用「仅代理选中」在未选择任何应用时按全局 TUN 运行（Android `VpnService` 空允许列表语义），UI 中已标注。
4. 「启动时自动连接」开关已有持久化状态，但尚未接入启动流程。
5. **16 KB 对齐**：现有 mihomo / graphics-path 二进制均不完全满足 16 KB `PT_GNU_RELRO` 要求，Pixel 9 / Android 16 调试包会显示一次兼容性提示（不影响当前功能）。审计与方案见 [docs/16kb-alignment.md](docs/16kb-alignment.md)。

## 第三方组件与许可

详见 [NOTICE.md](NOTICE.md)：

- [mihomo](https://github.com/MetaCubeX/mihomo)（GPL-3.0）：Desktop 使用官方发布二进制，Android 为官方源码 `cmfa` 构建。
- GeoIP 数据：由 MaxMind GeoLite2 数据生成，受 MaxMind GeoLite2 EULA 约束。
- Google Material Symbols（Apache-2.0）与 JNA（Apache-2.0 / LGPL-2.1）。
