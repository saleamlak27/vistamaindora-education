package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.CommunicationRepository
import com.example.data.Course
import com.example.data.ExamRepository
import com.example.data.JavaGoatRepository
import com.example.data.ReportTargetType
import com.example.data.UiState
import com.example.ui.components.BrandLogoBadge
import com.example.ui.components.FloatingContactWidget
import com.example.ui.components.openExternalUrlSafely
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.CourseDetailAndCheckoutScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExamsScreen
import com.example.ui.screens.HelpAndSupportScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.MyCoursesScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.SettingsAndSetupScreen
import com.example.ui.screens.SocialMediaScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.JavaGoatTheme
import com.example.ui.theme.VioletPrimary
import com.example.viewmodel.CommunicationViewModel
import com.example.viewmodel.ExamViewModel
import com.example.viewmodel.JavaGoatViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME("Dashboard", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    MY_COURSES("My Courses", Icons.Filled.MenuBook, Icons.Outlined.MenuBook, "nav_my_courses"),
    EXAMS("Exams", Icons.Filled.Quiz, Icons.Outlined.Quiz, "nav_exams"),
    MESSAGES("Messages", Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat, "nav_messages"),
    COMMUNITY("Community", Icons.Filled.Forum, Icons.Outlined.Forum, "nav_community"),
    NOTIFICATIONS("Notifications", Icons.Filled.Notifications, Icons.Outlined.Notifications, "nav_notifications"),
    SOCIAL("Social Media", Icons.Filled.Public, Icons.Outlined.Public, "nav_social"),
    SUPPORT("Help & Support", Icons.Filled.SupportAgent, Icons.Outlined.SupportAgent, "nav_support"),
    ADMIN("Admin", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "nav_admin"),
    SETTINGS("Gateways", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JavaGoatTheme {
                JavaGoatRoot()
            }
        }
    }
}

