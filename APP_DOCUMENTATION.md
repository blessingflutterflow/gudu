# Gudu Stokvel App - Complete Feature & Flow Documentation

## Table of Contents
1. [App Overview](#app-overview)
2. [Core Concepts](#core-concepts)
3. [User Roles & Permissions](#user-roles--permissions)
4. [Complete Financial Flow](#complete-financial-flow)
5. [Features Breakdown](#features-breakdown)
6. [Navigation Structure](#navigation-structure)
7. [Data Models](#data-models)
8. [Technical Stack](#technical-stack)
9. [Recent Updates](#recent-updates)

---

## App Overview

**Gudu Stokvel** is a South African mobile savings and lending group app built for Android using Kotlin/Jetpack Compose and Firebase. A stokvel is a community-based savings group where members contribute regularly and can take loans against the pool.

**Key Value Proposition:**
- Members pool funds together (Contributions Pool)
- Members can borrow from the pool at fixed interest rates
- Interest earnings are distributed to all members
- Admin controls member approvals, loan approvals, and member management
- Real-time transaction tracking and earnings visibility

---

## Core Concepts

### 1. Account Structure
- **One Google/Phone Account** = One User
- **Multiple Profiles** = User can have multiple profiles under one account (e.g., John can have "John Smith" and "John Doe" profiles)
- Each profile operates independently within the same stokvel
- Each profile has its own contribution history, loan history, and interest earnings

### 2. The Stokvel (Savings Group)
- A stokvel has a **Contributions Pool** (shared money for loans)
- Has an **Invite Code** to join new members
- Tracks **Member Count** and member statuses
- Each stokvel has a **Creator** (owner) and can have **Admins** (appointed by creator)
- Members can be **PENDING** (awaiting approval), **ACTIVE** (full access), or **REMOVED** (revoked access)

### 3. Financial Pools
- **Contributions Pool**: Money members contribute - used to fund loans. Receives ONLY the principal portion of loan repayments (not interest).
- **Interest Pool**: Virtual - tracks earnings distributed to members from loan interest. Distributed directly to member accounts, never held in a central pool.

### 4. Interest Distribution Model (50/50 Split)
When a member repays a loan:

```
Loan Principal (e.g., R10,000) → Contributions Pool
Loan Interest (e.g., R3,000 @ 30%) → Split 50/50:
  ├─ 50% (R1,500) → Borrower's "Interest Earned" (reward for repaying)
  └─ 50% (R1,500) → Divided equally among ALL active members
```

**Example with 10 active members:**
- Borrower receives: R1,500 (50% credit) + R150 (equal share) = **R1,650 total**
- Each other member receives: **R150**
- Pool receives: **R10,000**

**Key Points:**
- Pool NEVER receives interest - only principal
- Every member earns when ANY member repays
- More loan activity = more member earnings
- Borrower benefits twice (bonus + equal share)

---

## User Roles & Permissions

### Role Hierarchy: CREATOR > ADMIN > MEMBER

| Permission | Creator | Admin | Member |
|-----------|---------|-------|--------|
| Create Stokvel | ✓ | - | - |
| Manage Members (approve/remove) | ✓ | ✓ | - |
| Approve Loans | ✓ | ✓ | - |
| Disburse Loans | ✓ | ✓ | - |
| Request Loans | ✓ | ✓ | ✓ |
| Contribute | ✓ | ✓ | ✓ |
| View All Member Earnings | ✓ | ✓ | - |
| Manage Admins (promote/demote) | ✓ | - | - |
| View Own Earnings | ✓ | ✓ | ✓ |
| View Activity Feed | ✓ | ✓ | ✓ |
| Set Bank Details (for disbursement) | ✓ | ✓ | - |

---

## Complete Financial Flow

### A. Contribution Flow

```
Member → Contribution Screen → Enter Amount (any amount)
         → Payment via Paystack
         → Funds to Pool
         → Profile updated (totalContributed, stats)
         → Real-time balance update
```

**Key Points:**
- Contributions are voluntary and any amount
- Goes to the Contributions Pool
- Tracked per profile for eligibility checking
- Updates in real-time across all screens

---

### B. Loan Request → Approval → Disbursement → Repayment Flow

#### Step 1: Loan Request
```
Member → Loan Request Screen
  ├─ Enter Principal Amount (Min R1,000, No Max - limited by pool)
  ├─ System calculates:
  │  ├─ Interest Rate: 30% fixed
  │  ├─ Total Interest: Principal × 30%
  │  ├─ Total Amount Due: Principal + Interest
  │  └─ Due Date: 30 days from approval
  ├─ Eligibility Checks:
  │  ├─ Must be ACTIVE member
  │  ├─ Must have contributed (totalContributed > 0)
  │  ├─ NO outstanding loans (cannot borrow while owing)
  │  ├─ Pool must have funds
  │  └─ Amount ≥ R1,000
  └─ Submit Request
      → Loan created with status "pending"
      → Admin sees notification & loan in "Pending Requests"
```

**File Location:** `LoanRequestScreen.kt`

#### Step 2: Admin Approval
```
Admin → Loans Tab (Admin View) → Pending Requests
        → Reviews loan details
        → Sets disbursement date (optional)
        → Clicks "Approve"
            → Loan status: "pending" → "approved"
            → Due date set: now + 30 days
            → Admin sees it in "Approved Loans"
```

**File Location:** `LoanAdminScreen.kt`

#### Step 3: Loan Disbursement
```
Admin → Approved Loans
        → Clicks "Disburse"
            → Initiates Paystack transfer to member's account
            → Uses Admin Subaccount (for bank details)
            → Cloud Function processes:
                ├─ Creates "disbursement" record
                ├─ Sets loan status: "approved" → "disbursed"
                ├─ Loan becomes ACTIVE (member owes money)
                └─ Sends notification to member
```

**File Location:** `LoanAdminScreen.kt`, `functions/index.js` (disburseLoan function)

#### Step 4: Loan Repayment Options
```
Member → Loans Tab → Active Loans
         → Sees exact due date (e.g., "Due 15 Mar 2026")
         → Can make PARTIAL payments:
            ├─ 25% of remaining balance
            ├─ 50% of remaining balance
            ├─ 75% of remaining balance
            └─ 100% (Full Repayment)
         → Clicks Amount → Payment Screen
         → Paystack payment
         → Cloud Function (handleChargeSuccess):
            ├─ Validates payment
            ├─ Splits amount into principal & interest
            ├─ Updates remainingBalance
            ├─ Creates InterestEarning records (if full/partial)
            └─ Distributes interest to all members
```

**Payment Split Logic:**
```
If Payment = R5,000 on R13,000 loan (R10,000 principal + R3,000 interest):
  Interest Ratio = R3,000 / R13,000 = 23.08%

  Principal Portion = R5,000 × (100% - 23.08%) = R3,846 → Pool
  Interest Portion = R5,000 × 23.08% = R1,154
    ├─ R577 (50%) → Borrower Credit
    └─ R577 (50%) → Divided among all active members
```

**File Location:** `LoansTab.kt`, `functions/index.js` (handleChargeSuccess)

#### Step 5: Multiple Loans Block
```
If Member Still Owes on Existing Loan:
  → Cannot request new loan
  → Gets error: "You have outstanding loans"
  → Must finish current loan first
```

**File Location:** `LoanRepository.kt` (eligibility check, lines 82-95)

---

### C. Interest Earning Flow

#### Interest Earned Record Creation
```
When Member A Repays Loan:

For Borrower (Member A):
  Bank: profiles/{memberId}/interestEarnings/{docId}
  Type: "borrower_credit"
  Amount: 50% of interest portion
  Example: "You earned R1,500 from your loan repayment"

For All Other Members (e.g., Members B, C, D...):
  Bank: profiles/{eachMemberId}/interestEarnings/{docId}
  Type: "member_distribution"
  Amount: (50% of interest) / (total active members)
  Example: "You earned R150 from John's loan repayment"
```

#### Interest Earning Display
```
Member → Profile Tab → Interest Earned (clickable)
         OR
         → Earnings Screen
            Shows:
            ├─ Total Interest Earned (e.g., R2,450.50)
            ├─ List of all earnings with:
            │  ├─ Icon: ★ (borrower credit) or ↓ (member distribution)
            │  ├─ Amount
            │  ├─ Source (member name who repaid)
            │  ├─ Date earned
            │  └─ Type explanation
            └─ Filter by earnings type
```

**File Location:** `EarningsScreen.kt`, Cloud Function (functions/index.js, lines 944-1010)

---

## Features Breakdown

### 1. Authentication & Profile Management

#### Phone Authentication
```
Onboarding → Phone Number → OTP Verification → Profile Creation
  ├─ User enters phone number
  ├─ Firebase sends OTP
  ├─ User verifies OTP
  ├─ Creates profile (Display Name, Surname)
  ├─ Profile created in Firestore
  └─ User logged in
```

**File Location:** `AuthScreen.kt`, `OtpVerificationScreen.kt`, `ProfileSetupScreen.kt`

#### Multiple Profiles
```
User → Profile Tab → "Add Profile"
       → Enters new profile name
       → New profile created under same user account
       → Profile inherits stokvelId if user already in stokvel
       → Profile automatically added as ACTIVE member
```

**File Location:** `AddProfileScreen.kt`, `AuthRepository.kt`

#### Profile Switching
```
User → Main Screen (any tab) → Profile Switcher
       → Select different profile
       → UI updates to show selected profile's data
       → Can switch between multiple profiles
```

**File Location:** `MainScreen.kt`, `ProfileSwitcherDialog` in `ProfileTab.kt`

### 2. Stokvel Management

#### Create Stokvel
```
User → Empty State Screen → "Create Stokvel"
       → Enter Stokvel Name
       → Stokvel created with:
          ├─ Status: ACTIVE
          ├─ Creator: current user
          ├─ Invite Code: auto-generated (6 digits)
          ├─ Member Count: 1 (creator only)
          ├─ Pool Balance: R0
          ├─ Creator added as ACTIVE member
          └─ Requires Approval toggle: true (default)
```

**File Location:** `CreateStokvelScreen.kt`, `StokvelRepository.kt`

#### Join Stokvel
```
User → Join Stokvel Screen
       → Enter Invite Code
       → System finds stokvel
       → Creates membership request
       → Status: PENDING (if stokvel requires approval)
       → Admin sees in "Pending Approvals"
```

**File Location:** `JoinStokvelScreen.kt`, `StokvelRepository.kt`

#### Member Approval Flow
```
Admin → Profile Tab → "Pending Approvals"
        → List of pending members
        → For each member:
            ├─ Shows name, photo, join date
            ├─ "Approve" button →
            │   ├─ Sets member.status = ACTIVE
            │   ├─ Sets profile.stokvelId = stokvelId
            │   ├─ Sets profile.role = MEMBER
            │   ├─ Increments memberCount
            │   └─ Member now has full access
            └─ "Reject" button →
                ├─ Deletes membership request
                └─ Member cannot access stokvel
```

**File Location:** `MemberApprovalScreen.kt`, `AuthRepository.kt` (addAdditionalProfile)

#### Invite Code & Sharing
```
Member → Profile Tab → Stokvel Card
         → "Copy" button: copies invite code to clipboard
         → "Share" button: opens Android share sheet
                ├─ Email
                ├─ WhatsApp
                ├─ SMS
                └─ etc.
         → Invite message: "Join my stokvel on Gudu Stokvel! Use code: XXXXX"
```

**File Location:** `ProfileTab.kt`, `NavGraph.kt`

### 3. Admin Member Management

#### Manage Members Screen (NEW)
```
Admin → Profile Tab → "Manage Members"
        Shows:
        ├─ List of all ACTIVE members
        ├─ Sorted by role: Creator → Admin → Member
        ├─ For each member:
        │  ├─ Avatar & Name
        │  ├─ Role (color-coded)
        │  ├─ Stats: Contributed, Debt, Earnings
        │  ├─ "View Earnings" (clickable row)
        │  └─ "Remove" button (except Creator)
        └─ Success/Error messages
```

**File Location:** `ManageMembersScreen.kt`

#### View Member Earnings
```
Admin → Manage Members → Click on Member
        → Member Earnings Screen
           Shows:
           ├─ Total interest earned by member
           ├─ Full earnings history:
           │  ├─ Borrower credits (★ icon)
           │  ├─ Member distributions (↓ icon)
           │  ├─ Amount per transaction
           │  ├─ Date
           │  └─ Which member's loan created it
           └─ Real-time updates
```

**File Location:** `EarningsScreen.kt` (reused, navigated with params)

#### Remove Member from Stokvel
```
Admin → Manage Members → Click "Remove" on member
        → Confirmation dialog shown
        → On confirmation:
           ├─ Sets member.status = REMOVED
           ├─ Sets member.removedAt = timestamp
           ├─ Decrements stokvel.memberCount
           ├─ Clears profile.stokvelId (= null)
           ├─ Resets profile.role = MEMBER
           ├─ Member loses access to stokvel
           └─ Historical records preserved
        → Success message shown
```

**File Location:** `ManageMembersScreen.kt`, `MemberCard` composable

#### Manage Admins (Creator Only)
```
Creator → Profile Tab → "Manage Admins"
          Shows:
          ├─ List of all members
          ├─ For MEMBER: "Make Admin" button
          │   ├─ Promotes to ADMIN role
          │   ├─ Gets admin screens & permissions
          │   └─ Can approve loans, members, etc.
          ├─ For ADMIN: "Remove" button
          │   ├─ Demotes to MEMBER role
          │   └─ Loses admin permissions
          └─ Updates in real-time (role listener)
```

**File Location:** `ManageAdminsDialog` in `ProfileTab.kt`

### 4. Activity Tracking

#### Activity Tab (Member View)
```
Member → Main Screen → Activity Tab
         Shows:
         ├─ Transactions for THIS profile:
         │  ├─ Contributions (deposits to pool)
         │  ├─ Loan requests & approvals
         │  ├─ Repayments (outgoing payments)
         │  ├─ Interest earned (incoming credits)
         │  └─ Sorted by date (newest first)
         ├─ Amount, member name, status, date
         └─ Real-time updates (snapshot listener)
```

**File Location:** `ActivityTab.kt`

#### Activity Tab (Admin View)
```
Admin → Main Screen → Activity Tab
        Shows:
        ├─ ALL transactions for the stokvel:
        │  ├─ All member contributions
        │  ├─ All loan requests/approvals
        │  ├─ All repayments
        │  └─ All earned interest
        ├─ For admin-only actions:
        │  ├─ Shows account holder name (primary profile)
        │  ├─ Shows secondary profile name if different
        │  └─ Example: "Payment by John Doe under Jane Doe"
        └─ Can filter by transaction type
```

**File Location:** `ActivityTab.kt` (with isAdmin checks)

#### Member Name Resolution
```
Activity shows: "by John Doe"

Behind the scenes:
  1. Look up profileId in stokvel.members[] array
  2. Get userId from member record
  3. Match userId to profile document
  4. Display profile.displayName + profile.surname

If match fails: Shows "Unknown"
(Bug fix needed: currently shows Unknown on some transactions)
```

**File Location:** `ActivityTab.kt` (lines 225-480)

### 5. Contribution Management

#### Make Contribution
```
Member → Main Screen → Home Tab → "Contribute"
         → Contribution Screen
            ├─ Shows pool balance
            ├─ Enter amount
            ├─ Choose payment method (Paystack)
            ├─ Process payment
            ├─ Cloud Function:
            │   ├─ Creates contribution record
            │   ├─ Updates profile.stats.totalContributed
            │   └─ Updates stokvel.poolBalance
            └─ Back to main screen (auto-refresh)
```

**File Location:** `ContributionScreen.kt`, `ContributionViewModel.kt`

#### Contribution Records
```
Bank: stokvels/{stokvelId}/contributions/{docId}
Fields:
  ├─ profileId (who contributed)
  ├─ amount
  ├─ paymentMethod
  ├─ status (completed, failed, pending)
  ├─ createdAt
  └─ reference (Paystack ref)

Visible in Activity Tab for all members & admin
```

### 6. Earnings Management

#### Interest Earned Types
```
1. Borrower Credit ("borrower_credit")
   ├─ Icon: ★ (star, primary color)
   ├─ Source: Own loan repayment reward
   ├─ Amount: 50% of interest from own loan
   └─ Example: "You earned R1,500 from your R10k loan repayment"

2. Member Distribution ("member_distribution")
   ├─ Icon: ↓ (arrow down, success green)
   ├─ Source: Another member's loan repayment
   ├─ Amount: (50% of their interest) / (total active members)
   └─ Example: "You earned R150 from John's loan repayment"
```

**File Location:** `InterestEarning.kt` (data model), `EarningsScreen.kt` (display)

#### View Earnings History
```
Member → Profile Tab → Interest Earned Card (clickable)
         → Earnings Screen
            Shows:
            ├─ Total earned: R2,450.50
            ├─ Breakdown by type (toggleable filter)
            ├─ List of all earnings:
            │  ├─ Amount
            │  ├─ Type (icon + label)
            │  ├─ Source member's name
            │  ├─ Exact date earned
            │  └─ Related loan details
            └─ Real-time refresh (snapshot listener)
```

**File Location:** `EarningsScreen.kt`, `InterestRepository.kt`

---

## Navigation Structure

### Screen Hierarchy

```
App Start
├─ NO AUTH → Onboarding Flow
│  ├─ Onboarding (welcome screen)
│  ├─ Phone Auth (enter phone)
│  ├─ OTP Verification (enter OTP)
│  ├─ Profile Setup (name, surname)
│  └─ Empty State (no stokvel)
│     ├─ Create Stokvel
│     └─ Join Stokvel
│
└─ AUTHENTICATED
   ├─ No Stokvel → Empty State
   │  ├─ Create Stokvel
   │  └─ Join Stokvel
   │
   └─ Has Stokvel → Main Screen (Bottom Nav)
      ├─ Tab 0: Home Tab
      │  ├─ Dashboard with stokvel info
      │  ├─ Balance, member count
      │  ├─ Quick actions: Contribute, Get Loan, Notifications
      │  └─ Notifications Screen (overlay)
      │
      ├─ Tab 1: Activity Tab
      │  ├─ Transaction list (member or admin view)
      │  ├─ Filter options
      │  └─ Real-time updates
      │
      ├─ Tab 2: Loans Tab
      │  ├─ Member View: Active loans, repayment options
      │  ├─ Admin View: Pending requests, approved loans, disbursement
      │  └─ Forms: Loan Request, Repayment
      │
      └─ Tab 3: Profile Tab
         ├─ Current profile card
         ├─ Stokvel info (name, code, member count)
         ├─ Switch Profile (if multiple)
         ├─ Add Profile
         ├─ Interest Earned (clickable)
         ├─ Bank Details (admin only)
         ├─ Pending Approvals (admin only)
         ├─ Manage Admins (creator only)
         ├─ Manage Members (admin) [NEW]
         ├─ Logout
         └─ Navigates to:
            ├─ Contribution Screen
            ├─ Loan Request Screen
            ├─ Earnings Screen
            ├─ Bank Details Screen
            ├─ Member Approval Screen
            └─ Manage Members Screen [NEW]

Side Screens (Navigated from Main):
├─ Contribution (pay to pool)
├─ Loan Request (request loan)
├─ Loan Admin (approve/disburse)
├─ Bank Details (admin setup)
├─ Member Approval (admin approve joins)
├─ Manage Members (admin view earnings/remove) [NEW]
├─ Member Earnings (admin view specific member) [NEW]
├─ Earnings (view own earnings)
└─ Notifications (view all notifications)
```

**File Location:** `Screen.kt`, `NavGraph.kt`

---

## Data Models

### Core Entities

#### Profile
```kotlin
data class Profile(
    val id: String,                              // Document ID
    val userId: String,                          // Firebase Auth UID
    val displayName: String,
    val surname: String,
    val stokvelId: String? = null,              // Current stokvel (null if not in one)
    val role: ProfileRole = MEMBER,             // CREATOR, ADMIN, or MEMBER
    val interestEarned: Double = 0.0,           // Total accumulated interest
    val fcmToken: String = "",                  // For push notifications
    val stats: ProfileStats = ProfileStats(),
    val createdAt: Long = 0,
    val updatedAt: Long = 0
)

data class ProfileStats(
    val totalContributed: Double = 0.0,         // Total pooled
    val outstandingDebt: Double = 0.0,          // Active loan balance
    val loanCount: Int = 0,
    val contributionCount: Int = 0
)

enum class ProfileRole { CREATOR, ADMIN, MEMBER }
```

**File Location:** `Profile.kt`

#### Stokvel
```kotlin
data class Stokvel(
    val id: String,                             // Document ID
    val name: String,
    val creatorUserId: String,                  // User ID of creator
    val inviteCode: String,                     // 6-digit invite code
    val poolBalance: Double = 0.0,              // Current contributions pool
    val totalContributions: Double = 0.0,       // All-time contributions
    val memberCount: Int = 0,                   // Active member count
    val requiresApproval: Boolean = true,       // New members need approval?
    val members: List<StokvelMember> = emptyList(),  // Array of all members
    val adminBankDetails: AdminBankDetails? = null,
    val status: String = "ACTIVE",
    val createdAt: Long = 0,
    val updatedAt: Long = 0
)

data class StokvelMember(
    val profileId: String,
    val userId: String,
    val displayName: String,
    val surname: String,
    val role: String,                           // CREATOR, ADMIN, MEMBER
    val status: String,                         // PENDING, ACTIVE, REMOVED
    val joinedAt: Long = 0,
    val removedAt: Long? = null
)

data class AdminBankDetails(
    val bankCode: String,
    val bankName: String,
    val accountNumber: String,
    val accountName: String,
    val subaccountCode: String = ""             // Paystack subaccount ID
)
```

**File Location:** `Stokvel.kt`

#### Loan
```kotlin
data class Loan(
    val id: String,                             // Document ID
    val stokvelId: String,
    val profileId: String,                      // Who borrowed
    val status: String,                         // pending, approved, disbursed, active, completed, defaulted
    val principal: Double,                      // Amount borrowed
    val interestRate: Double = 0.30,            // Always 30%
    val totalInterest: Double,                  // Principal × 30%
    val totalAmount: Double,                    // Principal + Interest
    val remainingBalance: Double,
    val termMonths: Int = 1,                    // Always 1 month (30 days)
    val repaymentType: String = "LUMP_SUM",    // LUMP_SUM or INSTALLMENTS
    val dueDate: Long? = null,                  // Exact due date (30 days from approval)
    val createdAt: Long = 0,
    val approvedAt: Long? = null,
    val disbursedAt: Long? = null,
    val completedAt: Long? = null
)

enum class LoanStatus {
    PENDING,        // Awaiting admin approval
    APPROVED,       // Approved, awaiting disbursement
    DISBURSED,      // Money sent to member
    ACTIVE,         // Member owes money
    COMPLETED,      // Fully repaid
    DEFAULTED       // Overdue and unpaid
}
```

**File Location:** `Loan.kt`

#### LoanRepayment
```kotlin
data class LoanRepayment(
    val id: String,                             // Document ID
    val loanId: String,
    val profileId: String,                      // Who repaid
    val amount: Double,                         // Payment amount
    val principalPortion: Double,               // Goes to pool
    val interestPortion: Double,                // Split 50/50 to members
    val status: String = "completed",           // completed, failed, pending
    val paymentMethod: String = "paystack",
    val transactionRef: String = "",            // Paystack reference
    val createdAt: Long = 0
)
```

**File Location:** `LoanRepayment.kt`

#### InterestEarning
```kotlin
data class InterestEarning(
    val id: String,
    val profileId: String,                      // Profile that received earnings
    val stokvelId: String,
    val loanId: String,                         // Which loan generated this
    val repaymentId: String,
    val amount: Double,                         // Amount earned
    val type: String,                           // "borrower_credit" or "member_distribution"
    val totalDistributed: Double,               // Total interest split (for context)
    val totalActiveProfiles: Int,               // How many profiles shared the 50%
    val borrowerName: String,                   // Who repaid / are we earning from
    val createdAt: Long = 0
)
```

**File Location:** `InterestEarning.kt`

#### Notification
```kotlin
data class Notification(
    val id: String,
    val stokvelId: String,
    val type: String,                           // interest_earned, loan_approved, member_joined, etc.
    val title: String,
    val message: String,
    val data: Map<String, Any> = emptyMap(),   // navigateTo, amount, etc.
    val targetProfileId: String,                // Who should see this
    val read: Boolean = false,
    val createdAt: Long = 0
)
```

**File Location:** `Notification.kt`

---

## Technical Stack

### Frontend
- **Language:** Kotlin
- **UI Framework:** Jetpack Compose (declarative)
- **Architecture:** MVVM (ViewModel + LiveData/StateFlow)
- **State Management:** ViewModel + Firestore real-time listeners
- **Navigation:** Jetpack Navigation
- **HTTP Client:** Retrofit (for API calls)
- **Database:** SQLite (local caching, minimal use)
- **Authentication:** Firebase Auth

### Backend
- **Database:** Google Cloud Firestore (NoSQL)
- **Authentication:** Firebase Auth (phone)
- **Functions:** Google Cloud Functions (Node.js)
- **Storage:** Google Cloud Storage (for documents)
- **Payments:** Paystack API (for loan disbursement & repayments)
- **Notifications:** Firebase Cloud Messaging (FCM)
- **Rules:** Firestore Security Rules (row-level access control)

### Key Libraries
- `com.google.firebase:firebase-firestore`
- `com.google.firebase:firebase-auth`
- `com.google.firebase:firebase-messaging`
- `com.google.firebase:firebase-functions`
- `androidx.compose.ui:*`
- `androidx.lifecycle:lifecycle-viewmodel-compose`
- `androidx.navigation:navigation-compose`
- `com.squareup.retrofit2:retrofit`
- `org.jetbrains.kotlinx:kotlinx-coroutines-*`

---

## Recent Updates

### Session 1-8: Foundation & Fixes
- Created full loan system with 30% fixed interest
- Implemented two-pool model (contributions + interest distribution)
- Fixed stokvelId not being set on profile approval
- Fixed creator being excluded from interest distribution
- Fixed earnings history showing "permission_denied"
- Added interest earning notifications
- Fixed admin promotion not reflecting in UI (role listener)

### Session 9 (Latest): Member Management Features
- **Added Manage Members Screen**
  - Shows all active members with roles, stats
  - Admin can click member to view their earnings history
  - Admin can remove members (status → REMOVED, stokvelId → null)
  - Confirmation dialog before removal
  - Real-time member list updates

- **Navigation Updates**
  - Added Screen.ManageMembers route
  - Added Screen.MemberEarnings route with parameters
  - Updated NavGraph with new composables
  - Updated MainScreen & ProfileTab with new callback

- **UI Additions**
  - "Manage Members" button on Profile Tab (visible to admins)
  - MemberCard with earnings display
  - Member stat chips (Contributed, Debt, Earned)
  - Remove member confirmation dialog

---

## File Structure

```
app/src/main/java/com/lokaleza/gudustokvel/
├─ MainActivity.kt                    # App entry point
├─ data/
│  ├─ model/                         # Data classes
│  │  ├─ Profile.kt
│  │  ├─ Stokvel.kt
│  │  ├─ Loan.kt
│  │  ├─ LoanRepayment.kt
│  │  ├─ InterestEarning.kt
│  │  ├─ Notification.kt
│  │  ├─ Contribution.kt
│  │  └─ ...
│  └─ repository/                    # Data access layer
│     ├─ AuthRepository.kt           # Auth & profiles
│     ├─ StokvelRepository.kt        # Stokvel operations
│     ├─ LoanRepository.kt           # Loan operations
│     ├─ InterestRepository.kt       # Interest distribution
│     ├─ ContributionRepository.kt   # Contributions
│     └─ NotificationRepository.kt
├─ viewmodel/                         # ViewModels
│  ├─ AuthViewModel.kt
│  ├─ StokvelViewModel.kt
│  ├─ LoanViewModel.kt
│  ├─ InterestViewModel.kt
│  └─ ContributionViewModel.kt
├─ ui/
│  ├─ auth/                          # Authentication screens
│  │  ├─ AuthScreen.kt              # Phone entry
│  │  ├─ OtpVerificationScreen.kt
│  │  └─ ProfileSetupScreen.kt
│  ├─ stokvel/                       # Stokvel creation/joining
│  │  ├─ CreateStokvelScreen.kt
│  │  ├─ JoinStokvelScreen.kt
│  │  └─ EmptyStateScreen.kt
│  ├─ main/                          # Main dashboard
│  │  ├─ MainScreen.kt              # Bottom nav container
│  │  ├─ HomeTab.kt
│  │  ├─ ActivityTab.kt
│  │  ├─ LoansTab.kt
│  │  └─ ProfileTab.kt
│  ├─ loan/                          # Loan screens
│  │  ├─ LoanRequestScreen.kt
│  │  └─ LoanAdminScreen.kt
│  ├─ contribution/
│  │  └─ ContributionScreen.kt
│  ├─ profile/                       # Profile management
│  │  ├─ AddProfileScreen.kt
│  │  ├─ ProfileTab.kt
│  │  └─ BankDetailsScreen.kt
│  ├─ members/                       # Member management
│  │  ├─ MemberApprovalScreen.kt
│  │  └─ ManageMembersScreen.kt      # [NEW]
│  ├─ earnings/
│  │  └─ EarningsScreen.kt
│  ├─ notifications/
│  │  └─ NotificationsScreen.kt
│  ├─ components/                    # Reusable UI components
│  │  ├─ Buttons.kt
│  │  ├─ Cards.kt
│  │  └─ ...
│  └─ theme/
│     └─ Theme.kt                    # Colors, fonts, styles
├─ navigation/
│  ├─ Screen.kt                      # Navigation routes
│  └─ NavGraph.kt                    # Navigation setup
└─ utils/
   └─ ...                             # Utilities

functions/
├─ index.js                           # Cloud Functions
│  ├─ authenticate.js                # Auth functions
│  ├─ createLoan.js                  # Loan creation
│  ├─ approveLoan.js
│  ├─ disburseLoan.js                # Paystack transfer
│  ├─ handleChargeSuccess.js         # Repayment + interest distribution
│  ├─ sendNotification.js            # FCM notifications
│  └─ ...
└─ package.json

firestore.rules                       # Security rules
```

---

## How Interest Distribution Works (Complete Flow)

### Scenario
- Stokvel: "Community Fund"
- 5 active members: A (borrower), B, C, D, E
- Member A borrows: R10,000
- 30% interest: R3,000
- Total repayment due: R13,000

### When A Makes Full Repayment

**Step 1: Payment Processing**
```
Member A pays R13,000 via Paystack
→ Cloud Function handleChargeSuccess triggers
```

**Step 2: Money Split**
```
Principal Portion: R10,000
Interest Portion: R3,000

Interest Split:
├─ 50% (R1,500) → Borrower (A's credit)
└─ 50% (R1,500) → Member distribution
   ├─ Divided by 5 members
   ├─ Each member gets: R1,500 / 5 = R300
   └─ (Includes member A)
```

**Step 3: Account Updates**
```
Pool Balance: +R10,000 (principal only)

Member A (Borrower):
├─ interestEarned: +R1,500 (50% credit)
├─ InterestEarning record created: type=borrower_credit, amount=R1,500
├─ Remaining Loan Balance: -R13,000 (fully paid)
├─ Loan Status: COMPLETED
└─ Also gets: +R300 (equal share)

Member B (Other):
├─ interestEarned: +R300 (equal share)
└─ InterestEarning record created: type=member_distribution, amount=R300

Member C:
├─ interestEarned: +R300
└─ InterestEarning record created: type=member_distribution, amount=R300

Member D:
├─ interestEarned: +R300
└─ InterestEarning record created: type=member_distribution, amount=R300

Member E:
├─ interestEarned: +R300
└─ InterestEarning record created: type=member_distribution, amount=R300
```

**Step 4: Notifications Sent**
```
To Member A: "You repaid R13,000! R1,500 interest credited."
To Member B: "You earned R300! From A's loan repayment."
To Member C: "You earned R300! From A's loan repayment."
To Member D: "You earned R300! From A's loan repayment."
To Member E: "You earned R300! From A's loan repayment."
```

**Step 5: Visibility**
```
Member A's Earnings Screen:
├─ ★ R1,500 - Your loan repayment bonus (borrower_credit) - 15 Mar 2026
├─ ↓ R300 - Interest from A's loan repayment (member_distribution) - 15 Mar 2026
└─ Total: R1,800 from this one transaction

Member B's Earnings Screen:
├─ ↓ R300 - Interest from A's loan repayment (member_distribution) - 15 Mar 2026
└─ Total: R300

Pool Balance: R10,000 (only principal, never interest)
```

---

## Key Design Principles

1. **Fairness**: Interest is split equally among all members, not concentrated with admins
2. **Transparency**: Every transaction is logged and visible to members
3. **Security**: Firestore rules prevent unauthorized access to other users' data
4. **Real-time**: Snapshot listeners ensure member see updates instantly
5. **Scalability**: Each member's earnings are stored in their own subcollection
6. **Accountability**: Loan status tracking prevents defaulting
7. **Simplicity**: Fixed 30% interest, 30-day terms, lump-sum repayments

---

## Common Issues & Solutions

| Issue | Cause | Solution |
|-------|-------|----------|
| Activity shows "Unknown" | profileId not in stokvel.members[] array | Verify member was added to both array and subcollection |
| Admin doesn't see loan | Loan status query filter | Check loan.status matches query condition |
| Interest not showing | Firestore rules denying read | Ensure rules allow read on interestEarnings subcollection |
| Member can't request loan | Outstanding balance check | Member must repay existing loan first |
| Notifications not arriving | FCM token not saved | Ensure fcmToken is set on profile and app has notifications permission |
| Can't approve member | Firestore rules block update | Verify rules allow updating stokvelId + role |

---

## Next Steps / Future Enhancements

- [ ] Installment payments (instead of lump sum)
- [ ] Reducing-balance interest calculation
- [ ] Late payment penalties
- [ ] Loan renewal options
- [ ] Savings goals / milestones
- [ ] Member tier system (bronze/silver/gold)
- [ ] Batch notifications
- [ ] Activity export (CSV)
- [ ] Multi-language support
- [ ] Offline mode

---

**Last Updated:** Session 9 (Member Management Features)
**Maintained By:** Development Team
**For Questions:** Refer to code comments and Firestore documentation
