Below is a **clean, structured Markdown (`.md`) project document** you can give directly to an AI builder or use as the **single source of truth** for development.

It is:

* Detailed but **not overly technical**
* Broken into **sessions (3 features per session)**
* Explicit about **rules, flows, and constraints**
* Clear on **multi-profile per account**
* Aligned with everything you’ve already decided

You can copy this into a file called something like
`STOCKVEL_PROJECT_SPEC.md`

---

```md
# Stockvel Project – Product & Feature Specification

## Project Overview
Stockvel Project is a digital platform that automates stokvel operations, replacing spreadsheets and manual tracking with a simple, transparent system.

The app allows members to:
- Contribute money into a shared pool
- Request withdrawals (loans)
- Have withdrawals approved by admins
- Receive payouts
- Repay borrowed money with 30% interest
- Track all activity clearly

The system prioritises:
- Simplicity
- Transparency
- Trust
- Ease of use for non-technical users

---

## Project Status

### ✅ Completed: SESSION 1
- Phone Authentication (Firebase)
- Profile Creation
- Multi-Profile Architecture
- Role System (CREATOR/ADMIN/MEMBER)

### 🔄 Current: SESSION 2 (Next)
- Join Stokvel via Invite Code
- Create Stokvel
- Profile & Stokvel Switching

### ⏳ Remaining: 5 Sessions
- SESSION 3: Contributions & Pool Tracking (Paystack)
- SESSION 4: Withdrawals & Admin Approval
- SESSION 5: Payouts & Loan Creation
- SESSION 6: Repayments & Interest Logic
- SESSION 7: Notifications & Admin Dashboard

---

## Core Principles
- One real user account per person
- One account can manage **up to 3 profiles**
- Multiple profiles can exist **in the same stokvel**
- All money movement is tracked and auditable
- No money moves without admin approval
- Interest calculations are automatic (30%)
- Design is strictly monochromatic (black & gold)

---

## User Account & Profile Model

### Account Rule
- Each person creates **one main account**
- Account is authenticated via:
  - Phone number (Firebase Phone Auth)
  - Email (collected during profile setup)
- This account is the identity used for payments and security

### Profiles (CRITICAL: Multi-Profile Per Stokvel)
- One account can have **up to 3 profiles**
- **IMPORTANT:** Multiple profiles can exist **in the same stokvel**
  - This allows one person to borrow under different identities
  - Example: Personal profile + Business profile in same stokvel
- Each profile has its own:
  - Name and surname
  - Role (CREATOR/ADMIN/MEMBER)
  - Borrowing record
  - Contribution history
- A user can also:
  - Belong to multiple stokvels (one profile per stokvel)
  - Be an admin in one stokvel and a member in another

Example:
- Account: John (Phone: +27821234567)
  - Profile 1: "John Personal" - Family Stokvel (Member)
  - Profile 2: "John Business" - Family Stokvel (Member) ← SAME STOKVEL
  - Profile 3: "John Mbeki" - Work Stokvel (Admin)

---

## Feature Sessions
Development is split into **sessions**.
Each session focuses on **3 core features**.

---

# SESSION 1: Authentication & Profile Setup ✅ COMPLETED

## Feature 1: Phone Authentication ✅
- Firebase Phone Auth integration
- Phone number input with auto-formatting (+27)
- OTP verification (6-digit code)
- Auto-verify on code entry
- Session persistence (returning users skip auth)

**Implementation:**
- Phone Auth Screen
- OTP Verification Screen
- Auth state management
- Firestore security rules

## Feature 2: Profile Creation ✅
- First profile setup after phone verification
- Required fields:
  - First Name
  - Surname
  - Email (shared across all profiles)
- Profile stored in Firestore with unique ID
- User-Profile relationship established

**Implementation:**
- Profile Setup Screen
- Profile data model (with role system)
- User data model
- Firestore integration

## Feature 3: Multi-Profile Architecture ✅
- Backend ready for multiple profiles (max 3)
- Each profile can have different role:
  - CREATOR (super admin, created stokvel)
  - ADMIN (can approve/manage)
  - MEMBER (regular member)
- Profiles can exist in same stokvel
- Profile switching UI (to be built in Session 2)

**Status:** Architecture complete, UI pending

---

# SESSION 2: Stokvel Management & Profiles (NEXT)

## Feature 4: Join Stokvel via Invite Code
- Member enters unique invite code
- System validates code
- Admin approval required (optional toggle per stokvel)
- Member profile added to stokvel

**To Build:**
- Invite code input screen
- Code validation logic
- Admin approval queue (if enabled)
- Success/error states

## Feature 5: Create Stokvel (Admin Only)
- User can create new stokvel
- Becomes CREATOR role automatically
- System generates unique invite code
- Stokvel settings:
  - Name
  - Description
  - Require approval toggle
- Share invite code (WhatsApp, SMS, Copy)

**To Build:**
- Create Stokvel screen
- Invite code generator
- Share functionality
- Stokvel data model

## Feature 6: Profile & Stokvel Switching
- Empty state screen (no stokvels yet)
- Dashboard shows current stokvel context
- Switch between stokvels
- Add additional profiles (up to 3 per stokvel)
- Profile management screen

**To Build:**
- Empty state UI
- Stokvel switcher dropdown
- Add profile UI
- Profile list/management

---

# SESSION 3: Contributions & Pool Tracking

## Feature 7: Member Contributions
- Members can contribute money
- Payments handled via u Paystack
- Supported actions:
  - Initiate payment
  - Confirm successful payment

Each contribution:
- Is linked to a profile
- Is recorded with date and amount

## Feature 8: Contribution Notifications
- Members receive notifications when:
  - Contribution is successful
- Admins see contribution activity

## Feature 9: Pool Balance Tracking
- System shows:
  - Total stokvel balance
- Balance updates automatically when:
  - Contributions are made
  - Withdrawals are paid
  - Repayments are received

---

# SESSION 4: Withdrawals & Admin Approval

## Feature 10: Withdrawal Requests
- Members can request money from the pool
- Request includes:
  - Amount
- No money moves at this stage

## Feature 11: Admin Approval System
- Admins can:
  - Approve withdrawal
  - Reject withdrawal
- Approval is required before payout

## Feature 12: Withdrawal Status Tracking
- Members can see status:
  - Pending
  - Approved
  - Rejected
- Status updates in real time

---

# SESSION 5: Payouts & Loan Creation

## Feature 13: Payout Processing
- Once approved, payout is triggered
- Money is transferred to member via Paystack
- Transfer status is tracked

## Feature 14: Loan Record Creation
- When payout is completed:
  - Loan is automatically created
- Loan includes:
  - Principal amount
  - Interest rate (30%)
  - Total repayment amount

## Feature 15: Admin Visibility
- Admins can see:
  - All active loans
  - All payouts
  - Member loan status

---

# SESSION 6: Repayments & Interest Logic

## Feature 16: Repayment Calculation
- System automatically calculates:
  - Total repayment (principal + 30%)
- Example:
  - Borrowed: R100
  - Repay: R130

## Feature 17: Repayment Collection
- Members repay through the app
- Payments handled via Paystack
- Repayment status updates automatically

## Feature 18: Interest Split
- Interest portion is split:
  - Part goes back to stokvel pool
  - Part goes to stokvel owner
- Split amounts are visible in admin view

---

# SESSION 7: Notifications & Admin Dashboard

## Feature 19: Notifications System
Notifications are sent for:
- Successful contributions
- Withdrawal approvals
- Withdrawal rejections
- Repayment confirmations

## Feature 20: Admin Dashboard
Admins can view:
- Total pool balance
- Member activity
- Pending approvals
- Active loans
- Repayments
- Interest earned

## Feature 21: Activity & Audit Trail
- Full transaction history
- Chronological log of:
  - Contributions
  - Withdrawals
  - Repayments

---

## Design Requirements
- Strict monochromatic theme
- Base color: black
- Accent color: gold
- Rounded shapes throughout
- Minimal, clean, and friendly UI
- Designed for non-technical users

---

## Completion Rules
- Project is considered complete when:
  - All specified features are functional
- App store publishing is NOT part of completion
- Bugs within agreed features must be fixed
- New features require new quotation

---

## Summary
Stockvel Project is a structured, transparent system that:
- Automates stokvel money flow
- Reduces disputes
- Improves trust
- Makes stokvel management simple and modern

---

## Development Progress

**Completed:** 3 features (SESSION 1)
**Remaining:** 18 features (6 sessions)

**Next Steps:**
1. Test complete auth flow (phone → OTP → profile → dashboard)
2. Begin SESSION 2: Stokvel Management
3. Build invite code system
4. Build create stokvel flow
5. Build profile switcher UI

**Key Architecture Notes:**
- Multi-profile per stokvel is core to borrowing logic
- Invite codes enable secure stokvel joining
- Admin approval ensures trust
- 30% interest is automatic across all loans
```
