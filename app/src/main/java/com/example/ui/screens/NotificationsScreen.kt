package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.NotificationItem
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentSky
import com.example.ui.theme.VioletPrimary
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun NotificationsScreen(
    notifications: List<NotificationItem>,
    onBack: () -> Unit,
    onMarkRead: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    var filterUnreadOnly by remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.US) }

    val displayed = remember(notifications, filterUnreadOnly) {
        if (filterUnreadOnly) notifications.filter { !it.readFlag } else notifications
    }
    val unreadCount = remember(notifications) { notifications.count { !it.readFlag } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(4.dp))
                Column {
                    Text("Notifications", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "$unreadCount unread",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (unreadCount > 0) {
                TextButton(onClick = {
                    notifications.filter { !it.readFlag }.forEach { onMarkRead(it.id) }
                }) {
                    Text("Mark all read")
                }
            }
        }

        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !filterUnreadOnly,
                onClick = { filterUnreadOnly = false },
                label = { Text("All (${notifications.size})") }
            )
            FilterChip(
                selected = filterUnreadOnly,
                onClick = { filterUnreadOnly = true },
                label = { Text("Unread ($unreadCount)") }
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (displayed.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "All caught up",
                        subtitle = "Private messages, announcements, teacher responses, discussion replies, and payment alerts appear here."
                    )
                }
            } else {
                items(displayed, key = { it.id }) { item ->
                    val (catIcon, catColor, catLabel) = when (item.category.uppercase(Locale.US)) {
                        "MESSAGE" -> Triple(Icons.Outlined.ChatBubbleOutline, AccentSky, "Message")
                        "ANNOUNCEMENT" -> Triple(Icons.Outlined.Campaign, AccentAmber, "Announcement")
                        "DISCUSSION" -> Triple(Icons.Outlined.Forum, VioletPrimary, "Discussion")
                        "PAYMENT" -> Triple(Icons.Outlined.ReceiptLong, AccentEmerald, "Payment")
                        else -> Triple(Icons.Outlined.Notifications, VioletPrimary, "Alert")
                    }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (!item.readFlag) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { if (!item.readFlag) onMarkRead(item.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                catIcon,
                                contentDescription = catLabel,
                                tint = catColor,
                                modifier = Modifier.padding(top = 2.dp, end = 10.dp).size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(shape = RoundedCornerShape(6.dp), color = catColor.copy(alpha = 0.14f)) {
                                        Text(
                                            catLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = catColor,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        item.createdAt?.toDate()?.let { dateFmt.format(it) }.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(item.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    item.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!item.readFlag) {
                                Icon(
                                    Icons.Filled.Circle,
                                    contentDescription = "Unread",
                                    tint = VioletPrimary,
                                    modifier = Modifier.padding(top = 6.dp, start = 6.dp).size(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
