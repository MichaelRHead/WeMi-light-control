package org.suppressingfire.wemi

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.suppressingfire.wemi.ui.icons.WeMiIcons

class WeMiIconsTest {

    private val allIcons: List<Pair<String, ImageVector>> = listOf(
        "Add" to WeMiIcons.Add,
        "Remove" to WeMiIcons.Remove,
        "Close" to WeMiIcons.Close,
        "Edit" to WeMiIcons.Edit,
        "DeleteOutline" to WeMiIcons.DeleteOutline,
        "CheckCircle" to WeMiIcons.CheckCircle,
        "AddCircleOutline" to WeMiIcons.AddCircleOutline,
        "ArrowUpward" to WeMiIcons.ArrowUpward,
        "ArrowDownward" to WeMiIcons.ArrowDownward,
        "KeyboardArrowUp" to WeMiIcons.KeyboardArrowUp,
        "KeyboardArrowDown" to WeMiIcons.KeyboardArrowDown,
        "Refresh" to WeMiIcons.Refresh,
        "Sync" to WeMiIcons.Sync,
        "History" to WeMiIcons.History,
        "Restore" to WeMiIcons.Restore,
        "PowerSettingsNew" to WeMiIcons.PowerSettingsNew,
        "Bolt" to WeMiIcons.Bolt,
        "Tune" to WeMiIcons.Tune,
        "MoreHoriz" to WeMiIcons.MoreHoriz,
        "GridView" to WeMiIcons.GridView,
        "ViewAgenda" to WeMiIcons.ViewAgenda,
        "Visibility" to WeMiIcons.Visibility,
        "VisibilityOff" to WeMiIcons.VisibilityOff,
        "Wifi" to WeMiIcons.Wifi,
        "WifiOff" to WeMiIcons.WifiOff,
        "WifiFind" to WeMiIcons.WifiFind,
        "Radar" to WeMiIcons.Radar,
        "NetworkCheck" to WeMiIcons.NetworkCheck,
        "Router" to WeMiIcons.Router,
        "Download" to WeMiIcons.Download,
        "UploadFile" to WeMiIcons.UploadFile,
        "Send" to WeMiIcons.Send,
        "OpenInNew" to WeMiIcons.OpenInNew,
        "AddToHomeScreen" to WeMiIcons.AddToHomeScreen,
        "Devices" to WeMiIcons.Devices,
        "Tv" to WeMiIcons.Tv,
        "Home" to WeMiIcons.Home,
        "AddHome" to WeMiIcons.AddHome,
        "Cottage" to WeMiIcons.Cottage,
        "Work" to WeMiIcons.Work,
        "Chair" to WeMiIcons.Chair,
        "Bathtub" to WeMiIcons.Bathtub,
        "Bed" to WeMiIcons.Bed,
        "Kitchen" to WeMiIcons.Kitchen,
        "Deck" to WeMiIcons.Deck,
        "MeetingRoom" to WeMiIcons.MeetingRoom,
        "Park" to WeMiIcons.Park,
        "Movie" to WeMiIcons.Movie,
        "Lightbulb" to WeMiIcons.Lightbulb,
        "AccessTime" to WeMiIcons.AccessTime,
        "Schedule" to WeMiIcons.Schedule,
        "Timer" to WeMiIcons.Timer,
        "TouchApp" to WeMiIcons.TouchApp,
        "DirectionsWalk" to WeMiIcons.DirectionsWalk,
        "Sensors" to WeMiIcons.Sensors,
        "Memory" to WeMiIcons.Memory,
        "LocationOn" to WeMiIcons.LocationOn,
        "Bedtime" to WeMiIcons.Bedtime
    )

    @Test
    fun allCleanRoomIconsHaveValidGeometryAndRtlMirroring() {
        assertEquals("Expected all 58 clean-room icons to be verified", 58, allIcons.size)
        val expectedAutoMirrored = setOf("AddToHomeScreen", "DirectionsWalk", "OpenInNew", "Send")

        for ((name, vector) in allIcons) {
            assertEquals("$name should have 24dp default width", 24.dp, vector.defaultWidth)
            assertEquals("$name should have 24dp default height", 24.dp, vector.defaultHeight)
            assertEquals("$name should use 24x24 viewport width", 24f, vector.viewportWidth, 0.001f)
            assertEquals("$name should use 24x24 viewport height", 24f, vector.viewportHeight, 0.001f)
            assertTrue("$name must contain at least one vector node", vector.root.size > 0)
            if (name in expectedAutoMirrored) {
                assertTrue("$name directional icon must enable autoMirror", vector.autoMirror)
            } else {
                assertFalse("$name non-directional icon should not set autoMirror", vector.autoMirror)
            }
        }
    }
}
