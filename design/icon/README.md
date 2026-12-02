# 应用图标

`app-icon.svg` 是 Android 与 desktop 两端图标的**唯一真源**。

- 字形：Material Symbols `Private Connectivity`
- 风格：HUD 化 —— 网格、圆角双线外框、四角 L 括号、四向刻度与锚点、双层错位色散

SVG 内用 `<g id="bg">` / `<g id="fg">` 分成两层，与 Android 自适应图标的 background / foreground 一一对应。

## 重新生成

```bash
brew install resvg   # 一次性
python3 design/icon/gen-icons.py
```

依赖：`resvg`（SVG 栅格化）、`iconutil`（macOS 自带，打包 icns）、`python3` + `Pillow`。

## 产物

| 产物 | 来源 | 用途 |
|---|---|---|
| `androidApp/.../drawable/ic_launcher_background.xml` | `bg` | 自适应图标背景层 |
| `androidApp/.../drawable/ic_launcher_fg.xml` | `fg` | 自适应图标前景层 + 启动画面图标 |
| `shared/.../composeResources/drawable/ycr_app_icon.xml` | `bg` + `fg` | 桌面端窗口图标 |
| `desktopApp/icons/app-icon.png` / `.icns` / `.ico` | 整图 | desktop 打包图标（`iconFile`） |

除 `app-icon.svg` 外，上表中的文件都是生成产物，不要手改；改图标请改 SVG 后重跑脚本。
