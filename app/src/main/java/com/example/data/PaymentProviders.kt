package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Modular contract so payment providers (Grey, Telebirr, CBE Birr, PayPal, etc.)
 * can be added, configured, or swapped independently without rebuilding checkout.
 */
interface PaymentProvider {
    val method: PaymentMethod
    val supportsAutomatedCheckout: Boolean
    val supportsIncomingWebhook: Boolean
    val isConfigured: Boolean
    val accountDetails: String
    val instructions: String
    val referencePlaceholder: String
}

object GreyUsaBankProvider : PaymentProvider {
    override val method = PaymentMethod.GREY_USA
    override val supportsAutomatedCheckout = false // Grey Business API has incoming deposit webhooks (transaction.received), not a hosted checkout redirect
    override val supportsIncomingWebhook = true
    override val isConfigured: Boolean
        get() = AppConfig.isGreyUsaConfigured()
    override val accountDetails: String
        get() = if (isConfigured) AppConfig.greyUsaBankAccount else "Not configured (set GREY_USA_BANK_ACCOUNT in Secrets)"
    override val instructions: String
        get() = "Send the exact USD amount via ACH or Wire to the Grey USA account above and include your unique VistaMindora payment reference. Courses unlock only after verified deposit confirmation or admin approval."
    override val referencePlaceholder = "Enter ACH / Wire / Grey transfer ID"
}

object TelebirrProvider : PaymentProvider {
    override val method = PaymentMethod.TELEBIRR
    override val supportsAutomatedCheckout = false // Requires approved server-side merchant H5/API signing
    override val supportsIncomingWebhook = false
    override val isConfigured: Boolean
        get() = AppConfig.isTelebirrConfigured()
    override val accountDetails: String
        get() = if (isConfigured) "Merchant Key: ${AppConfig.maskedCredential(AppConfig.telebirrKeyId, "YOUR_TELEBIRR_KEY_ID")}" else "Manual transfer mode (TELEBIRR_KEY_ID not set)"
    override val instructions: String
        get() = "Complete your ETB transfer via Telebirr and enter your receipt/transaction ID. Payment stays Pending until verified by the server or admin (no simulated approvals)."
    override val referencePlaceholder = "Enter Telebirr receipt / transaction ID"
}

object CbeBirrProvider : PaymentProvider {
    override val method = PaymentMethod.CBE
    override val supportsAutomatedCheckout = false
    override val supportsIncomingWebhook = false
    override val isConfigured: Boolean
        get() = AppConfig.isCbeConfigured()
    override val accountDetails: String
        get() = if (isConfigured) AppConfig.cbeBankAccount else "Not configured (set CBE_BANK_ACCOUNT in Secrets)"
    override val instructions: String
        get() = "Transfer the exact ETB amount to the Commercial Bank of Ethiopia account above and submit your FT / CBE Birr receipt number for admin reconciliation."
    override val referencePlaceholder = "e.g. FT26123ABC99"
}

object PayPalProvider : PaymentProvider {
    override val method = PaymentMethod.PAYPAL
    override val supportsAutomatedCheckout: Boolean
        get() = AppConfig.isPayPalConfigured()
    override val supportsIncomingWebhook = true
    override val isConfigured: Boolean
        get() = AppConfig.isPayPalConfigured()
    override val accountDetails: String
        get() = if (isConfigured) "Sandbox Client ID: ${AppConfig.maskedCredential(AppConfig.paypalClientId, "YOUR_PAYPAL_CLIENT_ID")}" else "Manual mode (PayPal credentials not configured)"
    override val instructions: String
        get() = if (isConfigured) {
            "Approve your USD payment on PayPal's official checkout page, then verify server-side capture. Courses unlock only when PayPal returns COMPLETED."
        } else {
            "PayPal credentials are not configured, so automated checkout is unavailable. Submit a manual payment reference for admin verification instead."
        }
    override val referencePlaceholder = "Enter PayPal transaction ID"
}

object PaymentProviderRegistry {
    private val providers: List<PaymentProvider> = listOf(
        GreyUsaBankProvider,
        TelebirrProvider,
        CbeBirrProvider,
        PayPalProvider
    )

    fun all(): List<PaymentProvider> = providers

    fun get(method: PaymentMethod): PaymentProvider =
        providers.first { it.method == method }

    fun generateUniqueReference(method: PaymentMethod): String {
        val datePart = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        val code = when (method) {
            PaymentMethod.GREY_USA -> "GREY"
            PaymentMethod.TELEBIRR -> "TB"
            PaymentMethod.CBE -> "CBE"
            PaymentMethod.PAYPAL -> "PP"
        }
        val rand = UUID.randomUUID().toString().replace("-", "").take(6).uppercase(Locale.US)
        return "VM-$code-$datePart-$rand"
    }
}
