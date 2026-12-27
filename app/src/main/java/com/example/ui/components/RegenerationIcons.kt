package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Unified geometric line icon system for REGENERATION.
 * Consistent 24x24 viewport, uniform 1.75dp stroke weight, crisp angular/beveled geometry,
 * and clean miter/round joins for a metallic precision instrument aesthetic.
 */
object RegenerationIcons {
    private const val STROKE = 1.75f
    private val FILL_NONE: SolidColor? = null
    private val INK = SolidColor(Color.White)

    private inline fun geoIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = "Regen.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

    private fun ImageVector.Builder.strokePath(
        strokeWidth: Float = STROKE,
        block: PathBuilder.() -> Unit
    ) {
        path(
            fill = FILL_NONE,
            stroke = INK,
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }

    /** Architectural geometric house with inner chamber slit. */
    val Home: ImageVector by lazy {
        geoIcon("Home") {
            strokePath {
                moveTo(3.5f, 10.75f)
                lineTo(12f, 3.75f)
                lineTo(20.5f, 10.75f)
            }
            strokePath {
                moveTo(5.75f, 9.2f)
                lineTo(5.75f, 19.25f)
                lineTo(9.75f, 19.25f)
                lineTo(9.75f, 14f)
                lineTo(14.25f, 14f)
                lineTo(14.25f, 19.25f)
                lineTo(18.25f, 19.25f)
                lineTo(18.25f, 9.2f)
            }
        }
    }

    /** Precision octagonal chronometer dial with twin needles and top crown. */
    val FocusTimer: ImageVector by lazy {
        geoIcon("FocusTimer") {
            strokePath {
                moveTo(9.25f, 2.75f)
                lineTo(14.75f, 2.75f)
                moveTo(12f, 2.75f)
                lineTo(12f, 5.2f)
            }
            strokePath {
                moveTo(8.5f, 5.5f)
                lineTo(15.5f, 5.5f)
                lineTo(19.5f, 9.5f)
                lineTo(19.5f, 16.5f)
                lineTo(15.5f, 20.5f)
                lineTo(8.5f, 20.5f)
                lineTo(4.5f, 16.5f)
                lineTo(4.5f, 9.5f)
                close()
            }
            strokePath {
                moveTo(12f, 9.25f)
                lineTo(12f, 13.1f)
                lineTo(14.9f, 14.8f)
            }
        }
    }

    /** Faceted tactical shield with inner central spine. */
    val BlockShield: ImageVector by lazy {
        geoIcon("BlockShield") {
            strokePath {
                moveTo(12f, 3.25f)
                lineTo(19.25f, 6f)
                lineTo(19.25f, 11.75f)
                curveTo(19.25f, 16.25f, 16.05f, 19.4f, 12f, 21f)
                curveTo(7.95f, 19.4f, 4.75f, 16.25f, 4.75f, 11.75f)
                lineTo(4.75f, 6f)
                close()
            }
            strokePath(strokeWidth = 1.5f) {
                moveTo(12f, 7.6f)
                lineTo(12f, 16.4f)
                moveTo(8.75f, 10.6f)
                lineTo(12f, 8.2f)
                lineTo(15.25f, 10.6f)
            }
        }
    }

    /** Chamfered twin-leaf codex representing focused academic study. */
    val Study: ImageVector by lazy {
        geoIcon("Study") {
            strokePath {
                moveTo(3.5f, 6.25f)
                lineTo(9.2f, 6.25f)
                curveTo(10.8f, 6.25f, 12f, 7.25f, 12f, 8.7f)
                lineTo(12f, 19.25f)
                curveTo(11.1f, 18.1f, 9.8f, 17.5f, 8.3f, 17.5f)
                lineTo(3.5f, 17.5f)
                close()
            }
            strokePath {
                moveTo(20.5f, 6.25f)
                lineTo(14.8f, 6.25f)
                curveTo(13.2f, 6.25f, 12f, 7.25f, 12f, 8.7f)
                lineTo(12f, 19.25f)
                curveTo(12.9f, 18.1f, 14.2f, 17.5f, 15.7f, 17.5f)
                lineTo(20.5f, 17.5f)
                close()
            }
        }
    }

    /** Four chamfered precision grid modules. */
    val More: ImageVector by lazy {
        geoIcon("More") {
            strokePath {
                moveTo(4.5f, 4.5f); lineTo(10f, 4.5f); lineTo(10f, 10f); lineTo(4.5f, 10f); close()
                moveTo(14f, 4.5f); lineTo(19.5f, 4.5f); lineTo(19.5f, 10f); lineTo(14f, 10f); close()
                moveTo(4.5f, 14f); lineTo(10f, 14f); lineTo(10f, 19.5f); lineTo(4.5f, 19.5f); close()
                moveTo(16.75f, 14f); lineTo(19.5f, 16.75f); lineTo(16.75f, 19.5f); lineTo(14f, 16.75f); close()
            }
        }
    }

    /** Precision hexagonal calibration gear. */
    val Settings: ImageVector by lazy {
        geoIcon("Settings") {
            strokePath {
                moveTo(12f, 3.25f)
                lineTo(19.5f, 7.5f)
                lineTo(19.5f, 16.5f)
                lineTo(12f, 20.75f)
                lineTo(4.5f, 16.5f)
                lineTo(4.5f, 7.5f)
                close()
            }
            strokePath {
                moveTo(12f, 8.75f)
                lineTo(14.8f, 10.35f)
                lineTo(14.8f, 13.65f)
                lineTo(12f, 15.25f)
                lineTo(9.2f, 13.65f)
                lineTo(9.2f, 10.35f)
                close()
            }
        }
    }

    /** Armored vault padlock for Deep Lock & security barriers. */
    val DeepLock: ImageVector by lazy {
        geoIcon("DeepLock") {
            strokePath {
                moveTo(8f, 10f)
                lineTo(8f, 7.25f)
                curveTo(8f, 4.9f, 9.75f, 3.25f, 12f, 3.25f)
                curveTo(14.25f, 3.25f, 16f, 4.9f, 16f, 7.25f)
                lineTo(16f, 10f)
            }
            strokePath {
                moveTo(6.75f, 10f)
                lineTo(17.25f, 10f)
                lineTo(19f, 11.75f)
                lineTo(19f, 19f)
                lineTo(17.25f, 20.75f)
                lineTo(6.75f, 20.75f)
                lineTo(5f, 19f)
                lineTo(5f, 11.75f)
                close()
            }
            strokePath {
                moveTo(12f, 14f)
                lineTo(12f, 16.75f)
            }
        }
    }

    /** Crisp geometric telemetry bar + rising trendline. */
    val Analytics: ImageVector by lazy {
        geoIcon("Analytics") {
            strokePath {
                moveTo(4f, 19.75f)
                lineTo(20f, 19.75f)
            }
            strokePath {
                moveTo(6.5f, 19.75f); lineTo(6.5f, 13.75f)
                moveTo(12f, 19.75f); lineTo(12f, 10.25f)
                moveTo(17.5f, 19.75f); lineTo(17.5f, 6.75f)
            }
            strokePath(strokeWidth = 1.4f) {
                moveTo(6f, 10.5f)
                lineTo(11.5f, 7.25f)
                lineTo(17.5f, 4f)
            }
        }
    }

    /** Geometric screen-time frame with corner telemetry ticks. */
    val ScreenTime: ImageVector by lazy {
        geoIcon("ScreenTime") {
            strokePath {
                moveTo(7f, 3.25f); lineTo(17f, 3.25f); lineTo(18f, 4.25f)
                lineTo(18f, 19.75f); lineTo(17f, 20.75f); lineTo(7f, 20.75f)
                lineTo(6f, 19.75f); lineTo(6f, 4.25f); close()
            }
            strokePath {
                moveTo(12f, 8f); lineTo(12f, 12f); lineTo(14.5f, 13.5f)
                moveTo(10.25f, 17.75f); lineTo(13.75f, 17.75f)
            }
        }
    }

    /** Precision diamond check badge for habits & daily execution. */
    val Habits: ImageVector by lazy {
        geoIcon("Habits") {
            strokePath {
                moveTo(12f, 3.25f)
                lineTo(20.75f, 12f)
                lineTo(12f, 20.75f)
                lineTo(3.25f, 12f)
                close()
            }
            strokePath {
                moveTo(8.4f, 12.2f)
                lineTo(10.9f, 14.7f)
                lineTo(15.75f, 9.6f)
            }
        }
    }

    /** Geometric angular crest star for achievements & streaks. */
    val Achievement: ImageVector by lazy {
        geoIcon("Achievement") {
            strokePath {
                moveTo(12f, 3f)
                lineTo(14.4f, 9.2f)
                lineTo(20.8f, 9.8f)
                lineTo(15.9f, 14f)
                lineTo(17.4f, 20.5f)
                lineTo(12f, 17.1f)
                lineTo(6.6f, 20.5f)
                lineTo(8.1f, 14f)
                lineTo(3.2f, 9.8f)
                lineTo(9.6f, 9.2f)
                close()
            }
        }
    }

    /** Sharp geometric flame chevron for daily streak counter. */
    val Streak: ImageVector by lazy {
        geoIcon("Streak") {
            strokePath {
                moveTo(12f, 3.25f)
                lineTo(17.5f, 11f)
                curveTo(18.5f, 12.8f, 18.25f, 16.5f, 15.6f, 18.75f)
                curveTo(14.1f, 20f, 13.1f, 20.5f, 12f, 20.5f)
                curveTo(10.9f, 20.5f, 9.9f, 20f, 8.4f, 18.75f)
                curveTo(5.75f, 16.5f, 5.5f, 12.8f, 6.5f, 11f)
                close()
            }
            strokePath(strokeWidth = 1.45f) {
                moveTo(12f, 10.5f)
                lineTo(14.1f, 14.1f)
                curveTo(14.2f, 15.9f, 13.2f, 17f, 12f, 17.2f)
                curveTo(10.8f, 17f, 9.8f, 15.9f, 9.9f, 14.1f)
                close()
            }
        }
    }

    /** Physics geometric orbital nucleus. */
    val Physics: ImageVector by lazy {
        geoIcon("Physics") {
            strokePath {
                moveTo(4.25f, 12f)
                curveTo(4.25f, 8.2f, 7.7f, 6.2f, 12f, 6.2f)
                curveTo(16.3f, 6.2f, 19.75f, 8.2f, 19.75f, 12f)
                curveTo(19.75f, 15.8f, 16.3f, 17.8f, 12f, 17.8f)
                curveTo(7.7f, 17.8f, 4.25f, 15.8f, 4.25f, 12f)
                close()
            }
            strokePath {
                moveTo(8f, 4.5f); lineTo(16f, 19.5f)
                moveTo(16f, 4.5f); lineTo(8f, 19.5f)
            }
        }
    }

    /** Chemistry hexagonal benzene ring with precision bonds. */
    val Chemistry: ImageVector by lazy {
        geoIcon("Chemistry") {
            strokePath {
                moveTo(12f, 3.5f)
                lineTo(19f, 7.5f)
                lineTo(19f, 16.5f)
                lineTo(12f, 20.5f)
                lineTo(5f, 16.5f)
                lineTo(5f, 7.5f)
                close()
            }
            strokePath(strokeWidth = 1.4f) {
                moveTo(12f, 6.6f); lineTo(16.3f, 9.1f)
                moveTo(16.3f, 14.9f); lineTo(12f, 17.4f)
                moveTo(7.7f, 14.9f); lineTo(7.7f, 9.1f)
            }
        }
    }

    /** Botany geometric angular leaf with central vein. */
    val Botany: ImageVector by lazy {
        geoIcon("Botany") {
            strokePath {
                moveTo(5.25f, 18.75f)
                lineTo(5.25f, 12.25f)
                curveTo(5.25f, 6.8f, 10.2f, 3.75f, 18.75f, 4.25f)
                curveTo(19.25f, 12.8f, 16.2f, 18.75f, 10.75f, 18.75f)
                close()
            }
            strokePath(strokeWidth = 1.45f) {
                moveTo(5.25f, 18.75f)
                lineTo(14.5f, 9.25f)
            }
        }
    }

    /** Zoology geometric double-helix DNA segment. */
    val Zoology: ImageVector by lazy {
        geoIcon("Zoology") {
            strokePath {
                moveTo(7f, 4f)
                curveTo(7f, 9.5f, 17f, 9.5f, 17f, 15f)
                curveTo(17f, 17.6f, 16.2f, 19.2f, 15.5f, 20f)
            }
            strokePath {
                moveTo(17f, 4f)
                curveTo(17f, 9.5f, 7f, 9.5f, 7f, 15f)
                curveTo(7f, 17.6f, 7.8f, 19.2f, 8.5f, 20f)
            }
            strokePath(strokeWidth = 1.4f) {
                moveTo(8.5f, 7f); lineTo(15.5f, 7f)
                moveTo(9.5f, 12f); lineTo(14.5f, 12f)
                moveTo(8.5f, 17f); lineTo(15.5f, 17f)
            }
        }
    }

    /** Geometric detox hourglass / cleared signal mark. */
    val Detox: ImageVector by lazy {
        geoIcon("Detox") {
            strokePath {
                moveTo(6.5f, 4f); lineTo(17.5f, 4f)
                moveTo(6.5f, 20f); lineTo(17.5f, 20f)
                moveTo(7.5f, 4f); lineTo(16.5f, 20f)
                moveTo(16.5f, 4f); lineTo(7.5f, 20f)
            }
        }
    }

    /** Sharp four-point geometric star spark representing AI Coach. */
    val AiCoach: ImageVector by lazy {
        geoIcon("AiCoach") {
            strokePath {
                moveTo(12f, 3.25f)
                lineTo(14.1f, 9.9f)
                lineTo(20.75f, 12f)
                lineTo(14.1f, 14.1f)
                lineTo(12f, 20.75f)
                lineTo(9.9f, 14.1f)
                lineTo(3.25f, 12f)
                lineTo(9.9f, 9.9f)
                close()
            }
        }
    }

    /** Geometric angular refresh cycle arrows. */
    val Refresh: ImageVector by lazy {
        geoIcon("Refresh") {
            strokePath {
                moveTo(19f, 9.5f)
                lineTo(16.5f, 5.75f)
                lineTo(8.25f, 5.75f)
                lineTo(5f, 10.5f)
                moveTo(19f, 5.5f)
                lineTo(19f, 9.5f)
                lineTo(15f, 9.5f)
            }
            strokePath {
                moveTo(5f, 14.5f)
                lineTo(7.5f, 18.25f)
                lineTo(15.75f, 18.25f)
                lineTo(19f, 13.5f)
                moveTo(5f, 18.5f)
                lineTo(5f, 14.5f)
                lineTo(9f, 14.5f)
            }
        }
    }
}
