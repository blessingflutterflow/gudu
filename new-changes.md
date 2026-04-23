# Gudu Stokvel App - Feature Changes (Layered Approach)

This document outlines all planned changes using a **feature-flow-driven approach**. Changes are organized by dependency layers - upstream features are updated first, then downstream features.

```
Layer 0 (Models) → Layer 1 (Members) → Layer 2 (Loans) → Layer 3 (Interest) → Layer 4 (Activity)
```

---

## Layer 0: Data Models (Foundation)

All features depend on these data structure updates. **Must be implemented FIRST.**

### 0.1 Profile Model Updates
**File:** `Profile.kt`

Add fields:
- `interestEarned: Double` — Cumulative interest earned by this profile
- `interestHistory: List<InterestEarning>` — History of each interest distribution received

### 0.2 Loan Model Updates
**File:** `Loan.kt`

Add fields:
- `partialPayments: List<PartialPayment>` — Track each partial repayment
- `dueDate: Timestamp` — Exact due date (not relative "30 days")
- `remainingBalance: Double` — Outstanding baokaylance after partial payments

Remove:
- Maximum loan limit validation

### 0.3 StokvelMember Model Updates
**File:** `StokvelMember.kt`

Add field:
- `status: MemberStatus` — Enum: `PENDING`, `ACTIVE`, `REMOVED`

### 0.4 New Model: InterestDistribution
**File:** `InterestDistribution.kt` (NEW)

Tracks each interest distribution event:
- `id: String`
- `loanId: String` — Which loan repayment triggered this
- `totalInterest: Double` — Total interest from the repayment
- `poolAmount: Double` — Amount sent to pool (15%)
- `distributedAmount: Double` — Amount distributed to members (15%)
- `amountPerProfile: Double` — distributedAmount ÷ activeProfileCount
- `recipientProfileIds: List<String>` — Profiles that received distribution
- `timestamp: Timestamp`

### 0.5 New Model: PartialPayment
**File:** `PartialPayment.kt` (NEW)

Tracks each partial loan repayment:
- `id: String`
- `loanId: String`
- `amount: Double`
- `principalPortion: Double`
- `interestPortion: Double`
- `remainingBalance: Double` — Balance after this payment
- `paidAt: Timestamp`

---

## Layer 1: Member Management

Controls **WHO** can participate. Must be completed before Loan and Interest layers.

### 1.1 Member Approval Flow
**Depends on:** 0.3 (StokvelMember status field)

**Current behavior:** Members join and are immediately active.

**New behavior:**
- New members join with `status = PENDING`
- Admin sees pending members and can approve/reject
- Approved members: `status = ACTIVE`
- Only `ACTIVE` members can:
  - Request loans
  - Earn interest from distributions
  - Participate in transactions

**Files affected:**
- `StokvelRepository.kt` — joinStokvel() sets PENDING status
- `StokvelViewModel.kt` — Add approve/reject member functions
- UI: New admin screen for pending member approvals

### 1.2 Admin Controls & Permissions
**Depends on:** 1.1

**Remove Member:**
- Admin can remove any member from the stokvel
- Removed member: `status = REMOVED`
- Removal effects:
  - Revokes access to stokvel
  - Prevents future transactions
  - Preserves historical records for auditing
  - Outstanding loans remain (must still be repaid)

**Promote to Admin:**
- Admin can promote a member to ADMIN role
- Only existing admins can promote others
- Regular members cannot access admin functions

**Files affected:**
- `StokvelRepository.kt` — removeMember(), promoteToAdmin()
- `StokvelViewModel.kt` — Expose admin actions
- UI: Admin member management screen

### 1.3 Profile Independence
**Depends on:** 0.3

**Requirement:**
- Each profile under a user account operates independently
- Actions on Profile A do not affect Profile B or C
- Each profile has its own:
  - Loan eligibility
  - Loan history
  - Interest earnings
  - Transaction restrictions

**Validation:**
- Audit existing code to ensure profile isolation
- Fix any places where user-level actions affect all profiles

---

## Layer 2: Loan Core

Defines **HOW** loans work. Must be completed before Interest layer.

### 2.1 Loan Amount Rules
**Depends on:** 0.2

**Changes:**
- **Minimum:** R1,000 (enforce validation)
- **Maximum:** REMOVED (no upper limit)

**Files affected:**
- `LoanRepository.kt` — Update validation
- `LoanRequestScreen.kt` — Update UI validation message

### 2.2 Flexible Loan Repayment (Partial Payments)
**Depends on:** 0.2, 0.5

**Current behavior:** Loans must be repaid in full.

**New behavior:**
- Members can make **partial repayments** toward active loans
- Each payment reduces `remainingBalance`
- Repayment period: **30 days** from loan approval

**Overdue handling:**
- If 30 days expire with outstanding balance:
  - Apply **30% interest** on remaining balance only
  - Example: R50 remaining → R50 × 1.30 = R65 new balance
  - Reset 30-day window for new balance

**Example flow:**
```
Day 0:  Borrow R1,000 → remainingBalance = R1,300 (with 30% interest)
Day 10: Pay R500 → remainingBalance = R800
Day 25: Pay R300 → remainingBalance = R500
Day 30: OVERDUE → R500 × 1.30 = R650 new balance
Day 45: Pay R650 → remainingBalance = R0 (COMPLETED)
```

**Files affected:**
- `LoanRepository.kt` — makePartialPayment(), calculateOverdueInterest()
- `LoanViewModel.kt` — Track partial payments
- UI: Update repayment screen to allow partial amounts

### 2.3 Loan Due Date Display
**Depends on:** 0.2

**Current behavior:** Shows "Loan due in 30 days"

**New behavior:** Shows exact date — "Loan due on **15 March 2026**"

