package com.yanhuozhang.offline.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yanhuozhang.offline.core.DefaultCategories
import com.yanhuozhang.offline.data.CategoryEntity
import com.yanhuozhang.offline.ui.theme.moneyColors
import com.yanhuozhang.offline.ui.theme.yanHuoColors
import kotlinx.coroutines.delay
import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

internal object YanHuoDimens {
    val ScreenPadding = 16.dp
    val PanelRadius = 16.dp
    val ItemRadius = 12.dp
}

// ---------------------------------------------------------------------------
// 颜色工具
// ---------------------------------------------------------------------------

internal fun Color.lightenPastel(amount: Float): Color = lerp(this, Color.White, amount)

internal fun Color.darkenPastel(amount: Float): Color = lerp(this, Color.Black, amount)

@Composable
internal fun Color.pastelContainer(light: Float = 0.84f, dark: Float = 0.74f): Color =
    if (isSystemInDarkTheme()) darkenPastel(dark) else lightenPastel(light)

@Composable
internal fun Color.onSurfaceReadable(): Color =
    if (isSystemInDarkTheme()) lightenPastel(0.24f) else darkenPastel(0.08f)

internal fun parseHexColorOrNull(hex: String?): Color? {
    val cleaned = hex?.removePrefix("#")?.removePrefix("0x") ?: return null
    val normalized = when (cleaned.length) {
        6 -> "FF$cleaned"
        8 -> cleaned
        else -> return null
    }
    return normalized.toLongOrNull(radix = 16)?.let { value -> Color(value.toInt()) }
}

// ---------------------------------------------------------------------------
// 分类身份：12.dp 圆角柔和彩底 + 高饱和同色系矢量图标（CategoryVisuals）
// ---------------------------------------------------------------------------

@Immutable
internal data class CategoryStyle(
    val color: Color,
    val emoji: String,
    val icon: ImageVector,
)

internal fun categoryVectorIcon(name: String?): ImageVector = CategoryVisuals.iconFor(name)

internal fun categoryStyleOf(category: CategoryEntity?): CategoryStyle {
    val visual = CategoryVisuals.resolve(
        name = category?.name,
        colorHex = category?.colorHex,
        darkTheme = false,
    )
    return CategoryStyle(
        color = visual.iconColor,
        emoji = category?.emoji?.takeIf { value -> value.isNotBlank() }
            ?: if (category == null) "❔" else DefaultCategories.FALLBACK_EMOJI,
        icon = visual.icon,
    )
}

/**
 * 彩色语义分类图标框：12.dp 圆角柔和彩底 + 高饱和同色系矢量图标；
 * 选中态（selected / inverted）采用同色系彩底加深 + 1.5.dp 同色边框 + 轻微弹性缩放。
 */
@Composable
internal fun CategoryAvatar(
    category: CategoryEntity?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    inverted: Boolean = false,
    accentDotColor: Color? = null,
    dimmed: Boolean = false,
) {
    val visual = CategoryVisuals.of(category)
    val scale by animateFloatAsState(
        targetValue = if (inverted) 1.05f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "categoryAvatarScale",
    )
    val containerColor = when {
        inverted -> visual.selectedContainerColor
        dimmed -> visual.containerColor.copy(alpha = 0.45f)
        else -> visual.containerColor
    }
    val iconColor = when {
        dimmed -> visual.iconColor.copy(alpha = 0.45f)
        accentDotColor != null -> accentDotColor
        else -> visual.iconColor
    }
    val border = if (inverted) BorderStroke(1.5.dp, visual.iconColor) else null

    Surface(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = border,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = visual.icon,
                contentDescription = category?.name,
                modifier = Modifier.size(size * 0.50f),
                tint = iconColor,
            )
        }
    }
}

/** 极简进度条，用于统计与月度分析。 */
@Composable
internal fun CategoryProgressBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 5.dp,
) {
    val animatedFraction by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "categoryProgress",
    )
    Box(
        modifier = modifier
            .height(height)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animatedFraction)
                .height(height)
                .clip(CircleShape)
                .background(color),
        )
    }
}

// ---------------------------------------------------------------------------
// 金额
// ---------------------------------------------------------------------------

private val amountFormat: DecimalFormat
    get() = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.CHINA))

internal fun formatAmountDigits(cents: Long): String =
    amountFormat.format(BigDecimal(cents).movePointLeft(2).abs())

fun formatMoney(cents: Long): String =
    (if (cents < 0) "-" else "") + "¥" + formatAmountDigits(cents)

