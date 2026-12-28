package org.suppressingfire.wemi.data

import java.util.Locale
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.suppressingfire.wemi.network.HardwareRulesCapability
import org.suppressingfire.wemi.network.HouseholdImportMode
import org.suppressingfire.wemi.network.HouseholdImportSummary
import org.suppressingfire.wemi.network.HouseholdSyncBundle
import org.suppressingfire.wemi.network.HouseholdSyncCodec
import org.suppressingfire.wemi.network.LanRuntimeUtils
import org.suppressingfire.wemi.network.SyncedDeviceProfile
import org.suppressingfire.wemi.network.SyncedHomeProfile

/**
 * Coordinates zero-cloud Household Configuration export and identity-safe Room v7 import
 * ([HouseholdImportMode.MERGE] or [HouseholdImportMode.REPLACE]).
 *
 * Preserves WeMi's 3-tier hardware identity hierarchy (`serialNumber` -> canonical `udn` ->
 * endpoint/name), canonical room normalization, soft-AP SSID filtering, and CGNAT exclusion.
 */
internal class HouseholdSyncCoordinator(
    private val dao: SwitchDao,
    private val seedAndModeMutex: Mutex,
    private val isDemoShowroomMode: () -> Boolean,
    private val detectLocalLanIp: () -> String,
    private val onExitDemoModeForImport: () -> Unit,
    private val onResetRuntimeState: () -> Unit,
    private val appendLog: (SoapLogEntry) -> Unit,
    private val nowFormatted: () -> String
) {
    suspend fun buildExportBundle(sourceDeviceLabel: String = "WeMi Device"): HouseholdSyncBundle {
        val homes = dao.getAllHomeNetworksSnapshot()
        val devices = dao.getAllDevicesSnapshot()
        return HouseholdSyncCodec.fromEntities(
            homes = homes,
            devices = devices,
            sourceDeviceLabel = sourceDeviceLabel
        )
    }

    suspend fun exportHouseholdJson(sourceDeviceLabel: String = "WeMi Device"): String =
        HouseholdSyncCodec.encodeToJson(buildExportBundle(sourceDeviceLabel))

    suspend fun importHouseholdBundle(
        bundle: HouseholdSyncBundle,
        mode: HouseholdImportMode = HouseholdImportMode.MERGE,
        onActiveKeyResolved: ((String) -> Unit)? = null
    ): HouseholdImportSummary = seedAndModeMutex.withLock {
        val sanitized = HouseholdSyncCodec.deduplicateAndSanitize(bundle)
        val wasDemoMode = isDemoShowroomMode()
        val effectiveMode = if (wasDemoMode) HouseholdImportMode.REPLACE else mode
        val summary = when (effectiveMode) {
            HouseholdImportMode.REPLACE -> applyReplaceLocked(sanitized)
            HouseholdImportMode.MERGE -> applyMergeLocked(sanitized)
        }
        if (wasDemoMode) {
            onExitDemoModeForImport()
        }
        onActiveKeyResolved?.invoke(summary.activeNetworkKey)
        appendLog(
            SoapLogEntry(
                timestamp = nowFormatted(),
                deviceName = sanitized.sourceDeviceLabel,
                endpoint = "local://household-sync",
                soapAction = "HouseholdSync#${effectiveMode.name}",
                statusText = "${summary.homesAdded + summary.homesUpdated} home(s) • +${summary.devicesAdded} added, ${summary.devicesUpdated} updated",
                xmlSnippet = "schema=v${sanitized.schemaVersion} mode=${effectiveMode.name} activeHome=${summary.activeNetworkKey}",
                isLiveLanSuccess = true
            )
        )
        summary
    }

    private suspend fun applyReplaceLocked(bundle: HouseholdSyncBundle): HouseholdImportSummary {
        onResetRuntimeState()
        val homeEntities = buildNormalizedHomeEntities(bundle)
        val homeKeyByImportedKey = homeEntities.associate { it.networkKey to it.networkKey }
        val defaultHomeKey = homeEntities.firstOrNull()?.networkKey ?: DEFAULT_MAIN_HOME_KEY
        val ssidByHomeKey = homeEntities.associate { it.networkKey to it.ssidLabel }

        val deviceEntities = bundle.devices.mapIndexed { idx, dev ->
            val targetKey = homeKeyByImportedKey[dev.networkKey] ?: defaultHomeKey
            toNewDeviceEntity(
                incoming = dev,
                targetHomeKey = targetKey,
                fallbackSsid = ssidByHomeKey[targetKey] ?: "Local LAN",
                defaultSortOrder = idx
            )
        }
        dao.replaceAllHomesAndDevices(homeEntities, deviceEntities)

        val activeKey = resolvePreferredActiveHomeKey(homeEntities)
        return HouseholdImportSummary(
            mode = HouseholdImportMode.REPLACE,
            homesAdded = homeEntities.size,
            homesUpdated = 0,
            devicesAdded = deviceEntities.size,
            devicesUpdated = 0,
            devicesPreserved = 0,
            activeNetworkKey = activeKey
        )
    }

    private suspend fun applyMergeLocked(bundle: HouseholdSyncBundle): HouseholdImportSummary {
        val existingHomes = dao.getAllHomeNetworksSnapshot().toMutableList()
        val existingDevices = dao.getAllDevicesSnapshot().toMutableList()
        val incomingHomes = buildNormalizedHomeEntities(bundle)

        val importedKeyToLocalKey = LinkedHashMap<String, String>()
        val homesToUpdate = mutableListOf<HomeNetworkEntity>()
        val homesToInsert = mutableListOf<HomeNetworkEntity>()

        // If the receiver only has a single untouched blank-subnet placeholder home with 0 switches,
        // upgrade it cleanly into the first imported real home instead of leaving an empty shell behind.
        val replaceablePlaceholderHome = existingHomes.singleOrNull()?.takeIf { sole ->
            sole.subnetPrefix.isBlank() && existingDevices.none { it.networkKey == sole.networkKey }
        }
        var consumedPlaceholder = false

        for (incoming in incomingHomes) {
            val matched = existingHomes.firstOrNull { it.networkKey == incoming.networkKey }
                ?: incoming.subnetPrefix.takeIf { it.isNotBlank() }?.let { prefix ->
                    existingHomes.firstOrNull { it.subnetPrefix == prefix }
                }
                ?: if (!consumedPlaceholder && replaceablePlaceholderHome != null && incoming.subnetPrefix.isNotBlank()) {
                    consumedPlaceholder = true
                    replaceablePlaceholderHome
                } else {
                    null
                }

            if (matched != null) {
                val mergedSsid = pickPreferredRouterSsid(
                    incoming = incoming.ssidLabel,
                    existing = matched.ssidLabel,
                    fallback = "Local LAN"
                )
                val updated = matched.copy(
                    homeName = incoming.homeName.ifBlank { matched.homeName },
                    ssidLabel = mergedSsid,
                    subnetPrefix = matched.subnetPrefix.ifBlank { incoming.subnetPrefix },
                    gatewayIp = matched.gatewayIp.ifBlank { incoming.gatewayIp },
                    autoReconnectOnArrival = incoming.autoReconnectOnArrival,
                    sortOrder = incoming.sortOrder
                )
                val pendingInsertIdx = homesToInsert.indexOfFirst { it.networkKey == updated.networkKey }
                if (pendingInsertIdx >= 0) {
                    homesToInsert[pendingInsertIdx] = updated
                } else {
                    homesToUpdate.add(updated)
                }
                val idx = existingHomes.indexOfFirst { it.networkKey == matched.networkKey }
                if (idx >= 0) existingHomes[idx] = updated
                importedKeyToLocalKey[incoming.networkKey] = updated.networkKey
            } else {
                homesToInsert.add(incoming)
                existingHomes.add(incoming)
                importedKeyToLocalKey[incoming.networkKey] = incoming.networkKey
            }
        }

        val fallbackHomeKey = importedKeyToLocalKey.values.firstOrNull()
            ?: existingHomes.firstOrNull()?.networkKey
            ?: DEFAULT_MAIN_HOME_KEY
        val ssidByHomeKey = existingHomes.associate { it.networkKey to it.ssidLabel }

        val matchedExistingIds = HashSet<Int>()
        val devicesToUpdate = mutableListOf<DeviceEntity>()
        val devicesToInsert = mutableListOf<DeviceEntity>()
        var syntheticNewId = -1

        // Match exact hardware identities (Tier-1 serial -> Tier-2 UDN -> Tier-3 endpoint) before
        // fuzzy friendly-name fallback so new switches never hijack existing blank-serial rows.
        val prioritizedDevices = bundle.devices.withIndex().sortedWith(
            compareBy<IndexedValue<SyncedDeviceProfile>> { indexed ->
                val targetKey = importedKeyToLocalKey[indexed.value.networkKey] ?: fallbackHomeKey
                bestMatchPriority(existingDevices, indexed.value, targetKey)
            }.thenBy { it.index }
        )

        for ((idx, incoming) in prioritizedDevices) {
            val targetHomeKey = importedKeyToLocalKey[incoming.networkKey] ?: fallbackHomeKey
            val matched = findMatchingExistingDeviceForImport(
                existingDevices = existingDevices,
                incoming = incoming,
                targetHomeKey = targetHomeKey,
                alreadyMatchedIds = matchedExistingIds
            )
            if (matched != null) {
                matchedExistingIds.add(matched.id)
                val mergedSerial = if (!LanRuntimeUtils.isPlaceholderSerial(matched.serialNumber)) {
                    matched.serialNumber
                } else if (!LanRuntimeUtils.isPlaceholderSerial(incoming.serialNumber)) {
                    incoming.serialNumber
                } else {
                    ""
                }
                val mergedUdn = LanRuntimeUtils.canonicalHardwareUdn(matched.udn)
                    .ifEmpty { LanRuntimeUtils.canonicalHardwareUdn(incoming.udn) }
                val mergedSsid = pickPreferredRouterSsid(
                    incoming = incoming.wifiSsid,
                    existing = matched.wifiSsid,
                    fallback = ssidByHomeKey[targetHomeKey] ?: "Local LAN"
                )
                val matchedIpValid = HouseholdSyncCodec.sanitizeHostOrBlank(
                    matched.ipAddress,
                    allowLoopback = LanRuntimeUtils.isRunningInRobolectric()
                ).isNotEmpty()
                val movedToDifferentHome = matched.networkKey != targetHomeKey
                val useIncomingEndpoint = (movedToDifferentHome && incoming.ipAddress.isNotBlank()) ||
                    (!matchedIpValid && incoming.ipAddress.isNotBlank())
                val mergedIp = if (useIncomingEndpoint) incoming.ipAddress else matched.ipAddress.ifBlank { incoming.ipAddress }
                val mergedPort = if (useIncomingEndpoint || matched.ipAddress.isBlank()) incoming.port else matched.port
                val updated = matched.copy(
                    name = incoming.name,
                    roomName = normalizeRoomName(incoming.roomName),
                    networkKey = targetHomeKey,
                    wifiSsid = mergedSsid,
                    deviceType = incoming.deviceType,
                    ipAddress = mergedIp,
                    port = mergedPort,
                    serialNumber = mergedSerial,
                    udn = mergedUdn,
                    macAddress = matched.macAddress.ifBlank { incoming.macAddress },
                    hardwareModel = matched.hardwareModel.ifBlank { incoming.hardwareModel },
                    sortOrder = incoming.sortOrder
                )
                devicesToUpdate.add(updated)
                val pos = existingDevices.indexOfFirst { it.id == matched.id }
                if (pos >= 0) existingDevices[pos] = updated
            } else {
                val created = toNewDeviceEntity(
                    incoming = incoming,
                    targetHomeKey = targetHomeKey,
                    fallbackSsid = ssidByHomeKey[targetHomeKey] ?: "Local LAN",
                    defaultSortOrder = idx
                )
                devicesToInsert.add(created)
                val placeholderId = syntheticNewId--
                existingDevices.add(created.copy(id = placeholderId))
                matchedExistingIds.add(placeholderId)
            }
        }

        dao.applyMergedHouseholdImport(
            homesToUpdate = homesToUpdate,
            homesToInsert = homesToInsert,
            devicesToUpdate = devicesToUpdate,
            devicesToInsert = devicesToInsert
        )

        val preservedCount = (existingDevices.size - devicesToInsert.size - devicesToUpdate.size).coerceAtLeast(0)
        val activeKey = resolvePreferredActiveHomeKey(
            homes = existingHomes,
            importedHomeKeys = importedKeyToLocalKey.values.toSet(),
            preferredImportedKey = importedKeyToLocalKey.values.firstOrNull()
        )
        return HouseholdImportSummary(
            mode = HouseholdImportMode.MERGE,
            homesAdded = homesToInsert.size,
            homesUpdated = homesToUpdate.size,
            devicesAdded = devicesToInsert.size,
            devicesUpdated = devicesToUpdate.size,
            devicesPreserved = preservedCount,
            activeNetworkKey = activeKey
        )
    }

    private fun pickPreferredRouterSsid(incoming: String, existing: String, fallback: String): String {
        val cleanIncoming = HouseholdSyncCodec.sanitizeSsidLabel(incoming, fallback = "")
        val cleanExisting = HouseholdSyncCodec.sanitizeSsidLabel(existing, fallback = "")
        val cleanFallback = HouseholdSyncCodec.sanitizeSsidLabel(fallback, fallback = "Local LAN")
        return when {
            cleanIncoming.isNotEmpty() && !HouseholdSyncCodec.isGenericLanSsid(cleanIncoming) -> cleanIncoming
            cleanExisting.isNotEmpty() && !HouseholdSyncCodec.isGenericLanSsid(cleanExisting) -> cleanExisting
            cleanIncoming.isNotEmpty() -> cleanIncoming
            cleanExisting.isNotEmpty() -> cleanExisting
            else -> cleanFallback
        }
    }

    private fun bestMatchPriority(
        existingDevices: List<DeviceEntity>,
        incoming: SyncedDeviceProfile,
        targetHomeKey: String
    ): Int {
        val incomingRealSerial = incoming.serialNumber.takeUnless { LanRuntimeUtils.isPlaceholderSerial(it) }.orEmpty()
        val incomingUdn = LanRuntimeUtils.canonicalHardwareUdn(incoming.udn)
        if (incomingRealSerial.isNotEmpty() && existingDevices.any {
                !LanRuntimeUtils.isPlaceholderSerial(it.serialNumber) &&
                    it.serialNumber.equals(incomingRealSerial, ignoreCase = true)
            }
        ) return 0
        val homeCandidates = existingDevices.filter { it.networkKey == targetHomeKey }
        if (incomingUdn.isNotEmpty() && homeCandidates.any {
                !hasRealIdentityConflict(it, incomingRealSerial, incomingUdn) &&
                    LanRuntimeUtils.canonicalHardwareUdn(it.udn).equals(incomingUdn, ignoreCase = true)
            }
        ) return 1
        if (incoming.ipAddress.isNotBlank()) {
            if (homeCandidates.any {
                    !hasRealIdentityConflict(it, incomingRealSerial, incomingUdn) &&
                        it.ipAddress == incoming.ipAddress && it.port == incoming.port
                }
            ) return 2
            if (incoming.ipAddress != "127.0.0.1" && homeCandidates.any {
                    !hasRealIdentityConflict(it, incomingRealSerial, incomingUdn) &&
                        it.ipAddress == incoming.ipAddress
                }
            ) return 3
        }
        return 4
    }

    private fun buildNormalizedHomeEntities(bundle: HouseholdSyncBundle): List<HomeNetworkEntity> {
        if (bundle.homes.isNotEmpty()) {
            return bundle.homes.map { home: SyncedHomeProfile ->
                HomeNetworkEntity(
                    networkKey = home.networkKey,
                    homeName = home.homeName,
                    ssidLabel = home.ssidLabel.ifBlank { "Local LAN" },
                    subnetPrefix = home.subnetPrefix,
                    gatewayIp = home.gatewayIp,
                    lastConnectedTime = "Synced",
                    autoReconnectOnArrival = home.autoReconnectOnArrival,
                    sortOrder = home.sortOrder
                )
            }
        }
        val inferredKey = bundle.devices.firstOrNull()?.networkKey ?: DEFAULT_MAIN_HOME_KEY
        val inferredIp = bundle.devices.firstOrNull { it.ipAddress.isNotBlank() }?.ipAddress.orEmpty()
        val inferredPrefix = HouseholdSyncCodec.sanitizeSubnetPrefix(
            inferredIp,
            allowLoopback = LanRuntimeUtils.isRunningInRobolectric()
        )
        return listOf(
            HomeNetworkEntity(
                networkKey = inferredKey,
                homeName = "My Home",
                ssidLabel = bundle.devices.firstOrNull { it.wifiSsid.isNotBlank() }?.wifiSsid ?: "Local LAN",
                subnetPrefix = inferredPrefix,
                gatewayIp = if (inferredPrefix.isNotEmpty()) "$inferredPrefix.1" else "",
                lastConnectedTime = "Synced",
                autoReconnectOnArrival = true,
                sortOrder = 0
            )
        )
    }

    private fun toNewDeviceEntity(
        incoming: SyncedDeviceProfile,
        targetHomeKey: String,
        fallbackSsid: String,
        defaultSortOrder: Int
    ): DeviceEntity = DeviceEntity(
        id = 0,
        name = incoming.name,
        roomName = normalizeRoomName(incoming.roomName),
        networkKey = targetHomeKey,
        wifiSsid = incoming.wifiSsid.ifBlank { fallbackSsid },
        deviceType = incoming.deviceType,
        ipAddress = incoming.ipAddress,
        port = incoming.port,
        isOn = false,
        isReachable = false,
        brightness = 100,
        latencyMs = 0,
        lastCheckedTime = "Synced • Scanning...",
        lastMotionTime = "",
        serialNumber = incoming.serialNumber.takeUnless { LanRuntimeUtils.isPlaceholderSerial(it) }.orEmpty(),
        firmwareVersion = "",
        hardwareModel = incoming.hardwareModel,
        macAddress = incoming.macAddress,
        udn = incoming.udn,
        signalStrengthPercent = 0,
        nightModeEnabled = false,
        sortOrder = incoming.sortOrder.takeIf { it >= 0 } ?: defaultSortOrder,
        autoOffMinutes = 0,
        hardwareRulesCapability = HardwareRulesCapability.UNKNOWN.name,
        hardwareRulesLongPressCapable = false,
        hardwareRulesVerifiedFirmware = ""
    )

    private fun findMatchingExistingDeviceForImport(
        existingDevices: List<DeviceEntity>,
        incoming: SyncedDeviceProfile,
        targetHomeKey: String,
        alreadyMatchedIds: Set<Int>
    ): DeviceEntity? {
        val candidates = existingDevices.filter { it.id !in alreadyMatchedIds }
        val incomingRealSerial = incoming.serialNumber.takeUnless { LanRuntimeUtils.isPlaceholderSerial(it) }.orEmpty()
        val incomingUdn = LanRuntimeUtils.canonicalHardwareUdn(incoming.udn)

        // Tier 1: Real hardware serial match across all homes
        if (incomingRealSerial.isNotEmpty()) {
            candidates.firstOrNull { existing ->
                !LanRuntimeUtils.isPlaceholderSerial(existing.serialNumber) &&
                    existing.serialNumber.equals(incomingRealSerial, ignoreCase = true)
            }?.let { return it }
        }

        val homeCandidates = candidates.filter { it.networkKey == targetHomeKey }

        // Tier 2: Canonical UPnP UDN match within target home (never cross conflicting real serials)
        if (incomingUdn.isNotEmpty()) {
            homeCandidates.firstOrNull { existing ->
                !hasRealIdentityConflict(existing, incomingRealSerial, incomingUdn) &&
                    LanRuntimeUtils.canonicalHardwareUdn(existing.udn).equals(incomingUdn, ignoreCase = true)
            }?.let { return it }
        }

        // Tier 3a: Exact (ipAddress, port) match when identities do not conflict
        if (incoming.ipAddress.isNotBlank()) {
            homeCandidates.firstOrNull { existing ->
                !hasRealIdentityConflict(existing, incomingRealSerial, incomingUdn) &&
                    existing.ipAddress == incoming.ipAddress &&
                    existing.port == incoming.port
            }?.let { return it }

            // Tier 3b: Non-loopback IP match (port hop) when identities do not conflict
            if (incoming.ipAddress != "127.0.0.1") {
                homeCandidates.firstOrNull { existing ->
                    !hasRealIdentityConflict(existing, incomingRealSerial, incomingUdn) &&
                        existing.ipAddress == incoming.ipAddress
                }?.let { return it }
            }
        }

        // Tier 3c: Case-insensitive friendly name within target home when identities do not conflict
        return homeCandidates.firstOrNull { existing ->
            !hasRealIdentityConflict(existing, incomingRealSerial, incomingUdn) &&
                existing.name.lowercase(Locale.US) == incoming.name.lowercase(Locale.US)
        }
    }

    private fun hasRealIdentityConflict(
        existing: DeviceEntity,
        incomingRealSerial: String,
        incomingUdn: String
    ): Boolean {
        val existingRealSerial = existing.serialNumber.takeUnless { LanRuntimeUtils.isPlaceholderSerial(it) }.orEmpty()
        if (existingRealSerial.isNotEmpty() && incomingRealSerial.isNotEmpty() &&
            !existingRealSerial.equals(incomingRealSerial, ignoreCase = true)
        ) {
            return true
        }
        val existingUdn = LanRuntimeUtils.canonicalHardwareUdn(existing.udn)
        if (existingUdn.isNotEmpty() && incomingUdn.isNotEmpty() &&
            !existingUdn.equals(incomingUdn, ignoreCase = true)
        ) {
            return true
        }
        return false
    }

    private suspend fun resolvePreferredActiveHomeKey(
        homes: List<HomeNetworkEntity>,
        importedHomeKeys: Set<String> = homes.map { it.networkKey }.toSet(),
        preferredImportedKey: String? = null
    ): String {
        val localIp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            detectLocalLanIp().trim()
        }
        val localPrefix = if (LanRuntimeUtils.isPrivateRfc1918Ipv4(localIp)) {
            localIp.substringBeforeLast('.', "")
        } else {
            ""
        }
        if (localPrefix.isNotEmpty()) {
            homes.firstOrNull { it.networkKey in importedHomeKeys && it.subnetPrefix == localPrefix }
                ?.let { return it.networkKey }
        }
        if (!preferredImportedKey.isNullOrBlank() && homes.any { it.networkKey == preferredImportedKey }) {
            return preferredImportedKey
        }
        if (localPrefix.isNotEmpty()) {
            homes.firstOrNull { it.subnetPrefix == localPrefix }?.let { return it.networkKey }
        }
        return homes.firstOrNull()?.networkKey ?: DEFAULT_MAIN_HOME_KEY
    }
}