**Files affected:**
- `Loan.kt` — Store `dueDate` as Timestamp
- UI: Format and display exact date

### 2.4 Loan Eligibility Restriction
**Depends on:** 2.2

**Rule:** Members **cannot request a new loan** if they have any outstanding balance.

**Implementation:**
- Check `remainingBalance > 0` on any active loan for this profile
- If true: Disable/block loan request button
- Show message: "You must settle your existing loan before requesting a new one"

**Files affected:**
- `LoanRepository.kt` — checkEligibility()
- `LoanViewModel.kt` — Expose eligibility state
- UI: Disable button + show explanation

---

## Layer 3: Interest System

Defines **HOW** interest is calculated and distributed. Depends on Layers 1 & 2.

### 3.1 Interest Split Logic
**Depends on:** 1.1 (active members), 2.2 (repayment flow)

**Current behavior:** 15% interest goes to admin.

**New behavior:** 30% total interest split equally:
- **15%** → Stokvel pool
- **15%** → Distributed equally among all `ACTIVE` profiles

**Calculation on each repayment:**
```
Loan amount: R1,000
Total interest: R300 (30%)

Pool portion: R150 (15% of R1,000)
Distributed portion: R150 (15% of R1,000)

If 50 ACTIVE profiles in stokvel:
  Each profile receives: R150 ÷ 50 = R3.00
```

**Important:** Interest is distributed per **PROFILE**, not per user. A user with 3 profiles receives 3× the distribution.

**Files affected:**
- `LoanRepository.kt` — distributeInterest() on repayment
- `StokvelRepository.kt` — Update pool balance
- `ProfileRepository.kt` — Update each profile's interestEarned

### 3.2 Interest Tracking
**Depends on:** 0.1, 0.4, 3.1

**Track per profile:**
- `interestEarned` — Running total
- `interestHistory` — List of each distribution received

**Each InterestEarning record:**
- Amount received
- Source loan ID
- Timestamp
- Total profiles at time of distribution

**Files affected:**
- `ProfileRepository.kt` — recordInterestEarning()
- Firestore: profiles/{id}/interestHistory subcollection

### 3.3 Earnings Screen
**Depends on:** 3.2

**Member view (per profile):**
- Total interest earned (cumulative)
- History of distributions with details
- Which loan repayment generated each earning

**Admin view:**
- All members' earnings summary
- Total interest distributed to date
- Pool interest collected

**Files affected:**
- NEW: `EarningsScreen.kt`
- NEW: `EarningsViewModel.kt`
- Navigation: Add route to earnings screen

---

## Layer 4: Activity UI

Displays results from all other layers. Implement **LAST**.

### 4.1 Fix "Unknown" Activity Issue
**Depends on:** All previous layers

**Problem:** Activities show as "Unknown" for actor name.

**Solution:**
- Store `profileId` AND `profileName` with each transaction/activity
- On display, use stored name (don't rely on lookup)
- Include timestamps and action references

**Files affected:**
- All repository methods that create activities
- Activity model — ensure profileName is stored
- `ActivityTab.kt` — Display stored name

### 4.2 Show All Relevant Profiles
**Depends on:** 4.1

**Problem:** Member activity page shows only one profile's activity.

**Solution:**
- Query activities for ALL profiles in the stokvel
- Filter/group by action type
- Show complete picture of stokvel activity

**Files affected:**
- `ActivityRepository.kt` — Query all stokvel activities
- `ActivityTab.kt` — Display combined activity feed

---

## Implementation Order

Execute in this sequence, testing each layer before proceeding:

```
┌─────────────────────────────────────────┐
│  LAYER 0: Data Models                   │
│  0.1 → 0.2 → 0.3 → 0.4 → 0.5           │
└─────────────────────────────────────────┘
                    ↓
┌─────────────────────────────────────────┐
│  LAYER 1: Member Management             │
│  1.1 → 1.2 → 1.3                        │
└─────────────────────────────────────────┘
                    ↓
┌─────────────────────────────────────────┐
│  LAYER 2: Loan Core                     │
│  2.1 → 2.2 → 2.3 → 2.4                  │
└─────────────────────────────────────────┘
                    ↓
┌─────────────────────────────────────────┐
│  LAYER 3: Interest System               │
│  3.1 → 3.2 → 3.3                        │
└─────────────────────────────────────────┘
                    ↓
┌─────────────────────────────────────────┐
│  LAYER 4: Activity UI                   │
│  4.1 → 4.2                              │
└─────────────────────────────────────────┘
```

---

## Summary Table

| ID | Change | Layer | Dependencies |
|----|--------|-------|--------------|
| 0.1 | Profile model + interestEarned | 0 | None |
| 0.2 | Loan model + partialPayments, dueDate | 0 | None |
| 0.3 | StokvelMember + status | 0 | None |
| 0.4 | New InterestDistribution model | 0 | None |
| 0.5 | New PartialPayment model | 0 | None |
| 1.1 | Member approval flow | 1 | 0.3 |
| 1.2 | Admin controls (remove, promote) | 1 | 1.1 |
| 1.3 | Profile independence | 1 | 0.3 |
| 2.1 | Loan amount rules (min R1,000) | 2 | 0.2 |
| 2.2 | Partial repayments | 2 | 0.2, 0.5 |
| 2.3 | Due date display | 2 | 0.2 |
| 2.4 | Eligibility restriction | 2 | 2.2 |
| 3.1 | Interest split (15% pool, 15% members) | 3 | 1.1, 2.2 |
| 3.2 | Interest tracking per profile | 3 | 0.1, 0.4, 3.1 |
| 3.3 | Earnings screen | 3 | 3.2 |
| 4.1 | Fix "Unknown" in activity | 4 | All |
| 4.2 | Show all profiles in activity | 4 | 4.1 |

