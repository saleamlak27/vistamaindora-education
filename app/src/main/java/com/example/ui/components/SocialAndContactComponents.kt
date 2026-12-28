package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Course
import com.example.data.SocialMediaLink
import com.example.data.UrlSanitizer
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentRose
import com.example.ui.theme.AccentSky
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.VioletDark
import com.example.ui.theme.VioletPrimary
import java.util.Locale

fun socialPlatformIcon(platform: String): Pair<ImageVector, Color> = when (platform.uppercase(Locale.US)) {
    "TELEGRAM_COMMUNITY" -> Icons.Filled.Forum to AccentSky
    "TELEGRAM_DIRECT" -> Icons.AutoMirrored.Filled.Send to AccentSky
    "YOUTUBE" -> Icons.Filled.PlayArrow to AccentRose
    "FACEBOOK" -> Icons.Filled.Public to Color(0xFF1877F2)
    "INSTAGRAM" -> Icons.Filled.CameraAlt to Color(0xFFE1306C)
    "TIKTOK" -> Icons.Filled.MusicNote to Color(0xFF111827)
    "WHATSAPP" -> Icons.AutoMirrored.Filled.Chat to AccentEmerald
    else -> Icons.Filled.Public to VioletPrimary
}

fun openExternalUrlSafely(context: Context, rawUrl: String, onNotify: (String) -> Unit) {
    val safeUrl = UrlSanitizer.normalizeExternalUrl(rawUrl)
    if (safeUrl.isEmpty()) {
        onNotify("This social link is not configured yet. Ask the admin to add it in Admin Studio.")
        return
    }
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        onNotify("No app available to open $safeUrl")
    }
}

const val OFFICIAL_TELEGRAM_CONTACT_URL = "https://t.me/VistaMindora"
const val OFFICIAL_TELEGRAM_CONTACT_USERNAME = "@VistaMindora"
const val OFFICIAL_TELEGRAM_COMMUNITY_URL = "https://t.me/VistaMindoraEducation"
const val OFFICIAL_TELEGRAM_COMMUNITY_USERNAME = "@VistaMindoraEducation"

fun shareCourseIntent(context: Context, course: Course) {
    val shareText = buildString {
        appendLine("Check out \"${course.title}\" on VistaMindora Education!")
        appendLine(course.description.take(180))
        appendLine("Price: $${String.format(Locale.US, "%.2f", course.priceUsd)} / ${String.format(Locale.US, "%,.0f", course.priceEtb)} ETB")
        appendLine("Community: $OFFICIAL_TELEGRAM_COMMUNITY_URL")
        appendLine("Chat: $OFFICIAL_TELEGRAM_CONTACT_URL")
        appendLine("YouTube: https://www.youtube.com/@schools-of-Tech-Business_Group")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, course.title)
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(intent, "Share course"))
}

fun shareGenericContent(context: Context, title: String, message: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, message)
    }
    context.startActivity(Intent.createChooser(intent, "Share with community"))
}

@Composable
fun SocialLinksFooterRow(
    links: List<SocialMediaLink>,
    onLinkClick: (SocialMediaLink) -> Unit,
    onOpenSocialCenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val active = remember(links) {
        links.filter { it.enabled && UrlSanitizer.normalizeExternalUrl(it.url).isNotEmpty() }
    }
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Connect With Us", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "VistaMindora Education official channels",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onOpenSocialCenter) {
                    Text("All links")
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                active.forEach { link ->
                    val (icon, tint) = socialPlatformIcon(link.platform)
                    Surface(
                        onClick = { onLinkClick(link) },
                        shape = RoundedCornerShape(50),
                        color = tint.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, tint.copy(alpha = 0.3f)),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(icon, contentDescription = link.label, tint = tint, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(link.label.replace(" Channel", ""), style = MaterialTheme.typography.labelMedium, color = tint, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelegramCommunitySection(
    socialLinks: List<SocialMediaLink>,
    onOpenExternal: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val contactUrl = remember(socialLinks) {
        socialLinks.firstOrNull { it.platform == "TELEGRAM_DIRECT" && it.enabled }
            ?.url?.let { UrlSanitizer.normalizeExternalUrl(it) }
            .orEmpty()
            .ifBlank { OFFICIAL_TELEGRAM_CONTACT_URL }
    }
    val communityUrl = remember(socialLinks) {
        socialLinks.firstOrNull { it.platform == "TELEGRAM_COMMUNITY" && it.enabled }
            ?.url?.let { UrlSanitizer.normalizeExternalUrl(it) }
            .orEmpty()
            .ifBlank { OFFICIAL_TELEGRAM_COMMUNITY_URL }
    }
    val purposes = remember {
        listOf(
            "Student community",
            "Course announcements",
            "Educational resources",
            "Learning discussions",
            "Academic updates"
        )
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("telegram_community_section"),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF0F172A),
                            Color(0xFF1E293B),
                            VioletDark
                        )
                    )
                )
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = TelegramBlue.copy(alpha = 0.22f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            tint = Color(0xFF7DD3FC),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Official Telegram • $OFFICIAL_TELEGRAM_COMMUNITY_USERNAME",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF7DD3FC)
                        )
                    }
                }

                Text(
                    text = "Join the VistaMindora Learning Community",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Text(
                    text = "Connect with learners, discover educational opportunities, receive learning updates, and grow together with VistaMindora Education.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFCBD5E1)
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    purposes.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onOpenExternal(contactUrl) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TelegramBlue,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_chat_vistamindora")
                            .semantics {
                                contentDescription = "Chat with VistaMindora on Telegram ($OFFICIAL_TELEGRAM_CONTACT_USERNAME)"
                            }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Chat with VistaMindora", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { onOpenExternal(communityUrl) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = VioletDark
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_join_education_community")
                            .semantics {
                                contentDescription = "Join VistaMindora Education Community on Telegram ($OFFICIAL_TELEGRAM_COMMUNITY_USERNAME)"
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Forum,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Join Education Community", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingContactWidget(
    socialLinks: List<SocialMediaLink>,
    onStartSupportChat: () -> Unit,
    onOpenExternal: (String) -> Unit,
    onOpenSocialCenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val telegramUrl = remember(socialLinks) {
        socialLinks.firstOrNull { it.platform == "TELEGRAM_DIRECT" && it.enabled }
            ?.url?.let { UrlSanitizer.normalizeExternalUrl(it) }
            .orEmpty()
            .ifBlank { OFFICIAL_TELEGRAM_CONTACT_URL }
    }

    FloatingActionButton(
        onClick = { onOpenExternal(telegramUrl) },
        containerColor = TelegramBlue,
        contentColor = Color.White,
        shape = CircleShape,
        modifier = modifier
            .size(56.dp)
            .clip(CircleShape)
            .testTag("floating_telegram_button")
            .semantics {
                contentDescription = "Chat with VistaMindora on Telegram ($OFFICIAL_TELEGRAM_CONTACT_USERNAME)"
            }
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Send,
            contentDescription = "Chat with VistaMindora on Telegram",
            modifier = Modifier.size(26.dp)
        )
    }
}

@Composable
private fun QuickContactRow(
    icon: ImageVector,
    color: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(color.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
