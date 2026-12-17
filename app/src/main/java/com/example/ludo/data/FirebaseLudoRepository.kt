
package com.example.ludo.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import java.util.Locale
import kotlin.random.Random

class FirebaseLudoRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    companion object {
        private const val USERS = "users"
        private const val ROOMS = "rooms"
        private const val PLAYERS = "players"
        private const val COMMANDS = "commands"

        const val FIRST_PLAYER_NAME = "Nirmal Gupta"
        const val MAX_PLAYERS = 6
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

    class GameCommandSubscription internal constructor(
        private val registration: ListenerRegistration
    ) {
        fun remove() {
            registration.remove()
        }
    }

    val currentUid: String?
        get() = auth.currentUser?.uid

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
            .addOnFailureListener {
                onError(it.message ?: "Firebase login failed.")
            }
    }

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

        val safeName = playerName.trim()
            .take(16)
            .ifBlank { "Player" }

        val userRef = db.collection(USERS).document(uid)

        userRef.get()
            .addOnSuccessListener { snapshot ->
                val savedFriendId = snapshot.getString("friendId")

                if (!savedFriendId.isNullOrBlank()) {
                    userRef.set(
                        mapOf(
                            "name" to safeName,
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
                    playerName = safeName,
                    avatarId = avatarId,
                    attemptsLeft = 5,
                    onSuccess = onSuccess,
                    onError = onError
                )
            }
            .addOnFailureListener {
                onError(it.message ?: "Friend ID load nahi hua.")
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
            onError("Unique Friend ID nahi ban payi.")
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
                    "name" to playerName,
                    "avatarId" to avatarId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )

                userRef.set(data, SetOptions.merge())
                    .addOnSuccessListener {
                        onSuccess(friendId)
                    }
                    .addOnFailureListener {
                        onError(it.message ?: "Friend ID save nahi hui.")
                    }
            }
            .addOnFailureListener {
                onError(it.message ?: "Friend ID check failed.")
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
            playerName = FIRST_PLAYER_NAME,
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
                                    .addOnFailureListener {
                                        roomRef.delete()
                                        onError(
                                            it.message
                                                ?: "Host room mein add nahi hua."
                                        )
                                    }
                            }
                            .addOnFailureListener {
                                onError(it.message ?: "Room create nahi hua.")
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
            .addOnFailureListener {
                onError(it.message ?: "Room check failed.")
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

        val safeName = playerName.trim()
            .take(16)
            .ifBlank { "Player" }

        getOrCreateFriendId(
            playerName = safeName,
            avatarId = avatarId,
            onSuccess = { friendId ->
                val roomRef = db.collection(ROOMS).document(code)

                roomRef.get()
                    .addOnSuccessListener { roomSnapshot ->
                        if (!roomSnapshot.exists()) {
                            onError("Room nahi mila.")
                            return@addOnSuccessListener
                        }

                        if (roomSnapshot.getString("status") != "waiting") {
                            onError("Ye room ab join nahi ho sakta.")
                            return@addOnSuccessListener
                        }

                        val maxPlayers =
                            (roomSnapshot.getLong("maxPlayers") ?: 4L)
                                .toInt()
                                .coerceIn(2, MAX_PLAYERS)

                        roomRef.collection(PLAYERS)
                            .get()
                            .addOnSuccessListener { playersSnapshot ->
                                val existing = playersSnapshot.documents
                                    .firstOrNull { it.id == uid }

                                if (existing != null) {
                                    onSuccess(code)
                                    return@addOnSuccessListener
                                }

                                if (playersSnapshot.size() >= maxPlayers) {
                                    onError("Room full hai.")
                                    return@addOnSuccessListener
                                }

                                val occupied = playersSnapshot.documents
                                    .mapNotNull {
                                        it.getLong("seat")?.toInt()
                                    }
                                    .toSet()

                                val freeSeat = (1 until maxPlayers)
                                    .firstOrNull { it !in occupied }

                                if (freeSeat == null) {
                                    onError("Seat available nahi hai.")
                                    return@addOnSuccessListener
                                }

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
                                    .addOnFailureListener {
                                        onError(
                                            it.message ?: "Room join failed."
                                        )
                                    }
                            }
                            .addOnFailureListener {
                                onError(
                                    it.message ?: "Players list load failed."
                                )
                            }
                    }
                    .addOnFailureListener {
                        onError(it.message ?: "Room load failed.")
                    }
            },
            onError = onError
        )
    }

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
            val room = latestRoom

            if (room == null || !room.exists()) {
                onUpdate(null)
                return
            }

            val createdAt = room.getTimestamp("createdAt")
                ?.toDate()?.time ?: 0L

            onUpdate(
                OnlineRoom(
                    roomCode = code,
                    hostUid = room.getString("hostUid") ?: "",
                    status = room.getString("status") ?: "waiting",
                    maxPlayers = (room.getLong("maxPlayers") ?: 4L).toInt(),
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
                    ?.mapNotNull { it.toOnlinePlayer() }
                    ?: emptyList()

                publish()
            }

        return RoomSubscription(
            listOf(roomListener, playersListener)
        )
    }

    private fun DocumentSnapshot.toOnlinePlayer(): OnlinePlayer? {
        val seatValue = getLong("seat")?.toInt() ?: return null

        return OnlinePlayer(
            uid = getString("uid") ?: id,
            friendId = getString("friendId") ?: "",
            name = getString("name") ?: "Player",
            avatarId = getString("avatarId") ?: "king",
            seat = seatValue,
            isReady = getBoolean("isReady") ?: false
        )
    }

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
            .addOnFailureListener {
                onError(it.message ?: "Ready status update failed.")
            }
    }

    // Host starts the match and saves the initial game state in one room update.
    fun startRoom(
        roomCode: String,
        initialGameState: Map<String, Any?>,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val uid = currentUid

        if (uid.isNullOrBlank()) {
            onError("Firebase login required.")
            return
        }

        val code = roomCode.trim().uppercase(Locale.ROOT)
        val gamePlayers = initialGameState["players"] as? List<*>

        if (gamePlayers == null || gamePlayers.size !in 2..MAX_PLAYERS) {
            onError("Initial game state mein 2 se 6 players hone chahiye.")
            return
        }

        val currentTurn =
            (initialGameState["currentTurnSeat"] as? Number)?.toInt()

        if (currentTurn == null || currentTurn !in gamePlayers.indices) {
            onError("Initial game ka first turn invalid hai.")
            return
        }

        val roomRef = db.collection(ROOMS).document(code)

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

                if (snapshot.getString("status") != "waiting") {
                    onError("Room already start ya close ho chuka hai.")
                    return@addOnSuccessListener
                }

                val maxPlayers =
                    (snapshot.getLong("maxPlayers") ?: 4L).toInt()

                roomRef.collection(PLAYERS)
                    .get()
                    .addOnSuccessListener { playersSnapshot ->
                        val players = playersSnapshot.documents

                        if (players.size !in 2..maxPlayers) {
                            onError("Room mein players ki sankhya valid nahi hai.")
                            return@addOnSuccessListener
                        }

                        if (players.size != gamePlayers.size) {
                            onError("Game State aur Room players ki sankhya alag hai.")
                            return@addOnSuccessListener
                        }

                        val hostPlayer = players.firstOrNull { it.id == uid }

                        if (hostPlayer == null ||
                            hostPlayer.getLong("seat")?.toInt() != 0
                        ) {
                            onError("Host ko seat 1 par hona chahiye.")
                            return@addOnSuccessListener
                        }

                        if (players.any {
                                it.getBoolean("isReady") != true
                            }
                        ) {
                            onError("Game start karne se pehle sabhi players Ready hon.")
                            return@addOnSuccessListener
                        }

                        val seats = players.mapNotNull {
                            it.getLong("seat")?.toInt()
                        }.sorted()

                        if (seats != players.indices.toList()) {
                            onError("Player seats mein gap ya duplicate hai.")
                            return@addOnSuccessListener
                        }

                        roomRef.update(
                            mapOf(
                                "status" to "playing",
                                "gameState" to initialGameState,
                                "lastUpdatedBy" to uid,
                                "startedAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).addOnSuccessListener {
                            onSuccess()
                        }.addOnFailureListener { error ->
                            onError(
                                error.message
                                    ?: "Game start aur initial state save nahi hui."
                            )
                        }
                    }
                    .addOnFailureListener { error ->
                        onError(error.message ?: "Players check failed.")
                    }
            }
            .addOnFailureListener { error ->
                onError(error.message ?: "Room check failed.")
            }
    }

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

                if (snapshot.getString("hostUid") != uid) {
                    onError("Sirf host game state update kar sakta hai.")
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
                }.addOnFailureListener {
                    onError(it.message ?: "Game state save failed.")
                }
            }
            .addOnFailureListener {
                onError(it.message ?: "Room load failed.")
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

    fun sendGameCommand(
        roomCode: String,
        commandType: String,
        tokenIndex: Int? = null,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val uid = currentUid

        if (uid.isNullOrBlank()) {
            onError("Firebase login required.")
            return
        }

        if (commandType !in setOf("ROLL_DICE", "MOVE_TOKEN")) {
            onError("Invalid game command.")
            return
        }

        if (commandType == "MOVE_TOKEN") {
            if (tokenIndex == null || tokenIndex !in 0..3) {
                onError("Valid token index 0 se 3 ke beech hona chahiye.")
                return
            }
        }

        val command = hashMapOf<String, Any>(
            "uid" to uid,
            "type" to commandType,
            "createdAt" to FieldValue.serverTimestamp()
        )

        if (tokenIndex != null) {
            command["tokenIndex"] = tokenIndex
        }

        db.collection(ROOMS)
            .document(roomCode.trim().uppercase(Locale.ROOT))
            .collection(COMMANDS)
            .add(command)
            .addOnSuccessListener {
                onSuccess()
            }
            .addOnFailureListener {
                onError(it.message ?: "Command send failed.")
            }
    }

    fun observeGameCommands(
        roomCode: String,
        onCommand: (String, Map<String, Any?>) -> Unit,
        onError: (String) -> Unit
    ): GameCommandSubscription {
        val registration = db.collection(ROOMS)
            .document(roomCode.trim().uppercase(Locale.ROOT))
            .collection(COMMANDS)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError(error.message ?: "Command listener error.")
                    return@addSnapshotListener
                }

                snapshot?.documentChanges
                    ?.filter {
                        it.type ==
                            com.google.firebase.firestore.DocumentChange.Type.ADDED
                    }
                    ?.forEach { change ->
                        onCommand(
                            change.document.id,
                            change.document.data ?: emptyMap<String, Any?>()
                        )
                    }
            }

        return GameCommandSubscription(registration)
    }

    fun deleteGameCommand(
        roomCode: String,
        commandId: String
    ) {
        db.collection(ROOMS)
            .document(roomCode.trim().uppercase(Locale.ROOT))
            .collection(COMMANDS)
            .document(commandId)
            .delete()
    }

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

                roomUpdate.addOnSuccessListener {
                    playerRef.delete()
                        .addOnSuccessListener {
                            onSuccess()
                        }
                        .addOnFailureListener {
                            onError(it.message ?: "Room leave failed.")
                        }
                }.addOnFailureListener {
                    onError(it.message ?: "Room update failed.")
                }
            }
            .addOnFailureListener {
                onError(it.message ?: "Room load failed.")
            }
    }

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
            .addOnFailureListener {
                onError(it.message ?: "Friend search failed.")
            }
    }
}
