package org.suppressingfire.wemi.ui.icons

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Clean-room first-party MIT room, home, lighting, rules, and sensor vector icons.
 */
internal object WeMiDomainIcons {

    val Home: ImageVector by lazy {
        wemiIcon("Home") {
            poly(3.5f to 11.2f, 12f to 4f, 20.5f to 11.2f)
            poly(6f to 9.5f, 6f to 19.5f, 18f to 19.5f, 18f to 9.5f)
            poly(10f to 19.5f, 10f to 14f, 14f to 14f, 14f to 19.5f)
        }
    }

    val AddHome: ImageVector by lazy {
        wemiIcon("AddHome") {
            poly(3f to 10.8f, 11f to 4f, 19f to 10.8f)
            poly(5.5f to 9.2f, 5.5f to 19f, 12f to 19f)
            line(16.5f, 10f, 16.5f, 12.2f)
            line(17f, 14f, 17f, 20f)
            line(14f, 17f, 20f, 17f)
        }
    }

    val Cottage: ImageVector by lazy {
        wemiIcon("Cottage") {
            poly(3.5f to 11.5f, 12f to 4.5f, 20.5f to 11.5f)
            line(16.5f, 4.5f, 16.5f, 8.2f)
            poly(6f to 10f, 6f to 19.5f, 18f to 19.5f, 18f to 10f)
            arc(12f, 15.5f, 2.2f, 180f, 180f)
            line(9.8f, 15.5f, 9.8f, 19.5f)
            line(14.2f, 15.5f, 14.2f, 19.5f)
        }
    }

    val Work: ImageVector by lazy {
        wemiIcon("Work") {
            roundRect(3.5f, 7.5f, 20.5f, 19.5f, 2f)
            poly(9f to 7.5f, 9f to 4.8f, 15f to 4.8f, 15f to 7.5f)
            line(3.5f, 12.5f, 20.5f, 12.5f)
            line(11f, 12.5f, 13f, 12.5f)
        }
    }

    val Chair: ImageVector by lazy {
        wemiIcon("Chair") {
            // Tactile armchair silhouette: high backrest + armrests + cushioned seat + short legs
            roundRect(6.2f, 4.5f, 17.8f, 12.5f, 2.2f)
            poly(3.8f to 10.5f, 3.8f to 16.5f, 20.2f to 16.5f, 20.2f to 10.5f)
            line(6.2f, 12.5f, 17.8f, 12.5f)
            line(6.2f, 16.5f, 6.2f, 19.8f)
            line(17.8f, 16.5f, 17.8f, 19.8f)
        }
    }

    val Bathtub: ImageVector by lazy {
        wemiIcon("Bathtub") {
            // Freestanding tub basin with curved lower corners, short feet, and arched shower faucet
            line(3.5f, 12f, 20.5f, 12f)
            strokePath {
                moveTo(4.8f, 12f)
                lineTo(4.8f, 15.8f)
                arcTo(2.4f, 2.4f, 0f, false, false, 7.2f, 18.2f)
                lineTo(16.8f, 18.2f)
                arcTo(2.4f, 2.4f, 0f, false, false, 19.2f, 15.8f)
                lineTo(19.2f, 12f)
            }
            line(7.2f, 18.2f, 6.5f, 20.2f)
            line(16.8f, 18.2f, 17.5f, 20.2f)
            line(6.5f, 12f, 6.5f, 6.4f)
            arc(8.6f, 6.4f, 2.1f, 180f, 155f)
        }
    }

    val Bed: ImageVector by lazy {
        wemiIcon("Bed") {
            line(3.5f, 7f, 3.5f, 19f)
            line(3.5f, 15.5f, 20.5f, 15.5f)
            line(20.5f, 12.5f, 20.5f, 19f)
            roundRect(5.8f, 10f, 9.6f, 13.5f, 1.2f)
            poly(10.5f to 15.5f, 10.5f to 10.2f, 18.5f to 10.2f, 20.5f to 12.5f)
        }
    }

    val Kitchen: ImageVector by lazy {
        wemiIcon("Kitchen") {
            // Upright refrigerator-freezer with crisp door split and dual handles
            roundRect(5.5f, 3.5f, 18.5f, 20.5f, 2f)
            line(5.5f, 10f, 18.5f, 10f)
            line(8.8f, 6f, 8.8f, 8f)
            line(8.8f, 12.5f, 8.8f, 16.5f)
        }
    }

    val Deck: ImageVector by lazy {
        wemiIcon("Deck") {
            // Patio umbrella + outdoor lounge deck slat base
            poly(4f to 10f, 12f to 4.2f, 20f to 10f, closed = true)
            line(12f, 10f, 12f, 19.5f)
            line(4.5f, 15.5f, 9.2f, 15.5f)
            line(6.2f, 15.5f, 5.2f, 19.5f)
            line(14.8f, 15.5f, 19.5f, 15.5f)
            line(17.8f, 15.5f, 18.8f, 19.5f)
        }
    }

    val MeetingRoom: ImageVector by lazy {
        wemiIcon("MeetingRoom") {
            // Open doorway inside crisp frame with door knob
            line(3.5f, 20f, 20.5f, 20f)
            poly(6f to 20f, 6f to 4f, 14.5f to 4f, 14.5f to 20f)
            poly(14.5f to 6f, 18f to 6f, 18f to 20f)
            dot(11.6f, 12.2f, 1.15f)
        }
    }

