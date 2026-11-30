# GymTrack

GymTrack is an Android app built with Kotlin and Firebase to help gym owners manage their gym members, track membership expirations, and keep member records synced in the cloud.

---

## Features

- **Gym Owner Authentication**
  - Register a new gym owner account with email, 10-digit phone number, date of birth, gym name, and password.
  - Sign in with Firebase Authentication, with automatic session detection so signed-in owners go straight to the dashboard.
  - View and update owner profile details (name, phone number, and gym name) or log out from the profile screen.

- **Live Dashboard**
  - Displays the gym's name from Firestore.
  - Shows real-time counts using Firestore snapshot listeners for:
    - **All Members**
    - **Expiring Soon** (memberships expiring within the next 5 days)
    - **Expired** (memberships past their expiry date)

- **Member Management**
  - **Add Members:** Record member name, age, date of birth, gender, phone, email, address, height, weight, and membership expiry date.
  - **Member Photos:** Capture a photo with the camera or pick one from the gallery, uploaded to Firebase Storage and rendered with Glide.
  - **Search & Filter:** Filter the member list by `ALL`, `EXPIRING`, or `EXPIRED`, and search in real time by member name, custom member ID, or phone number.
  - **Details, Renewal & Editing:** View full member details, renew memberships by a number of months, edit existing member information, or delete a member.

---

## Tech Stack

- **Language:** Kotlin (JVM target 11)
- **Android SDK:** `minSdk 24`, `compileSdk 36`, `targetSdk 36`
- **UI:** AndroidX AppCompat, Material Components, ConstraintLayout, RecyclerView
- **Backend / Cloud:** Firebase BoM `32.7.0`
  - Firebase Authentication (`firebase-auth`)
  - Cloud Firestore (`firebase-firestore`)
  - Firebase Storage (`firebase-storage`)
- **Image Loading:** Glide `4.16.0`

---

## Project Structure

```text
app/src/main/java/com/example/gymtrack/
├── SplashActivity.kt          # Launcher screen
├── LoginActivity.kt           # Owner sign-in & session check
├── RegisterActivity.kt        # New gym owner registration
├── DashboardActivity.kt       # Live stats & navigation hub
├── MemberListActivity.kt      # Filtered & searchable member list
├── MemberDetailActivity.kt    # Member profile, renewal & deletion
├── AddMemberActivity.kt       # Create member & upload photo
├── EditMemberActivity.kt      # Update existing member details
├── ProfileActivity.kt         # Owner profile settings & logout
├── MainActivity.kt
├── adapters/
│   └── MemberAdapter.kt       # RecyclerView adapter for member cards
├── data/
│   ├── GymOwner.kt            # Gym owner data model
│   └── Member.kt              # Member data model
└── utils/
    └── SessionManager.kt
```

### Firestore Data Layout

- `gym_owners/{userId}` — Stores owner details (`name`, `email`, `phone`, `birthYear`, `gymName`).
- `gym_owners/{userId}/members/{documentId}` — Stores each member's profile, contact info, physical stats, `expiryDateMillis`, and `photoUrl`.

---

## Getting Started

### Prerequisites

- **Android Studio** (with Android SDK 36 installed)
- **JDK 11** or higher
- A **Firebase project** with Authentication (Email/Password), Cloud Firestore, and Firebase Storage enabled

### Setup & Run

1. **Clone the repository:**
   ```bash
   git clone <your-repo-url>
   cd GymTrack
   ```
2. **Firebase configuration:**
   - Ensure `app/google-services.json` is present and matches your Firebase project (`com.example.gymtrack`).
   - Make sure Email/Password sign-in, Firestore, and Storage rules are configured in your Firebase Console.
3. **Build and run:**
   - Open the project in Android Studio, let Gradle sync, and click **Run** on an emulator or Android device.
   - Or build a debug APK from the terminal:
     ```powershell
     .\gradlew.bat assembleDebug
     ```

---

## Permissions Used

Declared in `app/src/main/AndroidManifest.xml`:
- `CAMERA` — Taking member profile photos
- `READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE` (up to API 32) — Selecting member photos from the gallery

