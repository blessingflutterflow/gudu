package com.lokaleza.gudustokvel.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.messaging.FirebaseMessaging
import com.lokaleza.gudustokvel.data.model.Notification
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class NotificationRepository {
    private val db = FirebaseFirestore.getInstance()
    private val messaging = FirebaseMessaging.getInstance()

    /**
     * Subscribe to FCM topic for a stokvel (for admins)
     */
    suspend fun subscribeToStokvelNotifications(stokvelId: String): Result<Unit> {
        return try {
            messaging.subscribeToTopic("stokvel_${stokvelId}_admin").await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Unsubscribe from FCM topic
     */
    suspend fun unsubscribeFromStokvelNotifications(stokvelId: String): Result<Unit> {
        return try {
            messaging.unsubscribeFromTopic("stokvel_${stokvelId}_admin").await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get FCM token for this device
     */
    suspend fun getFcmToken(): String? {
        return try {
            messaging.token.await()
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Save FCM token to user's profile for direct notifications
     */
    suspend fun saveFcmToken(profileId: String, token: String): Result<Unit> {
        return try {
            db.collection("profiles").document(profileId)
                .update("fcmToken", token)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get notifications for a stokvel (real-time flow)
     * Returns all notifications for admins
     */
    fun getNotificationsFlow(stokvelId: String): Flow<List<Notification>> = callbackFlow {
        val listenerRegistration: ListenerRegistration = db.collection("stokvels")
            .document(stokvelId)
            .collection("notifications")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }

                val notifications = snapshot?.documents?.mapNotNull { doc ->
                    Notification.fromMap(doc.data ?: emptyMap(), doc.id)
                } ?: emptyList()

                trySend(notifications)
            }

        awaitClose { listenerRegistration.remove() }
    }

    /**
     * Get unread notification count (real-time flow)
     */
    fun getUnreadCountFlow(stokvelId: String): Flow<Int> = callbackFlow {
        val listenerRegistration: ListenerRegistration = db.collection("stokvels")
            .document(stokvelId)
            .collection("notifications")
            .whereEqualTo("isRead", false)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(0)
                    return@addSnapshotListener
                }

                trySend(snapshot?.size() ?: 0)
            }

        awaitClose { listenerRegistration.remove() }
    }

    /**
     * Mark a notification as read
     */
    suspend fun markAsRead(stokvelId: String, notificationId: String): Result<Unit> {
        return try {
            db.collection("stokvels")
                .document(stokvelId)
                .collection("notifications")
                .document(notificationId)
                .update("isRead", true)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Mark all notifications as read
     */
    suspend fun markAllAsRead(stokvelId: String): Result<Unit> {
        return try {
            val batch = db.batch()
            val unreadDocs = db.collection("stokvels")
                .document(stokvelId)
                .collection("notifications")
                .whereEqualTo("isRead", false)
                .get()
                .await()

            unreadDocs.documents.forEach { doc ->
                batch.update(doc.reference, "isRead", true)
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Delete a notification
     */
    suspend fun deleteNotification(stokvelId: String, notificationId: String): Result<Unit> {
        return try {
            db.collection("stokvels")
                .document(stokvelId)
                .collection("notifications")
                .document(notificationId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