    val Park: ImageVector by lazy {
        wemiIcon("Park") {
            // Stylized evergreen pine tree + trunk + ground line
            poly(12f to 3.5f, 6.5f to 11.2f, 17.5f to 11.2f, closed = true)
            poly(8.8f to 11.2f, 5f to 16.8f, 19f to 16.8f, 15.2f to 11.2f)
            line(12f, 16.8f, 12f, 20.5f)
            line(8.5f, 20.5f, 15.5f, 20.5f)
        }
    }

    val Movie: ImageVector by lazy {
        wemiIcon("Movie") {
            // Classic cinema clapperboard with diagonal slate stripes
            roundRect(3.8f, 5f, 20.2f, 19.2f, 2f)
            line(3.8f, 9.8f, 20.2f, 9.8f)
            line(8.2f, 5f, 6.6f, 9.8f)
            line(13.2f, 5f, 11.6f, 9.8f)
            line(18f, 5f, 16.4f, 9.8f)
        }
    }

    val Lightbulb: ImageVector by lazy {
        wemiIcon("Lightbulb") {
            // Clean rounded bulb globe + tapered neck + screw-base ribs
            arc(12f, 9.4f, 5.8f, 134f, 272f)
            poly(8.1f to 13.6f, 9.2f to 16.2f, 14.8f to 16.2f, 15.9f to 13.6f)
            line(9.4f, 18.6f, 14.6f, 18.6f)
            line(10.5f, 20.8f, 13.5f, 20.8f)
        }
    }

    val AccessTime: ImageVector by lazy {
        wemiIcon("AccessTime") {
            circle(12f, 12f, 8.8f)
            line(12f, 7.2f, 12f, 12f)
            line(12f, 12f, 15.6f, 14f)
        }
    }

    val Schedule: ImageVector by lazy {
        wemiIcon("Schedule") {
            // Calendar-clock hybrid badge for hardware schedules
            circle(12f, 12f, 8.8f)
            line(12f, 7.2f, 12f, 12f)
            line(12f, 12f, 15.8f, 12f)
            dot(12f, 12f, 1.1f)
        }
    }

    val Timer: ImageVector by lazy {
        wemiIcon("Timer") {
            line(9.5f, 3.5f, 14.5f, 3.5f)
            line(12f, 3.5f, 12f, 6.2f)
            line(17.8f, 7.6f, 19.6f, 5.8f)
            circle(12f, 13.4f, 7.2f)
            line(12f, 13.4f, 15.2f, 10.4f)
        }
    }

    val TouchApp: ImageVector by lazy {
        wemiIcon("TouchApp") {
            // Tap ripple arc + clean pressing hand / index finger
            arc(11f, 6.8f, 4.2f, -155f, 130f)
            line(11f, 6.6f, 11f, 15f)
            strokePath {
                moveTo(11f, 12f)
                lineTo(15.6f, 12.8f)
                arcTo(2.4f, 2.4f, 0f, false, true, 17.6f, 15.2f)
                lineTo(17f, 19.5f)
                lineTo(8.8f, 19.5f)
                lineTo(6.2f, 15.6f)
                arcTo(1.5f, 1.5f, 0f, false, true, 8.4f, 13.6f)
                lineTo(11f, 15.4f)
            }
        }
    }

    val DirectionsWalk: ImageVector by lazy {
        wemiIcon("DirectionsWalk", autoMirror = true) {
            circle(13.2f, 5.2f, 1.7f)
            line(12.2f, 8.4f, 10.8f, 14.2f)
            poly(7.2f to 11.4f, 12.2f to 9.4f, 16.4f to 12.2f)
            poly(10.8f to 14.2f, 14.8f to 16.2f, 15.8f to 20.4f)
            poly(10.8f to 14.2f, 8.6f to 17.5f, 6.8f to 20.4f)
        }
    }

    val Sensors: ImageVector by lazy {
        wemiIcon("Sensors") {
            dot(12f, 12f, 1.8f)
            arc(12f, 12f, 5f, -45f, 90f)
            arc(12f, 12f, 5f, 135f, 90f)
            arc(12f, 12f, 8.6f, -48f, 96f)
            arc(12f, 12f, 8.6f, 132f, 96f)
        }
    }

    val Memory: ImageVector by lazy {
        wemiIcon("Memory") {
            roundRect(7f, 7f, 17f, 17f, 1.6f)
            roundRect(10f, 10f, 14f, 14f, 0.6f)
            line(9.5f, 4f, 9.5f, 7f)
            line(14.5f, 4f, 14.5f, 7f)
            line(9.5f, 17f, 9.5f, 20f)
            line(14.5f, 17f, 14.5f, 20f)
            line(4f, 9.5f, 7f, 9.5f)
            line(4f, 14.5f, 7f, 14.5f)
            line(17f, 9.5f, 20f, 9.5f)
            line(17f, 14.5f, 20f, 14.5f)
        }
    }

    val LocationOn: ImageVector by lazy {
        wemiIcon("LocationOn") {
            strokePath {
                moveTo(12f, 20.5f)
                quadTo(5.6f, 14.2f, 5.6f, 9.8f)
                arcTo(6.4f, 6.4f, 0f, true, true, 18.4f, 9.8f)
                quadTo(18.4f, 14.2f, 12f, 20.5f)
                close()
            }
            circle(12f, 9.8f, 2.2f)
        }
    }

    val Bedtime: ImageVector by lazy {
        wemiIcon("Bedtime") {
            // Crisp geometric waxing-crescent moon
            strokePath {
                moveTo(19.2f, 14.4f)
                arcTo(7.8f, 7.8f, 0f, true, true, 11.4f, 4.4f)
                arcTo(6.2f, 6.2f, 0f, false, false, 19.2f, 14.4f)
                close()
            }
        }
    }
}
