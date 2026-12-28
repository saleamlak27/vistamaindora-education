package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val label: String, val isStaff: Boolean, val isAdmin: Boolean) {
    SUPER_ADMIN("Super Admin", true, true),
    ADMINISTRATOR("Administrator", true, true),
    TEACHER("Teacher", true, false),
    REGISTRAR("Registrar", true, false),
    FINANCE_OFFICER("Finance Officer", true, false),
    STUDENT("Student", false, false);

    companion object {
        fun fromRaw(raw: String): UserRole =
            entries.firstOrNull { it.name == raw.uppercase() } ?: STUDENT
    }
}

enum class DiscussionType(val label: String) {
    QUESTION("Q&A Question"),
    DISCUSSION("Discussion"),
    ANNOUNCEMENT("Announcement");

    companion object {
        fun fromRaw(raw: String): DiscussionType =
            entries.firstOrNull { it.name == raw.uppercase() } ?: DISCUSSION
    }
}

enum class ReportTargetType(val label: String) {
    MESSAGE("Message"),
    DISCUSSION("Discussion"),
    REPLY("Reply"),
    USER("User")
}

object UrlSanitizer {
    private val SAFE_HTTP_REGEX = Regex("^https?://[^\\s<>\"]+$", RegexOption.IGNORE_CASE)

    fun isSafeHttpUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        return trimmed.isNotEmpty() && trimmed.length <= 500 && SAFE_HTTP_REGEX.matches(trimmed)
    }

    fun normalizeExternalUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val candidate = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else if (trimmed.startsWith("t.me/", ignoreCase = true) ||
            trimmed.startsWith("wa.me/", ignoreCase = true) ||
            trimmed.startsWith("youtube.com/", ignoreCase = true) ||
            trimmed.startsWith("facebook.com/", ignoreCase = true) ||
            trimmed.startsWith("instagram.com/", ignoreCase = true) ||
            trimmed.startsWith("tiktok.com/", ignoreCase = true)
        ) {
            "https://$trimmed"
        } else {
            return ""
        }
        return if (isSafeHttpUrl(candidate)) candidate else ""
    }
}

@Keep
@IgnoreExtraProperties
data class DirectoryUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val role: String = UserRole.STUDENT.name,
    val online: Boolean = false,
    val blocked: Boolean = false,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole get() = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class SocialMediaLink(
    @DocumentId val id: String = "",
    val platform: String = "",
    val label: String = "",
    val url: String = "",
    val enabled: Boolean = true,
    val sortOrder: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantRoles: Map<String, String> = emptyMap(),
    val topic: String = "Direct Message",
    val lastMessage: String = "",
    val lastSenderId: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val unreadCounts: Map<String, Long> = emptyMap(),
    val typing: Map<String, Boolean> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun otherParticipantName(myUid: String): String {
        val otherId = participantIds.firstOrNull { it != myUid }
        return otherId?.let { participantNames[it] }.orEmpty().ifBlank { topic }
    }

    fun otherParticipantRole(myUid: String): UserRole {
        val otherId = participantIds.firstOrNull { it != myUid }
        return UserRole.fromRaw(otherId?.let { participantRoles[it] }.orEmpty())
    }

    fun otherParticipantId(myUid: String): String? =
        participantIds.firstOrNull { it != myUid }

    fun unreadFor(uid: String): Int = (unreadCounts[uid] ?: 0L).toInt()

    fun isOtherTyping(myUid: String): Boolean =
        typing.any { (uid, active) -> uid != myUid && active }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val participantIds: List<String> = emptyList(),
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = UserRole.STUDENT.name,
    val text: String = "",
    val attachmentName: String = "",
    val attachmentMimeType: String = "",
    val attachmentSizeBytes: Long = 0L,
    val attachmentBase64: String = "",
    val readBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val hasAttachment: Boolean get() = attachmentBase64.isNotBlank() && attachmentName.isNotBlank()
    val isImageAttachment: Boolean get() = attachmentMimeType.startsWith("image/", ignoreCase = true)
}

@Keep
@IgnoreExtraProperties
data class CourseDiscussion(
    @DocumentId val id: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorRole: String = UserRole.STUDENT.name,
    val title: String = "",
    val body: String = "",
    val type: String = DiscussionType.DISCUSSION.name,
    val pinned: Boolean = false,
    val locked: Boolean = false,
    val replyCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DiscussionReply(
    @DocumentId val id: String = "",
    val discussionId: String = "",
    val courseId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorRole: String = UserRole.STUDENT.name,
    val body: String = "",
    @get:PropertyName("isOfficialAnswer")
    @PropertyName("isOfficialAnswer")
    val officialAnswer: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MessageReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val reporterName: String = "",
    val targetType: String = ReportTargetType.MESSAGE.name,
    val targetId: String = "",
    val conversationId: String = "",
    val reportedUserId: String = "",
    val reason: String = "",
    val excerpt: String = "",
    val status: String = "OPEN",
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val targetRole: String = "ALL",
    val authorId: String = "",
    val authorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

object DefaultSocialLinks {
    val seedLinks = listOf(
        SocialMediaLink(
            id = "telegram_community",
            platform = "TELEGRAM_COMMUNITY",
            label = "Education Community",
            url = "https://t.me/VistaMindoraEducation",
            enabled = true,
            sortOrder = 1L
        ),
        SocialMediaLink(
            id = "telegram_direct",
            platform = "TELEGRAM_DIRECT",
            label = "Chat with VistaMindora",
            url = "https://t.me/VistaMindora",
            enabled = true,
            sortOrder = 2L
        ),
        SocialMediaLink(
            id = "youtube",
            platform = "YOUTUBE",
            label = "YouTube Channel",
            url = "https://www.youtube.com/@schools-of-Tech-Business_Group",
            enabled = true,
            sortOrder = 3L
        ),
        SocialMediaLink(
            id = "facebook",
            platform = "FACEBOOK",
            label = "Facebook",
            url = "",
            enabled = false,
            sortOrder = 4L
        ),
        SocialMediaLink(
            id = "instagram",
            platform = "INSTAGRAM",
            label = "Instagram",
            url = "",
            enabled = false,
            sortOrder = 5L
        ),
        SocialMediaLink(
            id = "tiktok",
            platform = "TIKTOK",
            label = "TikTok",
            url = "",
            enabled = false,
            sortOrder = 6L
        ),
        SocialMediaLink(
            id = "whatsapp",
            platform = "WHATSAPP",
            label = "WhatsApp",
            url = "",
            enabled = false,
            sortOrder = 7L
        )
    )
}
