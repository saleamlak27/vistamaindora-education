package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Course
import com.example.data.FileAssetHelper
import com.example.data.PaymentMethod
import com.example.data.PaymentProviderRegistry
import com.example.data.PaymentStatus
import com.example.data.Purchase
import com.example.ui.components.CourseCoverImage
import com.example.ui.components.shareCourseIntent
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentAmberSoft
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentEmeraldSoft
import com.example.ui.theme.VioletPrimary
import com.example.viewmodel.CheckoutState
import java.util.Locale

@Composable
fun CourseDetailAndCheckoutScreen(
    course: Course,
    existingPurchase: Purchase?,
    checkoutState: CheckoutState,
    onBack: () -> Unit,
    onStartPayPal: () -> Unit,
    onCapturePayPal: () -> Unit,
    onSubmitManualPayment: (PaymentMethod, String, String) -> Unit,
    onGoToMyCourses: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    var selectedMethod by remember { mutableStateOf(PaymentMethod.GREY_USA) }
    var studentRefInput by remember { mutableStateOf("") }
    // Deterministic unique payment reference per provider selection
    val uniqueOrderRef = remember(course.id, selectedMethod) {
        PaymentProviderRegistry.generateUniqueReference(selectedMethod)
    }

    val provider = PaymentProviderRegistry.get(selectedMethod)
    val isZip = course.assetMimeType.contains("zip", ignoreCase = true) ||
        course.assetFileName.endsWith(".zip", ignoreCase = true)
    val existingStatus = existingPurchase?.let { PaymentStatus.fromRaw(it.paymentStatus) }
    val localFile = remember(course.id, course.assetFileName, checkoutState.savedFile, existingPurchase?.localFileSaved) {
        checkoutState.savedFile?.internalFile
            ?: FileAssetHelper.getLocalCourseFile(context, course.id, course.assetFileName)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("checkout_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(4.dp))
                Text("Course Details & Checkout", style = MaterialTheme.typography.titleLarge)
            }
            IconButton(
                onClick = { shareCourseIntent(context, course) },
                modifier = Modifier.testTag("share_course_button")
            ) {
                Icon(Icons.Outlined.Share, contentDescription = "Share course", tint = VioletPrimary)
            }
        }

        // Course Summary Card
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                CourseCoverImage(
                    coverBase64 = course.coverImageBase64,
                    category = course.category,
                    title = course.title,
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                        Text(
                            text = course.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = VioletPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(String.format(Locale.US, "%.1f", course.rating), style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(text = course.title, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(6.dp))
                Text(course.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetaChip(
                        icon = if (isZip) Icons.Outlined.FolderZip else Icons.Outlined.Description,
                        text = "${if (isZip) "ZIP" else "PDF"} • ${FileAssetHelper.formatFileSize(course.assetSizeBytes)}"
                    )
                    MetaChip(
                        icon = Icons.Outlined.Schedule,
                        text = "${String.format(Locale.US, "%.1f", course.durationHours)} hrs"
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text("Instructor", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(course.instructorName, style = MaterialTheme.typography.titleSmall)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("$${String.format(Locale.US, "%.2f", course.priceUsd)}", style = MaterialTheme.typography.headlineSmall, color = VioletPrimary)
                        Text("${String.format(Locale.US, "%,.0f", course.priceEtb)} ETB", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Prevent duplicate checkout when already Paid or Pending/Processing
        if (existingStatus?.blocksDuplicateCheckout == true || checkoutState.completedPurchase) {
            val unlocked = existingStatus?.isUnlocked == true || checkoutState.unlocked
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (unlocked) AccentEmeraldSoft.copy(alpha = 0.55f) else AccentAmberSoft.copy(alpha = 0.55f)
                ),
                border = BorderStroke(
                    1.dp,
                    if (unlocked) AccentEmerald.copy(alpha = 0.4f) else AccentAmber.copy(alpha = 0.4f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (unlocked) Icons.Filled.CheckCircle else Icons.Outlined.HourglassTop,
                            contentDescription = null,
                            tint = if (unlocked) AccentEmerald else AccentAmber,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (unlocked) "Course Unlocked (Paid)" else "Verification Pending",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    Text(
                        text = checkoutState.statusText.ifBlank {
                            if (unlocked) {
                                "Your verified payment unlocks this course PDF/ZIP."
                            } else {
                                "Your existing order (${existingPurchase?.transactionRef.orEmpty()}) is ${existingStatus?.label}. Duplicate orders are blocked until resolved."
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (checkoutState.error != null) {
                        Text(checkoutState.error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    if (unlocked && localFile != null) {
                        Button(
                            onClick = {
                                FileAssetHelper.openCourseFile(context, localFile, course.assetMimeType)
                                    .onFailure { onNotify(it.message ?: "No viewer app found for this file.") }
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("open_downloaded_course_button")
                        ) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Open ${if (isZip) "ZIP" else "PDF"} File")
                        }
                    }
                    OutlinedButton(
                        onClick = onGoToMyCourses,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Go to My Courses")
                    }
                }
            }
            return@Column
        }

        // Modular Payment Provider Selector
        Text("Select Payment Provider", style = MaterialTheme.typography.titleLarge)
        PaymentProviderRegistry.all().forEach { item ->
            val selected = selectedMethod == item.method
            val icon = when (item.method) {
                PaymentMethod.GREY_USA, PaymentMethod.CBE -> Icons.Outlined.AccountBalance
                PaymentMethod.TELEBIRR -> Icons.Outlined.PhoneAndroid
                PaymentMethod.PAYPAL -> Icons.Outlined.Payments
            }
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) VioletPrimary else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedMethod = item.method }
                    .testTag("payment_method_${item.method.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = selected, onClick = { selectedMethod = item.method })
                    Icon(icon, contentDescription = null, tint = VioletPrimary, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${item.method.label} (${item.method.currencyCode})", style = MaterialTheme.typography.titleMedium)
                        Text(item.method.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (item.supportsAutomatedCheckout) AccentEmeraldSoft else AccentAmberSoft
                    ) {
                        Text(
                            text = if (item.supportsAutomatedCheckout) "API" else "Manual",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.supportsAutomatedCheckout) AccentEmerald else AccentAmber,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Provider Instructions & Reference Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${provider.method.label} Payment Instructions", style = MaterialTheme.typography.titleMedium)

                // Unique generated payment reference
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Your Unique Payment Reference", style = MaterialTheme.typography.labelSmall)
                            Text(uniqueOrderRef, style = MaterialTheme.typography.titleMedium, color = VioletPrimary)
                            Text(provider.accountDetails, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Payment Reference", uniqueOrderRef))
                            onNotify("Reference copied: $uniqueOrderRef")
                        }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy reference")
                        }
                    }
                }

                Text(provider.instructions, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                if (provider.method == PaymentMethod.PAYPAL && provider.supportsAutomatedCheckout) {
                    if (checkoutState.payPalApproveUrl != null) {
                        OutlinedButton(
                            onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(checkoutState.payPalApproveUrl)))
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Outlined.OpenInBrowser, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Open PayPal Approval Page")
                        }
                        Button(
                            onClick = onCapturePayPal,
                            enabled = !checkoutState.isProcessing,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            Text("Verify PayPal Capture & Unlock")
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = studentRefInput,
                        onValueChange = { studentRefInput = it },
                        label = { Text("Bank / Transfer Reference ID *") },
                        placeholder = { Text(provider.referencePlaceholder) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("payment_ref_input")
                    )
                }

                if (checkoutState.error != null) {
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(checkoutState.error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                    }
                }

                if (checkoutState.isProcessing) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LinearProgressIndicator(
                            progress = { if (checkoutState.downloadProgress > 0f) checkoutState.downloadProgress else 0.35f },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                            color = VioletPrimary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = VioletPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text(checkoutState.statusText, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                val showPrimaryCta = !(provider.method == PaymentMethod.PAYPAL && checkoutState.payPalApproveUrl != null)
                if (showPrimaryCta) {
                    Button(
                        onClick = {
                            if (provider.method == PaymentMethod.PAYPAL && provider.supportsAutomatedCheckout) {
                                onStartPayPal()
                            } else {
                                if (studentRefInput.trim().length < 4) {
                                    onNotify("Enter your transfer receipt/reference ID (at least 4 characters).")
                                } else {
                                    onSubmitManualPayment(provider.method, uniqueOrderRef, studentRefInput.trim())
                                }
                            }
                        },
                        enabled = !checkoutState.isProcessing,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary),
                        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("complete_payment_button")
                    ) {
                        Icon(Icons.Outlined.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        val amountText = if (provider.method.currencyCode == "ETB") {
                            "${String.format(Locale.US, "%,.0f", course.priceEtb)} ETB"
                        } else {
                            "$${String.format(Locale.US, "%.2f", course.priceUsd)} USD"
                        }
                        val label = if (provider.method == PaymentMethod.PAYPAL && provider.supportsAutomatedCheckout) {
                            "Start PayPal Checkout ($amountText)"
                        } else {
                            "Submit Transfer for Verification ($amountText)"
                        }
                        Text(label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun MetaChip(icon: ImageVector, text: String) {
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = VioletPrimary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(text, style = MaterialTheme.typography.labelMedium)
        }
    }
}
