package com.example.data.repository

import com.example.data.model.JerseyNumberEngine
import com.example.data.model.PlayerDto
import com.example.data.model.REALM_FCM_GLOBAL
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.tasks.await

internal object TransferJerseyHelper {
  suspend fun fetchClubPlayerRefs(db: FirebaseFirestore, clubId: String): List<DocumentReference> =
    if (clubId.isBlank()) {
      emptyList()
    } else {
      db.collection("players")
        .whereEqualTo("realm", REALM_FCM_GLOBAL)
        .whereEqualTo("clubId", clubId)
        .get()
        .await()
        .documents
        .map { it.reference }
    }

  fun resolveInTransaction(
    tx: Transaction,
    destClubPlayerRefs: List<DocumentReference>,
    incomingPlayer: PlayerDto,
  ): Int {
    val freshDestSquad = destClubPlayerRefs.mapNotNull { ref ->
      tx.get(ref).toObject(PlayerDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    }
    return JerseyNumberEngine.resolveDestinationShirtNumber(incomingPlayer, freshDestSquad).getOrThrow()
  }
}
