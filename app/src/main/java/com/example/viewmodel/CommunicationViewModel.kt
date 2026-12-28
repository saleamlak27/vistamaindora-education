package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Announcement
import com.example.data.AppConfig
import com.example.data.ChatAttachment
import com.example.data.ChatAttachmentHelper
import com.example.data.ChatMessage
import com.example.data.CommunicationRepository
import com.example.data.Conversation
import com.example.data.Course
import com.example.data.CourseDiscussion
import com.example.data.DefaultSocialLinks
import com.example.data.DirectoryUser
import com.example.data.DiscussionReply
import com.example.data.DiscussionType
import com.example.data.MessageReport
import com.example.data.ReportTargetType
import com.example.data.SocialMediaLink
import com.example.data.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class CommunicationViewModel(
    private val repository: CommunicationRepository
) : ViewModel() {

    private val currentUser = Firebase.auth.currentUser
    val myUid: String = currentUser?.uid.orEmpty()
    val isSuperAdmin: Boolean = AppConfig.isAdminEmail(currentUser?.email)

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _activeDiscussionId = MutableStateFlow<String?>(null)
    val activeDiscussionId: StateFlow<String?> = _activeDiscussionId.asStateFlow()

    private val _selectedCourseFilter = MutableStateFlow("ALL")
    val selectedCourseFilter: StateFlow<String> = _selectedCourseFilter.asStateFlow()

    private val _pendingAttachment = MutableStateFlow<ChatAttachment?>(null)
    val pendingAttachment: StateFlow<ChatAttachment?> = _pendingAttachment.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val directoryUsers: StateFlow<List<DirectoryUser>> = repository.observeDirectoryUsers()
        .catch { if (isPureCancellation(it)) throw it; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val socialLinks: StateFlow<List<SocialMediaLink>> = repository.observeSocialLinks()
        .catch { if (isPureCancellation(it)) throw it; emit(DefaultSocialLinks.seedLinks) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DefaultSocialLinks.seedLinks)

    val conversations: StateFlow<List<Conversation>> = repository.observeConversations(isAdmin = isSuperAdmin)
        .catch { if (isPureCancellation(it)) throw it; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeMessages: StateFlow<List<ChatMessage>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) flowOf(emptyList())
            else if (isSuperAdmin) repository.observeMessagesForAdmin(convId)
            else repository.observeMessages(convId)
        }
        .catch { if (isPureCancellation(it)) throw it; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val discussions: StateFlow<List<CourseDiscussion>> = _selectedCourseFilter
        .flatMapLatest { courseId -> repository.observeDiscussions(courseId) }
        .catch { if (isPureCancellation(it)) throw it; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeReplies: StateFlow<List<DiscussionReply>> = _activeDiscussionId
        .flatMapLatest { discId ->
            if (discId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeReplies(discId)
        }
        .catch { if (isPureCancellation(it)) throw it; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val reports: StateFlow<List<MessageReport>> = repository.observeReports(isAdmin = isSuperAdmin)
        .catch { if (isPureCancellation(it)) throw it; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val announcements: StateFlow<List<Announcement>> = repository.observeAnnouncements()
        .catch { if (isPureCancellation(it)) throw it; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        viewModelScope.launch {
            repository.syncDirectoryPresence(online = true)
        }
    }

    fun setOnlinePresence(online: Boolean) {
        viewModelScope.launch {
            repository.syncDirectoryPresence(online)
        }
    }

    fun currentDirectoryProfile(): DirectoryUser {
        val found = directoryUsers.value.firstOrNull { it.userId == myUid }
        if (found != null) return found
        return DirectoryUser(
            userId = myUid,
            displayName = currentUser?.displayName?.ifBlank { null }
                ?: currentUser?.email?.substringBefore("@")
                ?: "Learner",
            photoUrl = currentUser?.photoUrl?.toString().orEmpty(),
            role = if (isSuperAdmin) UserRole.SUPER_ADMIN.name else UserRole.STUDENT.name,
            online = true,
            blocked = false
        )
    }

    fun isCurrentUserAdminOrMod(): Boolean {
        val r = currentDirectoryProfile().parsedRole
        return isSuperAdmin || r.isAdmin
    }

    fun isCurrentUserStaff(): Boolean {
        val r = currentDirectoryProfile().parsedRole
        return isSuperAdmin || r.isStaff
    }

    fun openConversation(conversation: Conversation) {
        _activeConversationId.value = conversation.id
        _pendingAttachment.value = null
        viewModelScope.launch {
            repository.markConversationRead(conversation)
        }
    }

    fun closeConversation() {
        val convId = _activeConversationId.value
        val conv = conversations.value.firstOrNull { it.id == convId }
        if (conv != null) {
            viewModelScope.launch { repository.setTyping(conv, false) }
        }
        _activeConversationId.value = null
        _pendingAttachment.value = null
    }

    fun startConversationWith(target: DirectoryUser, topic: String = "Direct Message") {
        viewModelScope.launch {
            repository.getOrCreateConversation(currentDirectoryProfile(), target, topic)
                .onSuccess { convId ->
                    _activeConversationId.value = convId
                    _pendingAttachment.value = null
                }
                .onFailure { _events.tryEmit(it.message ?: "Could not open conversation") }
        }
    }

    fun startSupportConversation() {
        val staff = directoryUsers.value.firstOrNull {
            it.userId != myUid && it.parsedRole in setOf(UserRole.SUPER_ADMIN, UserRole.ADMINISTRATOR, UserRole.REGISTRAR)
        }
        if (staff == null) {
            _events.tryEmit("No online staff account available yet. Use Telegram Direct Contact below.")
            return
        }
        startConversationWith(staff, "Admin Support")
    }

    fun pickChatAttachment(context: Context, uri: Uri) {
        viewModelScope.launch {
            ChatAttachmentHelper.readAndValidateAttachment(context, uri)
                .onSuccess { att ->
                    _pendingAttachment.value = att
                    _events.tryEmit("Attached ${att.fileName}")
                }
                .onFailure { _events.tryEmit(it.message ?: "Invalid attachment") }
        }
    }

    fun clearAttachment() {
        _pendingAttachment.value = null
    }

    fun setTyping(typing: Boolean) {
        val conv = conversations.value.firstOrNull { it.id == _activeConversationId.value } ?: return
        viewModelScope.launch { repository.setTyping(conv, typing) }
    }

    fun sendMessage(text: String) {
        val conv = conversations.value.firstOrNull { it.id == _activeConversationId.value } ?: return
        val attachment = _pendingAttachment.value
        viewModelScope.launch {
            repository.sendMessage(conv, currentDirectoryProfile(), text, attachment)
                .onSuccess { _pendingAttachment.value = null }
                .onFailure { _events.tryEmit(it.message ?: "Failed to send message") }
        }
    }

    fun selectDiscussionCourse(courseId: String) {
        _selectedCourseFilter.value = courseId
    }

    fun openDiscussion(discussionId: String?) {
        _activeDiscussionId.value = discussionId
    }

    fun createDiscussion(course: Course, title: String, body: String, type: DiscussionType) {
        viewModelScope.launch {
            repository.createDiscussion(course, currentDirectoryProfile(), title, body, type)
                .onSuccess { _events.tryEmit("Posted to ${course.title} community") }
                .onFailure { _events.tryEmit(it.message ?: "Could not post discussion") }
        }
    }

    fun postReply(discussion: CourseDiscussion, body: String) {
        viewModelScope.launch {
            repository.postReply(discussion, currentDirectoryProfile(), body)
                .onSuccess { _events.tryEmit("Reply posted") }
                .onFailure { _events.tryEmit(it.message ?: "Could not post reply") }
        }
    }

    fun togglePin(discussion: CourseDiscussion) {
        viewModelScope.launch {
            repository.togglePinDiscussion(discussion)
                .onFailure { _events.tryEmit(it.message ?: "Action failed") }
        }
    }

    fun toggleLock(discussion: CourseDiscussion) {
        viewModelScope.launch {
            repository.toggleLockDiscussion(discussion)
                .onFailure { _events.tryEmit(it.message ?: "Action failed") }
        }
    }

    fun deleteDiscussion(discussionId: String) {
        viewModelScope.launch {
            repository.deleteDiscussion(discussionId)
                .onSuccess {
                    if (_activeDiscussionId.value == discussionId) _activeDiscussionId.value = null
                    _events.tryEmit("Discussion removed")
                }
                .onFailure { _events.tryEmit(it.message ?: "Delete failed") }
        }
    }

    fun saveSocialLink(link: SocialMediaLink) {
        viewModelScope.launch {
            repository.saveSocialLink(link)
                .onSuccess { _events.tryEmit("Saved ${link.label}") }
                .onFailure { _events.tryEmit(it.message ?: "Invalid URL") }
        }
    }

    fun seedDefaultSocialLinks() {
        viewModelScope.launch {
            repository.seedDefaultSocialLinksIfMissing()
                .onSuccess { _events.tryEmit("Default social platforms initialized") }
                .onFailure { _events.tryEmit(it.message ?: "Seed failed") }
        }
    }

    fun submitReport(
        targetType: ReportTargetType,
        targetId: String,
        reason: String,
        excerpt: String,
        conversationId: String = "",
        reportedUserId: String = ""
    ) {
        viewModelScope.launch {
            repository.submitReport(
                me = currentDirectoryProfile(),
                targetType = targetType,
                targetId = targetId,
                reason = reason,
                excerpt = excerpt,
                conversationId = conversationId,
                reportedUserId = reportedUserId
            )
                .onSuccess { _events.tryEmit("Report submitted for admin review") }
                .onFailure { _events.tryEmit(it.message ?: "Could not submit report") }
        }
    }

    fun resolveReport(reportId: String, status: String, note: String) {
        viewModelScope.launch {
            repository.resolveReportAsAdmin(reportId, status, note)
                .onSuccess { _events.tryEmit("Report marked $status") }
                .onFailure { _events.tryEmit(it.message ?: "Update failed") }
        }
    }

    fun updateUserRoleOrBlock(targetUid: String, role: UserRole, blocked: Boolean) {
        viewModelScope.launch {
            repository.updateUserRoleOrBlock(targetUid, role, blocked)
                .onSuccess { _events.tryEmit("Updated user access") }
                .onFailure { _events.tryEmit(it.message ?: "Update failed") }
        }
    }

    fun broadcastAnnouncement(title: String, body: String, targetRole: String) {
        viewModelScope.launch {
            repository.broadcastAnnouncement(
                me = currentDirectoryProfile(),
                title = title,
                body = body,
                targetRole = targetRole,
                directoryUsers = directoryUsers.value
            )
                .onSuccess { count -> _events.tryEmit("Announcement sent to $count user(s)") }
                .onFailure { _events.tryEmit(it.message ?: "Broadcast failed") }
        }
    }

    private fun isPureCancellation(error: Throwable): Boolean {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return firestoreError == null && error is CancellationException
    }
}
