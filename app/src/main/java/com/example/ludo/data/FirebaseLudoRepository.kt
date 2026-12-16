package com.example.ludo.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.FieldValue
import java.util.Locale
import kotlin.random.Random

/**
 * Firebase repository for NIRMAL LUDO KING.
 *
 * Handles:
 * - Anonymous Firebase login
 * - Persistent Friend ID
 * - Create and join rooms
 * - Live room/player updates
 * - Ready status
 * - Game-state document updates
 */
class FirebaseLudoRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    companion object {
        private const val USERS = "users"
        private const val ROOMS = "rooms"
        private const val PLAYERS = "players"

        const val FIRST_PLAYER_NAME = "Nirmal Gupta"
        private const val MAX_PLAYERS = 6
    }

    data class OnlinePlayer(
        val uid: String,
        val friendId: String,
        val name: String,
        val avatarId: String,
        val seat: Int,
        val isReady: Boolean
    )

    data class OnlineRoom(
        val roomCode: String,
        val hostUid: String,
        val status: String,
        val maxPlayers: Int,
        val createdAt: Long,
        val players: List<OnlinePlayer>
    )

    class RoomSubscription internal constructor(
        private val registrations: List<ListenerRegistration>
    ) {
        fun remove() {
            registrations.forEach { it.remove() }
        }
    }
    class GameStateSubscription internal constructor(
        private val registration: ListenerRegistration
    ) {
        fun remove() {
            registration.remove()
        }
    }

    /**
     * Current Firebase user ID.
     * Null means login has not completed.
     */
    val currentUid: String?
        get() = auth.currentUser?.uid

    /**
     * Sign in anonymously.
     * If a user is already signed in, reuse that account.
     */
    fun signIn(
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val existingUser = auth.currentUser

        if (existingUser != null) {
            onSuccess(existingUser.uid)
            return
        }
   
        auth.signInAnonymously()
            .addOnSuccessListener { result ->
                val uid = result.user?.uid

                if (uid.isNullOrBlank()) {
                    onError("Firebase user ID nahi mila.")
                } else {
                    onSuccess(uid)
                }
            }
            .addOnFailureListener { error ->
                onError(error.message ?: "Firebase login failed.")
            }
    }

    /**
     * Create or retrieve a player's Friend ID.
     *
     * Friend ID is stored in Firestore so it can be reused
     * while the same anonymous Firebase account remains available.
     */
    fun getOrCreateFriendId(
        playerName: String = FIRST_PLAYER_NAME,
        avatarId: String = "king",
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val uid = currentUid

        if (uid.isNullOrBlank()) {
            onError("Pehle Firebase login karein.")
            return
        }

        val userRef = db.collection(USERS).document(uid)

        userRef.get()
            .addOnSuccessListener { snapshot ->
                val savedFriendId =
                    snapshot.getString("friendId")

                if (!savedFriendId.isNullOrBlank()) {
                    userRef.set(
                        mapOf(
                            "name" to FIRST_PLAYER_NAME,
                            "avatarId" to avatarId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    ).addOnSuccessListener {
                        onSuccess(savedFriendId)
                    }.addOnFailureListener {
                        onError(it.message ?: "Profile update failed.")
                    }

                    return@addOnSuccessListener
                }

                createUniqueFriendId(
                    userRef = userRef,
                    playerName = playerName,
                    avatarId = avatarId,
                    attemptsLeft = 5,
                    onSuccess = onSuccess,
                    onError = onError
                )
            }
            .addOnFailureListener { error ->
                onError(error.message ?: "Friend ID load nahi hua.")
            }
    }

    private fun createUniqueFriendId(
        userRef: com.google.firebase.firestore.DocumentReference,
        playerName: String,
        avatarId: String,
        attemptsLeft: Int,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (attemptsLeft <= 0) {
            onError("Unique Friend ID nahi ban payi. Dobara try karein.")
            return
        }

        val friendId = generateFriendId()

        db.collection(USERS)
            .whereEqualTo("friendId", friendId)
            .limit(1)
            .get()
            .addOnSuccessListener { query ->
                if (!query.isEmpty) {
                    createUniqueFriendId(
                        userRef,
                        playerName,
                        avatarId,
                        attemptsLeft - 1,
                        onSuccess,
                        onError
                    )
                    return@addOnSuccessListener
                }

                val data = mapOf(
                    "friendId" to friendId,
                    "name" to FIRST_PLAYER_NAME,
                    "avatarId" to avatarId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )

                userRef.set(data, SetOptions.merge())
                    .addOnSuccessListener {
                        onSuccess(friendId)
                    }
                    .addOnFailureListener { error ->
                        onError(error.message ?: "Friend ID save nahi hui.")
                    }
            }
            .addOnFailureListener { error ->
                onError(error.message ?: "Friend ID check failed.")
            }
    }

    private fun generateFriendId(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        return buildString {
            repeat(8) {
                append(alphabet[Random.nextInt(alphabet.length)])
            }
        }
    }

    /**
     * Create a new room.
     * Host automatically occupies seat 0.
     */
    fun createRoom(
        playerName: String = FIRST_PLAYER_NAME,
        avatarId: String = "king",
        maxPlayers: Int = 4,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val uid = currentUid

        if (uid.isNullOrBlank()) {
            onError("Pehle Firebase login karein.")
            return
        }

        val safePlayerCount = maxPlayers.coerceIn(2, MAX_PLAYERS)

        getOrCreateFriendId(
            playerName = playerName,
            avatarId = avatarId,
            onSuccess = { friendId ->

                findUnusedRoomCode(
                    attemptsLeft = 8,
                    onSuccess = { roomCode ->

                        val roomRef = db.collection(ROOMS)
                            .document(roomCode)

                        val roomData = mapOf(
                            "roomCode" to roomCode,
                            "hostUid" to uid,
                            "status" to "waiting",
                            "maxPlayers" to safePlayerCount,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )

                        roomRef.set(roomData)
                            .addOnSuccessListener {

                                val playerData = mapOf(
                                    "uid" to uid,
                                    "friendId" to friendId,
                                    "name" to FIRST_PLAYER_NAME,
                                    "avatarId" to avatarId,
                                    "seat" to 0,
                                    "isReady" to true,
                                    "joinedAt" to FieldValue.serverTimestamp()
                                )

                                roomRef.collection(PLAYERS)
                                    .document(uid)
                                    .set(playerData)
                                    .addOnSuccessListener {
                                        onSuccess(roomCode)
                                    }
                                    .addOnFailureListener { error ->
                                        roomRef.delete()
                                        onError(
                                            error.message
                                                ?: "Host room mein add nahi hua."
                                        )
                                    }
                            }
                            .addOnFailureListener { error ->
                                onError(
                                    error.message ?: "Room create nahi hua."
                                )
                            }
                    },
                    onError = onError
                )
            },
            onError = onError
        )
    }

    private fun findUnusedRoomCode(
        attemptsLeft: Int,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (attemptsLeft <= 0) {
            onError("Room Code generate nahi ho paya.")
            return
        }

        val code = generateRoomCode()
        val roomRef = db.collection(ROOMS).document(code)

        roomRef.get()
            .addOnSuccessListener { snapshot ->
                if (!snapshot.exists()) {
                    onSuccess(code)
                } else {
                    findUnusedRoomCode(
                        attemptsLeft - 1,
                        onSuccess,
                        onError
                    )
                }
            }
            .addOnFailureListener { error ->
                onError(error.message ?: "Room check failed.")
            }
    }

    private fun generateRoomCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        return buildString {
            repeat(6) {
                append(alphabet[Random.nextInt(alphabet.length)])
            }
        }
    }

    /**
     * Join an existing room using its six-character Room Code.
     */
    fun joinRoom(
        roomCode: String,
        playerName: String,
        avatarId: String = "king",
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val uid = currentUid

        if (uid.isNullOrBlank()) {
            onError("Pehle Firebase login karein.")
            return
        }

        val code = roomCode.trim().uppercase(Locale.ROOT)

        if (!code.matches(Regex("[A-Z2-9]{6}"))) {
            onError("Room Code 6 characters ka hona chahiye.")
            return
        }

        getOrCreateFriendId(
            playerName = playerName,
            avatarId = avatarId,
            onSuccess = { friendId ->

                val roomRef = db.collection(ROOMS).document(code)

                roomRef.get()
                    .addOnSuccessListener { roomSnapshot ->

                        if (!roomSnapshot.exists()) {
                            onError("Room nahi mila. Code check karein.")
                            return@addOnSuccessListener
                        }

                        val status =
                            roomSnapshot.getString("status") ?: "waiting"

                        if (status != "waiting") {
                            onError("Ye room ab join nahi ho sakta.")
                            return@addOnSuccessListener
                        }

                        val maxPlayers =
                            (roomSnapshot.getLong("maxPlayers") ?: 4L).toInt()

                        roomRef.collection(PLAYERS)
                            .get()
                            .addOnSuccessListener { playersSnapshot ->

                                val existingPlayer = playersSnapshot.documents
                                    .firstOrNull { it.id == uid }

                                if (existingPlayer != null) {
                                    onSuccess(code)
                                    return@addOnSuccessListener
                                }

                                if (playersSnapshot.size() >= maxPlayers) {
                                    onError("Room full hai.")
                                    return@addOnSuccessListener
                                }

                                val occupiedSeats = playersSnapshot.documents
                                    .mapNotNull { it.getLong("seat")?.toInt() }
                                    .toSet()

                                val freeSeat = (0 until maxPlayers)
                                    .firstOrNull { it !in occupiedSeats }

                                if (freeSeat == null) {
                                    onError("Room mein seat available nahi hai.")
                                    return@addOnSuccessListener
                                }

                                val safeName = playerName
                                    .trim()
                                    .take(16)
                                    .ifBlank { "Player ${freeSeat + 1}" }

                                val playerData = mapOf(
                                    "uid" to uid,
                                    "friendId" to friendId,
                                    "name" to safeName,
                                    "avatarId" to avatarId,
                                    "seat" to freeSeat,
                                    "isReady" to false,
                                    "joinedAt" to FieldValue.serverTimestamp()
                                )

                                roomRef.collection(PLAYERS)
                                    .document(uid)
                                    .set(playerData)
                                    .addOnSuccessListener {
                                        roomRef.update(
                                            "updatedAt",
                                            FieldValue.serverTimestamp()
                                        )
                                        onSuccess(code)
                                    }
                                    .addOnFailureListener { error ->
                                        onError(
                                            error.message ?: "Room join failed."
                                        )
                                    }
                            }
                            .addOnFailureListener { error ->
                                onError(
                                    error.message ?: "Players list load failed."
                                )
                            }
                    }
                    .addOnFailureListener { error ->
                        onError(error.message ?: "Room load failed.")
                    }
            },
            onError = onError
        )
    }

    /**
     * Listen to room and player changes in real time.
     *
     * Keep the returned subscription and call remove()
     * when leaving the lobby or screen.
     */
    fun observeRoom(
        roomCode: String,
        onUpdate: (OnlineRoom?) -> Unit,
        onError: (String) -> Unit
    ): RoomSubscription {
        val code = roomCode.trim().uppercase(Locale.ROOT)
        val roomRef = db.collection(ROOMS).document(code)

        var latestRoom: DocumentSnapshot? = null
        var latestPlayers: List<OnlinePlayer> = emptyList()

        fun publish() {
            val roomSnapshot = latestRoom

            if (roomSnapshot == null || !roomSnapshot.exists()) {
                onUpdate(null)
                return
            }

            val createdAt = roomSnapshot.getTimestamp("createdAt")
                ?.toDate()?.time ?: 0L

            onUpdate(
                OnlineRoom(
                    roomCode = code,
                    hostUid = roomSnapshot.getString("hostUid") ?: "",
                    status = roomSnapshot.getString("status") ?: "waiting",
                    maxPlayers = (
                        roomSnapshot.getLong("maxPlayers") ?: 4L
                    ).toInt(),
                    createdAt = createdAt,
                    players = latestPlayers.sortedBy { it.seat }
                )
            )
        }

        val roomListener = roomRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                onError(error.message ?: "Room listener error.")
                return@addSnapshotListener
            }

            latestRoom = snapshot
            publish()
        }

        val playersListener = roomRef.collection(PLAYERS)
            .addSnapshotListener { snapshot, error ->

                if (error != null) {
                    onError(error.message ?: "Players listener error.")
                    return@addSnapshotListener
                }

                latestPlayers = snapshot?.documents
                    ?.mapNotNull { document ->
                        document.toOnlinePlayer()
                    }
                    ?: emptyList()

                publish()
            }

        return RoomSubscription(
            listOf(roomListener, playersListener)
        )
    }

    private fun DocumentSnapshot.toOnlinePlayer(): OnlinePlayer? {
        val uidValue = getString("uid") ?: id
        val seatValue = getLong("seat")?.toInt() ?: return null

        return OnlinePlayer(
            uid = uidValue,
            friendId = getString("friendId") ?: "",
            name = getString("name") ?: "Player",
            avatarId = getString("avatarId") ?: "king",
            seat = seatValue,
            isReady = getBoolean("isReady") ?: false
        )
    }

    /**
     * Set the current player's Ready status.
     */
    fun setReady(
        roomCode: String,
        ready: Boolean,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val uid = currentUid

        if (uid.isNullOrBlank()) {
            onError("Firebase login required.")
            return
        }

        db.collection(ROOMS)
            .document(roomCode.trim().uppercase(Locale.ROOT))
            .collection(PLAYERS)
            .document(uid)
            .update(
                mapOf(
                    "isReady" to ready,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            .addOnSuccessListener {
                onSuccess()
            }
            .addOnFailureListener { error ->
                onError(error.message ?: "Ready status update failed.")
            }
    }

    /**
     * Host starts the room.
     * Actual game start should be allowed only after
     * checking player count and Ready status in the UI.
     */
    fun startRoom(
        roomCode: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val uid = currentUid

        if (uid.isNullOrBlank()) {
            onError("Firebase login required.")
            return
        }

        val roomRef = db.collection(ROOMS)
            .document(roomCode.trim().uppercase(Locale.ROOT))

        roomRef.get()
            .addOnSuccessListener { snapshot ->

                if (!snapshot.exists()) {
                    onError("Room nahi mila.")
                    return@addOnSuccessListener
                }

                if (snapshot.getString("hostUid") != uid) {
                    onError("Sirf host game start kar sakta hai.")
                    return@addOnSuccessListener
                }

                roomRef.update(
                    mapOf(
                        "status" to "playing",
                        "startedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).addOnSuccessListener {
                    onSuccess()
                }.addOnFailureListener { error ->
                    onError(error.message ?: "Game start failed.")
                }
            }
            .addOnFailureListener { error ->
                onError(error.message ?: "Room check failed.")
            }
    }

    /**
     * Save a game-state map to Firestore.
     *
     * This method is a transport layer only.
     * Game rules and turn validation must be checked separately.
     */
    fun updateGameState(
        roomCode: String,
        gameState: Map<String, Any?>,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val uid = currentUid

        if (uid.isNullOrBlank()) {
            onError("Firebase login required.")
            return
        }

        val roomRef = db.collection(ROOMS)
            .document(roomCode.trim().uppercase(Locale.ROOT))

        roomRef.get()
            .addOnSuccessListener { snapshot ->

                if (!snapshot.exists()) {
                    onError("Room nahi mila.")
                    return@addOnSuccessListener
                }

                if (snapshot.getString("status") != "playing") {
                    onError("Game abhi start nahi hua.")
                    return@addOnSuccessListener
                }

                roomRef.update(
                    mapOf(
                        "gameState" to gameState,
                        "lastUpdatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).addOnSuccessListener {
                    onSuccess()
                }.addOnFailureListener { error ->
                    onError(error.message ?: "Game state save failed.")
                }
            }
            .addOnFailureListener { error ->
                onError(error.message ?: "Room check failed.")
            }
    }
        
    fun observeGameState(
    roomCode: String,
    onUpdate: (Map<String, Any?>?) -> Unit,
    onError: (String) -> Unit
): GameStateSubscription {

    val code = roomCode.trim().uppercase(Locale.ROOT)

    val registration = db.collection(ROOMS)
        .document(code)
        .addSnapshotListener { snapshot, error ->

            if (error != null) {
                onError(error.message ?: "Game listener error.")
                return@addSnapshotListener
            }

            if (snapshot == null || !snapshot.exists()) {
                onUpdate(null)
                return@addSnapshotListener
            }

            @Suppress("UNCHECKED_CAST")
            val gameData =
                snapshot.get("gameState") as? Map<String, Any?>

            onUpdate(gameData)
        }

    return GameStateSubscription(registration)
}
    /**
     * Leave a room.
     * Host leaving closes the room.
     */

fun leaveRoom(
    roomCode: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val uid = currentUid
    if (uid.isNullOrBlank()) {
        onError("Firebase login required.")
        return
    }

    val roomRef = db.collection(ROOMS)
        .document(roomCode.trim().uppercase(Locale.ROOT))

    roomRef.get()
        .addOnSuccessListener { snapshot ->
            if (!snapshot.exists()) {
                onSuccess()
                return@addOnSuccessListener
            }

            val isHost = snapshot.getString("hostUid") == uid
            val playerRef = roomRef.collection(PLAYERS).document(uid)

            val roomUpdate = if (isHost) {
                roomRef.update(
                    mapOf(
                        "status" to "closed",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                roomRef.update(
                    "updatedAt",
                    FieldValue.serverTimestamp()
                )
            }

            roomUpdate
                .addOnSuccessListener {
                    playerRef.delete()
                        .addOnSuccessListener {
                            onSuccess()
                        }
                        .addOnFailureListener { error ->
                            onError(error.message ?: "Room leave failed.")
                        }
                }
                .addOnFailureListener { error ->
                    onError(error.message ?: "Room update failed.")
                }
        }
        .addOnFailureListener { error ->
            onError(error.message ?: "Room load failed.")
        }
}

    /**
     * Look up a player using their Friend ID.
     */
    fun findFriend(
        friendId: String,
        onSuccess: (String, String) -> Unit,
        onError: (String) -> Unit
    ) {
        val cleanId = friendId.trim().uppercase(Locale.ROOT)

        if (cleanId.length != 8) {
            onError("Friend ID 8 characters ki honi chahiye.")
            return
        }

        db.collection(USERS)
            .whereEqualTo("friendId", cleanId)
            .limit(1)
            .get()
            .addOnSuccessListener { result ->

                val document = result.documents.firstOrNull()

                if (document == null) {
                    onError("Friend ID nahi mili.")
                    return@addOnSuccessListener
                }

                val name = document.getString("name") ?: "Player"
                onSuccess(document.id, name)
            }
            .addOnFailureListener { error ->
                onError(error.message ?: "Friend search failed.")
            }
    }
}
