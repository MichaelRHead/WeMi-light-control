package org.suppressingfire.wemi.network

import android.content.Context
import java.util.WeakHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.suppressingfire.wemi.data.SoapLogEntry

/**
 * Process-scoped, per-`Application` bounded ring buffer for live UPnP/SOAP/GENA and Home Screen
 * widget telemetry logs. Keeps headless `WeMiSwitchWidgetProvider` / `WidgetActionExecutor`
 * traffic visible in `More` -> `UPnP / SOAP Packet Log` and `wemi-telemetry-latest.txt` while
 * preserving strict per-`Application` isolation across Robolectric test runs.
 */
object SharedSoapLogStore {
    private const val MAX_ENTRIES = 50
    private val flowsByAppContext = WeakHashMap<Context, MutableStateFlow<List<SoapLogEntry>>>()

    fun flowFor(context: Context?): MutableStateFlow<List<SoapLogEntry>> {
        val appCtx = context?.applicationContext ?: return MutableStateFlow(emptyList())
        return synchronized(flowsByAppContext) {
            flowsByAppContext.getOrPut(appCtx) { MutableStateFlow(emptyList()) }
        }
    }

    fun append(context: Context?, entry: SoapLogEntry) {
        val appCtx = context?.applicationContext ?: return
        flowFor(appCtx).update { (listOf(entry) + it).take(MAX_ENTRIES) }
    }

    fun clear(context: Context?) {
        val appCtx = context?.applicationContext ?: return
        synchronized(flowsByAppContext) {
            flowsByAppContext[appCtx]?.value = emptyList()
        }
    }
}
