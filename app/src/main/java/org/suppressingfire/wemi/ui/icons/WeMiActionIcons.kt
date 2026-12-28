package org.suppressingfire.wemi.ui.icons

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Clean-room first-party MIT action, navigation, control, and connectivity vector icons.
 */
internal object WeMiActionIcons {

    val Add: ImageVector by lazy {
        wemiIcon("Add") {
            line(12f, 5f, 12f, 19f)
            line(5f, 12f, 19f, 12f)
        }
    }

    val Remove: ImageVector by lazy {
        wemiIcon("Remove") {
            line(5f, 12f, 19f, 12f)
        }
    }

    val Close: ImageVector by lazy {
        wemiIcon("Close") {
            line(6f, 6f, 18f, 18f)
            line(18f, 6f, 6f, 18f)
        }
    }

    val Edit: ImageVector by lazy {
        wemiIcon("Edit") {
            poly(4f to 20f, 5.2f to 15.6f, 15.8f to 5f, 19f to 8.2f, 8.4f to 18.8f, closed = true)
            line(13.6f, 7.2f, 16.8f, 10.4f)
        }
    }

    val DeleteOutline: ImageVector by lazy {
        wemiIcon("DeleteOutline") {
            line(4f, 6.5f, 20f, 6.5f)
            poly(9f to 6.5f, 9f to 4.5f, 15f to 4.5f, 15f to 6.5f)
            poly(6.5f to 6.5f, 7.5f to 19.5f, 16.5f to 19.5f, 17.5f to 6.5f)
            line(10f, 10.5f, 10f, 16f)
            line(14f, 10.5f, 14f, 16f)
        }
    }

    val CheckCircle: ImageVector by lazy {
        wemiIcon("CheckCircle") {
            circle(12f, 12f, 9f)
            poly(8.2f to 12.2f, 10.8f to 14.8f, 16f to 9.4f)
        }
    }

    val AddCircleOutline: ImageVector by lazy {
        wemiIcon("AddCircleOutline") {
            circle(12f, 12f, 9f)
            line(12f, 8f, 12f, 16f)
            line(8f, 12f, 16f, 12f)
        }
    }

    val ArrowUpward: ImageVector by lazy {
        wemiIcon("ArrowUpward") {
            line(12f, 19f, 12f, 5f)
            poly(6.5f to 10.5f, 12f to 5f, 17.5f to 10.5f)
        }
    }

    val ArrowDownward: ImageVector by lazy {
        wemiIcon("ArrowDownward") {
            line(12f, 5f, 12f, 19f)
            poly(6.5f to 13.5f, 12f to 19f, 17.5f to 13.5f)
        }
    }

    val KeyboardArrowUp: ImageVector by lazy {
        wemiIcon("KeyboardArrowUp") {
            poly(6.5f to 14.5f, 12f to 9f, 17.5f to 14.5f)
        }
    }

    val KeyboardArrowDown: ImageVector by lazy {
        wemiIcon("KeyboardArrowDown") {
            poly(6.5f to 9.5f, 12f to 15f, 17.5f to 9.5f)
        }
    }

    val Refresh: ImageVector by lazy {
        wemiIcon("Refresh") {
            arc(12f, 12f, 7.8f, 45f, 275f)
            poly(14.5f to 6.8f, 18f to 7f, 18.2f to 3.5f)
        }
    }

    val Sync: ImageVector by lazy {
        wemiIcon("Sync") {
            arc(12f, 12f, 7.6f, 200f, 125f)
            poly(15.1f to 7.1f, 18.2f to 7.6f, 18.8f to 4.5f)
            arc(12f, 12f, 7.6f, 20f, 125f)
            poly(8.9f to 16.9f, 5.8f to 16.4f, 5.2f to 19.5f)
        }
    }

    val History: ImageVector by lazy {
        wemiIcon("History") {
            arc(12.2f, 12f, 7.8f, -155f, 290f)
            poly(4.2f to 5.8f, 4.4f to 9.8f, 8.4f to 9.2f)
            line(12.2f, 8.2f, 12.2f, 12.2f)
            line(12.2f, 12.2f, 15.2f, 14f)
        }
    }

