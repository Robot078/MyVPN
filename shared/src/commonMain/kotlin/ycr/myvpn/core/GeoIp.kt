package ycr.myvpn.core

import myvpn.shared.generated.resources.Res
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.buffer

private const val GEOIP_RESOURCE = "files/geoip.metadb"

/**
 * Materialises the single bundled GeoIP database at [target].
 *
 * The resource lives in shared Compose resources so Android and desktop ship the
 * same file instead of keeping two identical copies in the repository.
 */
suspend fun ensureGeoIp(target: String) {
    val path = target.toPath()
    if (FileSystem.SYSTEM.exists(path)) return
    val dir = path.parent ?: error("invalid geoip target: $target")
    FileSystem.SYSTEM.createDirectories(dir)
    val temporary = dir / "${path.name}.part"
    val bytes = Res.readBytes(GEOIP_RESOURCE)
    FileSystem.SYSTEM.sink(temporary).buffer().use { it.write(bytes) }
    FileSystem.SYSTEM.atomicMove(temporary, path)
}
