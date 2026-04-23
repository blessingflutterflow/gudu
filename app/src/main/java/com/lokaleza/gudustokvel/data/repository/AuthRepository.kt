package com.lokaleza.gudustokvel.data.repository

import android.app.Activity
import android.util.Log
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.lokaleza.gudustokvel.data.model.Profile
import com.lokaleza.gudustokvel.data.model.ProfileRole
import com.lokaleza.gudustokvel.data.model.User
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

class AuthRepository {
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val messaging = FirebaseMessaging.getInstance()

    private var verificationId: String? = null
    private var resendToken: PhoneAuthProvider.ForceResendingToken? = null

    val currentUser get() = auth.currentUser

    fun isUserLoggedIn(): Boolean = currentUser != null

    /**
     * Get FCM token for push notifications
     */
    suspend fun getFcmToken(): String? {
        return try {
            messaging.token.await()
        } catch (e: Exception) {
            Log.e("AuthRepository", "Failed to get FCM token: ${e.message}")
            null
        }
    }

    /**
     * Save FCM token to user's profile
     */
    suspend fun saveFcmTokenToProfile(profileId: String): Result<Unit> {
        return try {
            val token = getFcmToken()
            if (token != null) {
                firestore.collection("profiles")
                    .document(profileId)
                    .update("fcmToken", token)
                    .await()
                Log.d("AuthRepository", "FCM token saved to profile: $profileId")
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("AuthRepository", "Failed to save FCM token: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Subscribe to FCM topic for admin notifications
     */
    suspend fun subscribeToAdminTopic(stokvelId: String): Result<Unit> {
        return try {
            messaging.subscribeToTopic("stokvel_${stokvelId}_admin").await()
            Log.d("AuthRepository", "Subscribed to admin topic for stokvel: $stokvelId")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("AuthRepository", "Failed to subscribe to topic: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun sendVerificationCode(
        phoneNumber: String,
        activity: Activity,
        isResend: Boolean = false,
        onCodeSent: (String) -> Unit,
        onVerificationCompleted: (PhoneAuthCredential) -> Unit,
        onVerificationFailed: (Exception) -> Unit
    ) {
        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                Log.d("AuthRepository", "onVerificationCompleted: Instant verification successful")
                onVerificationCompleted(credential)
            }

            override fun onVerificationFailed(e: FirebaseException) {
                Log.e("AuthRepository", "onVerificationFailed: ${e.message}", e)
                onVerificationFailed(e)
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                Log.d("AuthRepository", "onCodeSent: Verification ID received: $verificationId")
                this@AuthRepository.verificationId = verificationId
                this@AuthRepository.resendToken = token
                onCodeSent(verificationId)
            }
        }

        Log.d("AuthRepository", "Starting phone verification for: $phoneNumber (isResend=$isResend)")
        val builder = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(phoneNumber)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)

        if (isResend && resendToken != null) {
            builder.setForceResendingToken(resendToken!!)
        }

        PhoneAuthProvider.verifyPhoneNumber(builder.build())
    }

    suspend fun verifyCode(code: String): Result<Boolean> {
        return try {
            val vId = verificationId
            if (vId == null) {
                Log.e("AuthRepository", "verifyCode: verificationId is null")
                return Result.failure(Exception("Verification ID is null"))
            }

            Log.d("AuthRepository", "verifyCode: Attempting sign-in with code...")
            val credential = PhoneAuthProvider.getCredential(vId, code)
            auth.signInWithCredential(credential).await()
            Log.d("AuthRepository", "verifyCode: Sign-in successful")

            Result.success(true)
        } catch (e: Exception) {
            Log.e("AuthRepository", "verifyCode: Sign-in failed: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun signInWithCredential(credential: PhoneAuthCredential): Result<Boolean> {
        return try {
            auth.signInWithCredential(credential).await()
            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createUserProfile(
        displayName: String,
        surname: String,
        email: String
    ): Result<Profile> {
        return try {
            val firebaseUser = currentUser
                ?: return Result.failure(Exception("No authenticated user"))

            // Create User document
            val user = User(
                uid = firebaseUser.uid,
                phoneNumber = firebaseUser.phoneNumber ?: "",
                email = email,
                currentProfileId = null,
                profileIds = emptyList()
            )

            firestore.collection("users")
                .document(firebaseUser.uid)
                .set(user.toMap())
                .await()

            // Create first Profile document
            val profileId = firestore.collection("profiles").document().id
            val profile = Profile(
                id = profileId,
                userId = firebaseUser.uid,
                stokvelId = null,
                displayName = displayName,
                surname = surname,
                role = ProfileRole.MEMBER
            )

            firestore.collection("profiles")
                .document(profileId)
                .set(profile.toMap())
                .await()

            // Update user with profile ID
            firestore.collection("users")
                .document(firebaseUser.uid)
                .update(
                    mapOf(
                        "profileIds" to listOf(profileId),
                        "currentProfileId" to profileId
                    )
                )
                .await()

            // Save FCM token to profile for push notifications
            saveFcmTokenToProfile(profileId)

            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Add an additional profile for the current user (max 3 profiles)
     * If user already has profiles in a stokvel, the new profile inherits that stokvelId
     * and is automatically added as a member of that stokvel.
     */
    suspend fun addAdditionalProfile(
        displayName: String,
        surname: String
    ): Result<Profile> {
        return try {
            val firebaseUser = currentUser
                ?: return Result.failure(Exception("No authenticated user"))

            // Get user document to check profile count
            val userDoc = firestore.collection("users")
                .document(firebaseUser.uid)
                .get()
                .await()

            if (!userDoc.exists()) {
                return Result.failure(Exception("User document not found"))
            }

            val user = User.fromMap(userDoc.data ?: emptyMap())

            // Check if user already has 3 profiles
            if (user.profileIds.size >= 3) {
                return Result.failure(Exception("Maximum 3 profiles allowed per account"))
            }

            // Check if user's existing profiles are in a stokvel - inherit stokvelId if so
            var inheritedStokvelId: String? = null
            for (existingProfileId in user.profileIds) {
                val existingProfileDoc = firestore.collection("profiles")
                    .document(existingProfileId)
                    .get()
                    .await()

                if (existingProfileDoc.exists()) {
                    val existingStokvelId = existingProfileDoc.getString("stokvelId")
                    if (!existingStokvelId.isNullOrEmpty()) {
                        inheritedStokvelId = existingStokvelId
                        break
                    }
                }
            }

            // Create new profile with inherited stokvelId (if any)
            val profileId = firestore.collection("profiles").document().id
            val profile = Profile(
                id = profileId,
                userId = firebaseUser.uid,
                stokvelId = inheritedStokvelId, // Inherit stokvelId from existing profiles
                displayName = displayName,
                surname = surname,
                role = ProfileRole.MEMBER
            )

            firestore.collection("profiles")
                .document(profileId)
                .set(profile.toMap())
                .await()

            // Add profile ID to user's profileIds list
            val updatedProfileIds = user.profileIds.toMutableList()
            updatedProfileIds.add(profileId)

            firestore.collection("users")
                .document(firebaseUser.uid)
                .update("profileIds", updatedProfileIds)
                .await()

            // If inheriting stokvelId, also add this profile as a member of the stokvel
            if (inheritedStokvelId != null) {
                // Add to members subcollection
                val memberData = mapOf(
                    "profileId" to profileId,
                    "userId" to firebaseUser.uid,
                    "displayName" to displayName,
                    "surname" to surname,
                    "status" to "ACTIVE",
                    "joinedAt" to System.currentTimeMillis(),
                    "approvedAt" to System.currentTimeMillis()
                )

                firestore.collection("stokvels")
                    .document(inheritedStokvelId)
                    .collection("members")
                    .document(profileId)
                    .set(memberData)
                    .await()

                // Also add to stokvel.members array for consistency
                val stokvelDoc = firestore.collection("stokvels")
                    .document(inheritedStokvelId)
                    .get()
                    .await()

                if (stokvelDoc.exists()) {
                    @Suppress("UNCHECKED_CAST")
                    val membersArray = stokvelDoc.get("members") as? MutableList<Map<String, Any>>
                        ?: mutableListOf()

                    val newMember = mapOf(
                        "profileId" to profileId,
                        "userId" to firebaseUser.uid,
                        "displayName" to displayName,
                        "surname" to surname,
                        "status" to "ACTIVE",
                        "joinedAt" to System.currentTimeMillis(),
                        "approvedAt" to System.currentTimeMillis()
                    )

                    val updatedMembers = membersArray.toMutableList()
                    updatedMembers.add(newMember)

                    // Update members array and increment memberCount
                    val currentCount = (stokvelDoc.data?.get("memberCount") as? Number)?.toInt() ?: 0
                    firestore.collection("stokvels")
                        .document(inheritedStokvelId)
                        .update(
                            mapOf(
                                "members" to updatedMembers,
                                "memberCount" to currentCount + 1
                            )
                        )
                        .await()
                }

                android.util.Log.d("AuthRepository", "New profile $profileId added to stokvel $inheritedStokvelId")
            }

            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getUserProfile(): Result<User?> {
        return try {
            val firebaseUser = currentUser ?: return Result.success(null)

            val doc = firestore.collection("users")
                .document(firebaseUser.uid)
                .get()
                .await()

            if (doc.exists()) {
                val user = User.fromMap(doc.data ?: emptyMap())
                Result.success(user)
            } else {
                Result.success(null)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getCurrentProfile(profileId: String): Result<Profile?> {
        return try {
            val doc = firestore.collection("profiles")
                .document(profileId)
                .get()
                .await()

            if (doc.exists()) {
                val profile = Profile.fromMap(doc.data ?: emptyMap())
                Result.success(profile)
            } else {
                Result.success(null)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signInWithEmail(email: String, password: String): Result<Boolean> {
        return try {
            auth.signInWithEmailAndPassword(email, password).await()
            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signUpWithEmail(email: String, password: String): Result<Boolean> {
        return try {
            auth.createUserWithEmailAndPassword(email, password).await()
            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun signOut() {
        auth.signOut()
    }
}
