package com.khataglass.offline.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Ultra-lightweight minimalist stroke vector icons (avoids pulling the large
 * material-icons-extended artifact so builds are fast and the APK stays tiny).
 */
object GlassIcons {
    private fun strokeIcon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()
    }

    private fun ImageVector.Builder.strokePath(d: String, width: Float = 1.9f) {
        val nodes = androidx.compose.ui.graphics.vector.PathParser().parsePathString(d).toNodes()
        addPath(
            pathData = nodes,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        )
    }

    val Book: ImageVector by lazy {
        strokeIcon("Book") {
            strokePath("M4 5.5A2.5 2.5 0 0 1 6.5 3H19a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H6.5A2.5 2.5 0 0 1 4 18.5V5.5Z")
            strokePath("M4 18.5A2.5 2.5 0 0 1 6.5 16H20")
            strokePath("M8.5 7.5H15.5M8.5 11H13")
        }
    }

    val Chart: ImageVector by lazy {
        strokeIcon("Chart") {
            strokePath("M4 19h16")
            strokePath("M7 16v-5M12 16V7M17 16v-8")
        }
    }

    val Sliders: ImageVector by lazy {
        strokeIcon("Sliders") {
            strokePath("M4 7h10M18 7h2M14 5v4")
            strokePath("M4 12h4M12 12h8M8 10v4")
            strokePath("M4 17h12M20 17h0M16 15v4")
        }
    }

    val Search: ImageVector by lazy {
        strokeIcon("Search") {
            strokePath("M11 19a8 8 0 1 0 0-16 8 8 0 0 0 0 16Z")
            strokePath("M21 21l-4.35-4.35")
        }
    }

    val Filter: ImageVector by lazy {
        strokeIcon("Filter") {
            strokePath("M4 6h16M7 12h10M10 18h4")
        }
    }

    val Plus: ImageVector by lazy {
        strokeIcon("Plus") {
            strokePath("M12 5v14M5 12h14")
        }
    }

    val UserPlus: ImageVector by lazy {
        strokeIcon("UserPlus") {
            strokePath("M15 20v-1.5a3.5 3.5 0 0 0-3.5-3.5h-4A3.5 3.5 0 0 0 4 18.5V20")
            strokePath("M9.5 11a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7Z")
            strokePath("M19 8v6M16 11h6")
        }
    }

    val ArrowBack: ImageVector by lazy {
        strokeIcon("ArrowBack") {
            strokePath("M15 18l-6-6 6-6")
        }
    }

    val ChevronRight: ImageVector by lazy {
        strokeIcon("ChevronRight") {
            strokePath("M9 18l6-6-6-6")
        }
    }

    val Phone: ImageVector by lazy {
        strokeIcon("Phone") {
            strokePath("M21 16.9v2.4a1.8 1.8 0 0 1-2 1.8 17.8 17.8 0 0 1-7.8-2.8 17.5 17.5 0 0 1-5.4-5.4A17.8 17.8 0 0 1 3 5a1.8 1.8 0 0 1 1.8-2h2.4a1.8 1.8 0 0 1 1.8 1.5c.1.9.3 1.7.7 2.5a1.8 1.8 0 0 1-.4 1.9l-1 1a14 14 0 0 0 5.4 5.4l1-1a1.8 1.8 0 0 1 1.9-.4c.8.3 1.6.5 2.5.7a1.8 1.8 0 0 1 1.5 1.8Z")
        }
    }

    val Pdf: ImageVector by lazy {
        strokeIcon("Pdf") {
            strokePath("M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8l-5-5Z")
            strokePath("M14 3v5h5")
            strokePath("M9 14h6M9 17.5h4")
        }
    }

    val Share: ImageVector by lazy {
        strokeIcon("Share") {
            strokePath("M12 15V4M8 8l4-4 4 4")
            strokePath("M5 13v5a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-5")
        }
    }

    val Message: ImageVector by lazy {
        strokeIcon("Message") {
            strokePath("M20 14a2 2 0 0 1-2 2H8l-4 4V6a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v8Z")
            strokePath("M8.5 9.5h7M8.5 12.5h4")
        }
    }

    val Bell: ImageVector by lazy {
        strokeIcon("Bell") {
            strokePath("M6 8a6 6 0 1 1 12 0c0 7 3 8 3 8H3s3-1 3-8Z")
            strokePath("M10 19a2 2 0 0 0 4 0")
        }
    }

    val Camera: ImageVector by lazy {
        strokeIcon("Camera") {
            strokePath("M4 8a2 2 0 0 1 2-2h2l1.5-2h5L16 6h2a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V8Z")
            strokePath("M12 16a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7Z")
        }
    }

    val Gallery: ImageVector by lazy {
        strokeIcon("Gallery") {
            strokePath("M4 6a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6Z")
            strokePath("M8.5 10a1.5 1.5 0 1 0 0-3 1.5 1.5 0 0 0 0 3Z")
            strokePath("M20 15l-4.5-4.5L6 20")
        }
    }

    val Calendar: ImageVector by lazy {
        strokeIcon("Calendar") {
            strokePath("M5 6h14a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2Z")
            strokePath("M8 3v4M16 3v4M3 10.5h18")
        }
    }

    val Clock: ImageVector by lazy {
        strokeIcon("Clock") {
            strokePath("M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18Z")
            strokePath("M12 7v5l3.5 2")
        }
    }

    val Edit: ImageVector by lazy {
        strokeIcon("Edit") {
            strokePath("M16.5 3.5a2.12 2.12 0 0 1 3 3L8 18l-4 1 1-4L16.5 3.5Z")
        }
    }

    val Trash: ImageVector by lazy {
        strokeIcon("Trash") {
            strokePath("M4 7h16M9 7V5a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2")
            strokePath("M6 7l1 12a2 2 0 0 0 2 2h6a2 2 0 0 0 2-2l1-12")
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("Close") {
            strokePath("M18 6L6 18M6 6l12 12")
        }
    }

    val Check: ImageVector by lazy {
        strokeIcon("Check") {
            strokePath("M5 12.5l4.5 4.5L19 7.5")
        }
    }

    val Lock: ImageVector by lazy {
        strokeIcon("Lock") {
            strokePath("M6 11h12a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2Z")
            strokePath("M8 11V8a4 4 0 1 1 8 0v3")
        }
    }

    val Fingerprint: ImageVector by lazy {
        strokeIcon("Fingerprint") {
            strokePath("M12 11v4M9 11a3 3 0 0 1 6 0v3")
            strokePath("M6.5 10.5a5.5 5.5 0 0 1 11 0c0 4-.5 6-2 8")
            strokePath("M4.5 14c-.3-1.2-.5-2.3-.5-3.5a8 8 0 0 1 16 0")
            strokePath("M8.5 19c1.2-1.5 1.5-3 1.5-5")
        }
    }

    val Shield: ImageVector by lazy {
        strokeIcon("Shield") {
            strokePath("M12 3l7 3v5c0 5-3.2 8.7-7 10-3.8-1.3-7-5-7-10V6l7-3Z")
            strokePath("M9.5 12l1.8 1.8 3.7-3.8")
        }
    }

    val Backup: ImageVector by lazy {
        strokeIcon("Backup") {
            strokePath("M12 4v11M8 11l4 4 4-4")
            strokePath("M4 17v1a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-1")
        }
    }

    val Restore: ImageVector by lazy {
        strokeIcon("Restore") {
            strokePath("M12 16V5M8 9l4-4 4 4")
            strokePath("M4 17v1a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-1")
        }
    }

    val Globe: ImageVector by lazy {
        strokeIcon("Globe") {
            strokePath("M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18Z")
            strokePath("M3 12h18")
            strokePath("M12 3c2.5 2.7 4 5.8 4 9s-1.5 6.3-4 9c-2.5-2.7-4-5.8-4-9s1.5-6.3 4-9Z")
        }
    }

    val Moon: ImageVector by lazy {
        strokeIcon("Moon") {
            strokePath("M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5Z")
        }
    }

    val Backspace: ImageVector by lazy {
        strokeIcon("Backspace") {
            strokePath("M20 6H9l-6 6 6 6h11a1 1 0 0 0 1-1V7a1 1 0 0 0-1-1Z")
            strokePath("M16 9.5l-5 5M11 9.5l5 5")
        }
    }

    val Receipt: ImageVector by lazy {
        strokeIcon("Receipt") {
            strokePath("M6 3h12v18l-3-2-3 2-3-2-3 2V3Z")
            strokePath("M9 8h6M9 12h6M9 16h3")
        }
    }

    val EyeOff: ImageVector by lazy {
        strokeIcon("EyeOff") {
            strokePath("M3 3l18 18")
            strokePath("M10.6 10.6a2 2 0 0 0 2.8 2.8")
            strokePath("M9.9 5.2A9.8 9.8 0 0 1 12 5c6 0 9.5 7 9.5 7a16.5 16.5 0 0 1-3.1 4.2")
            strokePath("M6.6 6.6A16.5 16.5 0 0 0 2.5 12s3.5 7 9.5 7a9.7 9.7 0 0 0 4.5-1.1")
        }
    }

    val ArrowUpRight: ImageVector by lazy {
        strokeIcon("ArrowUpRight") {
            strokePath("M7 17L17 7M8 7h9v9")
        }
    }

    val ArrowDownLeft: ImageVector by lazy {
        strokeIcon("ArrowDownLeft") {
            strokePath("M17 7L7 17M16 17H7V8")
        }
    }

    val Download: ImageVector by lazy {
        strokeIcon("Download") {
            strokePath("M12 4v11M8 11l4 4 4-4")
            strokePath("M5 19h14")
        }
    }

    val Info: ImageVector by lazy {
        strokeIcon("Info") {
            strokePath("M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18Z")
            strokePath("M12 11v5M12 8h.01")
        }
    }
}
