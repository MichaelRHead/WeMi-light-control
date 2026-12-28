package org.suppressingfire.wemi.network

import android.content.Context
import android.net.wifi.WifiManager
import java.net.InetAddress
import java.net.ServerSocket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Shared local-LAN socket, timestamp, and `WifiManager.MulticastLock` helpers used across
 * SSDP discovery, GENA callback servers, UPnP port probing, and Household Sync servers.
 */
internal object LanSocketUtils {

    val SETUP_XML_PATHS: List<String> = listOf("/setup.xml", "/Lightsetup.xml")

    fun nowTime(): String = SimpleDateFormat("h:mm:ss a", Locale.US).format(Date())

    fun bindServerSocket(
        preferredPort: Int,
        targetAddr: InetAddress?,
        backlog: Int = 32
    ): ServerSocket = if (preferredPort > 0) {
        runCatching { ServerSocket(preferredPort, backlog, targetAddr) }
            .getOrElse { ServerSocket(0, backlog, targetAddr) }
    } else {
        ServerSocket(0, backlog, targetAddr)
    }

    inline fun <T> withMulticastLock(
        appContext: Context?,
        lockTag: String,
        block: () -> T
    ): T {
        val lock = runCatching {
            val wm = appContext?.applicationContext?.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            wm?.createMulticastLock(lockTag)?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }.getOrNull()
        return try {
            block()
        } finally {
            runCatching { if (lock?.isHeld == true) lock.release() }
        }
    }
}
