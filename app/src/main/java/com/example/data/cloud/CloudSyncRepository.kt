package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.ai.ScamVerdict
import com.example.data.GuardianConfig
import com.example.data.ThreatRecord
import com.example.data.ThreatSource
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (!expectedUserId.isNullOrBlank()) {
            check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user Firestore operation." }
        }
        return uid
    }

    /**
     * Upserts the signed-in user's profile and returns true if welcomeEmailSent is missing or false.
     */
    suspend fun upsertUserProfile(
        user: FirebaseUser,
        shieldActive: Boolean
    ): Result<Boolean> {
        val docPath = "users/${user.uid}"
        return try {
            val uid = requireUserId(user.uid)
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()

            val displayName = user.displayName?.trim()?.take(120).orEmpty()
                .ifEmpty { user.email?.substringBefore("@")?.take(120).orEmpty().ifEmpty { "Trinetra User" } }
            val email = user.email?.trim()?.take(254).orEmpty()
            val photoUrl = user.photoUrl?.toString()?.trim()?.take(500)?.ifEmpty { null }

            val needsWelcomeEmail = if (!snapshot.exists()) {
                val createPayload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "photoUrl" to photoUrl,
                    "shieldActive" to shieldActive,
                    "welcomeEmailSent" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(createPayload).await()
                true
            } else {
                val hasWelcomeFlag = snapshot.contains("welcomeEmailSent")
                val alreadySent = snapshot.getBoolean("welcomeEmailSent") == true
                val updatePayload = mutableMapOf<String, Any?>(
                    "displayName" to displayName,
                    "email" to email,
                    "photoUrl" to photoUrl,
                    "shieldActive" to shieldActive,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).apply {
                    if (!hasWelcomeFlag) {
                        put("welcomeEmailSent", false)
                    }
                }.filterValues { it != null } as Map<String, Any>
                docRef.update(updatePayload).await()
                !alreadySent
            }
            Result.success(needsWelcomeEmail)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markWelcomeEmailSent(userId: String): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
            if (docRef.get().await().exists()) {
                docRef.update(
                    mapOf(
                        "welcomeEmailSent" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateShieldActive(userId: String, shieldActive: Boolean): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
            if (docRef.get().await().exists()) {
                docRef.update(
                    mapOf(
                        "shieldActive" to shieldActive,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeGuardianSettings(userId: String): Flow<CloudGuardianSettings?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/settings/guardian"
        emitAll(
            db.collection("users").document(uid)
                .collection("settings").document("guardian")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            CloudGuardianSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveGuardianSettings(userId: String, config: GuardianConfig): Result<Unit> {
        val docPath = "users/$userId/settings/guardian"
        return try {
            val uid = requireUserId(userId)
            val cleanName = config.userName.trim().take(80)
            val cleanPhone = config.phoneDigits10.filter { it.isDigit() }.take(10)
            val validPhone = if (cleanPhone.length == 10) cleanPhone else ""

            val docRef = db.collection("users").document(uid)
                .collection("settings").document("guardian")
            val exists = docRef.get().await().exists()

            if (!exists) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "enabled" to config.enabled,
                        "userName" to cleanName,
                        "phoneDigits10" to validPhone,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "enabled" to config.enabled,
                        "userName" to cleanName,
                        "phoneDigits10" to validPhone,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeThreats(userId: String): Flow<List<CloudThreatRecord>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/threats"
        emitAll(
            db.collection("users").document(uid).collection("threats")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudThreatRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun uploadThreatRecord(userId: String, record: ThreatRecord): Result<Unit> {
        val docId = computeThreatDocId(record)
        val docPath = "users/$userId/threats/$docId"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
                .collection("threats").document(docId)
            if (docRef.get().await().exists()) {
                return Result.success(Unit)
            }

            val source = ThreatSource.fromName(record.source).name
            val verdict = ScamVerdict.fromLabel(record.verdict).label
            val sender = record.sender.trim().take(200).ifEmpty { "Unknown Sender" }
            val messageText = record.messageText.trim().take(5000).ifEmpty { "Empty message" }
            val category = record.scamCategory.trim().take(80).ifEmpty { "Safe" }
            val phrases = record.flaggedPhrases.map { it.trim().take(120) }.filter { it.isNotEmpty() }.take(25)

            val payload = mapOf(
                "userId" to uid,
                "source" to source,
                "sender" to sender,
                "messageText" to messageText,
                "riskScore" to record.riskScore.coerceIn(0, 100),
                "verdict" to verdict,
                "scamCategory" to category,
                "flaggedPhrases" to phrases,
                "explanationTelugu" to record.explanationTelugu.trim().take(1500),
                "explanationEnglish" to record.explanationEnglish.trim().take(1500),
                "dismissed" to record.isDismissed,
                "occurredAt" to record.timestamp.coerceAtLeast(0L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markThreatDismissed(userId: String, record: ThreatRecord): Result<Unit> {
        val docId = computeThreatDocId(record)
        val docPath = "users/$userId/threats/$docId"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
                .collection("threats").document(docId)
            if (docRef.get().await().exists()) {
                docRef.update(
                    mapOf(
                        "dismissed" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteThreat(userId: String, record: ThreatRecord): Result<Unit> {
        val docId = computeThreatDocId(record)
        val docPath = "users/$userId/threats/$docId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid)
                .collection("threats").document(docId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearAllThreats(userId: String): Result<Unit> {
        val colPath = "users/$userId/threats"
        return try {
            val uid = requireUserId(userId)
            val snapshot = db.collection("users").document(uid)
                .collection("threats")
                .get()
                .await()
            for (doc in snapshot.documents) {
                doc.reference.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, colPath)
            Result.failure(e)
        }
    }
}
