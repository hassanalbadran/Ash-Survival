package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class GameRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    suspend fun ensureDefaultProfile(defaultName: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = defaultName.trim().ifEmpty { "Lyra" }.take(40)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "selectedOutfit" to OutfitStyle.VANGUARD.name,
                    "selectedHairStyle" to HairStyle.HIGH_PONYTAIL.name,
                    "selectedHairColor" to "#261C18",
                    "selectedSkinTone" to "#E4B89B",
                    "qualityPreset" to QualityPreset.BALANCED.name,
                    "totalKills" to 0L,
                    "bestDaySurvived" to 1L,
                    "level" to 1L,
                    "xp" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfileCustomization(
        displayName: String,
        outfit: OutfitStyle,
        hairStyle: HairStyle,
        hairColor: String,
        skinTone: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().ifEmpty { "Lyra" }.take(40)
            val safeHairColor = hairColor.take(20).ifEmpty { "#261C18" }
            val safeSkinTone = skinTone.take(20).ifEmpty { "#E4B89B" }
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "displayName" to safeName,
                    "selectedOutfit" to outfit.name,
                    "selectedHairStyle" to hairStyle.name,
                    "selectedHairColor" to safeHairColor,
                    "selectedSkinTone" to safeSkinTone,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateQualityPreset(preset: QualityPreset): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "qualityPreset" to preset.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfileStats(
        totalKills: Long,
        bestDaySurvived: Long,
        level: Long,
        xp: Long
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "totalKills" to totalKills.coerceIn(0L, 10_000_000L),
                    "bestDaySurvived" to bestDaySurvived.coerceIn(1L, 100_000L),
                    "level" to level.coerceIn(1L, 999L),
                    "xp" to xp.coerceIn(0L, 100_000_000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeWorlds(uid: String): Flow<List<GameWorld>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "users/$uid/worlds"
        emitAll(
            db.collection("users").document(uid).collection("worlds")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GameWorld::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    suspend fun createWorld(worldName: String, seed: Long, starterInventoryCsv: String): Result<GameWorld> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/worlds"
        return try {
            val uid = requireUserId()
            val safeId = "w_" + UUID.randomUUID().toString().replace("-", "").take(16)
            val safeName = worldName.trim().ifEmpty { "Dead City" }.take(40)
            val ref = db.collection("users").document(uid).collection("worlds").document(safeId)
            docPath = ref.path
            val payload = mapOf(
                "userId" to uid,
                "name" to safeName,
                "seed" to seed,
                "width" to 180L,
                "height" to 72L,
                "dayCount" to 1L,
                "timeOfDay" to 0.24,
                "playerX" to 90.0,
                "playerY" to 18.0,
                "health" to 100.0,
                "maxHealth" to 100.0,
                "hunger" to 100.0,
                "energy" to 100.0,
                "kills" to 0L,
                "score" to 0L,
                "inventoryCsv" to starterInventoryCsv.take(2000),
                "equippedSlot" to 1L,
                "unlockedOutfitsCsv" to "VANGUARD,CRIMSON",
                "exploredZonesCsv" to "4,5",
                "worldDeltasCsv" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            val created = GameWorld(
                id = safeId,
                userId = uid,
                name = safeName,
                seed = seed,
                width = 180L,
                height = 72L,
                dayCount = 1L,
                timeOfDay = 0.24,
                playerX = 90.0,
                playerY = 18.0,
                health = 100.0,
                maxHealth = 100.0,
                hunger = 100.0,
                energy = 100.0,
                kills = 0L,
                score = 0L,
                inventoryCsv = starterInventoryCsv.take(2000),
                equippedSlot = 1L,
                unlockedOutfitsCsv = "VANGUARD,CRIMSON",
                exploredZonesCsv = "4,5",
                worldDeltasCsv = ""
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveWorldProgress(world: GameWorld): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/worlds/${world.id}"
        return try {
            val uid = requireUserId()
            require(world.id.isNotBlank()) { "World ID must not be blank" }
            val ref = db.collection("users").document(uid).collection("worlds").document(world.id)
            docPath = ref.path
            ref.update(
                mapOf(
                    "name" to world.name.trim().ifEmpty { "Dead City" }.take(40),
                    "dayCount" to world.dayCount.coerceIn(1L, 100_000L),
                    "timeOfDay" to world.timeOfDay.coerceIn(0.0, 1.0),
                    "playerX" to world.playerX.coerceIn(0.0, 512.0),
                    "playerY" to world.playerY.coerceIn(0.0, 192.0),
                    "health" to world.health.coerceIn(0.0, 250.0),
                    "maxHealth" to world.maxHealth.coerceIn(50.0, 250.0),
                    "hunger" to world.hunger.coerceIn(0.0, 100.0),
                    "energy" to world.energy.coerceIn(0.0, 100.0),
                    "kills" to world.kills.coerceIn(0L, 10_000_000L),
                    "score" to world.score.coerceIn(0L, 1_000_000_000L),
                    "inventoryCsv" to world.inventoryCsv.take(2000),
                    "equippedSlot" to world.equippedSlot.coerceIn(0L, 7L),
                    "unlockedOutfitsCsv" to world.unlockedOutfitsCsv.take(300),
                    "exploredZonesCsv" to world.exploredZonesCsv.take(2000),
                    "worldDeltasCsv" to world.worldDeltasCsv.take(180_000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWorld(worldId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/worlds/$worldId"
        return try {
            val uid = requireUserId()
            require(worldId.isNotBlank()) { "World ID must not be blank" }
            val ref = db.collection("users").document(uid).collection("worlds").document(worldId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