    val Restore: ImageVector by lazy {
        wemiIcon("Restore") {
            arc(12.2f, 12f, 7.8f, -155f, 290f)
            poly(4.2f to 5.8f, 4.4f to 9.8f, 8.4f to 9.2f)
            dot(12.2f, 12f, 1.5f)
        }
    }

    val PowerSettingsNew: ImageVector by lazy {
        wemiIcon("PowerSettingsNew") {
            line(12f, 3.8f, 12f, 11.2f)
            arc(12f, 12.4f, 7.6f, -52f, 284f)
        }
    }

    val Bolt: ImageVector by lazy {
        wemiIcon("Bolt") {
            poly(13.2f to 3.5f, 6.5f to 13f, 11.8f to 13f, 10.6f to 20.5f, 17.5f to 10.8f, 12.2f to 10.8f, closed = true)
        }
    }

    val Tune: ImageVector by lazy {
        wemiIcon("Tune") {
            line(4f, 6.5f, 12.5f, 6.5f)
            line(16.5f, 6.5f, 20f, 6.5f)
            circle(14.5f, 6.5f, 2f)
            line(4f, 12f, 7.5f, 12f)
            line(11.5f, 12f, 20f, 12f)
            circle(9.5f, 12f, 2f)
            line(4f, 17.5f, 13.5f, 17.5f)
            line(17.5f, 17.5f, 20f, 17.5f)
            circle(15.5f, 17.5f, 2f)
        }
    }

    val MoreHoriz: ImageVector by lazy {
        wemiIcon("MoreHoriz") {
            dot(6f, 12f, 1.7f)
            dot(12f, 12f, 1.7f)
            dot(18f, 12f, 1.7f)
        }
    }

    val GridView: ImageVector by lazy {
        wemiIcon("GridView") {
            roundRect(4f, 4f, 10.5f, 10.5f, 1.5f)
            roundRect(13.5f, 4f, 20f, 10.5f, 1.5f)
            roundRect(4f, 13.5f, 10.5f, 20f, 1.5f)
            roundRect(13.5f, 13.5f, 20f, 20f, 1.5f)
        }
    }

    val ViewAgenda: ImageVector by lazy {
        wemiIcon("ViewAgenda") {
            roundRect(4f, 4.5f, 20f, 10.5f, 1.8f)
            roundRect(4f, 13.5f, 20f, 19.5f, 1.8f)
        }
    }

    val Visibility: ImageVector by lazy {
        wemiIcon("Visibility") {
            strokePath {
                moveTo(2.8f, 12f)
                quadTo(12f, 4.8f, 21.2f, 12f)
                quadTo(12f, 19.2f, 2.8f, 12f)
                close()
            }
            circle(12f, 12f, 2.8f)
        }
    }

    val VisibilityOff: ImageVector by lazy {
        wemiIcon("VisibilityOff") {
            strokePath {
                moveTo(3.2f, 12f)
                quadTo(12f, 5.2f, 20.8f, 12f)
                quadTo(12f, 18.8f, 3.2f, 12f)
                close()
            }
            circle(12f, 12f, 2.5f)
            line(4.5f, 4.5f, 19.5f, 19.5f)
        }
    }

    val Wifi: ImageVector by lazy {
        wemiIcon("Wifi") {
            arc(12f, 18.2f, 12.2f, -132f, 84f)
            arc(12f, 18.2f, 8.2f, -132f, 84f)
            arc(12f, 18.2f, 4.4f, -130f, 80f)
            dot(12f, 18.4f, 1.4f)
        }
    }

    val WifiOff: ImageVector by lazy {
        wemiIcon("WifiOff") {
            arc(12f, 18.2f, 12.2f, -134f, 15f)
            arc(12f, 18.2f, 12.2f, -93f, 45f)
            arc(12f, 18.2f, 8.2f, -132f, 23f)
            arc(12f, 18.2f, 8.2f, -70f, 22f)
            arc(12f, 18.2f, 4.4f, -130f, 74f)
            dot(12f, 18.4f, 1.4f)
            line(5.2f, 3.2f, 20.4f, 18.4f)
        }
    }

    val WifiFind: ImageVector by lazy {
        wemiIcon("WifiFind") {
            arc(10.5f, 17.5f, 11.2f, -134f, 80f)
            arc(10.5f, 17.5f, 7.2f, -132f, 74f)
            dot(10.5f, 17.8f, 1.3f)
            circle(16.2f, 15.2f, 3.2f)
            line(18.6f, 17.6f, 21f, 20f)
        }
    }

