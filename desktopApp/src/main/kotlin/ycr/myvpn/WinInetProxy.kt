package ycr.myvpn

import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import ycr.myvpn.core.Logs

/**
 * WinINet per-connection proxy, mirroring clash-verge-rev/sysproxy-rs (windows.rs):
 *  - INTERNET_PER_CONN_OPTION_LISTW + InternetSetOptionW for LAN and RAS connections
 *  - INTERNET_OPTION_PROXY_SETTINGS_CHANGED + INTERNET_OPTION_REFRESH afterwards
 */
internal object WinInetProxy {

    private const val INTERNET_OPTION_PER_CONNECTION_OPTION = 75
    private const val INTERNET_OPTION_PROXY_SETTINGS_CHANGED = 95
    private const val INTERNET_OPTION_REFRESH = 37
    private const val INTERNET_PER_CONN_FLAGS = 1
    private const val INTERNET_PER_CONN_PROXY_SERVER = 2
    private const val INTERNET_PER_CONN_PROXY_BYPASS = 3
    private const val PROXY_TYPE_DIRECT = 1
    private const val PROXY_TYPE_PROXY = 2
    private const val ERROR_BUFFER_TOO_SMALL = 603

    private interface WinInet : StdCallLibrary {
        fun InternetSetOptionW(
            hInternet: Pointer?,
            dwOption: Int,
            lpBuffer: Pointer?,
            dwBufferLength: Int,
        ): Boolean
    }

    private interface Rasapi32 : StdCallLibrary {
        fun RasEnumEntriesW(
            reserved: Pointer?,
            phonebook: Pointer?,
            entries: Pointer?,
            size: IntByReference,
            count: IntByReference,
        ): Int
    }

    @Structure.FieldOrder("dwSize", "pszConnection", "dwOptionCount", "dwOptionError", "pOptions")
    private class PerConnOptionList : Structure() {
        @JvmField var dwSize: Int = 0
        @JvmField var pszConnection: Pointer? = null
        @JvmField var dwOptionCount: Int = 0
        @JvmField var dwOptionError: Int = 0
        @JvmField var pOptions: Pointer? = null

        init {
            dwSize = size()
        }
    }

    private val isWindows: Boolean
        get() = System.getProperty("os.name").orEmpty().contains("Windows", ignoreCase = true)

    private val wininet: WinInet? by lazy {
        if (!isWindows) null
        else runCatching { Native.load("wininet", WinInet::class.java) }.getOrNull()
    }

    private val rasapi: Rasapi32? by lazy {
        if (!isWindows) null
        else runCatching { Native.load("rasapi32", Rasapi32::class.java) }.getOrNull()
    }

    fun setGlobalProxy(server: String, bypass: String): Boolean = runCatching {
        apply(server, bypass)
    }.onFailure { Logs.w("sys", "WinINet set proxy failed: ${it.message}") }.getOrDefault(false)

    fun clearProxy(): Boolean = runCatching {
        apply(null, null)
    }.onFailure { Logs.w("sys", "WinINet clear proxy failed: ${it.message}") }.getOrDefault(false)

    private fun apply(server: String?, bypass: String?): Boolean {
        val lib = wininet ?: return false
        val pointerSize = Native.POINTER_SIZE
        val optionSize = if (pointerSize == 8) 16 else 8
        val unionOffset = if (pointerSize == 8) 8 else 4
        val optionCount = if (server == null) 1 else 3
        val options = Memory((optionSize * optionCount).toLong())
        val keepAlive = mutableListOf<Memory>()

        fun writeDword(index: Int, option: Int, value: Int) {
            val base = index * optionSize
            options.setInt(base.toLong(), option)
            if (pointerSize == 8) options.setLong((base + unionOffset).toLong(), value.toLong())
            else options.setInt((base + unionOffset).toLong(), value)
        }

        fun writeWide(index: Int, option: Int, text: String) {
            val chars = text.toCharArray()
            val memory = Memory((chars.size + 1) * 2L)
            chars.forEachIndexed { i, c -> memory.setShort((i * 2).toLong(), c.code.toShort()) }
            memory.setShort((chars.size * 2).toLong(), 0)
            keepAlive += memory
            val base = index * optionSize
            options.setInt(base.toLong(), option)
            if (pointerSize == 8) options.setLong((base + unionOffset).toLong(), Pointer.nativeValue(memory))
            else options.setInt((base + unionOffset).toLong(), Pointer.nativeValue(memory).toInt())
        }

        if (server == null) {
            writeDword(0, INTERNET_PER_CONN_FLAGS, PROXY_TYPE_DIRECT)
        } else {
            writeDword(0, INTERNET_PER_CONN_FLAGS, PROXY_TYPE_DIRECT or PROXY_TYPE_PROXY)
            writeWide(1, INTERNET_PER_CONN_PROXY_SERVER, server)
            writeWide(2, INTERNET_PER_CONN_PROXY_BYPASS, bypass ?: "<local>")
        }

        val list = PerConnOptionList().apply {
            dwOptionCount = optionCount
            pOptions = options
        }
        list.write()

        var applied = setOption(lib, list)

        // Clash Verge also applies the settings to dial-up / VPN (RAS) entries.
        runCatching {
            rasConnections().forEach { name ->
                val chars = name.toCharArray()
                val memory = Memory((chars.size + 1) * 2L)
                chars.forEachIndexed { i, c -> memory.setShort((i * 2).toLong(), c.code.toShort()) }
                memory.setShort((chars.size * 2).toLong(), 0)
                keepAlive += memory
                list.pszConnection = memory
                list.write()
                applied = setOption(lib, list) || applied
            }
        }.onFailure { Logs.d("sys", "RAS proxy apply skipped: ${it.message}") }

        notifyChange(lib)
        return applied
    }

    private fun setOption(lib: WinInet, list: PerConnOptionList): Boolean = runCatching {
        lib.InternetSetOptionW(
            null,
            INTERNET_OPTION_PER_CONNECTION_OPTION,
            list.pointer,
            list.size(),
        )
    }.getOrDefault(false)

    private fun notifyChange(lib: WinInet) {
        runCatching { lib.InternetSetOptionW(null, INTERNET_OPTION_PROXY_SETTINGS_CHANGED, null, 0) }
        runCatching { lib.InternetSetOptionW(null, INTERNET_OPTION_REFRESH, null, 0) }
    }

    private fun rasConnections(): List<String> {
        val ras = rasapi ?: return emptyList()
        val size = IntByReference(0)
        val count = IntByReference(0)
        val first = ras.RasEnumEntriesW(null, null, null, size, count)
        if (first != ERROR_BUFFER_TOO_SMALL || count.value <= 0) return emptyList()
        val buffer = Memory(size.value.toLong())
        buffer.clear()
        buffer.setInt(0, size.value / count.value)
        val second = ras.RasEnumEntriesW(null, null, buffer, size, count)
        if (second != 0 || count.value <= 0) return emptyList()
        val entrySize = (size.value / count.value).coerceAtLeast(8)
        return (0 until count.value).mapNotNull { index ->
            val base = (index * entrySize).toLong()
            val chars = StringBuilder()
            var offset = base + 4
            while (offset < base + entrySize - 1 && chars.length < 256) {
                val code = buffer.getShort(offset).toInt() and 0xffff
                if (code == 0) break
                chars.append(code.toChar())
                offset += 2
            }
            chars.toString().takeIf { it.isNotBlank() }
        }
    }
}
