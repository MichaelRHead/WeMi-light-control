package org.suppressingfire.wemi.network

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import java.util.Locale
import org.suppressingfire.wemi.data.DeviceEntity
import org.suppressingfire.wemi.data.HomeNetworkEntity
import org.suppressingfire.wemi.widget.WidgetTargetConfig

/**
 * Privacy-by-default redactor and sensitive-clipboard helper for diagnostic telemetry exports.
 *
 * When `includeSensitiveIdentifiers` is `false` (default), masks home/neighbor Wi-Fi SSIDs with
 * consistent per-report aliases (`SSID#1`, `SSID#2`, ...), truncates MAC addresses, serial numbers,
 * and UDN serial suffixes to their last 4 characters, and hides DNS server IP addresses while
 * keeping structural diagnostics (signal strength, channel, hardware SKU, firmware, rule counts,
 * and error codes) intact for support troubleshooting.
 */
internal class TelemetryRedactionSession(
    val includeSensitiveIdentifiers: Boolean
) {
    private val ssidAliases = LinkedHashMap<String, String>()
    private val macReplacements = LinkedHashMap<String, String>()
    private val serialReplacements = LinkedHashMap<String, String>()
    private val udnReplacements = LinkedHashMap<String, String>()
    private var replacementsDirty: Boolean = false
    private var sortedUdnEntries: List<Pair<String, String>> = emptyList()
    private var sortedSerialEntries: List<Pair<String, String>> = emptyList()
    private var sortedMacEntries: List<Pair<String, String>> = emptyList()
    private var sortedSsidEntries: List<Pair<String, String>> = emptyList()

    companion object {
        private val GENERIC_SSID_LABELS = setOf(
            "",
            "local lan",
            "unknown",
            "none",
            "n/a"
        )
        private val MAC_COLON_REGEX = Regex("\\b(?:[0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}\\b")
        private val MAC_HEX12_REGEX = Regex("\\b[0-9A-Fa-f]{12}\\b")
        private val XML_SSID_REGEX = Regex("(<ssid>|&lt;ssid&gt;)([^<&\\r\\n]+)(</ssid>|&lt;/ssid&gt;)", RegexOption.IGNORE_CASE)
        private val CONNECT_HOME_SSID_REGEX = Regex("(ConnectHomeNetwork\\()([^,)]+)(,)")
        private val AP_LIST_ROW_REGEX = Regex("(^|[,;\\s])([^|,;\\r\\n]+)(\\|\\d{1,2}\\|-?\\d{1,3}\\|[A-Za-z0-9_-]+/[A-Za-z0-9_-]+)")
        private val UDN_TOKEN_REGEX = Regex("\\buuid:[A-Za-z0-9_.-]+-[A-Za-z0-9]{5,}\\b", RegexOption.IGNORE_CASE)
        private val KV_SN_REGEX = Regex("(\\bsn=)([A-Za-z0-9_.-]{5,})", RegexOption.IGNORE_CASE)
        private val KV_UDN_REGEX = Regex("(\\budn=)([^\\s,;\"']+)", RegexOption.IGNORE_CASE)
        private val GENA_PATH_KEY_REGEX = Regex("(/gena/)([A-Za-z0-9_.:-]{5,})", RegexOption.IGNORE_CASE)
        private val EXTRA_IS_SENSITIVE_KEY = "android.content.extra.IS_SENSITIVE"

        /**
         * Writes diagnostic text to the Android clipboard and marks it sensitive on Android 13+
         * (`ClipDescription.EXTRA_IS_SENSITIVE = true`) so the system clipboard preview masks
         * network and device identifiers.
         */
        fun copyToClipboard(
            context: Context,
            label: String,
            text: String,
            sensitive: Boolean = true
        ) {
            runCatching {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    ?: return@runCatching
                val clip = ClipData.newPlainText(label, text)
                if (sensitive) {
                    val extras = PersistableBundle().apply {
                        val key = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            ClipDescription.EXTRA_IS_SENSITIVE
                        } else {
                            EXTRA_IS_SENSITIVE_KEY
                        }
                        putBoolean(key, true)
                    }
                    clip.description.extras = extras
                }
                clipboard.setPrimaryClip(clip)
            }
        }
    }

    fun registerContext(
        setupSnapshot: SetupDebugSnapshot,
        selectedSsid: String,
        homes: List<HomeNetworkEntity>,
        devices: List<DeviceEntity>,
        widgets: List<WidgetTargetConfig>
    ) {
        if (includeSensitiveIdentifiers) return
        redactSsid(selectedSsid)
        redactSsid(setupSnapshot.targetSsid)
        setupSnapshot.scannedAps.forEach { redactSsid(it.ssid) }
        setupSnapshot.detectedDevice?.let { d ->
            redactMac(d.macAddress)
            redactSerial(d.serialNumber)
            redactUdn(d.udn)
        }
        homes.forEach { redactSsid(it.ssidLabel) }
        devices.forEach { d ->
            redactSsid(d.wifiSsid)
            redactMac(d.macAddress)
            redactSerial(d.serialNumber)
            redactUdn(d.udn)
        }
        widgets.forEach { w ->
            redactSerial(w.serialNumber)
            redactUdn(w.udn)
        }
    }

    fun redactSsid(raw: String): String {
        val clean = raw.trim()
        if (includeSensitiveIdentifiers || clean.lowercase(Locale.US) in GENERIC_SSID_LABELS) {
            return clean
        }
        val key = clean.lowercase(Locale.US)
        return ssidAliases.getOrPut(key) {
            replacementsDirty = true
            "SSID#${ssidAliases.size + 1}"
        }
    }

    fun redactMac(raw: String): String {
        val clean = raw.trim()
        if (includeSensitiveIdentifiers || clean.isEmpty() || clean.equals("none", ignoreCase = true)) {
            return clean
        }
        val hex = clean.replace(":", "").replace("-", "")
        val redacted = if (hex.length >= 4) "****${hex.takeLast(4).uppercase(Locale.US)}" else "****"
        if (macReplacements.put(clean, redacted) != redacted) replacementsDirty = true
        if (hex.length == 12 && macReplacements.put(hex, redacted) != redacted) replacementsDirty = true
        return redacted
    }

    fun redactSerial(raw: String): String {
        val clean = raw.trim()
        if (includeSensitiveIdentifiers || clean.isEmpty() || clean.equals("none", ignoreCase = true)) {
            return clean
        }
        val redacted = if (clean.length > 4) "***${clean.takeLast(4)}" else "****"
        if (serialReplacements.put(clean, redacted) != redacted) replacementsDirty = true
        return redacted
    }

    fun redactUdn(raw: String): String {
        val clean = raw.trim()
        if (includeSensitiveIdentifiers || clean.isEmpty() || clean.equals("none", ignoreCase = true)) {
            return clean
        }
        val lastDash = clean.lastIndexOf('-')
        val redacted = if (lastDash > 0 && lastDash < clean.length - 4) {
            val prefix = clean.substring(0, lastDash + 1)
            val suffix = clean.substring(lastDash + 1)
            "$prefix***${suffix.takeLast(4)}"
        } else if (clean.length > 4) {
            "***${clean.takeLast(4)}"
        } else {
            "****"
        }
        if (udnReplacements.put(clean, redacted) != redacted) replacementsDirty = true
        return redacted
    }

    fun redactDnsList(dnsServersIpv4: List<String>): String {
        if (dnsServersIpv4.isEmpty()) return ""
        return if (includeSensitiveIdentifiers) {
            " dns=${dnsServersIpv4.joinToString(",")}"
        } else {
            " dns=<redacted:${dnsServersIpv4.size}>"
        }
    }

    fun redactMetaInfo(rawMeta: String): String {
        val clean = rawMeta.trim()
        if (clean.isEmpty()) return "none"
        if (includeSensitiveIdentifiers) return clean
        val parts = clean.split('|')
        if (parts.size < 2) return scrubFreeText(clean)
        return parts.mapIndexed { idx, part ->
            when (idx) {
                0 -> redactMac(part)
                1 -> redactSerial(part)
                4 -> redactSsid(part)
                else -> part
            }
        }.joinToString("|")
    }

    private fun refreshSortedReplacementsIfDirty() {
        if (!replacementsDirty) return
        sortedUdnEntries = udnReplacements.entries
            .filter { it.key.length >= 6 }
            .sortedByDescending { it.key.length }
            .map { it.key to it.value }
        sortedSerialEntries = serialReplacements.entries
            .filter { it.key.length >= 5 }
            .sortedByDescending { it.key.length }
            .map { it.key to it.value }
        sortedMacEntries = macReplacements.entries
            .filter { it.key.length >= 8 }
            .sortedByDescending { it.key.length }
            .map { it.key to it.value }
        sortedSsidEntries = ssidAliases.entries
            .filter { it.key.length >= 3 }
            .sortedByDescending { it.key.length }
            .map { it.key to it.value }
        replacementsDirty = false
    }

    /**
     * Replaces any known SSIDs, UDNs, serial numbers, and MAC addresses inside free-form trace
     * lines or SOAP packet snippets when `includeSensitiveIdentifiers` is `false`.
     */
    fun scrubFreeText(text: String): String {
        if (includeSensitiveIdentifiers || text.isEmpty()) return text
        refreshSortedReplacementsIfDirty()
        var result = text
        // Replace longest tokens first so full UDNs match before bare serials
        for ((raw, masked) in sortedUdnEntries) {
            result = result.replace(raw, masked, ignoreCase = true)
        }
        for ((raw, masked) in sortedSerialEntries) {
            result = result.replace(raw, masked, ignoreCase = true)
        }
        for ((raw, masked) in sortedMacEntries) {
            result = result.replace(raw, masked, ignoreCase = true)
        }
        for ((rawKey, alias) in sortedSsidEntries) {
            result = result.replace(rawKey, alias, ignoreCase = true)
        }
        result = XML_SSID_REGEX.replace(result) { m ->
            val inner = m.groupValues[2].trim()
            if (inner.startsWith("SSID#")) m.value else "${m.groupValues[1]}${redactSsid(inner)}${m.groupValues[3]}"
        }
        result = CONNECT_HOME_SSID_REGEX.replace(result) { m ->
            val inner = m.groupValues[2].trim()
            if (inner.startsWith("SSID#")) m.value else "${m.groupValues[1]}${redactSsid(inner)}${m.groupValues[3]}"
        }
        result = AP_LIST_ROW_REGEX.replace(result) { m ->
            val ssid = m.groupValues[2].trim()
            if (ssid.startsWith("SSID#")) m.value else "${m.groupValues[1]}${redactSsid(ssid)}${m.groupValues[3]}"
        }
        result = UDN_TOKEN_REGEX.replace(result) { m ->
            if ("***" in m.value) m.value else redactUdn(m.value)
        }
        result = KV_UDN_REGEX.replace(result) { m ->
            val token = m.groupValues[2]
            if (token.equals("none", ignoreCase = true) || "***" in token || token == "****") m.value
            else "${m.groupValues[1]}${redactUdn(token)}"
        }
        result = KV_SN_REGEX.replace(result) { m ->
            val token = m.groupValues[2]
            if (token.equals("none", ignoreCase = true) || token.startsWith("***")) m.value
            else "${m.groupValues[1]}${redactSerial(token)}"
        }
        result = GENA_PATH_KEY_REGEX.replace(result) { m ->
            val token = m.groupValues[2]
            when {
                token.startsWith("dev_", ignoreCase = true) || "***" in token || token.startsWith("****") -> m.value
                token.startsWith("uuid:", ignoreCase = true) -> "${m.groupValues[1]}${redactUdn(token)}"
                else -> "${m.groupValues[1]}${redactSerial(token)}"
            }
        }
        result = MAC_COLON_REGEX.replace(result) { m ->
            val hex = m.value.replace(":", "").replace("-", "")
            "****${hex.takeLast(4).uppercase(Locale.US)}"
        }
        result = MAC_HEX12_REGEX.replace(result) { m ->
            "****${m.value.takeLast(4).uppercase(Locale.US)}"
        }
        return result
    }
}
