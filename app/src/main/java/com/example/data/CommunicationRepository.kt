package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap

class CommunicationRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth
    // Lightweight client-side rate limiter to curb accidental spam bursts
    private val lastActionTimestamps = ConcurrentHashMap<String, Long>()

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun checkRateLimit(bucket: String, cooldownMs: Long) {
        val now = System.currentTimeMillis()
        val prev = lastActionTimestamps[bucket] ?: 0L
        if (now - prev < cooldownMs) {
            throw IllegalStateException("Please wait a moment before sending again.")
        }
        lastActionTimestamps[bucket] = now
    }

    private fun isSuperAdminEmail(): Boolean = AppConfig.isAdminEmail(auth.currentUser?.email)

    suspend fun syncDirectoryPresence(online: Boolean): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = db.collection("directory_users").document(user.uid)
        return try {
            val snap = ref.get().await()
            val displayName = (user.displayName?.ifBlank { null } ?: user.email?.substringBefore("@") ?: "Learner").take(80)
            val photoUrl = user.photoUrl?.toString()?.take(500)
            if (!snap.exists()) {
                val role = if (isSuperAdminEmail()) UserRole.SUPER_ADMIN.name else UserRole.STUDENT.name
                val payload = mapOf(
                    "userId" to user.uid,
                    "displayName" to displayName,
                    "photoUrl" to photoUrl,
                    "role" to role,
                    "online" to online,
                    "blocked" to false,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to displayName,
                    "online" to online,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photoUrl.isNullOrBlank()) updates["photoUrl"] = photoUrl
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    fun observeDirectoryUsers(): Flow<List<DirectoryUser>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("directory_users").snapshots()
                .map { snap ->
                    snap.toObjects(DirectoryUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<DirectoryUser> { it.parsedRole.isStaff }.thenBy { it.displayName.lowercase() })
                }
                .catch { error ->
                    logFlowError(error, OperationType.LIST, "directory_users", uid)
                    throw error
                }
        )
    }

    fun observeSocialLinks(): Flow<List<SocialMediaLink>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("social_media_links").snapshots()
                .map { snap ->
                    val items = snap.toObjects(SocialMediaLink::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (items.isEmpty()) DefaultSocialLinks.seedLinks
                    else items.sortedBy { it.sortOrder }
                }
                .catch { error ->
                    logFlowError(error, OperationType.LIST, "social_media_links", uid)
                    throw error
                }
        )
    }

    suspend fun saveSocialLink(link: SocialMediaLink): Result<Unit> {
        val sanitizedUrl = if (link.url.isBlank()) "" else UrlSanitizer.normalizeExternalUrl(link.url)
        if (link.url.isNotBlank() && sanitizedUrl.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a valid https:// URL (no unsafe schemes)."))
        }
        val docId = link.id.ifBlank { link.platform.lowercase().replace(Regex("[^a-z0-9_]"), "_") }.take(128)
        val ref = db.collection("social_media_links").document(docId)
        return try {
            ref.set(
                mapOf(
                    "platform" to link.platform.take(40),
                    "label" to link.label.trim().take(80),
                    "url" to sanitizedUrl,
                    "enabled" to link.enabled,
                    "sortOrder" to link.sortOrder.coerceIn(0L, 100L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun seedDefaultSocialLinksIfMissing(): Result<Unit> {
        return try {
            val batch = db.batch()
            DefaultSocialLinks.seedLinks.forEach { link ->
                val ref = db.collection("social_media_links").document(link.id)
                batch.set(
                    ref,
                    mapOf(
                        "platform" to link.platform,
                        "label" to link.label,
                        "url" to link.url,
                        "enabled" to link.enabled,
                        "sortOrder" to link.sortOrder,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "social_media_links")
            Result.failure(e)
        }
    }

    fun observeConversations(isAdmin: Boolean): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("conversations")
        } else {
            db.collection("conversations").whereArrayContains("participantIds", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastMessageAt?.seconds ?: it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logFlowError(error, OperationType.LIST, "conversations", uid)
                    throw error
                }
        )
    }

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations").document(conversationId).collection("messages")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeMessagesForAdmin(conversationId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations").document(conversationId).collection("messages")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun getOrCreateConversation(
        me: DirectoryUser,
        other: DirectoryUser,
        topic: String
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val sortedIds = listOf(uid, other.userId).distinct().sorted()
        if (sortedIds.size < 2) {
            return Result.failure(IllegalArgumentException("Cannot start a conversation with yourself."))
        }
        val convId = "dm_${sortedIds[0].take(16)}_${sortedIds[1].take(16)}"
        val ref = db.collection("conversations").document(convId)
        return try {
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "participantIds" to sortedIds,
                        "participantNames" to mapOf(
                            uid to me.displayName.ifBlank { "Learner" }.take(80),
                            other.userId to other.displayName.ifBlank { "User" }.take(80)
                        ),
                        "participantRoles" to mapOf(
                            uid to me.role,
                            other.userId to other.role
                        ),
                        "topic" to topic.ifBlank { "Direct Message" }.take(120),
                        "lastMessage" to "",
                        "lastSenderId" to uid,
                        "unreadCounts" to mapOf(uid to 0L, other.userId to 0L),
                        "typing" to mapOf(uid to false, other.userId to false),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        conversation: Conversation,
        me: DirectoryUser,
        text: String,
        attachment: ChatAttachment?
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (me.blocked) return Result.failure(SecurityException("Your messaging privileges are currently restricted."))
        val cleanText = text.trim().take(2000)
        if (cleanText.isEmpty() && attachment == null) {
            return Result.failure(IllegalArgumentException("Enter a message or attach a file."))
        }
        return try {
            checkRateLimit("msg_${conversation.id}", 700L)
            val convRef = db.collection("conversations").document(conversation.id)
            val msgRef = convRef.collection("messages").document()
            val preview = cleanText.ifBlank { "Attachment: ${attachment?.fileName.orEmpty()}" }.take(500)

            val msgPayload = mutableMapOf<String, Any>(
                "conversationId" to conversation.id,
                "participantIds" to conversation.participantIds,
                "senderId" to uid,
                "senderName" to me.displayName.ifBlank { "User" }.take(80),
                "senderRole" to me.role,
                "text" to cleanText,
                "readBy" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (attachment != null) {
                msgPayload["attachmentName"] = attachment.fileName.take(160)
                msgPayload["attachmentMimeType"] = attachment.mimeType.take(120)
                msgPayload["attachmentSizeBytes"] = attachment.sizeBytes
                msgPayload["attachmentBase64"] = attachment.base64
            }

            val updatedUnread = conversation.unreadCounts.toMutableMap()
            conversation.participantIds.forEach { pid ->
                if (pid == uid) updatedUnread[pid] = 0L
                else updatedUnread[pid] = (updatedUnread[pid] ?: 0L) + 1L
            }
            val updatedTyping = conversation.typing.toMutableMap().apply { put(uid, false) }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(
                convRef,
                mapOf(
                    "lastMessage" to preview,
                    "lastSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "unreadCounts" to updatedUnread,
                    "typing" to updatedTyping,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            // Send real-time in-app notification to each other participant
            conversation.participantIds.filter { it != uid }.forEach { otherUid ->
                val notifRef = db.collection("notifications").document()
                batch.set(
                    notifRef,
                    mapOf(
                        "userId" to otherUid,
                        "title" to "Message from ${me.displayName.ifBlank { "User" }}".take(120),
                        "message" to preview.take(400),
                        "readFlag" to false,
                        "category" to "MESSAGE",
                        "targetId" to conversation.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "conversations/${conversation.id}/messages")
            Result.failure(e)
        }
    }

    suspend fun setTyping(conversation: Conversation, typing: Boolean): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val convRef = db.collection("conversations").document(conversation.id)
        return try {
            val map = conversation.typing.toMutableMap().apply { put(uid, typing) }
            convRef.update(
                mapOf(
                    "typing" to map,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.failure(IllegalStateException("Could not update typing indicator"))
        }
    }

    suspend fun markConversationRead(conversation: Conversation): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (conversation.unreadFor(uid) == 0) return Result.success(Unit)
        val convRef = db.collection("conversations").document(conversation.id)
        return try {
            val map = conversation.unreadCounts.toMutableMap().apply { put(uid, 0L) }
            convRef.update(
                mapOf(
                    "unreadCounts" to map,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.failure(IllegalStateException("Could not mark read"))
        }
    }

    fun observeDiscussions(courseId: String?): Flow<List<CourseDiscussion>> = flow {
        val uid = requireUserId()
        val query = if (courseId.isNullOrBlank() || courseId == "ALL") {
            db.collection("course_discussions")
        } else {
            db.collection("course_discussions").whereEqualTo("courseId", courseId)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(CourseDiscussion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<CourseDiscussion> { it.pinned }.thenByDescending { it.createdAt?.seconds ?: 0L })
                }
                .catch { error ->
                    logFlowError(error, OperationType.LIST, "course_discussions", uid)
                    throw error
                }
        )
    }

    fun observeReplies(discussionId: String): Flow<List<DiscussionReply>> = flow {
        val uid = requireUserId()
        val path = "course_discussions/$discussionId/replies"
        emitAll(
            db.collection("course_discussions").document(discussionId).collection("replies")
                .snapshots()
                .map { snap ->
                    snap.toObjects(DiscussionReply::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun createDiscussion(
        course: Course,
        me: DirectoryUser,
        title: String,
        body: String,
        type: DiscussionType
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (cleanTitle.length !in 3..140) return Result.failure(IllegalArgumentException("Title must be 3–140 characters."))
        if (cleanBody.length !in 3..2000) return Result.failure(IllegalArgumentException("Message must be 3–2000 characters."))
        val safeType = if (type == DiscussionType.ANNOUNCEMENT && !me.parsedRole.isStaff) DiscussionType.DISCUSSION else type
        val ref = db.collection("course_discussions").document()
        return try {
            checkRateLimit("discussion", 1500L)
            ref.set(
                mapOf(
                    "courseId" to course.id,
                    "courseTitle" to course.title.take(120),
                    "authorId" to uid,
                    "authorName" to me.displayName.ifBlank { "Learner" }.take(80),
                    "authorRole" to me.role,
                    "title" to cleanTitle,
                    "body" to cleanBody,
                    "type" to safeType.name,
                    "pinned" to (safeType == DiscussionType.ANNOUNCEMENT && me.parsedRole.isStaff),
                    "locked" to false,
                    "replyCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun postReply(
        discussion: CourseDiscussion,
        me: DirectoryUser,
        body: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (discussion.locked) return Result.failure(IllegalStateException("This discussion thread is locked."))
        val cleanBody = body.trim().take(2000)
        if (cleanBody.isEmpty()) return Result.failure(IllegalArgumentException("Enter a reply."))
        val discRef = db.collection("course_discussions").document(discussion.id)
        val replyRef = discRef.collection("replies").document()
        return try {
            checkRateLimit("reply_${discussion.id}", 900L)
            val batch = db.batch()
            batch.set(
                replyRef,
                mapOf(
                    "discussionId" to discussion.id,
                    "courseId" to discussion.courseId,
                    "authorId" to uid,
                    "authorName" to me.displayName.ifBlank { "Learner" }.take(80),
                    "authorRole" to me.role,
                    "body" to cleanBody,
                    "isOfficialAnswer" to me.parsedRole.isStaff,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                discRef,
                mapOf(
                    "replyCount" to (discussion.replyCount + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (discussion.authorId != uid) {
                val notifRef = db.collection("notifications").document()
                batch.set(
                    notifRef,
                    mapOf(
                        "userId" to discussion.authorId,
                        "title" to if (me.parsedRole.isStaff) "Teacher Response" else "New Discussion Reply",
                        "message" to "${me.displayName} replied to \"${discussion.title}\"".take(400),
                        "readFlag" to false,
                        "category" to "DISCUSSION",
                        "targetId" to discussion.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, replyRef.path)
            Result.failure(e)
        }
    }

    suspend fun togglePinDiscussion(discussion: CourseDiscussion): Result<Unit> {
        val ref = db.collection("course_discussions").document(discussion.id)
        return try {
            ref.update(mapOf("pinned" to !discussion.pinned, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun toggleLockDiscussion(discussion: CourseDiscussion): Result<Unit> {
        val ref = db.collection("course_discussions").document(discussion.id)
        return try {
            ref.update(mapOf("locked" to !discussion.locked, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deleteDiscussion(discussionId: String): Result<Unit> {
        val ref = db.collection("course_discussions").document(discussionId)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        me: DirectoryUser,
        targetType: ReportTargetType,
        targetId: String,
        reason: String,
        excerpt: String,
        conversationId: String = "",
        reportedUserId: String = ""
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanReason = reason.trim().take(300)
        if (cleanReason.length < 3) return Result.failure(IllegalArgumentException("Describe the issue (min 3 characters)."))
        val ref = db.collection("message_reports").document()
        return try {
            val payload = mutableMapOf<String, Any>(
                "reporterId" to uid,
                "reporterName" to me.displayName.ifBlank { "User" }.take(80),
                "targetType" to targetType.name,
                "targetId" to targetId.take(128),
                "reason" to cleanReason,
                "excerpt" to excerpt.take(300),
                "status" to "OPEN",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (conversationId.isNotBlank()) payload["conversationId"] = conversationId.take(128)
            if (reportedUserId.isNotBlank()) payload["reportedUserId"] = reportedUserId.take(128)
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    fun observeReports(isAdmin: Boolean): Flow<List<MessageReport>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("message_reports")
        } else {
            db.collection("message_reports").whereEqualTo("reporterId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(MessageReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logFlowError(error, OperationType.LIST, "message_reports", uid)
                    throw error
                }
        )
    }

    suspend fun resolveReportAsAdmin(reportId: String, status: String, note: String): Result<Unit> {
        val ref = db.collection("message_reports").document(reportId)
        return try {
            ref.update(
                mapOf(
                    "status" to status,
                    "adminNote" to note.trim().take(400),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateUserRoleOrBlock(targetUid: String, role: UserRole, blocked: Boolean): Result<Unit> {
        val ref = db.collection("directory_users").document(targetUid)
        return try {
            ref.update(
                mapOf(
                    "role" to role.name,
                    "blocked" to blocked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    fun observeAnnouncements(): Flow<List<Announcement>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("announcements").snapshots()
                .map { snap ->
                    snap.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logFlowError(error, OperationType.LIST, "announcements", uid)
                    throw error
                }
        )
    }

    suspend fun broadcastAnnouncement(
        me: DirectoryUser,
        title: String,
        body: String,
        targetRole: String,
        directoryUsers: List<DirectoryUser>
    ): Result<Int> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (cleanTitle.length !in 3..120) return Result.failure(IllegalArgumentException("Title must be 3–120 characters."))
        if (cleanBody.length !in 5..1500) return Result.failure(IllegalArgumentException("Message must be 5–1500 characters."))
        return try {
            val annRef = db.collection("announcements").document()
            val recipients = directoryUsers.filter { targetRole == "ALL" || it.role == targetRole }
            val batch = db.batch()
            batch.set(
                annRef,
                mapOf(
                    "title" to cleanTitle,
                    "body" to cleanBody,
                    "targetRole" to targetRole,
                    "authorId" to uid,
                    "authorName" to me.displayName.ifBlank { "Admin" }.take(80),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            // Fan out up to 400 in-app notifications safely within Firestore batch limits
            recipients.take(400).forEach { recipient ->
                val notifRef = db.collection("notifications").document()
                batch.set(
                    notifRef,
                    mapOf(
                        "userId" to recipient.userId,
                        "title" to cleanTitle,
                        "message" to cleanBody.take(400),
                        "readFlag" to false,
                        "category" to "ANNOUNCEMENT",
                        "targetId" to annRef.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(recipients.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "announcements")
            Result.failure(e)
        }
    }

    private fun logFlowError(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
