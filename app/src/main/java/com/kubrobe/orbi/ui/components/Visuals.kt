package com.kubrobe.orbi.ui.components

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.kubrobe.orbi.R
import com.kubrobe.orbi.data.db.CategoryEntity
import com.kubrobe.orbi.data.db.WalletEntity
import com.kubrobe.orbi.data.db.WalletType
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.domain.Money

fun categoryIcon(iconKey: String): ImageVector = when (iconKey) {
    "food" -> Icons.Rounded.Restaurant
    "transport" -> Icons.Rounded.DirectionsBus
    "dorm" -> Icons.Rounded.Apartment
    "gym" -> Icons.Rounded.FitnessCenter
    "shopping" -> Icons.Rounded.ShoppingBag
    "phone" -> Icons.Rounded.PhoneAndroid
    "education" -> Icons.Rounded.School
    "fun" -> Icons.Rounded.Celebration
    "health" -> Icons.Rounded.MedicalServices
    "gifts" -> Icons.Rounded.CardGiftcard
    "transfers" -> Icons.Rounded.SwapHoriz
    else -> Icons.Rounded.MoreHoriz
}

@StringRes
internal fun categoryNameRes(seedKey: String?): Int = when (seedKey) {
    "food" -> R.string.cat_food
    "transport" -> R.string.cat_transport
    "dorm" -> R.string.cat_dorm
    "gym" -> R.string.cat_gym
    "shopping" -> R.string.cat_shopping
    "phone" -> R.string.cat_phone
    "education" -> R.string.cat_education
    "fun" -> R.string.cat_fun
    "health" -> R.string.cat_health
    "gifts" -> R.string.cat_gifts
    "transfers" -> R.string.cat_transfers
    else -> R.string.cat_other
}

@Composable
fun categoryName(category: CategoryEntity): String =
    category.customName ?: stringResource(categoryNameRes(category.seedKey))

fun walletIcon(type: WalletType): ImageVector = when (type) {
    WalletType.CASH -> Icons.Rounded.Payments
    WalletType.CARD -> Icons.Rounded.CreditCard
    WalletType.EWALLET -> Icons.Rounded.AccountBalanceWallet
}

@Composable
fun walletName(wallet: WalletEntity): String = wallet.customName ?: stringResource(
    when (wallet.seedKey) {
        "cash" -> R.string.seed_wallet_cash
        "card" -> R.string.seed_wallet_card
        "ewallet" -> R.string.seed_wallet_ewallet
        else -> R.string.seed_wallet_cash
    }
)

@StringRes
fun walletTypeLabel(type: WalletType): Int = when (type) {
    WalletType.CASH -> R.string.wallet_type_cash
    WalletType.CARD -> R.string.wallet_type_card
    WalletType.EWALLET -> R.string.wallet_type_ewallet
}

/** Localized money text, e.g. "125 000 so‘m" / "125 000 сум". */
@Composable
fun money(minor: Long, currency: CurrencyCode, signed: Boolean = false): String =
    Money.format(minor, currency, stringResource(R.string.currency_uzs), signed)

@androidx.annotation.StringRes
fun topUpSourceRes(source: com.kubrobe.orbi.data.db.TopUpSource): Int = when (source) {
    com.kubrobe.orbi.data.db.TopUpSource.SALARY -> R.string.topup_source_salary
    com.kubrobe.orbi.data.db.TopUpSource.GIFT -> R.string.topup_source_gift
    com.kubrobe.orbi.data.db.TopUpSource.CASH -> R.string.topup_source_cash
    com.kubrobe.orbi.data.db.TopUpSource.OTHER -> R.string.topup_source_other
}
