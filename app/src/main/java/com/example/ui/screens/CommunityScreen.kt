package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Course
import com.example.data.CourseDiscussion
import com.example.data.DiscussionReply
import com.example.data.DiscussionType
import com.example.data.PaymentStatus
import com.example.data.Purchase
import com.example.data.ReportTargetType
import com.example.data.SocialMediaLink
import com.example.data.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SocialLinksFooterRow
import com.example.ui.components.openExternalUrlSafely
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentAmberSoft
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentEmeraldSoft
import com.example.ui.theme.AccentRose
import com.example.ui.theme.AccentSky
import com.example.ui.theme.AccentSkySoft
import com.example.ui.theme.VioletPrimary
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun CommunityScreen(
    isStaff: Boolean,
    courses: List<Course>,
    purchases: List<Purchase>,
    selectedCourseId: String,
    discussions: List<CourseDiscussion>,
    activeDiscussionId: String?,
    activeReplies: List<DiscussionReply>,
    socialLinks: List<SocialMediaLink>,
    onSelectCourse: (String) -> Unit,
    onOpenDiscussion: (String?) -> Unit,
    onCreateDiscussion: (Course, String, String, DiscussionType) -> Unit,
    onPostReply: (CourseDiscussion, String) -> Unit,
    onTogglePin: (CourseDiscussion) -> Unit,
    onToggleLock: (CourseDiscussion) -> Unit,
    onDeleteDiscussion: (String) -> Unit,
    onReport: (ReportTargetType, String, String, String) -> Unit,
    onOpenSocialCenter: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showNewPostDialog by remember { mutableStateOf(false) }
    var postTitle by remember { mutableStateOf("") }
    var postBody by remember { mutableStateOf("") }
    var postType by remember { mutableStateOf(DiscussionType.QUESTION) }
    var reportingTarget by remember { mutableStateOf<Triple<ReportTargetType, String, String>?>(null) }
    var reportReason by remember { mutableStateOf("") }

    val enrolledIds = remember(purchases) {
        purchases.filter { PaymentStatus.fromRaw(it.paymentStatus).isUnlocked }.map { it.courseId }.toSet()
    }
    val activeDiscussion = remember(discussions, activeDiscussionId) {
        discussions.firstOrNull { it.id == activeDiscussionId }
    }
    val dateFmt = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.US) }

    if (activeDiscussion != null) {
        BackHandler { onOpenDiscussion(null) }
        var replyDraft by remember(activeDiscussion.id) { mutableStateOf("") }
        val canReply = !activeDiscussion.locked && (isStaff || enrolledIds.contains(activeDiscussion.courseId))

        Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onOpenDiscussion(null) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to community")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(activeDiscussion.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(activeDiscussion.courseTitle, style = MaterialTheme.typography.labelSmall, color = VioletPrimary)
                }
                if (isStaff) {
                    IconButton(onClick = { onTogglePin(activeDiscussion) }) {
                        Icon(
                            Icons.Filled.PushPin,
                            contentDescription = "Pin or unpin",
                            tint = if (activeDiscussion.pinned) VioletPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onToggleLock(activeDiscussion) }) {
                        Icon(
                            if (activeDiscussion.locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                            contentDescription = "Lock or unlock"
                        )
                    }
                    IconButton(onClick = { onDeleteDiscussion(activeDiscussion.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete discussion", tint = AccentRose)
                    }
                }
            }
            HorizontalDivider()

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            DiscussionBadgeRow(activeDiscussion)
                            Text(activeDiscussion.title, style = MaterialTheme.typography.titleLarge)
                            Text(activeDiscussion.body, style = MaterialTheme.typography.bodyMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${activeDiscussion.authorName} (${UserRole.fromRaw(activeDiscussion.authorRole).label}) • ${activeDiscussion.createdAt?.toDate()?.let { dateFmt.format(it) }.orEmpty()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                IconButton(onClick = {
                                    reportingTarget = Triple(ReportTargetType.DISCUSSION, activeDiscussion.id, activeDiscussion.title)
                                    reportReason = ""
                                }) {
                                    Icon(Icons.Outlined.Flag, contentDescription = "Report post", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                item {
                    Text("Replies (${activeReplies.size})", style = MaterialTheme.typography.titleMedium)
                }

                items(activeReplies, key = { it.id }) { reply ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (reply.officialAnswer) AccentEmeraldSoft.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (reply.officialAnswer) AccentEmerald.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(reply.authorName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    UserRole.fromRaw(reply.authorRole).label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VioletPrimary
                                )
                                if (reply.officialAnswer) {
                                    Icon(Icons.Filled.Verified, contentDescription = "Official Answer", tint = AccentEmerald, modifier = Modifier.size(16.dp))
                                    Text("Teacher Response", style = MaterialTheme.typography.labelSmall, color = AccentEmerald, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(reply.body, style = MaterialTheme.typography.bodyMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    reply.createdAt?.toDate()?.let { dateFmt.format(it) }.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                IconButton(onClick = {
                                    reportingTarget = Triple(ReportTargetType.REPLY, reply.id, reply.body.take(120))
                                    reportReason = ""
                                }) {
                                    Icon(Icons.Outlined.Flag, contentDescription = "Report reply", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }

            if (canReply) {
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = replyDraft,
                            onValueChange = { replyDraft = it.take(2000) },
                            placeholder = { Text("Write a reply...") },
                            modifier = Modifier.weight(1f).testTag("discussion_reply_input")
                        )
                        Spacer(Modifier.width(6.dp))
                        IconButton(
                            onClick = {
                                if (replyDraft.isNotBlank()) {
                                    onPostReply(activeDiscussion, replyDraft)
                                    replyDraft = ""
                                }
                            },
                            modifier = Modifier.testTag("discussion_reply_send")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Post reply", tint = VioletPrimary)
                        }
                    }
                }
            } else {
                Surface(color = AccentAmberSoft, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (activeDiscussion.locked) "This thread is locked by a moderator."
                        else "Enroll in this course to join the discussion and post replies.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    } else {
        Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Course Community", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Q&A, announcements & peer learning",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = {
                        val eligible = courses.filter { isStaff || enrolledIds.contains(it.id) }
                        if (eligible.isEmpty()) {
                            onNotify("Enroll in a course (verified Paid) to start a new course discussion.")
                        } else {
                            showNewPostDialog = true
                        }
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary),
                    modifier = Modifier.height(48.dp).testTag("new_discussion_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Post")
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCourseId == "ALL",
                    onClick = { onSelectCourse("ALL") },
                    label = { Text("All Courses") }
                )
                courses.forEach { course ->
                    FilterChip(
                        selected = selectedCourseId == course.id,
                        onClick = { onSelectCourse(course.id) },
                        label = { Text(course.title, maxLines = 1) }
                    )
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (discussions.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No discussions yet",
                            subtitle = "Start a Q&A question or teacher announcement inside any enrolled course room."
                        )
                    }
                } else {
                    items(discussions, key = { it.id }) { disc ->
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (disc.pinned) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(1.dp, if (disc.pinned) VioletPrimary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().clickable { onOpenDiscussion(disc.id) }
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                DiscussionBadgeRow(disc)
                                Text(disc.title, style = MaterialTheme.typography.titleMedium)
                                Text(disc.body, style = MaterialTheme.typography.bodySmall, maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${disc.courseTitle} • ${disc.authorName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VioletPrimary
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Text("${disc.replyCount}", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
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

    if (showNewPostDialog) {
        val eligibleCourses = remember(courses, enrolledIds, isStaff) {
            courses.filter { isStaff || enrolledIds.contains(it.id) }
        }
        var targetCourse by remember {
            mutableStateOf(
                eligibleCourses.firstOrNull { it.id == selectedCourseId } ?: eligibleCourses.firstOrNull()
            )
        }
        AlertDialog(
            onDismissRequest = { showNewPostDialog = false },
            title = { Text("New Course Discussion") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val types = if (isStaff) DiscussionType.entries else listOf(DiscussionType.QUESTION, DiscussionType.DISCUSSION)
                        types.forEach { t ->
                            FilterChip(
                                selected = postType == t,
                                onClick = { postType = t },
                                label = { Text(t.label) }
                            )
                        }
                    }
                    if (eligibleCourses.size > 1) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            eligibleCourses.forEach { c ->
                                FilterChip(
                                    selected = targetCourse?.id == c.id,
                                    onClick = { targetCourse = c },
                                    label = { Text(c.title, maxLines = 1) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = postTitle,
                        onValueChange = { postTitle = it.take(140) },
                        label = { Text("Title *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = postBody,
                        onValueChange = { postBody = it.take(2000) },
                        label = { Text("Question or comment *") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val course = targetCourse
                        if (course != null && postTitle.trim().length >= 3 && postBody.trim().length >= 3) {
                            onCreateDiscussion(course, postTitle, postBody, postType)
                            postTitle = ""
                            postBody = ""
                            showNewPostDialog = false
                        }
                    }
                ) { Text("Publish") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showNewPostDialog = false }) { Text("Cancel") }
            }
        )
    }

    val reportPair = reportingTarget
    if (reportPair != null) {
        AlertDialog(
            onDismissRequest = { reportingTarget = null },
            title = { Text("Report Content") },
            text = {
                OutlinedTextField(
                    value = reportReason,
                    onValueChange = { reportReason = it.take(300) },
                    label = { Text("Reason for report *") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (reportReason.trim().length >= 3) {
                            onReport(reportPair.first, reportPair.second, reportReason.trim(), reportPair.third)
                            reportingTarget = null
                        }
                    }
                ) { Text("Submit Report", color = AccentRose) }
            },
            dismissButton = {
                TextButton(onClick = { reportingTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DiscussionBadgeRow(disc: CourseDiscussion) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        val (bg, fg) = when (DiscussionType.fromRaw(disc.type)) {
            DiscussionType.ANNOUNCEMENT -> AccentAmberSoft to AccentAmber
            DiscussionType.QUESTION -> AccentSkySoft to AccentSky
            DiscussionType.DISCUSSION -> MaterialTheme.colorScheme.primaryContainer to VioletPrimary
        }
        Surface(shape = RoundedCornerShape(6.dp), color = bg) {
            Text(
                DiscussionType.fromRaw(disc.type).label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        if (disc.pinned) {
            Icon(Icons.Filled.PushPin, contentDescription = "Pinned", tint = VioletPrimary, modifier = Modifier.size(14.dp))
        }
        if (disc.locked) {
            Icon(Icons.Outlined.Lock, contentDescription = "Locked", tint = AccentRose, modifier = Modifier.size(14.dp))
        }
    }
}
