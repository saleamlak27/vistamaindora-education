package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SocialMediaLink
import com.example.data.UrlSanitizer
import com.example.ui.components.openExternalUrlSafely
import com.example.ui.components.shareGenericContent
import com.example.ui.components.socialPlatformIcon
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentAmberSoft
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentEmeraldSoft
import com.example.ui.theme.VioletPrimary

@Composable
fun SocialMediaScreen(
    links: List<SocialMediaLink>,
    isAdmin: Boolean,
    onBack: (() -> Unit)?,
    onOpenAdminSocialConfig: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (onBack != null) BackHandler { onBack() }
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
                Column(modifier = Modifier.padding(start = if (onBack == null) 4.dp else 0.dp)) {
                    Text("Social Media Center", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Official VistaMindora Education channels",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (isAdmin) {
                IconButton(onClick = onOpenAdminSocialConfig, modifier = Modifier.testTag("manage_social_links_button")) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Manage social links", tint = VioletPrimary)
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Grow With Our Tech & Business Community", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Join daily tech updates, video tutorials, study groups, and direct mentorship on Telegram and YouTube.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = {
                                shareGenericContent(
                                    context,
                                    "Join VistaMindora Education",
                                    "Learn tech & business skills with VistaMindora Education!\nCommunity: https://t.me/VistaMindoraEducation\nChat: https://t.me/VistaMindora\nYouTube: https://www.youtube.com/@schools-of-Tech-Business_Group"
                                )
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary),
                            modifier = Modifier.height(48.dp).testTag("share_community_button")
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Share Community")
                        }
                    }
                }
            }

            items(links, key = { it.id.ifBlank { it.platform } }) { link ->
                val (icon, tint) = socialPlatformIcon(link.platform)
                val safeUrl = UrlSanitizer.normalizeExternalUrl(link.url)
                val configured = link.enabled && safeUrl.isNotEmpty()

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(tint.copy(alpha = 0.14f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = link.label, tint = tint, modifier = Modifier.size(24.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(link.label, style = MaterialTheme.typography.titleMedium)
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (configured) AccentEmeraldSoft else AccentAmberSoft
                                ) {
                                    Text(
                                        text = if (configured) "Active" else "Pending URL",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (configured) AccentEmerald else AccentAmber,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (safeUrl.isNotEmpty()) safeUrl else "Add URL in Admin Studio → Social Links",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        if (configured) {
                            OutlinedButton(
                                onClick = { openExternalUrlSafely(context, safeUrl, onNotify) },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.height(48.dp).testTag("open_social_${link.platform.lowercase()}")
                            ) {
                                Text("Open")
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        } else if (isAdmin) {
                            OutlinedButton(
                                onClick = onOpenAdminSocialConfig,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Add URL")
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
