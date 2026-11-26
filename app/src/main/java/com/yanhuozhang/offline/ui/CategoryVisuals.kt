package com.yanhuozhang.offline.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsSubway
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import com.yanhuozhang.offline.core.DefaultCategories
import com.yanhuozhang.offline.data.CategoryEntity

/**
 * 彩色语义分类视觉令牌：柔和彩底 + 高饱和同色系图标 + 选中加深底色。
 */
@Immutable
internal data class CategoryVisualSpec(
    val icon: ImageVector,
    val iconColor: Color,
    val containerColor: Color,
    val selectedContainerColor: Color,
)

internal object CategoryVisuals {
    private data class ColorPair(
        val iconLight: Color,
        val bgLight: Color,
        val iconDark: Color,
        val bgDark: Color,
    )

    private val neutralPair = ColorPair(
        iconLight = Color(0xFF475569),
        bgLight = Color(0xFFF1F5F9),
        iconDark = Color(0xFF94A3B8),
        bgDark = Color(0xFF273549),
    )

    private val semanticPairs: Map<String, ColorPair> = mapOf(
        // 支出核心分类（严格对齐设计规范）
        "餐饮" to ColorPair(Color(0xFFD97706), Color(0xFFFEF3C7), Color(0xFFFBBF24), Color(0xFF3A2913)),
        "交通" to ColorPair(Color(0xFF0284C7), Color(0xFFE0F2FE), Color(0xFF38BDF8), Color(0xFF0F2D42)),
        "购物" to ColorPair(Color(0xFFE11D48), Color(0xFFFFE4E6), Color(0xFFFB7185), Color(0xFF3F1625)),
        "日用品" to ColorPair(Color(0xFF0D9488), Color(0xFFCCFBF1), Color(0xFF2DD4BF), Color(0xFF103331)),
        "娱乐" to ColorPair(Color(0xFF7C3AED), Color(0xFFEDE9FE), Color(0xFFA78BFA), Color(0xFF291D47)),
        "住房" to ColorPair(Color(0xFF4F46E5), Color(0xFFE0E7FF), Color(0xFF818CF8), Color(0xFF1E224A)),
        "房租" to ColorPair(Color(0xFF4F46E5), Color(0xFFE0E7FF), Color(0xFF818CF8), Color(0xFF1E224A)),
        "医疗" to ColorPair(Color(0xFF059669), Color(0xFFD1FAE5), Color(0xFF34D399), Color(0xFF0E3328)),
        "学习" to ColorPair(Color(0xFF0891B2), Color(0xFFCFFAFE), Color(0xFF22D3EE), Color(0xFF0E323D)),
        "人情往来" to ColorPair(Color(0xFFEA580C), Color(0xFFFFEDD5), Color(0xFFFB923C), Color(0xFF3D2112)),
        "其他" to neutralPair,
        DefaultCategories.UNCATEGORIZED_NAME to neutralPair,

        // 收入语义色
        "工资" to ColorPair(Color(0xFF059669), Color(0xFFD1FAE5), Color(0xFF34D399), Color(0xFF0E3328)),
        "奖金" to ColorPair(Color(0xFFD97706), Color(0xFFFEF3C7), Color(0xFFFBBF24), Color(0xFF3A2913)),
        "兼职" to ColorPair(Color(0xFF0D9488), Color(0xFFCCFBF1), Color(0xFF2DD4BF), Color(0xFF103331)),
        "红包" to ColorPair(Color(0xFFE11D48), Color(0xFFFFE4E6), Color(0xFFFB7185), Color(0xFF3F1625)),
        "报销" to ColorPair(Color(0xFF3B5BDB), Color(0xFFEEF2FF), Color(0xFF818CF8), Color(0xFF1E224A)),

        // 转账 / 流转语义色
        "AA" to ColorPair(Color(0xFF0891B2), Color(0xFFCFFAFE), Color(0xFF22D3EE), Color(0xFF0E323D)),
        "借出" to ColorPair(Color(0xFFEA580C), Color(0xFFFFEDD5), Color(0xFFFB923C), Color(0xFF3D2112)),
        "借入" to ColorPair(Color(0xFF0284C7), Color(0xFFE0F2FE), Color(0xFF38BDF8), Color(0xFF0F2D42)),
        "还款" to ColorPair(Color(0xFF7C3AED), Color(0xFFEDE9FE), Color(0xFFA78BFA), Color(0xFF291D47)),
        "代付" to ColorPair(Color(0xFFDB2777), Color(0xFFFCE7F3), Color(0xFFF472B6), Color(0xFF3D172D)),
        "资金流转" to ColorPair(Color(0xFF3B5BDB), Color(0xFFEEF2FF), Color(0xFF818CF8), Color(0xFF1E224A)),
        "待确认" to neutralPair,
    )

