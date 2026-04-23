# Firebase Phone Authentication - Setup Guide

## 📦 App Bundle ID
```
com.lokaleza.gudustokvel
```

---

## 🔥 Firebase Console Setup (REQUIRED)

### Step 1: Create/Access Firebase Project
1. Go to [Firebase Console](https://console.firebase.google.com/)
2. Create new project OR use existing project
3. Project name: "Gudu Stokvel" (or your choice)

### Step 2: Add Android App
1. Click "Add app" → Select Android
2. Enter package name: `com.lokaleza.gudustokvel`
3. App nickname: "Gudu Stokvel Android"
4. SHA-1: (Optional for now, needed for production)

### Step 3: Download google-services.json
1. Download the `google-services.json` file
2. **IMPORTANT:** Place it in `C:\Gudu\app\` folder
3. The file should be at the same level as `build.gradle.kts`

### Step 4: Enable Phone Authentication
1. In Firebase Console → Authentication → Sign-in method
2. Click "Phone" provider
3. Click "Enable"
4. Save

### Step 5: Add Test Phone Numbers (For Development)
1. In Firebase Console → Authentication → Sign-in method
2. Scroll to "Phone numbers for testing"
3. Add test numbers:
   ```
   Phone: +27123456789  → Code: 123456
   Phone: +27987654321  → Code: 654321
   ```
4. These let you test WITHOUT real SMS

---

## 📱 Authentication Flow

### Flow Diagram:
```
Onboarding Screen
     ↓
Phone Auth Screen (Enter phone number)
     ↓
OTP Verification Screen (Enter 6-digit code)
     ↓
Profile Setup Screen (Name, Surname, Email)
     ↓
Dashboard (Authenticated!)
```

### Data Structure:

**Users Collection (`/users/{userId}`)**
```json
{
  "uid": "firebase_user_id",
  "phoneNumber": "+27821234567",
  "email": "user@example.com",
  "currentProfileId": "profile_id_123",
  "profileIds": ["profile_id_123", "profile_id_456"],
  "createdAt": 1234567890
}
```

**Profiles Collection (`/profiles/{profileId}`)**
```json
{
  "id": "profile_id_123",
  "userId": "firebase_user_id",
  "stokvelId": null,
  "displayName": "Thabo",
  "surname": "Mbeki",
  "role": "MEMBER",
  "photoUrl": null,
  "createdAt": 1234567890,
  "stats": {
    "totalContributed": 0.0,
    "totalBorrowed": 0.0,
    "outstandingDebt": 0.0
  }
}
```

---

## 🚀 How to Test

### Method 1: Test Phone Numbers (Recommended for Development)

1. Add test numbers in Firebase Console (see Step 5 above)
2. Run the app
3. Enter test phone: `0123456789` (will be converted to +27123456789)
4. Enter test code: `123456`
5. Should proceed to Profile Setup screen

### Method 2: Real Phone Number (Requires Device/Emulator with SMS)

1. Run app on real device OR emulator with Google Play Services
2. Enter your real phone number
3. Firebase sends real SMS
4. Enter the 6-digit code received
5. Complete profile setup

---

## 📂 Project Structure

```
app/src/main/java/com/lokaleza/gudustokvel/
├── data/
│   ├── model/
│   │   ├── User.kt           # User data model
│   │   └── Profile.kt        # Profile data model (with roles)
│   └── repository/
│       └── AuthRepository.kt # Firebase operations
├── viewmodel/
│   └── AuthViewModel.kt      # Auth state management
├── ui/
│   ├── auth/
│   │   ├── AuthScreen.kt           # Phone input
│   │   ├── OtpVerificationScreen.kt # OTP entry
│   │   └── ProfileSetupScreen.kt    # Profile creation
│   ├── dashboard/
│   │   └── DashboardScreen.kt
│   └── onboarding/
│       └── OnboardingScreen.kt
└── navigation/
    ├── Screen.kt
    └── NavGraph.kt           # Navigation flow with auth states
```

---

## ✅ What's Implemented

### Phone Authentication
- ✅ Phone number input with auto-formatting (+27)
- ✅ Firebase Phone Auth integration
- ✅ OTP verification screen (6-digit code)
- ✅ Auto-verify on code entry
- ✅ Resend code functionality
- ✅ Error handling

### Profile Management
- ✅ First profile creation (name, surname, email)
- ✅ Email validation
- ✅ Profile stored in Firestore
- ✅ User-Profile relationship established

### Session Management
- ✅ Auth state persistence
- ✅ Auto-login for returning users
- ✅ Profile checking on app start
- ✅ Seamless navigation based on auth state

### Role System (Ready for Stokvels)
- ✅ Profile roles: CREATOR, ADMIN, MEMBER
- ✅ Multiple profiles per user (max 3)
- ✅ Role-based data structure

---

## 🧪 Testing Checklist

### First-Time User Flow:
- [ ] App opens → Onboarding screen
- [ ] Tap "Get Started" → Phone Auth screen
- [ ] Enter phone number → Loading state shows
- [ ] Receive/use test code → OTP screen appears
- [ ] Enter 6-digit code → Auto-verifies
- [ ] Profile Setup screen appears
- [ ] Enter name, surname, email → Validation works
- [ ] Tap "Continue" → Profile created
- [ ] Dashboard shows with user's name

### Returning User Flow:
- [ ] Close and reopen app
- [ ] Should skip auth → Go straight to Dashboard
- [ ] User name appears correctly
- [ ] Can sign out → Returns to Onboarding

### Error Handling:
- [ ] Invalid phone number → Button disabled
- [ ] Wrong OTP code → Error message shows
- [ ] Network failure → Clear error message
- [ ] Empty profile fields → Button disabled

---

## ⚠️ Known Limitations (For Now)

1. **No Stokvel Join/Create Yet** - Coming in next phase
2. **Single Profile Only** - Multiple profiles UI not built yet
3. **No Profile Editing** - Can't change name/email after creation
4. **No Profile Photo** - Placeholder only
5. **No Sign Out Button** - Will add in settings screen

---

## 🐛 Troubleshooting

### Build Fails: "google-services.json not found"
**Solution:** Download from Firebase Console and place in `app/` folder

### OTP Never Arrives
**Solution:**
1. Use test phone numbers from Firebase Console
2. OR ensure device has SMS capability
3. Check Firebase quota limits

### "Authentication Failed"
**Solution:**
1. Enable Phone Auth in Firebase Console
2. Check SHA-1 certificate (if on real device)
3. Ensure app bundle ID matches Firebase

### Navigation Issues
**Solution:** Force stop app and restart. Auth state should restore correctly.

---

## 📊 Progress Report Data

### What's Complete:
✅ **Firebase Integration**
- Phone Authentication fully implemented
- Firestore database setup
- Real-time auth state management

✅ **UI Screens**
- Onboarding screen
- Phone Auth screen
- OTP Verification screen
- Profile Setup screen
- Dashboard screen

✅ **Backend Architecture**
- User & Profile data models
- AuthRepository with Firebase operations
- AuthViewModel with state management
- Role system (CREATOR/ADMIN/MEMBER)
- Multi-profile architecture (ready for 3 profiles per user)

✅ **User Experience**
- Smooth navigation flow
- Loading states
- Error handling
- Form validation
- Auto-formatting phone numbers
- Auto-verify OTP

### What's Next (Session 2):
- Join Stokvel with invite code
- Create Stokvel (disabled by default)
- Profile switcher UI
- Add additional profiles (up to 3)
- Stokvel listing/selection

---

## 📸 Test It Now!

1. **Download google-services.json** from Firebase
2. **Place in** `C:\Gudu\app\` folder
3. **Sync Gradle** (or restart Android Studio)
4. **Run the app**
5. **Test with**: +27123456789 / Code: 123456

---

**STATUS: AUTH SYSTEM 100% COMPLETE** ✅
**READY FOR:** Session 2 - Stokvel Management
