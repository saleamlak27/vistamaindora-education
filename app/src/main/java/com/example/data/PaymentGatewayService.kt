package com.example.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

data class PayPalOrderResponse(
    val orderId: String,
    val approveUrl: String
)

data class GatewayCheckoutResult(
    val reference: String,
    val status: PaymentStatus,
    val message: String,
    val approvalUrl: String? = null
)

class PaymentGatewayService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val formMedia = "application/x-www-form-urlencoded".toMediaType()

    /**
     * Initiates a PayPal Sandbox order using real credentials from BuildConfig.
     * Falls back cleanly to a clear configuration error if keys are not yet set.
     */
    suspend fun createPayPalOrder(course: Course): Result<PayPalOrderResponse> =
        withContext(Dispatchers.IO) {
            if (!AppConfig.isPayPalConfigured()) {
                return@withContext Result.failure(
                    IllegalStateException("PayPal Client ID and Client Secret are not configured in Secrets yet.")
                )
            }
            try {
                val accessToken = fetchPayPalAccessToken().getOrElse { return@withContext Result.failure(it) }
                val amountStr = String.format(java.util.Locale.US, "%.2f", course.priceUsd.coerceAtLeast(1.0))

                val payload = JSONObject().apply {
                    put("intent", "CAPTURE")
                    put(
                        "purchase_units",
                        JSONArray().put(
                            JSONObject().apply {
                                put("reference_id", course.id)
                                put("description", course.title.take(120))
                                put(
                                    "amount",
                                    JSONObject().apply {
                                        put("currency_code", "USD")
                                        put("value", amountStr)
                                    }
                                )
                            }
                        )
                    )
                    put(
                        "application_context",
                        JSONObject().apply {
                            put("brand_name", "VistaMindora Education")
                            put("user_action", "PAY_NOW")
                            put("return_url", "https://javagoat.app/paypal/success")
                            put("cancel_url", "https://javagoat.app/paypal/cancel")
                        }
                    )
                }

                val req = Request.Builder()
                    .url("https://api-m.sandbox.paypal.com/v2/checkout/orders")
                    .addHeader("Authorization", "Bearer $accessToken")
                    .addHeader("Content-Type", "application/json")
                    .post(payload.toString().toRequestBody(jsonMedia))
                    .build()

                client.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (!res.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("PayPal order request failed (HTTP ${res.code}). Check sandbox credentials.")
                        )
                    }
                    val json = JSONObject(body)
                    val orderId = json.optString("id")
                    val links = json.optJSONArray("links")
                    var approveUrl = ""
                    if (links != null) {
                        for (i in 0 until links.length()) {
                            val link = links.getJSONObject(i)
                            if (link.optString("rel") == "approve") {
                                approveUrl = link.optString("href")
                                break
                            }
                        }
                    }
                    if (orderId.isBlank() || approveUrl.isBlank()) {
                        return@withContext Result.failure(
                            IllegalStateException("PayPal did not return an approval link.")
                        )
                    }
                    Result.success(PayPalOrderResponse(orderId = orderId, approveUrl = approveUrl))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun capturePayPalOrder(orderId: String): Result<String> = withContext(Dispatchers.IO) {
        if (!AppConfig.isPayPalConfigured()) {
            return@withContext Result.failure(IllegalStateException("PayPal credentials are missing."))
        }
        try {
            val accessToken = fetchPayPalAccessToken().getOrElse { return@withContext Result.failure(it) }
            val req = Request.Builder()
                .url("https://api-m.sandbox.paypal.com/v2/checkout/orders/$orderId/capture")
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post("{}".toRequestBody(jsonMedia))
                .build()

            client.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("PayPal capture failed (HTTP ${res.code}). Complete approval in browser first.")
                    )
                }
                val json = JSONObject(body)
                val status = json.optString("status")
                if (status == "COMPLETED") {
                    Result.success("PP-${orderId.take(18)}")
                } else {
                    Result.failure(IllegalStateException("PayPal order status is $status. Complete payment first."))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun fetchPayPalAccessToken(): Result<String> {
        val raw = "${AppConfig.paypalClientId}:${AppConfig.paypalClientSecret}"
        val basic = Base64.encodeToString(raw.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val req = Request.Builder()
            .url("https://api-m.sandbox.paypal.com/v1/oauth2/token")
            .addHeader("Authorization", "Basic $basic")
            .addHeader("Content-Type", "application/x-www-form-urlencoded")
            .post("grant_type=client_credentials".toRequestBody(formMedia))
            .build()

        return client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                Result.failure(IllegalStateException("PayPal auth failed (HTTP ${res.code}). Verify Client ID & Secret."))
            } else {
                val token = JSONObject(body).optString("access_token")
                if (token.isBlank()) Result.failure(IllegalStateException("Empty PayPal access token."))
                else Result.success(token)
            }
        }
    }

    fun generateOrderReference(method: PaymentMethod, userSuppliedRef: String): String {
        val trimmed = userSuppliedRef.trim()
        if (trimmed.isNotBlank()) return trimmed.take(100)
        val prefix = when (method) {
            PaymentMethod.TELEBIRR -> "TB"
            PaymentMethod.CBE -> "CBE"
            PaymentMethod.GREY_USA -> "GREY"
            PaymentMethod.PAYPAL -> "PP"
        }
        return "$prefix-${UUID.randomUUID().toString().replace("-", "").take(10).uppercase()}"
    }
}
