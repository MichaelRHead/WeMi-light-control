package org.suppressingfire.wemi.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.suppressingfire.wemi.data.DeviceEntity
import org.suppressingfire.wemi.data.HomeNetworkEntity
import org.suppressingfire.wemi.data.SoapLogEntry
import org.suppressingfire.wemi.network.DeviceHardwareRulesSnapshot
import org.suppressingfire.wemi.network.LanNetworkSnapshot
import org.suppressingfire.wemi.network.SetupDebugSnapshot
import org.suppressingfire.wemi.network.TelemetryFileExporter
import org.suppressingfire.wemi.ui.theme.WemoGreenDark
import org.suppressingfire.wemi.ui.theme.WemoGreenPrimary
import org.suppressingfire.wemi.ui.theme.WemoRowSurface
import org.suppressingfire.wemi.ui.theme.WemoTextPrimary
import org.suppressingfire.wemi.ui.theme.WemoTextSecondary

/**
 * Live UPnP / SOAP / GENA packet log and opt-in telemetry export card hosted inside `MoreScreen`.
 */
@Composable
internal fun SoapPacketLogCard(
    devices: List<DeviceEntity>,
    soapLogs: List<SoapLogEntry>,
    isDemoShowroomMode: Boolean,
    homeNetworks: List<HomeNetworkEntity> = emptyList(),
    setupDebugSnapshot: SetupDebugSnapshot = SetupDebugSnapshot(),
    lanNetworkState: LanNetworkSnapshot = LanNetworkSnapshot(),
    hardwareRulesByDeviceId: Map<Int, DeviceHardwareRulesSnapshot> = emptyMap(),
    onClearLogs: () -> Unit
) {
    val context = LocalContext.current
    var includeFullIdentifiers by remember { mutableStateOf(false) }
    var exportedFeedback by remember(
        soapLogs.firstOrNull()?.timestamp,
        soapLogs.size,
        setupDebugSnapshot.timestamp,
        includeFullIdentifiers
    ) {
        mutableStateOf(false)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = WemoRowSurface),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "UPnP / SOAP Packet Log (${soapLogs.size})",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp,
                    color = WemoTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = {
                            val reportText = TelemetryFileExporter.buildFullTelemetryReport(
                                setupSnapshot = TelemetryFileExporter.resolveExportSetupSnapshot(
                                    setupSnapshot = setupDebugSnapshot,
                                    lanSnapshot = lanNetworkState,
                                    isDemoMode = isDemoShowroomMode
                                ),
                                homes = homeNetworks,
                                devices = devices,
                                soapLogs = soapLogs,
                                widgets = org.suppressingfire.wemi.widget.WidgetConfigStore.loadAll(context),
                                hardwareRulesByDeviceId = hardwareRulesByDeviceId,
                                includeSensitiveIdentifiers = includeFullIdentifiers
                            )
                            TelemetryFileExporter.saveAndShareTelemetryReport(
                                context = context,
                                reportText = reportText
                            )
                            exportedFeedback = true
                        },
                        modifier = Modifier.testTag("export_telemetry_file_button")
                    ) {
                        Text(
                            text = if (exportedFeedback) "Saved File" else "Save/Share Log",
                            color = WemoGreenDark,
                            fontSize = 12.sp
                        )
                    }
                    if (soapLogs.isNotEmpty()) {
                        TextButton(
                            onClick = onClearLogs,
                            modifier = Modifier.testTag("clear_soap_logs_button")
                        ) {
                            Text("Clear", color = DestructiveActionRed, fontSize = 12.sp)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .toggleable(
                        value = includeFullIdentifiers,
                        role = Role.Switch,
                        onValueChange = { includeFullIdentifiers = it }
                    )
                    .padding(vertical = 4.dp)
                    .testTag("telemetry_include_full_ids_switch"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Full Diagnostics in Exported Logs",
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        color = WemoTextPrimary
                    )
                    Text(
                        text = if (includeFullIdentifiers) {
                            "Opt-in ON • Includes full SSIDs, MACs, serials, UDNs & DNS IPs"
                        } else {
                            "Privacy default • Redacts SSIDs, MACs, serials, UDNs & DNS IPs"
                        },
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 11.5.sp,
                        color = WemoTextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Switch(
                    checked = includeFullIdentifiers,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(checkedTrackColor = WemoGreenPrimary)
                )
            }

            if (soapLogs.isEmpty()) {
                Text(
                    text = "Toggle any light switch or tap Refresh to inspect live Belkin UPnP SOAP envelopes.",
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 13.sp,
                    color = WemoTextSecondary
                )
            } else {
                soapLogs.take(10).forEach { entry ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = MoreCodeSurfaceGray,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = "${entry.deviceName} • ${entry.soapAction}",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = WemoTextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = entry.timestamp,
                                    fontSize = 11.sp,
                                    color = WemoTextSecondary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Text(
                                text = entry.endpoint,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = WemoGreenDark
                            )
                            Text(
                                text = entry.statusText,
                                fontSize = 11.sp,
                                color = WemoTextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
