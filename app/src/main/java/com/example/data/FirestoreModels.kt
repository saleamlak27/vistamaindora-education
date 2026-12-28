package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PaymentMethod(val label: String, val currencyCode: String, val subtitle: String) {
    GREY_USA("Grey USA Bank", "USD", "US bank transfer (ACH / Wire) — official inflow API"),
    TELEBIRR("Telebirr", "ETB", "Manual mobile money transfer & verification"),
    CBE("CBE Birr / Bank", "ETB", "Commercial Bank of Ethiopia transfer"),
    PAYPAL("PayPal", "USD", "Sandbox API checkout (server capture verified)");

    companion object {
        fun fromRaw(raw: String): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: GREY_USA
    }
}

enum class PaymentStatus(val label: String) {
    PENDING("Pending"),
    PROCESSING("Processing"),
    PAID("Paid"),
    FAILED("Failed"),
    REJECTED("Rejected"),
    REFUNDED("Refunded");

    val isUnlocked: Boolean
        get() = this == PAID

    val blocksDuplicateCheckout: Boolean
        get() = this == PENDING || this == PROCESSING || this == PAID

    companion object {
        fun fromRaw(raw: String): PaymentStatus = when (raw) {
            "COMPLETED" -> PAID
            "PENDING_VERIFICATION" -> PENDING
            else -> entries.firstOrNull { it.name == raw } ?: PENDING
        }
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val totalLearningMinutes: Long = 0L,
    val dailyStreak: Long = 0L,
    val lastStudyDay: String = "",
    val weeklyMinutes: List<Long> = listOf(0L, 0L, 0L, 0L, 0L, 0L, 0L),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Course(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "",
    val instructorName: String = "",
    val instructorRole: String = "",
    val priceUsd: Double = 0.0,
    val priceEtb: Double = 0.0,
    val rating: Double = 5.0,
    val durationHours: Double = 0.0,
    val assetFileName: String = "",
    val assetMimeType: String = "application/pdf",
    val assetSizeBytes: Long = 0L,
    val chunkCount: Long = 1L,
    val coverImageBase64: String = "",
    val published: Boolean = true,
    val createdByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Purchase(
    @DocumentId val id: String = "",
    val userId: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val courseCategory: String = "",
    val instructorName: String = "",
    val coverImageBase64: String = "",
    val amountUsd: Double = 0.0,
    val amountEtb: Double = 0.0,
    val paymentMethod: String = PaymentMethod.GREY_USA.name,
    val transactionRef: String = "",
    val paymentStatus: String = PaymentStatus.PENDING.name,
    val assetFileName: String = "",
    val assetMimeType: String = "application/pdf",
    val assetSizeBytes: Long = 0L,
    val localFileSaved: Boolean = false,
    val progressPercent: Long = 0L,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val paymentMethod: String = PaymentMethod.GREY_USA.name,
    val amountUsd: Double = 0.0,
    val amountEtb: Double = 0.0,
    val currency: String = "USD",
    val referenceNumber: String = "",
    val studentReference: String = "",
    val adminNote: String = "",
    val status: String = PaymentStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentAuditLog(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val actorEmail: String = "",
    val previousStatus: String = "",
    val newStatus: String = PaymentStatus.PENDING.name,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Bookmark(
    @DocumentId val id: String = "",
    val userId: String = "",
    val courseId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val readFlag: Boolean = false,
    val category: String = "SYSTEM",
    val targetId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
