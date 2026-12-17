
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
    val roomRef = db.collection(ROOMS).document(code)

    // Initial state must contain all players and a valid first turn.
    val gamePlayers = initialGameState["players"] as? List<*>
    if (gamePlayers == null || gamePlayers.size !in 2..MAX_PLAYERS) {
        onError("Initial game state mein 2 se 6 players hone chahiye.")
        return
    }

    val currentTurn = (initialGameState["currentTurnSeat"] as? Number)
        ?.toInt()

    if (currentTurn == null || currentTurn !in gamePlayers.indices) {
        onError("Initial game ka first turn invalid hai.")
        return
    }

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

            val maxPlayers = (snapshot.getLong("maxPlayers") ?: 4L).toInt()

            roomRef.collection(PLAYERS)
                .get()
                .addOnSuccessListener { playersSnapshot ->
                    val players = playersSnapshot.documents

                    if (players.size < 2 || players.size > maxPlayers) {
                        onError("Room mein players ki sankhya valid nahi hai.")
                        return@addOnSuccessListener
                    }

                    if (players.size != gamePlayers.size) {
                        onError("Game State aur Room players ki sankhya alag hai.")
                        return@addOnSuccessListener
                    }

                    val hostPlayer = players.firstOrNull { it.id == uid }
                    if (hostPlayer == null ||
                        (hostPlayer.getLong("seat")?.toInt() != 0)
                    ) {
                        onError("Host ko seat 1 par hona chahiye.")
                        return@addOnSuccessListener
                    }

                    if (players.any { it.getBoolean("isReady") != true }) {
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

                    // One atomic room update: status and initial state together.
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
                        onError(error.message ?: "Game start aur state save nahi hua.")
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
