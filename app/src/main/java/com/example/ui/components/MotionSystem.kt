package com.example.ui.components

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.DangerRed
import com.example.ui.theme.LocalEditionTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ProductivityGreen
import com.example.ui.theme.TurquoiseAccent
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Global Refined Executive motion configuration provided via CompositionLocal.
 * Automatically honors Android's system animator scale, Profile's Reduce Motion toggle,
 * foreground lifecycle state (pausing background loops to save battery), and active Focus quiet mode.
 */
@Immutable
data class MotionSettings(
    val reduceMotion: Boolean = false,
    val isLifecycleActive: Boolean = true,
    val hapticsEnabled: Boolean = true
) {
    /** True when ambient/looping effects should run smoothly. */
    val shouldRunAmbientLoops: Boolean
        get() = !reduceMotion && isLifecycleActive
}

val LocalMotionSettings = compositionLocalOf { MotionSettings() }

/**
 * Reads Android's system "Remove animations" setting (ANIMATOR_DURATION_SCALE == 0f).
 */
fun isSystemReduceMotionEnabled(context: Context): Boolean {
    return runCatching {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        scale <= 0f
    }.getOrDefault(false)
}

@Composable
fun ProvideMotionSettings(
    userReduceMotion: Boolean,
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isStarted by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    var systemReduceMotion by remember { mutableStateOf(isSystemReduceMotionEnabled(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> {
                    isStarted = true
                    systemReduceMotion = isSystemReduceMotionEnabled(context)
                }
                Lifecycle.Event.ON_STOP -> {
                    isStarted = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val settings = remember(userReduceMotion, systemReduceMotion, isStarted, hapticsEnabled) {
        MotionSettings(
            reduceMotion = userReduceMotion || systemReduceMotion,
            isLifecycleActive = isStarted,
            hapticsEnabled = hapticsEnabled
        )
    }

    CompositionLocalProvider(LocalMotionSettings provides settings, content = content)
}

/**
 * Fires gentle tactile feedback for milestones (mastery, focus completion, lock activation)
 * when haptics are enabled.
 */
fun triggerMilestoneHaptic(
    haptic: HapticFeedback,
    settings: MotionSettings,
    strong: Boolean = false
) {
    if (!settings.hapticsEnabled) return
    haptic.performHapticFeedback(
        if (strong) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
    )
}

/**
 * Session-scoped memory of already-revealed keys so LazyColumn cards play their
 * staggered entrance ONCE per session and NEVER replay on scroll back.
 */
object MotionRevealRegistry {
    private val revealedKeys = HashSet<String>()

    fun isRevealed(key: String): Boolean = revealedKeys.contains(key)
    fun markRevealed(key: String) {
        revealedKeys.add(key)
    }
}

/**
 * Refined Executive staggered entrance container (fade + gentle 12dp upward glide).
 * Plays once per [revealKey] per session; renders immediately under Reduce Motion.
 */
@Composable
fun StaggeredReveal(
    revealKey: String,
    index: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val motion = LocalMotionSettings.current
    val alreadyShown = remember(revealKey) { MotionRevealRegistry.isRevealed(revealKey) }
    var visible by remember(revealKey) {
        mutableStateOf(motion.reduceMotion || alreadyShown)
    }

    LaunchedEffect(revealKey, motion.reduceMotion) {
        if (!visible) {
            if (!motion.reduceMotion) {
                delay((index.coerceAtMost(7) * 42L))
            }
            visible = true
            MotionRevealRegistry.markRevealed(revealKey)
        }
    }

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (motion.reduceMotion) tween(0) else tween(320, easing = FastOutSlowInEasing),
        label = "stagger_alpha_$revealKey"
    )
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 18f,
        animationSpec = if (motion.reduceMotion) tween(0) else spring(
            dampingRatio = 0.86f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "stagger_y_$revealKey"
    )

    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha
            translationY = if (motion.reduceMotion) 0f else offsetY
        }
    ) {
        content()
    }
}

/**
 * Tactile press-scale modifier (subtle 0.978x scale-down on press) combined with
 * Material ripple feedback. Automatically becomes no-op scale under Reduce Motion.
 */
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.978f
): Modifier = composed {
    val motion = LocalMotionSettings.current
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !motion.reduceMotion) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Convenience clickable modifier with subtle Refined Executive press scale + Material ripple.
 */