    fun iconFor(name: String?): ImageVector = when (name?.trim()) {
        "餐饮" -> Icons.Rounded.Restaurant
        "交通" -> Icons.Rounded.DirectionsSubway
        "购物" -> Icons.Rounded.ShoppingBag
        "娱乐" -> Icons.Rounded.SportsEsports
        "住房", "房租" -> Icons.Rounded.Home
        "医疗" -> Icons.Rounded.LocalHospital
        "学习" -> Icons.AutoMirrored.Rounded.MenuBook
        "日用品" -> Icons.Rounded.LocalGroceryStore
        "人情往来" -> Icons.Rounded.CardGiftcard
        "工资" -> Icons.Rounded.AccountBalanceWallet
        "奖金" -> Icons.Rounded.EmojiEvents
        "兼职" -> Icons.Rounded.WorkOutline
        "红包" -> Icons.Rounded.Redeem
        "报销" -> Icons.AutoMirrored.Rounded.ReceiptLong
        "AA" -> Icons.Rounded.Groups
        "借出" -> Icons.AutoMirrored.Rounded.CallMade
        "借入" -> Icons.AutoMirrored.Rounded.CallReceived
        "还款" -> Icons.Rounded.CreditCard
        "代付" -> Icons.Rounded.Payments
        "资金流转" -> Icons.Rounded.SwapHoriz
        "待确认" -> Icons.Rounded.HourglassEmpty
        "其他" -> Icons.Rounded.PushPin
        DefaultCategories.UNCATEGORIZED_NAME, null, "" -> Icons.AutoMirrored.Rounded.HelpOutline
        else -> Icons.AutoMirrored.Rounded.Label
    }

    fun resolve(
        name: String?,
        colorHex: String? = null,
        darkTheme: Boolean,
    ): CategoryVisualSpec {
        val trimmed = name?.trim()
        val icon = iconFor(trimmed)
        val predefined = trimmed?.let { key -> semanticPairs[key] }
        if (predefined != null) {
            val iconColor = if (darkTheme) predefined.iconDark else predefined.iconLight
            val bgColor = if (darkTheme) predefined.bgDark else predefined.bgLight
            val selectedBg = if (darkTheme) {
                lerp(bgColor, iconColor, 0.22f)
            } else {
                lerp(bgColor, iconColor, 0.14f)
            }
            return CategoryVisualSpec(
                icon = icon,
                iconColor = iconColor,
                containerColor = bgColor,
                selectedContainerColor = selectedBg,
            )
        }
        val customBase = parseHexColorOrNull(colorHex)
            ?: trimmed?.takeIf { it.isNotEmpty() }?.let { parseHexColorOrNull(DefaultCategories.fallbackColorHex(it)) }
            ?: if (darkTheme) neutralPair.iconDark else neutralPair.iconLight
        val iconColor = if (darkTheme) lerp(customBase, Color.White, 0.24f) else lerp(customBase, Color.Black, 0.12f)
        val bgColor = if (darkTheme) {
            lerp(customBase, Color(0xFF1E293B), 0.78f)
        } else {
            lerp(customBase, Color.White, 0.86f)
        }
        val selectedBg = if (darkTheme) {
            lerp(bgColor, iconColor, 0.22f)
        } else {
            lerp(bgColor, iconColor, 0.14f)
        }
        return CategoryVisualSpec(
            icon = icon,
            iconColor = iconColor,
            containerColor = bgColor,
            selectedContainerColor = selectedBg,
        )
    }

    @Composable
    fun of(category: CategoryEntity?): CategoryVisualSpec {
        val darkTheme = isSystemInDarkTheme()
        return resolve(
            name = category?.name,
            colorHex = category?.colorHex,
            darkTheme = darkTheme,
        )
    }

    @Composable
    fun ofName(name: String?): CategoryVisualSpec {
        val darkTheme = isSystemInDarkTheme()
        return resolve(name = name, colorHex = null, darkTheme = darkTheme)
    }

    /** 支出分类推荐排序：日常高频分类在前，“其他”靠后，“未分类”移至末尾。 */
    private val expensePriorityOrder = listOf(
        "餐饮",
        "交通",
        "购物",
        "日用品",
        "娱乐",
        "住房",
        "医疗",
        "学习",
        "人情往来",
        "其他",
    )

    fun sortForPicker(categories: List<CategoryEntity>): List<CategoryEntity> {
        return categories.sortedWith(
            compareBy<CategoryEntity>(
                { category ->
                    when {
                        category.name == DefaultCategories.UNCATEGORIZED_NAME -> Int.MAX_VALUE
                        else -> {
                            val idx = expensePriorityOrder.indexOf(category.name)
                            if (idx >= 0) idx else 100 + category.sortOrder
                        }
                    }
                },
                { it.sortOrder },
                { it.id },
            ),
        )
    }
}
