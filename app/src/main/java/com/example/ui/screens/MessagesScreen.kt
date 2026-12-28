package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ChatAttachment
import com.example.data.ChatMessage
import com.example.data.Conversation
import com.example.data.DirectoryUser
import com.example.data.FileAssetHelper
import com.example.data.ReportTargetType
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentRose
import com.example.ui.theme.VioletPrimary
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun MessagesScreen(
    myUid: String,
    conversations: List<Conversation>,
    directoryUsers: List<DirectoryUser>,
    activeConversationId: String?,
    activeMessages: List<ChatMessage>,
    pendingAttachment: ChatAttachment?,
    onOpenConversation: (Conversation) -> Unit,
    onCloseConversation: () -> Unit,
    onStartConversation: (DirectoryUser, String) -> Unit,
    onSendMessage: (String) -> Unit,
    onTypingChange: (Boolean) -> Unit,
    onPickAttachment: (Uri) -> Unit,
    onClearAttachment: () -> Unit,
    onReportMessage: (ChatMessage, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var search by remember { mutableStateOf("") }
    var showNewChatDialog by remember { mutableStateOf(false) }
    var reportingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var reportReason by remember { mutableStateOf("") }

    val activeConversation = remember(conversations, activeConversationId) {
        conversations.firstOrNull { it.id == activeConversationId }
    }
    val filteredConvs = remember(conversations, search, myUid) {
        val q = search.trim()
        if (q.isEmpty()) conversations
        else conversations.filter {
            it.otherParticipantName(myUid).contains(q, ignoreCase = true) ||
                it.topic.contains(q, ignoreCase = true) ||
                it.lastMessage.contains(q, ignoreCase = true)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val twoPane = maxWidth >= 720.dp

        if (twoPane) {
            Row(modifier = Modifier.fillMaxSize()) {
                ConversationListPane(
                    myUid = myUid,
                    search = search,
                    onSearchChange = { search = it },
                    conversations = filteredConvs,
                    directoryUsers = directoryUsers,
                    selectedId = activeConversationId,
                    onSelect = onOpenConversation,
                    onNewChat = { showNewChatDialog = true },
                    modifier = Modifier.width(320.dp).fillMaxHeight()
                )
                HorizontalDivider(modifier = Modifier.width(1.dp).fillMaxHeight())
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (activeConversation != null) {
                        ChatThreadPane(
                            myUid = myUid,
                            conversation = activeConversation,
                            messages = activeMessages,
                            directoryUsers = directoryUsers,
                            pendingAttachment = pendingAttachment,
                            showBackButton = false,
                            onBack = onCloseConversation,
                            onSend = onSendMessage,
                            onTypingChange = onTypingChange,
                            onPickAttachment = onPickAttachment,
                            onClearAttachment = onClearAttachment,
                            onReportMessage = { reportingMessage = it; reportReason = "" }
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                            EmptyStateCard(
                                title = "Select a conversation",
                                subtitle = "Message teachers, administrators, registrars, finance officers, or students in real time.",
                                buttonText = "Start New Chat",
                                onButtonClick = { showNewChatDialog = true }
                            )
                        }
                    }
                }
            }
        } else {
            if (activeConversation != null) {
                BackHandler { onCloseConversation() }
                ChatThreadPane(
                    myUid = myUid,
                    conversation = activeConversation,
                    messages = activeMessages,
                    directoryUsers = directoryUsers,
                    pendingAttachment = pendingAttachment,
                    showBackButton = true,
                    onBack = onCloseConversation,
                    onSend = onSendMessage,
                    onTypingChange = onTypingChange,
                    onPickAttachment = onPickAttachment,
                    onClearAttachment = onClearAttachment,
                    onReportMessage = { reportingMessage = it; reportReason = "" }
                )
            } else {
                ConversationListPane(
                    myUid = myUid,
                    search = search,
                    onSearchChange = { search = it },
                    conversations = filteredConvs,
                    directoryUsers = directoryUsers,
                    selectedId = null,
                    onSelect = onOpenConversation,
                    onNewChat = { showNewChatDialog = true },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    if (showNewChatDialog) {
        val others = remember(directoryUsers, myUid) {
            directoryUsers.filter { it.userId != myUid && !it.blocked }
        }
        AlertDialog(
            onDismissRequest = { showNewChatDialog = false },
            title = { Text("Start New Conversation") },
            text = {
                Column(modifier = Modifier.heightIn(max = 360.dp)) {
                    if (others.isEmpty()) {
                        Text(
                            "No other registered users yet. Once teachers or learners sign in, they appear here.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(others, key = { it.userId }) { user ->
                                Surface(
                                    onClick = {
                                        showNewChatDialog = false
                                        val topic = if (user.parsedRole.isStaff) "${user.parsedRole.label} Support" else "Direct Message"
                                        onStartConversation(user, topic)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        UserAvatarDot(name = user.displayName, online = user.online)
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(user.displayName, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "${user.parsedRole.label} • ${if (user.online) "Online" else "Offline"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (user.online) AccentEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNewChatDialog = false }) { Text("Close") }
            }
        )
    }

    val msgToReport = reportingMessage
    if (msgToReport != null) {
        AlertDialog(
            onDismissRequest = { reportingMessage = null },
            title = { Text("Report Message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Report this message from ${msgToReport.senderName} to administrators.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = reportReason,
                        onValueChange = { reportReason = it.take(300) },
                        label = { Text("Reason *") },
                        placeholder = { Text("Spam, harassment, inappropriate content...") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (reportReason.trim().length >= 3) {
                            onReportMessage(msgToReport, reportReason.trim())
                            reportingMessage = null
                        }
                    }
                ) {
                    Text("Submit Report", color = AccentRose)
                }
            },
            dismissButton = {
                TextButton(onClick = { reportingMessage = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ConversationListPane(
    myUid: String,
    search: String,
    onSearchChange: (String) -> Unit,
    conversations: List<Conversation>,
    directoryUsers: List<DirectoryUser>,
    selectedId: String?,
    onSelect: (Conversation) -> Unit,
    onNewChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.US) }

    Column(modifier = modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Messages", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Real-time private chat",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onNewChat,
                modifier = Modifier.testTag("new_chat_button")
            ) {
                Icon(Icons.Filled.AddComment, contentDescription = "Start new conversation", tint = VioletPrimary)
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = search,
            onValueChange = onSearchChange,
            placeholder = { Text("Search conversations") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            ),
            modifier = Modifier.fillMaxWidth().testTag("search_conversations_input")
        )
        Spacer(Modifier.height(10.dp))

        if (conversations.isEmpty()) {
            EmptyStateCard(
                title = "No messages yet",
                subtitle = "Start a private chat with a teacher, registrar, finance officer, or administrator.",
                buttonText = "New Conversation",
                onButtonClick = onNewChat
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(conversations, key = { it.id }) { conv ->
                    val otherId = conv.otherParticipantId(myUid)
                    val online = otherId?.let { id -> directoryUsers.firstOrNull { it.userId == id }?.online } ?: false
                    val unread = conv.unreadFor(myUid)
                    val isSelected = selectedId == conv.id
                    val role = conv.otherParticipantRole(myUid)
                    val timeText = (conv.lastMessageAt ?: conv.updatedAt)?.toDate()?.let { timeFmt.format(it) }.orEmpty()

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            else MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, if (isSelected) VioletPrimary else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().clickable { onSelect(conv) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatarDot(name = conv.otherParticipantName(myUid), online = online)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        conv.otherParticipantName(myUid),
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(timeText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(role.label, style = MaterialTheme.typography.labelSmall, color = VioletPrimary)
                                Text(
                                    text = if (conv.isOtherTyping(myUid)) "Typing..." else conv.lastMessage.ifBlank { conv.topic },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontStyle = if (conv.isOtherTyping(myUid)) FontStyle.Italic else FontStyle.Normal,
                                    color = if (conv.isOtherTyping(myUid)) AccentEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            if (unread > 0) {
                                Spacer(Modifier.width(6.dp))
                                Badge(containerColor = VioletPrimary) { Text("$unread") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatThreadPane(
    myUid: String,
    conversation: Conversation,
    messages: List<ChatMessage>,
    directoryUsers: List<DirectoryUser>,
    pendingAttachment: ChatAttachment?,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    onTypingChange: (Boolean) -> Unit,
    onPickAttachment: (Uri) -> Unit,
    onClearAttachment: () -> Unit,
    onReportMessage: (ChatMessage) -> Unit
) {
    var draft by remember(conversation.id) { mutableStateOf("") }
    val listState = rememberLazyListState()
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.US) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPickAttachment(uri)
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onPickAttachment(uri)
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val otherId = conversation.otherParticipantId(myUid)
    val otherOnline = otherId?.let { id -> directoryUsers.firstOrNull { it.userId == id }?.online } ?: false

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBackButton) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to messages")
                    }
                }
                UserAvatarDot(name = conversation.otherParticipantName(myUid), online = otherOnline)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(conversation.otherParticipantName(myUid), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = when {
                            conversation.isOtherTyping(myUid) -> "Typing..."
                            otherOnline -> "${conversation.otherParticipantRole(myUid).label} • Online"
                            else -> "${conversation.otherParticipantRole(myUid).label} • Offline"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (conversation.isOtherTyping(myUid) || otherOnline) AccentEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        HorizontalDivider()

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            if (messages.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        Text(
                            "Say hello! Messages sync in real time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == myUid
                    val bubbleBg = if (isMine) VioletPrimary else MaterialTheme.colorScheme.surface
                    val textColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
                    val timeStr = msg.createdAt?.toDate()?.let { timeFmt.format(it) } ?: ""

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        if (!isMine) {
                            IconButton(
                                onClick = { onReportMessage(msg) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Outlined.Flag, contentDescription = "Report message", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 18.dp,
                                topEnd = 18.dp,
                                bottomStart = if (isMine) 18.dp else 4.dp,
                                bottomEnd = if (isMine) 4.dp else 18.dp
                            ),
                            color = bubbleBg,
                            border = if (isMine) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.widthIn(max = 280.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (!isMine) {
                                    Text(
                                        msg.senderName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = VioletPrimary
                                    )
                                }
                                if (msg.hasAttachment) {
                                    if (msg.isImageAttachment) {
                                        val bmp = remember(msg.attachmentBase64) {
                                            FileAssetHelper.decodeBase64Bitmap(msg.attachmentBase64)
                                        }
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = msg.attachmentName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(140.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                            )
                                        }
                                    } else {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Outlined.InsertDriveFile, contentDescription = null, tint = textColor, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                "${msg.attachmentName} (${FileAssetHelper.formatFileSize(msg.attachmentSizeBytes)})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = textColor
                                            )
                                        }
                                    }
                                }
                                if (msg.text.isNotBlank()) {
                                    Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = textColor)
                                }
                                Row(
                                    modifier = Modifier.align(Alignment.End),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        timeStr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = textColor.copy(alpha = 0.72f)
                                    )
                                    if (isMine) {
                                        val seen = msg.readBy.size > 1 || conversation.unreadFor(otherId.orEmpty()) == 0
                                        Icon(
                                            imageVector = if (seen) Icons.Filled.DoneAll else Icons.Outlined.Done,
                                            contentDescription = if (seen) "Read" else "Sent",
                                            tint = if (seen) Color(0xFFA7F3D0) else Color.White.copy(alpha = 0.7f),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (pendingAttachment != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Attached: ${pendingAttachment.fileName} (${FileAssetHelper.formatFileSize(pendingAttachment.sizeBytes)})",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearAttachment) {
                        Icon(Icons.Outlined.Close, contentDescription = "Remove attachment")
                    }
                }
            }
        }

        // Composer Row
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                ) {
                    Icon(Icons.Outlined.Image, contentDescription = "Attach image", tint = VioletPrimary)
                }
                IconButton(
                    onClick = {
                        filePicker.launch(arrayOf("application/pdf", "application/zip", "text/plain"))
                    }
                ) {
                    Icon(Icons.Outlined.AttachFile, contentDescription = "Attach file", tint = VioletPrimary)
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = {
                        draft = it.take(2000)
                        onTypingChange(it.isNotBlank())
                    },
                    placeholder = { Text("Write a message...") },
                    maxLines = 3,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.weight(1f).testTag("chat_message_input")
                )
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = {
                        if (draft.isNotBlank() || pendingAttachment != null) {
                            onSend(draft)
                            draft = ""
                        }
                    },
                    modifier = Modifier.testTag("chat_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message", tint = VioletPrimary)
                }
            }
        }
    }
}

@Composable
private fun UserAvatarDot(name: String, online: Boolean) {
    Box(modifier = Modifier.size(44.dp)) {
        Surface(shape = CircleShape, color = VioletPrimary, modifier = Modifier.fillMaxSize()) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    name.firstOrNull()?.uppercase() ?: "U",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
        Icon(
            imageVector = Icons.Filled.Circle,
            contentDescription = if (online) "Online" else "Offline",
            tint = if (online) AccentEmerald else Color.Gray,
            modifier = Modifier
                .size(13.dp)
                .align(Alignment.BottomEnd)
                .background(MaterialTheme.colorScheme.surface, CircleShape)
                .padding(1.dp)
        )
    }
}