fun Modifier.tactileClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.982f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    this
        .pressScale(interactionSource = interactionSource, pressedScale = pressedScale)
        .clickable(
            interactionSource = interactionSource,
            indication = androidx.compose.material3.ripple(),
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Smoothly animated integer counter (zero layout jitter using monospace tabular numerals).
 * Immediately displays [targetValue] under Reduce Motion.
 */
@Composable
fun AnimatedIntCounter(
    targetValue: Int,
    formatter: (Int) -> String = { it.toString() },
    style: TextStyle = MaterialTheme.typography.titleLarge,
    fontFamily: FontFamily = MonoFontFamily,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    color: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionSettings.current
    val displayValue by animateIntAsState(
        targetValue = targetValue,
        animationSpec = if (motion.reduceMotion) tween(0) else tween(520, easing = FastOutSlowInEasing),
        label = "animated_int_counter"
    )
    Text(
        text = formatter(if (motion.reduceMotion) targetValue else displayValue),
        style = style,
        fontFamily = fontFamily,
        fontSize = fontSize,
        fontWeight = fontWeight,
        color = color,
        maxLines = 1,
        modifier = modifier
    )
}

/**
 * Smoothly animated horizontal progress bar that fills cleanly from its previous value
 * without layout shift.
 */
@Composable
fun AnimatedLinearProgressBar(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 5.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest
) {
    val motion = LocalMotionSettings.current
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (motion.reduceMotion) tween(0) else tween(520, easing = FastOutSlowInEasing),
        label = "animated_linear_progress"
    )
    val animatedColor by animateColorAsState(
        targetValue = color,
        animationSpec = if (motion.reduceMotion) tween(0) else tween(320),
        label = "animated_progress_color"
    )
    LinearProgressIndicator(
        progress = { animatedProgress },
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        color = animatedColor,
        trackColor = trackColor,
        strokeCap = StrokeCap.Round
    )
}

/**
 * Smooth sliding countdown text transition for Focus Mode (subtle vertical crossfade).
 */
@Composable
fun AnimatedCountdownText(
    timeText: String,
    fontSize: TextUnit,
    color: Color,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionSettings.current
    if (motion.reduceMotion) {
        Text(
            text = timeText,
            fontFamily = MonoFontFamily,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = modifier
        )
    } else {
        AnimatedContent(
            targetState = timeText,
            transitionSpec = {
                (fadeIn(tween(180)) + slideInVertically(tween(180)) { -it / 8 }) togetherWith
                    (fadeOut(tween(140)) + slideOutVertically(tween(140)) { it / 8 })
            },
            label = "countdown_digit_morph",
            modifier = modifier
        ) { current ->
            Text(
                text = current,
                fontFamily = MonoFontFamily,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
    }
}

/**
 * One-shot gentle radial particle burst for Focus completion or NEET chapter mastery.
 * Runs cleanly for ~1.25s and stops automatically (zero continuous loop overhead).
 */
@Composable
fun CelebrationParticleBurst(
    triggerKey: Int,
    primaryColor: Color = LocalEditionTheme.current.secondaryAccent,
    secondaryColor: Color = LocalEditionTheme.current.bevelHighlightColor ?: LocalEditionTheme.current.primaryAccent,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionSettings.current
    if (triggerKey <= 0 || motion.reduceMotion) return

    var progress by remember(triggerKey) { mutableFloatStateOf(0f) }
    var active by remember(triggerKey) { mutableStateOf(true) }

    LaunchedEffect(triggerKey) {
        active = true
        progress = 0f
        val startMs = System.currentTimeMillis()
        val durationMs = 1250L
        while (true) {
            val elapsed = System.currentTimeMillis() - startMs
            val t = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            progress = t
            if (t >= 1f) break
            delay(16L)
        }
        active = false
    }

    if (!active) return

    val particleCount = 16
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxRadius = size.minDimension * 0.48f
        val eased = 1f - (1f - progress) * (1f - progress)
        val alpha = (1f - progress).coerceIn(0f, 1f)

        // Expanding soft confirmation ring
        drawCircle(
            color = primaryColor.copy(alpha = alpha * 0.35f),
            radius = maxRadius * (0.38f + 0.62f * eased),
            center = Offset(cx, cy),
            style = Stroke(width = 2.5.dp.toPx() * (1f - progress * 0.6f))
        )

        // Subtle radial particles
        for (i in 0 until particleCount) {
            val angle = (2.0 * PI * i / particleCount) + (if (i % 2 == 0) 0.12 else -0.08)
            val distFactor = if (i % 2 == 0) 1.0f else 0.76f
            val r = maxRadius * (0.28f + 0.72f * eased * distFactor)
            val px = cx + (cos(angle) * r).toFloat()
            val py = cy + (sin(angle) * r).toFloat()
            val color = when (i % 3) {
                0 -> primaryColor
                1 -> secondaryColor
                else -> TurquoiseAccent
            }
            val dotRadius = (if (i % 2 == 0) 3.2.dp.toPx() else 2.2.dp.toPx()) * (1f - progress * 0.45f)
            drawCircle(
                color = color.copy(alpha = alpha * 0.85f),
                radius = dotRadius.coerceAtLeast(0.5f),
                center = Offset(px, py)
            )
        }
    }
}

/**
 * Decisive lock-closing seal emblem used when Deep Lock activates or on BlockShieldActivity.
 */
@Composable
fun AnimatedLockSealIcon(
    locked: Boolean,
    accentColor: Color = DangerRed,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionSettings.current
    var sealed by remember(locked) { mutableStateOf(motion.reduceMotion) }

    LaunchedEffect(locked, motion.reduceMotion) {
        if (locked && !motion.reduceMotion) {
            sealed = false
            delay(40L)
            sealed = true
        } else {
            sealed = locked
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (sealed) 1f else 1.24f,
        animationSpec = if (motion.reduceMotion) tween(0) else spring(
            dampingRatio = 0.58f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "lock_seal_scale"
    )
    val ringAlpha by animateFloatAsState(
        targetValue = if (sealed) 0.55f else 0.95f,
        animationSpec = if (motion.reduceMotion) tween(0) else tween(420),
        label = "lock_seal_ring_alpha"
    )

    val pulse = if (locked && motion.shouldRunAmbientLoops) {
        val transition = rememberInfiniteTransition(label = "strict_lock_pulse")
        val v by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "strict_lock_pulse_val"
        )
        v
    } else 0f

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = (this.size.minDimension / 2f) * (0.86f + 0.12f * pulse)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.16f + 0.14f * pulse),
                        Color.Transparent
                    ),
                    center = center,
                    radius = r
                ),
                radius = r,
                center = center
            )
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = accentColor.copy(alpha = 0.18f),
            border = BorderStroke(1.2.dp, accentColor.copy(alpha = ringAlpha)),
            modifier = Modifier
                .size(size - 6.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Lock Seal",
                    tint = accentColor,
                    modifier = Modifier.size(size * 0.46f)
                )
            }
        }
    }
}