/**
 * 现代金融主次字号分离金额组件：
 * - 全局强制等宽数字 `fontFeatureSettings = "tnum"`
 * - 正负号与 ¥ 符号：62% 主字号（SemiBold）
 * - 整数部分：100% 主字号（Bold）
 * - 小数部分（.00）：72% 主字号（Medium）
 */
@Composable
internal fun FormattedAmountText(
    cents: Long,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = Color.Unspecified,
    showPlusSign: Boolean = false,
    symbolScale: Float = 0.62f,
    decimalScale: Float = 0.72f,
    maxLines: Int = 1,
) {
    val sign = when {
        cents < 0 -> "-"
        showPlusSign && cents > 0 -> "+"
        else -> ""
    }
    val digits = formatAmountDigits(cents)
    val dotIndex = digits.indexOf('.')
    val integerPart = if (dotIndex >= 0) digits.substring(0, dotIndex) else digits
    val decimalPart = if (dotIndex >= 0) digits.substring(dotIndex) else ""

    val tabularStyle = style.copy(fontFeatureSettings = "tnum")
    val text = buildAnnotatedString {
        if (sign.isNotEmpty() || true) {
            withStyle(
                SpanStyle(
                    fontSize = tabularStyle.fontSize * symbolScale,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
            ) {
                if (sign.isNotEmpty()) {
                    append(sign)
                }
                append("¥")
            }
        }
        withStyle(
            SpanStyle(
                fontSize = tabularStyle.fontSize,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
        ) {
            append(integerPart)
        }
        if (decimalPart.isNotEmpty()) {
            withStyle(
                SpanStyle(
                    fontSize = tabularStyle.fontSize * decimalScale,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
            ) {
                append(decimalPart)
            }
        }
    }
    Text(
        text = text,
        modifier = modifier,
        color = color,
        style = tabularStyle,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun AmountText(
    cents: Long,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = Color.Unspecified,
    showPlusSign: Boolean = false,
    symbolScale: Float = 0.62f,
    decimalScale: Float = 0.72f,
    maxLines: Int = 1,
) {
    FormattedAmountText(
        cents = cents,
        modifier = modifier,
        style = style,
        color = color,
        showPlusSign = showPlusSign,
        symbolScale = symbolScale,
        decimalScale = decimalScale,
        maxLines = maxLines,
    )
}

@Composable
internal fun animatedCents(target: Long, durationMillis: Int = 480): Long {
    val progress = remember { Animatable(1f) }
    var range by remember { mutableStateOf(target to target) }
    val (from, to) = range
    val current = from + ((to - from).toDouble() * progress.value).toLong()

    LaunchedEffect(target) {
        if (target != to) {
            range = current to target
            progress.snapTo(0f)
            progress.animateTo(1f, tween(durationMillis, easing = FastOutSlowInEasing))
        }
    }
    return current
}

@Composable
internal fun AnimatedAmountText(
    cents: Long,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displaySmall,
    color: Color = Color.Unspecified,
    showPlusSign: Boolean = false,
    symbolScale: Float = 0.62f,
    decimalScale: Float = 0.72f,
) {
    FormattedAmountText(
        cents = animatedCents(cents),
        modifier = modifier,
        style = style,
        color = color,
        showPlusSign = showPlusSign,
        symbolScale = symbolScale,
        decimalScale = decimalScale,
    )
}

// ---------------------------------------------------------------------------
// 入场动画
// ---------------------------------------------------------------------------

@Stable
internal class AppearAnimationState {
    private val played = mutableSetOf<Any>()

    fun consumeShouldAnimate(key: Any): Boolean = played.add(key)
}

@Composable
internal fun rememberAppearAnimationState(): AppearAnimationState = remember { AppearAnimationState() }

@Composable
internal fun FadeSlideIn(
    key: Any,
    state: AppearAnimationState,
    modifier: Modifier = Modifier,
    delayMillis: Int = 0,
    content: @Composable () -> Unit,
) {
    val shouldAnimate = remember(key) { state.consumeShouldAnimate(key) }
    if (!shouldAnimate) {
        Box(modifier = modifier) { content() }
        return
    }

    var visible by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key) {
        if (delayMillis > 0) {
            delay(delayMillis.toLong())
        }
        visible = true
    }
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "fadeSlideIn",
    )
    Box(
        modifier = modifier.graphicsLayer {
            alpha = progress
            translationY = (1f - progress) * 10.dp.toPx()
        },
    ) {
        content()
    }
}

// ---------------------------------------------------------------------------
// 卡片与容器
// ---------------------------------------------------------------------------

@Composable
internal fun YanHuoPanel(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    shape: Shape = RoundedCornerShape(16.dp),
    showHairline: Boolean = true,
    elevation: Dp = 1.dp,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        shadowElevation = elevation,
        tonalElevation = 0.dp,
        border = if (showHairline) BorderStroke(1.dp, yanHuoColors.cardBorder) else null,
        content = content,
    )
}

/** 哑光黑曜石强调卡：仅用于锁屏、首次引导与 AI 月报结论，绝不带色相撞色。 */
@Composable
internal fun GradientHeroPanel(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    content: @Composable () -> Unit,
) {
    val extended = yanHuoColors
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier,
        shape = shape,
        color = extended.obsidianStart,
        shadowElevation = 4.dp,
        border = BorderStroke(0.5.dp, extended.onObsidianGlass),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(extended.obsidianStart, extended.obsidianEnd),
                    ),
                )
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(extended.obsidianGlow, Color.Transparent),
                            center = Offset(size.width * 0.90f, size.height * 0.10f),
                            radius = size.width * 0.60f,
                        ),
                        radius = size.width * 0.60f,
                        center = Offset(size.width * 0.90f, size.height * 0.10f),
                    )
                },
        ) {
            content()
        }
    }
}

