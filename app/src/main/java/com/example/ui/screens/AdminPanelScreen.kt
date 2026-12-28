package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Announcement
import com.example.data.AppConfig
import com.example.data.Conversation
import com.example.data.Course
import com.example.data.CourseDiscussion
import com.example.data.DirectoryUser
import com.example.data.FileAssetHelper
import com.example.data.MessageReport
import com.example.data.PaymentAuditLog
import com.example.data.PaymentOrder
import com.example.data.PaymentStatus
import com.example.data.SocialMediaLink
import com.example.data.UiState
import com.example.data.UserRole
import com.example.ui.components.CourseCoverImage
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentEmeraldSoft
import com.example.ui.theme.AccentRose
import com.example.ui.theme.VioletPrimary
import com.example.viewmodel.AdminUploadState
import java.util.Locale

@Composable
fun AdminPanelScreen(
    isAdmin: Boolean,
    coursesState: UiState<List<Course>>,
    ordersState: UiState<List<PaymentOrder>>,
    auditLogs: List<PaymentAuditLog>,
    uploadState: AdminUploadState,
    onPickCourseAsset: (android.net.Uri) -> Unit,
    onPickCoverImage: (android.net.Uri) -> Unit,
    onResetForm: (String) -> Unit,
    onSaveCourse: (
        existingCourse: Course?,
        title: String,
        description: String,
        category: String,
        instructorName: String,
        instructorRole: String,
        priceUsd: String,
        priceEtb: String,
        durationHours: String,
        rating: String,
        published: Boolean
    ) -> Unit,
    onDeleteCourse: (Course) -> Unit,
    onLoadAuditLogs: (String) -> Unit,
    onUpdateOrderStatus: (PaymentOrder, PaymentStatus, String) -> Unit,
    directoryUsers: List<DirectoryUser>,
    conversations: List<Conversation>,
    discussions: List<CourseDiscussion>,
    reports: List<MessageReport>,
    socialLinks: List<SocialMediaLink>,
    announcements: List<Announcement>,
    onBroadcastAnnouncement: (String, String, String) -> Unit,
    onUpdateUserRoleOrBlock: (String, UserRole, Boolean) -> Unit,
    onSaveSocialLink: (SocialMediaLink) -> Unit,
    onSeedDefaultSocialLinks: () -> Unit,
    onResolveReport: (String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isAdmin) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = VioletPrimary, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(12.dp))
            Text("Admin Access Only", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Sign in with ${AppConfig.ADMIN_EMAIL} to open the course upload form and verify orders.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingCourse by remember { mutableStateOf<Course?>(null) }

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("JAVA") }
    var instructorName by remember { mutableStateOf("") }
    var instructorRole by remember { mutableStateOf("") }
    var priceUsd by remember { mutableStateOf("") }
    var priceEtb by remember { mutableStateOf("") }
    var durationHours by remember { mutableStateOf("") }
    var rating by remember { mutableStateOf("5.0") }
    var published by remember { mutableStateOf(true) }

    // Clear form after successful save
    LaunchedEffect(uploadState.savedSuccess) {
        if (uploadState.savedSuccess) {
            editingCourse = null
            title = ""
            description = ""
            category = "JAVA"
            instructorName = ""
            instructorRole = ""
            priceUsd = ""
            priceEtb = ""
            durationHours = ""
            rating = "5.0"
            published = true
        }
    }

    // Zero-permission Android Photo Picker for cover image
    val coverPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickCoverImage(uri)
    }

    // Zero-permission SAF OpenDocument picker for local PDF or ZIP course asset
    val assetPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onPickCourseAsset(uri)
    }

    val courses = (coursesState as? UiState.Success)?.data.orEmpty()
    val orders = (ordersState as? UiState.Success)?.data.orEmpty()
    val pendingOrdersCount = orders.count {
        val status = PaymentStatus.fromRaw(it.status)
        status == PaymentStatus.PENDING || status == PaymentStatus.PROCESSING
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = "Admin Studio",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Upload PDF/ZIP courses, reconcile Grey / Telebirr / CBE / PayPal orders & audit trails",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SecondaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(if (editingCourse == null) "Form" else "Edit") },
                modifier = Modifier.testTag("admin_tab_form")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Courses (${courses.size})") },
                modifier = Modifier.testTag("admin_tab_courses")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text(if (pendingOrdersCount > 0) "Orders ($pendingOrdersCount)" else "Orders") },
                modifier = Modifier.testTag("admin_tab_orders")
            )
            Tab(
                selected = selectedTab == 3,
                onClick = { selectedTab = 3 },
                text = { Text("Comm") },
                modifier = Modifier.testTag("admin_tab_comm")
            )
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (editingCourse == null) "Add New Course" else "Editing: ${editingCourse?.title}",
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    if (editingCourse != null) {
                                        IconButton(onClick = {
                                            editingCourse = null
                                            title = ""
                                            description = ""
                                            category = "JAVA"
                                            instructorName = ""
                                            instructorRole = ""
                                            priceUsd = ""
                                            priceEtb = ""
                                            durationHours = ""
                                            rating = "5.0"
                                            published = true
                                            onResetForm("")
                                        }) {
                                            Icon(Icons.Outlined.Close, contentDescription = "Cancel edit")
                                        }
                                    }
                                }

                                // Cover image preview & Photo Picker button
                                CourseCoverImage(
                                    coverBase64 = uploadState.coverImageBase64.ifBlank { editingCourse?.coverImageBase64.orEmpty() },
                                    category = category,
                                    title = title.ifBlank { "Course Cover" },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 8f)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            coverPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("pick_cover_image_button")
                                    ) {
                                        Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Cover Image")
                                    }
                                    Button(
                                        onClick = {
                                            assetPickerLauncher.launch(
                                                arrayOf("application/pdf", "application/zip", "application/x-zip-compressed")
                                            )
                                        },
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = VioletPrimary
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("pick_pdf_zip_button")
                                    ) {
                                        Icon(Icons.Outlined.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("PDF / ZIP")
                                    }
                                }

                                // Selected file chip
                                val assetInfo = uploadState.selectedAsset?.let {
                                    "${it.fileName} • ${FileAssetHelper.formatFileSize(it.sizeBytes)} (${it.chunksBase64.size} chunks)"
                                } ?: editingCourse?.let {
                                    "Current file: ${it.assetFileName} (${FileAssetHelper.formatFileSize(it.assetSizeBytes)})"
                                }
                                if (assetInfo != null) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = AccentEmeraldSoft.copy(alpha = 0.7f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Outlined.UploadFile, contentDescription = null, tint = AccentEmerald)
                                            Spacer(Modifier.width(8.dp))
                                            Text(assetInfo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = title,
                                    onValueChange = { title = it },
                                    label = { Text("Course Title *") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("admin_title_input")
                                )
                                OutlinedTextField(
                                    value = description,
                                    onValueChange = { description = it },
                                    label = { Text("Description (min 10 chars) *") },
                                    minLines = 3,
                                    maxLines = 5,
                                    modifier = Modifier.fillMaxWidth().testTag("admin_desc_input")
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = category,
                                        onValueChange = { category = it },
                                        label = { Text("Category *") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("admin_category_input")
                                    )
                                    OutlinedTextField(
                                        value = durationHours,
                                        onValueChange = { durationHours = it },
                                        label = { Text("Hours") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(0.7f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = instructorName,
                                        onValueChange = { instructorName = it },
                                        label = { Text("Instructor *") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("admin_instructor_input")
                                    )
                                    OutlinedTextField(
                                        value = rating,
                                        onValueChange = { rating = it },
                                        label = { Text("Rating (0-5)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(0.7f)
                                    )
                                }
                                OutlinedTextField(
                                    value = instructorRole,
                                    onValueChange = { instructorRole = it },
                                    label = { Text("Instructor Role (optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = priceUsd,
                                        onValueChange = { priceUsd = it },
                                        label = { Text("Price (USD) *") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("admin_price_usd_input")
                                    )
                                    OutlinedTextField(
                                        value = priceEtb,
                                        onValueChange = { priceEtb = it },
                                        label = { Text("Price (ETB) *") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("admin_price_etb_input")
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("Publish Immediately", style = MaterialTheme.typography.titleSmall)
                                        Text("Visible to all signed-in learners", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = published, onCheckedChange = { published = it })
                                }

                                if (uploadState.error != null) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = uploadState.error,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }

                                if (uploadState.isUploading) {
                                    LinearProgressIndicator(
                                        progress = { uploadState.uploadProgress.coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                                        color = VioletPrimary
                                    )
                                    Text(
                                        text = uploadState.statusMessage.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VioletPrimary
                                    )
                                }

                                Button(
                                    onClick = {
                                        onSaveCourse(
                                            editingCourse,
                                            title,
                                            description,
                                            category,
                                            instructorName,
                                            instructorRole,
                                            priceUsd,
                                            priceEtb,
                                            durationHours,
                                            rating,
                                            published
                                        )
                                    },
                                    enabled = !uploadState.isUploading,
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("admin_save_course_button")
                                ) {
                                    Text(if (editingCourse == null) "Upload & Publish Course" else "Save Changes")
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }

            1 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (courses.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No courses in catalog",
                                subtitle = "Switch to Course Form to upload your first course PDF or ZIP.",
                                buttonText = "Open Course Form",
                                onButtonClick = { selectedTab = 0 }
                            )
                        }
                    } else {
                        items(courses, key = { it.id }) { course ->
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CourseCoverImage(
                                        coverBase64 = course.coverImageBase64,
                                        category = course.category,
                                        title = course.title,
                                        modifier = Modifier.size(72.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(course.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                        Text(
                                            text = "$${String.format(Locale.US, "%.0f", course.priceUsd)} • ${String.format(Locale.US, "%,.0f", course.priceEtb)} ETB",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = VioletPrimary
                                        )
                                        Text(
                                            text = "${course.assetFileName} • ${if (course.published) "Published" else "Draft"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    IconButton(onClick = {
                                        editingCourse = course
                                        title = course.title
                                        description = course.description
                                        category = course.category
                                        instructorName = course.instructorName
                                        instructorRole = course.instructorRole
                                        priceUsd = course.priceUsd.toString()
                                        priceEtb = course.priceEtb.toString()
                                        durationHours = course.durationHours.toString()
                                        rating = course.rating.toString()
                                        published = course.published
                                        onResetForm(course.coverImageBase64)
                                        selectedTab = 0
                                    }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit course", tint = VioletPrimary)
                                    }
                                    IconButton(onClick = { onDeleteCourse(course) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete course", tint = AccentRose)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> AdminOrdersTab(
                orders = orders,
                auditLogs = auditLogs,
                onLoadAuditLogs = onLoadAuditLogs,
                onUpdateOrderStatus = onUpdateOrderStatus
            )

            3 -> AdminCommTab(
                directoryUsers = directoryUsers,
                conversations = conversations,
                discussions = discussions,
                reports = reports,
                socialLinks = socialLinks,
                announcements = announcements,
                onBroadcastAnnouncement = onBroadcastAnnouncement,
                onUpdateUserRoleOrBlock = onUpdateUserRoleOrBlock,
                onSaveSocialLink = onSaveSocialLink,
                onSeedDefaultSocialLinks = onSeedDefaultSocialLinks,
                onResolveReport = onResolveReport
            )
        }
    }
}
