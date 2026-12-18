package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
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

class CajaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("El usuario debe iniciar sesión con Google primero.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun dailyRecordsCol(uid: String) = userDoc(uid).collection("daily_records")
    private fun walletEntriesCol(uid: String) = userDoc(uid).collection("wallet_entries")

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "La sesión cambió; consulta cancelada." }
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeDailyRecords(userId: String): Flow<List<DailyRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "La sesión cambió; consulta cancelada." }
        val path = "users/$uid/daily_records"
        emitAll(
            dailyRecordsCol(uid)
                .snapshots()
                .map { querySnap ->
                    querySnap.toObjects(
                        DailyRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.dateKey }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeWalletEntries(userId: String): Flow<List<WalletEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "La sesión cambió; consulta cancelada." }
        val path = "users/$uid/wallet_entries"
        emitAll(
            walletEntriesCol(uid)
                .snapshots()
                .map { querySnap ->
                    querySnap.toObjects(
                        WalletEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<WalletEntry> { it.dateKey }
                            .thenByDescending { it.updatedAt?.seconds ?: 0L }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(defaultName: String, initialTheme: ThemeMode): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = defaultName.trim().ifBlank { "Usuario" }.take(50)
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "themeMode" to initialTheme.name,
                        "pinEnabled" to false,
                        "pinHash" to "",
                        "pinSalt" to "",
                        "biometricEnabled" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDisplayName(name: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val safeName = name.trim().take(50)
            require(safeName.isNotEmpty()) { "El nombre no puede estar vacío." }
            val ref = userDoc(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "displayName" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateThemeMode(mode: ThemeMode): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            if (ref.get().await().exists()) {
                ref.update(
                    mapOf(
                        "themeMode" to mode.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSecuritySettings(
        pinEnabled: Boolean,
        pinHash: String,
        pinSalt: String,
        biometricEnabled: Boolean
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "pinEnabled" to pinEnabled,
                    "pinHash" to pinHash.take(128),
                    "pinSalt" to pinSalt.take(64),
                    "biometricEnabled" to biometricEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveOrUpdateDailyCash(
        dateKey: String,
        cashCents: Long,
        note: String,
        savedToHistory: Boolean
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/daily_records/$dateKey"
        return try {
            val uid = requireUserId()
            require(isValidDateKey(dateKey)) { "Fecha inválida." }
            val safeCash = cashCents.coerceIn(0L, 100_000_000_000L)
            val safeNote = note.trim().take(200)
            val ref = dailyRecordsCol(uid).document(dateKey)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to dateKey,
                        "cashCents" to safeCash,
                        "coinsCents" to 0L,
                        "walletCents" to 0L,
                        "coinCounts" to CoinDenomination.defaultCountsMap(),
                        "savedToHistory" to savedToHistory,
                        "note" to safeNote,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "cashCents" to safeCash,
                        "savedToHistory" to savedToHistory,
                        "note" to safeNote,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveOrUpdateDailyCoins(
        dateKey: String,
        coinCounts: Map<String, Long>,
        coinsCents: Long
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/daily_records/$dateKey"
        return try {
            val uid = requireUserId()
            require(isValidDateKey(dateKey)) { "Fecha inválida." }
            val normalizedCounts = CoinDenomination.entries.associate { denom ->
                denom.key to (coinCounts[denom.key] ?: 0L).coerceAtLeast(0L)
            }
            val safeCoins = coinsCents.coerceIn(0L, 100_000_000_000L)
            val ref = dailyRecordsCol(uid).document(dateKey)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to dateKey,
                        "cashCents" to 0L,
                        "coinsCents" to safeCoins,
                        "walletCents" to 0L,
                        "coinCounts" to normalizedCounts,
                        "savedToHistory" to false,
                        "note" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "coinsCents" to safeCoins,
                        "coinCounts" to normalizedCounts,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun editDailyRecordFull(
        dateKey: String,
        cashCents: Long,
        coinsCents: Long,
        walletCents: Long,
        coinCounts: Map<String, Long>,
        savedToHistory: Boolean,
        note: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/daily_records/$dateKey"
        return try {
            val uid = requireUserId()
            require(isValidDateKey(dateKey)) { "Fecha inválida." }
            val normalizedCounts = CoinDenomination.entries.associate { denom ->
                denom.key to (coinCounts[denom.key] ?: 0L).coerceAtLeast(0L)
            }
            val safeCash = cashCents.coerceIn(0L, 100_000_000_000L)
            val safeCoins = coinsCents.coerceIn(0L, 100_000_000_000L)
            val safeWallet = walletCents.coerceIn(0L, 100_000_000_000L)
            val safeNote = note.trim().take(200)
            val ref = dailyRecordsCol(uid).document(dateKey)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to dateKey,
                        "cashCents" to safeCash,
                        "coinsCents" to safeCoins,
                        "walletCents" to safeWallet,
                        "coinCounts" to normalizedCounts,
                        "savedToHistory" to savedToHistory,
                        "note" to safeNote,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "cashCents" to safeCash,
                        "coinsCents" to safeCoins,
                        "walletCents" to safeWallet,
                        "coinCounts" to normalizedCounts,
                        "savedToHistory" to savedToHistory,
                        "note" to safeNote,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDailyRecord(dateKey: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/daily_records/$dateKey"
        return try {
            val uid = requireUserId()
            require(isValidDateKey(dateKey)) { "Fecha inválida." }
            val ref = dailyRecordsCol(uid).document(dateKey)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveWalletEntry(
        entryId: String?,
        oldDateKey: String?,
        dateKey: String,
        title: String,
        amountCents: Long,
        category: WalletCategory,
        note: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/wallet_entries"
        return try {
            val uid = requireUserId()
            require(isValidDateKey(dateKey)) { "Fecha inválida." }
            val safeTitle = title.trim().take(60)
            require(safeTitle.isNotEmpty()) { "El concepto no puede estar vacío." }
            val safeAmount = amountCents.coerceIn(0L, 100_000_000_000L)
            val safeNote = note.trim().take(150)

            val docRef = if (entryId.isNullOrBlank()) {
                walletEntriesCol(uid).document()
            } else {
                walletEntriesCol(uid).document(entryId)
            }
            path = docRef.path

            if (entryId.isNullOrBlank() || !docRef.get().await().exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to dateKey,
                        "title" to safeTitle,
                        "amountCents" to safeAmount,
                        "category" to category.name,
                        "note" to safeNote,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "dateKey" to dateKey,
                        "title" to safeTitle,
                        "amountCents" to safeAmount,
                        "category" to category.name,
                        "note" to safeNote,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Sync wallet sum into daily_records/{dateKey} so Wallet automatically adds into Caja
            syncWalletTotalToDailyRecord(uid, dateKey)
            if (!oldDateKey.isNullOrBlank() && oldDateKey != dateKey && isValidDateKey(oldDateKey)) {
                syncWalletTotalToDailyRecord(uid, oldDateKey)
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWalletEntry(entryId: String, dateKey: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/wallet_entries/$entryId"
        return try {
            val uid = requireUserId()
            require(entryId.isNotBlank()) { "ID inválido." }
            val ref = walletEntriesCol(uid).document(entryId)
            path = ref.path
            ref.delete().await()
            if (isValidDateKey(dateKey)) {
                syncWalletTotalToDailyRecord(uid, dateKey)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncWalletTotalToDailyRecord(uid: String, dateKey: String) {
        val entriesSnap = walletEntriesCol(uid)
            .whereEqualTo("dateKey", dateKey)
            .get()
            .await()
        val totalWalletCents = entriesSnap.documents.sumOf { doc ->
            (doc.getLong("amountCents") ?: 0L).coerceAtLeast(0L)
        }.coerceIn(0L, 100_000_000_000L)

        val recordRef = dailyRecordsCol(uid).document(dateKey)
        val recordSnap = recordRef.get().await()
        if (!recordSnap.exists()) {
            recordRef.set(
                mapOf(
                    "userId" to uid,
                    "dateKey" to dateKey,
                    "cashCents" to 0L,
                    "coinsCents" to 0L,
                    "walletCents" to totalWalletCents,
                    "coinCounts" to CoinDenomination.defaultCountsMap(),
                    "savedToHistory" to false,
                    "note" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            recordRef.update(
                mapOf(
                    "walletCents" to totalWalletCents,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    private fun isValidDateKey(dateKey: String): Boolean =
        Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(dateKey)
}
