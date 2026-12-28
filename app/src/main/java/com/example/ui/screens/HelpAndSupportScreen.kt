package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.SocialMediaLink
import com.example.ui.components.SocialLinksFooterRow
import com.example.ui.components.openExternalUrlSafely
import com.example.ui.theme.AccentSky
import com.example.ui.theme.VioletPrimary

@Composable
fun HelpAndSupportScreen(
    socialLinks: List<SocialMediaLink>,
    onBack: (() -> Unit)?,
    onStartSupportChat: () -> Unit,
    onOpenSocialCenter: () -> Unit,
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
                .padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
            Spacer(Modifier.width(4.dp))
            Text("Help & Support", style = MaterialTheme.typography.headlineSmall)
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = VioletPrimary, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Direct Support", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "Reach our administrators, registrars, or teachers in real time.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            onClick = onStartSupportChat,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("support_start_chat_button")
                        ) {
                            Text("Start In-App Support Chat")
                        }
                        OutlinedButton(
                            onClick = {
                                val tg = socialLinks.firstOrNull { it.platform == "TELEGRAM_DIRECT" }?.url
                                    ?.ifBlank { "https://t.me/VistaMindora" } ?: "https://t.me/VistaMindora"
                                openExternalUrlSafely(context, tg, onNotify)
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("support_telegram_direct_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = AccentSky, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Chat with VistaMindora (@VistaMindora)")
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.HelpOutline, contentDescription = null, tint = VioletPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("Frequently Asked Questions", style = MaterialTheme.typography.titleMedium)
                        }
                        FaqRow(
                            "How do I unlock a purchased course?",
                            "After completing Grey USA Bank, Telebirr, or CBE transfer, enter your receipt reference. Once an admin verifies payment as Paid, the PDF/ZIP unlocks in My Courses."
                        )
                        FaqRow(
                            "Who can post in course discussions?",
                            "Verified enrolled learners, teachers, and administrators can ask questions, comment, and reply inside each course's discussion room."
                        )
                        FaqRow(
                            "How do I report abusive messages?",
                            "Tap the flag/report icon next to any chat message or community post. Reports are reviewed by administrators inside Admin Studio."
                        )
                    }
                }
            }

            item {
                SocialLinksFooterRow(
                    links = socialLinks,
                    onLinkClick = { openExternalUrlSafely(context, it.url, onNotify) },
                    onOpenSocialCenter = onOpenSocialCenter
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun FaqRow(question: String, answer: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(question, style = MaterialTheme.typography.titleSmall, color = VioletPrimary)
        Text(answer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
