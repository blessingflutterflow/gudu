package com.lokaleza.gudustokvel.data.repository

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.lokaleza.gudustokvel.data.model.AdminBankDetails
import com.lokaleza.gudustokvel.data.model.MemberStatus
import com.lokaleza.gudustokvel.data.model.Profile
import com.lokaleza.gudustokvel.data.model.ProfileRole
import com.lokaleza.gudustokvel.data.model.Stokvel
import com.lokaleza.gudustokvel.data.model.StokvelMember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

class StokvelRepository {
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val client = OkHttpClient()

    val currentUser get() = auth.currentUser

    /**
     * Create a new stokvel with admin bank details
     */
    suspend fun createStokvel(
        name: String,
        description: String,
        requiresApproval: Boolean,
        creatorProfile: Profile,
        bankCode: String = "",
        bankName: String = "",
        accountNumber: String = "",
        accountName: String = ""
    ): Result<Stokvel> {
        return try {
            val stokvelId = firestore.collection("stokvels").document().id
            val inviteCode = generateUniqueInviteCode()

            // Create admin bank details if provided
            val adminBankDetails = if (bankCode.isNotEmpty() && accountNumber.isNotEmpty()) {
                AdminBankDetails(
                    bankCode = bankCode,
                    bankName = bankName,
                    accountNumber = accountNumber,
                    accountName = accountName,
                    verified = true // Already verified during input
                )
            } else null

            val stokvel = Stokvel(
                id = stokvelId,
                name = name,
                description = description,
                inviteCode = inviteCode,
                creatorId = creatorProfile.id,
                creatorUserId = creatorProfile.userId,
                requiresApproval = requiresApproval,
                canCreateNew = false, // Disabled by default
                memberCount = 1, // Creator is first member
                adminBankDetails = adminBankDetails
            )

            // Save stokvel to Firestore
            firestore.collection("stokvels")
                .document(stokvelId)
                .set(stokvel.toMap())
                .await()

            // If bank details provided, create Paystack subaccount
            if (adminBankDetails != null) {
                try {
                    val subaccountResult = createPaystackSubaccount(
                        stokvelId = stokvelId,
                        businessName = "$accountName - $name Admin",
                        bankCode = bankCode,
                        accountNumber = accountNumber,
                        accountName = accountName
                    )

                    if (subaccountResult.isSuccess) {
                        Log.d("StokvelRepository", "Subaccount created successfully")
                    } else {
                        Log.e("StokvelRepository", "Failed to create subaccount: ${subaccountResult.exceptionOrNull()?.message}")
                    }
                } catch (e: Exception) {
                    Log.e("StokvelRepository", "Error creating subaccount: ${e.message}")
                    // Continue even if subaccount creation fails - can retry later
                }
            }

            // Add creator as first member in subcollection
            val creatorMember = StokvelMember(
                profileId = creatorProfile.id,
                userId = creatorProfile.userId,
                role = ProfileRole.CREATOR,
                status = MemberStatus.ACTIVE
            )

            firestore.collection("stokvels")
                .document(stokvelId)
                .collection("members")
                .document(creatorProfile.id)
                .set(creatorMember.toMap())
                .await()

            // Also add creator to stokvel.members array (used by Cloud Functions for interest distribution)
            firestore.collection("stokvels")
                .document(stokvelId)
                .update("members", FieldValue.arrayUnion(creatorMember.toMap()))
                .await()

            // Update profile with stokvel ID and CREATOR role
            firestore.collection("profiles")
                .document(creatorProfile.id)
                .update(
                    mapOf(
                        "stokvelId" to stokvelId,
                        "role" to ProfileRole.CREATOR.name
                    )
                )
                .await()

            Result.success(stokvel)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Create Paystack subaccount for admin bank details
     */
    private suspend fun createPaystackSubaccount(
        stokvelId: String,
        businessName: String,
        bankCode: String,
        accountNumber: String,
        accountName: String
    ): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                val jsonBody = JSONObject().apply {
                    put("stokvelId", stokvelId)
                    put("businessName", businessName)
                    put("bankCode", bankCode)
                    put("accountNumber", accountNumber)
                    put("accountName", accountName)
                }

                val requestBody = jsonBody.toString()
                    .toRequestBody("application/json".toMediaType())

                val request = Request.Builder()
                    .url("https://us-central1-gudu-stokvel.cloudfunctions.net/createSubaccount")
                    .post(requestBody)
                    .build()

                client.newCall(request).execute().use { response ->
                    val responseBody = response.body?.string() ?: "{}"
                    val jsonResponse = JSONObject(responseBody)

                    if (response.isSuccessful && jsonResponse.optBoolean("success", false)) {
                        Result.success(true)
                    } else {
                        val error = jsonResponse.optString("error", "Failed to create subaccount")
                        Result.failure(Exception(error))
                    }
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    /**
     * Update admin bank details for a stokvel
     */
    suspend fun updateAdminBankDetails(
        stokvelId: String,
        bankCode: String,
        bankName: String,
        accountNumber: String,
        accountName: String
    ): Result<Boolean> {
        return try {
            // Get existing stokvel to check for existing subaccount
            val stokvelDoc = firestore.collection("stokvels")
                .document(stokvelId)
                .get()
                .await()

            val existingStokvel = if (stokvelDoc.exists()) {
                Stokvel.fromMap(stokvelDoc.data ?: emptyMap())
            } else {
                return Result.failure(Exception("Stokvel not found"))
            }

            val existingSubaccountCode = existingStokvel.adminBankDetails?.subaccountCode

            // Create or update Paystack subaccount
            if (existingSubaccountCode.isNullOrEmpty()) {
                // Create new subaccount
                val subaccountResult = createPaystackSubaccount(
                    stokvelId = stokvelId,
                    businessName = "$accountName - ${existingStokvel.name} Admin",
                    bankCode = bankCode,
                    accountNumber = accountNumber,
                    accountName = accountName
                )

                if (subaccountResult.isFailure) {
                    return Result.failure(subaccountResult.exceptionOrNull() ?: Exception("Failed to create subaccount"))
                }
            } else {
                // Update existing subaccount via Cloud Function
                val updateResult = updatePaystackSubaccount(
                    subaccountCode = existingSubaccountCode,
                    stokvelId = stokvelId,
                    businessName = "$accountName - ${existingStokvel.name} Admin",
                    bankCode = bankCode,
                    accountNumber = accountNumber
                )

                if (updateResult.isFailure) {
                    return Result.failure(updateResult.exceptionOrNull() ?: Exception("Failed to update subaccount"))
                }
            }

            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Update existing Paystack subaccount
     */
    private suspend fun updatePaystackSubaccount(
        subaccountCode: String,
        stokvelId: String,
        businessName: String,
        bankCode: String,
        accountNumber: String
    ): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                val jsonBody = JSONObject().apply {
                    put("subaccountCode", subaccountCode)
                    put("stokvelId", stokvelId)
                    put("businessName", businessName)
                    put("bankCode", bankCode)
                    put("accountNumber", accountNumber)
                }

                val requestBody = jsonBody.toString()
                    .toRequestBody("application/json".toMediaType())

                val request = Request.Builder()
                    .url("https://us-central1-gudu-stokvel.cloudfunctions.net/updateSubaccount")
                    .post(requestBody)
                    .build()

                client.newCall(request).execute().use { response ->
                    val responseBody = response.body?.string() ?: "{}"
                    val jsonResponse = JSONObject(responseBody)

                    if (response.isSuccessful && jsonResponse.optBoolean("success", false)) {
                        Result.success(true)
                    } else {
                        val error = jsonResponse.optString("error", "Failed to update subaccount")
                        Result.failure(Exception(error))
                    }
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    /**
     * Validate invite code and return stokvel if valid
     */
    suspend fun validateInviteCode(inviteCode: String): Result<Stokvel?> {
        return try {
            val querySnapshot = firestore.collection("stokvels")
                .whereEqualTo("inviteCode", inviteCode.uppercase())
                .get()
                .await()

            if (querySnapshot.documents.isEmpty()) {
                Result.success(null) // Invalid code
            } else {
                val stokvel = Stokvel.fromMap(querySnapshot.documents[0].data ?: emptyMap())
                Result.success(stokvel)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Join a stokvel with an invite code
     */
    suspend fun joinStokvel(
        inviteCode: String,
        profile: Profile
    ): Result<Stokvel> {
        return try {
            // Validate invite code first
            val validationResult = validateInviteCode(inviteCode)
            val stokvel = validationResult.getOrNull()
                ?: return Result.failure(Exception("Invalid invite code"))

            // Check if profile is already in this stokvel
            val existingMember = firestore.collection("stokvels")
                .document(stokvel.id)
                .collection("members")
                .document(profile.id)
                .get()
                .await()

            if (existingMember.exists()) {
                return Result.failure(Exception("You are already a member of this stokvel"))
            }

            // Determine initial status
            val memberStatus = if (stokvel.requiresApproval) {
                MemberStatus.PENDING
            } else {
                MemberStatus.ACTIVE
            }

            val newMember = StokvelMember(
                profileId = profile.id,
                userId = profile.userId,
                role = ProfileRole.MEMBER,
                status = memberStatus
            )

            // Add member to subcollection (for backwards compatibility)
            firestore.collection("stokvels")
                .document(stokvel.id)
                .collection("members")
                .document(profile.id)
                .set(newMember.toMap())
                .await()

            // Also add to stokvel.members array
            firestore.collection("stokvels")
                .document(stokvel.id)
                .update("members", FieldValue.arrayUnion(newMember.toMap()))
                .await()

            // Update stokvel memberCount (only count ACTIVE members)
            val newMemberCount = if (memberStatus == MemberStatus.ACTIVE) {
                stokvel.memberCount + 1
            } else {
                stokvel.memberCount // Don't count pending members
            }

            firestore.collection("stokvels")
                .document(stokvel.id)
                .update(
                    mapOf(
                        "memberCount" to newMemberCount,
                        "updatedAt" to System.currentTimeMillis()
                    )
                )
                .await()

            // Only set profile's stokvelId if member is ACTIVE (approved)
            // Pending members should not have access to the stokvel yet
            if (memberStatus == MemberStatus.ACTIVE) {
                firestore.collection("profiles")
                    .document(profile.id)
                    .update(
                        mapOf(
                            "stokvelId" to stokvel.id,
                            "role" to ProfileRole.MEMBER.name
                        )
                    )
                    .await()

                Result.success(stokvel.copy(
                    memberCount = newMemberCount,
                    updatedAt = System.currentTimeMillis()
                ))
            } else {
                // Member is pending - create notification for admin
                val notificationData = mapOf(
                    "type" to "member_pending",
                    "title" to "New Join Request",
                    "message" to "${profile.displayName} ${profile.surname} wants to join ${stokvel.name}",
                    "data" to mapOf(
                        "profileId" to profile.id,
                        "profileName" to "${profile.displayName} ${profile.surname}",
                        "navigateTo" to "member_approval"
                    ),
                    "isRead" to false,
                    "createdAt" to System.currentTimeMillis(),
                    "stokvelId" to stokvel.id
                )

                firestore.collection("stokvels")
                    .document(stokvel.id)
                    .collection("notifications")
                    .add(notificationData)
                    .await()

                // Return failure with specific message so UI can show appropriate feedback
                Result.failure(Exception("PENDING_APPROVAL:Your request to join ${stokvel.name} has been submitted. Please wait for admin approval."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get all stokvels for a user (based on their profiles)
     */
    suspend fun getUserStokvels(profileIds: List<String>): Result<List<Stokvel>> {
        return try {
            if (profileIds.isEmpty()) {
                return Result.success(emptyList())
            }

            val stokvels = mutableListOf<Stokvel>()
            val stokvelIds = mutableSetOf<String>()

            // Get stokvelId from each profile
            for (profileId in profileIds) {
                val profileDoc = firestore.collection("profiles")
                    .document(profileId)
                    .get()
                    .await()

                if (profileDoc.exists()) {
                    val stokvelId = profileDoc.getString("stokvelId")
                    if (!stokvelId.isNullOrEmpty()) {
                        stokvelIds.add(stokvelId)
                    }
                }
            }

            // Fetch each unique stokvel
            for (stokvelId in stokvelIds) {
                val stokvelDoc = firestore.collection("stokvels")
                    .document(stokvelId)
                    .get()
                    .await()

                if (stokvelDoc.exists()) {
                    val stokvel = Stokvel.fromMap(stokvelDoc.data ?: emptyMap())
                    stokvels.add(stokvel)
                }
            }

            Result.success(stokvels)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get a specific stokvel by ID
     */
    suspend fun getStokvel(stokvelId: String): Result<Stokvel?> {
        return try {
            val doc = firestore.collection("stokvels")
                .document(stokvelId)
                .get()
                .await()

            if (doc.exists()) {
                val stokvel = Stokvel.fromMap(doc.data ?: emptyMap())
                Result.success(stokvel)
            } else {
                Result.success(null)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Generate a unique invite code
     */
    private suspend fun generateUniqueInviteCode(): String {
        var code: String
        var isUnique = false

        do {
            code = Stokvel.generateInviteCode()
            val result = validateInviteCode(code)
            isUnique = result.getOrNull() == null
        } while (!isUnique)

        return code
    }

    /**
     * Approve a pending member
     */
    suspend fun approveMember(stokvelId: String, profileId: String): Result<Boolean> {
        return try {
            val stokvel = getStokvel(stokvelId).getOrNull()
                ?: return Result.failure(Exception("Stokvel not found"))

            // Verify member is pending
            val memberDoc = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("members")
                .document(profileId)
                .get()
                .await()

            if (!memberDoc.exists()) {
                return Result.failure(Exception("Member not found"))
            }

            val status = memberDoc.getString("status")
            if (status != MemberStatus.PENDING.name) {
                return Result.failure(Exception("Member is not pending approval"))
            }

            // Get member data for updating the array
            val memberData = memberDoc.data ?: return Result.failure(Exception("Member data missing"))
            val userId = memberData["userId"] as? String ?: ""
            val role = memberData["role"] as? String ?: ProfileRole.MEMBER.name
            val joinedAt = memberData["joinedAt"] as? Long ?: System.currentTimeMillis()

            // Update member status in subcollection
            firestore.collection("stokvels")
                .document(stokvelId)
                .collection("members")
                .document(profileId)
                .update(
                    mapOf(
                        "status" to MemberStatus.ACTIVE.name,
                        "approvedAt" to System.currentTimeMillis()
                    )
                )
                .await()

            // Update the member in stokvel.members array
            // First remove the old entry, then add updated one
            val oldMemberMap = mapOf(
                "profileId" to profileId,
                "userId" to userId,
                "role" to role,
                "status" to MemberStatus.PENDING.name,
                "joinedAt" to joinedAt
            )
            val newMemberMap = mapOf(
                "profileId" to profileId,
                "userId" to userId,
                "role" to role,
                "status" to MemberStatus.ACTIVE.name,
                "joinedAt" to joinedAt,
                "approvedAt" to System.currentTimeMillis()
            )

            firestore.collection("stokvels")
                .document(stokvelId)
                .update("members", FieldValue.arrayRemove(oldMemberMap))
                .await()

            firestore.collection("stokvels")
                .document(stokvelId)
                .update("members", FieldValue.arrayUnion(newMemberMap))
                .await()

            // Increment memberCount
            firestore.collection("stokvels")
                .document(stokvelId)
                .update(
                    mapOf(
                        "memberCount" to stokvel.memberCount + 1,
                        "updatedAt" to System.currentTimeMillis()
                    )
                )
                .await()

            // NOW set the profile's stokvelId since they're approved
            firestore.collection("profiles")
                .document(profileId)
                .update(
                    mapOf(
                        "stokvelId" to stokvelId,
                        "role" to ProfileRole.MEMBER.name
                    )
                )
                .await()

            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get all members of a stokvel
     */
    suspend fun getStokvelMembers(stokvelId: String): Result<List<StokvelMember>> {
        return try {
            val memberDocs = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("members")
                .get()
                .await()

            val members = memberDocs.documents.mapNotNull { doc ->
                doc.data?.let { StokvelMember.fromMap(it) }
            }

            Result.success(members)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get a specific member from a stokvel
     */
    suspend fun getStokvelMember(stokvelId: String, profileId: String): Result<StokvelMember?> {
        return try {
            val memberDoc = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("members")
                .document(profileId)
                .get()
                .await()

            if (memberDoc.exists()) {
                val member = StokvelMember.fromMap(memberDoc.data ?: emptyMap())
                Result.success(member)
            } else {
                Result.success(null)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Remove a member from stokvel (sets REMOVED status to preserve history)
     * - Revokes access to stokvel
     * - Prevents future transactions
     * - Preserves historical records for auditing
     * - Outstanding loans remain (must still be repaid)
     */
    suspend fun removeMember(stokvelId: String, profileId: String): Result<Boolean> {
        return try {
            val stokvel = getStokvel(stokvelId).getOrNull()
                ?: return Result.failure(Exception("Stokvel not found"))

            // Get member to check if they were active
            val memberDoc = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("members")
                .document(profileId)
                .get()
                .await()

            if (!memberDoc.exists()) {
                return Result.failure(Exception("Member not found"))
            }

            val wasActive = memberDoc.getString("status") == MemberStatus.ACTIVE.name

            // Set member status to REMOVED (preserve history instead of deleting)
            firestore.collection("stokvels")
                .document(stokvelId)
                .collection("members")
                .document(profileId)
                .update(
                    mapOf(
                        "status" to MemberStatus.REMOVED.name,
                        "removedAt" to System.currentTimeMillis()
                    )
                )
                .await()

            // Decrement memberCount if member was active
            if (wasActive) {
                firestore.collection("stokvels")
                    .document(stokvelId)
                    .update(
                        mapOf(
                            "memberCount" to (stokvel.memberCount - 1).coerceAtLeast(0),
                            "updatedAt" to System.currentTimeMillis()
                        )
                    )
                    .await()
            }

            // Update profile to remove stokvel association
            firestore.collection("profiles")
                .document(profileId)
                .update(
                    mapOf(
                        "stokvelId" to null,
                        "role" to ProfileRole.MEMBER.name
                    )
                )
                .await()

            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Reject a pending member (sets REMOVED status)
     */
    suspend fun rejectMember(stokvelId: String, profileId: String): Result<Boolean> {
        return try {
            // Get member to verify they are pending
            val memberDoc = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("members")
                .document(profileId)
                .get()
                .await()

            if (!memberDoc.exists()) {
                return Result.failure(Exception("Member not found"))
            }

            val status = memberDoc.getString("status")
            if (status != MemberStatus.PENDING.name) {
                return Result.failure(Exception("Member is not pending approval"))
            }

            // Set member status to REMOVED
            firestore.collection("stokvels")
                .document(stokvelId)
                .collection("members")
                .document(profileId)
                .update(
                    mapOf(
                        "status" to MemberStatus.REMOVED.name,
                        "removedAt" to System.currentTimeMillis()
                    )
                )
                .await()

            // Update profile to remove stokvel association
            firestore.collection("profiles")
                .document(profileId)
                .update(
                    mapOf(
                        "stokvelId" to null,
                        "role" to ProfileRole.MEMBER.name
                    )
                )
                .await()

            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Promote a member to ADMIN role
     * Only CREATOR or existing ADMIN can promote others
     */
    suspend fun promoteToAdmin(stokvelId: String, profileId: String): Result<Boolean> {
        return try {
            // Verify member exists and is ACTIVE
            val memberDoc = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("members")
                .document(profileId)
                .get()
                .await()

            if (!memberDoc.exists()) {
                return Result.failure(Exception("Member not found"))
            }

            val status = memberDoc.getString("status")
            if (status != MemberStatus.ACTIVE.name) {
                return Result.failure(Exception("Only active members can be promoted"))
            }

            val currentRole = memberDoc.getString("role")
            if (currentRole == ProfileRole.CREATOR.name) {
                return Result.failure(Exception("Cannot change creator's role"))
            }

            if (currentRole == ProfileRole.ADMIN.name) {
                return Result.failure(Exception("Member is already an admin"))
            }

            // Update member role in stokvel members subcollection
            firestore.collection("stokvels")
                .document(stokvelId)
                .collection("members")
                .document(profileId)
                .update("role", ProfileRole.ADMIN.name)
                .await()

            // Update profile role
            firestore.collection("profiles")
                .document(profileId)
                .update("role", ProfileRole.ADMIN.name)
                .await()

            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Demote an admin back to regular member
     * Only CREATOR can demote admins
     */
    suspend fun demoteToMember(stokvelId: String, profileId: String): Result<Boolean> {
        return try {
            // Verify member exists
            val memberDoc = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("members")
                .document(profileId)
                .get()
                .await()

            if (!memberDoc.exists()) {
                return Result.failure(Exception("Member not found"))
            }

            val currentRole = memberDoc.getString("role")
            if (currentRole == ProfileRole.CREATOR.name) {
                return Result.failure(Exception("Cannot demote the creator"))
            }

            if (currentRole == ProfileRole.MEMBER.name) {
                return Result.failure(Exception("Member is not an admin"))
            }

            // Update member role in stokvel members subcollection
            firestore.collection("stokvels")
                .document(stokvelId)
                .collection("members")
                .document(profileId)
                .update("role", ProfileRole.MEMBER.name)
                .await()

            // Update profile role
            firestore.collection("profiles")
                .document(profileId)
                .update("role", ProfileRole.MEMBER.name)
                .await()

            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get pending members awaiting approval
     */
    suspend fun getPendingMembers(stokvelId: String): Result<List<StokvelMember>> {
        return try {
            val memberDocs = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("members")
                .whereEqualTo("status", MemberStatus.PENDING.name)
                .get()
                .await()

            val members = memberDocs.documents.mapNotNull { doc ->
                doc.data?.let { StokvelMember.fromMap(it) }
            }

            Result.success(members)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get only active members (excludes PENDING and REMOVED)
     */
    suspend fun getActiveMembers(stokvelId: String): Result<List<StokvelMember>> {
        return try {
            val memberDocs = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("members")
                .whereEqualTo("status", MemberStatus.ACTIVE.name)
                .get()
                .await()

            val members = memberDocs.documents.mapNotNull { doc ->
                doc.data?.let { StokvelMember.fromMap(it) }
            }

            Result.success(members)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