@Composable
internal fun GroupedCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    shape: Shape = RoundedCornerShape(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    YanHuoPanel(
        modifier = modifier.fillMaxWidth(),
        containerColor = containerColor,
        shape = shape,
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
internal fun HairlineDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = 16.dp,
    endIndent: Dp = 16.dp,
) {
    HorizontalDivider(
        modifier = modifier.padding(start = startIndent, end = endIndent),
        thickness = 0.5.dp,
        color = yanHuoColors.cardBorder,
    )
}

@Composable
internal fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.98f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "pressScale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
internal fun YanHuoActionPanel(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    shape: Shape = RoundedCornerShape(16.dp),
    showHairline: Boolean = true,
    elevation: Dp = 1.dp,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .pressScale(interactionSource)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
        shape = shape,
        color = containerColor,
        shadowElevation = elevation,
        tonalElevation = 0.dp,
        border = if (showHairline) BorderStroke(1.dp, yanHuoColors.cardBorder) else null,
        content = content,
    )
}

@Composable
internal fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (action != null) {
            Row(verticalAlignment = Alignment.CenterVertically, content = action)
        }
    }
}

@Composable
internal fun StatusPill(
    text: String,
    modifier: Modifier = Modifier,
    positive: Boolean = false,
) {
    val background = if (positive) {
        yanHuoColors.incomeSoft
    } else {
        yanHuoColors.warningSoft
    }
    val foreground = if (positive) {
        moneyColors.income
    } else {
        yanHuoColors.warningAccent
    }
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = background,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            color = foreground,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
internal fun <T> SegmentedCapsuleRow(
    items: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = false,
) {
    val rowModifier = if (scrollable) {
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .horizontalScroll(rememberScrollState())
            .padding(3.dp)
    } else {
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(3.dp)
    }
    Row(
        modifier = rowModifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (item in items) {
            val isSelected = item == selected
            val itemModifier = if (scrollable) {
                Modifier
                    .clip(RoundedCornerShape(11.dp))
                    .clickable { onSelect(item) }
            } else {
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .clickable { onSelect(item) }
            }
            Surface(
                modifier = itemModifier,
                shape = RoundedCornerShape(11.dp),
                color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                shadowElevation = if (isSelected) 1.dp else 0.dp,
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = labelOf(item),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
internal fun SoftFilledField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    label: String? = null,
    supportingText: String? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = singleLine,
        label = label?.let { text -> { Text(text) } },
        placeholder = placeholder?.let { text -> { Text(text) } },
        supportingText = supportingText?.let { text -> { Text(text) } },
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        shape = RoundedCornerShape(14.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            errorIndicatorColor = Color.Transparent,
        ),
    )
}

@Composable
internal fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                color = valueColor,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun SettingsRow(
    title: String,
    description: String? = null,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    inCard: Boolean = true,
) {
    val rowModifier = if (onClick != null && !inCard) {
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp)
    } else {
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp)
    }

    val content: @Composable () -> Unit = {
        Row(
            modifier = rowModifier,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading()
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (!description.isNullOrBlank()) {
                    Text(
                        text = description,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (trailing != null) {
                trailing()
            }
        }
    }

    if (!inCard) {
        content()
    } else if (onClick == null) {
        YanHuoPanel(modifier = modifier, content = content)
    } else {
        YanHuoActionPanel(onClick = onClick, modifier = modifier, content = content)
    }
}

@Composable
internal fun YanHuoDialog(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp).widthIn(max = 520.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.5.dp, yanHuoColors.hairline),
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                content()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
        }
    }
}
