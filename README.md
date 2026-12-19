# Food Rescue

FoodRescue is an Android course project that connects businesses with surplus food to people who can pick it up nearby.

| Account | Bottom tabs | What you can do |
|---|---|---|
| Guest | Feed · Activity | Browse listings. Activity opens sign-in. |
| Regular user | Feed · Activity | Reserve a free pickup, view the pickup details, and cancel while the reservation is active. |
| Business | Feed · My Listings | Browse the feed and manage donations. Publishing requires business approval. |

## Screenshots

| Feed — light | Listing Detail — light |
|:---:|:---:|
| ![Feed in light mode showing categories, the Ending soon carousel and available listings](design/screenshots/feed.png) | ![Listing Detail in light mode showing the pickup window, storefront address and description](design/screenshots/listing_detail.png) |

| My Listings — light | New Listing — light |
|:---:|:---:|
| ![My Listings in light mode showing active listings and the New listing button](design/screenshots/my_listings.png) | ![New Listing in light mode showing food details and pickup location](design/screenshots/new_listing.png) |

| Pickup details — dark | Feed — dark |
|:---:|:---:|
| ![Pickup details bottom sheet in dark mode showing the six-digit pickup code and Open in Maps](design/screenshots/pickup_details_dark.png) | ![Feed in dark mode showing categories, the Ending soon carousel and available listings](design/screenshots/feed_dark.png) |

## Demo

[Watch the silent two-minute pickup flow demo](design/demo.mp4)

The recording shows an approved business publishing a listing, a guest browsing it, a regular user reserving and viewing the pickup code, the business confirming the handoff, and the completed pickup appearing in History.

## Build & run

**Requirements:** Android Studio (recent stable version), JDK 17+, Android SDK 37 (compile/target), and an emulator or physical device running Android 8.0 (API 26) or higher.

1. Clone the repository:

```bash
git clone https://github.com/yertaypert/food-rescue.git
cd food-rescue
```

2. Open the project folder in Android Studio and let Gradle sync automatically.
3. Select a device/emulator from the device dropdown, or install from the command line:

```bash
./gradlew installDebug
```

