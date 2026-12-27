package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Course
import com.example.data.FileAssetHelper
import com.example.data.JavaGoatRepository
import com.example.data.NotificationItem
import com.example.data.PaymentAuditLog
import com.example.data.PaymentGatewayService
import com.example.data.PaymentMethod
import com.example.data.PaymentOrder
import com.example.data.PaymentProviderRegistry
import com.example.data.PaymentStatus
import com.example.data.Purchase
import com.example.data.SavedFileResult
import com.example.data.SelectedCourseAsset
import com.example.data.UiState
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CheckoutState(
    val isProcessing: Boolean = false,
    val downloadProgress: Float = 0f,
    val statusText: String = "",
    val payPalOrderId: String? = null,
    val payPalApproveUrl: String? = null,
    val generatedRef: String? = null,
    val savedFile: SavedFileResult? = null,
    val error: String? = null,
    val completedPurchase: Boolean = false,
    val unlocked: Boolean = false
)

data class AdminUploadState(
    val isUploading: Boolean = false,
    val uploadProgress: Float = 0f,
    val selectedAsset: SelectedCourseAsset? = null,
    val coverImageBase64: String = "",
    val statusMessage: String? = null,
    val error: String? = null,
    val savedSuccess: Boolean = false
)

class JavaGoatViewModel(
    private val repository: JavaGoatRepository,
    private val paymentService: PaymentGatewayService = PaymentGatewayService()
) : ViewModel() {

    val isAdmin: Boolean = repository.isCurrentUserAdmin()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("ALL")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _checkoutState = MutableStateFlow(CheckoutState())
    val checkoutState: StateFlow<CheckoutState> = _checkoutState.asStateFlow()

    private val _adminUploadState = MutableStateFlow(AdminUploadState())
    val adminUploadState: StateFlow<AdminUploadState> = _adminUploadState.asStateFlow()

    private val _activeDownloadCourseId = MutableStateFlow<String?>(null)
    val activeDownloadCourseId: StateFlow<String?> = _activeDownloadCourseId.asStateFlow()

    private val _activeDownloadProgress = MutableStateFlow(0f)
    val activeDownloadProgress: StateFlow<Float> = _activeDownloadProgress.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<PaymentAuditLog>>(emptyList())
    val auditLogs: StateFlow<List<PaymentAuditLog>> = _auditLogs.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val userProfileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile()
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load profile")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val coursesState: StateFlow<UiState<List<Course>>> = repository.observeCourses(asAdmin = isAdmin)
        .map<List<Course>, UiState<List<Course>>> { UiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load courses")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val purchasesState: StateFlow<UiState<List<Purchase>>> = repository.observePurchases()
        .map<List<Purchase>, UiState<List<Purchase>>> { UiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load your courses")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val bookmarksState: StateFlow<Set<String>> = repository.observeBookmarks()
        .catch { error ->
            if (isPureCancellation(error)) throw error
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val notificationsState: StateFlow<List<NotificationItem>> = repository.observeNotifications()
        .catch { error ->
            if (isPureCancellation(error)) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val ordersState: StateFlow<UiState<List<PaymentOrder>>> = repository.observeOrders(asAdmin = isAdmin)
        .map<List<PaymentOrder>, UiState<List<PaymentOrder>>> { UiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load payment orders")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    init {
        viewModelScope.launch {
            repository.ensureUserProfile()
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(category: String) {
        _selectedCategory.value = category
    }

    fun toggleBookmark(courseId: String) {
        val current = bookmarksState.value.contains(courseId)
        viewModelScope.launch {
            repository.toggleBookmark(courseId, current).onFailure {
                _snackbarEvents.tryEmit(it.message ?: "Could not update bookmark")
            }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            repository.markNotificationRead(id)
        }
    }

    fun resetCheckoutState() {
        _checkoutState.value = CheckoutState()
    }

    fun resetAdminUploadForm(existingCover: String = "") {
        _adminUploadState.value = AdminUploadState(coverImageBase64 = existingCover)
    }

    fun loadAuditLogs(orderId: String) {
        _auditLogs.value = emptyList()
        viewModelScope.launch {
            repository.getAuditLogsForOrder(orderId)
                .onSuccess { _auditLogs.value = it }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Could not load audit logs") }
        }
    }

    fun pickCourseAsset(context: Context, uri: Uri) {
        viewModelScope.launch {
            _adminUploadState.value = _adminUploadState.value.copy(
                error = null,
                statusMessage = "Reading file from device..."
            )
            FileAssetHelper.readAssetChunks(context, uri)
                .onSuccess { asset ->
                    _adminUploadState.value = _adminUploadState.value.copy(
                        selectedAsset = asset,
                        statusMessage = "Ready: ${asset.fileName} (${FileAssetHelper.formatFileSize(asset.sizeBytes)})",
                        error = null
                    )
                }
                .onFailure { err ->
                    _adminUploadState.value = _adminUploadState.value.copy(
                        error = err.message ?: "Failed to read selected file.",
                        statusMessage = null
                    )
                }
        }
    }

    fun pickCoverImage(context: Context, uri: Uri) {
        viewModelScope.launch {
            FileAssetHelper.compressCoverImageToBase64(context, uri)
                .onSuccess { b64 ->
                    _adminUploadState.value = _adminUploadState.value.copy(
                        coverImageBase64 = b64,
                        statusMessage = "Cover image attached",
                        error = null
                    )
                }
                .onFailure { err ->
                    _adminUploadState.value = _adminUploadState.value.copy(
                        error = err.message ?: "Could not read image."
                    )
                }
        }
    }

    fun saveCourseAsAdmin(
        existingCourse: Course?,
        title: String,
        description: String,
        category: String,
        instructorName: String,
        instructorRole: String,
        priceUsdText: String,
        priceEtbText: String,
        durationHoursText: String,
        ratingText: String,
        published: Boolean
    ) {
        val priceUsd = priceUsdText.toDoubleOrNull() ?: 0.0
        val priceEtb = priceEtbText.toDoubleOrNull() ?: 0.0
        val duration = durationHoursText.toDoubleOrNull() ?: 0.0
        val rating = ratingText.toDoubleOrNull()?.coerceIn(0.0, 5.0) ?: 5.0

        val current = _adminUploadState.value
        viewModelScope.launch {
            _adminUploadState.value = current.copy(
                isUploading = true,
                uploadProgress = 0.05f,
                error = null,
                savedSuccess = false,
                statusMessage = "Uploading course..."
            )
            repository.saveCourseAsAdmin(
                existingCourseId = existingCourse?.id,
                title = title,
                description = description,
                category = category,
                instructorName = instructorName,
                instructorRole = instructorRole,
                priceUsd = priceUsd,
                priceEtb = priceEtb,
                rating = rating,
                durationHours = duration,
                published = published,
                coverImageBase64 = current.coverImageBase64,
                selectedAsset = current.selectedAsset,
                existingCourse = existingCourse,
                onProgress = { progress ->
                    _adminUploadState.value = _adminUploadState.value.copy(
                        uploadProgress = progress,
                        statusMessage = "Uploading file chunks ${(progress * 100).toInt()}%"
                    )
                }
            ).onSuccess {
                _adminUploadState.value = AdminUploadState(
                    savedSuccess = true,
                    statusMessage = "Course saved and published!"
                )
                _snackbarEvents.tryEmit("Course saved successfully")
            }.onFailure { err ->
                _adminUploadState.value = _adminUploadState.value.copy(
                    isUploading = false,
                    error = err.message ?: "Failed to save course."
                )
            }
        }
    }

    fun deleteCourse(course: Course) {
        viewModelScope.launch {
            repository.deleteCourseAsAdmin(course.id, course.chunkCount)
                .onSuccess { _snackbarEvents.tryEmit("Deleted ${course.title}") }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Delete failed") }
        }
    }

    fun startPayPalCheckout(course: Course) {
        viewModelScope.launch {
            _checkoutState.value = CheckoutState(
                isProcessing = true,
                statusText = "Creating official PayPal Sandbox order..."
            )
            paymentService.createPayPalOrder(course)
                .onSuccess { order ->
                    _checkoutState.value = CheckoutState(
                        isProcessing = false,
                        payPalOrderId = order.orderId,
                        payPalApproveUrl = order.approveUrl,
                        statusText = "Approve your payment in PayPal, then verify capture on the server."
                    )
                }
                .onFailure { err ->
                    _checkoutState.value = CheckoutState(
                        isProcessing = false,
                        error = err.message ?: "Could not start PayPal checkout."
                    )
                }
        }
    }

    fun capturePayPalAndDownload(context: Context, course: Course) {
        val orderId = _checkoutState.value.payPalOrderId ?: return
        viewModelScope.launch {
            _checkoutState.value = _checkoutState.value.copy(
                isProcessing = true,
                error = null,
                statusText = "Verifying PayPal capture..."
            )
            paymentService.capturePayPalOrder(orderId)
                .onSuccess { ref ->
                    completePurchase(
                        context = context,
                        course = course,
                        method = PaymentMethod.PAYPAL,
                        uniqueReference = ref,
                        studentRef = orderId,
                        status = PaymentStatus.PAID,
                        note = "Verified via PayPal v2 capture API"
                    )
                }
                .onFailure { err ->
                    _checkoutState.value = _checkoutState.value.copy(
                        isProcessing = false,
                        error = err.message ?: "PayPal capture not completed."
                    )
                }
        }
    }

    /**
     * Submits a manual bank/mobile transfer strictly as PENDING (never simulates PAID).
     */
    fun submitManualPayment(
        context: Context,
        course: Course,
        method: PaymentMethod,
        uniqueReference: String,
        studentSuppliedReference: String
    ) {
        val ref = uniqueReference.ifBlank { PaymentProviderRegistry.generateUniqueReference(method) }
        viewModelScope.launch {
            completePurchase(
                context = context,
                course = course,
                method = method,
                uniqueReference = ref,
                studentRef = studentSuppliedReference,
                status = PaymentStatus.PENDING,
                note = "Manual transfer submitted by student (ref: ${studentSuppliedReference.trim()})"
            )
        }
    }

    private suspend fun completePurchase(
        context: Context,
        course: Course,
        method: PaymentMethod,
        uniqueReference: String,
        studentRef: String,
        status: PaymentStatus,
        note: String
    ) {
        _checkoutState.value = CheckoutState(
            isProcessing = true,
            statusText = if (status == PaymentStatus.PAID) {
                "Verified! Recording enrollment..."
            } else {
                "Submitting ${method.label} transfer reference..."
            }
        )
        val savedRef = repository.recordPurchaseAndOrder(
            course = course,
            method = method,
            uniqueReference = uniqueReference,
            studentSuppliedRef = studentRef,
            status = status,
            note = note
        ).getOrElse { err ->
            _checkoutState.value = CheckoutState(
                isProcessing = false,
                error = err.message ?: "Could not record payment order."
            )
            return
        }

        if (status != PaymentStatus.PAID) {
            _checkoutState.value = CheckoutState(
                isProcessing = false,
                completedPurchase = true,
                unlocked = false,
                generatedRef = savedRef,
                statusText = "Order $savedRef is Pending verification. Course materials unlock only after confirmed payment or admin approval."
            )
            _snackbarEvents.tryEmit("Payment order submitted ($savedRef)")
            return
        }

        // Verified PAID -> Automatically download PDF or ZIP file to user's device!
        _checkoutState.value = CheckoutState(
            isProcessing = true,
            downloadProgress = 0.05f,
            generatedRef = savedRef,
            statusText = "Payment verified! Downloading ${course.assetFileName}..."
        )
        repository.downloadCourseAssetToDevice(
            context = context,
            courseId = course.id,
            fileName = course.assetFileName,
            mimeType = course.assetMimeType,
            onProgress = { progress ->
                _checkoutState.value = _checkoutState.value.copy(
                    downloadProgress = progress,
                    statusText = "Downloading ${course.assetFileName} (${(progress * 100).toInt()}%)"
                )
            }
        ).onSuccess { saved ->
            _checkoutState.value = CheckoutState(
                isProcessing = false,
                downloadProgress = 1f,
                generatedRef = savedRef,
                savedFile = saved,
                completedPurchase = true,
                unlocked = true,
                statusText = "Verified & saved to ${saved.displayLocation}"
            )
            _snackbarEvents.tryEmit("Downloaded ${course.assetFileName}!")
        }.onFailure { err ->
            _checkoutState.value = CheckoutState(
                isProcessing = false,
                generatedRef = savedRef,
                completedPurchase = true,
                unlocked = true,
                error = "Course unlocked, but auto-download failed: ${err.message}. You can retry from My Courses."
            )
        }
    }

    fun redownloadPurchasedCourse(context: Context, purchase: Purchase) {
        viewModelScope.launch {
            _activeDownloadCourseId.value = purchase.courseId
            _activeDownloadProgress.value = 0.05f
            repository.downloadCourseAssetToDevice(
                context = context,
                courseId = purchase.courseId,
                fileName = purchase.assetFileName,
                mimeType = purchase.assetMimeType,
                onProgress = { p -> _activeDownloadProgress.value = p }
            ).onSuccess { saved ->
                _snackbarEvents.tryEmit("Saved to ${saved.displayLocation}")
                FileAssetHelper.openCourseFile(context, saved.internalFile, saved.mimeType)
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "Download failed")
            }
            _activeDownloadCourseId.value = null
            _activeDownloadProgress.value = 0f
        }
    }

    fun updateCourseProgress(courseId: String, progressPercent: Int, minutesLogged: Long) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        viewModelScope.launch {
            repository.updatePurchaseProgress(courseId, progressPercent, minutesLogged, profile)
                .onSuccess {
                    if (progressPercent >= 100) {
                        _snackbarEvents.tryEmit("Course completed! Great work!")
                    } else if (minutesLogged > 0) {
                        _snackbarEvents.tryEmit("Progress updated (+$minutesLogged min)")
                    }
                }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Could not update progress") }
        }
    }

    fun updateOrderStatusAsAdmin(order: PaymentOrder, newStatus: PaymentStatus, note: String) {
        viewModelScope.launch {
            repository.updateOrderStatusAsAdmin(order, newStatus, note)
                .onSuccess {
                    _snackbarEvents.tryEmit("Order ${order.referenceNumber} marked ${newStatus.label}")
                }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Update failed") }
        }
    }

    private fun isPureCancellation(error: Throwable): Boolean {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return firestoreError == null && error is CancellationException
    }

    private fun unwrapStreamError(error: Throwable, fallback: String): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        return UiState.Error(root.message ?: fallback)
    }
}