@Composable
private fun JavaGoatRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = currentUser!!.uid
        val email = currentUser?.email.orEmpty()
        val displayName = currentUser?.displayName.orEmpty()
        key(uid) {
            AuthenticatedJavaGoatApp(
                currentUserId = uid,
                userEmail = email,
                userDisplayName = displayName
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedJavaGoatApp(
    currentUserId: String,
    userEmail: String,
    userDisplayName: String
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val vm: JavaGoatViewModel = viewModel(
        key = "core_$currentUserId",
        factory = viewModelFactory {
            initializer { JavaGoatViewModel(JavaGoatRepository(context.applicationContext)) }
        }
    )
    val commVm: CommunicationViewModel = viewModel(
        key = "comm_$currentUserId",
        factory = viewModelFactory {
            initializer { CommunicationViewModel(CommunicationRepository(context.applicationContext)) }
        }
    )
    val examVm: ExamViewModel = viewModel(
        key = "exam_$currentUserId",
        factory = viewModelFactory {
            initializer { ExamViewModel(ExamRepository(context.applicationContext), false) }
        }
    )

    // Keep real-time online/offline presence in sync with app lifecycle
    DisposableEffect(lifecycleOwner, commVm) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> commVm.setOnlinePresence(true)
                Lifecycle.Event.ON_STOP -> commVm.setOnlinePresence(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val userProfileState by vm.userProfileState.collectAsStateWithLifecycle()
    val coursesState by vm.coursesState.collectAsStateWithLifecycle()
    val purchasesState by vm.purchasesState.collectAsStateWithLifecycle()
    val bookmarks by vm.bookmarksState.collectAsStateWithLifecycle()
    val notifications by vm.notificationsState.collectAsStateWithLifecycle()
    val ordersState by vm.ordersState.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by vm.selectedCategory.collectAsStateWithLifecycle()
    val checkoutState by vm.checkoutState.collectAsStateWithLifecycle()
    val adminUploadState by vm.adminUploadState.collectAsStateWithLifecycle()
    val activeDownloadCourseId by vm.activeDownloadCourseId.collectAsStateWithLifecycle()
    val activeDownloadProgress by vm.activeDownloadProgress.collectAsStateWithLifecycle()
    val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()

    val directoryUsers by commVm.directoryUsers.collectAsStateWithLifecycle()
    val socialLinks by commVm.socialLinks.collectAsStateWithLifecycle()
    val conversations by commVm.conversations.collectAsStateWithLifecycle()
    val activeConversationId by commVm.activeConversationId.collectAsStateWithLifecycle()
    val activeMessages by commVm.activeMessages.collectAsStateWithLifecycle()
    val pendingAttachment by commVm.pendingAttachment.collectAsStateWithLifecycle()
    val discussions by commVm.discussions.collectAsStateWithLifecycle()
    val selectedCourseFilter by commVm.selectedCourseFilter.collectAsStateWithLifecycle()
    val activeDiscussionId by commVm.activeDiscussionId.collectAsStateWithLifecycle()
    val activeReplies by commVm.activeReplies.collectAsStateWithLifecycle()
    val reports by commVm.reports.collectAsStateWithLifecycle()
    val announcements by commVm.announcements.collectAsStateWithLifecycle()

    val examsList by examVm.exams.collectAsStateWithLifecycle()
    val examAttempts by examVm.attempts.collectAsStateWithLifecycle()
    val selectedExamQuestions by examVm.selectedQuestions.collectAsStateWithLifecycle()
    val activeExamAttempt by examVm.activeAttempt.collectAsStateWithLifecycle()
    val activeExamResult by examVm.activeResult.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(vm) {
        vm.snackbarEvents.collectLatest { message -> snackbarHostState.showSnackbar(message) }
    }
    LaunchedEffect(commVm) {
        commVm.events.collectLatest { message -> snackbarHostState.showSnackbar(message) }
    }
    LaunchedEffect(examVm) {
        examVm.events.collectLatest { message -> snackbarHostState.showSnackbar(message) }
    }

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var activeCourseDetail by remember { mutableStateOf<Course?>(null) }
    var showTransactions by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }

    val canManageAdmin = vm.isAdmin || commVm.isCurrentUserAdminOrMod()
    val isStaff = vm.isAdmin || commVm.isCurrentUserStaff()
    LaunchedEffect(isStaff) { examVm.updateStaffAccess(isStaff) }

    val railTabs = remember(canManageAdmin) {
        buildList {
            add(AppTab.HOME)
            add(AppTab.MY_COURSES)
            add(AppTab.EXAMS)
            add(AppTab.MESSAGES)
            add(AppTab.COMMUNITY)
            add(AppTab.NOTIFICATIONS)
            add(AppTab.SOCIAL)
            add(AppTab.SUPPORT)
            if (canManageAdmin) add(AppTab.ADMIN)
            add(AppTab.SETTINGS)
        }
    }

    val unreadNotifCount = remember(notifications) { notifications.count { !it.readFlag } }
    val unreadMsgCount = remember(conversations, commVm.myUid) {
        conversations.sumOf { it.unreadFor(commVm.myUid) }
    }
    val purchasesList = (purchasesState as? UiState.Success)?.data.orEmpty()
    val coursesList = (coursesState as? UiState.Success)?.data.orEmpty()
    val notify: (String) -> Unit = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val showFloatingWidget = activeCourseDetail == null &&
            !showTransactions &&
            currentTab in setOf(AppTab.HOME, AppTab.COMMUNITY, AppTab.SUPPORT, AppTab.SOCIAL)

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (showFloatingWidget) {
                    FloatingContactWidget(
                        socialLinks = socialLinks,
                        onStartSupportChat = {
                            currentTab = AppTab.MESSAGES
                            commVm.startSupportConversation()
                        },
                        onOpenExternal = { url -> openExternalUrlSafely(context, url, notify) },
                        onOpenSocialCenter = { currentTab = AppTab.SOCIAL }
                    )
                }
            },
            bottomBar = {
                if (!useRail && activeCourseDetail == null && !showTransactions) {
                    NavigationBar {
                        val bottomTabs = listOf(
                            AppTab.HOME to "Home",
                            AppTab.MY_COURSES to "Courses",
                            AppTab.EXAMS to "Exams",
                            AppTab.MESSAGES to "Messages"
                        )
                        bottomTabs.forEach { (tab, shortLabel) ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (tab == AppTab.MESSAGES && unreadMsgCount > 0) {
                                                Badge { Text("$unreadMsgCount") }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    }
                                },
                                label = { Text(shortLabel) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = VioletPrimary,
                                    selectedTextColor = VioletPrimary
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                        val moreSelected = currentTab in setOf(AppTab.COMMUNITY, AppTab.NOTIFICATIONS, AppTab.SOCIAL, AppTab.SUPPORT, AppTab.ADMIN, AppTab.SETTINGS)
                        NavigationBarItem(
                            selected = moreSelected,
                            onClick = { showMoreSheet = true },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (unreadNotifCount > 0) Badge { Text("$unreadNotifCount") }
                                    }
                                ) {
                                    Icon(Icons.Filled.Menu, contentDescription = "More menu")
                                }
                            },
                            label = { Text("More") },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = VioletPrimary,
                                selectedTextColor = VioletPrimary
                            ),
                            modifier = Modifier.testTag("nav_more")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && activeCourseDetail == null && !showTransactions) {
                    NavigationRail(
                        header = {
                            BrandLogoBadge(sizeDp = 40, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
                        }
                    ) {
                        railTabs.forEach { tab ->
                            val selected = currentTab == tab
                            val badgeCount = when (tab) {
                                AppTab.MESSAGES -> unreadMsgCount
                                AppTab.NOTIFICATIONS -> unreadNotifCount
                                else -> 0
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (badgeCount > 0) Badge { Text("$badgeCount") }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    }
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("${tab.tag}_rail")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when {
                        showTransactions -> {
                            TransactionsScreen(
                                ordersState = ordersState,
                                onBack = { showTransactions = false }
                            )
                        }

                        activeCourseDetail != null -> {
                            val course = activeCourseDetail!!
                            val ownedPurchase = purchasesList.firstOrNull { it.courseId == course.id }
                            CourseDetailAndCheckoutScreen(
                                course = course,
                                existingPurchase = ownedPurchase,
                                checkoutState = checkoutState,
                                onBack = {
                                    vm.resetCheckoutState()
                                    activeCourseDetail = null
                                },
                                onStartPayPal = { vm.startPayPalCheckout(course) },
                                onCapturePayPal = { vm.capturePayPalAndDownload(context, course) },
                                onSubmitManualPayment = { method, uniqueRef, studentRef ->
                                    vm.submitManualPayment(context, course, method, uniqueRef, studentRef)
                                },
                                onGoToMyCourses = {
                                    vm.resetCheckoutState()
                                    activeCourseDetail = null
                                    currentTab = AppTab.MY_COURSES
                                },
                                onNotify = notify
                            )
                        }

                        else -> when (currentTab) {
                            AppTab.HOME -> DashboardScreen(
                                isAdmin = canManageAdmin,
                                userEmail = userEmail,
                                userProfileState = userProfileState,
                                coursesState = coursesState,
                                purchasesState = purchasesState,
                                bookmarks = bookmarks,
                                socialLinks = socialLinks,
                                unreadNotificationCount = unreadNotifCount,
                                searchQuery = searchQuery,
                                selectedCategory = selectedCategory,
                                onSearchChange = vm::updateSearchQuery,
                                onCategoryChange = vm::selectCategory,
                                onBookmarkToggle = vm::toggleBookmark,
                                onOpenCourseDetail = { course ->
                                    vm.resetCheckoutState()
                                    activeCourseDetail = course
                                },
                                onOpenMyCourses = { currentTab = AppTab.MY_COURSES },
                                onOpenNotifications = { currentTab = AppTab.NOTIFICATIONS },
                                onOpenSocialCenter = { currentTab = AppTab.SOCIAL },
                                onOpenAdminForm = {
                                    currentTab = if (canManageAdmin) AppTab.ADMIN else AppTab.SETTINGS
                                },
                                onOpenSettings = { currentTab = AppTab.SETTINGS },
                                onNotify = notify
                            )

                            AppTab.MY_COURSES -> MyCoursesScreen(
                                purchasesState = purchasesState,
                                activeDownloadCourseId = activeDownloadCourseId,
                                activeDownloadProgress = activeDownloadProgress,
                                onRedownload = { purchase -> vm.redownloadPurchasedCourse(context, purchase) },
                                onUpdateProgress = vm::updateCourseProgress,
                                onBrowseCatalog = { currentTab = AppTab.HOME },
                                onOpenTransactions = { showTransactions = true },
                                onNotify = notify
                            )

                            AppTab.EXAMS -> ExamsScreen(
                                myUid = currentUserId,
                                isStaff = isStaff,
                                courses = coursesList,
                                exams = examsList,
                                attempts = examAttempts,
                                selectedQuestions = selectedExamQuestions,
                                activeAttempt = activeExamAttempt,
                                activeResult = activeExamResult,
                                onStartOrResume = examVm::startOrResumeExam,
                                onSelectExamForQuestions = examVm::selectExamForQuestions,
                                onSaveProgress = examVm::saveProgress,
                                onSubmitExam = examVm::submitExam,
                                onOpenResult = examVm::openResult,
                                onCloseSession = examVm::clearActiveSession,
                                onCreateExam = examVm::createExam,
                                onUpdateExamStatus = examVm::updateExamStatus,
                                onDeleteExam = examVm::deleteExam,
                                onAddQuestion = examVm::addQuestion,
                                onDeleteQuestion = examVm::deleteQuestion,
                                onGradeAttempt = examVm::gradeAttempt
                            )

                            AppTab.MESSAGES -> MessagesScreen(
                                myUid = commVm.myUid,
                                conversations = conversations,
                                directoryUsers = directoryUsers,
                                activeConversationId = activeConversationId,
                                activeMessages = activeMessages,
                                pendingAttachment = pendingAttachment,
                                onOpenConversation = commVm::openConversation,
                                onCloseConversation = commVm::closeConversation,
                                onStartConversation = commVm::startConversationWith,
                                onSendMessage = commVm::sendMessage,
                                onTypingChange = commVm::setTyping,
                                onPickAttachment = { uri -> commVm.pickChatAttachment(context, uri) },
                                onClearAttachment = commVm::clearAttachment,
                                onReportMessage = { msg, reason ->
                                    commVm.submitReport(
                                        targetType = ReportTargetType.MESSAGE,
                                        targetId = msg.id,
                                        reason = reason,
                                        excerpt = msg.text.ifBlank { msg.attachmentName },
                                        conversationId = msg.conversationId,
                                        reportedUserId = msg.senderId
                                    )
                                }
                            )

                            AppTab.COMMUNITY -> CommunityScreen(
                                isStaff = isStaff,
                                courses = coursesList,
                                purchases = purchasesList,
                                selectedCourseId = selectedCourseFilter,
                                discussions = discussions,
                                activeDiscussionId = activeDiscussionId,
                                activeReplies = activeReplies,
                                socialLinks = socialLinks,
                                onSelectCourse = commVm::selectDiscussionCourse,
                                onOpenDiscussion = commVm::openDiscussion,
                                onCreateDiscussion = commVm::createDiscussion,
                                onPostReply = commVm::postReply,
                                onTogglePin = commVm::togglePin,
                                onToggleLock = commVm::toggleLock,
                                onDeleteDiscussion = commVm::deleteDiscussion,
                                onReport = { type, id, reason, excerpt ->
                                    commVm.submitReport(type, id, reason, excerpt)
                                },
                                onOpenSocialCenter = { currentTab = AppTab.SOCIAL },
                                onNotify = notify
                            )

                            AppTab.NOTIFICATIONS -> NotificationsScreen(
                                notifications = notifications,
                                onBack = { currentTab = AppTab.HOME },
                                onMarkRead = { vm.markNotificationRead(it) }
                            )

                            AppTab.SOCIAL -> SocialMediaScreen(
                                links = socialLinks,
                                isAdmin = canManageAdmin,
                                onBack = { currentTab = AppTab.HOME },
                                onOpenAdminSocialConfig = { currentTab = AppTab.ADMIN },
                                onNotify = notify
                            )

                            AppTab.SUPPORT -> HelpAndSupportScreen(
                                socialLinks = socialLinks,
                                onBack = { currentTab = AppTab.HOME },
                                onStartSupportChat = {
                                    currentTab = AppTab.MESSAGES
                                    commVm.startSupportConversation()
                                },
                                onOpenSocialCenter = { currentTab = AppTab.SOCIAL },
                                onNotify = notify
                            )

                            AppTab.ADMIN -> AdminPanelScreen(
                                isAdmin = canManageAdmin,
                                coursesState = coursesState,
                                ordersState = ordersState,
                                auditLogs = auditLogs,
                                uploadState = adminUploadState,
                                onPickCourseAsset = { uri -> vm.pickCourseAsset(context, uri) },
                                onPickCoverImage = { uri -> vm.pickCoverImage(context, uri) },
                                onResetForm = vm::resetAdminUploadForm,
                                onSaveCourse = vm::saveCourseAsAdmin,
                                onDeleteCourse = vm::deleteCourse,
                                onLoadAuditLogs = vm::loadAuditLogs,
                                onUpdateOrderStatus = vm::updateOrderStatusAsAdmin,
                                directoryUsers = directoryUsers,
                                conversations = conversations,
                                discussions = discussions,
                                reports = reports,
                                socialLinks = socialLinks,
                                announcements = announcements,
                                onBroadcastAnnouncement = commVm::broadcastAnnouncement,
                                onUpdateUserRoleOrBlock = commVm::updateUserRoleOrBlock,
                                onSaveSocialLink = commVm::saveSocialLink,
                                onSeedDefaultSocialLinks = commVm::seedDefaultSocialLinks,
                                onResolveReport = commVm::resolveReport
                            )

                            AppTab.SETTINGS -> SettingsAndSetupScreen(
                                displayName = userDisplayName,
                                userEmail = userEmail,
                                isAdmin = canManageAdmin,
                                onOpenAdminStudio = { currentTab = AppTab.ADMIN },
                                onOpenTransactions = { showTransactions = true },
                                onSignOut = {
                                    commVm.setOnlinePresence(false)
                                    signOut(credentialManager, scope) {
                                        currentTab = AppTab.HOME
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        if (showMoreSheet) {
            ModalBottomSheet(onDismissRequest = { showMoreSheet = false }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("VistaMindora Menu", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    MoreMenuRow(Icons.Filled.Forum, "Community", "Course Q&A, discussions & announcements") {
                        showMoreSheet = false; currentTab = AppTab.COMMUNITY
                    }
                    MoreMenuRow(Icons.Filled.Notifications, "Notifications", if (unreadNotifCount > 0) "$unreadNotifCount unread" else "All caught up") {
                        showMoreSheet = false; currentTab = AppTab.NOTIFICATIONS
                    }
                    MoreMenuRow(Icons.Filled.Public, "Social Media Center", "Telegram, YouTube, Facebook & more") {
                        showMoreSheet = false; currentTab = AppTab.SOCIAL
                    }
                    MoreMenuRow(Icons.Filled.SupportAgent, "Help & Support", "Chat with admin or Telegram direct") {
                        showMoreSheet = false; currentTab = AppTab.SUPPORT
                    }
                    if (canManageAdmin) {
                        MoreMenuRow(Icons.Filled.AdminPanelSettings, "Admin Studio", "Courses, payments, users & broadcasts") {
                            showMoreSheet = false; currentTab = AppTab.ADMIN
                        }
                    }
                    MoreMenuRow(Icons.Filled.Settings, "Gateways & Account", "Payment config, receipts & sign out") {
                        showMoreSheet = false; currentTab = AppTab.SETTINGS
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun MoreMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = VioletPrimary)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