The included `app/google-services.json` is configured for the course project `food-rescue-75ada`. If you have access to that Firebase project, the debug build works without further setup. To use your own project, follow [Firebase setup](#firebase-setup).

## Firebase setup

### Use a new Firebase project

1. Create a Firebase project in the [Firebase console](https://console.firebase.google.com/).
2. Add an Android app with package name `com.yertaypert.foodrescue`, then download `google-services.json` into `app/`.
3. In **Authentication → Sign-in method**, enable **Email/Password**.
4. In **Firestore Database**, create a database in **Native mode**.
5. Install the [Firebase CLI](https://firebase.google.com/docs/cli), sign in, and select your project:

```bash
npm install -g firebase-tools
firebase login
firebase use --add
```

6. Deploy the security rules and indexes from the repository root:

```bash
firebase deploy --only firestore:rules,firestore:indexes
```

`firestore.rules` contains the rules for profiles, listings, photos, pickup addresses, pickup instructions, reservations, pickup codes, pickup attempts, and notification read markers. `firestore.indexes.json` defines the composite `listings` index (`status` ascending, `pickupEnd` ascending) and the single-field exemption for `listingPhotos.jpeg`. If you prefer, create the composite index manually in **Firestore Database → Indexes** using the same fields and collection scope.

Refresh or change the rules and indexes whenever you update those files in the repository.

### Approve a business account

Businesses can browse and open the app immediately, but publishing listings, editing listings, and pickup address books require an administrator-approved storefront:

1. Create a business account in the app through **Create an account → I have food to give**.
2. In **Authentication → Users**, copy that account's **User UID**.
3. In **Firestore Database → Data**, open `pilotBusinesses` and create a document whose ID is that UID.
4. Add a string field `businessName` with the storefront name shown on listings. Save the document.
5. Sign in to the app as the business; **My Listings** now shows the approval as active and **New listing** becomes available.

The app reads the approval document and the `businessName` from Firestore. The account profile stores the role (`user` or `business`), which regular clients cannot change.

### Optional Geoapify configuration

The no-key setup uses the public Photon geocoding service and OpenFreeMap tiles. To use Geoapify for address search and maps, provide a key at build time:

- Gradle property in `~/.gradle/gradle.properties`:

```properties
foodRescueGeoapifyKey=YOUR_GEOAPIFY_KEY
```

- Or environment variable:

```bash
FOOD_RESCUE_GEOAPIFY_KEY=YOUR_GEOAPIFY_KEY ./gradlew assembleDebug
```

Without a key, address suggestions use Photon and fall back to Android’s Geocoder for exact address lookup; map tiles use OpenFreeMap. See [Location (proximity feature)](#location-proximity-feature) for address-search details and provider links.

### Local Firebase emulators

For local testing without a live Firebase project, start the Auth and Firestore emulators from the repository root:

```bash
firebase emulators:start --project demo-foodrescue --only auth,firestore
```

In another terminal, install the debug build configured for the local emulators:

```bash
./gradlew installDebug -PfoodRescueFirebaseEmulator=true
```

For a physical phone over USB, forward the emulator ports and point the app at `127.0.0.1`:

```bash
adb reverse tcp:9099 tcp:9099
adb reverse tcp:8080 tcp:8080
./gradlew installDebug -PfoodRescueFirebaseEmulator=true -PfoodRescueFirebaseEmulatorHost=127.0.0.1
```

The rules suite resets the demo emulator database between cases. Run it before adding demo data you want to keep:

```bash
npm install --prefix /tmp/foodrescue-pilot-tools firebase@12 @firebase/rules-unit-testing@5
FIRESTORE_EMULATOR_HOST=127.0.0.1:8080 NODE_PATH=/tmp/foodrescue-pilot-tools/node_modules node --test scripts/pickup-rules.test.cjs
```

The emulator configuration is in `firebase.json` and `.firebaserc`.

## Current functionality

- Browse active listings, see what is ending soon, and filter by category. Search by food title or business name to narrow the live Feed. The × clears the search and keeps the selected category.
- Open a listing to see its description, pickup window, and storefront address. Guests and signed-in users can tap **Open in Maps** to look up the public address before reserving. Older listings show the pickup area, with the exact address available in **Activity** after reservation.
- Givers can add optional pickup instructions when publishing. Signed-in seekers can read them on Listing Detail before reserving.
- Reserve a listing with a regular account. After **Pickup reserved** appears, tap **View pickup** to open that reservation’s details sheet. **Activity → Upcoming** shows your active reservations. Tap a card to see the six-digit pickup code and use **Open in Maps** for the saved pin or street address. **History** lists completed, cancelled and expired pickups.
- As an approved business, publish free, single-portion listings and manage handoffs in **My Listings**.
- Sign up, log in, reset a password, or log out through Firebase Authentication. Firestore stores account profiles.
- Sort available listings by approximate distance when location is available and by pickup deadline otherwise.
- View loading, empty, and retry states in the feed.
- Receive Firebase Cloud Messaging notifications. Firebase Analytics records screen views and successful reservations.

### Appearance and navigation

The orange bag and leaf mark appears on the launcher and splash screen. The splash follows the device theme. After startup, the app uses the preference in **Profile → Settings → Appearance**, including when you sign out.

Account choices, appearance, addresses, photo sources, pickup scheduling and pickup details open in bottom sheets. Swipe down or use the close button to dismiss a sheet. Confirmation dialogs still require an explicit action. Empty screens use illustrations and offer relevant actions such as **Refresh**, **Clear filters** or **Browse food**.

### My Listings

- Tap the floating **New listing** button on either tab. Fill in **Food details**, **Pickup location** and **Pickup time**, then tap **Publish free listing** to return to **Active**.
- **Active** shows available and reserved listings until the pickup deadline. Check the status badge, pickup window and address on each card. You can withdraw an available listing or confirm a reserved pickup during its window.
- Approved owners can choose **Edit listing** on an available, unreserved listing. Change the food name, description, category or pickup window and tap **Save changes**. The photo, pickup address and instructions stay fixed. If the listing changes, expires or gets reserved before saving, return to **My Listings** to review its current status.
- **Withdraw listing** removes the listing from the public feed and preserves it in the owner's history. **Past** shows picked up, withdrawn and expired listings. Inbox entries open the matching listing in the appropriate tab.

Publish the updated `firestore.rules` before trying edits against a live Firebase project. Older rules reject changes to listing details.

### Food photos

In **My Listings → New listing**, tap **Add photo** to take a picture or choose one from the gallery. Preview, replace or remove it before publishing. Photos are public and stay accessible by listing ID after pickup or expiry. Keep people and private details out of the frame.

Feed uses wide photo cards and a compact **Ending soon** strip. Listing Detail shows a taller crop. My Listings uses square thumbnails. A category illustration fills the same space while the image loads or when no image is available.

The app rotates and re-encodes the image on the device as a JPEG up to 1,024 pixels on the long edge and 150 KiB. It writes the photo and listing together. A photo adds one Firestore write and one document read per uncached fetch. Monitor the [Spark quotas](https://firebase.google.com/docs/firestore/quotas) and remove obsolete demo photos manually from `listingPhotos` as needed. No Cloud Storage bucket or billing upgrade is required.

For a new project, deploy `firestore.rules` and `firestore.indexes.json` before publishing photos. Run `firebase deploy --only firestore:rules,firestore:indexes` to include the single-field exemption for `listingPhotos.jpeg`.

### Profile and settings

Tap the person icon on Feed to open **Profile**. Guests see sign-in. The profile menu links to your pickups or listings, your inbox with its unread count, and Settings. Log out asks for confirmation.

- Tap the name or pencil to edit. Regular users can change their display name. Businesses can update their type and registration address. The listing name and approval remain administrator-managed.
- **My addresses** manages the same device-wide saved locations as Feed. Approved businesses get **Pickup addresses** to manage storefronts. Changing the registration address leaves these locations unchanged.
- **Settings → Appearance** offers System default, Light and Dark. The choice stays on the device across restarts and sign-outs.
- **Settings → Notifications** shows whether Android allows alerts and opens Android settings. **Reset password** asks for confirmation before emailing the signed-in account.

### Location (proximity feature)

The feed opens to **All Almaty** on first launch. Use the location selector to request approximate device location or save multiple Almaty addresses. Feed addresses stay on the phone and are available to guests and signed-in users.

- Open the location selector and choose **Add new address**. Search for an address, move the map under the pin, or tap the location button to center on an approximate device fix. Only the location button needs permission. Check the pin and use the pencil to correct the address without moving it.
- Choose **Home**, **Work** or **Other** with an optional custom label, then tap **Confirm address**. The Feed header shows the label or street address. The menu beside a saved address lets you edit or remove it. Business pickup addresses use an optional location name and require a street and building number.
- The no-key pilot uses the public Photon service at up to one request per second per phone, with Android geocoding as a fallback and OpenFreeMap for tiles. To use Geoapify search and maps, set `foodRescueGeoapifyKey` in your user Gradle properties (`~/.gradle/gradle.properties`) or set `FOOD_RESCUE_GEOAPIFY_KEY` before building. **Enter address manually** uses Android’s exact-address lookup. [Photon usage](https://github.com/komoot/photon#readme) · [OpenFreeMap](https://openfreemap.org/) · [Geoapify pricing](https://www.geoapify.com/pricing/)
- Address suggestions try the network first. If the request fails, Room supplies previously fetched results for the same provider and query, including recognized street aliases. The app keeps up to 100 searches on this device across sessions and excludes the cache from backup and device transfer. It does not cache device fixes, reverse lookups or manual searches.
- With a device fix or saved address, the feed sorts available Almaty listings by approximate distance from rounded pickup coordinates. **Ending soon** always uses pickup deadlines.
- If current location is unavailable, the feed uses the saved address when available and otherwise sorts by pickup deadline. Choose **All Almaty** to use deadline order at any time.
- Approved businesses can tap the location pin at the top of **My Listings** to manage **Pickup addresses**. New listings display the selected storefront’s full address publicly. The address book stays private, and only the donor and active claimant can read the saved pickup pin. Deploy the updated `firestore.rules` before releasing an app build that publishes storefront addresses.

Try **Абая 44**, **проспект Абая 44** or **Абай даңғылы 44** in either address picker. Known spellings share one street identity. For numbered queries, intersections and different buildings trigger Android lookup and appear as **Approximate** if retained. A pin keeps its selected coordinates. Russian aliases appear below known local addresses and do not change existing saved addresses.

#### Verify offline address suggestions

Search for **Абая 44** online and wait for an exact match. Close the app, enable airplane mode with Wi-Fi off, then reopen it and repeat the search. Select the result and check that **Confirm address** is enabled. New searches and map tiles may still need connectivity.

`AddressCacheTest` covers database reopening, refresh, eviction and offline matching. To repeat the live picker check, run `AddressPickerTest#cachedPickerAcrossProcesses` twice with `-e liveAddresses true`. Pass `-e cachePhase online` first and `-e cachePhase offline` after disabling connectivity. The test uses its own database and disables the Android geocoder fallback.

#### Rebuilding the street dictionary

The bundled dictionary and Photon test data use © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright) data under [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/). The dictionary was generated from the [Geofabrik Kazakhstan extract](https://download.geofabrik.de/asia/kazakhstan.html) dated 2026-12-16, using Almaty boundary relation 2465058. The app needs no runtime dictionary download.

With Python 3.11, install `osmium==4.4.0` and `shapely==2.2.0` in a virtual environment. From the repository root run:

```bash
python scripts/almaty-streets.py /path/to/kazakhstan-261216.osm.pbf --report
python scripts/almaty-streets.py /path/to/kazakhstan-261216.osm.pbf
./gradlew testDebugUnitTest
```

The report groups road segments by normalized local name. The generator skips conflicting translations. Review `scripts/almaty-variants.json` when updating the extract. Only add explicit spelling variants. Ambiguous aliases are excluded at lookup time. Coverage varies across neighborhoods.

The address feature uses the existing Firestore setup.

### Verify a pickup handoff

1. As an approved business, publish a test listing with a pickup window that includes the current time.
2. As a regular user, reserve it and tap **View pickup**. Check that the correct reservation opens in **Activity → Upcoming**. Note the six-digit code shown in two groups of three. Close and reopen the sheet to check that the code stays the same.
3. As the business, open **My Listings → Active → Confirm pickup**. Enter an incorrect six-digit code and tap **Confirm**. Check that the six boxes clear and the listing stays reserved.
4. Enter the correct code and tap **Confirm**. Verify that the business sees **Picked up** in **My Listings → Past** and the seeker sees it in **Activity → History**.

This uses the existing Firestore database on Firebase Spark. Publish the updated Firestore rules when updating both accounts to the new build. Older builds will need the update to confirm a pickup.

For local testing without live data, see [Local Firebase emulators](#local-firebase-emulators).

### Notification inbox

Sign in and tap the Feed bell to review pickup updates grouped by date. The badge counts unread updates up to **99+**. Tap an entry to mark it read and jump to its listing in **My Listings** or its reservation in **Activity**. **Mark all as read** covers the current inbox. Read status syncs across devices.

The inbox shows bookings, cancellations, completed handoffs and missed pickups. Businesses also see listings that expired while available. Seekers see reminders for pickups booked by reminder time and still active then. The history works even if Android alerts are disabled or dismissed. Use **Enable notifications** in the inbox to open Android settings.

Before installing the updated app on a new Firebase project, publish `firestore.rules`. The inbox reads the account’s reservation history, business listings and private read markers. This adds Firestore reads as history grows and one write per newly read event. Old completed or cancelled reservations can lack a booking time, so only their known outcome appears.

### Pickup reminders

Each signed-in device that syncs a reservation before the reminder time schedules one local notification. It targets 15 minutes before pickup ends, or the opening time for shorter windows. Late bookings skip the alert. Tap the reminder to open **Activity**.

Allow notifications after sign-in or from Android settings. Android may delay background work. The app waits for a fresh online reservation check and skips expired, cancelled, completed or signed-out pickups. No scheduled Firebase sender is required.

### Giver reservation alerts

Signed-in businesses receive **New reservation** when a seeker books a listing and **Reservation cancelled** when it becomes available again. Tap either alert to open **My Listings**. Alerts show the listing title and omit the seeker’s identity and pickup code.

The first online sync records existing reservations silently. While the app is open, a Firestore listener watches the business’s reserved listings. In the background, WorkManager checks about every 15 minutes when connected. Android can delay checks. Only the latest observed change for each listing is reported, so a booking cancelled between checks can be missed. Sign-out clears the device’s giver alerts.

This uses the existing Firestore database and notification permission. Background checks consume Firestore reads on the Spark plan. No Cloud Functions or new indexes are needed.

### Push notifications (FCM)

The app registers with Firebase Cloud Messaging after sign-in. The registration token is stored as `fcmToken` on `users/{uid}` and is refreshed by `PushService` whenever FCM rotates it. On Android 13+ the notification permission is requested right after sign-in, never at app launch.

- Foreground messages are received by `PushService.onMessageReceived` and posted through `NotificationHelper` on the `food_rescue_updates` channel.
- Background notification-payload messages are shown by the system using the same channel and the default notification icon declared in the manifest.

To test: sign in, allow notifications, copy the token from `adb logcat -s PushService PushTokenRepository`, then use **Firebase console → Messaging → New campaign → Notifications → Send test message**. Send once with the app backgrounded and once while it is open.

### Analytics

Firebase Analytics logs:

- `screen_view` with a `screen_name` parameter for every screen (`feed`, `listing_detail`, `login`, `sign_up`, `business_sign_up`, `profile`, `claims`, `my_listings`, `new_listing`, `edit_listing`). Routes call `TrackScreenView(...)`.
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
| `POST_NOTIFICATIONS` | Shows pickup reminders, giver alerts and push notifications | Runtime permission on Android 13+, requested after sign-in |

## Tech stack

- Kotlin, Jetpack Compose + Material 3
- MVVM with unidirectional state (`StateFlow` UI state per screen)
- Hilt for dependency injection
- Firebase Authentication (email/password) + Cloud Firestore (user profiles, listings, private addresses, and reservations) + Firebase Cloud Messaging, plus the Analytics SDK
- Navigation Compose
- Play Services Location (fused provider) + framework Geocoder
- Kotlin coroutines + Flow
- Retrofit and Gson for address search, Room for offline suggestions
- MapLibre for the address map with OpenFreeMap tiles

### Current libraries

| Library / tool | Version |
|---|---|
| Kotlin / Compose compiler plugin | 2.2.10 |
| Android Gradle Plugin | 9.4.0 |
| KSP | 2.3.13 |
| Google Services plugin | 4.6.0 |
| Compose BOM (UI, Material 3, tooling, test, Material Icons Extended) | 2026.02.01 |
| Activity Compose | 1.8.0 |
| Lifecycle runtime / ViewModel / Compose | 2.8.7 |
| Navigation Compose | 2.8.3 |
| Hilt | 2.59.2 |
| Hilt Navigation Compose | 1.4.0 |
| Firebase BOM (Auth, Firestore, Messaging, Analytics) | 34.19.0 |
| Room runtime / compiler | 2.8.4 |
| WorkManager | 2.10.5 |
| Play Services Location | 21.3.0 |
| Retrofit / Gson converter | 2.11.0 |
| MapLibre Android SDK (OpenGL) | 12.0.1 |
| kotlinx-coroutines-play-services | 1.10.2 |
| Core KTX | 1.10.1 |
| Core SplashScreen | 1.2.0 |
| JUnit | 4.13.2 |
| AndroidX Test JUnit / Espresso | 1.1.5 / 3.5.1 |

Android configuration: `minSdk 26`, `targetSdk 37`, `compileSdk 37`, JDK 17+.

## Project structure

```
app/src/main/java/com/yertaypert/foodrescue/
├── MainActivity.kt                 # Single Activity, theme, notification intent handling
├── FoodRescueApplication.kt        # Hilt application and notification channel
├── data/
│   ├── analytics/                  # FirebaseAnalyticsLogger
│   ├── local/                      # Room AddressDatabase/AddressDao/CachedAddress and SampleData previews
│   ├── location/                   # Address search providers, Almaty dictionary, cache, location provider, local prefs
│   ├── notifications/              # PushService, NotificationHelper, giver alerts, WorkManager workers
│   ├── remote/                     # PhotonApi, GeoapifyApi, and legacy recipe API/mapper
│   └── repository/                 # Firestore Listing/Profile/Notification/Photo/GiverAlerts, Auth, PushToken, Appearance
├── di/                             # FirebaseModule, AppModule, NetworkModule, AddressDatabaseModule
├── domain/
│   ├── analytics/                  # AnalyticsLogger contract
│   ├── location/                   # AddressSearch, AlmatyAddressLookup, LocationProvider, preferences, AddressMatcher
│   ├── model/                      # Listing, Pickup/Reservation, UserProfile, Category, LocationData
│   ├── notifications/              # GiverAlerts, InboxNotification, PickupReminderScheduler
│   ├── repository/                 # Auth, Listing, Profile, Notification, Photo, PushToken, Appearance contracts
│   └── usecase/                    # ReserveListingUseCase, PublishListingUseCase
└── presentation/
    ├── AppNavHost.kt               # Routes, bottom tabs, auth/session wiring
    ├── AnalyticsViewModel.kt       # Screen view analytics wrapper
    ├── PushTokenViewModel.kt       # FCM token sync
    ├── SessionViewModel.kt         # UID, account role, approval, alerts/reminders lifecycle
    ├── components/                 # Shared address picker/map, cards, sheets, form fields, category/theme components
    ├── screens/                    # Feed, Detail, Activity/Claims, My Listings, auth/profile/settings/inbox + ViewModels and UiStates
    ├── theme/                      # Color, Type, Spacing, Motion, Theme
    └── util/                       # Auth validation/errors, UiText, countdown/date helpers, notification settings, analytics tracking
```

Other top-level files: `firestore.rules`, `firestore.indexes.json`, `firebase.json`, `.firebaserc`, `scripts/` (street dictionary generator + pickup rules tests), `design/` (architecture diagram and screenshots), and `gradle/libs.versions.toml`.

## Architecture (MVVM)

![FoodRescue MVVM architecture](design/mvvm-architecture.png)

Compose renders `StateFlow` UI state exposed by per-screen ViewModels and sends user actions back as callbacks. ViewModels call domain use cases and repository interfaces. Hilt binds those interfaces in `di/` (`AppModule`, `FirebaseModule`, `NetworkModule`, `AddressDatabaseModule`) and retains screen state across configuration changes such as rotation.

- **Presentation:** `AppNavHost` owns navigation and selects the tabs for the current `SessionState` (`Loading`, `Guest`, `Regular`, `Business`, etc.). Routes live with their stateless screens, ViewModels and `UiState` classes; `TrackScreenView` records screen views.
- **Domain:** `ReserveListingUseCase` and `PublishListingUseCase` hold reservation and publishing rules; repository/location/notification/analytics interfaces isolate Firebase and Android APIs from the UI.
- **Data:** `ListingRepositoryImpl` maps Firestore snapshots to domain `Listing`/`Reservation` values and performs reservation, pickup, edit and withdraw transactions. `FirestoreUserProfileRepositoryImpl`, `FirestoreNotificationRepository`, `FirestorePhotoRepository`, `FirestoreGiverAlerts`, `FirebaseAuthRepositoryImpl` and `FirebasePushTokenRepositoryImpl` cover profiles, inbox, photos, alerts, Auth and FCM tokens; `FirebaseAnalyticsLogger` logs events. `FirebaseModule` provides the Firebase SDK singletons and supports the local emulator switch.
- **Remote & local:** `PhotonAddressSearch` / `GeoapifyAddressSearch` call `PhotonApi` / `GeoapifyApi` through Retrofit with Gson; `AddressSuggestionCache` and `AddressDatabase`/`AddressDao` persist successful suggestions in Room and expose them as a `Flow`. `AndroidLocationProvider` uses the fused location provider, `AndroidAlmatyAddressLookup` uses Android Geocoder, and `AddressMap` uses MapLibre with OpenFreeMap/Geoapify tiles. `LocalFeedLocationPreferences` and `LocalAppearanceRepository` store device preferences. WorkManager schedules pickup reminders and background giver alert checks; `PushService` and `NotificationHelper` handle FCM messages.

`AppNavHost` starts on Feed and selects bottom tabs for the current account. Firestore supplies the live feed, public storefront snapshots, private pickup addresses and reservation history. `app/google-services.json` configures the default Firebase project; see [Firebase setup](#firebase-setup) for connecting a different project.
