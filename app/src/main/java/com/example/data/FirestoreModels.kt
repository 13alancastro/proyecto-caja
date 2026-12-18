package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ThemeMode(val label: String) {
    SYSTEM("Sistema"),
    LIGHT("Claro (Blanco)"),
    DARK("Oscuro");

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: LIGHT
    }
}

enum class WalletCategory(val label: String) {
    CARD("Tarjeta"),
    TRANSFER("Transferencia"),
    DIGITAL("Digital"),
    OTHER("Otro");

    companion object {
        fun fromRaw(raw: String?): WalletCategory =
            entries.firstOrNull { it.name == raw } ?: DIGITAL
    }
}

enum class CoinDenomination(val key: String, val centsValue: Long, val label: String) {
    C1000("c1000", 1000L, "$10"),
    C500("c500", 500L, "$5"),
    C200("c200", 200L, "$2"),
    C100("c100", 100L, "$1"),
    C50("c50", 50L, "$0.50"),
    C20("c20", 20L, "$0.20"),
    C10("c10", 10L, "$0.10");

    companion object {
        fun defaultCountsMap(): Map<String, Long> = entries.associate { it.key to 0L }

        fun calculateTotalCents(counts: Map<String, Long>): Long =
            entries.sumOf { denom -> (counts[denom.key] ?: 0L).coerceAtLeast(0L) * denom.centsValue }
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Usuario",
    val themeMode: String = ThemeMode.LIGHT.name,
    val pinEnabled: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val biometricEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedThemeMode: ThemeMode
        get() = ThemeMode.fromRaw(themeMode)
}

@Keep
@IgnoreExtraProperties
data class DailyRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val cashCents: Long = 0L,
    val coinsCents: Long = 0L,
    val walletCents: Long = 0L,
    val coinCounts: Map<String, Long> = CoinDenomination.defaultCountsMap(),
    val savedToHistory: Boolean = false,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalCents: Long
        get() = cashCents + coinsCents + walletCents
}

@Keep
@IgnoreExtraProperties
data class WalletEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val title: String = "",
    val amountCents: Long = 0L,
    val category: String = WalletCategory.DIGITAL.name,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedCategory: WalletCategory
        get() = WalletCategory.fromRaw(category)
}
