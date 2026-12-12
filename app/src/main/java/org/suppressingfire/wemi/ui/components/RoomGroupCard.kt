package org.suppressingfire.wemi.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Bathtub
import androidx.compose.material.icons.filled.Bed
import androidx.compose.material.icons.filled.Chair
import androidx.compose.material.icons.filled.Deck
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.suppressingfire.wemi.R
import org.suppressingfire.wemi.data.DeviceEntity
import org.suppressingfire.wemi.data.DeviceType
import org.suppressingfire.wemi.ui.theme.WemoDividerGray
import org.suppressingfire.wemi.ui.theme.WemoGreenBottom
import org.suppressingfire.wemi.ui.theme.WemoGreenDark
import org.suppressingfire.wemi.ui.theme.WemoGreenPrimary
import org.suppressingfire.wemi.ui.theme.WemoGreenSoft
import org.suppressingfire.wemi.ui.theme.WemoRowExpandedSurface
import org.suppressingfire.wemi.ui.theme.WemoRowSurface
import org.suppressingfire.wemi.ui.theme.WemoTextPrimary
import org.suppressingfire.wemi.ui.theme.WemoTextSecondary
import kotlin.math.roundToInt

/**
 * Horizontal filter & grouping bar at the top of the Devices tab allowing users to:
 * 1) Toggle between "Rooms View" (grouped by room with master room toggles) and "All Switches"
 * 2) Filter by a specific room ("All Rooms", "Living Room", "Bedroom", "Kitchen", etc.)
 */
@Composable
fun RoomFilterBar(
    rooms: List<String>,
    isGroupedByRoom: Boolean,
    selectedRoomFilter: String?,
    onToggleGroupedByRoom: () -> Unit,
    onSelectRoomFilter: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 2.dp)
            .testTag("room_filter_bar"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = isGroupedByRoom,
            onClick = onToggleGroupedByRoom,
            leadingIcon = {
                Icon(
                    imageVector = if (isGroupedByRoom) Icons.Default.GridView else Icons.Default.ViewAgenda,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            label = {
                Text(
                    text = if (isGroupedByRoom) "Grouped by Room" else "Flat List",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
            },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = WemoGreenDark,
                selectedLabelColor = Color.White,
                selectedLeadingIconColor = Color.White
            ),
            modifier = Modifier.testTag("toggle_group_by_room_chip")
        )

        FilterChip(
            selected = selectedRoomFilter == null,
            onClick = { onSelectRoomFilter(null) },
            label = { Text(text = "All Rooms (${rooms.size})", fontFamily = FontFamily.SansSerif, fontSize = 12.sp) },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = WemoGreenSoft, selectedLabelColor = WemoGreenDark),
            modifier = Modifier.testTag("room_filter_All")
        )

        rooms.forEach { room ->
            FilterChip(
                selected = selectedRoomFilter == room,
                onClick = { onSelectRoomFilter(if (selectedRoomFilter == room) null else room) },
                leadingIcon = { Icon(imageVector = iconForRoom(room), contentDescription = null, modifier = Modifier.size(15.dp)) },
                label = { Text(text = room, fontFamily = FontFamily.SansSerif, fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = WemoGreenSoft,
                    selectedLabelColor = WemoGreenDark,
                    selectedLeadingIconColor = WemoGreenDark
                ),
                modifier = Modifier.testTag("room_filter_$room")
            )
        }
    }
}

/**
 * Interactive Room Group Header Card allowing users to:
 * - Toggle ALL switches/lights in the room ON or OFF with one tap via the master Room Power Ring
 * - Adjust master room brightness across all dimmable bulbs in the room
 * - Collapse or expand the room's individual device cards
 */
