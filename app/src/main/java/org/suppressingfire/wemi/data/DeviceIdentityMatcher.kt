package org.suppressingfire.wemi.data

import org.suppressingfire.wemi.network.LanRuntimeUtils

/**
 * Shared 3-tier Belkin hardware identity matcher used across discovery, manual device save,
 * Setup AP provisioning, and Household Sync import:
 * 1. Non-placeholder hardware `serialNumber` (cross-home)
 * 2. Canonical hardware `UDN` (within home, without conflicting real serial)
 * 3. Active LAN endpoint (`ipAddress:port`) or friendly name fallback (without serial/UDN conflict)
 */
internal object DeviceIdentityMatcher {

    fun isLoopbackHost(ipAddress: String): Boolean =
        ipAddress == "127.0.0.1" || ipAddress.equals("localhost", ignoreCase = true)

    fun hasSerialConflict(
        serialA: String,
        serialB: String
    ): Boolean {
        val aReal = !LanRuntimeUtils.isPlaceholderSerial(serialA)
        val bReal = !LanRuntimeUtils.isPlaceholderSerial(serialB)
        return aReal && bReal && !serialA.equals(serialB, ignoreCase = true)
    }

    fun hasUdnConflict(
        udnA: String,
        udnB: String
    ): Boolean {
        val cleanA = LanRuntimeUtils.canonicalHardwareUdn(udnA)
        val cleanB = LanRuntimeUtils.canonicalHardwareUdn(udnB)
        return cleanA.isNotEmpty() && cleanB.isNotEmpty() && !cleanA.equals(cleanB, ignoreCase = true)
    }

    /**
     * Matches an existing device in [candidates] by strict Tier-1 serial, Tier-2 UDN, or Tier-3
     * exact `ipAddress:port` endpoint (with conflict guards).
     */
    fun findMatchByIdentityAndEndpoint(
        candidates: List<DeviceEntity>,
        serialNumber: String,
        udn: String,
        ipAddress: String,
        port: Int
    ): DeviceEntity? {
        val hasRealSerial = !LanRuntimeUtils.isPlaceholderSerial(serialNumber)
        val cleanUdn = LanRuntimeUtils.canonicalHardwareUdn(udn)
        if (hasRealSerial) {
            candidates.find {
                !LanRuntimeUtils.isPlaceholderSerial(it.serialNumber) &&
                    it.serialNumber.equals(serialNumber, ignoreCase = true)
            }?.let { return it }
        }
        if (cleanUdn.isNotEmpty()) {
            candidates.find { existing ->
                !hasSerialConflict(serialNumber, existing.serialNumber) &&
                    cleanUdn.equals(LanRuntimeUtils.canonicalHardwareUdn(existing.udn), ignoreCase = true)
            }?.let { return it }
        }
        return candidates.find { existing ->
            !hasSerialConflict(serialNumber, existing.serialNumber) &&
                !hasUdnConflict(udn, existing.udn) &&
                existing.ipAddress == ipAddress &&
                existing.port == port
        }
    }

    /**
     * Matches an existing device across [allDevices] (serial globally, UDN/name within
     * [targetNetworkKey]) after Setup AP provisioning.
     */
    fun findMatchByIdentityAndName(
        allDevices: List<DeviceEntity>,
        targetNetworkKey: String,
        serialNumber: String,
        udn: String,
        friendlyName: String
    ): DeviceEntity? {
        val hasRealSerial = !LanRuntimeUtils.isPlaceholderSerial(serialNumber)
        val cleanUdn = LanRuntimeUtils.canonicalHardwareUdn(udn)
        if (hasRealSerial) {
            allDevices.find {
                !LanRuntimeUtils.isPlaceholderSerial(it.serialNumber) &&
                    it.serialNumber.equals(serialNumber, ignoreCase = true)
            }?.let { return it }
        }
        if (cleanUdn.isNotEmpty()) {
            allDevices.find { existing ->
                existing.networkKey == targetNetworkKey &&
                    !hasSerialConflict(serialNumber, existing.serialNumber) &&
                    cleanUdn.equals(LanRuntimeUtils.canonicalHardwareUdn(existing.udn), ignoreCase = true)
            }?.let { return it }
        }
        return allDevices.find { existing ->
            existing.networkKey == targetNetworkKey &&
                !hasSerialConflict(serialNumber, existing.serialNumber) &&
                !hasUdnConflict(udn, existing.udn) &&
                existing.name.equals(friendlyName, ignoreCase = true)
        }
    }
}
