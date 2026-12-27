package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.FileAssetHelper
import com.example.data.PaymentStatus
import com.example.data.Purchase
import com.example.data.UiState
import com.example.ui.components.CourseCoverImage
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentAmberSoft
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.VioletPrimary

@Composable
fun MyCoursesScreen(
    purchasesState: UiState<List<Purchase>>,
    activeDownloadCourseId: String?,
    activeDownloadProgress: Float,
    onRedownload: (Purchase) -> Unit,
    onUpdateProgress: (courseId: String, progress: Int, minutes: Long) -> Unit,
    onBrowseCatalog: () -> Unit,
    onOpenTransactions: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("My Courses", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        text = "PDF & ZIP materials unlock after verified Paid confirmation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onOpenTransactions,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Outlined.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Receipts")
                }
            }
        }

        when (purchasesState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = VioletPrimary)
                }
            }
            is UiState.Error -> item {
                EmptyStateCard(title = "Unable to load purchases", subtitle = purchasesState.message)
            }
            is UiState.Success -> {
                if (purchasesState.data.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No courses yet",
                            subtitle = "Purchase a course and once payment is verified as Paid, your PDF or ZIP unlocks automatically.",
                            buttonText = "Browse Courses",
                            onButtonClick = onBrowseCatalog
                        )
                    }
                } else {
                    items(purchasesState.data, key = { it.courseId }) { purchase ->
                        val isDownloading = activeDownloadCourseId == purchase.courseId
                        val localFile = remember(purchase.courseId, purchase.assetFileName, purchase.localFileSaved) {
                            FileAssetHelper.getLocalCourseFile(context, purchase.courseId, purchase.assetFileName)
                        }
                        val status = PaymentStatus.fromRaw(purchase.paymentStatus)
                        val (badgeBg, badgeColor) = statusColors(status)
                        var sliderValue by remember(purchase.courseId, purchase.progressPercent) {
                            mutableFloatStateOf(purchase.progressPercent.toFloat())
                        }

                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CourseCoverImage(
                                        coverBase64 = purchase.coverImageBase64,
                                        category = purchase.courseCategory,
                                        title = purchase.courseTitle,
                                        modifier = Modifier.width(104.dp).aspectRatio(4f / 3f)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                                            Text(
                                                text = status.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = badgeColor,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(purchase.courseTitle, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                                        Text("${purchase.paymentMethod} • Ref: ${purchase.transactionRef}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                        Text("${purchase.assetFileName} (${FileAssetHelper.formatFileSize(purchase.assetSizeBytes)})", style = MaterialTheme.typography.labelSmall, color = VioletPrimary, maxLines = 1)
                                    }
                                }

                                if (!status.isUnlocked) {
                                    Spacer(Modifier.height(12.dp))
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = AccentAmberSoft.copy(alpha = 0.55f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Outlined.HourglassTop, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = when (status) {
                                                    PaymentStatus.PENDING, PaymentStatus.PROCESSING -> "Awaiting payment verification. File download unlocks once marked Paid."
                                                    PaymentStatus.REFUNDED -> "This order was refunded. Course access is locked."
                                                    else -> "Payment was ${status.label.lowercase()}. Open Receipts for details."
                                                },
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                } else {
                                    Spacer(Modifier.height(12.dp))
                                    if (isDownloading) {
                                        LinearProgressIndicator(
                                            progress = { activeDownloadProgress.coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                                            color = VioletPrimary
                                        )
                                        Text("Downloading ${(activeDownloadProgress * 100).toInt()}%...", style = MaterialTheme.typography.labelSmall, color = VioletPrimary)
                                    } else {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            if (localFile != null) {
                                                Button(
                                                    onClick = {
                                                        FileAssetHelper.openCourseFile(context, localFile, purchase.assetMimeType)
                                                            .onFailure { onNotify(it.message ?: "Install a PDF/ZIP viewer to open this file.") }
                                                    },
                                                    shape = RoundedCornerShape(50),
                                                    colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary),
                                                    modifier = Modifier.weight(1f).height(48.dp).testTag("open_file_${purchase.courseId}")
                                                ) {
                                                    Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Open File")
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = { onRedownload(purchase) },
                                                shape = RoundedCornerShape(50),
                                                modifier = Modifier.weight(1f).height(48.dp).testTag("download_file_${purchase.courseId}")
                                            ) {
                                                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(if (localFile != null) "Re-download" else "Download")
                                            }
                                        }
                                    }

                                    Spacer(Modifier.height(12.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Progress: ${sliderValue.toInt()}%", style = MaterialTheme.typography.labelMedium)
                                        if (purchase.completed) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Completed", style = MaterialTheme.typography.labelSmall, color = AccentEmerald)
                                            }
                                        }
                                    }
                                    Slider(
                                        value = sliderValue,
                                        onValueChange = { sliderValue = it },
                                        onValueChangeFinished = {
                                            val minutes = if (sliderValue.toInt() > purchase.progressPercent.toInt()) 15L else 0L
                                            onUpdateProgress(purchase.courseId, sliderValue.toInt(), minutes)
                                        },
                                        valueRange = 0f..100f,
                                        colors = SliderDefaults.colors(thumbColor = VioletPrimary, activeTrackColor = VioletPrimary)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
