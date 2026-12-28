package org.suppressingfire.wemi.ui.icons

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * First-party clean-room MIT icon catalog for WeMi Light Control.
 *
 * Replaces `material-icons-core` and `material-icons-extended` with lightweight, lazily cached
 * geometric Compose [ImageVector] definitions, eliminating ~2.4 MB of icon bytecode overhead.
 */
object WeMiIcons {
    // Action, navigation & status icons
    val Add: ImageVector get() = WeMiActionIcons.Add
    val Remove: ImageVector get() = WeMiActionIcons.Remove
    val Close: ImageVector get() = WeMiActionIcons.Close
    val Edit: ImageVector get() = WeMiActionIcons.Edit
    val DeleteOutline: ImageVector get() = WeMiActionIcons.DeleteOutline
    val CheckCircle: ImageVector get() = WeMiActionIcons.CheckCircle
    val AddCircleOutline: ImageVector get() = WeMiActionIcons.AddCircleOutline
    val ArrowUpward: ImageVector get() = WeMiActionIcons.ArrowUpward
    val ArrowDownward: ImageVector get() = WeMiActionIcons.ArrowDownward
    val KeyboardArrowUp: ImageVector get() = WeMiActionIcons.KeyboardArrowUp
    val KeyboardArrowDown: ImageVector get() = WeMiActionIcons.KeyboardArrowDown
    val Refresh: ImageVector get() = WeMiActionIcons.Refresh
    val Sync: ImageVector get() = WeMiActionIcons.Sync
    val History: ImageVector get() = WeMiActionIcons.History
    val Restore: ImageVector get() = WeMiActionIcons.Restore
    val PowerSettingsNew: ImageVector get() = WeMiActionIcons.PowerSettingsNew
    val Bolt: ImageVector get() = WeMiActionIcons.Bolt
    val Tune: ImageVector get() = WeMiActionIcons.Tune
    val MoreHoriz: ImageVector get() = WeMiActionIcons.MoreHoriz
    val GridView: ImageVector get() = WeMiActionIcons.GridView
    val ViewAgenda: ImageVector get() = WeMiActionIcons.ViewAgenda
    val Visibility: ImageVector get() = WeMiActionIcons.Visibility
    val VisibilityOff: ImageVector get() = WeMiActionIcons.VisibilityOff
    val Wifi: ImageVector get() = WeMiActionIcons.Wifi
    val WifiOff: ImageVector get() = WeMiActionIcons.WifiOff
    val WifiFind: ImageVector get() = WeMiActionIcons.WifiFind
    val Radar: ImageVector get() = WeMiActionIcons.Radar
    val NetworkCheck: ImageVector get() = WeMiActionIcons.NetworkCheck
    val Router: ImageVector get() = WeMiActionIcons.Router
    val Download: ImageVector get() = WeMiActionIcons.Download
    val UploadFile: ImageVector get() = WeMiActionIcons.UploadFile
    val Send: ImageVector get() = WeMiActionIcons.Send
    val OpenInNew: ImageVector get() = WeMiActionIcons.OpenInNew
    val AddToHomeScreen: ImageVector get() = WeMiActionIcons.AddToHomeScreen
    val Devices: ImageVector get() = WeMiActionIcons.Devices
    val Tv: ImageVector get() = WeMiActionIcons.Tv

    // Room, home, rules & sensor icons
    val Home: ImageVector get() = WeMiDomainIcons.Home
    val AddHome: ImageVector get() = WeMiDomainIcons.AddHome
    val Cottage: ImageVector get() = WeMiDomainIcons.Cottage
    val Work: ImageVector get() = WeMiDomainIcons.Work
    val Chair: ImageVector get() = WeMiDomainIcons.Chair
    val Bathtub: ImageVector get() = WeMiDomainIcons.Bathtub
    val Bed: ImageVector get() = WeMiDomainIcons.Bed
    val Kitchen: ImageVector get() = WeMiDomainIcons.Kitchen
    val Deck: ImageVector get() = WeMiDomainIcons.Deck
    val MeetingRoom: ImageVector get() = WeMiDomainIcons.MeetingRoom
    val Park: ImageVector get() = WeMiDomainIcons.Park
    val Movie: ImageVector get() = WeMiDomainIcons.Movie
    val Lightbulb: ImageVector get() = WeMiDomainIcons.Lightbulb
    val AccessTime: ImageVector get() = WeMiDomainIcons.AccessTime
    val Schedule: ImageVector get() = WeMiDomainIcons.Schedule
    val Timer: ImageVector get() = WeMiDomainIcons.Timer
    val TouchApp: ImageVector get() = WeMiDomainIcons.TouchApp
    val DirectionsWalk: ImageVector get() = WeMiDomainIcons.DirectionsWalk
    val Sensors: ImageVector get() = WeMiDomainIcons.Sensors
    val Memory: ImageVector get() = WeMiDomainIcons.Memory
    val LocationOn: ImageVector get() = WeMiDomainIcons.LocationOn
    val Bedtime: ImageVector get() = WeMiDomainIcons.Bedtime
}
