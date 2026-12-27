package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PaymentMethod
import com.example.data.PaymentOrder
import com.example.data.PaymentStatus
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentAmberSoft
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentEmeraldSoft
import com.example.ui.theme.AccentRose
import com.example.ui.theme.AccentRoseSoft
import com.example.ui.theme.AccentSky
import com.example.ui.theme.AccentSkySoft
import com.example.ui.theme.VioletPrimary
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun TransactionsScreen(
    ordersState: UiState<List<PaymentOrder>>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Spacer(Modifier.width(4.dp))
            Text("Transactions & Receipts", style = MaterialTheme.typography.headlineSmall)
        }

        val orders = (ordersState as? UiState.Success)?.data.orEmpty()
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (orders.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No transactions yet",
                        subtitle = "Your payment references, verification statuses, and downloadable receipts will appear here."
                    )
                }
            } else {
                items(orders, key = { it.id }) { order ->
                    val status = PaymentStatus.fromRaw(order.status)
                    val method = PaymentMethod.fromRaw(order.paymentMethod)
                    val (badgeBg, badgeColor) = statusColors(status)
                    val dateStr = order.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Pending timestamp"
                    val amountText = if (order.currency == "ETB" || method.currencyCode == "ETB") {
                        "${String.format(Locale.US, "%,.0f", order.amountEtb)} ETB"
                    } else {
                        "$${String.format(Locale.US, "%.2f", order.amountUsd)} USD"
                    }

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = VioletPrimary, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(order.courseTitle, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                }
                                Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                                    Text(
                                        text = status.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeColor,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            HorizontalDivider()
                            ReceiptRow("Reference", order.referenceNumber)
                            if (order.studentReference.isNotBlank()) {
                                ReceiptRow("Bank Receipt", order.studentReference)
                            }
                            ReceiptRow("Provider", method.label)
                            ReceiptRow("Amount", amountText)
                            ReceiptRow("Date", dateStr)
                            if (order.adminNote.isNotBlank()) {
                                ReceiptRow("Note", order.adminNote)
                            }
                            Spacer(Modifier.height(4.dp))
                            OutlinedButton(
                                onClick = {
                                    val receiptText = buildString {
                                        appendLine("VistaMindora Education — Payment Receipt")
                                        appendLine("---------------------------------------")
                                        appendLine("Course: ${order.courseTitle}")
                                        appendLine("Reference: ${order.referenceNumber}")
                                        if (order.studentReference.isNotBlank()) appendLine("Bank Receipt: ${order.studentReference}")
                                        appendLine("Provider: ${method.label}")
                                        appendLine("Amount: $amountText")
                                        appendLine("Status: ${status.label}")
                                        appendLine("Date: $dateStr")
                                    }
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Receipt ${order.referenceNumber}")
                                        putExtra(Intent.EXTRA_TEXT, receiptText)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share payment receipt"))
                                },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Share / Save Receipt")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReceiptRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}

fun statusColors(status: PaymentStatus) = when (status) {
    PaymentStatus.PAID -> AccentEmeraldSoft to AccentEmerald
    PaymentStatus.PROCESSING -> AccentSkySoft to AccentSky
    PaymentStatus.PENDING -> AccentAmberSoft to AccentAmber
    PaymentStatus.FAILED, PaymentStatus.REJECTED -> AccentRoseSoft to AccentRose
    PaymentStatus.REFUNDED -> AccentSkySoft to VioletPrimary
}