/**
 * Midnight-blue shimmer loading skeleton card (replaces abrupt loading spinners).
 * Displays a crisp static surface when Reduce Motion is enabled.
 */
@Composable
fun MidnightShimmerCard(
    height: Dp = 112.dp,
    modifier: Modifier = Modifier
) {
    val edition = LocalEditionTheme.current
    val motion = LocalMotionSettings.current
    val shimmerShift = if (motion.shouldRunAmbientLoops) {
        val transition = rememberInfiniteTransition(label = "shimmer_transition")
        val v by transition.animateFloat(
            initialValue = -0.5f,
            targetValue = 1.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(1450, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "shimmer_shift"
        )
        v
    } else 0.5f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        shape = MaterialTheme.shapes.large,
        color = edition.cardTop.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, edition.gunmetalBorder.copy(alpha = 0.78f))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (motion.shouldRunAmbientLoops) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val startX = size.width * shimmerShift
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                edition.primaryAccent.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            start = Offset(startX - size.width * 0.4f, 0f),
                            end = Offset(startX + size.width * 0.4f, size.height)
                        )
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.38f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(edition.metallicSurface)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .height(18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(edition.cardElevatedTop)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(edition.metallicSurface.copy(alpha = 0.7f))
                )
            }
        }
    }
}

/**
 * Polished midnight-blue animated feedback banner for SnackbarHost (success, warning, error).
 */
@Composable
fun RegenerationFeedbackSnackbar(
    data: SnackbarData,
    modifier: Modifier = Modifier
) {
    val edition = LocalEditionTheme.current
    val msg = data.visuals.message
    val lower = msg.lowercase()
    val caution = edition.bevelHighlightColor ?: edition.tertiaryAccent
    val (accent, icon) = when {
        lower.contains("error") || lower.contains("failed") || lower.contains("override") || lower.contains("abandoned") ->
            edition.dangerAccent to Icons.Filled.ErrorOutline
        lower.contains("warning") || lower.contains("permission") || lower.contains("required") || lower.contains("strict") ->
            caution to Icons.Filled.WarningAmber
        lower.contains("saved") || lower.contains("completed") || lower.contains("mastered") ||
            lower.contains("synced") || lower.contains("engaged") || lower.contains("started") ||
            lower.contains("updated") || lower.contains("logged") ->
            edition.secondaryAccent to Icons.Filled.CheckCircle
        else -> edition.primaryAccent to Icons.Filled.Info
    }

    val motion = LocalMotionSettings.current
    var entered by remember(data) { mutableStateOf(motion.reduceMotion) }
    LaunchedEffect(data) { entered = true }

    AnimatedVisibility(
        visible = entered,
        enter = if (motion.reduceMotion) fadeIn(tween(0)) else fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.96f),
        exit = fadeOut(tween(150)),
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Surface(
            color = edition.cardElevatedTop.copy(alpha = 0.97f),
            shape = RoundedCornerShape(if (edition.isImperialArmorBackdrop) 10.dp else 14.dp),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.56f)),
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = accent.copy(alpha = 0.16f),
                    shape = CircleShape,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = "Status notification",
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
