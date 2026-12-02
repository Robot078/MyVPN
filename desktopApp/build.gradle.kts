import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

val isWindows = System.getProperty("os.name").lowercase().contains("windows")

dependencies {
    implementation(project(":shared"))

    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutinesSwing)

    implementation(libs.compose.uiToolingPreview)
    implementation(libs.snakeyaml)
    implementation(libs.jna)
}

compose.desktop {
    application {
        mainClass = "ycr.myvpn.MainKt"

        buildTypes.release.proguard {
            configurationFiles.from(project.file("proguard-rules.pro"))
        }

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "ycr.myvpn"
            packageVersion = "1.0.0"
            vendor = "鄢传睿"
            copyright = "Copyright © 2026 鄢传睿"
            macOS {
                iconFile.set(project.file("icons/app-icon.icns"))
            }
            windows {
                iconFile.set(project.file("icons/app-icon.ico"))
            }
            linux {
                iconFile.set(project.file("icons/app-icon.png"))
            }
        }
    }
}

/**
 * Compose 打包时会把当前架构的 Skiko 原生库解压到 app 目录，但重新打包后的
 * skiko-awt-runtime-*.jar 里仍会残留另一架构的库（例如 arm64 构建残留 x64）。
 * 运行时通过 -Dskiko.library.path 从 app 目录加载，jar 里那份不会被用到，可安全删除。
 */
fun Project.removeRedundantSkikoRuntimeJars() {
    tasks.matching { it.name in setOf("createDistributable", "createReleaseDistributable") }.configureEach {
        val outputFiles = outputs.files
        val isMacOs = !isWindows
        doLast {
            outputFiles.files
                .flatMap { output -> listOf(output) + (output.listFiles()?.toList() ?: emptyList()) }
                .distinct()
                .forEach { image ->
                    val appContents = listOf("Contents/app", "app", "lib/app")
                        .map { image.resolve(it) }
                        .firstOrNull { it.isDirectory } ?: return@forEach

                    val hasNativeLibrary = appContents.listFiles()?.any { file ->
                        (file.name.startsWith("libskiko-") || file.name.startsWith("skiko-")) &&
                            file.extension in setOf("dll", "dylib", "so")
                    } == true
                    if (!hasNativeLibrary) {
                        logger.lifecycle("未找到当前平台的 Skiko 原生库，跳过清理: $appContents")
                        return@forEach
                    }

                    var removed = false
                    appContents.listFiles { file ->
                        file.name.startsWith("skiko-awt-runtime-") && file.extension == "jar"
                    }?.forEach { jar ->
                        if (jar.delete()) {
                            removed = true
                            logger.lifecycle("已删除冗余 Skiko 运行时: ${jar.name}")
                        } else {
                            logger.warn("删除失败（文件可能被占用）: ${jar.absolutePath}")
                        }
                    }

                    // 删除 jar 会让 jpackage 生成的 adhoc 签名失效，需要重新签名。
                    // 注意：当前项目未配置正式签名；如果以后配置了 Developer ID，
                    // 需要改为在 jpackage 签名前删除 jar，或用相同的 identity 重签。
                    if (isMacOs && removed) {
                        try {
                            val process = ProcessBuilder("codesign", "--force", "--deep", "--sign", "-", image.absolutePath)
                                .redirectErrorStream(true)
                                .start()
                            val output = process.inputStream.bufferedReader().use { it.readText() }
                            if (process.waitFor() == 0) {
                                logger.lifecycle("已重新签名: ${image.name}")
                            } else {
                                logger.warn("重新签名失败: $output")
                            }
                        } catch (e: Exception) {
                            logger.warn("重新签名失败: ${e.message}")
                        }
                    }
                }
        }
    }
}

removeRedundantSkikoRuntimeJars()