@Composable
fun RoomGroupHeaderCard(
    roomName: String,
    roomDevices: List<DeviceEntity>,
    isCollapsed: Boolean,
    isRoomToggling: Boolean,
    onToggleRoomPower: () -> Unit,
    onToggleCollapse: () -> Unit,
    onRoomBrightnessChange: (Int) -> Unit,
    onPinRoomWidget: (() -> Unit)? = null,
    scanningDeviceIds: Set<Int> = emptySet(),
    modifier: Modifier = Modifier
) {
    val scanningCount = roomDevices.count { it.id in scanningDeviceIds }
    val controllableSwitches = roomDevices.filter {
        it.id !in scanningDeviceIds && it.isReachable && it.parsedType != DeviceType.MOTION_SENSOR
    }
    val dimmableBulbs = roomDevices.filter {
        it.id !in scanningDeviceIds && it.isReachable && it.parsedType == DeviceType.LIGHTBULB_DIMMER
    }
    val activeCount = controllableSwitches.count { it.isOn }
    val totalControllable = controllableSwitches.size
    val onlineCount = roomDevices.count { it.id !in scanningDeviceIds && it.isReachable }
    val isRoomScanning = scanningCount > 0 && onlineCount == 0
    val isAnySwitchOn = activeCount > 0
    val avgBrightness = if (dimmableBulbs.isNotEmpty()) dimmableBulbs.map { it.brightness }.average().roundToInt() else 100
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val actionBtnWidth = when {
        screenWidthDp >= 400 -> 44.dp
        screenWidthDp >= 360 -> 40.dp
        else -> 36.dp
    }

    var showRoomDimmer by remember { mutableStateOf(false) }
    var roomSliderVal by remember(avgBrightness) { mutableFloatStateOf(avgBrightness.toFloat()) }

    Surface(
        color = WemoRowSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.5.dp,
            color = when {
                isAnySwitchOn -> WemoGreenPrimary.copy(alpha = 0.55f)
                isRoomScanning -> StatusScanningBlue.copy(alpha = 0.40f)
                else -> WemoDividerGray
            }
        ),
        shadowElevation = if (isAnySwitchOn) 2.dp else 0.5.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .testTag("room_header_$roomName")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = when {
                                isAnySwitchOn -> listOf(WemoGreenSoft.copy(alpha = 0.75f), Color.White)
                                isRoomScanning -> listOf(StatusScanningSoftBg.copy(alpha = 0.85f), Color.White)
                                else -> listOf(Color(0xFFF8FAFC), Color.White)
                            }
                        )
                    )
                    .clickable(onClick = onToggleCollapse)
                    .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        isAnySwitchOn -> WemoGreenPrimary
                        isRoomScanning -> StatusScanningBlue
                        else -> Color(0xFFCBD5E1)
                    },
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = iconForRoom(roomName),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    AutoResizingDeviceNameText(
                        text = roomName,
                        color = WemoTextPrimary,
                        initialFontSizeSp = 17.5f,
                        minFontSizeSp = 11.5f,
                        fontWeight = FontWeight.SemiBold,
                        singleLineOnly = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("room_title_$roomName")
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    val roomSubtitle = when {
                        isRoomScanning -> {
                            val noun = if (roomDevices.size == 1) "switch" else "switches"
                            "Checking ${roomDevices.size} $noun"
                        }
                        scanningCount > 0 -> "$onlineCount/${roomDevices.size} Active • Scanning"
                        else -> buildString {
                            append("$onlineCount/${roomDevices.size} Active")
                            if (dimmableBulbs.isNotEmpty()) append(" • ${avgBrightness}% dim")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = when {
                                isAnySwitchOn -> WemoGreenDark
                                isRoomScanning -> StatusScanningSoftBg
                                else -> Color(0xFFE2E8F0)
                            },
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = when {
                                    isRoomScanning -> stringResource(R.string.status_scanning)
                                    totalControllable > 0 -> "$activeCount/$totalControllable ON"
                                    else -> "${roomDevices.size} Device(s)"
                                },
                                color = when {
                                    isAnySwitchOn -> Color.White
                                    isRoomScanning -> StatusScanningBlue
                                    else -> Color(0xFF475569)
                                },
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }

                        Text(
                            text = roomSubtitle,
                            color = if (isRoomScanning) StatusScanningBlue else WemoTextSecondary,
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (dimmableBulbs.isNotEmpty()) {
                    IconButton(
                        onClick = { showRoomDimmer = !showRoomDimmer },
                        modifier = Modifier
                            .size(width = actionBtnWidth, height = 48.dp)
                            .testTag("room_dimmer_button_$roomName")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Adjust room brightness for $roomName",
                            tint = if (showRoomDimmer) WemoGreenDark else WemoTextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                if (onPinRoomWidget != null && totalControllable > 0) {
                    IconButton(
                        onClick = onPinRoomWidget,
                        modifier = Modifier
                            .size(width = actionBtnWidth, height = 48.dp)
                            .testTag("room_pin_widget_button_$roomName")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.AddToHomeScreen,
                            contentDescription = stringResource(R.string.content_desc_pin_room_widget, roomName),
                            tint = WemoGreenDark,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onToggleCollapse,
                    modifier = Modifier
                        .size(width = actionBtnWidth, height = 48.dp)
                        .testTag("room_collapse_button_$roomName")
                ) {
                    Icon(
                        imageVector = if (isCollapsed) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                        contentDescription = if (isCollapsed) "Expand $roomName" else "Collapse $roomName",
                        tint = WemoTextSecondary
                    )
                }

                if (totalControllable > 0) {
                    PowerRingButton(
                        isOn = isAnySwitchOn,
                        isToggling = isRoomToggling,
                        deviceName = "$roomName Group",
                        onClick = onToggleRoomPower,
                        modifier = Modifier.testTag("room_power_toggle_$roomName")
                    )
                } else {
                    Spacer(modifier = Modifier.size(64.dp))
                }
            }

            AnimatedVisibility(
                visible = showRoomDimmer && dimmableBulbs.isNotEmpty(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(WemoRowExpandedSurface)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lightbulb,
                                contentDescription = null,
                                tint = WemoGreenDark,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "$roomName Master Brightness (${dimmableBulbs.size} bulb${if (dimmableBulbs.size > 1) "s" else ""})",
                                color = WemoGreenBottom,
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp
                            )
                        }
                        Text(
                            text = "${roomSliderVal.roundToInt()}%",
                            color = WemoGreenDark,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Slider(
                        value = roomSliderVal,
                        onValueChange = { roomSliderVal = it },
                        onValueChangeFinished = { onRoomBrightnessChange(roomSliderVal.roundToInt()) },
                        valueRange = 1f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = WemoGreenPrimary,
                            activeTrackColor = WemoGreenPrimary,
                            inactiveTrackColor = WemoDividerGray
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics {
                                contentDescription = "$roomName master brightness"
                                stateDescription = "${roomSliderVal.roundToInt()} percent"
                            }
                            .testTag("room_dimmer_slider_$roomName")
                    )
                }
            }
        }
    }
}

fun iconForRoom(roomName: String): ImageVector {
    val lower = roomName.lowercase()
    return when {
        "living" in lower -> Icons.Default.Chair
        "ensuite" in lower || "bath" in lower -> Icons.Default.Bathtub
        "bed" in lower || "girl" in lower || "boy" in lower || "kid" in lower -> Icons.Default.Bed
        "kitchen" in lower || "dining" in lower -> Icons.Default.Kitchen
        "outdoor" in lower || "patio" in lower || "porch" in lower -> Icons.Default.Deck
        else -> Icons.Default.MeetingRoom
    }
}
