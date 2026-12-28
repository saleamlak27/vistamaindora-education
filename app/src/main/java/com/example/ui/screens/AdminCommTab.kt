package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Save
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.example.data.Announcement
import com.example.data.Conversation
import com.example.data.CourseDiscussion
import com.example.data.DirectoryUser
import com.example.data.MessageReport
import com.example.data.SocialMediaLink
import com.example.data.UserRole
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentAmberSoft
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentEmeraldSoft
import com.example.ui.theme.AccentRose
import com.example.ui.theme.AccentRoseSoft
import com.example.ui.theme.AccentSky
import com.example.ui.theme.AccentSkySoft
import com.example.ui.theme.VioletPrimary

@Composable
fun AdminCommTab(
    directoryUsers: List<DirectoryUser>,
    conversations: List<Conversation>,
    discussions: List<CourseDiscussion>,
    reports: List<MessageReport>,
    socialLinks: List<SocialMediaLink>,
    announcements: List<Announcement>,
    onBroadcastAnnouncement: (title: String, body: String, targetRole: String) -> Unit,
    onUpdateUserRoleOrBlock: (userId: String, role: UserRole, blocked: Boolean) -> Unit,
    onSaveSocialLink: (SocialMediaLink) -> Unit,
    onSeedDefaultSocialLinks: () -> Unit,
    onResolveReport: (reportId: String, status: String, note: String) -> Unit
) {
    var section by remember { mutableStateOf("BROADCAST") }
    var annTitle by remember { mutableStateOf("") }
    var annBody by remember { mutableStateOf("") }
    var annRole by remember { mutableStateOf("ALL") }

    val openReports = remember(reports) { reports.count { it.status == "OPEN" } }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Stats row
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Communication Overview", style = MaterialTheme.typography.titleMedium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CommStatTile("Users", directoryUsers.size.toString(), AccentSkySoft, AccentSky, Modifier.weight(1f))
                    CommStatTile("Chats", conversations.size.toString(), AccentEmeraldSoft, AccentEmerald, Modifier.weight(1f))
                    CommStatTile("Threads", discussions.size.toString(), MaterialTheme.colorScheme.primaryContainer, VioletPrimary, Modifier.weight(1f))
                    CommStatTile("Reports", openReports.toString(), if (openReports > 0) AccentRoseSoft else AccentAmberSoft, if (openReports > 0) AccentRose else AccentAmber, Modifier.weight(1f))
                }
            }
        }

        // Section switcher chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(selected = section == "BROADCAST", onClick = { section = "BROADCAST" }, label = { Text("Broadcast") })
                FilterChip(selected = section == "USERS", onClick = { section = "USERS" }, label = { Text("Users (${directoryUsers.size})") })
                FilterChip(selected = section == "SOCIAL", onClick = { section = "SOCIAL" }, label = { Text("Social Links") })
                FilterChip(selected = section == "REPORTS", onClick = { section = "REPORTS" }, label = { Text("Reports ($openReports)") })
            }
        }

        when (section) {
            "BROADCAST" -> {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Campaign, contentDescription = null, tint = VioletPrimary)
                                Spacer(Modifier.width(8.dp))
                                Text("Broadcast Announcement", style = MaterialTheme.typography.titleMedium)
                            }
                            Text("Target Role:", style = MaterialTheme.typography.labelSmall)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val roles = listOf("ALL") + UserRole.entries.map { it.name }
                                roles.forEach { r ->
                                    val label = if (r == "ALL") "All Users" else UserRole.fromRaw(r).label
                                    FilterChip(
                                        selected = annRole == r,
                                        onClick = { annRole = r },
                                        label = { Text(label) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = annTitle,
                                onValueChange = { annTitle = it.take(120) },
                                label = { Text("Announcement Title *") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("broadcast_title_input")
                            )
                            OutlinedTextField(
                                value = annBody,
                                onValueChange = { annBody = it.take(1500) },
                                label = { Text("Message Body *") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth().testTag("broadcast_body_input")
                            )
                            Button(
                                onClick = {
                                    if (annTitle.trim().length >= 3 && annBody.trim().length >= 5) {
                                        onBroadcastAnnouncement(annTitle, annBody, annRole)
                                        annTitle = ""
                                        annBody = ""
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("broadcast_send_button")
                            ) {
                                Text("Send Announcement")
                            }
                        }
                    }
                }
                items(announcements, key = { it.id }) { ann ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(ann.title, style = MaterialTheme.typography.titleSmall)
                            Text(ann.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Target: ${ann.targetRole} • By ${ann.authorName}", style = MaterialTheme.typography.labelSmall, color = VioletPrimary)
                        }
                    }
                }
            }

            "USERS" -> {
                items(directoryUsers, key = { it.userId }) { user ->
                    val currentRole = user.parsedRole
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, if (user.blocked) AccentRose.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(user.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${currentRole.label} • ${if (user.online) "Online" else "Offline"}" +
                                            if (user.blocked) " • BLOCKED" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (user.blocked) AccentRose else if (user.online) AccentEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onUpdateUserRoleOrBlock(user.userId, currentRole, !user.blocked) },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(
                                        if (user.blocked) Icons.Outlined.CheckCircle else Icons.Outlined.Block,
                                        contentDescription = null,
                                        tint = if (user.blocked) AccentEmerald else AccentRose,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (user.blocked) "Unblock" else "Block", color = if (user.blocked) AccentEmerald else AccentRose)
                                }
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                UserRole.entries.forEach { role ->
                                    FilterChip(
                                        selected = currentRole == role,
                                        onClick = { onUpdateUserRoleOrBlock(user.userId, role, user.blocked) },
                                        label = { Text(role.label) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            "SOCIAL" -> {
                item {
                    OutlinedButton(
                        onClick = onSeedDefaultSocialLinks,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Initialize / Reset Default 7 Platforms")
                    }
                }
                items(socialLinks, key = { it.id.ifBlank { it.platform } }) { link ->
                    var urlInput by remember(link.id, link.url) { mutableStateOf(link.url) }
                    var enabledState by remember(link.id, link.enabled) { mutableStateOf(link.enabled) }

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(link.label, style = MaterialTheme.typography.titleSmall)
                                Switch(checked = enabledState, onCheckedChange = { enabledState = it })
                            }
                            OutlinedTextField(
                                value = urlInput,
                                onValueChange = { urlInput = it.take(500) },
                                label = { Text("HTTPS URL") },
                                placeholder = { Text("https://...") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { onSaveSocialLink(link.copy(url = urlInput.trim(), enabled = enabledState)) },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save Link")
                            }
                        }
                    }
                }
            }

            "REPORTS" -> {
                if (reports.isEmpty()) {
                    item {
                        Text(
                            "No moderation reports submitted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(reports, key = { it.id }) { report ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, if (report.status == "OPEN") AccentRose.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${report.targetType} Report", style = MaterialTheme.typography.titleSmall)
                                    Surface(shape = RoundedCornerShape(6.dp), color = if (report.status == "OPEN") AccentRoseSoft else AccentEmeraldSoft) {
                                        Text(
                                            report.status,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (report.status == "OPEN") AccentRose else AccentEmerald,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text("By ${report.reporterName} • Reason: ${report.reason}", style = MaterialTheme.typography.bodySmall)
                                if (report.excerpt.isNotBlank()) {
                                    Text("\"${report.excerpt}\"", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (report.status == "OPEN") {
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onResolveReport(report.id, "RESOLVED", "Reviewed by admin") },
                                            shape = RoundedCornerShape(50),
                                            colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) { Text("Resolve") }
                                        OutlinedButton(
                                            onClick = { onResolveReport(report.id, "DISMISSED", "No violation found") },
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) { Text("Dismiss") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun CommStatTile(label: String, value: String, bg: Color, accent: Color, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(12.dp), color = bg.copy(alpha = 0.7f), modifier = modifier) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = accent, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
