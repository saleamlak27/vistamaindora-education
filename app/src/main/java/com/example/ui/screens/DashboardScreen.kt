package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Course
import com.example.data.PaymentStatus
import com.example.data.Purchase
import com.example.data.SocialMediaLink
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.BrandLogoBadge
import com.example.ui.components.CircularMetricCard
import com.example.ui.components.CourseCatalogCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MyCourseDashboardCard
import com.example.ui.components.SocialLinksFooterRow
import com.example.ui.components.TelegramCommunitySection
import com.example.ui.components.WeeklySplineChart
import com.example.ui.components.openExternalUrlSafely
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentSky
import com.example.ui.theme.VioletPrimary
import java.util.Locale

@Composable
fun DashboardScreen(
    isAdmin: Boolean,
    userEmail: String,
    userProfileState: UiState<UserProfile?>,
    coursesState: UiState<List<Course>>,
    purchasesState: UiState<List<Purchase>>,
    bookmarks: Set<String>,
    socialLinks: List<SocialMediaLink>,
    unreadNotificationCount: Int,
    searchQuery: String,
    selectedCategory: String,
    onSearchChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onBookmarkToggle: (String) -> Unit,
    onOpenCourseDetail: (Course) -> Unit,
    onOpenMyCourses: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSocialCenter: () -> Unit,
    onOpenAdminForm: () -> Unit,
    onOpenSettings: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showFilterChips by remember { mutableStateOf(false) }

    val profile = (userProfileState as? UiState.Success)?.data
    val allCourses = (coursesState as? UiState.Success)?.data.orEmpty()
    val purchases = (purchasesState as? UiState.Success)?.data.orEmpty()
    val ownedIds = remember(purchases) { purchases.map { it.courseId }.toSet() }

    val categories = remember(allCourses) {
        val dynamic = allCourses.map { it.category.trim().uppercase(Locale.US) }.filter { it.isNotBlank() }.distinct().sorted()
        listOf("ALL") + dynamic
    }

    val filteredCourses = remember(allCourses, searchQuery, selectedCategory) {
        allCourses.filter { course ->
            val matchesCat = selectedCategory == "ALL" || course.category.equals(selectedCategory, ignoreCase = true)
            val q = searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                course.title.contains(q, ignoreCase = true) ||
                course.description.contains(q, ignoreCase = true) ||
                course.instructorName.contains(q, ignoreCase = true) ||
                course.category.contains(q, ignoreCase = true)
            matchesCat && matchesQuery
        }
    }

    val completedCount = remember(purchases) { purchases.count { it.completed } }
    val inProgressCount = remember(purchases) {
        purchases.count { !it.completed && PaymentStatus.fromRaw(it.paymentStatus).isUnlocked }
    }
    val totalPurchased = purchases.size
    val totalHoursText = remember(profile) {
        val mins = profile?.totalLearningMinutes ?: 0L
        if (mins < 60L) "${mins}m" else "${mins / 60L}h"
    }
    val streakDays = profile?.dailyStreak ?: 0L

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BrandLogoBadge(sizeDp = 40)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "VistaMindora Education",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (isAdmin) "Admin • $userEmail" else (profile?.displayName ?: userEmail.substringBefore("@")),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotificationCount > 0) {
                                    Badge { Text("$unreadNotificationCount") }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = "Notifications",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Surface(
                        onClick = onOpenSettings,
                        shape = CircleShape,
                        color = VioletPrimary,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("profile_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val initial = (profile?.displayName ?: userEmail).firstOrNull()?.uppercase() ?: "J"
                            Text(
                                text = initial,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        }

        // Search + Filter Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search courses, topics, or instructors") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = VioletPrimary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("search_courses_input")
                )
                Surface(
                    onClick = { showFilterChips = !showFilterChips },
                    shape = RoundedCornerShape(14.dp),
                    color = if (showFilterChips || selectedCategory != "ALL") VioletPrimary else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("filter_toggle_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = "Filter by category",
                            tint = if (showFilterChips || selectedCategory != "ALL") Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            if (showFilterChips && categories.size > 1) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        val selected = selectedCategory == cat
                        FilterChip(
                            selected = selected,
                            onClick = { onCategoryChange(cat) },
                            label = { Text(cat) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VioletPrimary,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }
        }

        // Hero Banner matching reference aesthetic
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 8.8f)
                ) {
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_hero_banner)
                    } else null
                    AsyncImage(
                        model = R.drawable.img_hero_banner,
                        contentDescription = "VistaMindora Education online courses banner",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Subtle left readability gradient
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0f to Color(0xCC4B1EC9),
                                    0.58f to Color(0x705F33E1),
                                    1f to Color.Transparent
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "VISTAMINDORA EDUCATION",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Sharpen Your Skills\nWith Professional Courses",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            modifier = Modifier.fillMaxWidth(0.68f)
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { if (isAdmin) onOpenAdminForm() else onOpenMyCourses() },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = VioletPrimary
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("hero_cta_button")
                        ) {
                            Text(
                                text = if (isAdmin) "Upload Course" else "My Courses",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = if (isAdmin) Icons.Filled.Add else Icons.Filled.PlayCircleFilled,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2x2 Learning Metrics Grid (100% live from Firestore!)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularMetricCard(
                        valueText = "$completedCount/$totalPurchased",
                        label = "Courses\ncompleted",
                        progress = if (totalPurchased == 0) 0f else completedCount.toFloat() / totalPurchased,
                        ringColor = VioletPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    CircularMetricCard(
                        valueText = "$inProgressCount/$totalPurchased",
                        label = "Courses\nin progress",
                        progress = if (totalPurchased == 0) 0f else inProgressCount.toFloat() / totalPurchased,
                        ringColor = AccentSky,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularMetricCard(
                        valueText = totalHoursText,
                        label = "Total learning\ntime",
                        progress = ((profile?.totalLearningMinutes ?: 0L) / 600f).coerceIn(0f, 1f),
                        ringColor = AccentEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    CircularMetricCard(
                        valueText = "${streakDays}d",
                        label = "Daily Learning\nStreak",
                        progress = (streakDays / 30f).coerceIn(0f, 1f),
                        ringColor = AccentAmber,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // My Courses section
        if (purchases.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "My Courses",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(onClick = onOpenMyCourses) {
                        Text("See all")
                    }
                }
                Spacer(Modifier.height(6.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(purchases.take(6), key = { it.courseId }) { purchase ->
                        MyCourseDashboardCard(
                            purchase = purchase,
                            onActionClick = onOpenMyCourses,
                            modifier = Modifier.width(248.dp)
                        )
                    }
                }
            }
        }

        // Courses Catalog header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedCategory == "ALL") "Available Courses" else "$selectedCategory Courses",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (isAdmin) {
                    TextButton(
                        onClick = onOpenAdminForm,
                        modifier = Modifier.testTag("admin_add_course_shortcut")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Course")
                    }
                }
            }
        }

        // Courses list / loading / error / empty state
        when (coursesState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = VioletPrimary)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    EmptyStateCard(
                        title = "Couldn't load courses",
                        subtitle = coursesState.message
                    )
                }
            }
            is UiState.Success -> {
                if (filteredCourses.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = if (allCourses.isEmpty()) "No courses uploaded yet" else "No matching courses",
                            subtitle = if (allCourses.isEmpty() && isAdmin) {
                                "Open the Admin Form to upload your first course PDF or ZIP directly from your phone."
                            } else if (allCourses.isEmpty()) {
                                "New courses published by the VistaMindora Education admin will appear here automatically."
                            } else {
                                "Try a different search keyword or clear your category filter."
                            },
                            buttonText = if (allCourses.isEmpty() && isAdmin) "Open Admin Form" else if (searchQuery.isNotEmpty() || selectedCategory != "ALL") "Clear Filters" else null,
                            onButtonClick = if (allCourses.isEmpty() && isAdmin) onOpenAdminForm else {
                                {
                                    onSearchChange("")
                                    onCategoryChange("ALL")
                                }
                            }
                        )
                    }
                } else {
                    items(filteredCourses, key = { it.id }) { course ->
                        CourseCatalogCard(
                            course = course,
                            isBookmarked = bookmarks.contains(course.id),
                            isOwned = ownedIds.contains(course.id),
                            onBookmarkClick = { onBookmarkToggle(course.id) },
                            onOpenCourse = { onOpenCourseDetail(course) }
                        )
                    }
                }
            }
        }

        // Statistics Spline Chart
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Your statistics",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Learning Hours • This Week",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = VioletPrimary
                        ) {
                            Text(
                                text = "Weekly",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    WeeklySplineChart(
                        weeklyMinutes = profile?.weeklyMinutes ?: List(7) { 0L }
                    )
                }
            }
        }

        // Promo card matching bottom-right reference card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isAdmin) "Manage Store & Gateways" else "Learn even more!",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (isAdmin) {
                                "Upload PDF/ZIP course packages from local storage and verify CBE bank transfers."
                            } else {
                                "Purchase with Telebirr, CBE Bank, Grey USA Bank, or PayPal for instant PDF/ZIP downloads."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { if (isAdmin) onOpenAdminForm() else onOpenSettings() },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(if (isAdmin) "Admin Studio" else "Payment Setup")
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_promo_megaphone)
                    } else null
                    AsyncImage(
                        model = R.drawable.img_promo_megaphone,
                        contentDescription = "VistaMindora Education announcement",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(92.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                }
            }
        }

        // Official Telegram Education Community section
        item {
            TelegramCommunitySection(
                socialLinks = socialLinks,
                onOpenExternal = { url -> openExternalUrlSafely(context, url, onNotify) }
            )
        }

        // Social Media Footer
        item {
            SocialLinksFooterRow(
                links = socialLinks,
                onLinkClick = { openExternalUrlSafely(context, it.url, onNotify) },
                onOpenSocialCenter = onOpenSocialCenter
            )
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}
