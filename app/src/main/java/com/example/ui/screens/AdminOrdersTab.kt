package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PaymentAuditLog
import com.example.data.PaymentMethod
import com.example.data.PaymentOrder
import com.example.data.PaymentStatus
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

private data class PendingStatusAction(
    val order: PaymentOrder,
    val targetStatus: PaymentStatus
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminOrdersTab(
    orders: List<PaymentOrder>,
    auditLogs: List<PaymentAuditLog>,
    onLoadAuditLogs: (String) -> Unit,
    onUpdateOrderStatus: (PaymentOrder, PaymentStatus, String) -> Unit
) {
    var statusFilter by remember { mutableStateOf("ALL") }
    var providerFilter by remember { mutableStateOf("ALL") }
    var pendingAction by remember { mutableStateOf<PendingStatusAction?>(null) }
    var adminNoteInput by remember { mutableStateOf("") }
    var auditDialogOrder by remember { mutableStateOf<PaymentOrder?>(null) }
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }

    val paidUsd = remember(orders) {
        orders.filter {
            PaymentStatus.fromRaw(it.status) == PaymentStatus.PAID &&
                (it.currency == "USD" || PaymentMethod.fromRaw(it.paymentMethod).currencyCode == "USD")
        }.sumOf { it.amountUsd }
    }
    val paidEtb = remember(orders) {
        orders.filter {
            PaymentStatus.fromRaw(it.status) == PaymentStatus.PAID &&
                (it.currency == "ETB" || PaymentMethod.fromRaw(it.paymentMethod).currencyCode == "ETB")
        }.sumOf { it.amountEtb }
    }
    val pendingCount = remember(orders) {
        orders.count {
            val s = PaymentStatus.fromRaw(it.status)
            s == PaymentStatus.PENDING || s == PaymentStatus.PROCESSING
        }
    }
    val refundedOrFailedCount = remember(orders) {
        orders.count {
            val s = PaymentStatus.fromRaw(it.status)
            s == PaymentStatus.REFUNDED || s == PaymentStatus.FAILED || s == PaymentStatus.REJECTED
        }
    }

    val filteredOrders = remember(orders, statusFilter, providerFilter) {
        orders.filter { order ->
            val st = PaymentStatus.fromRaw(order.status)
            val statusOk = statusFilter == "ALL" || st.name == statusFilter
            val providerOk = providerFilter == "ALL" || order.paymentMethod == providerFilter
            statusOk && providerOk
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Payment Reports Summary
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Payment Reports", style = MaterialTheme.typography.titleMedium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportMetricCard(
                        label = "Paid USD",
                        value = "$${String.format(Locale.US, "%.2f", paidUsd)}",
                        bg = AccentEmeraldSoft,
                        accent = AccentEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    ReportMetricCard(
                        label = "Paid ETB",
                        value = "${String.format(Locale.US, "%,.0f", paidEtb)}",
                        bg = AccentEmeraldSoft,
                        accent = AccentEmerald,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportMetricCard(
                        label = "Pending / Proc.",
                        value = pendingCount.toString(),
                        bg = AccentAmberSoft,
                        accent = AccentAmber,
                        modifier = Modifier.weight(1f)
                    )
                    ReportMetricCard(
                        label = "Refund / Failed",
                        value = refundedOrFailedCount.toString(),
                        bg = AccentRoseSoft,
                        accent = AccentRose,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Status & Provider Filter Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Filter by Status", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val statuses = listOf("ALL") + PaymentStatus.entries.map { it.name }
                    statuses.forEach { key ->
                        val label = if (key == "ALL") "All" else PaymentStatus.fromRaw(key).label
                        FilterChip(
                            selected = statusFilter == key,
                            onClick = { statusFilter = key },
                            label = { Text(label) },
                            modifier = Modifier.testTag("filter_status_${key.lowercase()}")
                        )
                    }
                }
                Text("Filter by Provider", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val providers = listOf("ALL") + PaymentMethod.entries.map { it.name }
                    providers.forEach { key ->
                        val label = if (key == "ALL") "All Providers" else PaymentMethod.fromRaw(key).label
                        FilterChip(
                            selected = providerFilter == key,
                            onClick = { providerFilter = key },
                            label = { Text(label) },
                            modifier = Modifier.testTag("filter_provider_${key.lowercase()}")
                        )
                    }
                }
            }
        }

        if (filteredOrders.isEmpty()) {
            item {
                EmptyStateCard(
                    title = if (orders.isEmpty()) "No payment orders yet" else "No matching orders",
                    subtitle = if (orders.isEmpty()) {
                        "Grey USA Bank, Telebirr, CBE, and PayPal orders from learners will appear here for reconciliation."
                    } else {
                        "Adjust the status or provider filter to view other transactions."
                    }
                )
            }
        } else {
            items(filteredOrders, key = { it.id }) { order ->
                val status = PaymentStatus.fromRaw(order.status)
                val method = PaymentMethod.fromRaw(order.paymentMethod)
                val (badgeBg, badgeColor) = statusColors(status)
                val dateStr = order.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Pending"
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
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(order.courseTitle, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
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
                        Text("Buyer: ${order.userEmail}", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "${method.label} • $amountText • $dateStr",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Ref: ${order.referenceNumber}" +
                                if (order.studentReference.isNotBlank()) " • Receipt: ${order.studentReference}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = VioletPrimary
                        )
                        if (order.adminNote.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = AccentSkySoft.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Admin Note: ${order.adminNote}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        // Reconciliation & Refund Action Buttons
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (status != PaymentStatus.PAID) {
                                Button(
                                    onClick = {
                                        adminNoteInput = ""
                                        pendingAction = PendingStatusAction(order, PaymentStatus.PAID)
                                    },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                                    modifier = Modifier.height(48.dp).testTag("order_mark_paid_${order.id}")
                                ) {
                                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Verify & Paid")
                                }
                            }
                            if (status == PaymentStatus.PENDING) {
                                OutlinedButton(
                                    onClick = {
                                        adminNoteInput = ""
                                        pendingAction = PendingStatusAction(order, PaymentStatus.PROCESSING)
                                    },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Outlined.HourglassTop, contentDescription = null, modifier = Modifier.size(16.dp), tint = AccentSky)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Processing", color = AccentSky)
                                }
                            }
                            if (status == PaymentStatus.PENDING || status == PaymentStatus.PROCESSING) {
                                OutlinedButton(
                                    onClick = {
                                        adminNoteInput = ""
                                        pendingAction = PendingStatusAction(order, PaymentStatus.FAILED)
                                    },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Failed", color = AccentRose)
                                }
                                OutlinedButton(
                                    onClick = {
                                        adminNoteInput = ""
                                        pendingAction = PendingStatusAction(order, PaymentStatus.REJECTED)
                                    },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Reject", color = AccentRose)
                                }
                            }
                            if (status == PaymentStatus.PAID) {
                                OutlinedButton(
                                    onClick = {
                                        adminNoteInput = ""
                                        pendingAction = PendingStatusAction(order, PaymentStatus.REFUNDED)
                                    },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.height(48.dp).testTag("order_refund_${order.id}")
                                ) {
                                    Text("Refund", color = VioletPrimary)
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    auditDialogOrder = order
                                    onLoadAuditLogs(order.id)
                                },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.height(48.dp).testTag("order_audit_${order.id}")
                            ) {
                                Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Audit Trail")
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    // Confirm Status Transition + Optional Admin Note Dialog
    val action = pendingAction
    if (action != null) {
        val statusLabel = action.targetStatus.label
        AlertDialog(
            onDismissRequest = { pendingAction = null },
            title = { Text("Mark Order as $statusLabel?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = when (action.targetStatus) {
                            PaymentStatus.PAID -> "This verifies ${action.order.referenceNumber} and unlocks the course PDF/ZIP for ${action.order.userEmail}."
                            PaymentStatus.REFUNDED -> "This refunds ${action.order.referenceNumber} and revokes course file download access."
                            else -> "Update ${action.order.referenceNumber} to $statusLabel. Course stays locked until marked Paid."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = adminNoteInput,
                        onValueChange = { adminNoteInput = it.take(400) },
                        label = { Text("Admin verification note (optional)") },
                        placeholder = { Text("e.g., Confirmed Grey inflow / bank ref") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("admin_note_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateOrderStatus(action.order, action.targetStatus, adminNoteInput.trim())
                        pendingAction = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = when (action.targetStatus) {
                            PaymentStatus.PAID -> AccentEmerald
                            PaymentStatus.REJECTED, PaymentStatus.FAILED -> AccentRose
                            else -> VioletPrimary
                        }
                    ),
                    modifier = Modifier.testTag("confirm_status_update_button")
                ) {
                    Text("Confirm $statusLabel")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingAction = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Immutable Audit Trail Viewer Dialog
    val auditOrder = auditDialogOrder
    if (auditOrder != null) {
        AlertDialog(
            onDismissRequest = { auditDialogOrder = null },
            icon = { Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = VioletPrimary) },
            title = { Text("Audit Trail: ${auditOrder.referenceNumber}") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (auditLogs.isEmpty()) {
                        Text(
                            text = "No audit entries loaded yet for this order.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        auditLogs.forEach { log ->
                            val logDate = log.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Just now"
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${log.previousStatus.ifBlank { "NEW" }} → ${PaymentStatus.fromRaw(log.newStatus).label}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = VioletPrimary
                                    )
                                    Text(
                                        text = "${log.actorEmail} • $logDate",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (log.note.isNotBlank()) {
                                        Text(text = log.note, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { auditDialogOrder = null }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun ReportMetricCard(
    label: String,
    value: String,
    bg: Color,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, color = accent, fontWeight = FontWeight.Bold)
        }
    }
}
