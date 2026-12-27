package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.Course
import com.example.data.JavaGoatRepository
import com.example.data.UiState
import com.example.ui.components.BrandLogoBadge
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CourseDetailAndCheckoutScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MyCoursesScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.SettingsAndSetupScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.JavaGoatTheme
import com.example.ui.theme.VioletPrimary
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
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    MY_COURSES("My Courses", Icons.Filled.MenuBook, Icons.Outlined.MenuBook, "nav_my_courses"),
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

@Composable
private fun AuthenticatedJavaGoatApp(
    currentUserId: String,
    userEmail: String,
    userDisplayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val vm: JavaGoatViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                JavaGoatViewModel(JavaGoatRepository(context.applicationContext))
            }
        }
    )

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

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(vm) {
        vm.snackbarEvents.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var activeCourseDetail by remember { mutableStateOf<Course?>(null) }
    var showNotifications by remember { mutableStateOf(false) }
    var showTransactions by remember { mutableStateOf(false) }

    val visibleTabs = remember(vm.isAdmin) {
        if (vm.isAdmin) listOf(AppTab.HOME, AppTab.MY_COURSES, AppTab.ADMIN, AppTab.SETTINGS)
        else listOf(AppTab.HOME, AppTab.MY_COURSES, AppTab.SETTINGS)
    }
    val unreadCount = remember(notifications) { notifications.count { !it.readFlag } }
    val purchasesList = (purchasesState as? UiState.Success)?.data.orEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && activeCourseDetail == null && !showNotifications && !showTransactions) {
                    NavigationBar {
                        visibleTabs.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = VioletPrimary,
                                    selectedTextColor = VioletPrimary
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && activeCourseDetail == null && !showNotifications && !showTransactions) {
                    NavigationRail(
                        header = {
                            BrandLogoBadge(sizeDp = 40, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
                        }
                    ) {
                        visibleTabs.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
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

                        showNotifications -> {
                            NotificationsScreen(
                                notifications = notifications,
                                onBack = { showNotifications = false },
                                onMarkRead = { vm.markNotificationRead(it) }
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
                                onNotify = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }

                        else -> when (currentTab) {
                            AppTab.HOME -> DashboardScreen(
                                isAdmin = vm.isAdmin,
                                userEmail = userEmail,
                                userProfileState = userProfileState,
                                coursesState = coursesState,
                                purchasesState = purchasesState,
                                bookmarks = bookmarks,
                                unreadNotificationCount = unreadCount,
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
                                onOpenNotifications = { showNotifications = true },
                                onOpenAdminForm = {
                                    if (vm.isAdmin) currentTab = AppTab.ADMIN else currentTab = AppTab.SETTINGS
                                },
                                onOpenSettings = { currentTab = AppTab.SETTINGS }
                            )

                            AppTab.MY_COURSES -> MyCoursesScreen(
                                purchasesState = purchasesState,
                                activeDownloadCourseId = activeDownloadCourseId,
                                activeDownloadProgress = activeDownloadProgress,
                                onRedownload = { purchase -> vm.redownloadPurchasedCourse(context, purchase) },
                                onUpdateProgress = vm::updateCourseProgress,
                                onBrowseCatalog = { currentTab = AppTab.HOME },
                                onOpenTransactions = { showTransactions = true },
                                onNotify = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )

                            AppTab.ADMIN -> AdminPanelScreen(
                                isAdmin = vm.isAdmin,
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
                                onUpdateOrderStatus = vm::updateOrderStatusAsAdmin
                            )

                            AppTab.SETTINGS -> SettingsAndSetupScreen(
                                displayName = userDisplayName,
                                userEmail = userEmail,
                                isAdmin = vm.isAdmin,
                                onOpenAdminStudio = { currentTab = AppTab.ADMIN },
                                onOpenTransactions = { showTransactions = true },
                                onSignOut = {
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
    }
}
