package org.suppressingfire.wemi.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SwitchDao {
    @Query("SELECT * FROM wemo_devices ORDER BY sortOrder ASC, id ASC")
    fun getAllDevices(): Flow<List<DeviceEntity>>

    @Query("SELECT * FROM wemo_devices ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllDevicesSnapshot(): List<DeviceEntity>

    @Query("SELECT * FROM wemo_devices WHERE networkKey = :networkKey ORDER BY sortOrder ASC, id ASC")
    suspend fun getDevicesByNetworkKey(networkKey: String): List<DeviceEntity>

    @Query("SELECT COUNT(*) FROM wemo_devices")
    suspend fun getDeviceCount(): Int

    @Query("SELECT * FROM wemo_devices WHERE id = :id LIMIT 1")
    suspend fun getDeviceById(id: Int): DeviceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDevice(device: DeviceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDevices(devices: List<DeviceEntity>)

    @Update
    suspend fun updateDevice(device: DeviceEntity)

    @Update
    suspend fun updateDevices(devices: List<DeviceEntity>)

    @Query("DELETE FROM wemo_devices WHERE id = :id")
    suspend fun deleteDeviceById(id: Int)

    @Query("DELETE FROM wemo_devices")
    suspend fun deleteAllDevices()

    @Query("SELECT * FROM wemo_home_networks ORDER BY sortOrder ASC, homeName ASC")
    fun getAllHomeNetworks(): Flow<List<HomeNetworkEntity>>

    @Query("SELECT * FROM wemo_home_networks ORDER BY sortOrder ASC, homeName ASC")
    suspend fun getAllHomeNetworksSnapshot(): List<HomeNetworkEntity>

    @Query("SELECT COUNT(*) FROM wemo_home_networks")
    suspend fun getHomeNetworkCount(): Int

    @Query("SELECT * FROM wemo_home_networks WHERE networkKey = :networkKey LIMIT 1")
    suspend fun getHomeNetworkByKey(networkKey: String): HomeNetworkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHomeNetwork(network: HomeNetworkEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHomeNetworks(networks: List<HomeNetworkEntity>)

    @Update
    suspend fun updateHomeNetwork(network: HomeNetworkEntity)

    @Query("DELETE FROM wemo_home_networks WHERE networkKey = :networkKey")
    suspend fun deleteHomeNetworkByKey(networkKey: String)

    @Query("DELETE FROM wemo_home_networks")
    suspend fun deleteAllHomeNetworks()

    @Transaction
    suspend fun clearAllHomesAndDevices() {
        deleteAllDevices()
        deleteAllHomeNetworks()
    }

    @Transaction
    suspend fun replaceAllHomesAndDevices(
        homes: List<HomeNetworkEntity>,
        devices: List<DeviceEntity>
    ) {
        deleteAllDevices()
        deleteAllHomeNetworks()
        if (homes.isNotEmpty()) insertHomeNetworks(homes)
        if (devices.isNotEmpty()) insertDevices(devices)
    }

    @Transaction
    suspend fun applyMergedHouseholdImport(
        homesToUpdate: List<HomeNetworkEntity>,
        homesToInsert: List<HomeNetworkEntity>,
        devicesToUpdate: List<DeviceEntity>,
        devicesToInsert: List<DeviceEntity>
    ) {
        for (home in homesToUpdate) updateHomeNetwork(home)
        if (homesToInsert.isNotEmpty()) insertHomeNetworks(homesToInsert)
        if (devicesToUpdate.isNotEmpty()) updateDevices(devicesToUpdate)
        if (devicesToInsert.isNotEmpty()) insertDevices(devicesToInsert)
    }

    @Transaction
    suspend fun swapDeviceSortOrders(first: DeviceEntity, second: DeviceEntity) {
        updateDevice(first)
        updateDevice(second)
    }
}