    val Radar: ImageVector by lazy {
        wemiIcon("Radar") {
            arc(12f, 12f, 9f, -55f, 315f)
            arc(12f, 12f, 5.2f, -35f, 285f)
            line(12f, 12f, 17.8f, 6.2f)
            dot(12f, 12f, 1.5f)
        }
    }

    val NetworkCheck: ImageVector by lazy {
        wemiIcon("NetworkCheck") {
            arc(12f, 17.2f, 9.2f, -165f, 150f)
            arc(12f, 17.2f, 5.4f, -155f, 130f)
            line(12f, 17.2f, 16.8f, 11.4f)
            dot(12f, 17.2f, 1.6f)
        }
    }

    val Router: ImageVector by lazy {
        wemiIcon("Router") {
            roundRect(3.5f, 13f, 20.5f, 19.5f, 2f)
            line(16.5f, 13f, 16.5f, 7.5f)
            arc(16.5f, 7.8f, 3.2f, -138f, 96f)
            arc(16.5f, 7.8f, 5.6f, -136f, 92f)
            dot(7f, 16.2f, 1.1f)
            dot(10.5f, 16.2f, 1.1f)
            line(14f, 16.2f, 17.5f, 16.2f)
        }
    }

    val Download: ImageVector by lazy {
        wemiIcon("Download") {
            line(12f, 4f, 12f, 15f)
            poly(7.5f to 10.8f, 12f to 15.2f, 16.5f to 10.8f)
            poly(4.5f to 16.5f, 4.5f to 19.5f, 19.5f to 19.5f, 19.5f to 16.5f)
        }
    }

    val UploadFile: ImageVector by lazy {
        wemiIcon("UploadFile") {
            poly(6f to 3.5f, 14.5f to 3.5f, 18.5f to 7.5f, 18.5f to 20.5f, 6f to 20.5f, closed = true)
            poly(14f to 3.5f, 14f to 8f, 18.5f to 8f)
            line(12.2f, 16.5f, 12.2f, 11f)
            poly(9.6f to 13.5f, 12.2f to 10.8f, 14.8f to 13.5f)
        }
    }

    val Send: ImageVector by lazy {
        wemiIcon("Send", autoMirror = true) {
            poly(3.5f to 11.2f, 20.5f to 4.5f, 14.2f to 20.5f, 11.4f to 13.6f, closed = true)
            line(11.4f, 13.6f, 20.5f, 4.5f)
        }
    }

    val OpenInNew: ImageVector by lazy {
        wemiIcon("OpenInNew", autoMirror = true) {
            poly(11f to 5f, 5f to 5f, 5f to 19f, 19f to 19f, 19f to 13f)
            line(11.5f, 12.5f, 19.5f, 4.5f)
            poly(14.5f to 4.5f, 19.5f to 4.5f, 19.5f to 9.5f)
        }
    }

    val AddToHomeScreen: ImageVector by lazy {
        wemiIcon("AddToHomeScreen", autoMirror = true) {
            poly(7.5f to 6.5f, 7.5f to 3.5f, 18.5f to 3.5f, 18.5f to 20.5f, 7.5f to 20.5f, 7.5f to 17.5f)
            line(4f, 15.5f, 12.5f, 9f)
            poly(8.2f to 9f, 12.5f to 9f, 12.5f to 13.2f)
        }
    }

    val Devices: ImageVector by lazy {
        wemiIcon("Devices") {
            poly(4.5f to 15.5f, 4.5f to 6f, 18.5f to 6f, 18.5f to 9f)
            line(2.5f, 16.5f, 11.5f, 16.5f)
            roundRect(14f, 10.5f, 20.5f, 19.5f, 1.4f)
            line(16.6f, 17.2f, 17.9f, 17.2f)
        }
    }

    val Tv: ImageVector by lazy {
        wemiIcon("Tv") {
            roundRect(3f, 5f, 21f, 16.5f, 2f)
            line(12f, 16.5f, 12f, 19.5f)
            line(8f, 19.5f, 16f, 19.5f)
        }
    }
}
