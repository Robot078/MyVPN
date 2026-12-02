package ycr.myvpn.core

import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor

private fun safeYaml(): Yaml {
    val options = LoaderOptions().apply {
        maxAliasesForCollections = 200
        codePointLimit = 32 * 1024 * 1024
    }
    return Yaml(SafeConstructor(options))
}

actual fun loadYaml(text: String): Any? = safeYaml().load<Any?>(text)
