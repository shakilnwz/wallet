package com.shakilnwz.wallet.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.shakilnwz.wallet.domain.Categories

fun iconForCategory(category: String): ImageVector {
    val norm = category.trim().lowercase()
    return when {
        norm == Categories.TRANSFER_CATEGORY.lowercase() -> Icons.Rounded.SwapHoriz
        "food" in norm || "dining" in norm || "coffee" in norm || "tea" in norm -> Icons.Rounded.Restaurant
        "housing" in norm || "rent" in norm || "home" in norm -> Icons.Rounded.Home
        "internet" in norm || "wifi" in norm -> Icons.Rounded.Wifi
        "util" in norm || "electric" in norm || "gas" in norm || "water" in norm -> Icons.Rounded.Bolt
        "grocer" in norm || "bazaar" in norm || "market" in norm -> Icons.Rounded.ShoppingCart
        "transport" in norm || "uber" in norm || "bus" in norm || "fuel" in norm -> Icons.Rounded.DirectionsBus
        "health" in norm || "med" in norm || "doctor" in norm -> Icons.Rounded.MedicalServices
        "shop" in norm || "cloth" in norm -> Icons.Rounded.ShoppingBag
        "person" in norm || "self" in norm -> Icons.Rounded.Person
        "salary" in norm || "pay" in norm || "wage" in norm -> Icons.Rounded.Payments
        "carry" in norm || "forward" in norm || "bank" in norm -> Icons.Rounded.AccountBalance
        "freelance" in norm || "work" in norm || "client" in norm -> Icons.Rounded.Work
        "invest" in norm || "dividend" in norm || "stock" in norm -> Icons.AutoMirrored.Rounded.TrendingUp
        "bonus" in norm -> Icons.Rounded.Stars
        "gift" in norm -> Icons.Rounded.CardGiftcard
        else -> Icons.AutoMirrored.Rounded.ReceiptLong
    }
}

fun categoryColor(index: Int, palette: List<Color>): Color {
    if (palette.isEmpty()) return Color(0xFF3B82F6)
    val idx = if (index < 0) -index else index
    return palette[idx % palette.size]
}
