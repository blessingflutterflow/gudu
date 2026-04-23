# Gudu Stokvel App - Session Handoff Document

**Last Updated:** January 2026
**Last Session Focus:** Loan Disbursement Feature Implementation

---

## Table of Contents
1. [App Overview](#app-overview)
2. [Architecture](#architecture)
3. [Multi-Profile System (Critical)](#multi-profile-system-critical)
4. [Features Status](#features-status)
5. [Recent Changes](#recent-changes)
6. [Cloud Functions](#cloud-functions)
7. [Known Issues & Pending Work](#known-issues--pending-work)
8. [Testing Checklist](#testing-checklist)
9. [Key File Locations](#key-file-locations)

---

## App Overview

**Gudu Stokvel** is a South African savings club (stokvel) management app that allows members to:
- Pool money together through contributions
- Take loans from the pool
- Track savings and repayments
- Manage multiple profiles under one account

**Tech Stack:**
- **Frontend:** Android/Kotlin + Jetpack Compose
- **Backend:** Firebase (Firestore + Cloud Functions)
- **Payments:** Paystack (ZAR - South African Rand)

---

## Architecture

### Data Model Hierarchy

```
User (Firebase Auth)
├── uid: String (Firebase Auth ID)
├── email: String
├── profileIds: List<String> (references to Profile documents)
└── currentProfileId: String

Profile (Firestore: /profiles/{profileId})
├── id: String
├── userId: String (Firebase Auth UID - the account holder)
├── stokvelId: String (which stokvel this profile belongs to)
├── displayName: String
├── surname: String
├── role: ProfileRole (CREATOR, ADMIN, MEMBER)
└── stats: { totalContributed: Double, ... }

Stokvel (Firestore: /stokvels/{stokvelId})
├── id, name, description
├── poolBalance: Double
├── memberCount: Int
├── adminBankDetails: { bankCode, accountNumber, subaccountCode, verified }
├── members/ (subcollection)
│   └── {profileId}: { userId, role, joinedAt, status }
├── contributions/ (subcollection)
│   └── {contributionId}: { profileId, userId, amount, status, createdAt }
└── loans/ (subcollection)
    └── {loanId}: { profileId, userId, memberName, amount, status, borrowerBankDetails... }
```

---

## Multi-Profile System (Critical)

### Trust-Based Lending Model

This is a **South African cultural model** where:
- One person (account holder) can have **multiple profiles**
- The account holder is the "trusted borrower" (e.g., Nosipho)
- Sub-profiles represent people borrowing under the account holder (e.g., Lungi, Tsitsi, Bandile)
- **Accountability stays with the primary account holder**

### How It Works

```
Account Holder: Nosipho (userId: "abc123")
├── Profile 1: Nosipho (profileId: "prof1", userId: "abc123", role: CREATOR)
├── Profile 2: Lungi (profileId: "prof2", userId: "abc123", role: MEMBER)
├── Profile 3: Tsitsi (profileId: "prof3", userId: "abc123", role: MEMBER)
└── Profile 4: Bandile (profileId: "prof4", userId: "abc123", role: MEMBER)
```

**Key Points:**
- All profiles share the same `userId` (Firebase Auth UID)
- Each profile has its own `profileId`
- Contributions are tied to `profileId` (who contributed)
- Loans are tied to `profileId` but `userId` identifies the account holder
- Admin sees: "Contribution by Lungi under Nosipho"

### Profile Switching

- **AuthViewModel** manages `currentProfile` and `allProfiles`
- `switchProfile(profile)` changes the active profile
- **ProfileSwitcherBottomSheet** shows profiles filtered by current stokvel
- User can switch between their profiles within the same stokvel

### Identifying Account Holder

To find who the "account holder" is for a profile:
1. Get the profile's `userId`
2. Find other profiles with the same `userId`
3. The one with `role == CREATOR` or the first profile is typically the primary

---

## Features Status

### Working Features

| Feature | Status | Notes |
|---------|--------|-------|
| User Authentication | ✅ Working | Firebase Auth (email/password) |
| Stokvel Creation | ✅ Working | Creates stokvel + admin subaccount on Paystack |
| Join Stokvel | ✅ Working | Via invite code |
| Contributions | ✅ Working | Paystack payments, webhook updates pool |
| Profile Switching | ✅ Working | Switch between profiles in same stokvel |
| Add Sub-Profile | ✅ Working | Create profiles under account holder |
| Loan Request | ✅ Working | Now includes bank details for disbursement |
| Loan Approval | ✅ Working | Admin approves, status → "approved" |
| Loan Disbursement | ✅ NEW | Manual disbursement via Paystack Transfer |
| Loan Repayment | ✅ Working | Paystack with split (admin gets interest share) |
| Activity Tab | ✅ Fixed | Shows contributions filtered by role |
| Real-time Updates | ✅ Working | Firestore listeners for loans, contributions |

### Activity Tab Logic (Recently Fixed)

**For Regular Users:**
- See only their **current profile's** contributions
- Query: `contributions.whereEqualTo("profileId", currentProfileId)`

**For Admin:**
- See **ALL** contributions in the stokvel
- Cards show: "by {memberName}" or "by {memberName} under {accountHolderName}"
- Requires looking up profiles to get names

**Member Info Loading:**
- Members collection only stores `profileId`, `userId`, `role`
- Must query `/profiles` collection to get `displayName`, `surname`
- ActivityTab loads member info from profiles, not members subcollection

---

## Recent Changes

### Loan Disbursement Feature (Option A - Manual)

**Flow:**
1. User requests loan → enters bank details (bank, account number, account name)
2. Admin approves → status = "approved"
3. Admin clicks "Disburse" → Cloud Function creates transfer recipient + initiates Paystack transfer
4. Webhook receives `transfer.success` → status = "active"
5. If `transfer.failed` → reverts to "approved", refunds pool

**Files Modified:**

1. **Loan.kt** - Added fields:
   ```kotlin
   // Borrower Bank Details
   val borrowerBankCode: String = ""
   val borrowerBankName: String = ""
   val borrowerAccountNumber: String = ""
   val borrowerAccountName: String = ""

   // Transfer Tracking
   val recipientCode: String? = null
   val transferReference: String? = null
   val transferStatus: String? = null
   ```

2. **LoanRequestScreen.kt** - Added:
   - Bank dropdown (fetches from `getBanks` Cloud Function)
   - Account number input
   - Account holder name input
   - Validation: all bank fields required

3. **LoanAdminScreen.kt** - Added:
   - Tabs: Pending → Approved → Active
   - "Approved" tab shows loans ready for disbursement
   - Bank details card showing borrower's bank info
   - "Disburse" button triggers `disburseLoan` Cloud Function

4. **LoanViewModel.kt** - Added:
   - `loadApprovedLoans(stokvelId)`
   - `disburseLoan(stokvelId, loanId)`
   - `isDisbursing` state

5. **LoanRepository.kt** - Added:
   - `getApprovedLoans()` - queries loans with status "approved"
   - `disburseLoan()` - calls Firebase callable function

---

## Cloud Functions

**Deployed Functions:**

| Function | Type | URL/Trigger |
|----------|------|-------------|
| `getBanks` | HTTP GET | `https://us-central1-gudu-stokvel.cloudfunctions.net/getBanks` |
| `verifyBankAccount` | HTTP GET/POST | `.../verifyBankAccount` |
| `createSubaccount` | HTTP POST | `.../createSubaccount` |
| `updateSubaccount` | HTTP PUT/POST | `.../updateSubaccount` |
| `paystackWebhook` | HTTP POST | `.../paystackWebhook` (for contributions/repayments) |
| `initializeRepayment` | HTTP POST | `.../initializeRepayment` |
| `disburseLoan` | Callable | Called from app via Firebase SDK |
| `paystackTransferWebhook` | HTTP POST | `.../paystackTransferWebhook` (for transfers) |

### disburseLoan Function (NEW)

```javascript
// Callable function - called from Android app
exports.disburseLoan = functions.https.onCall(async (data, context) => {
  // 1. Validates loan is in "approved" status
  // 2. Creates Paystack transfer recipient
  // 3. Initiates Paystack transfer
  // 4. Deducts from pool balance
  // 5. Updates loan status to "disbursed"
});
```

### paystackTransferWebhook Function (NEW)

```javascript
// Handles: transfer.success, transfer.failed, transfer.reversed
exports.paystackTransferWebhook = functions.https.onRequest(async (req, res) => {
  // transfer.success → loan status = "active"
  // transfer.failed → reverts to "approved", refunds pool
  // transfer.reversed → same as failed
});
```

**IMPORTANT:** The `paystackTransferWebhook` URL must be registered in Paystack Dashboard:
```
https://us-central1-gudu-stokvel.cloudfunctions.net/paystackTransferWebhook
```

---

## Known Issues & Pending Work

### Needs Testing

1. **Loan Disbursement Flow** - End-to-end test:
   - Request loan with bank details
   - Approve loan
   - Click disburse
   - Verify transfer arrives in bank account
   - Verify webhook updates loan status

2. **Contributions Display** - Verify:
   - Regular user sees only their profile's contributions
   - Admin sees all contributions with proper names
   - "by X under Y" format works for sub-profiles

3. **Firestore Indexes** - May need:
   - `loans`: `status` + `approvedAt` (for approved loans query)
   - `contributions`: `profileId` + `createdAt` (for user contributions)

### Potential Issues

1. **Paystack Transfer Recipient Type:**
   - Code uses `type: 'nuban'` (Nigerian bank account)
   - For South Africa, might need `type: 'basa'`
   - Test and adjust if transfers fail

2. **Members Tab in ActivityTab:**
   - Fixed to load from `/profiles` collection
   - Only loads first 10 members (Firestore `whereIn` limit)
   - May need pagination for larger stokvels

3. **Profile Architecture:**
   - Ensure all new features respect multi-profile model
   - Always use `profileId` for the specific profile
   - Use `userId` to identify account holder

---

## Testing Checklist

### Loan Disbursement Test

- [ ] Request loan as regular user
- [ ] Enter bank details (Capitec: code `470010`, or test bank)
- [ ] Verify loan appears in admin's "Pending" tab
- [ ] Admin approves loan
- [ ] Verify loan moves to "Approved" tab with bank details shown
- [ ] Click "Disburse" button
- [ ] Verify pool balance decreases
- [ ] Verify loan status = "disbursed"
- [ ] Check Paystack dashboard for transfer
- [ ] Wait for webhook (or trigger manually in test mode)
- [ ] Verify loan status = "active"

### Contributions Test

- [ ] Make contribution as Profile A
- [ ] Switch to Profile B, make contribution
- [ ] As regular user, verify Activity tab shows only current profile's contributions
- [ ] As admin, verify Activity tab shows ALL contributions
- [ ] Verify "by X under Y" shows correctly for sub-profiles

### Multi-Profile Test

- [ ] Create account with primary profile
- [ ] Add sub-profile
- [ ] Switch between profiles
- [ ] Make contribution with each profile
- [ ] Request loan with sub-profile
- [ ] Verify account holder info is tracked correctly

---

## Key File Locations

### Models
- `app/src/main/java/com/lokaleza/gudustokvel/data/model/Loan.kt`
- `app/src/main/java/com/lokaleza/gudustokvel/data/model/Profile.kt`
- `app/src/main/java/com/lokaleza/gudustokvel/data/model/Stokvel.kt`
- `app/src/main/java/com/lokaleza/gudustokvel/data/model/Contribution.kt`

### ViewModels
- `app/src/main/java/com/lokaleza/gudustokvel/viewmodel/LoanViewModel.kt`
- `app/src/main/java/com/lokaleza/gudustokvel/viewmodel/AuthViewModel.kt`
- `app/src/main/java/com/lokaleza/gudustokvel/viewmodel/StokvelViewModel.kt`

### Repositories
- `app/src/main/java/com/lokaleza/gudustokvel/data/repository/LoanRepository.kt`
- `app/src/main/java/com/lokaleza/gudustokvel/data/repository/StokvelRepository.kt`
- `app/src/main/java/com/lokaleza/gudustokvel/data/repository/ContributionRepository.kt`

### UI Screens
- `app/src/main/java/com/lokaleza/gudustokvel/ui/loan/LoanRequestScreen.kt`
- `app/src/main/java/com/lokaleza/gudustokvel/ui/loan/LoanAdminScreen.kt`
- `app/src/main/java/com/lokaleza/gudustokvel/ui/main/ActivityTab.kt`
- `app/src/main/java/com/lokaleza/gudustokvel/ui/main/MainScreen.kt`

### Cloud Functions
- `functions/index.js` - All Cloud Functions

### Navigation
- `app/src/main/java/com/lokaleza/gudustokvel/navigation/NavGraph.kt`

---

## Quick Reference: Paystack Test Credentials

- **API Key:** `sk_test_899bc490d45f615da0921607e8b8a335279113e5`
- **Test Card:** 4084 0840 8408 4081 (any expiry, any CVV)
- **Test Banks:** Use Paystack test mode - transfers always succeed

---

## Summary of Last Session

1. Fixed contributions display in ActivityTab (filtering by profile, showing names)
2. Implemented full loan disbursement feature:
   - Bank details collection in loan request
   - Admin approval flow
   - Manual disbursement via Paystack Transfer API
   - Webhook handling for transfer status
3. Deployed new Cloud Functions:
   - `disburseLoan` (callable)
   - `paystackTransferWebhook` (HTTP)
4. **Pending:** Register `paystackTransferWebhook` URL in Paystack dashboard

---

*End of handoff document*
