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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class JavaGoatRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")
    }

    private fun currentEmail(): String = auth.currentUser?.email.orEmpty()

    fun isCurrentUserAdmin(): Boolean = AppConfig.isAdminEmail(auth.currentUser?.email)

    suspend fun ensureUserProfile(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/${user.uid}"
        return try {
            val docRef = db.collection("users").document(user.uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to user.uid,
                    "email" to (user.email ?: "user@gmail.com").take(120),
                    "displayName" to (user.displayName?.ifBlank { null } ?: "Learner").take(80),
                    "photoUrl" to user.photoUrl?.toString()?.take(500),
                    "totalLearningMinutes" to 0L,
                    "dailyStreak" to 0L,
                    "weeklyMinutes" to listOf(0L, 0L, 0L, 0L, 0L, 0L, 0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logFlowError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeCourses(asAdmin: Boolean): Flow<List<Course>> = flow {
        val uid = requireUserId()
        val path = "courses"
        val query = if (asAdmin && isCurrentUserAdmin()) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("published", true)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Course::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observePurchases(): Flow<List<Purchase>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/purchases"
        emitAll(
            db.collection("users").document(uid).collection("purchases")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Purchase::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeBookmarks(): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/bookmarks"
        emitAll(
            db.collection("users").document(uid).collection("bookmarks")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .catch { error ->
                    logFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeNotifications(): Flow<List<NotificationItem>> = flow {
        val uid = requireUserId()
        val path = "notifications"
        emitAll(
            db.collection(path).whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeOrders(asAdmin: Boolean): Flow<List<PaymentOrder>> = flow {
        val uid = requireUserId()
        val path = "payment_orders"
        val query = if (asAdmin && isCurrentUserAdmin()) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("userId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(PaymentOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun getAuditLogsForOrder(orderId: String): Result<List<PaymentAuditLog>> {
        if (!isCurrentUserAdmin()) return Result.failure(SecurityException("Admin only"))
        val path = "payment_orders/$orderId/audit_logs"
        return try {
            val snap = db.collection("payment_orders").document(orderId)
                .collection("audit_logs").get().await()
            val logs = snap.toObjects(PaymentAuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
            Result.success(logs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun toggleBookmark(courseId: String, currentlyBookmarked: Boolean): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid).collection("bookmarks").document(courseId)
        return try {
            if (currentlyBookmarked) {
                docRef.delete().await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "courseId" to courseId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val docRef = db.collection("notifications").document(notificationId)
        return try {
            docRef.update(mapOf("readFlag" to true)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveCourseAsAdmin(
        existingCourseId: String?,
        title: String,
        description: String,
        category: String,
        instructorName: String,
        instructorRole: String,
        priceUsd: Double,
        priceEtb: Double,
        rating: Double,
        durationHours: Double,
        published: Boolean,
        coverImageBase64: String,
        selectedAsset: SelectedCourseAsset?,
        existingCourse: Course?,
        onProgress: (Float) -> Unit
    ): Result<String> {
        if (!isCurrentUserAdmin()) {
            return Result.failure(SecurityException("Only the admin account (${AppConfig.ADMIN_EMAIL}) can manage courses."))
        }
        val cleanTitle = title.trim()
        val cleanDesc = description.trim()
        val cleanCat = category.trim().uppercase(Locale.US)
        val cleanInstructor = instructorName.trim()
        if (cleanTitle.length !in 3..120) return Result.failure(IllegalArgumentException("Title must be 3–120 characters."))
        if (cleanDesc.length !in 10..1000) return Result.failure(IllegalArgumentException("Description must be 10–1000 characters."))
        if (cleanCat.length !in 2..40) return Result.failure(IllegalArgumentException("Category must be 2–40 characters."))
        if (cleanInstructor.length !in 2..80) return Result.failure(IllegalArgumentException("Instructor name must be 2–80 characters."))
        if (selectedAsset == null && existingCourse == null) {
            return Result.failure(IllegalArgumentException("Please pick a PDF or ZIP file from your device storage."))
        }

        val docRef = if (existingCourseId.isNullOrBlank()) {
            db.collection("courses").document()
        } else {
            db.collection("courses").document(existingCourseId)
        }

        return try {
            val courseId = docRef.id
            val fileName = selectedAsset?.fileName ?: existingCourse!!.assetFileName
            val mimeType = selectedAsset?.mimeType ?: existingCourse!!.assetMimeType
            val sizeBytes = selectedAsset?.sizeBytes ?: existingCourse!!.assetSizeBytes
            val chunkCount = selectedAsset?.chunksBase64?.size?.toLong() ?: existingCourse!!.chunkCount

            onProgress(0.1f)
            val payload = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "description" to cleanDesc,
                "category" to cleanCat,
                "instructorName" to cleanInstructor,
                "priceUsd" to priceUsd.coerceIn(0.0, 100000.0),
                "priceEtb" to priceEtb.coerceIn(0.0, 10000000.0),
                "rating" to rating.coerceIn(0.0, 5.0),
                "durationHours" to durationHours.coerceIn(0.0, 500.0),
                "assetFileName" to fileName.take(180),
                "assetMimeType" to mimeType.take(120),
                "assetSizeBytes" to sizeBytes,
                "chunkCount" to chunkCount,
                "published" to published,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (instructorRole.trim().isNotEmpty()) {
                payload["instructorRole"] = instructorRole.trim().take(80)
            }
            if (coverImageBase64.isNotBlank()) {
                payload["coverImageBase64"] = coverImageBase64
            }

            if (existingCourse == null) {
                payload["createdByEmail"] = currentEmail().ifBlank { AppConfig.ADMIN_EMAIL }.take(120)
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            } else {
                docRef.update(payload).await()
            }

            if (selectedAsset != null) {
                val chunks = selectedAsset.chunksBase64
                chunks.forEachIndexed { index, base64 ->
                    val chunkDoc = docRef.collection("chunks").document("chunk_$index")
                    chunkDoc.set(
                        mapOf(
                            "courseId" to courseId,
                            "chunkIndex" to index.toLong(),
                            "dataBase64" to base64,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    onProgress(0.15f + 0.85f * ((index + 1).toFloat() / chunks.size.toFloat()))
                }
            } else {
                onProgress(1f)
            }

            Result.success(courseId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteCourseAsAdmin(courseId: String, chunkCount: Long): Result<Unit> {
        if (!isCurrentUserAdmin()) {
            return Result.failure(SecurityException("Only admin can delete courses."))
        }
        val docRef = db.collection("courses").document(courseId)
        return try {
            for (i in 0 until chunkCount.toInt()) {
                docRef.collection("chunks").document("chunk_$i").delete().await()
            }
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Records a new payment order + purchase record + initial immutable audit log.
     * Prevents duplicate enrollments if an active PAID / PENDING / PROCESSING purchase already exists.
     */
    suspend fun recordPurchaseAndOrder(
        course: Course,
        method: PaymentMethod,
        uniqueReference: String,
        studentSuppliedRef: String,
        status: PaymentStatus,
        note: String
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val purchaseRef = db.collection("users").document(uid).collection("purchases").document(course.id)
        val orderRef = db.collection("payment_orders").document()
        val auditRef = orderRef.collection("audit_logs").document()
        val notifRef = db.collection("notifications").document()

        return try {
            // Prevent duplicate purchase or active pending order for the same course
            val existingSnap = purchaseRef.get().await()
            if (existingSnap.exists()) {
                val existingStatus = PaymentStatus.fromRaw(existingSnap.getString("paymentStatus").orEmpty())
                if (existingStatus.blocksDuplicateCheckout) {
                    return Result.failure(
                        IllegalStateException("You already have a ${existingStatus.label} order for this course.")
                    )
                }
            }

            val cleanRef = uniqueReference.trim().ifBlank { PaymentProviderRegistry.generateUniqueReference(method) }.take(120)
            val cleanStudentRef = studentSuppliedRef.trim().take(120)

            val purchasePayload = mutableMapOf<String, Any>(
                "userId" to uid,
                "courseId" to course.id,
                "courseTitle" to course.title.take(120),
                "courseCategory" to course.category.take(40),
                "instructorName" to course.instructorName.take(80),
                "amountUsd" to course.priceUsd,
                "amountEtb" to course.priceEtb,
                "paymentMethod" to method.name,
                "transactionRef" to cleanRef,
                "paymentStatus" to status.name,
                "assetFileName" to course.assetFileName.take(180),
                "assetMimeType" to course.assetMimeType.take(120),
                "assetSizeBytes" to course.assetSizeBytes,
                "localFileSaved" to false,
                "progressPercent" to 0L,
                "completed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (course.coverImageBase64.isNotBlank()) {
                purchasePayload["coverImageBase64"] = course.coverImageBase64
            }

            val orderPayload = mutableMapOf<String, Any>(
                "userId" to uid,
                "userEmail" to currentEmail().ifBlank { "learner@gmail.com" }.take(120),
                "courseId" to course.id,
                "courseTitle" to course.title.take(120),
                "paymentMethod" to method.name,
                "amountUsd" to course.priceUsd,
                "amountEtb" to course.priceEtb,
                "currency" to method.currencyCode,
                "referenceNumber" to cleanRef,
                "status" to status.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanStudentRef.isNotBlank()) {
                orderPayload["studentReference"] = cleanStudentRef
            }

            val auditPayload = mapOf(
                "orderId" to orderRef.id,
                "actorEmail" to currentEmail().ifBlank { "learner@gmail.com" }.take(120),
                "previousStatus" to "NONE",
                "newStatus" to status.name,
                "note" to note.ifBlank { "Order created via ${method.label}" }.take(400),
                "createdAt" to FieldValue.serverTimestamp()
            )

            val notifMessage = when (status) {
                PaymentStatus.PAID -> "Verified payment via ${method.label} ($cleanRef). Course unlocked for download."
                PaymentStatus.PROCESSING -> "Payment $cleanRef is being verified by ${method.label}."
                else -> "Order $cleanRef submitted via ${method.label}. Waiting for verification before unlock."
            }

            val notifPayload = mapOf(
                "userId" to uid,
                "title" to course.title.take(100),
                "message" to notifMessage.take(300),
                "readFlag" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(purchaseRef, purchasePayload)
            batch.set(orderRef, orderPayload)
            batch.set(auditRef, auditPayload)
            batch.set(notifRef, notifPayload)
            batch.commit().await()
            Result.success(cleanRef)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, purchaseRef.path)
            Result.failure(e)
        }
    }

    /**
     * Admin reconciliation & refund transition with immutable audit log entry.
     */
    suspend fun updateOrderStatusAsAdmin(
        order: PaymentOrder,
        newStatus: PaymentStatus,
        note: String
    ): Result<Unit> {
        if (!isCurrentUserAdmin()) {
            return Result.failure(SecurityException("Only admin can reconcile or refund orders."))
        }
        val prevStatus = PaymentStatus.fromRaw(order.status)
        val orderRef = db.collection("payment_orders").document(order.id)
        val purchaseRef = db.collection("users").document(order.userId).collection("purchases").document(order.courseId)
        val auditRef = orderRef.collection("audit_logs").document()
        val notifRef = db.collection("notifications").document()
        val cleanNote = note.trim().ifBlank { "Status updated to ${newStatus.label} by admin" }.take(400)

        return try {
            val batch = db.batch()
            batch.update(
                orderRef,
                mapOf(
                    "status" to newStatus.name,
                    "adminNote" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                purchaseRef,
                mapOf(
                    "paymentStatus" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                auditRef,
                mapOf(
                    "orderId" to order.id,
                    "actorEmail" to currentEmail().ifBlank { AppConfig.ADMIN_EMAIL }.take(120),
                    "previousStatus" to prevStatus.name,
                    "newStatus" to newStatus.name,
                    "note" to cleanNote,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                notifRef,
                mapOf(
                    "userId" to order.userId,
                    "title" to "Payment ${newStatus.label}",
                    "message" to "Order ${order.referenceNumber} for ${order.courseTitle} is now ${newStatus.label}.".take(300),
                    "readFlag" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, orderRef.path)
            Result.failure(e)
        }
    }

    suspend fun downloadCourseAssetToDevice(
        context: Context,
        courseId: String,
        fileName: String,
        mimeType: String,
        onProgress: (Float) -> Unit
    ): Result<SavedFileResult> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val courseRef = db.collection("courses").document(courseId)
        return try {
            onProgress(0.05f)
            val courseSnap = courseRef.get().await()
            val chunkCount = (courseSnap.getLong("chunkCount") ?: 0L).toInt()
            if (chunkCount <= 0) {
                return Result.failure(IllegalStateException("No downloadable file attached to this course yet."))
            }

            val chunks = mutableListOf<String>()
            for (i in 0 until chunkCount) {
                val chunkSnap = courseRef.collection("chunks").document("chunk_$i").get().await()
                val base64 = chunkSnap.getString("dataBase64").orEmpty()
                if (base64.isBlank()) {
                    return Result.failure(IllegalStateException("Course file chunk $i is missing."))
                }
                chunks.add(base64)
                onProgress(0.05f + 0.85f * ((i + 1).toFloat() / chunkCount.toFloat()))
            }

            val saved = FileAssetHelper.saveCourseBytesToDevice(
                context = context,
                courseId = courseId,
                fileName = fileName,
                mimeType = mimeType,
                chunksBase64 = chunks
            ).getOrElse { return Result.failure(it) }

            db.collection("users").document(uid).collection("purchases").document(courseId)
                .update(mapOf("localFileSaved" to true, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            onProgress(1f)
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, courseRef.path)
            Result.failure(e)
        }
    }

    suspend fun updatePurchaseProgress(
        courseId: String,
        progressPercent: Int,
        addMinutes: Long,
        currentProfile: UserProfile?
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val clamped = progressPercent.coerceIn(0, 100)
        val purchaseRef = db.collection("users").document(uid).collection("purchases").document(courseId)
        return try {
            purchaseRef.update(
                mapOf(
                    "progressPercent" to clamped.toLong(),
                    "completed" to (clamped >= 100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (addMinutes > 0L && currentProfile != null) {
                logStudyMinutes(addMinutes, currentProfile)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, purchaseRef.path)
            Result.failure(e)
        }
    }

    suspend fun logStudyMinutes(minutesToAdd: Long, currentProfile: UserProfile): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val userRef = db.collection("users").document(uid)
        return try {
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val cal = Calendar.getInstance()
            val dayOfWeekIndex = when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> 0
                Calendar.TUESDAY -> 1
                Calendar.WEDNESDAY -> 2
                Calendar.THURSDAY -> 3
                Calendar.FRIDAY -> 4
                Calendar.SATURDAY -> 5
                else -> 6
            }
            val currentWeekly = if (currentProfile.weeklyMinutes.size == 7) {
                currentProfile.weeklyMinutes.toMutableList()
            } else {
                MutableList(7) { 0L }
            }
            currentWeekly[dayOfWeekIndex] = (currentWeekly[dayOfWeekIndex] + minutesToAdd).coerceAtMost(10080L)

            val newStreak = when {
                currentProfile.lastStudyDay == today -> maxOf(1L, currentProfile.dailyStreak)
                isYesterday(currentProfile.lastStudyDay) -> currentProfile.dailyStreak + 1L
                else -> 1L
            }

            userRef.update(
                mapOf(
                    "totalLearningMinutes" to (currentProfile.totalLearningMinutes + minutesToAdd),
                    "dailyStreak" to newStreak,
                    "lastStudyDay" to today,
                    "weeklyMinutes" to currentWeekly,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            Result.failure(e)
        }
    }

    private fun isYesterday(dateStr: String): Boolean {
        if (dateStr.isBlank()) return false
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterday = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        return dateStr == yesterday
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
