package org.suppressingfire.wemi.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.suppressingfire.wemi.R
import org.suppressingfire.wemi.data.DeviceEntity
import org.suppressingfire.wemi.data.DeviceType
import org.suppressingfire.wemi.data.SwitchRepository
import org.suppressingfire.wemi.data.UNASSIGNED_ROOM
import org.suppressingfire.wemi.data.classifyDeviceCategory
import org.suppressingfire.wemi.data.inferRoomFromName
import org.suppressingfire.wemi.ui.theme.WemoGreenDark
import org.suppressingfire.wemi.ui.theme.WemoGreenPrimary
import org.suppressingfire.wemi.ui.theme.WemoGreenSoft
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddOrEditDeviceDialog(
    initialDevice: DeviceEntity?,
    onDismiss: () -> Unit,
    onSave: (
        id: Int,
        name: String,
        roomName: String,
        deviceType: DeviceType,
        ipAddress: String,
        port: Int,
        brightness: Int,
        isReachable: Boolean,
        isOn: Boolean,
        autoOffMinutes: Int,
        syncFriendlyNameToHardware: Boolean
    ) -> Unit,
    onDelete: ((DeviceEntity) -> Unit)? = null,
    onScanNetwork: (() -> Unit)? = null,
    onOpenProvisionWizard: (() -> Unit)? = null
) {
    val isEditing = initialDevice != null
    val formKey = initialDevice?.id
    var name by rememberSaveable(formKey) { mutableStateOf(initialDevice?.name ?: "") }
    var roomName by rememberSaveable(formKey) { mutableStateOf(initialDevice?.roomName ?: UNASSIGNED_ROOM) }
    var userEditedRoom by rememberSaveable(formKey) { mutableStateOf(isEditing) }
    var selectedType by rememberSaveable(formKey) {
        mutableStateOf(initialDevice?.parsedType ?: DeviceType.SWITCH_PLUG)
    }
    var ipAddress by rememberSaveable(formKey) { mutableStateOf(initialDevice?.ipAddress ?: "192.168.1.115") }
    var portText by rememberSaveable(formKey) { mutableStateOf((initialDevice?.port ?: 49153).toString()) }
    var brightness by rememberSaveable(formKey) { mutableFloatStateOf((initialDevice?.brightness ?: 100).toFloat()) }
    val isReachable = initialDevice?.isReachable ?: true
    val isOn = initialDevice?.isOn ?: true
    val preservedAutoOffMinutes = initialDevice?.autoOffMinutes ?: 0
    var syncNameToHardware by rememberSaveable(formKey) { mutableStateOf(true) }
    val detectedCategory = classifyDeviceCategory(
        name = name.ifBlank { "Switch" },
        deviceType = selectedType
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialDevice != null) "Edit ${initialDevice.name}" else stringResource(R.string.dialog_add_device_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isEditing && onScanNetwork != null) {
                    OutlinedButton(
                        onClick = {
                            onScanNetwork()
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("scan_wifi_ssdp_button")
                    ) {
                        Text(
                            text = stringResource(R.string.dialog_scan_network),
                            color = WemoGreenDark
                        )
                    }
                }

                if (!isEditing && onOpenProvisionWizard != null) {
                    OutlinedButton(
                        onClick = {
                            onOpenProvisionWizard()
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_provision_ap_wizard_button")
                    ) {
                        Text(
                            text = "Provision New Switch AP (10.22.22.1)",
                            color = WemoGreenDark
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (!isEditing && !userEditedRoom) {
                            roomName = inferRoomFromName(it)
                        }
                    },
                    label = { Text(stringResource(R.string.label_device_name)) },
                    placeholder = { Text("e.g. Christmas Tree, Ceiling Fan, Porch Light") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("device_name_input")
                )

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = WemoGreenSoft.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DeviceCategoryIllustration(
                            category = detectedCategory,
                            isReachable = isReachable,
                            isOn = isOn,
                            brightness = brightness.roundToInt(),
                            modifier = Modifier.size(width = 40.dp, height = 50.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-Classified Icon: ${detectedCategory.displayName}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = WemoGreenDark
                            )
                            Text(
                                text = "Based on switch name (Tree Lights, Fans, Lamps/Lights, Sensors, Switches)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sync Name to Switch Hardware",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Updates <friendlyName> on switch via ChangeFriendlyName SOAP",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = syncNameToHardware,
                        onCheckedChange = { syncNameToHardware = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = WemoGreenPrimary),
                        modifier = Modifier
                            .semantics { contentDescription = "Sync name to switch hardware" }
                            .testTag("sync_hardware_name_switch")
                    )
                }

                Text(
                    text = "Room / Group",
                    style = MaterialTheme.typography.labelMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SwitchRepository.DEFAULT_ROOMS.forEach { presetRoom ->
                        FilterChip(
                            selected = roomName.equals(presetRoom, ignoreCase = true),
                            onClick = {
                                roomName = presetRoom
                                userEditedRoom = true
                            },
                            label = { Text(presetRoom) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WemoGreenSoft,
                                selectedLabelColor = WemoGreenDark
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = roomName,
                    onValueChange = {
                        roomName = it
                        userEditedRoom = true
                    },
                    label = { Text("Room Name (or type a custom room)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("device_room_input")
                )

                Text(
                    text = "Hardware Type",
                    style = MaterialTheme.typography.labelMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val types = listOf(
                        DeviceType.SWITCH_PLUG to "Light Switch / Plug",
                        DeviceType.LIGHTBULB_DIMMER to "Dimmer / Lightbulb",
                        DeviceType.MOTION_SENSOR to "Motion Sensor"
                    )
                    types.forEach { (type, label) ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WemoGreenSoft,
                                selectedLabelColor = WemoGreenDark
                            )
                        )
                    }
                }

                val trimmedIp = ipAddress.trim()
                val ipValid = trimmedIp.isEmpty() || org.suppressingfire.wemi.network.LanEndpointPolicy.isAllowedLanHost(trimmedIp)
                val parsedPortCandidate = portText.toIntOrNull()
                val portValid = portText.isBlank() || (parsedPortCandidate != null && parsedPortCandidate in 1..65535)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = ipAddress,
                        onValueChange = { ipAddress = it },
                        label = { Text(stringResource(R.string.label_ip_address)) },
                        isError = !ipValid,
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("device_ip_input")
                    )
                    OutlinedTextField(
                        value = portText,
                        onValueChange = { portText = it.filter { ch -> ch.isDigit() }.take(5) },
                        label = { Text("Port") },
                        isError = !portValid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.8f)
                            .testTag("device_port_input")
                    )
                }
                if (!ipValid || !portValid) {
                    Text(
                        text = if (!ipValid) {
                            "Enter a private local LAN IPv4 address (192.168.x.x, 10.x.x.x, or 172.16–31.x.x)."
                        } else {
                            "Enter a valid TCP port between 1 and 65535 (default 49153)."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusOfflineRed,
                        modifier = Modifier.testTag("device_endpoint_validation_error")
                    )
                }

                if (selectedType == DeviceType.LIGHTBULB_DIMMER) {
                    Text(
                        text = "Initial Brightness: ${brightness.roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = brightness,
                        onValueChange = { brightness = it },
                        valueRange = 1f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = WemoGreenPrimary,
                            activeTrackColor = WemoGreenPrimary
                        )
                    )
                }

                if (isEditing && onDelete != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        onClick = { onDelete(initialDevice) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Remove Device from List", color = StatusOfflineRed)
                    }
                }
            }
        },
        confirmButton = {
            val trimmedIpForSave = ipAddress.trim().ifBlank { "192.168.1.115" }
            val parsedPortForSave = if (portText.isBlank()) 49153 else portText.toIntOrNull()
            val endpointValid = org.suppressingfire.wemi.network.LanEndpointPolicy.isAllowedLanHost(trimmedIpForSave) &&
                parsedPortForSave != null && parsedPortForSave in 1..65535
            Button(
                onClick = {
                    val finalName = name.trim()
                    val finalRoom = roomName.trim()
                    onSave(
                        initialDevice?.id ?: 0,
                        finalName,
                        finalRoom,
                        selectedType,
                        trimmedIpForSave,
                        parsedPortForSave ?: 49153,
                        brightness.roundToInt(),
                        isReachable,
                        isOn,
                        preservedAutoOffMinutes,
                        syncNameToHardware
                    )
                },
                enabled = endpointValid,
                colors = ButtonDefaults.buttonColors(containerColor = WemoGreenDark),
                modifier = Modifier.testTag("save_device_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
