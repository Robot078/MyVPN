package ycr.myvpn.core

/**
 * 把 YAML 文本解析成通用的 Kotlin 结构（[Map]/[List]/标量），各平台用 snakeyaml 实现，
 * 与内核配置生成（MihomoConfig / DesktopBackend）保持同一套解析口径。
 */
expect fun loadYaml(text: String): Any?
