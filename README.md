# Food Rescue

FoodRescue is an Android course project that connects businesses with surplus food to people who can pick it up nearby.

| Account | Bottom tabs | What you can do |
|---|---|---|
| Guest | Feed · Activity | Browse listings. Activity opens sign-in. |
| Regular user | Feed · Activity | Reserve a free pickup, view the pickup details, and cancel while the reservation is active. |
| Business | Feed · My Listings | Browse the feed and manage donations. Publishing requires business approval. |

## Current functionality

- Browse active Firestore listings, see what is ending soon, and filter by category.
- Open a listing to see its description, pickup area, and pickup window.
- Reserve a listing with a regular account. **Activity** shows the exact address for an active reservation and keeps a history of completed, cancelled, and expired pickups.
- Post a free, single-portion listing from **My Listings** with an approved business account. Withdraw an available listing or confirm a handoff during the pickup window. The regular account then sees **Picked up** in Activity.
- Favourite listings for the current app session.
- Sign up, log in, reset a password, or log out through Firebase Authentication. Firestore stores account profiles.
- Sort available listings by approximate distance when location is available and by pickup deadline otherwise.
- View loading, empty, and retry states in the feed.
- Receive Firebase Cloud Messaging notifications. Firebase Analytics records screen views and successful reservations.

### Location (proximity feature)

The feed opens to **All Almaty** on first launch. Use the location selector to request approximate device location or find and save an Almaty street address. The saved address stays on the device and is available to guests and signed-in users.

- To save an address, choose **Enter address**, type a street and building number such as `82 Abay Avenue` or `проспект Абая 82`, then tap **Search** and confirm a match. The selector lets you edit or remove it later.
- FoodRescue appends **Almaty, Kazakhstan** and asks Android’s geocoder for up to five candidates. It shows results in Almaty with a street name, a matching building number, and usable coordinates. The phone’s provider may use the internet. FoodRescue needs no Maps API key and incurs no per-search charge. [Android Geocoder documentation](https://developer.android.com/reference/android/location/Geocoder)
- With a device fix or saved address, the feed sorts available Almaty listings by approximate distance from rounded pickup coordinates. **Ending soon** always uses pickup deadlines.
- If current location is unavailable, the feed uses the saved address when available and otherwise sorts by pickup deadline. Choose **All Almaty** to use deadline order at any time.
- Publishing requires an approved business and a single matching Almaty address. A geocoder match provides an estimated pickup location. Business approval is handled separately in Firebase. The exact pickup address is available to the donor and the active claimant.

The address feature uses the existing Firestore setup.

### Push notifications (FCM)

The app registers with Firebase Cloud Messaging after sign-in. The registration token is stored as `fcmToken` on `users/{uid}` and is refreshed by `PushService` whenever FCM rotates it. On Android 13+ the notification permission is requested right after sign-in (or from the feed's bell icon), never at app launch.

- Foreground messages are received by `PushService.onMessageReceived` and posted through `NotificationHelper` on the `food_rescue_updates` channel.
- Background notification-payload messages are shown by the system using the same channel and the default notification icon declared in the manifest.

To test: sign in, allow notifications, copy the token from `adb logcat -s PushService PushTokenRepository`, then use **Firebase console → Messaging → New campaign → Notifications → Send test message**. Send once with the app backgrounded and once while it is open.

### Analytics

Firebase Analytics logs:

- `screen_view` with a `screen_name` parameter for every screen (`feed`, `listing_detail`, `login`, `sign_up`, `business_sign_up`, `profile`, `claims`, `my_listings`, `new_listing`). Routes call `TrackScreenView(...)`.
- `claim_created` after a reservation is successfully saved, with `length` (`long` / `short`), `listing_id`, and `category`.

To see events immediately, enable debug mode, force-stop and reopen the app, then open **Analytics → DebugView**:

```bash
adb shell setprop debug.firebase.analytics.app com.yertaypert.foodrescue
# when finished:
adb shell setprop debug.firebase.analytics.app .none.
```

Normal reports can take up to 24 hours.

## Permissions

| Permission | Why | Behaviour |
|---|---|---|
| `INTERNET` | Connects to Firebase services | Granted automatically at install |
| `ACCESS_COARSE_LOCATION` | Estimates pickup distances from the device | Requested when the user chooses **Use current location**. See [Location](#location-proximity-feature) |
| `POST_NOTIFICATIONS` | Shows push notifications | Runtime permission on Android 13+, requested after sign-in or from the feed's bell icon |

## Tech stack

- Kotlin, Jetpack Compose + Material 3
- MVVM with unidirectional state (`StateFlow` UI state per screen)
- Hilt for dependency injection
- Firebase Authentication (email/password) + Cloud Firestore (user profiles, listings, private addresses, and reservations) + Firebase Cloud Messaging, plus the Analytics SDK
- Navigation Compose
- Play Services Location (fused provider) + framework Geocoder
- Kotlin coroutines + Flow

## Project structure

```
app/src/main/java/com/yertaypert/foodrescue/
├── MainActivity.kt                 # Entry point (single Activity)
├── FoodRescueApplication.kt        # Hilt application
├── data/
│   ├── analytics/                  # Firebase Analytics implementation
│   ├── local/                      # Compose preview data
│   ├── location/                   # Device location, address lookup, and local preferences
│   ├── notifications/              # FCM service + notification helper
│   ├── remote/                     # Legacy recipe API and mapper
│   └── repository/                 # Repository implementations
├── di/                             # Firebase providers and repository bindings
├── domain/
│   ├── location/                   # Device location, address lookup, and preference contracts
│   ├── model/                      # Listings, reservations, profiles, and location
│   └── repository/                 # Repository interfaces
└── presentation/
    ├── AppNavHost.kt               # Navigation graph and bottom tabs
    ├── components/                 # Reusable composables (cards, chips, banners, ...)
    ├── screens/                    # Feed, detail, account, Activity, and My Listings
    ├── util/                       # Shared validation + auth error messages
    └── theme/                      # Color, typography, spacing
```

## Architecture (MVVM)

Diagram: `design/MVVM architecture.png`

Compose renders ViewModel state collected from `StateFlow`. ViewModels call domain repository interfaces. Hilt binds the data implementations for Firebase Auth, Firestore, and the Android location provider. ViewModels retain screen state across configuration changes such as rotation.

`AppNavHost` starts on Feed and selects the bottom tabs for the current account. Firestore supplies the live feed and reservation history. Listings expose the pickup area, while the exact address lives in a separate document that the donor and active claimant can read.

The normal debug build uses the Firebase project configured in `app/google-services.json`. The local `AGENTS.md` guide covers Firestore setup, business approvals, and testing the pickup flow.

## Build & run

**Requirements:** Android Studio (recent stable version), JDK 17+, an emulator or physical device running Android 8.0 (API 26) or higher.

1. Clone the repo:

```
git clone https://github.com/yertaypert/food-rescue.git
```

2. Open the project folder in Android Studio and let Gradle sync automatically.
3. Select a device/emulator from the device dropdown.
4. Click **Run** (▶) or use:

```
./gradlew installDebug
```
