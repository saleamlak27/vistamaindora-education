package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppConfig
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentAmberSoft
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentEmeraldSoft
import com.example.ui.theme.VioletPrimary

@Composable
fun SettingsAndSetupScreen(
    displayName: String,
    userEmail: String,
    isAdmin: Boolean,
    onOpenAdminStudio: () -> Unit,
    onOpenTransactions: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Account & Gateways",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // User Profile Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = CircleShape, color = VioletPrimary, modifier = Modifier.size(52.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = displayName.firstOrNull()?.uppercase() ?: "J",
                                    color = Color.White,
                                    style = MaterialTheme.typography.headlineSmall
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(displayName.ifBlank { "VistaMindora Learner" }, style = MaterialTheme.typography.titleLarge)
                            Text(userEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isAdmin) MaterialTheme.colorScheme.primaryContainer else AccentEmeraldSoft
                            ) {
                                Text(
                                    text = if (isAdmin) "Verified Admin" else "Google (Gmail) Learner",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isAdmin) VioletPrimary else AccentEmerald,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    if (isAdmin) {
                        Button(
                            onClick = onOpenAdminStudio,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Open Admin Course Form")
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenTransactions,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Transactions & Receipts")
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                }
            }
        }

        // Exactly the 5 requested payment credentials
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Key, contentDescription = null, tint = VioletPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("Payment Credentials Status", style = MaterialTheme.typography.titleLarge)
                    }
                    Text(
                        text = "Configure these 5 environment variables in the AI Studio Secrets panel (never commit live secrets).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider()
                    CredentialRow(
                        name = "Telebirr Key ID",
                        envKey = "TELEBIRR_KEY_ID",
                        configured = AppConfig.isTelebirrConfigured(),
                        masked = AppConfig.maskedCredential(AppConfig.telebirrKeyId, "YOUR_TELEBIRR_KEY_ID")
                    )
                    CredentialRow(
                        name = "Grey USA Bank Account",
                        envKey = "GREY_USA_BANK_ACCOUNT",
                        configured = AppConfig.isGreyUsaConfigured(),
                        masked = AppConfig.maskedCredential(AppConfig.greyUsaBankAccount, "YOUR_GREY_USA_ACCOUNT_DETAILS")
                    )
                    CredentialRow(
                        name = "PayPal Client ID",
                        envKey = "PAYPAL_CLIENT_ID",
                        configured = AppConfig.paypalClientId.isNotBlank() && !AppConfig.paypalClientId.startsWith("YOUR_"),
                        masked = AppConfig.maskedCredential(AppConfig.paypalClientId, "YOUR_PAYPAL_CLIENT_ID")
                    )
                    CredentialRow(
                        name = "PayPal Client Secret",
                        envKey = "PAYPAL_CLIENT_SECRET",
                        configured = AppConfig.paypalClientSecret.isNotBlank() && !AppConfig.paypalClientSecret.startsWith("YOUR_"),
                        masked = AppConfig.maskedCredential(AppConfig.paypalClientSecret, "YOUR_PAYPAL_CLIENT_SECRET")
                    )
                    CredentialRow(
                        name = "Ethiopian Bank (CBE)",
                        envKey = "CBE_BANK_ACCOUNT",
                        configured = AppConfig.isCbeConfigured(),
                        masked = AppConfig.maskedCredential(AppConfig.cbeBankAccount, "YOUR_CBE_ACCOUNT_NUMBER")
                    )
                }
            }
        }

        // Gateway Integration Instructions
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Gateway Integration Guide", style = MaterialTheme.typography.titleLarge)
                    GuideStep("1. Telebirr", "Register a merchant account on Ethio Telecom Telebirr Developer Portal, copy your App Key ID, and save it as TELEBIRR_KEY_ID in Secrets.")
                    GuideStep("2. CBE (Commercial Bank of Ethiopia)", "Enter your CBE merchant/personal receiving account number as CBE_BANK_ACCOUNT in Secrets. Buyers submit their FT receipt reference and admin approves in Admin Studio → Orders.")
                    GuideStep("3. Grey USA Bank Account", "Grey Business API (businessapi.grey.co) supports incoming deposit webhooks (transaction.received) and reference lookup (GET /api/v1/transactions?client_reference=...), NOT a hosted checkout redirect. Set GREY_USA_BANK_ACCOUNT for manual transfer details and deploy php-payment-module/webhook_grey.php on your server for signed webhook verification.")
                    GuideStep("4. PayPal", "Open developer.paypal.com → Apps & Credentials → Sandbox, copy Client ID & Secret, and add PAYPAL_CLIENT_ID and PAYPAL_CLIENT_SECRET in Secrets. For live production, move secrets and webhook verification to a backend server.")
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun CredentialRow(
    name: String,
    envKey: String,
    configured: Boolean,
    masked: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleSmall)
            Text(
                text = "$envKey • $masked",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (configured) AccentEmeraldSoft else AccentAmberSoft
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (configured) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = if (configured) AccentEmerald else AccentAmber,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (configured) "Set" else "Missing",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (configured) AccentEmerald else AccentAmber,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun GuideStep(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = VioletPrimary)
        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
