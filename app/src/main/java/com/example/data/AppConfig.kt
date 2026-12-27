package com.example.data

import com.example.BuildConfig

object AppConfig {
    const val ADMIN_EMAIL = "smdy12212722@gmail.com"
    const val MAX_ASSET_BYTES = 10 * 1024 * 1024 // 10 MB
    const val CHUNK_RAW_BYTES = 450 * 1024 // 450 KB raw (~600 KB base64, safely < 1 MB doc limit)
    const val MAX_COVER_BASE64_LEN = 380_000

    fun isAdminEmail(email: String?): Boolean {
        return email != null && email.trim().equals(ADMIN_EMAIL, ignoreCase = true)
    }

    // Payment credentials read strictly from BuildConfig (.env / Secrets panel)
    val telebirrKeyId: String
        get() = BuildConfig.TELEBIRR_KEY_ID.trim()

    val greyUsaBankAccount: String
        get() = BuildConfig.GREY_USA_BANK_ACCOUNT.trim()

    val paypalClientId: String
        get() = BuildConfig.PAYPAL_CLIENT_ID.trim()

    val paypalClientSecret: String
        get() = BuildConfig.PAYPAL_CLIENT_SECRET.trim()

    val cbeBankAccount: String
        get() = BuildConfig.CBE_BANK_ACCOUNT.trim()

    fun isTelebirrConfigured(): Boolean = isRealValue(telebirrKeyId, "YOUR_TELEBIRR_KEY_ID")
    fun isGreyUsaConfigured(): Boolean = isRealValue(greyUsaBankAccount, "YOUR_GREY_USA_ACCOUNT_DETAILS")
    fun isPayPalConfigured(): Boolean =
        isRealValue(paypalClientId, "YOUR_PAYPAL_CLIENT_ID") &&
            isRealValue(paypalClientSecret, "YOUR_PAYPAL_CLIENT_SECRET")
    fun isCbeConfigured(): Boolean = isRealValue(cbeBankAccount, "YOUR_CBE_ACCOUNT_NUMBER")

    private fun isRealValue(value: String, placeholder: String): Boolean {
        return value.isNotBlank() && value != placeholder && !value.startsWith("YOUR_")
    }

    fun maskedCredential(value: String, placeholder: String): String {
        if (!isRealValue(value, placeholder)) return "Not configured"
        return if (value.length <= 6) "••••••" else "${value.take(4)}••••${value.takeLast(3)}"
    }
}
